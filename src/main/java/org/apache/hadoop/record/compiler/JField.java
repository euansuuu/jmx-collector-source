// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.compiler;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class JField<T>
{
    private String name;
    private T type;
    
    public JField(final String name, final T type) {
        this.type = type;
        this.name = name;
    }
    
    String getName() {
        return this.name;
    }
    
    T getType() {
        return this.type;
    }
}
