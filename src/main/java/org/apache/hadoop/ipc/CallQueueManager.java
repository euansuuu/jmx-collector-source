// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.ipc;

import org.apache.commons.logging.LogFactory;
import java.util.concurrent.TimeUnit;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import org.apache.hadoop.conf.Configuration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.commons.logging.Log;

public class CallQueueManager<E>
{
    public static final Log LOG;
    private final AtomicReference<BlockingQueue<E>> putRef;
    private final AtomicReference<BlockingQueue<E>> takeRef;
    
    static <E> Class<? extends BlockingQueue<E>> convertQueueClass(final Class<?> queneClass, final Class<E> elementClass) {
        return (Class<? extends BlockingQueue<E>>)queneClass;
    }
    
    public CallQueueManager(final Class<? extends BlockingQueue<E>> backingClass, final int maxQueueSize, final String namespace, final Configuration conf) {
        final BlockingQueue<E> bq = this.createCallQueueInstance(backingClass, maxQueueSize, namespace, conf);
        this.putRef = new AtomicReference<BlockingQueue<E>>(bq);
        this.takeRef = new AtomicReference<BlockingQueue<E>>(bq);
        CallQueueManager.LOG.info("Using callQueue " + backingClass);
    }
    
    private <T extends BlockingQueue<E>> T createCallQueueInstance(final Class<T> theClass, final int maxLen, final String ns, final Configuration conf) {
        try {
            final Constructor<T> ctor = theClass.getDeclaredConstructor(Integer.TYPE, String.class, Configuration.class);
            return ctor.newInstance(maxLen, ns, conf);
        }
        catch (final RuntimeException e) {
            throw e;
        }
        catch (final InvocationTargetException e2) {
            throw new RuntimeException(theClass.getName() + " could not be constructed.", e2.getCause());
        }
        catch (final Exception ex) {
            try {
                final Constructor<T> ctor = theClass.getDeclaredConstructor(Integer.TYPE);
                return ctor.newInstance(maxLen);
            }
            catch (final RuntimeException e) {
                throw e;
            }
            catch (final InvocationTargetException e2) {
                throw new RuntimeException(theClass.getName() + " could not be constructed.", e2.getCause());
            }
            catch (final Exception ex2) {
                try {
                    final Constructor<T> ctor = theClass.getDeclaredConstructor((Class<?>[])new Class[0]);
                    return ctor.newInstance(new Object[0]);
                }
                catch (final RuntimeException e) {
                    throw e;
                }
                catch (final InvocationTargetException e2) {
                    throw new RuntimeException(theClass.getName() + " could not be constructed.", e2.getCause());
                }
                catch (final Exception ex3) {
                    throw new RuntimeException(theClass.getName() + " could not be constructed.");
                }
            }
        }
    }
    
    public void put(final E e) throws InterruptedException {
        this.putRef.get().put(e);
    }
    
    public E take() throws InterruptedException {
        E e;
        for (e = null; e == null; e = this.takeRef.get().poll(1000L, TimeUnit.MILLISECONDS)) {}
        return e;
    }
    
    public int size() {
        return this.takeRef.get().size();
    }
    
    public synchronized void swapQueue(final Class<? extends BlockingQueue<E>> queueClassToUse, final int maxSize, final String ns, final Configuration conf) {
        final BlockingQueue<E> newQ = this.createCallQueueInstance(queueClassToUse, maxSize, ns, conf);
        final BlockingQueue<E> oldQ = this.putRef.get();
        this.putRef.set(newQ);
        while (!this.queueIsReallyEmpty(oldQ)) {}
        this.takeRef.set(newQ);
        CallQueueManager.LOG.info("Old Queue: " + this.stringRepr(oldQ) + ", " + "Replacement: " + this.stringRepr(newQ));
    }
    
    private boolean queueIsReallyEmpty(final BlockingQueue<?> q) {
        final boolean wasEmpty = q.isEmpty();
        try {
            Thread.sleep(10L);
        }
        catch (final InterruptedException ie) {
            return false;
        }
        return q.isEmpty() && wasEmpty;
    }
    
    private String stringRepr(final Object o) {
        return o.getClass().getName() + '@' + Integer.toHexString(o.hashCode());
    }
    
    static {
        LOG = LogFactory.getLog(CallQueueManager.class);
    }
}
