// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.collect;

import com.google.common.base.Predicates;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.base.Preconditions;
import com.google.common.base.Predicate;
import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.Map;
import com.google.common.base.Function;
import java.util.SortedMap;
import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.Beta;

@Deprecated
@Beta
@GwtCompatible
public final class SortedMaps
{
    private SortedMaps() {
    }
    
    @Deprecated
    public static <K, V1, V2> SortedMap<K, V2> transformValues(final SortedMap<K, V1> fromMap, final Function<? super V1, V2> function) {
        return Maps.transformValues(fromMap, function);
    }
    
    @Deprecated
    public static <K, V1, V2> SortedMap<K, V2> transformEntries(final SortedMap<K, V1> fromMap, final Maps.EntryTransformer<? super K, ? super V1, V2> transformer) {
        return Maps.transformEntries(fromMap, transformer);
    }
    
    @Deprecated
    public static <K, V> SortedMapDifference<K, V> difference(final SortedMap<K, ? extends V> left, final Map<? extends K, ? extends V> right) {
        return Maps.difference(left, right);
    }
    
    static <E> Comparator<? super E> orNaturalOrder(@Nullable final Comparator<? super E> comparator) {
        if (comparator != null) {
            return comparator;
        }
        return (Comparator<? super E>)Ordering.natural();
    }
    
    @GwtIncompatible("untested")
    public static <K, V> SortedMap<K, V> filterKeys(final SortedMap<K, V> unfiltered, final Predicate<? super K> keyPredicate) {
        Preconditions.checkNotNull(keyPredicate);
        final Predicate<Map.Entry<K, V>> entryPredicate = new Predicate<Map.Entry<K, V>>() {
            public boolean apply(final Map.Entry<K, V> input) {
                return keyPredicate.apply(input.getKey());
            }
        };
        return (SortedMap<K, V>)filterEntries((SortedMap<Object, Object>)unfiltered, (Predicate<? super Map.Entry<Object, Object>>)entryPredicate);
    }
    
    @GwtIncompatible("untested")
    public static <K, V> SortedMap<K, V> filterValues(final SortedMap<K, V> unfiltered, final Predicate<? super V> valuePredicate) {
        Preconditions.checkNotNull(valuePredicate);
        final Predicate<Map.Entry<K, V>> entryPredicate = new Predicate<Map.Entry<K, V>>() {
            public boolean apply(final Map.Entry<K, V> input) {
                return valuePredicate.apply(input.getValue());
            }
        };
        return (SortedMap<K, V>)filterEntries((SortedMap<Object, Object>)unfiltered, (Predicate<? super Map.Entry<Object, Object>>)entryPredicate);
    }
    
    @GwtIncompatible("untested")
    public static <K, V> SortedMap<K, V> filterEntries(final SortedMap<K, V> unfiltered, final Predicate<? super Map.Entry<K, V>> entryPredicate) {
        Preconditions.checkNotNull(entryPredicate);
        return (unfiltered instanceof FilteredSortedMap) ? filterFiltered((FilteredSortedMap<K, V>)(FilteredSortedMap)unfiltered, entryPredicate) : new FilteredSortedMap<K, V>(Preconditions.checkNotNull(unfiltered), entryPredicate);
    }
    
    private static <K, V> SortedMap<K, V> filterFiltered(final FilteredSortedMap<K, V> map, final Predicate<? super Map.Entry<K, V>> entryPredicate) {
        final Predicate<Map.Entry<K, V>> predicate = Predicates.and(map.predicate, entryPredicate);
        return new FilteredSortedMap<K, V>(map.sortedMap(), predicate);
    }
    
    private static class FilteredSortedMap<K, V> extends Maps.FilteredEntryMap<K, V> implements SortedMap<K, V>
    {
        FilteredSortedMap(final SortedMap<K, V> unfiltered, final Predicate<? super Map.Entry<K, V>> entryPredicate) {
            super(unfiltered, entryPredicate);
        }
        
        SortedMap<K, V> sortedMap() {
            return (SortedMap)this.unfiltered;
        }
        
        public Comparator<? super K> comparator() {
            return this.sortedMap().comparator();
        }
        
        public K firstKey() {
            return this.keySet().iterator().next();
        }
        
        public K lastKey() {
            SortedMap<K, V> headMap = this.sortedMap();
            K key;
            while (true) {
                key = headMap.lastKey();
                if (this.apply(key, this.unfiltered.get(key))) {
                    break;
                }
                headMap = this.sortedMap().headMap(key);
            }
            return key;
        }
        
        public SortedMap<K, V> headMap(final K toKey) {
            return new FilteredSortedMap((SortedMap<Object, Object>)this.sortedMap().headMap(toKey), (Predicate<? super Map.Entry<Object, Object>>)this.predicate);
        }
        
        public SortedMap<K, V> subMap(final K fromKey, final K toKey) {
            return new FilteredSortedMap((SortedMap<Object, Object>)this.sortedMap().subMap(fromKey, toKey), (Predicate<? super Map.Entry<Object, Object>>)this.predicate);
        }
        
        public SortedMap<K, V> tailMap(final K fromKey) {
            return new FilteredSortedMap((SortedMap<Object, Object>)this.sortedMap().tailMap(fromKey), (Predicate<? super Map.Entry<Object, Object>>)this.predicate);
        }
    }
}
