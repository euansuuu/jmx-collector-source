// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.collect;

import java.util.Collection;
import java.util.Set;
import java.util.Map;
import javax.annotation.Nullable;
import com.google.common.annotations.GwtCompatible;

@GwtCompatible(serializable = true, emulated = true)
final class EmptyImmutableMap extends ImmutableMap<Object, Object>
{
    static final EmptyImmutableMap INSTANCE;
    private static final long serialVersionUID = 0L;
    
    private EmptyImmutableMap() {
    }
    
    @Override
    public Object get(@Nullable final Object key) {
        return null;
    }
    
    public int size() {
        return 0;
    }
    
    @Override
    public boolean isEmpty() {
        return true;
    }
    
    @Override
    public boolean containsKey(@Nullable final Object key) {
        return false;
    }
    
    @Override
    public boolean containsValue(@Nullable final Object value) {
        return false;
    }
    
    @Override
    public ImmutableSet<Map.Entry<Object, Object>> entrySet() {
        return ImmutableSet.of();
    }
    
    @Override
    public ImmutableSet<Object> keySet() {
        return ImmutableSet.of();
    }
    
    @Override
    public ImmutableCollection<Object> values() {
        return ImmutableCollection.EMPTY_IMMUTABLE_COLLECTION;
    }
    
    @Override
    public boolean equals(@Nullable final Object object) {
        if (object instanceof Map) {
            final Map<?, ?> that = (Map<?, ?>)object;
            return that.isEmpty();
        }
        return false;
    }
    
    @Override
    boolean isPartialView() {
        return false;
    }
    
    @Override
    public int hashCode() {
        return 0;
    }
    
    @Override
    public String toString() {
        return "{}";
    }
    
    Object readResolve() {
        return EmptyImmutableMap.INSTANCE;
    }
    
    static {
        INSTANCE = new EmptyImmutableMap();
    }
}
