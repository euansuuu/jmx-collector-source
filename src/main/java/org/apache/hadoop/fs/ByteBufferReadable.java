// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import java.io.IOException;
import java.nio.ByteBuffer;

public interface ByteBufferReadable
{
    int read(final ByteBuffer p0) throws IOException;
}
