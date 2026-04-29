// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

import java.util.TreeMap;
import java.util.Collections;
import java.util.Iterator;
import java.util.Collection;
import java.util.ArrayList;
import java.util.Map;
import java.util.List;

public class Info extends SimpleCollector<Child> implements Describable
{
    Info(final Builder b) {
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
        return new Child((List)this.labelNames);
    }
    
    public void info(final String... v) {
        ((Child)this.noLabelsChild).info(v);
    }
    
    public void info(final Map<String, String> v) {
        ((Child)this.noLabelsChild).info(v);
    }
    
    public Map<String, String> get() {
        return ((Child)this.noLabelsChild).get();
    }
    
    @Override
    public List<MetricFamilySamples> collect() {
        final List<MetricFamilySamples.Sample> samples = new ArrayList<MetricFamilySamples.Sample>();
        for (final Map.Entry<List<String>, Child> c : this.children.entrySet()) {
            final Map<String, String> v = c.getValue().get();
            final List<String> names = new ArrayList<String>(this.labelNames);
            final List<String> values = new ArrayList<String>(c.getKey());
            for (final Map.Entry<String, String> l : v.entrySet()) {
                names.add(l.getKey());
                values.add(l.getValue());
            }
            samples.add(new MetricFamilySamples.Sample(this.fullname + "_info", names, values, 1.0));
        }
        return this.familySamplesList(Type.INFO, samples);
    }
    
    @Override
    public List<MetricFamilySamples> describe() {
        return Collections.singletonList(new MetricFamilySamples(this.fullname, Type.INFO, this.help, Collections.emptyList()));
    }
    
    public static class Builder extends SimpleCollector.Builder<Builder, Info>
    {
        @Override
        public Info create() {
            if (!this.unit.isEmpty()) {
                throw new IllegalStateException("Info metrics cannot have a unit.");
            }
            return new Info(this);
        }
    }
    
    public static class Child
    {
        private Map<String, String> value;
        private List<String> labelNames;
        
        private Child(final List<String> labelNames) {
            this.value = Collections.emptyMap();
            this.labelNames = labelNames;
        }
        
        public void info(final Map<String, String> v) {
            for (final String key : v.keySet()) {
                Collector.checkMetricLabelName(key);
            }
            for (final String label : this.labelNames) {
                if (v.containsKey(label)) {
                    throw new IllegalArgumentException("Info and its value cannot have the same label name.");
                }
            }
            this.value = v;
        }
        
        public void info(final String... v) {
            if (v.length % 2 != 0) {
                throw new IllegalArgumentException("An even number of arguments must be passed");
            }
            final Map<String, String> m = new TreeMap<String, String>();
            for (int i = 0; i < v.length; i += 2) {
                m.put(v[i], v[i + 1]);
            }
            this.info(m);
        }
        
        public Map<String, String> get() {
            return this.value;
        }
    }
}
