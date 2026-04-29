// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.cache;

import java.util.concurrent.ConcurrentMap;
import com.google.common.collect.ImmutableMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Callable;
import javax.annotation.Nullable;
import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.Beta;
import com.google.common.base.Function;

@Beta
@GwtCompatible
public interface Cache<K, V> extends Function<K, V>
{
    @Nullable
    V getIfPresent(final K p0);
    
    V get(final K p0, final Callable<? extends V> p1) throws ExecutionException;
    
    ImmutableMap<K, V> getAllPresent(final Iterable<? extends K> p0);
    
    void put(final K p0, final V p1);
    
    void invalidate(final Object p0);
    
    void invalidateAll(final Iterable<?> p0);
    
    void invalidateAll();
    
    long size();
    
    CacheStats stats();
    
    ConcurrentMap<K, V> asMap();
    
    void cleanUp();
    
    @Deprecated
    V get(final K p0) throws ExecutionException;
    
    @Deprecated
    V getUnchecked(final K p0);
    
    @Deprecated
    V apply(final K p0);
}
