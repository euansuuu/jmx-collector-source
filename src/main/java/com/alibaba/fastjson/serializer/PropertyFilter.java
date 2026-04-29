// 
// Decompiled by Procyon v0.6.0
// 

package com.alibaba.fastjson.serializer;

public interface PropertyFilter extends SerializeFilter
{
    boolean apply(final Object p0, final String p1, final Object p2);
}
