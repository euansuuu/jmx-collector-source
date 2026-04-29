// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.util;

import org.apache.hadoop.metrics.MetricsRecord;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
public abstract class MetricsBase
{
    public static final String NO_DESCRIPTION = "NoDescription";
    private final String name;
    private final String description;
    
    protected MetricsBase(final String nam) {
        this.name = nam;
        this.description = "NoDescription";
    }
    
    protected MetricsBase(final String nam, final String desc) {
        this.name = nam;
        this.description = desc;
    }
    
    public abstract void pushMetric(final MetricsRecord p0);
    
    public String getName() {
        return this.name;
    }
    
    public String getDescription() {
        return this.description;
    }
}
