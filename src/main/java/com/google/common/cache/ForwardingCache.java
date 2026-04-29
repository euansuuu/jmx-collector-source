// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.cache;

import com.google.common.base.Preconditions;
import java.util.concurrent.ConcurrentMap;
import com.google.common.collect.ImmutableMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Callable;
import javax.annotation.Nullable;
import com.google.common.annotations.Beta;
import com.google.common.collect.ForwardingObject;

@Beta
public abstract class ForwardingCache<K, V> extends ForwardingObject implements Cache<K, V>
{
    protected ForwardingCache() {
    }
    
    @Override
    protected abstract Cache<K, V> delegate();
    
    @Nullable
    public V getIfPresent(final K key) {
        return this.delegate().getIfPresent(key);
    }
    
    public V get(final K key, final Callable<? extends V> valueLoader) throws ExecutionException {
        return this.delegate().get(key, valueLoader);
    }
    
    public ImmutableMap<K, V> getAllPresent(final Iterable<? extends K> keys) {
        return this.delegate().getAllPresent(keys);
    }
    
    public void put(final K key, final V value) {
        this.delegate().put(key, value);
    }
    
    public void invalidate(final Object key) {
        this.delegate().invalidate(key);
    }
    
    public void invalidateAll(final Iterable<?> keys) {
        this.delegate().invalidateAll(keys);
    }
    
    public void invalidateAll() {
        this.delegate().invalidateAll();
    }
    
    public long size() {
        return this.delegate().size();
    }
    
    public CacheStats stats() {
        return this.delegate().stats();
    }
    
    public ConcurrentMap<K, V> asMap() {
        return this.delegate().asMap();
    }
    
    public void cleanUp() {
        this.delegate().cleanUp();
    }
    
    @Deprecated
    public V get(final K key) throws ExecutionException {
        return this.delegate().get(key);
    }
    
    @Deprecated
    public V getUnchecked(final K key) {
        return this.delegate().getUnchecked(key);
    }
    
    @Deprecated
    public V apply(final K key) {
        return this.delegate().apply(key);
    }
    
    @Beta
    public abstract static class SimpleForwardingCache<K, V> extends ForwardingCache<K, V>
    {
        private final Cache<K, V> delegate;
        
        protected SimpleForwardingCache(final Cache<K, V> delegate) {
            this.delegate = Preconditions.checkNotNull(delegate);
        }
        
        @Override
        protected final Cache<K, V> delegate() {
            return this.delegate;
        }
    }
}
