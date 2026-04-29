// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.crypto.key.kms;

import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.BlockingQueue;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import java.util.Queue;
import com.google.common.cache.CacheLoader;
import java.util.concurrent.TimeUnit;
import com.google.common.cache.CacheBuilder;
import com.google.common.base.Preconditions;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.LinkedBlockingQueue;
import com.google.common.cache.LoadingCache;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
public class ValueQueue<E>
{
    private static final String REFILL_THREAD;
    private final LoadingCache<String, LinkedBlockingQueue<E>> keyQueues;
    private final ThreadPoolExecutor executor;
    private final UniqueKeyBlockingQueue queue;
    private final QueueRefiller<E> refiller;
    private final SyncGenerationPolicy policy;
    private final int numValues;
    private final float lowWatermark;
    private volatile boolean executorThreadsStarted;
    
    public ValueQueue(final int numValues, final float lowWatermark, final long expiry, final int numFillerThreads, final SyncGenerationPolicy policy, final QueueRefiller<E> refiller) {
        this.queue = new UniqueKeyBlockingQueue();
        this.executorThreadsStarted = false;
        Preconditions.checkArgument(numValues > 0, (Object)"\"numValues\" must be > 0");
        Preconditions.checkArgument(lowWatermark > 0.0f && lowWatermark <= 1.0f, (Object)"\"lowWatermark\" must be > 0 and <= 1");
        Preconditions.checkArgument(expiry > 0L, (Object)"\"expiry\" must be > 0");
        Preconditions.checkArgument(numFillerThreads > 0, (Object)"\"numFillerThreads\" must be > 0");
        Preconditions.checkNotNull(policy, (Object)"\"policy\" must not be null");
        this.refiller = refiller;
        this.policy = policy;
        this.numValues = numValues;
        this.lowWatermark = lowWatermark;
        this.keyQueues = CacheBuilder.newBuilder().expireAfterAccess(expiry, TimeUnit.MILLISECONDS).build((CacheLoader<? super String, LinkedBlockingQueue<E>>)new CacheLoader<String, LinkedBlockingQueue<E>>() {
            @Override
            public LinkedBlockingQueue<E> load(final String keyName) throws Exception {
                final LinkedBlockingQueue<E> keyQueue = new LinkedBlockingQueue<E>();
                refiller.fillQueueForKey(keyName, keyQueue, (int)(lowWatermark * numValues));
                return keyQueue;
            }
        });
        this.executor = new ThreadPoolExecutor(numFillerThreads, numFillerThreads, 0L, TimeUnit.MILLISECONDS, this.queue, new ThreadFactoryBuilder().setDaemon(true).setNameFormat(ValueQueue.REFILL_THREAD).build());
    }
    
    public ValueQueue(final int numValues, final float lowWaterMark, final long expiry, final int numFillerThreads, final QueueRefiller<E> fetcher) {
        this(numValues, lowWaterMark, expiry, numFillerThreads, SyncGenerationPolicy.ALL, fetcher);
    }
    
    public void initializeQueuesForKeys(final String... keyNames) throws ExecutionException {
        for (final String keyName : keyNames) {
            this.keyQueues.get(keyName);
        }
    }
    
    public E getNext(final String keyName) throws IOException, ExecutionException {
        return this.getAtMost(keyName, 1).get(0);
    }
    
    public void drain(final String keyName) {
        try {
            this.keyQueues.get(keyName).clear();
        }
        catch (final ExecutionException ex) {}
    }
    
    public int getSize(final String keyName) throws ExecutionException {
        return this.keyQueues.get(keyName).size();
    }
    
    public List<E> getAtMost(final String keyName, final int num) throws IOException, ExecutionException {
        final LinkedBlockingQueue<E> keyQueue = this.keyQueues.get(keyName);
        final LinkedList<E> ekvs = new LinkedList<E>();
        try {
            for (int i = 0; i < num; ++i) {
                final E val = keyQueue.poll();
                if (val == null) {
                    int numToFill = 0;
                    switch (this.policy) {
                        case ATLEAST_ONE: {
                            numToFill = ((ekvs.size() < 1) ? 1 : 0);
                            break;
                        }
                        case LOW_WATERMARK: {
                            numToFill = Math.min(num, (int)(this.lowWatermark * this.numValues)) - ekvs.size();
                            break;
                        }
                        case ALL: {
                            numToFill = num - ekvs.size();
                            break;
                        }
                    }
                    if (numToFill > 0) {
                        this.refiller.fillQueueForKey(keyName, ekvs, numToFill);
                    }
                    if (i <= (int)(this.lowWatermark * this.numValues)) {
                        this.submitRefillTask(keyName, keyQueue);
                    }
                    return ekvs;
                }
                ekvs.add(val);
            }
        }
        catch (final Exception e) {
            throw new IOException("Exeption while contacting value generator ", e);
        }
        return ekvs;
    }
    
    private void submitRefillTask(final String keyName, final Queue<E> keyQueue) throws InterruptedException {
        if (!this.executorThreadsStarted) {
            synchronized (this) {
                if (!this.executorThreadsStarted) {
                    this.executor.prestartAllCoreThreads();
                    this.executorThreadsStarted = true;
                }
            }
        }
        this.queue.put(new NamedRunnable(keyName) {
            @Override
            public void run() {
                final int cacheSize = ValueQueue.this.numValues;
                final int threshold = (int)(ValueQueue.this.lowWatermark * cacheSize);
                try {
                    if (keyQueue.size() < threshold) {
                        ValueQueue.this.refiller.fillQueueForKey(this.name, keyQueue, cacheSize - keyQueue.size());
                    }
                }
                catch (final Exception e) {
                    throw new RuntimeException(e);
                }
            }
        });
    }
    
    public void shutdown() {
        this.executor.shutdownNow();
    }
    
    static {
        REFILL_THREAD = ValueQueue.class.getName() + "_thread";
    }
    
    private abstract static class NamedRunnable implements Runnable
    {
        final String name;
        
        private NamedRunnable(final String keyName) {
            this.name = keyName;
        }
    }
    
    private static class UniqueKeyBlockingQueue extends LinkedBlockingQueue<Runnable>
    {
        private static final long serialVersionUID = -2152747693695890371L;
        private HashSet<String> keysInProgress;
        
        private UniqueKeyBlockingQueue() {
            this.keysInProgress = new HashSet<String>();
        }
        
        @Override
        public synchronized void put(final Runnable e) throws InterruptedException {
            if (this.keysInProgress.add(((NamedRunnable)e).name)) {
                super.put(e);
            }
        }
        
        @Override
        public Runnable take() throws InterruptedException {
            final Runnable k = super.take();
            if (k != null) {
                this.keysInProgress.remove(((NamedRunnable)k).name);
            }
            return k;
        }
        
        @Override
        public Runnable poll(final long timeout, final TimeUnit unit) throws InterruptedException {
            final Runnable k = super.poll(timeout, unit);
            if (k != null) {
                this.keysInProgress.remove(((NamedRunnable)k).name);
            }
            return k;
        }
    }
    
    public enum SyncGenerationPolicy
    {
        ATLEAST_ONE, 
        LOW_WATERMARK, 
        ALL;
    }
    
    public interface QueueRefiller<E>
    {
        void fillQueueForKey(final String p0, final Queue<E> p1, final int p2) throws IOException;
    }
}
