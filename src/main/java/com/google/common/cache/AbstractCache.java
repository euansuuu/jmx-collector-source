// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.cache;

import java.util.concurrent.atomic.AtomicLong;
import com.google.common.util.concurrent.UncheckedExecutionException;
import java.util.concurrent.ConcurrentMap;
import java.util.Iterator;
import java.util.Map;
import com.google.common.collect.Maps;
import com.google.common.collect.ImmutableMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Callable;
import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.Beta;

@Beta
@GwtCompatible
public abstract class AbstractCache<K, V> implements Cache<K, V>
{
    protected AbstractCache() {
    }
    
    public V get(final K key, final Callable<? extends V> valueLoader) throws ExecutionException {
        throw new UnsupportedOperationException();
    }
    
    public ImmutableMap<K, V> getAllPresent(final Iterable<? extends K> keys) {
        final Map<K, V> result = (Map<K, V>)Maps.newLinkedHashMap();
        for (final K key : keys) {
            if (!result.containsKey(key)) {
                result.put(key, this.getIfPresent(key));
            }
        }
        return ImmutableMap.copyOf((Map<? extends K, ? extends V>)result);
    }
    
    public void put(final K key, final V value) {
        throw new UnsupportedOperationException();
    }
    
    public void cleanUp() {
    }
    
    public long size() {
        throw new UnsupportedOperationException();
    }
    
    public void invalidate(final Object key) {
        throw new UnsupportedOperationException();
    }
    
    public void invalidateAll(final Iterable<?> keys) {
        for (final Object key : keys) {
            this.invalidate(key);
        }
    }
    
    public void invalidateAll() {
        throw new UnsupportedOperationException();
    }
    
    public CacheStats stats() {
        throw new UnsupportedOperationException();
    }
    
    public ConcurrentMap<K, V> asMap() {
        throw new UnsupportedOperationException();
    }
    
    @Deprecated
    public V getUnchecked(final K key) {
        try {
            return this.get(key);
        }
        catch (final ExecutionException e) {
            throw new UncheckedExecutionException(e.getCause());
        }
    }
    
    @Deprecated
    public V apply(final K key) {
        return this.getUnchecked(key);
    }
    
    @Beta
    public static class SimpleStatsCounter implements StatsCounter
    {
        private final AtomicLong hitCount;
        private final AtomicLong missCount;
        private final AtomicLong loadSuccessCount;
        private final AtomicLong loadExceptionCount;
        private final AtomicLong totalLoadTime;
        private final AtomicLong evictionCount;
        
        public SimpleStatsCounter() {
            this.hitCount = new AtomicLong();
            this.missCount = new AtomicLong();
            this.loadSuccessCount = new AtomicLong();
            this.loadExceptionCount = new AtomicLong();
            this.totalLoadTime = new AtomicLong();
            this.evictionCount = new AtomicLong();
        }
        
        public void recordHits(final int count) {
            this.hitCount.addAndGet(count);
        }
        
        public void recordMisses(final int count) {
            this.missCount.addAndGet(count);
        }
        
        public void recordLoadSuccess(final long loadTime) {
            this.loadSuccessCount.incrementAndGet();
            this.totalLoadTime.addAndGet(loadTime);
        }
        
        public void recordLoadException(final long loadTime) {
            this.loadExceptionCount.incrementAndGet();
            this.totalLoadTime.addAndGet(loadTime);
        }
        
        public void recordEviction() {
            this.evictionCount.incrementAndGet();
        }
        
        public CacheStats snapshot() {
            return new CacheStats(this.hitCount.get(), this.missCount.get(), this.loadSuccessCount.get(), this.loadExceptionCount.get(), this.totalLoadTime.get(), this.evictionCount.get());
        }
        
        public void incrementBy(final StatsCounter other) {
            final CacheStats otherStats = other.snapshot();
            this.hitCount.addAndGet(otherStats.hitCount());
            this.missCount.addAndGet(otherStats.missCount());
            this.loadSuccessCount.addAndGet(otherStats.loadSuccessCount());
            this.loadExceptionCount.addAndGet(otherStats.loadExceptionCount());
            this.totalLoadTime.addAndGet(otherStats.totalLoadTime());
            this.evictionCount.addAndGet(otherStats.evictionCount());
        }
    }
    
    @Beta
    public interface StatsCounter
    {
        void recordHits(final int p0);
        
        void recordMisses(final int p0);
        
        void recordLoadSuccess(final long p0);
        
        void recordLoadException(final long p0);
        
        void recordEviction();
        
        CacheStats snapshot();
    }
}
