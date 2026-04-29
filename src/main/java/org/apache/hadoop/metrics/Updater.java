// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Evolving
public interface Updater
{
    void doUpdates(final MetricsContext p0);
}
