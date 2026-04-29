// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

import java.io.Closeable;
import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

public class Gauge extends SimpleCollector<Child> implements Describable
{
    Gauge(final Builder b) {
        super(b);
    }
    
    public static Builder build(final String name, final String help) {
        return ((SimpleCollector.Builder<Builder, C>)((SimpleCollector.Builder<Builder, C>)new Builder()).name(name)).help(help);
    }
    
    public static Builder build() {
        return new Builder();
    }
    
    @Override
    protected Child newChild() {
        return new Child();
    }
    
    public void inc() {
        this.inc(1.0);
    }
    
    public void inc(final double amt) {
        ((Child)this.noLabelsChild).inc(amt);
    }
    
    public void dec() {
        this.dec(1.0);
    }
    
    public void dec(final double amt) {
        ((Child)this.noLabelsChild).dec(amt);
    }
    
    public void set(final double val) {
        ((Child)this.noLabelsChild).set(val);
    }
    
    public void setToCurrentTime() {
        ((Child)this.noLabelsChild).setToCurrentTime();
    }
    
    public Timer startTimer() {
        return ((Child)this.noLabelsChild).startTimer();
    }
    
    public double setToTime(final Runnable timeable) {
        return ((Child)this.noLabelsChild).setToTime(timeable);
    }
    
    public <E> E setToTime(final Callable<E> timeable) {
        return ((Child)this.noLabelsChild).setToTime(timeable);
    }
    
    public double get() {
        return ((Child)this.noLabelsChild).get();
    }
    
    @Override
    public List<MetricFamilySamples> collect() {
        final List<MetricFamilySamples.Sample> samples = new ArrayList<MetricFamilySamples.Sample>(this.children.size());
        for (final Map.Entry<List<String>, Child> c : this.children.entrySet()) {
            samples.add(new MetricFamilySamples.Sample(this.fullname, this.labelNames, c.getKey(), c.getValue().get()));
        }
        return this.familySamplesList(Type.GAUGE, samples);
    }
    
    @Override
    public List<MetricFamilySamples> describe() {
        return (List<MetricFamilySamples>)Collections.singletonList(new GaugeMetricFamily(this.fullname, this.help, this.labelNames));
    }
    
    public static class Builder extends SimpleCollector.Builder<Builder, Gauge>
    {
        @Override
        public Gauge create() {
            return new Gauge(this);
        }
    }
    
    public static class Timer implements Closeable
    {
        private final Child child;
        private final long start;
        
        private Timer(final Child child) {
            this.child = child;
            this.start = Child.timeProvider.nanoTime();
        }
        
        public double setDuration() {
            final double elapsed = (Child.timeProvider.nanoTime() - this.start) / 1.0E9;
            this.child.set(elapsed);
            return elapsed;
        }
        
        @Override
        public void close() {
            this.setDuration();
        }
    }
    
    public static class Child
    {
        private final DoubleAdder value;
        static TimeProvider timeProvider;
        
        public Child() {
            this.value = new DoubleAdder();
        }
        
        public void inc() {
            this.inc(1.0);
        }
        
        public void inc(final double amt) {
            this.value.add(amt);
        }
        
        public void dec() {
            this.dec(1.0);
        }
        
        public void dec(final double amt) {
            this.value.add(-amt);
        }
        
        public void set(final double val) {
            this.value.set(val);
        }
        
        public void setToCurrentTime() {
            this.set(Child.timeProvider.currentTimeMillis() / 1000.0);
        }
        
        public Timer startTimer() {
            return new Timer(this);
        }
        
        public double setToTime(final Runnable timeable) {
            final Timer timer = this.startTimer();
            double elapsed;
            try {
                timeable.run();
            }
            finally {
                elapsed = timer.setDuration();
            }
            return elapsed;
        }
        
        public <E> E setToTime(final Callable<E> timeable) {
            final Timer timer = this.startTimer();
            try {
                return timeable.call();
            }
            catch (final Exception e) {
                throw new RuntimeException(e);
            }
            finally {
                timer.setDuration();
            }
        }
        
        public double get() {
            return this.value.sum();
        }
        
        static {
            Child.timeProvider = new TimeProvider();
        }
    }
    
    static class TimeProvider
    {
        long currentTimeMillis() {
            return System.currentTimeMillis();
        }
        
        long nanoTime() {
            return System.nanoTime();
        }
    }
}
