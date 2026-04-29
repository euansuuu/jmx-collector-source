// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs.permission;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public enum AclEntryType
{
    USER, 
    GROUP, 
    MASK, 
    OTHER;
}
