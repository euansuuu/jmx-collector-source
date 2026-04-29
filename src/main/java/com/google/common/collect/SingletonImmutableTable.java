// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.collect;

import java.util.Set;
import java.util.Collection;
import com.google.common.base.Objects;
import javax.annotation.Nullable;
import java.util.Map;
import com.google.common.base.Preconditions;
import com.google.common.annotations.GwtCompatible;

@GwtCompatible
final class SingletonImmutableTable<R, C, V> extends ImmutableTable<R, C, V>
{
    private final R singleRowKey;
    private final C singleColumnKey;
    private final V singleValue;
    
    SingletonImmutableTable(final R rowKey, final C columnKey, final V value) {
        this.singleRowKey = Preconditions.checkNotNull(rowKey);
        this.singleColumnKey = Preconditions.checkNotNull(columnKey);
        this.singleValue = Preconditions.checkNotNull(value);
    }
    
    SingletonImmutableTable(final Table.Cell<R, C, V> cell) {
        this(cell.getRowKey(), cell.getColumnKey(), cell.getValue());
    }
    
    @Override
    public ImmutableSet<Table.Cell<R, C, V>> cellSet() {
        return ImmutableSet.of(Tables.immutableCell(this.singleRowKey, this.singleColumnKey, this.singleValue));
    }
    
    @Override
    public ImmutableMap<R, V> column(final C columnKey) {
        Preconditions.checkNotNull(columnKey);
        return this.containsColumn(columnKey) ? ImmutableMap.of(this.singleRowKey, this.singleValue) : ImmutableMap.of();
    }
    
    @Override
    public ImmutableSet<C> columnKeySet() {
        return ImmutableSet.of(this.singleColumnKey);
    }
    
    @Override
    public ImmutableMap<C, Map<R, V>> columnMap() {
        return (ImmutableMap<C, Map<R, V>>)ImmutableMap.of(this.singleColumnKey, ImmutableMap.of(this.singleRowKey, this.singleValue));
    }
    
    public boolean contains(@Nullable final Object rowKey, @Nullable final Object columnKey) {
        return this.containsRow(rowKey) && this.containsColumn(columnKey);
    }
    
    public boolean containsColumn(@Nullable final Object columnKey) {
        return Objects.equal(this.singleColumnKey, columnKey);
    }
    
    public boolean containsRow(@Nullable final Object rowKey) {
        return Objects.equal(this.singleRowKey, rowKey);
    }
    
    public boolean containsValue(@Nullable final Object value) {
        return Objects.equal(this.singleValue, value);
    }
    
    public V get(@Nullable final Object rowKey, @Nullable final Object columnKey) {
        return this.contains(rowKey, columnKey) ? this.singleValue : null;
    }
    
    public boolean isEmpty() {
        return false;
    }
    
    @Override
    public ImmutableMap<C, V> row(final R rowKey) {
        Preconditions.checkNotNull(rowKey);
        return this.containsRow(rowKey) ? ImmutableMap.of(this.singleColumnKey, this.singleValue) : ImmutableMap.of();
    }
    
    @Override
    public ImmutableSet<R> rowKeySet() {
        return ImmutableSet.of(this.singleRowKey);
    }
    
    @Override
    public ImmutableMap<R, Map<C, V>> rowMap() {
        return (ImmutableMap<R, Map<C, V>>)ImmutableMap.of(this.singleRowKey, ImmutableMap.of(this.singleColumnKey, this.singleValue));
    }
    
    public int size() {
        return 1;
    }
    
    public ImmutableCollection<V> values() {
        return ImmutableSet.of(this.singleValue);
    }
    
    @Override
    public boolean equals(@Nullable final Object obj) {
        if (obj == this) {
            return true;
        }
        if (obj instanceof Table) {
            final Table<?, ?, ?> that = (Table<?, ?, ?>)obj;
            if (that.size() == 1) {
                final Table.Cell<?, ?, ?> thatCell = that.cellSet().iterator().next();
                return Objects.equal(this.singleRowKey, thatCell.getRowKey()) && Objects.equal(this.singleColumnKey, thatCell.getColumnKey()) && Objects.equal(this.singleValue, thatCell.getValue());
            }
        }
        return false;
    }
    
    @Override
    public int hashCode() {
        return Objects.hashCode(this.singleRowKey, this.singleColumnKey, this.singleValue);
    }
    
    @Override
    public String toString() {
        return new StringBuilder().append('{').append(this.singleRowKey).append("={").append(this.singleColumnKey).append('=').append(this.singleValue).append("}}").toString();
    }
}
