// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Evolving
public class MetricsException extends RuntimeException
{
    private static final long serialVersionUID = -1643257498540498497L;
    
    public MetricsException() {
    }
    
    public MetricsException(final String message) {
        super(message);
    }
}
