// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.ipc;

import org.apache.hadoop.metrics2.util.MBeans;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import org.apache.commons.logging.LogFactory;
import com.google.common.annotations.VisibleForTesting;
import java.util.Collection;
import org.apache.commons.lang.NotImplementedException;
import java.util.Iterator;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.LinkedBlockingQueue;
import org.apache.hadoop.conf.Configuration;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.ArrayList;
import org.apache.commons.logging.Log;
import java.util.concurrent.BlockingQueue;
import java.util.AbstractQueue;

public class FairCallQueue<E extends Schedulable> extends AbstractQueue<E> implements BlockingQueue<E>
{
    public static final int IPC_CALLQUEUE_PRIORITY_LEVELS_DEFAULT = 4;
    public static final String IPC_CALLQUEUE_PRIORITY_LEVELS_KEY = "faircallqueue.priority-levels";
    public static final Log LOG;
    private final ArrayList<BlockingQueue<E>> queues;
    private final ReentrantLock takeLock;
    private final Condition notEmpty;
    private RpcScheduler scheduler;
    private RpcMultiplexer multiplexer;
    private final ArrayList<AtomicLong> overflowedCalls;
    
    private void signalNotEmpty() {
        this.takeLock.lock();
        try {
            this.notEmpty.signal();
        }
        finally {
            this.takeLock.unlock();
        }
    }
    
    public FairCallQueue(final int capacity, final String ns, final Configuration conf) {
        this.takeLock = new ReentrantLock();
        this.notEmpty = this.takeLock.newCondition();
        final int numQueues = parseNumQueues(ns, conf);
        FairCallQueue.LOG.info("FairCallQueue is in use with " + numQueues + " queues.");
        this.queues = new ArrayList<BlockingQueue<E>>(numQueues);
        this.overflowedCalls = new ArrayList<AtomicLong>(numQueues);
        for (int i = 0; i < numQueues; ++i) {
            this.queues.add(new LinkedBlockingQueue<E>(capacity));
            this.overflowedCalls.add(new AtomicLong(0L));
        }
        this.scheduler = new DecayRpcScheduler(numQueues, ns, conf);
        this.multiplexer = new WeightedRoundRobinMultiplexer(numQueues, ns, conf);
        final MetricsProxy mp = MetricsProxy.getInstance(ns);
        mp.setDelegate(this);
    }
    
    private static int parseNumQueues(final String ns, final Configuration conf) {
        final int retval = conf.getInt(ns + "." + "faircallqueue.priority-levels", 4);
        if (retval < 1) {
            throw new IllegalArgumentException("numQueues must be at least 1");
        }
        return retval;
    }
    
    private BlockingQueue<E> getFirstNonEmptyQueue(final int startIdx) {
        for (int numQueues = this.queues.size(), i = 0; i < numQueues; ++i) {
            final int idx = (i + startIdx) % numQueues;
            final BlockingQueue<E> queue = this.queues.get(idx);
            if (queue.size() != 0) {
                return queue;
            }
        }
        return null;
    }
    
    @Override
    public void put(final E e) throws InterruptedException {
        int priorityLevel = this.scheduler.getPriorityLevel(e);
        final int numLevels = this.queues.size();
        while (true) {
            final BlockingQueue<E> q = this.queues.get(priorityLevel);
            final boolean res = q.offer(e);
            if (res) {
                break;
            }
            this.overflowedCalls.get(priorityLevel).getAndIncrement();
            if (++priorityLevel == numLevels) {
                this.queues.get(priorityLevel - 1).put(e);
                break;
            }
        }
        this.signalNotEmpty();
    }
    
    @Override
    public boolean offer(final E e, final long timeout, final TimeUnit unit) throws InterruptedException {
        final int priorityLevel = this.scheduler.getPriorityLevel(e);
        final BlockingQueue<E> q = this.queues.get(priorityLevel);
        final boolean ret = q.offer(e, timeout, unit);
        this.signalNotEmpty();
        return ret;
    }
    
    @Override
    public boolean offer(final E e) {
        final int priorityLevel = this.scheduler.getPriorityLevel(e);
        final BlockingQueue<E> q = this.queues.get(priorityLevel);
        final boolean ret = q.offer(e);
        this.signalNotEmpty();
        return ret;
    }
    
    @Override
    public E take() throws InterruptedException {
        final int startIdx = this.multiplexer.getAndAdvanceCurrentIndex();
        this.takeLock.lockInterruptibly();
        try {
            E e;
            while (true) {
                final BlockingQueue<E> q = this.getFirstNonEmptyQueue(startIdx);
                if (q != null) {
                    e = q.poll();
                    if (e != null) {
                        break;
                    }
                }
                this.notEmpty.await();
            }
            return e;
        }
        finally {
            this.takeLock.unlock();
        }
    }
    
    @Override
    public E poll(final long timeout, final TimeUnit unit) throws InterruptedException {
        final int startIdx = this.multiplexer.getAndAdvanceCurrentIndex();
        long nanos = unit.toNanos(timeout);
        this.takeLock.lockInterruptibly();
        try {
            while (true) {
                final BlockingQueue<E> q = this.getFirstNonEmptyQueue(startIdx);
                if (q != null) {
                    final E e = q.poll();
                    if (e != null) {
                        return e;
                    }
                }
                if (nanos <= 0L) {
                    return null;
                }
                try {
                    nanos = this.notEmpty.awaitNanos(nanos);
                }
                catch (final InterruptedException ie) {
                    this.notEmpty.signal();
                    throw ie;
                }
            }
        }
        finally {
            this.takeLock.unlock();
        }
    }
    
    @Override
    public E poll() {
        final int startIdx = this.multiplexer.getAndAdvanceCurrentIndex();
        final BlockingQueue<E> q = this.getFirstNonEmptyQueue(startIdx);
        if (q == null) {
            return null;
        }
        return q.poll();
    }
    
    @Override
    public E peek() {
        final BlockingQueue<E> q = this.getFirstNonEmptyQueue(0);
        if (q == null) {
            return null;
        }
        return q.peek();
    }
    
    @Override
    public int size() {
        int size = 0;
        for (final BlockingQueue q : this.queues) {
            size += q.size();
        }
        return size;
    }
    
    @Override
    public Iterator<E> iterator() {
        throw new NotImplementedException();
    }
    
    @Override
    public int drainTo(final Collection<? super E> c, final int maxElements) {
        int sum = 0;
        for (final BlockingQueue<E> q : this.queues) {
            sum += q.drainTo(c, maxElements);
        }
        return sum;
    }
    
    @Override
    public int drainTo(final Collection<? super E> c) {
        int sum = 0;
        for (final BlockingQueue<E> q : this.queues) {
            sum += q.drainTo(c);
        }
        return sum;
    }
    
    @Override
    public int remainingCapacity() {
        int sum = 0;
        for (final BlockingQueue q : this.queues) {
            sum += q.remainingCapacity();
        }
        return sum;
    }
    
    public int[] getQueueSizes() {
        final int numQueues = this.queues.size();
        final int[] sizes = new int[numQueues];
        for (int i = 0; i < numQueues; ++i) {
            sizes[i] = this.queues.get(i).size();
        }
        return sizes;
    }
    
    public long[] getOverflowedCalls() {
        final int numQueues = this.queues.size();
        final long[] calls = new long[numQueues];
        for (int i = 0; i < numQueues; ++i) {
            calls[i] = this.overflowedCalls.get(i).get();
        }
        return calls;
    }
    
    @VisibleForTesting
    public void setScheduler(final RpcScheduler newScheduler) {
        this.scheduler = newScheduler;
    }
    
    @VisibleForTesting
    public void setMultiplexer(final RpcMultiplexer newMux) {
        this.multiplexer = newMux;
    }
    
    static {
        LOG = LogFactory.getLog(FairCallQueue.class);
    }
    
    private static final class MetricsProxy implements FairCallQueueMXBean
    {
        private static final HashMap<String, MetricsProxy> INSTANCES;
        private WeakReference<FairCallQueue> delegate;
        private int revisionNumber;
        
        private MetricsProxy(final String namespace) {
            this.revisionNumber = 0;
            MBeans.register(namespace, "FairCallQueue", this);
        }
        
        public static synchronized MetricsProxy getInstance(final String namespace) {
            MetricsProxy mp = MetricsProxy.INSTANCES.get(namespace);
            if (mp == null) {
                mp = new MetricsProxy(namespace);
                MetricsProxy.INSTANCES.put(namespace, mp);
            }
            return mp;
        }
        
        public void setDelegate(final FairCallQueue obj) {
            this.delegate = new WeakReference<FairCallQueue>(obj);
            ++this.revisionNumber;
        }
        
        @Override
        public int[] getQueueSizes() {
            final FairCallQueue obj = this.delegate.get();
            if (obj == null) {
                return new int[0];
            }
            return obj.getQueueSizes();
        }
        
        @Override
        public long[] getOverflowedCalls() {
            final FairCallQueue obj = this.delegate.get();
            if (obj == null) {
                return new long[0];
            }
            return obj.getOverflowedCalls();
        }
        
        @Override
        public int getRevision() {
            return this.revisionNumber;
        }
        
        static {
            INSTANCES = new HashMap<String, MetricsProxy>();
        }
    }
}
