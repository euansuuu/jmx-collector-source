// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.collect;

import com.google.common.base.Objects;
import java.util.Map;
import com.google.common.annotations.VisibleForTesting;
import javax.annotation.concurrent.Immutable;
import java.util.Set;
import java.util.Iterator;
import java.util.Collection;
import java.util.Collections;
import com.google.common.base.Preconditions;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import com.google.common.base.Function;
import com.google.common.annotations.GwtCompatible;

@GwtCompatible
abstract class RegularImmutableTable<R, C, V> extends ImmutableTable<R, C, V>
{
    private final ImmutableSet<Table.Cell<R, C, V>> cellSet;
    private static final Function<Table.Cell<Object, Object, Object>, Object> GET_VALUE_FUNCTION;
    @Nullable
    private transient volatile ImmutableList<V> valueList;
    
    private RegularImmutableTable(final ImmutableSet<Table.Cell<R, C, V>> cellSet) {
        this.cellSet = cellSet;
    }
    
    private Function<Table.Cell<R, C, V>, V> getValueFunction() {
        return (Function<Table.Cell<R, C, V>, V>)RegularImmutableTable.GET_VALUE_FUNCTION;
    }
    
    public final ImmutableCollection<V> values() {
        ImmutableList<V> result = this.valueList;
        if (result == null) {
            result = (this.valueList = ImmutableList.copyOf(Iterables.transform((Iterable<Table.Cell<R, C, V>>)this.cellSet(), (Function<? super Table.Cell<R, C, V>, ? extends V>)this.getValueFunction())));
        }
        return result;
    }
    
    public final int size() {
        return this.cellSet().size();
    }
    
    public final boolean containsValue(@Nullable final Object value) {
        return this.values().contains(value);
    }
    
    public final boolean isEmpty() {
        return false;
    }
    
    @Override
    public final ImmutableSet<Table.Cell<R, C, V>> cellSet() {
        return this.cellSet;
    }
    
    static final <R, C, V> RegularImmutableTable<R, C, V> forCells(final List<Table.Cell<R, C, V>> cells, @Nullable final Comparator<? super R> rowComparator, @Nullable final Comparator<? super C> columnComparator) {
        Preconditions.checkNotNull(cells);
        if (rowComparator != null || columnComparator != null) {
            final Comparator<Table.Cell<R, C, V>> comparator = new Comparator<Table.Cell<R, C, V>>() {
                public int compare(final Table.Cell<R, C, V> cell1, final Table.Cell<R, C, V> cell2) {
                    final int rowCompare = (rowComparator == null) ? 0 : rowComparator.compare(cell1.getRowKey(), cell2.getRowKey());
                    if (rowCompare != 0) {
                        return rowCompare;
                    }
                    return (columnComparator == null) ? 0 : columnComparator.compare(cell1.getColumnKey(), cell2.getColumnKey());
                }
            };
            Collections.sort(cells, comparator);
        }
        return forCellsInternal(cells, rowComparator, columnComparator);
    }
    
    static final <R, C, V> RegularImmutableTable<R, C, V> forCells(final Iterable<Table.Cell<R, C, V>> cells) {
        return forCellsInternal(cells, null, null);
    }
    
    private static final <R, C, V> RegularImmutableTable<R, C, V> forCellsInternal(final Iterable<Table.Cell<R, C, V>> cells, @Nullable final Comparator<? super R> rowComparator, @Nullable final Comparator<? super C> columnComparator) {
        final ImmutableSet.Builder<Table.Cell<R, C, V>> cellSetBuilder = ImmutableSet.builder();
        final ImmutableSet.Builder<R> rowSpaceBuilder = ImmutableSet.builder();
        final ImmutableSet.Builder<C> columnSpaceBuilder = ImmutableSet.builder();
        for (final Table.Cell<R, C, V> cell : cells) {
            cellSetBuilder.add(cell);
            rowSpaceBuilder.add(cell.getRowKey());
            columnSpaceBuilder.add(cell.getColumnKey());
        }
        final ImmutableSet<Table.Cell<R, C, V>> cellSet = cellSetBuilder.build();
        ImmutableSet<R> rowSpace = rowSpaceBuilder.build();
        if (rowComparator != null) {
            final List<R> rowList = (List<R>)Lists.newArrayList((Iterable<?>)rowSpace);
            Collections.sort(rowList, rowComparator);
            rowSpace = ImmutableSet.copyOf((Collection<? extends R>)rowList);
        }
        ImmutableSet<C> columnSpace = columnSpaceBuilder.build();
        if (columnComparator != null) {
            final List<C> columnList = (List<C>)Lists.newArrayList((Iterable<?>)columnSpace);
            Collections.sort(columnList, columnComparator);
            columnSpace = ImmutableSet.copyOf((Collection<? extends C>)columnList);
        }
        return (RegularImmutableTable<R, C, V>)((cellSet.size() > rowSpace.size() * columnSpace.size() / 2) ? new DenseImmutableTable<R, C, V>((ImmutableSet<Table.Cell<Object, Object, Object>>)cellSet, (ImmutableSet<Object>)rowSpace, (ImmutableSet<Object>)columnSpace) : new SparseImmutableTable<R, C, V>((ImmutableSet<Table.Cell<Object, Object, Object>>)cellSet, (ImmutableSet<Object>)rowSpace, (ImmutableSet<Object>)columnSpace));
    }
    
    static {
        GET_VALUE_FUNCTION = new Function<Table.Cell<Object, Object, Object>, Object>() {
            public Object apply(final Table.Cell<Object, Object, Object> from) {
                return from.getValue();
            }
        };
    }
    
    @Immutable
    @VisibleForTesting
    static final class SparseImmutableTable<R, C, V> extends RegularImmutableTable<R, C, V>
    {
        private final ImmutableMap<R, Map<C, V>> rowMap;
        private final ImmutableMap<C, Map<R, V>> columnMap;
        
        private static final <A, B, V> Map<A, ImmutableMap.Builder<B, V>> makeIndexBuilder(final ImmutableSet<A> keySpace) {
            final Map<A, ImmutableMap.Builder<B, V>> indexBuilder = (Map<A, ImmutableMap.Builder<B, V>>)Maps.newLinkedHashMap();
            for (final A key : keySpace) {
                indexBuilder.put(key, ImmutableMap.builder());
            }
            return indexBuilder;
        }
        
        private static final <A, B, V> ImmutableMap<A, Map<B, V>> buildIndex(final Map<A, ImmutableMap.Builder<B, V>> indexBuilder) {
            return ImmutableMap.copyOf((Map<? extends A, ? extends Map<B, V>>)Maps.transformValues((Map<? extends K, ImmutableMap.Builder<B, V>>)indexBuilder, (Function<? super ImmutableMap.Builder<B, V>, ? extends V>)new Function<ImmutableMap.Builder<B, V>, Map<B, V>>() {
                public Map<B, V> apply(final ImmutableMap.Builder<B, V> from) {
                    return from.build();
                }
            }));
        }
        
        SparseImmutableTable(final ImmutableSet<Table.Cell<R, C, V>> cellSet, final ImmutableSet<R> rowSpace, final ImmutableSet<C> columnSpace) {
            super(cellSet, null);
            final Map<R, ImmutableMap.Builder<C, V>> rowIndexBuilder = makeIndexBuilder(rowSpace);
            final Map<C, ImmutableMap.Builder<R, V>> columnIndexBuilder = makeIndexBuilder(columnSpace);
            for (final Table.Cell<R, C, V> cell : cellSet) {
                final R rowKey = cell.getRowKey();
                final C columnKey = cell.getColumnKey();
                final V value = cell.getValue();
                rowIndexBuilder.get(rowKey).put(columnKey, value);
                columnIndexBuilder.get(columnKey).put(rowKey, value);
            }
            this.rowMap = buildIndex(rowIndexBuilder);
            this.columnMap = buildIndex(columnIndexBuilder);
        }
        
        @Override
        public ImmutableMap<R, V> column(final C columnKey) {
            Preconditions.checkNotNull(columnKey);
            return Objects.firstNonNull(this.columnMap.get(columnKey), ImmutableMap.of());
        }
        
        @Override
        public ImmutableSet<C> columnKeySet() {
            return this.columnMap.keySet();
        }
        
        @Override
        public ImmutableMap<C, Map<R, V>> columnMap() {
            return this.columnMap;
        }
        
        @Override
        public ImmutableMap<C, V> row(final R rowKey) {
            Preconditions.checkNotNull(rowKey);
            return Objects.firstNonNull(this.rowMap.get(rowKey), ImmutableMap.of());
        }
        
        @Override
        public ImmutableSet<R> rowKeySet() {
            return this.rowMap.keySet();
        }
        
        @Override
        public ImmutableMap<R, Map<C, V>> rowMap() {
            return this.rowMap;
        }
        
        public boolean contains(@Nullable final Object rowKey, @Nullable final Object columnKey) {
            final Map<C, V> row = this.rowMap.get(rowKey);
            return row != null && row.containsKey(columnKey);
        }
        
        public boolean containsColumn(@Nullable final Object columnKey) {
            return this.columnMap.containsKey(columnKey);
        }
        
        public boolean containsRow(@Nullable final Object rowKey) {
            return this.rowMap.containsKey(rowKey);
        }
        
        public V get(@Nullable final Object rowKey, @Nullable final Object columnKey) {
            final Map<C, V> row = this.rowMap.get(rowKey);
            return (row == null) ? null : row.get(columnKey);
        }
    }
    
    @Immutable
    @VisibleForTesting
    static final class DenseImmutableTable<R, C, V> extends RegularImmutableTable<R, C, V>
    {
        private final ImmutableBiMap<R, Integer> rowKeyToIndex;
        private final ImmutableBiMap<C, Integer> columnKeyToIndex;
        private final V[][] values;
        private transient volatile ImmutableMap<C, Map<R, V>> columnMap;
        private transient volatile ImmutableMap<R, Map<C, V>> rowMap;
        
        private static <E> ImmutableBiMap<E, Integer> makeIndex(final ImmutableSet<E> set) {
            final ImmutableBiMap.Builder<E, Integer> indexBuilder = ImmutableBiMap.builder();
            int i = 0;
            for (final E key : set) {
                indexBuilder.put(key, i);
                ++i;
            }
            return indexBuilder.build();
        }
        
        DenseImmutableTable(final ImmutableSet<Table.Cell<R, C, V>> cellSet, final ImmutableSet<R> rowSpace, final ImmutableSet<C> columnSpace) {
            super(cellSet, null);
            final V[][] array = (V[][])new Object[rowSpace.size()][columnSpace.size()];
            this.values = array;
            this.rowKeyToIndex = makeIndex(rowSpace);
            this.columnKeyToIndex = makeIndex(columnSpace);
            for (final Table.Cell<R, C, V> cell : cellSet) {
                final R rowKey = cell.getRowKey();
                final C columnKey = cell.getColumnKey();
                final int rowIndex = this.rowKeyToIndex.get(rowKey);
                final int columnIndex = this.columnKeyToIndex.get(columnKey);
                final V existingValue = this.values[rowIndex][columnIndex];
                Preconditions.checkArgument(existingValue == null, "duplicate key: (%s, %s)", rowKey, columnKey);
                this.values[rowIndex][columnIndex] = cell.getValue();
            }
        }
        
        @Override
        public ImmutableMap<R, V> column(final C columnKey) {
            Preconditions.checkNotNull(columnKey);
            final Integer columnIndexInteger = this.columnKeyToIndex.get(columnKey);
            if (columnIndexInteger == null) {
                return ImmutableMap.of();
            }
            final int columnIndex = columnIndexInteger;
            final ImmutableMap.Builder<R, V> columnBuilder = ImmutableMap.builder();
            for (int i = 0; i < this.values.length; ++i) {
                final V value = this.values[i][columnIndex];
                if (value != null) {
                    columnBuilder.put(this.rowKeyToIndex.inverse().get(i), value);
                }
            }
            return columnBuilder.build();
        }
        
        @Override
        public ImmutableSet<C> columnKeySet() {
            return this.columnKeyToIndex.keySet();
        }
        
        private ImmutableMap<C, Map<R, V>> makeColumnMap() {
            final ImmutableMap.Builder<C, Map<R, V>> columnMapBuilder = ImmutableMap.builder();
            for (int c = 0; c < this.columnKeyToIndex.size(); ++c) {
                final ImmutableMap.Builder<R, V> rowMapBuilder = ImmutableMap.builder();
                for (int r = 0; r < this.rowKeyToIndex.size(); ++r) {
                    final V value = this.values[r][c];
                    if (value != null) {
                        rowMapBuilder.put(this.rowKeyToIndex.inverse().get(r), value);
                    }
                }
                columnMapBuilder.put(this.columnKeyToIndex.inverse().get(c), rowMapBuilder.build());
            }
            return columnMapBuilder.build();
        }
        
        @Override
        public ImmutableMap<C, Map<R, V>> columnMap() {
            ImmutableMap<C, Map<R, V>> result = this.columnMap;
            if (result == null) {
                result = (this.columnMap = this.makeColumnMap());
            }
            return result;
        }
        
        public boolean contains(@Nullable final Object rowKey, @Nullable final Object columnKey) {
            return this.get(rowKey, columnKey) != null;
        }
        
        public boolean containsColumn(@Nullable final Object columnKey) {
            return this.columnKeyToIndex.containsKey(columnKey);
        }
        
        public boolean containsRow(@Nullable final Object rowKey) {
            return this.rowKeyToIndex.containsKey(rowKey);
        }
        
        public V get(@Nullable final Object rowKey, @Nullable final Object columnKey) {
            final Integer rowIndex = this.rowKeyToIndex.get(rowKey);
            final Integer columnIndex = this.columnKeyToIndex.get(columnKey);
            return (rowIndex == null || columnIndex == null) ? null : this.values[rowIndex][columnIndex];
        }
        
        @Override
        public ImmutableMap<C, V> row(final R rowKey) {
            Preconditions.checkNotNull(rowKey);
            final Integer rowIndex = this.rowKeyToIndex.get(rowKey);
            if (rowIndex == null) {
                return ImmutableMap.of();
            }
            final ImmutableMap.Builder<C, V> rowBuilder = ImmutableMap.builder();
            final V[] row = this.values[rowIndex];
            for (int r = 0; r < row.length; ++r) {
                final V value = row[r];
                if (value != null) {
                    rowBuilder.put(this.columnKeyToIndex.inverse().get(r), value);
                }
            }
            return rowBuilder.build();
        }
        
        @Override
        public ImmutableSet<R> rowKeySet() {
            return this.rowKeyToIndex.keySet();
        }
        
        private ImmutableMap<R, Map<C, V>> makeRowMap() {
            final ImmutableMap.Builder<R, Map<C, V>> rowMapBuilder = ImmutableMap.builder();
            for (int r = 0; r < this.values.length; ++r) {
                final V[] row = this.values[r];
                final ImmutableMap.Builder<C, V> columnMapBuilder = ImmutableMap.builder();
                for (int c = 0; c < row.length; ++c) {
                    final V value = row[c];
                    if (value != null) {
                        columnMapBuilder.put(this.columnKeyToIndex.inverse().get(c), value);
                    }
                }
                rowMapBuilder.put(this.rowKeyToIndex.inverse().get(r), columnMapBuilder.build());
            }
            return rowMapBuilder.build();
        }
        
        @Override
        public ImmutableMap<R, Map<C, V>> rowMap() {
            ImmutableMap<R, Map<C, V>> result = this.rowMap;
            if (result == null) {
                result = (this.rowMap = this.makeRowMap());
            }
            return result;
        }
    }
}
