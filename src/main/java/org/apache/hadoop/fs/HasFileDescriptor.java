// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import java.io.IOException;
import java.io.FileDescriptor;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Evolving
public interface HasFileDescriptor
{
    FileDescriptor getFileDescriptor() throws IOException;
}
