// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.spi;

import org.apache.hadoop.metrics.ContextFactory;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class NullContextWithUpdateThread extends AbstractMetricsContext
{
    private static final String PERIOD_PROPERTY = "period";
    
    @InterfaceAudience.Private
    public NullContextWithUpdateThread() {
    }
    
    @InterfaceAudience.Private
    @Override
    public void init(final String contextName, final ContextFactory factory) {
        super.init(contextName, factory);
        this.parseAndSetPeriod("period");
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
