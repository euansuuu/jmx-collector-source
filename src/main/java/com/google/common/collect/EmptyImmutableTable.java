// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.collect;

import java.util.Set;
import java.util.Collection;
import java.util.Map;
import com.google.common.base.Preconditions;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;
import com.google.common.annotations.GwtCompatible;

@GwtCompatible
@Immutable
final class EmptyImmutableTable extends ImmutableTable<Object, Object, Object>
{
    static final EmptyImmutableTable INSTANCE;
    private static final long serialVersionUID = 0L;
    
    private EmptyImmutableTable() {
    }
    
    public int size() {
        return 0;
    }
    
    public Object get(@Nullable final Object rowKey, @Nullable final Object columnKey) {
        return null;
    }
    
    public boolean isEmpty() {
        return true;
    }
    
    @Override
    public boolean equals(@Nullable final Object obj) {
        if (obj == this) {
            return true;
        }
        if (obj instanceof Table) {
            final Table<?, ?, ?> that = (Table<?, ?, ?>)obj;
            return that.isEmpty();
        }
        return false;
    }
    
    @Override
    public int hashCode() {
        return 0;
    }
    
    @Override
    public ImmutableSet<Table.Cell<Object, Object, Object>> cellSet() {
        return ImmutableSet.of();
    }
    
    @Override
    public ImmutableMap<Object, Object> column(final Object columnKey) {
        Preconditions.checkNotNull(columnKey);
        return ImmutableMap.of();
    }
    
    @Override
    public ImmutableSet<Object> columnKeySet() {
        return ImmutableSet.of();
    }
    
    @Override
    public ImmutableMap<Object, Map<Object, Object>> columnMap() {
        return ImmutableMap.of();
    }
    
    public boolean contains(@Nullable final Object rowKey, @Nullable final Object columnKey) {
        return false;
    }
    
    public boolean containsColumn(@Nullable final Object columnKey) {
        return false;
    }
    
    public boolean containsRow(@Nullable final Object rowKey) {
        return false;
    }
    
    public boolean containsValue(@Nullable final Object value) {
        return false;
    }
    
    @Override
    public ImmutableMap<Object, Object> row(final Object rowKey) {
        Preconditions.checkNotNull(rowKey);
        return ImmutableMap.of();
    }
    
    @Override
    public ImmutableSet<Object> rowKeySet() {
        return ImmutableSet.of();
    }
    
    @Override
    public ImmutableMap<Object, Map<Object, Object>> rowMap() {
        return ImmutableMap.of();
    }
    
    @Override
    public String toString() {
        return "{}";
    }
    
    public ImmutableCollection<Object> values() {
        return ImmutableSet.of();
    }
    
    Object readResolve() {
        return EmptyImmutableTable.INSTANCE;
    }
    
    static {
        INSTANCE = new EmptyImmutableTable();
    }
}
