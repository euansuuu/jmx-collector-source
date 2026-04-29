// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.util.concurrent;

import com.google.common.base.Preconditions;
import javax.annotation.concurrent.GuardedBy;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;
import com.google.common.base.Throwables;
import java.util.logging.Level;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Future;
import java.util.logging.Logger;
import com.google.common.annotations.Beta;

@Beta
public abstract class AbstractScheduledService implements Service
{
    private static final Logger logger;
    private final AbstractService delegate;
    
    public AbstractScheduledService() {
        this.delegate = new AbstractService() {
            private volatile Future<?> runningTask;
            private volatile ScheduledExecutorService executorService;
            private final ReentrantLock lock = new ReentrantLock();
            private final Runnable task = new Runnable() {
                public void run() {
                    AbstractService.this.lock.lock();
                    try {
                        AbstractScheduledService.this.runOneIteration();
                    }
                    catch (final Throwable t) {
                        try {
                            AbstractScheduledService.this.shutDown();
                        }
                        catch (final Exception ignored) {
                            AbstractScheduledService.logger.log(Level.WARNING, "Error while attempting to shut down the service after failure.", ignored);
                        }
                        AbstractService.this.notifyFailed(t);
                        throw Throwables.propagate(t);
                    }
                    finally {
                        AbstractService.this.lock.unlock();
                    }
                }
            };
            
            @Override
            protected final void doStart() {
                (this.executorService = AbstractScheduledService.this.executor()).execute(new Runnable() {
                    public void run() {
                        AbstractService.this.lock.lock();
                        try {
                            AbstractScheduledService.this.startUp();
                            AbstractService.this.runningTask = AbstractScheduledService.this.scheduler().schedule(AbstractScheduledService.this.delegate, AbstractService.this.executorService, AbstractService.this.task);
                            AbstractService.this.notifyStarted();
                        }
                        catch (final Throwable t) {
                            AbstractService.this.notifyFailed(t);
                            throw Throwables.propagate(t);
                        }
                        finally {
                            AbstractService.this.lock.unlock();
                        }
                    }
                });
            }
            
            @Override
            protected final void doStop() {
                this.runningTask.cancel(false);
                this.executorService.execute(new Runnable() {
                    public void run() {
                        try {
                            AbstractService.this.lock.lock();
                            try {
                                if (AbstractService.this.state() != State.STOPPING) {
                                    return;
                                }
                                AbstractScheduledService.this.shutDown();
                            }
                            finally {
                                AbstractService.this.lock.unlock();
                            }
                            AbstractService.this.notifyStopped();
                        }
                        catch (final Throwable t) {
                            AbstractService.this.notifyFailed(t);
                            throw Throwables.propagate(t);
                        }
                    }
                });
            }
        };
    }
    
    protected abstract void runOneIteration() throws Exception;
    
    protected abstract void startUp() throws Exception;
    
    protected abstract void shutDown() throws Exception;
    
    protected abstract Scheduler scheduler();
    
    protected ScheduledExecutorService executor() {
        return Executors.newSingleThreadScheduledExecutor();
    }
    
    @Override
    public String toString() {
        return this.getClass().getSimpleName() + " [" + this.state() + "]";
    }
    
    public final ListenableFuture<State> start() {
        return this.delegate.start();
    }
    
    public final State startAndWait() {
        return this.delegate.startAndWait();
    }
    
    public final boolean isRunning() {
        return this.delegate.isRunning();
    }
    
    public final State state() {
        return this.delegate.state();
    }
    
    public final ListenableFuture<State> stop() {
        return this.delegate.stop();
    }
    
    public final State stopAndWait() {
        return this.delegate.stopAndWait();
    }
    
    static {
        logger = Logger.getLogger(AbstractScheduledService.class.getName());
    }
    
    public abstract static class Scheduler
    {
        public static Scheduler newFixedDelaySchedule(final long initialDelay, final long delay, final TimeUnit unit) {
            return new Scheduler() {
                public Future<?> schedule(final AbstractService service, final ScheduledExecutorService executor, final Runnable task) {
                    return executor.scheduleWithFixedDelay(task, initialDelay, delay, unit);
                }
            };
        }
        
        public static Scheduler newFixedRateSchedule(final long initialDelay, final long period, final TimeUnit unit) {
            return new Scheduler() {
                public Future<?> schedule(final AbstractService service, final ScheduledExecutorService executor, final Runnable task) {
                    return executor.scheduleAtFixedRate(task, initialDelay, period, unit);
                }
            };
        }
        
        abstract Future<?> schedule(final AbstractService p0, final ScheduledExecutorService p1, final Runnable p2);
        
        private Scheduler() {
        }
    }
    
    @Beta
    public abstract static class CustomScheduler extends Scheduler
    {
        @Override
        final Future<?> schedule(final AbstractService service, final ScheduledExecutorService executor, final Runnable runnable) {
            final ReschedulableCallable task = new ReschedulableCallable(service, executor, runnable);
            task.reschedule();
            return task;
        }
        
        protected abstract Schedule getNextSchedule() throws Exception;
        
        private class ReschedulableCallable extends ForwardingFuture<Void> implements Callable<Void>
        {
            private final Runnable wrappedRunnable;
            private final ScheduledExecutorService executor;
            private final AbstractService service;
            private final ReentrantLock lock;
            @GuardedBy("lock")
            private Future<Void> currentFuture;
            
            ReschedulableCallable(final AbstractService service, final ScheduledExecutorService executor, final Runnable runnable) {
                this.lock = new ReentrantLock();
                this.wrappedRunnable = runnable;
                this.executor = executor;
                this.service = service;
            }
            
            public Void call() throws Exception {
                this.wrappedRunnable.run();
                this.reschedule();
                return null;
            }
            
            public void reschedule() {
                this.lock.lock();
                try {
                    if (this.currentFuture == null || !this.currentFuture.isCancelled()) {
                        final Schedule schedule = CustomScheduler.this.getNextSchedule();
                        this.currentFuture = (Future<Void>)this.executor.schedule((Callable<Object>)this, schedule.delay, schedule.unit);
                    }
                }
                catch (final Throwable e) {
                    this.service.notifyFailed(e);
                }
                finally {
                    this.lock.unlock();
                }
            }
            
            @Override
            public boolean cancel(final boolean mayInterruptIfRunning) {
                this.lock.lock();
                try {
                    return this.currentFuture.cancel(mayInterruptIfRunning);
                }
                finally {
                    this.lock.unlock();
                }
            }
            
            @Override
            protected Future<Void> delegate() {
                throw new UnsupportedOperationException("Only cancel is supported by this future");
            }
        }
        
        @Beta
        protected static final class Schedule
        {
            private final long delay;
            private final TimeUnit unit;
            
            public Schedule(final long delay, final TimeUnit unit) {
                this.delay = delay;
                this.unit = Preconditions.checkNotNull(unit);
            }
        }
    }
}
