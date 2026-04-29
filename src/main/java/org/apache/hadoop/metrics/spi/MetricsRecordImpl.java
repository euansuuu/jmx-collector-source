// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.spi;

import java.util.TreeMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.metrics.MetricsRecord;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class MetricsRecordImpl implements MetricsRecord
{
    private AbstractMetricsContext.TagMap tagTable;
    private Map<String, MetricValue> metricTable;
    private String recordName;
    private AbstractMetricsContext context;
    
    protected MetricsRecordImpl(final String recordName, final AbstractMetricsContext context) {
        this.tagTable = new AbstractMetricsContext.TagMap();
        this.metricTable = new LinkedHashMap<String, MetricValue>();
        this.recordName = recordName;
        this.context = context;
    }
    
    @Override
    public String getRecordName() {
        return this.recordName;
    }
    
    @Override
    public void setTag(final String tagName, String tagValue) {
        if (tagValue == null) {
            tagValue = "";
        }
        ((TreeMap<String, String>)this.tagTable).put(tagName, tagValue);
    }
    
    @Override
    public void setTag(final String tagName, final int tagValue) {
        ((TreeMap<String, Integer>)this.tagTable).put(tagName, tagValue);
    }
    
    @Override
    public void setTag(final String tagName, final long tagValue) {
        ((TreeMap<String, Long>)this.tagTable).put(tagName, tagValue);
    }
    
    @Override
    public void setTag(final String tagName, final short tagValue) {
        ((TreeMap<String, Short>)this.tagTable).put(tagName, tagValue);
    }
    
    @Override
    public void setTag(final String tagName, final byte tagValue) {
        ((TreeMap<String, Byte>)this.tagTable).put(tagName, tagValue);
    }
    
    @Override
    public void removeTag(final String tagName) {
        this.tagTable.remove(tagName);
    }
    
    @Override
    public void setMetric(final String metricName, final int metricValue) {
        this.setAbsolute(metricName, metricValue);
    }
    
    @Override
    public void setMetric(final String metricName, final long metricValue) {
        this.setAbsolute(metricName, metricValue);
    }
    
    @Override
    public void setMetric(final String metricName, final short metricValue) {
        this.setAbsolute(metricName, metricValue);
    }
    
    @Override
    public void setMetric(final String metricName, final byte metricValue) {
        this.setAbsolute(metricName, metricValue);
    }
    
    @Override
    public void setMetric(final String metricName, final float metricValue) {
        this.setAbsolute(metricName, new Float(metricValue));
    }
    
    @Override
    public void incrMetric(final String metricName, final int metricValue) {
        this.setIncrement(metricName, metricValue);
    }
    
    @Override
    public void incrMetric(final String metricName, final long metricValue) {
        this.setIncrement(metricName, metricValue);
    }
    
    @Override
    public void incrMetric(final String metricName, final short metricValue) {
        this.setIncrement(metricName, metricValue);
    }
    
    @Override
    public void incrMetric(final String metricName, final byte metricValue) {
        this.setIncrement(metricName, metricValue);
    }
    
    @Override
    public void incrMetric(final String metricName, final float metricValue) {
        this.setIncrement(metricName, new Float(metricValue));
    }
    
    private void setAbsolute(final String metricName, final Number metricValue) {
        this.metricTable.put(metricName, new MetricValue(metricValue, false));
    }
    
    private void setIncrement(final String metricName, final Number metricValue) {
        this.metricTable.put(metricName, new MetricValue(metricValue, true));
    }
    
    @Override
    public void update() {
        this.context.update(this);
    }
    
    @Override
    public void remove() {
        this.context.remove(this);
    }
    
    AbstractMetricsContext.TagMap getTagTable() {
        return this.tagTable;
    }
    
    Map<String, MetricValue> getMetricTable() {
        return this.metricTable;
    }
}
