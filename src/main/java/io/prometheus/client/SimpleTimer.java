// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

public class SimpleTimer
{
    private final long start;
    static TimeProvider defaultTimeProvider;
    private final TimeProvider timeProvider;
    
    SimpleTimer(final TimeProvider timeProvider) {
        this.timeProvider = timeProvider;
        this.start = timeProvider.nanoTime();
    }
    
    public SimpleTimer() {
        this(SimpleTimer.defaultTimeProvider);
    }
    
    public double elapsedSeconds() {
        return elapsedSecondsFromNanos(this.start, this.timeProvider.nanoTime());
    }
    
    public static double elapsedSecondsFromNanos(final long startNanos, final long endNanos) {
        return (endNanos - startNanos) / 1.0E9;
    }
    
    static {
        SimpleTimer.defaultTimeProvider = new TimeProvider();
    }
    
    static class TimeProvider
    {
        long nanoTime() {
            return System.nanoTime();
        }
    }
}
