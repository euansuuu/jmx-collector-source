// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

import io.prometheus.client.exemplars.ExemplarConfig;
import java.util.concurrent.atomic.AtomicReference;
import io.prometheus.client.exemplars.Exemplar;
import java.io.Closeable;
import java.util.Collections;
import java.util.Iterator;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.Map;
import io.prometheus.client.exemplars.HistogramExemplarSampler;

public class Histogram extends SimpleCollector<Child> implements Describable
{
    private final double[] buckets;
    private final Boolean exemplarsEnabled;
    private final HistogramExemplarSampler exemplarSampler;
    
    Histogram(final Builder b) {
        super(b);
        this.exemplarsEnabled = b.exemplarsEnabled;
        this.exemplarSampler = b.exemplarSampler;
        this.buckets = b.buckets;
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
        return new Child(this.buckets, this.exemplarsEnabled, this.exemplarSampler);
    }
    
    public void observe(final double amt) {
        ((Child)this.noLabelsChild).observe(amt);
    }
    
    public void observeWithExemplar(final double amt, final String... exemplarLabels) {
        ((Child)this.noLabelsChild).observeWithExemplar(amt, exemplarLabels);
    }
    
    public void observeWithExemplar(final double amt, final Map<String, String> exemplarLabels) {
        ((Child)this.noLabelsChild).observeWithExemplar(amt, exemplarLabels);
    }
    
    public Timer startTimer() {
        return ((Child)this.noLabelsChild).startTimer();
    }
    
    public double time(final Runnable timeable) {
        return ((Child)this.noLabelsChild).time(timeable);
    }
    
    public double timeWithExemplar(final Runnable timeable, final String... exemplarLabels) {
        return ((Child)this.noLabelsChild).timeWithExemplar(timeable, exemplarLabels);
    }
    
    public double timeWithExemplar(final Runnable timeable, final Map<String, String> exemplarLabels) {
        return ((Child)this.noLabelsChild).timeWithExemplar(timeable, exemplarLabels);
    }
    
    public <E> E time(final Callable<E> timeable) {
        return ((Child)this.noLabelsChild).time(timeable);
    }
    
    public <E> E timeWithExemplar(final Callable<E> timeable, final String... exemplarLabels) {
        return ((Child)this.noLabelsChild).timeWithExemplar(timeable, exemplarLabels);
    }
    
    public <E> E timeWithExemplar(final Callable<E> timeable, final Map<String, String> exemplarLabels) {
        return ((Child)this.noLabelsChild).timeWithExemplar(timeable, exemplarLabels);
    }
    
    @Override
    public List<MetricFamilySamples> collect() {
        final List<MetricFamilySamples.Sample> samples = new ArrayList<MetricFamilySamples.Sample>();
        for (final Map.Entry<List<String>, Child> c : this.children.entrySet()) {
            final Child.Value v = c.getValue().get();
            final List<String> labelNamesWithLe = new ArrayList<String>(this.labelNames);
            labelNamesWithLe.add("le");
            for (int i = 0; i < v.buckets.length; ++i) {
                final List<String> labelValuesWithLe = new ArrayList<String>(c.getKey());
                labelValuesWithLe.add(Collector.doubleToGoString(this.buckets[i]));
                samples.add(new MetricFamilySamples.Sample(this.fullname + "_bucket", labelNamesWithLe, labelValuesWithLe, v.buckets[i], v.exemplars[i]));
            }
            samples.add(new MetricFamilySamples.Sample(this.fullname + "_count", this.labelNames, c.getKey(), v.buckets[this.buckets.length - 1]));
            samples.add(new MetricFamilySamples.Sample(this.fullname + "_sum", this.labelNames, c.getKey(), v.sum));
            samples.add(new MetricFamilySamples.Sample(this.fullname + "_created", this.labelNames, c.getKey(), v.created / 1000.0));
        }
        return this.familySamplesList(Type.HISTOGRAM, samples);
    }
    
    @Override
    public List<MetricFamilySamples> describe() {
        return Collections.singletonList(new MetricFamilySamples(this.fullname, Type.HISTOGRAM, this.help, Collections.emptyList()));
    }
    
    double[] getBuckets() {
        return this.buckets;
    }
    
    public static class Builder extends SimpleCollector.Builder<Builder, Histogram>
    {
        private Boolean exemplarsEnabled;
        private HistogramExemplarSampler exemplarSampler;
        private double[] buckets;
        
        public Builder() {
            this.exemplarsEnabled = null;
            this.exemplarSampler = null;
            this.buckets = new double[] { 0.005, 0.01, 0.025, 0.05, 0.075, 0.1, 0.25, 0.5, 0.75, 1.0, 2.5, 5.0, 7.5, 10.0 };
        }
        
        @Override
        public Histogram create() {
            for (int i = 0; i < this.buckets.length - 1; ++i) {
                if (this.buckets[i] >= this.buckets[i + 1]) {
                    throw new IllegalStateException("Histogram buckets must be in increasing order: " + this.buckets[i] + " >= " + this.buckets[i + 1]);
                }
            }
            if (this.buckets.length == 0) {
                throw new IllegalStateException("Histogram must have at least one bucket.");
            }
            for (final String label : this.labelNames) {
                if (label.equals("le")) {
                    throw new IllegalStateException("Histogram cannot have a label named 'le'.");
                }
            }
            if (this.buckets[this.buckets.length - 1] != Double.POSITIVE_INFINITY) {
                final double[] tmp = new double[this.buckets.length + 1];
                System.arraycopy(this.buckets, 0, tmp, 0, this.buckets.length);
                tmp[this.buckets.length] = Double.POSITIVE_INFINITY;
                this.buckets = tmp;
            }
            this.dontInitializeNoLabelsChild = true;
            return new Histogram(this);
        }
        
        public Builder buckets(final double... buckets) {
            this.buckets = buckets;
            return this;
        }
        
        public Builder linearBuckets(final double start, final double width, final int count) {
            this.buckets = new double[count];
            for (int i = 0; i < count; ++i) {
                this.buckets[i] = start + i * width;
            }
            return this;
        }
        
        public Builder exponentialBuckets(final double start, final double factor, final int count) {
            this.buckets = new double[count];
            for (int i = 0; i < count; ++i) {
                this.buckets[i] = start * Math.pow(factor, i);
            }
            return this;
        }
        
        public Builder withExemplarSampler(final HistogramExemplarSampler exemplarSampler) {
            if (exemplarSampler == null) {
                throw new NullPointerException();
            }
            this.exemplarSampler = exemplarSampler;
            return this.withExemplars();
        }
        
        public Builder withExemplars() {
            this.exemplarsEnabled = Boolean.TRUE;
            return this;
        }
        
        public Builder withoutExemplars() {
            this.exemplarsEnabled = Boolean.FALSE;
            return this;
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
            return this.observeDurationWithExemplar((String[])null);
        }
        
        public double observeDurationWithExemplar(final String... exemplarLabels) {
            final double elapsed = SimpleTimer.elapsedSecondsFromNanos(this.start, SimpleTimer.defaultTimeProvider.nanoTime());
            this.child.observeWithExemplar(elapsed, exemplarLabels);
            return elapsed;
        }
        
        public double observeDurationWithExemplar(final Map<String, String> exemplarLabels) {
            return this.observeDurationWithExemplar(Exemplar.mapToArray(exemplarLabels));
        }
        
        @Override
        public void close() {
            this.observeDuration();
        }
    }
    
    public static class Child
    {
        private final ArrayList<AtomicReference<Exemplar>> exemplars;
        private final Boolean exemplarsEnabled;
        private final HistogramExemplarSampler exemplarSampler;
        private final double[] upperBounds;
        private final DoubleAdder[] cumulativeCounts;
        private final DoubleAdder sum;
        private final long created;
        
        public double time(final Runnable timeable) {
            return this.timeWithExemplar(timeable, (String[])null);
        }
        
        public double timeWithExemplar(final Runnable timeable, final String... exemplarLabels) {
            final Timer timer = this.startTimer();
            double elapsed;
            try {
                timeable.run();
            }
            finally {
                elapsed = timer.observeDurationWithExemplar(exemplarLabels);
            }
            return elapsed;
        }
        
        public double timeWithExemplar(final Runnable timeable, final Map<String, String> exemplarLabels) {
            return this.timeWithExemplar(timeable, Exemplar.mapToArray(exemplarLabels));
        }
        
        public <E> E time(final Callable<E> timeable) {
            return this.timeWithExemplar(timeable, (String[])null);
        }
        
        public <E> E timeWithExemplar(final Callable<E> timeable, final String... exemplarLabels) {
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
                timer.observeDurationWithExemplar(exemplarLabels);
            }
        }
        
        public <E> E timeWithExemplar(final Callable<E> timeable, final Map<String, String> exemplarLabels) {
            return this.timeWithExemplar(timeable, Exemplar.mapToArray(exemplarLabels));
        }
        
        private Child(final double[] buckets, final Boolean exemplarsEnabled, final HistogramExemplarSampler exemplarSampler) {
            this.sum = new DoubleAdder();
            this.created = System.currentTimeMillis();
            this.upperBounds = buckets;
            this.exemplarsEnabled = exemplarsEnabled;
            this.exemplarSampler = exemplarSampler;
            this.exemplars = new ArrayList<AtomicReference<Exemplar>>(buckets.length);
            this.cumulativeCounts = new DoubleAdder[buckets.length];
            for (int i = 0; i < buckets.length; ++i) {
                this.cumulativeCounts[i] = new DoubleAdder();
                this.exemplars.add(new AtomicReference<Exemplar>());
            }
        }
        
        public void observe(final double amt) {
            this.observeWithExemplar(amt, (String[])null);
        }
        
        public void observeWithExemplar(final double amt, final String... exemplarLabels) {
            final Exemplar exemplar = (exemplarLabels == null) ? null : new Exemplar(amt, System.currentTimeMillis(), exemplarLabels);
            for (int i = 0; i < this.upperBounds.length; ++i) {
                if (amt <= this.upperBounds[i]) {
                    this.cumulativeCounts[i].add(1.0);
                    this.updateExemplar(amt, i, exemplar);
                    break;
                }
            }
            this.sum.add(amt);
        }
        
        public void observeWithExemplar(final double amt, final Map<String, String> exemplarLabels) {
            this.observeWithExemplar(amt, Exemplar.mapToArray(exemplarLabels));
        }
        
        private void updateExemplar(final double amt, final int i, final Exemplar userProvidedExemplar) {
            final AtomicReference<Exemplar> exemplar = this.exemplars.get(i);
            final double bucketFrom = (i == 0) ? Double.NEGATIVE_INFINITY : this.upperBounds[i - 1];
            final double bucketTo = this.upperBounds[i];
            Exemplar prev;
            Exemplar next;
            do {
                prev = exemplar.get();
                if (userProvidedExemplar != null) {
                    next = userProvidedExemplar;
                }
                else {
                    next = this.sampleNextExemplar(amt, bucketFrom, bucketTo, prev);
                }
                if (next == null || next == prev) {
                    return;
                }
            } while (!exemplar.compareAndSet(prev, next));
        }
        
        private Exemplar sampleNextExemplar(final double amt, final double bucketFrom, final double bucketTo, final Exemplar prev) {
            if (Boolean.FALSE.equals(this.exemplarsEnabled)) {
                return null;
            }
            if (this.exemplarSampler != null) {
                return this.exemplarSampler.sample(amt, bucketFrom, bucketTo, prev);
            }
            if (Boolean.TRUE.equals(this.exemplarsEnabled) || ExemplarConfig.isExemplarsEnabled()) {
                final HistogramExemplarSampler exemplarSampler = ExemplarConfig.getHistogramExemplarSampler();
                if (exemplarSampler != null) {
                    return exemplarSampler.sample(amt, bucketFrom, bucketTo, prev);
                }
            }
            return null;
        }
        
        public Timer startTimer() {
            return new Timer(this, SimpleTimer.defaultTimeProvider.nanoTime());
        }
        
        public Value get() {
            final double[] buckets = new double[this.cumulativeCounts.length];
            final Exemplar[] exemplars = new Exemplar[this.cumulativeCounts.length];
            double acc = 0.0;
            for (int i = 0; i < this.cumulativeCounts.length; ++i) {
                acc += this.cumulativeCounts[i].sum();
                buckets[i] = acc;
                exemplars[i] = this.exemplars.get(i).get();
            }
            return new Value(this.sum.sum(), buckets, exemplars, this.created);
        }
        
        public static class Value
        {
            public final double sum;
            public final double[] buckets;
            public final Exemplar[] exemplars;
            public final long created;
            
            public Value(final double sum, final double[] buckets, final Exemplar[] exemplars, final long created) {
                this.sum = sum;
                this.buckets = buckets;
                this.exemplars = exemplars;
                this.created = created;
            }
        }
    }
}
