// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.hash;

import com.google.common.annotations.Beta;

@Beta
public interface Funnel<T>
{
    void funnel(final T p0, final Sink p1);
}
