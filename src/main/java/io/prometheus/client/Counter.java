// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

import io.prometheus.client.exemplars.ExemplarConfig;
import io.prometheus.client.exemplars.Exemplar;
import java.util.concurrent.atomic.AtomicReference;
import java.util.Collections;
import java.util.Iterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import io.prometheus.client.exemplars.CounterExemplarSampler;

public class Counter extends SimpleCollector<Child> implements Describable
{
    private final Boolean exemplarsEnabled;
    private final CounterExemplarSampler exemplarSampler;
    
    Counter(final Builder b) {
        super(b);
        this.exemplarsEnabled = b.exemplarsEnabled;
        this.exemplarSampler = b.exemplarSampler;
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
        return new Child(this.exemplarsEnabled, this.exemplarSampler);
    }
    
    public void inc() {
        this.inc(1.0);
    }
    
    public void incWithExemplar(final String... exemplarLabels) {
        this.incWithExemplar(1.0, exemplarLabels);
    }
    
    public void incWithExemplar(final Map<String, String> exemplarLabels) {
        this.incWithExemplar(1.0, exemplarLabels);
    }
    
    public void inc(final double amt) {
        ((Child)this.noLabelsChild).inc(amt);
    }
    
    public void incWithExemplar(final double amt, final String... exemplarLabels) {
        ((Child)this.noLabelsChild).incWithExemplar(amt, exemplarLabels);
    }
    
    public void incWithExemplar(final double amt, final Map<String, String> exemplarLabels) {
        ((Child)this.noLabelsChild).incWithExemplar(amt, exemplarLabels);
    }
    
    public double get() {
        return ((Child)this.noLabelsChild).get();
    }
    
    @Override
    public List<MetricFamilySamples> collect() {
        final List<MetricFamilySamples.Sample> samples = new ArrayList<MetricFamilySamples.Sample>(this.children.size());
        for (final Map.Entry<List<String>, Child> c : this.children.entrySet()) {
            samples.add(new MetricFamilySamples.Sample(this.fullname + "_total", this.labelNames, c.getKey(), c.getValue().get(), c.getValue().getExemplar()));
            samples.add(new MetricFamilySamples.Sample(this.fullname + "_created", this.labelNames, c.getKey(), c.getValue().created() / 1000.0));
        }
        return this.familySamplesList(Type.COUNTER, samples);
    }
    
    @Override
    public List<MetricFamilySamples> describe() {
        return (List<MetricFamilySamples>)Collections.singletonList(new CounterMetricFamily(this.fullname, this.help, this.labelNames));
    }
    
    public static class Builder extends SimpleCollector.Builder<Builder, Counter>
    {
        private Boolean exemplarsEnabled;
        private CounterExemplarSampler exemplarSampler;
        
        public Builder() {
            this.exemplarsEnabled = null;
            this.exemplarSampler = null;
        }
        
        @Override
        public Counter create() {
            if (this.name.endsWith("_total")) {
                this.name = this.name.substring(0, this.name.length() - 6);
            }
            this.dontInitializeNoLabelsChild = true;
            return new Counter(this);
        }
        
        public Builder withExemplarSampler(final CounterExemplarSampler exemplarSampler) {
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
    
    public static class Child
    {
        private final DoubleAdder value;
        private final long created;
        private final Boolean exemplarsEnabled;
        private final CounterExemplarSampler exemplarSampler;
        private final AtomicReference<Exemplar> exemplar;
        
        public Child(final Boolean exemplarsEnabled, final CounterExemplarSampler exemplarSampler) {
            this.value = new DoubleAdder();
            this.created = System.currentTimeMillis();
            this.exemplar = new AtomicReference<Exemplar>();
            this.exemplarsEnabled = exemplarsEnabled;
            this.exemplarSampler = exemplarSampler;
        }
        
        public void inc() {
            this.inc(1.0);
        }
        
        public void incWithExemplar(final String... exemplarLabels) {
            this.incWithExemplar(1.0, exemplarLabels);
        }
        
        public void incWithExemplar(final Map<String, String> exemplarLabels) {
            this.incWithExemplar(1.0, exemplarLabels);
        }
        
        public void inc(final double amt) {
            this.incWithExemplar(amt, (String[])null);
        }
        
        public void incWithExemplar(final double amt, final String... exemplarLabels) {
            final Exemplar exemplar = (exemplarLabels == null) ? null : new Exemplar(amt, System.currentTimeMillis(), exemplarLabels);
            if (amt < 0.0) {
                throw new IllegalArgumentException("Amount to increment must be non-negative.");
            }
            this.value.add(amt);
            this.updateExemplar(amt, exemplar);
        }
        
        public void incWithExemplar(final double amt, final Map<String, String> exemplarLabels) {
            this.incWithExemplar(amt, Exemplar.mapToArray(exemplarLabels));
        }
        
        private void updateExemplar(final double amt, final Exemplar userProvidedExemplar) {
            Exemplar prev;
            Exemplar next;
            do {
                prev = this.exemplar.get();
                if (userProvidedExemplar == null) {
                    next = this.sampleNextExemplar(amt, prev);
                }
                else {
                    next = userProvidedExemplar;
                }
                if (next == null || next == prev) {
                    return;
                }
            } while (!this.exemplar.compareAndSet(prev, next));
        }
        
        private Exemplar sampleNextExemplar(final double amt, final Exemplar prev) {
            if (Boolean.FALSE.equals(this.exemplarsEnabled)) {
                return null;
            }
            if (this.exemplarSampler != null) {
                return this.exemplarSampler.sample(amt, prev);
            }
            if (Boolean.TRUE.equals(this.exemplarsEnabled) || ExemplarConfig.isExemplarsEnabled()) {
                final CounterExemplarSampler exemplarSampler = ExemplarConfig.getCounterExemplarSampler();
                if (exemplarSampler != null) {
                    return exemplarSampler.sample(amt, prev);
                }
            }
            return null;
        }
        
        public double get() {
            return this.value.sum();
        }
        
        private Exemplar getExemplar() {
            return this.exemplar.get();
        }
        
        public long created() {
            return this.created;
        }
    }
}
