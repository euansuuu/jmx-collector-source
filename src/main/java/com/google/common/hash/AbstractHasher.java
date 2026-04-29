// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.hash;

import java.io.UnsupportedEncodingException;
import java.nio.charset.Charset;
import com.google.common.base.Charsets;

abstract class AbstractHasher implements Hasher
{
    public final Hasher putBoolean(final boolean b) {
        return this.putByte((byte)(byte)(b ? 1 : 0));
    }
    
    public final Hasher putDouble(final double d) {
        return this.putLong(Double.doubleToRawLongBits(d));
    }
    
    public final Hasher putFloat(final float f) {
        return this.putInt(Float.floatToRawIntBits(f));
    }
    
    public Hasher putString(final CharSequence charSequence) {
        return this.putString(charSequence, Charsets.UTF_16LE);
    }
    
    public Hasher putString(final CharSequence charSequence, final Charset charset) {
        try {
            return this.putBytes(charSequence.toString().getBytes(charset.name()));
        }
        catch (final UnsupportedEncodingException impossible) {
            throw new AssertionError((Object)impossible);
        }
    }
}
