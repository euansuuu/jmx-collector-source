// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.util;

import org.apache.commons.logging.LogFactory;
import org.apache.hadoop.metrics.MetricsRecord;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
public class MetricsTimeVaryingInt extends MetricsBase
{
    private static final Log LOG;
    private int currentValue;
    private int previousIntervalValue;
    
    public MetricsTimeVaryingInt(final String nam, final MetricsRegistry registry, final String description) {
        super(nam, description);
        this.currentValue = 0;
        this.previousIntervalValue = 0;
        registry.add(nam, this);
    }
    
    public MetricsTimeVaryingInt(final String nam, final MetricsRegistry registry) {
        this(nam, registry, "NoDescription");
    }
    
    public synchronized void inc(final int incr) {
        this.currentValue += incr;
    }
    
    public synchronized void inc() {
        ++this.currentValue;
    }
    
    private synchronized void intervalHeartBeat() {
        this.previousIntervalValue = this.currentValue;
        this.currentValue = 0;
    }
    
    @Override
    public synchronized void pushMetric(final MetricsRecord mr) {
        this.intervalHeartBeat();
        try {
            mr.incrMetric(this.getName(), this.getPreviousIntervalValue());
        }
        catch (final Exception e) {
            MetricsTimeVaryingInt.LOG.info("pushMetric failed for " + this.getName() + "\n", e);
        }
    }
    
    public synchronized int getPreviousIntervalValue() {
        return this.previousIntervalValue;
    }
    
    public synchronized int getCurrentIntervalValue() {
        return this.currentValue;
    }
    
    static {
        LOG = LogFactory.getLog("org.apache.hadoop.metrics.util");
    }
}
