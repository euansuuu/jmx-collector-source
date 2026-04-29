// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

import java.util.NoSuchElementException;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.Iterator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CollectorRegistry
{
    public static final CollectorRegistry defaultRegistry;
    private final Object namesCollectorsLock;
    private final Map<Collector, List<String>> collectorsToNames;
    private final Map<String, Collector> namesToCollectors;
    private final boolean autoDescribe;
    
    public CollectorRegistry() {
        this(false);
    }
    
    public CollectorRegistry(final boolean autoDescribe) {
        this.namesCollectorsLock = new Object();
        this.collectorsToNames = new HashMap<Collector, List<String>>();
        this.namesToCollectors = new HashMap<String, Collector>();
        this.autoDescribe = autoDescribe;
    }
    
    public void register(final Collector m) {
        final List<String> names = this.collectorNames(m);
        synchronized (this.namesCollectorsLock) {
            for (final String name : names) {
                if (this.namesToCollectors.containsKey(name)) {
                    throw new IllegalArgumentException("Collector already registered that provides name: " + name);
                }
            }
            for (final String name : names) {
                this.namesToCollectors.put(name, m);
            }
            this.collectorsToNames.put(m, names);
        }
    }
    
    public void unregister(final Collector m) {
        synchronized (this.namesCollectorsLock) {
            final List<String> names = this.collectorsToNames.remove(m);
            for (final String name : names) {
                this.namesToCollectors.remove(name);
            }
        }
    }
    
    public void clear() {
        synchronized (this.namesCollectorsLock) {
            this.collectorsToNames.clear();
            this.namesToCollectors.clear();
        }
    }
    
    private Set<Collector> collectors() {
        synchronized (this.namesCollectorsLock) {
            return new HashSet<Collector>(this.collectorsToNames.keySet());
        }
    }
    
    private List<String> collectorNames(final Collector m) {
        List<Collector.MetricFamilySamples> mfs;
        if (m instanceof Collector.Describable) {
            mfs = ((Collector.Describable)m).describe();
        }
        else if (this.autoDescribe) {
            mfs = m.collect();
        }
        else {
            mfs = Collections.emptyList();
        }
        final List<String> names = new ArrayList<String>();
        for (final Collector.MetricFamilySamples family : mfs) {
            switch (family.type) {
                case COUNTER: {
                    names.add(family.name + "_total");
                    names.add(family.name + "_created");
                    names.add(family.name);
                    continue;
                }
                case SUMMARY: {
                    names.add(family.name + "_count");
                    names.add(family.name + "_sum");
                    names.add(family.name + "_created");
                    names.add(family.name);
                    continue;
                }
                case HISTOGRAM: {
                    names.add(family.name + "_count");
                    names.add(family.name + "_sum");
                    names.add(family.name + "_bucket");
                    names.add(family.name + "_created");
                    names.add(family.name);
                    continue;
                }
                case GAUGE_HISTOGRAM: {
                    names.add(family.name + "_gcount");
                    names.add(family.name + "_gsum");
                    names.add(family.name + "_bucket");
                    names.add(family.name);
                    continue;
                }
                case INFO: {
                    names.add(family.name + "_info");
                    names.add(family.name);
                    continue;
                }
                default: {
                    names.add(family.name);
                    continue;
                }
            }
        }
        return names;
    }
    
    public Enumeration<Collector.MetricFamilySamples> metricFamilySamples() {
        return new MetricFamilySamplesEnumeration();
    }
    
    public Enumeration<Collector.MetricFamilySamples> filteredMetricFamilySamples(final Set<String> includedNames) {
        return new MetricFamilySamplesEnumeration(includedNames);
    }
    
    public Double getSampleValue(final String name) {
        return this.getSampleValue(name, new String[0], new String[0]);
    }
    
    public Double getSampleValue(final String name, final String[] labelNames, final String[] labelValues) {
        for (final Collector.MetricFamilySamples metricFamilySamples : Collections.list(this.metricFamilySamples())) {
            for (final Collector.MetricFamilySamples.Sample sample : metricFamilySamples.samples) {
                if (sample.name.equals(name) && Arrays.equals(sample.labelNames.toArray(), labelNames) && Arrays.equals(sample.labelValues.toArray(), labelValues)) {
                    return sample.value;
                }
            }
        }
        return null;
    }
    
    static {
        defaultRegistry = new CollectorRegistry(true);
    }
    
    class MetricFamilySamplesEnumeration implements Enumeration<Collector.MetricFamilySamples>
    {
        private final Iterator<Collector> collectorIter;
        private Iterator<Collector.MetricFamilySamples> metricFamilySamples;
        private Collector.MetricFamilySamples next;
        private Set<String> includedNames;
        
        MetricFamilySamplesEnumeration(final Set<String> includedNames) {
            this.includedNames = includedNames;
            this.collectorIter = this.includedCollectorIterator(includedNames);
            this.findNextElement();
        }
        
        private Iterator<Collector> includedCollectorIterator(final Set<String> includedNames) {
            if (includedNames.isEmpty()) {
                return CollectorRegistry.this.collectors().iterator();
            }
            final HashSet<Collector> collectors = new HashSet<Collector>();
            synchronized (CollectorRegistry.this.namesCollectorsLock) {
                for (final Map.Entry<String, Collector> entry : CollectorRegistry.this.namesToCollectors.entrySet()) {
                    if (includedNames.contains(entry.getKey())) {
                        collectors.add(entry.getValue());
                    }
                }
            }
            return collectors.iterator();
        }
        
        MetricFamilySamplesEnumeration(final CollectorRegistry this$0) {
            this(Collections.emptySet());
        }
        
        private void findNextElement() {
            this.next = null;
            while (this.metricFamilySamples != null && this.metricFamilySamples.hasNext()) {
                this.next = this.filter(this.metricFamilySamples.next());
                if (this.next != null) {
                    return;
                }
            }
            if (this.next == null) {
                while (this.collectorIter.hasNext()) {
                    this.metricFamilySamples = this.collectorIter.next().collect().iterator();
                    while (this.metricFamilySamples.hasNext()) {
                        this.next = this.filter(this.metricFamilySamples.next());
                        if (this.next != null) {
                            return;
                        }
                    }
                }
            }
        }
        
        private Collector.MetricFamilySamples filter(final Collector.MetricFamilySamples next) {
            if (this.includedNames.isEmpty()) {
                return next;
            }
            final Iterator<Collector.MetricFamilySamples.Sample> it = next.samples.iterator();
            while (it.hasNext()) {
                if (!this.includedNames.contains(it.next().name)) {
                    it.remove();
                }
            }
            if (next.samples.size() == 0) {
                return null;
            }
            return next;
        }
        
        @Override
        public Collector.MetricFamilySamples nextElement() {
            final Collector.MetricFamilySamples current = this.next;
            if (current == null) {
                throw new NoSuchElementException();
            }
            this.findNextElement();
            return current;
        }
        
        @Override
        public boolean hasMoreElements() {
            return this.next != null;
        }
    }
}
