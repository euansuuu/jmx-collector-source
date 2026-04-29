// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.util;

import java.util.Collection;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
public class MetricsRegistry
{
    private ConcurrentHashMap<String, MetricsBase> metricsList;
    
    public MetricsRegistry() {
        this.metricsList = new ConcurrentHashMap<String, MetricsBase>();
    }
    
    public int size() {
        return this.metricsList.size();
    }
    
    public void add(final String metricsName, final MetricsBase theMetricsObj) {
        if (this.metricsList.putIfAbsent(metricsName, theMetricsObj) != null) {
            throw new IllegalArgumentException("Duplicate metricsName:" + metricsName);
        }
    }
    
    public MetricsBase get(final String metricsName) {
        return this.metricsList.get(metricsName);
    }
    
    public Collection<String> getKeyList() {
        return (Collection<String>)this.metricsList.keySet();
    }
    
    public Collection<MetricsBase> getMetricsList() {
        return this.metricsList.values();
    }
}
