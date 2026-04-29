// 
// Decompiled by Procyon v0.6.0
// 

package com.alibaba.fastjson.serializer;

import java.lang.reflect.Type;
import java.util.Set;

public interface AutowiredObjectSerializer extends ObjectSerializer
{
    Set<Type> getAutowiredFor();
}
