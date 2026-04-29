// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.collect;

import com.google.common.base.Preconditions;
import javax.annotation.Nullable;
import java.util.Comparator;

final class EmptyImmutableSortedMultiset<E> extends ImmutableSortedMultiset<E>
{
    EmptyImmutableSortedMultiset(final Comparator<? super E> comparator) {
        super(comparator);
    }
    
    public Multiset.Entry<E> firstEntry() {
        return null;
    }
    
    public Multiset.Entry<E> lastEntry() {
        return null;
    }
    
    public int count(@Nullable final Object element) {
        return 0;
    }
    
    public int size() {
        return 0;
    }
    
    @Override
    ImmutableSortedSet<E> createElementSet() {
        return ImmutableSortedSet.emptySet(this.comparator());
    }
    
    @Override
    ImmutableSortedSet<E> createDescendingElementSet() {
        return ImmutableSortedSet.emptySet(this.reverseComparator());
    }
    
    @Override
    UnmodifiableIterator<Multiset.Entry<E>> descendingEntryIterator() {
        return Iterators.emptyIterator();
    }
    
    @Override
    UnmodifiableIterator<Multiset.Entry<E>> entryIterator() {
        return Iterators.emptyIterator();
    }
    
    @Override
    public ImmutableSortedMultiset<E> headMultiset(final E upperBound, final BoundType boundType) {
        Preconditions.checkNotNull(upperBound);
        Preconditions.checkNotNull(boundType);
        return this;
    }
    
    @Override
    public ImmutableSortedMultiset<E> tailMultiset(final E lowerBound, final BoundType boundType) {
        Preconditions.checkNotNull(lowerBound);
        Preconditions.checkNotNull(boundType);
        return this;
    }
    
    @Override
    int distinctElements() {
        return 0;
    }
    
    @Override
    boolean isPartialView() {
        return false;
    }
}
