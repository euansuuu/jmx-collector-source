// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.io;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Stable
public interface WritableFactory
{
    Writable newInstance();
}
