// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.spi;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class MetricValue
{
    public static final boolean ABSOLUTE = false;
    public static final boolean INCREMENT = true;
    private boolean isIncrement;
    private Number number;
    
    public MetricValue(final Number number, final boolean isIncrement) {
        this.number = number;
        this.isIncrement = isIncrement;
    }
    
    public boolean isIncrement() {
        return this.isIncrement;
    }
    
    public boolean isAbsolute() {
        return !this.isIncrement;
    }
    
    public Number getNumber() {
        return this.number;
    }
}
