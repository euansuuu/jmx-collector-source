// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public interface Index
{
    boolean done();
    
    void incr();
}
