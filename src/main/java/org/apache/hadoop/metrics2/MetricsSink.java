// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics2;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public interface MetricsSink extends MetricsPlugin
{
    void putMetrics(final MetricsRecord p0);
    
    void flush();
}
