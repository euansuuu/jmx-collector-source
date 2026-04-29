// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record;

import java.io.IOException;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public interface RecordInput
{
    byte readByte(final String p0) throws IOException;
    
    boolean readBool(final String p0) throws IOException;
    
    int readInt(final String p0) throws IOException;
    
    long readLong(final String p0) throws IOException;
    
    float readFloat(final String p0) throws IOException;
    
    double readDouble(final String p0) throws IOException;
    
    String readString(final String p0) throws IOException;
    
    Buffer readBuffer(final String p0) throws IOException;
    
    void startRecord(final String p0) throws IOException;
    
    void endRecord(final String p0) throws IOException;
    
    Index startVector(final String p0) throws IOException;
    
    void endVector(final String p0) throws IOException;
    
    Index startMap(final String p0) throws IOException;
    
    void endMap(final String p0) throws IOException;
}
