// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Evolving
public interface MetricsRecord
{
    String getRecordName();
    
    void setTag(final String p0, final String p1);
    
    void setTag(final String p0, final int p1);
    
    void setTag(final String p0, final long p1);
    
    void setTag(final String p0, final short p1);
    
    void setTag(final String p0, final byte p1);
    
    void removeTag(final String p0);
    
    void setMetric(final String p0, final int p1);
    
    void setMetric(final String p0, final long p1);
    
    void setMetric(final String p0, final short p1);
    
    void setMetric(final String p0, final byte p1);
    
    void setMetric(final String p0, final float p1);
    
    void incrMetric(final String p0, final int p1);
    
    void incrMetric(final String p0, final long p1);
    
    void incrMetric(final String p0, final short p1);
    
    void incrMetric(final String p0, final byte p1);
    
    void incrMetric(final String p0, final float p1);
    
    void update();
    
    void remove();
}
