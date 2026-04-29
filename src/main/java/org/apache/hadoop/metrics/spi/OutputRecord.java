// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.spi;

import java.util.TreeMap;
import java.util.Collections;
import java.util.Set;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class OutputRecord
{
    private AbstractMetricsContext.TagMap tagMap;
    private AbstractMetricsContext.MetricMap metricMap;
    
    OutputRecord(final AbstractMetricsContext.TagMap tagMap, final AbstractMetricsContext.MetricMap metricMap) {
        this.tagMap = tagMap;
        this.metricMap = metricMap;
    }
    
    public Set<String> getTagNames() {
        return Collections.unmodifiableSet(((TreeMap<? extends String, V>)this.tagMap).keySet());
    }
    
    public Object getTag(final String name) {
        return ((TreeMap<K, Object>)this.tagMap).get(name);
    }
    
    public Set<String> getMetricNames() {
        return Collections.unmodifiableSet(((TreeMap<? extends String, V>)this.metricMap).keySet());
    }
    
    public Number getMetric(final String name) {
        return ((TreeMap<K, Number>)this.metricMap).get(name);
    }
    
    public AbstractMetricsContext.TagMap getTagsCopy() {
        return new AbstractMetricsContext.TagMap(this.tagMap);
    }
    
    public AbstractMetricsContext.MetricMap getMetricsCopy() {
        return new AbstractMetricsContext.MetricMap(this.metricMap);
    }
}
