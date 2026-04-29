// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Collections;
import java.util.Collection;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Iterator;
import java.util.Set;

public class Enumeration extends SimpleCollector<Child> implements Describable
{
    private final Set<String> states;
    
    Enumeration(final Builder b) {
        super(b);
        for (final String label : this.labelNames) {
            if (label.equals(this.fullname)) {
                throw new IllegalStateException("Enumeration cannot have a label named the same as its metric name.");
            }
        }
        this.states = b.states;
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
        return new Child((Set)this.states);
    }
    
    public void state(final String s) {
        ((Child)this.noLabelsChild).state(s);
    }
    
    public void state(final Enum e) {
        ((Child)this.noLabelsChild).state(e);
    }
    
    public String get() {
        return ((Child)this.noLabelsChild).get();
    }
    
    @Override
    public List<MetricFamilySamples> collect() {
        final List<MetricFamilySamples.Sample> samples = new ArrayList<MetricFamilySamples.Sample>();
        for (final Map.Entry<List<String>, Child> c : this.children.entrySet()) {
            final String v = c.getValue().get();
            final List<String> labelNamesWithState = new ArrayList<String>(this.labelNames);
            labelNamesWithState.add(this.fullname);
            for (final String s : this.states) {
                final List<String> labelValuesWithState = new ArrayList<String>(c.getKey());
                labelValuesWithState.add(s);
                samples.add(new MetricFamilySamples.Sample(this.fullname, labelNamesWithState, labelValuesWithState, s.equals(v) ? 1.0 : 0.0));
            }
        }
        return this.familySamplesList(Type.STATE_SET, samples);
    }
    
    @Override
    public List<MetricFamilySamples> describe() {
        return Collections.singletonList(new MetricFamilySamples(this.fullname, Type.STATE_SET, this.help, Collections.emptyList()));
    }
    
    public static class Builder extends SimpleCollector.Builder<Builder, Enumeration>
    {
        private Set<String> states;
        
        public Builder states(final String... s) {
            if (s.length == 0) {
                throw new IllegalArgumentException("There must be at least one state");
            }
            (this.states = new LinkedHashSet<String>()).addAll(Arrays.asList(s));
            return this;
        }
        
        public Builder states(final Class e) {
            final Object[] vals = e.getEnumConstants();
            final String[] s = new String[vals.length];
            for (int i = 0; i < vals.length; ++i) {
                s[i] = ((Enum)vals[i]).name();
            }
            return this.states(s);
        }
        
        @Override
        public Enumeration create() {
            if (this.states == null) {
                throw new IllegalStateException("Enumeration states must be specified.");
            }
            if (!this.unit.isEmpty()) {
                throw new IllegalStateException("Enumeration metrics cannot have a unit.");
            }
            this.dontInitializeNoLabelsChild = true;
            return new Enumeration(this);
        }
    }
    
    public static class Child
    {
        private String value;
        private final Set<String> states;
        
        private Child(final Set<String> states) {
            this.states = states;
            this.value = states.iterator().next();
        }
        
        public void state(final String s) {
            if (!this.states.contains(s)) {
                throw new IllegalArgumentException("Unknown state " + s);
            }
            this.value = s;
        }
        
        public void state(final Enum e) {
            this.state(e.name());
        }
        
        public String get() {
            return this.value;
        }
    }
}
