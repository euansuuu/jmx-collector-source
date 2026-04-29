// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.hash;

import java.nio.charset.Charset;
import com.google.common.annotations.Beta;

@Beta
public interface Sink
{
    Sink putByte(final byte p0);
    
    Sink putBytes(final byte[] p0);
    
    Sink putBytes(final byte[] p0, final int p1, final int p2);
    
    Sink putShort(final short p0);
    
    Sink putInt(final int p0);
    
    Sink putLong(final long p0);
    
    Sink putFloat(final float p0);
    
    Sink putDouble(final double p0);
    
    Sink putBoolean(final boolean p0);
    
    Sink putChar(final char p0);
    
    Sink putString(final CharSequence p0);
    
    Sink putString(final CharSequence p0, final Charset p1);
}
