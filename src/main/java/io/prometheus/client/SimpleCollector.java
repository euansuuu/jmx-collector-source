// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

import java.util.Iterator;
import java.util.concurrent.ConcurrentHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.ConcurrentMap;
import java.util.List;

public abstract class SimpleCollector<Child> extends Collector
{
    protected final String fullname;
    protected final String help;
    protected final String unit;
    protected final List<String> labelNames;
    protected final ConcurrentMap<List<String>, Child> children;
    protected Child noLabelsChild;
    
    public Child labels(final String... labelValues) {
        if (labelValues.length != this.labelNames.size()) {
            throw new IllegalArgumentException("Incorrect number of labels.");
        }
        for (final String label : labelValues) {
            if (label == null) {
                throw new IllegalArgumentException("Label cannot be null.");
            }
        }
        final List<String> key = Arrays.asList(labelValues);
        final Child c = this.children.get(key);
        if (c != null) {
            return c;
        }
        final Child c2 = this.newChild();
        final Child tmp = this.children.putIfAbsent(key, c2);
        return (tmp == null) ? c2 : tmp;
    }
    
    public void remove(final String... labelValues) {
        this.children.remove(Arrays.asList(labelValues));
        this.initializeNoLabelsChild();
    }
    
    public void clear() {
        this.children.clear();
        this.initializeNoLabelsChild();
    }
    
    protected void initializeNoLabelsChild() {
        if (this.labelNames.size() == 0) {
            this.noLabelsChild = this.labels(new String[0]);
        }
    }
    
    public <T extends Collector> T setChild(final Child child, final String... labelValues) {
        if (labelValues.length != this.labelNames.size()) {
            throw new IllegalArgumentException("Incorrect number of labels.");
        }
        this.children.put(Arrays.asList(labelValues), child);
        return (T)this;
    }
    
    protected abstract Child newChild();
    
    protected List<MetricFamilySamples> familySamplesList(final Type type, final List<MetricFamilySamples.Sample> samples) {
        final MetricFamilySamples mfs = new MetricFamilySamples(this.fullname, this.unit, type, this.help, samples);
        final List<MetricFamilySamples> mfsList = new ArrayList<MetricFamilySamples>(1);
        mfsList.add(mfs);
        return mfsList;
    }
    
    protected SimpleCollector(final Builder b) {
        this.children = new ConcurrentHashMap<List<String>, Child>();
        if (b.name.isEmpty()) {
            throw new IllegalStateException("Name hasn't been set.");
        }
        String name = b.name;
        if (!b.subsystem.isEmpty()) {
            name = b.subsystem + '_' + name;
        }
        if (!b.namespace.isEmpty()) {
            name = b.namespace + '_' + name;
        }
        this.unit = b.unit;
        if (!this.unit.isEmpty() && !name.endsWith("_" + this.unit)) {
            name = name + "_" + this.unit;
        }
        Collector.checkMetricName(this.fullname = name);
        if (b.help != null && b.help.isEmpty()) {
            throw new IllegalStateException("Help hasn't been set.");
        }
        this.help = b.help;
        this.labelNames = Arrays.asList(b.labelNames);
        for (final String n : this.labelNames) {
            Collector.checkMetricLabelName(n);
        }
        if (!b.dontInitializeNoLabelsChild) {
            this.initializeNoLabelsChild();
        }
    }
    
    public abstract static class Builder<B extends Builder<B, C>, C extends SimpleCollector>
    {
        String namespace;
        String subsystem;
        String name;
        String fullname;
        String unit;
        String help;
        String[] labelNames;
        boolean dontInitializeNoLabelsChild;
        
        public Builder() {
            this.namespace = "";
            this.subsystem = "";
            this.name = "";
            this.fullname = "";
            this.unit = "";
            this.help = "";
            this.labelNames = new String[0];
        }
        
        public B name(final String name) {
            this.name = name;
            return (B)this;
        }
        
        public B subsystem(final String subsystem) {
            this.subsystem = subsystem;
            return (B)this;
        }
        
        public B namespace(final String namespace) {
            this.namespace = namespace;
            return (B)this;
        }
        
        public B unit(final String unit) {
            this.unit = unit;
            return (B)this;
        }
        
        public B help(final String help) {
            this.help = help;
            return (B)this;
        }
        
        public B labelNames(final String... labelNames) {
            this.labelNames = labelNames;
            return (B)this;
        }
        
        public abstract C create();
        
        public C register() {
            return this.register(CollectorRegistry.defaultRegistry);
        }
        
        public C register(final CollectorRegistry registry) {
            final C sc = this.create();
            registry.register(sc);
            return sc;
        }
    }
}
