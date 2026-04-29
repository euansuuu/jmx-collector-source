// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import java.io.IOException;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public interface Syncable
{
    @Deprecated
    void sync() throws IOException;
    
    void hflush() throws IOException;
    
    void hsync() throws IOException;
}
