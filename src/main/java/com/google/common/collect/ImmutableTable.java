// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.collect;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import java.util.Map;
import com.google.common.base.Preconditions;
import java.util.Iterator;
import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.Beta;

@Beta
@GwtCompatible
public abstract class ImmutableTable<R, C, V> implements Table<R, C, V>
{
    public static final <R, C, V> ImmutableTable<R, C, V> of() {
        return (ImmutableTable<R, C, V>)EmptyImmutableTable.INSTANCE;
    }
    
    public static final <R, C, V> ImmutableTable<R, C, V> of(final R rowKey, final C columnKey, final V value) {
        return new SingletonImmutableTable<R, C, V>(rowKey, columnKey, value);
    }
    
    public static final <R, C, V> ImmutableTable<R, C, V> copyOf(final Table<? extends R, ? extends C, ? extends V> table) {
        if (table instanceof ImmutableTable) {
            final ImmutableTable<R, C, V> parameterizedTable = (ImmutableTable)table;
            return parameterizedTable;
        }
        final int size = table.size();
        switch (size) {
            case 0: {
                return of();
            }
            case 1: {
                final Cell<? extends R, ? extends C, ? extends V> onlyCell = Iterables.getOnlyElement(table.cellSet());
                return of((R)onlyCell.getRowKey(), (C)onlyCell.getColumnKey(), (V)onlyCell.getValue());
            }
            default: {
                final ImmutableSet.Builder<Cell<R, C, V>> cellSetBuilder = ImmutableSet.builder();
                for (final Cell<? extends R, ? extends C, ? extends V> cell : table.cellSet()) {
                    cellSetBuilder.add(cellOf((R)cell.getRowKey(), (C)cell.getColumnKey(), (V)cell.getValue()));
                }
                return RegularImmutableTable.forCells(cellSetBuilder.build());
            }
        }
    }
    
    public static final <R, C, V> Builder<R, C, V> builder() {
        return new Builder<R, C, V>();
    }
    
    static <R, C, V> Cell<R, C, V> cellOf(final R rowKey, final C columnKey, final V value) {
        return Tables.immutableCell((R)Preconditions.checkNotNull((R)rowKey), (C)Preconditions.checkNotNull((C)columnKey), (V)Preconditions.checkNotNull((V)value));
    }
    
    ImmutableTable() {
    }
    
    public abstract ImmutableSet<Cell<R, C, V>> cellSet();
    
    public abstract ImmutableMap<R, V> column(final C p0);
    
    public abstract ImmutableSet<C> columnKeySet();
    
    public abstract ImmutableMap<C, Map<R, V>> columnMap();
    
    public abstract ImmutableMap<C, V> row(final R p0);
    
    public abstract ImmutableSet<R> rowKeySet();
    
    public abstract ImmutableMap<R, Map<C, V>> rowMap();
    
    public final void clear() {
        throw new UnsupportedOperationException();
    }
    
    public final V put(final R rowKey, final C columnKey, final V value) {
        throw new UnsupportedOperationException();
    }
    
    public final void putAll(final Table<? extends R, ? extends C, ? extends V> table) {
        throw new UnsupportedOperationException();
    }
    
    public final V remove(final Object rowKey, final Object columnKey) {
        throw new UnsupportedOperationException();
    }
    
    @Override
    public boolean equals(@Nullable final Object obj) {
        if (obj == this) {
            return true;
        }
        if (obj instanceof Table) {
            final Table<?, ?, ?> that = (Table<?, ?, ?>)obj;
            return this.cellSet().equals(that.cellSet());
        }
        return false;
    }
    
    @Override
    public int hashCode() {
        return this.cellSet().hashCode();
    }
    
    @Override
    public String toString() {
        return this.rowMap().toString();
    }
    
    public static final class Builder<R, C, V>
    {
        private final List<Cell<R, C, V>> cells;
        private Comparator<? super R> rowComparator;
        private Comparator<? super C> columnComparator;
        
        public Builder() {
            this.cells = (List<Cell<R, C, V>>)Lists.newArrayList();
        }
        
        public Builder<R, C, V> orderRowsBy(final Comparator<? super R> rowComparator) {
            this.rowComparator = Preconditions.checkNotNull(rowComparator);
            return this;
        }
        
        public Builder<R, C, V> orderColumnsBy(final Comparator<? super C> columnComparator) {
            this.columnComparator = Preconditions.checkNotNull(columnComparator);
            return this;
        }
        
        public Builder<R, C, V> put(final R rowKey, final C columnKey, final V value) {
            this.cells.add(ImmutableTable.cellOf(rowKey, columnKey, value));
            return this;
        }
        
        public Builder<R, C, V> put(final Cell<? extends R, ? extends C, ? extends V> cell) {
            if (cell instanceof Tables.ImmutableCell) {
                Preconditions.checkNotNull(cell.getRowKey());
                Preconditions.checkNotNull(cell.getColumnKey());
                Preconditions.checkNotNull(cell.getValue());
                final Cell<R, C, V> immutableCell = (Cell<R, C, V>)cell;
                this.cells.add(immutableCell);
            }
            else {
                this.put(cell.getRowKey(), cell.getColumnKey(), cell.getValue());
            }
            return this;
        }
        
        public Builder<R, C, V> putAll(final Table<? extends R, ? extends C, ? extends V> table) {
            for (final Cell<? extends R, ? extends C, ? extends V> cell : table.cellSet()) {
                this.put(cell);
            }
            return this;
        }
        
        public ImmutableTable<R, C, V> build() {
            final int size = this.cells.size();
            switch (size) {
                case 0: {
                    return ImmutableTable.of();
                }
                case 1: {
                    return new SingletonImmutableTable<R, C, V>(Iterables.getOnlyElement(this.cells));
                }
                default: {
                    return RegularImmutableTable.forCells(this.cells, this.rowComparator, this.columnComparator);
                }
            }
        }
    }
}
