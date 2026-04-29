// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.util;

import org.apache.commons.logging.LogFactory;
import org.apache.hadoop.metrics.MetricsRecord;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
public class MetricsIntValue extends MetricsBase
{
    private static final Log LOG;
    private int value;
    private boolean changed;
    
    public MetricsIntValue(final String nam, final MetricsRegistry registry, final String description) {
        super(nam, description);
        this.value = 0;
        this.changed = false;
        registry.add(nam, this);
    }
    
    public MetricsIntValue(final String nam, final MetricsRegistry registry) {
        this(nam, registry, "NoDescription");
    }
    
    public synchronized void set(final int newValue) {
        this.value = newValue;
        this.changed = true;
    }
    
    public synchronized int get() {
        return this.value;
    }
    
    @Override
    public synchronized void pushMetric(final MetricsRecord mr) {
        if (this.changed) {
            try {
                mr.setMetric(this.getName(), this.value);
            }
            catch (final Exception e) {
                MetricsIntValue.LOG.info("pushMetric failed for " + this.getName() + "\n", e);
            }
        }
        this.changed = false;
    }
    
    static {
        LOG = LogFactory.getLog("org.apache.hadoop.metrics.util");
    }
}
