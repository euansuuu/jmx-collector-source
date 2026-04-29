// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.io;

import com.google.common.annotations.Beta;
import java.io.OutputStream;

@Beta
public final class NullOutputStream extends OutputStream
{
    @Override
    public void write(final int b) {
    }
    
    @Override
    public void write(final byte[] b, final int off, final int len) {
    }
}
