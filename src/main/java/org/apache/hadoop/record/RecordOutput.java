// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record;

import java.util.TreeMap;
import java.util.ArrayList;
import java.io.IOException;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public interface RecordOutput
{
    void writeByte(final byte p0, final String p1) throws IOException;
    
    void writeBool(final boolean p0, final String p1) throws IOException;
    
    void writeInt(final int p0, final String p1) throws IOException;
    
    void writeLong(final long p0, final String p1) throws IOException;
    
    void writeFloat(final float p0, final String p1) throws IOException;
    
    void writeDouble(final double p0, final String p1) throws IOException;
    
    void writeString(final String p0, final String p1) throws IOException;
    
    void writeBuffer(final Buffer p0, final String p1) throws IOException;
    
    void startRecord(final Record p0, final String p1) throws IOException;
    
    void endRecord(final Record p0, final String p1) throws IOException;
    
    void startVector(final ArrayList p0, final String p1) throws IOException;
    
    void endVector(final ArrayList p0, final String p1) throws IOException;
    
    void startMap(final TreeMap p0, final String p1) throws IOException;
    
    void endMap(final TreeMap p0, final String p1) throws IOException;
}
