// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.util;

import org.apache.hadoop.metrics.MetricsRecord;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
public class MetricsLongValue extends MetricsBase
{
    private long value;
    private boolean changed;
    
    public MetricsLongValue(final String nam, final MetricsRegistry registry, final String description) {
        super(nam, description);
        this.value = 0L;
        this.changed = false;
        registry.add(nam, this);
    }
    
    public MetricsLongValue(final String nam, final MetricsRegistry registry) {
        this(nam, registry, "NoDescription");
    }
    
    public synchronized void set(final long newValue) {
        this.value = newValue;
        this.changed = true;
    }
    
    public synchronized long get() {
        return this.value;
    }
    
    @Override
    public synchronized void pushMetric(final MetricsRecord mr) {
        if (this.changed) {
            mr.setMetric(this.getName(), this.value);
        }
        this.changed = false;
    }
}
