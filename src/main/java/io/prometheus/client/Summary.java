// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

import java.util.TreeMap;
import java.util.SortedMap;
import java.io.Closeable;
import java.util.concurrent.TimeUnit;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.Collections;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;

public class Summary extends SimpleCollector<Child> implements Describable
{
    final List<CKMSQuantiles.Quantile> quantiles;
    final long maxAgeSeconds;
    final int ageBuckets;
    
    Summary(final Builder b) {
        super(b);
        this.quantiles = Collections.unmodifiableList((List<? extends CKMSQuantiles.Quantile>)new ArrayList<CKMSQuantiles.Quantile>(b.quantiles));
        this.maxAgeSeconds = b.maxAgeSeconds;
        this.ageBuckets = b.ageBuckets;
        this.initializeNoLabelsChild();
    }
    
    public static Builder build(final String name, final String help) {
        return ((SimpleCollector.Builder<Builder, C>)((SimpleCollector.Builder<Builder, C>)new Builder()).name(name)).help(help);
    }
    
    public static Builder build() {
        return new Builder();
    }
    
    @Override
    protected Child newChild() {
        return new Child((List)this.quantiles, this.maxAgeSeconds, this.ageBuckets);
    }
    
    public void observe(final double amt) {
        ((Child)this.noLabelsChild).observe(amt);
    }
    
    public Timer startTimer() {
        return ((Child)this.noLabelsChild).startTimer();
    }
    
    public double time(final Runnable timeable) {
        return ((Child)this.noLabelsChild).time(timeable);
    }
    
    public <E> E time(final Callable<E> timeable) {
        return ((Child)this.noLabelsChild).time(timeable);
    }
    
    public Child.Value get() {
        return ((Child)this.noLabelsChild).get();
    }
    
    @Override
    public List<MetricFamilySamples> collect() {
        final List<MetricFamilySamples.Sample> samples = new ArrayList<MetricFamilySamples.Sample>();
        for (final Map.Entry<List<String>, Child> c : this.children.entrySet()) {
            final Child.Value v = c.getValue().get();
            final List<String> labelNamesWithQuantile = new ArrayList<String>(this.labelNames);
            labelNamesWithQuantile.add("quantile");
            for (final Map.Entry<Double, Double> q : v.quantiles.entrySet()) {
                final List<String> labelValuesWithQuantile = new ArrayList<String>(c.getKey());
                labelValuesWithQuantile.add(Collector.doubleToGoString(q.getKey()));
                samples.add(new MetricFamilySamples.Sample(this.fullname, labelNamesWithQuantile, labelValuesWithQuantile, q.getValue()));
            }
            samples.add(new MetricFamilySamples.Sample(this.fullname + "_count", this.labelNames, c.getKey(), v.count));
            samples.add(new MetricFamilySamples.Sample(this.fullname + "_sum", this.labelNames, c.getKey(), v.sum));
            samples.add(new MetricFamilySamples.Sample(this.fullname + "_created", this.labelNames, c.getKey(), v.created / 1000.0));
        }
        return this.familySamplesList(Type.SUMMARY, samples);
    }
    
    @Override
    public List<MetricFamilySamples> describe() {
        return (List<MetricFamilySamples>)Collections.singletonList(new SummaryMetricFamily(this.fullname, this.help, this.labelNames));
    }
    
    public static class Builder extends SimpleCollector.Builder<Builder, Summary>
    {
        private final List<CKMSQuantiles.Quantile> quantiles;
        private long maxAgeSeconds;
        private int ageBuckets;
        
        public Builder() {
            this.quantiles = new ArrayList<CKMSQuantiles.Quantile>();
            this.maxAgeSeconds = TimeUnit.MINUTES.toSeconds(10L);
            this.ageBuckets = 5;
        }
        
        public Builder quantile(final double quantile, final double error) {
            if (quantile < 0.0 || quantile > 1.0) {
                throw new IllegalArgumentException("Quantile " + quantile + " invalid: Expected number between 0.0 and 1.0.");
            }
            if (error < 0.0 || error > 1.0) {
                throw new IllegalArgumentException("Error " + error + " invalid: Expected number between 0.0 and 1.0.");
            }
            this.quantiles.add(new CKMSQuantiles.Quantile(quantile, error));
            return this;
        }
        
        public Builder maxAgeSeconds(final long maxAgeSeconds) {
            if (maxAgeSeconds <= 0L) {
                throw new IllegalArgumentException("maxAgeSeconds cannot be " + maxAgeSeconds);
            }
            this.maxAgeSeconds = maxAgeSeconds;
            return this;
        }
        
        public Builder ageBuckets(final int ageBuckets) {
            if (ageBuckets <= 0) {
                throw new IllegalArgumentException("ageBuckets cannot be " + ageBuckets);
            }
            this.ageBuckets = ageBuckets;
            return this;
        }
        
        @Override
        public Summary create() {
            for (final String label : this.labelNames) {
                if (label.equals("quantile")) {
                    throw new IllegalStateException("Summary cannot have a label named 'quantile'.");
                }
            }
            this.dontInitializeNoLabelsChild = true;
            return new Summary(this);
        }
    }
    
    public static class Timer implements Closeable
    {
        private final Child child;
        private final long start;
        
        private Timer(final Child child, final long start) {
            this.child = child;
            this.start = start;
        }
        
        public double observeDuration() {
            final double elapsed = SimpleTimer.elapsedSecondsFromNanos(this.start, SimpleTimer.defaultTimeProvider.nanoTime());
            this.child.observe(elapsed);
            return elapsed;
        }
        
        @Override
        public void close() {
            this.observeDuration();
        }
    }
    
    public static class Child
    {
        private final DoubleAdder count;
        private final DoubleAdder sum;
        private final List<CKMSQuantiles.Quantile> quantiles;
        private final TimeWindowQuantiles quantileValues;
        private final long created;
        
        public double time(final Runnable timeable) {
            final Timer timer = this.startTimer();
            double elapsed;
            try {
                timeable.run();
            }
            finally {
                elapsed = timer.observeDuration();
            }
            return elapsed;
        }
        
        public <E> E time(final Callable<E> timeable) {
            final Timer timer = this.startTimer();
            try {
                return timeable.call();
            }
            catch (final RuntimeException e) {
                throw e;
            }
            catch (final Exception e2) {
                throw new RuntimeException(e2);
            }
            finally {
                timer.observeDuration();
            }
        }
        
        private Child(final List<CKMSQuantiles.Quantile> quantiles, final long maxAgeSeconds, final int ageBuckets) {
            this.count = new DoubleAdder();
            this.sum = new DoubleAdder();
            this.created = System.currentTimeMillis();
            this.quantiles = quantiles;
            if (quantiles.size() > 0) {
                this.quantileValues = new TimeWindowQuantiles(quantiles.toArray(new CKMSQuantiles.Quantile[0]), maxAgeSeconds, ageBuckets);
            }
            else {
                this.quantileValues = null;
            }
        }
        
        public void observe(final double amt) {
            this.count.add(1.0);
            this.sum.add(amt);
            if (this.quantileValues != null) {
                this.quantileValues.insert(amt);
            }
        }
        
        public Timer startTimer() {
            return new Timer(this, SimpleTimer.defaultTimeProvider.nanoTime());
        }
        
        public Value get() {
            return new Value(this.count.sum(), this.sum.sum(), (List)this.quantiles, this.quantileValues, this.created);
        }
        
        public static class Value
        {
            public final double count;
            public final double sum;
            public final SortedMap<Double, Double> quantiles;
            public final long created;
            
            private Value(final double count, final double sum, final List<CKMSQuantiles.Quantile> quantiles, final TimeWindowQuantiles quantileValues, final long created) {
                this.count = count;
                this.sum = sum;
                this.quantiles = Collections.unmodifiableSortedMap((SortedMap<Double, ? extends Double>)this.snapshot(quantiles, quantileValues));
                this.created = created;
            }
            
            private SortedMap<Double, Double> snapshot(final List<CKMSQuantiles.Quantile> quantiles, final TimeWindowQuantiles quantileValues) {
                final SortedMap<Double, Double> result = new TreeMap<Double, Double>();
                for (final CKMSQuantiles.Quantile q : quantiles) {
                    result.put(q.quantile, quantileValues.get(q.quantile));
                }
                return result;
            }
        }
    }
}
