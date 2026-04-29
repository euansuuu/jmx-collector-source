// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.util;

import org.apache.commons.logging.LogFactory;
import org.apache.hadoop.metrics.MetricsRecord;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
public class MetricsTimeVaryingRate extends MetricsBase
{
    private static final Log LOG;
    private Metrics currentData;
    private Metrics previousIntervalData;
    private MinMax minMax;
    
    public MetricsTimeVaryingRate(final String nam, final MetricsRegistry registry, final String description) {
        super(nam, description);
        this.currentData = new Metrics();
        this.previousIntervalData = new Metrics();
        this.minMax = new MinMax();
        registry.add(nam, this);
    }
    
    public MetricsTimeVaryingRate(final String nam, final MetricsRegistry registry) {
        this(nam, registry, "NoDescription");
    }
    
    public synchronized void inc(final int numOps, final long time) {
        final Metrics currentData = this.currentData;
        currentData.numOperations += numOps;
        final Metrics currentData2 = this.currentData;
        currentData2.time += time;
        final long timePerOps = time / numOps;
        this.minMax.update(timePerOps);
    }
    
    public synchronized void inc(final long time) {
        final Metrics currentData = this.currentData;
        ++currentData.numOperations;
        final Metrics currentData2 = this.currentData;
        currentData2.time += time;
        this.minMax.update(time);
    }
    
    private synchronized void intervalHeartBeat() {
        this.previousIntervalData.numOperations = this.currentData.numOperations;
        this.previousIntervalData.time = ((this.currentData.numOperations == 0) ? 0L : (this.currentData.time / this.currentData.numOperations));
        this.currentData.reset();
    }
    
    @Override
    public synchronized void pushMetric(final MetricsRecord mr) {
        this.intervalHeartBeat();
        try {
            mr.incrMetric(this.getName() + "_num_ops", this.getPreviousIntervalNumOps());
            mr.setMetric(this.getName() + "_avg_time", this.getPreviousIntervalAverageTime());
        }
        catch (final Exception e) {
            MetricsTimeVaryingRate.LOG.info("pushMetric failed for " + this.getName() + "\n", e);
        }
    }
    
    public synchronized int getPreviousIntervalNumOps() {
        return this.previousIntervalData.numOperations;
    }
    
    public synchronized long getPreviousIntervalAverageTime() {
        return this.previousIntervalData.time;
    }
    
    public synchronized long getMinTime() {
        return this.minMax.minTime;
    }
    
    public synchronized long getMaxTime() {
        return this.minMax.maxTime;
    }
    
    public synchronized void resetMinMax() {
        this.minMax.reset();
    }
    
    static {
        LOG = LogFactory.getLog("org.apache.hadoop.metrics.util");
    }
    
    static class Metrics
    {
        int numOperations;
        long time;
        
        Metrics() {
            this.numOperations = 0;
            this.time = 0L;
        }
        
        void set(final Metrics resetTo) {
            this.numOperations = resetTo.numOperations;
            this.time = resetTo.time;
        }
        
        void reset() {
            this.numOperations = 0;
            this.time = 0L;
        }
    }
    
    static class MinMax
    {
        long minTime;
        long maxTime;
        
        MinMax() {
            this.minTime = -1L;
            this.maxTime = 0L;
        }
        
        void set(final MinMax newVal) {
            this.minTime = newVal.minTime;
            this.maxTime = newVal.maxTime;
        }
        
        void reset() {
            this.minTime = -1L;
            this.maxTime = 0L;
        }
        
        void update(final long time) {
            this.minTime = ((this.minTime == -1L) ? time : Math.min(this.minTime, time));
            this.minTime = Math.min(this.minTime, time);
            this.maxTime = Math.max(this.maxTime, time);
        }
    }
}
