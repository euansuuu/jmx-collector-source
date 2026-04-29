// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.hash;

import com.google.common.annotations.Beta;

@Beta
public final class Funnels
{
    private Funnels() {
    }
    
    public static Funnel<byte[]> byteArrayFunnel() {
        return ByteArrayFunnel.INSTANCE;
    }
    
    public static Funnel<CharSequence> stringFunnel() {
        return StringFunnel.INSTANCE;
    }
    
    private enum ByteArrayFunnel implements Funnel<byte[]>
    {
        INSTANCE;
        
        public void funnel(final byte[] from, final Sink into) {
            into.putBytes(from);
        }
        
        @Override
        public String toString() {
            return "Funnels.byteArrayFunnel()";
        }
    }
    
    private enum StringFunnel implements Funnel<CharSequence>
    {
        INSTANCE;
        
        public void funnel(final CharSequence from, final Sink into) {
            into.putString(from);
        }
        
        @Override
        public String toString() {
            return "Funnels.stringFunnel()";
        }
    }
}
