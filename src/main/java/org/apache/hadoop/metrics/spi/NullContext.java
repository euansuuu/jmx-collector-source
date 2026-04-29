// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.spi;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class NullContext extends AbstractMetricsContext
{
    @InterfaceAudience.Private
    public NullContext() {
    }
    
    @InterfaceAudience.Private
    @Override
    public void startMonitoring() {
    }
    
    @InterfaceAudience.Private
    @Override
    protected void emitRecord(final String contextName, final String recordName, final OutputRecord outRec) {
    }
    
    @InterfaceAudience.Private
    @Override
    protected void update(final MetricsRecordImpl record) {
    }
    
    @InterfaceAudience.Private
    @Override
    protected void remove(final MetricsRecordImpl record) {
    }
}
