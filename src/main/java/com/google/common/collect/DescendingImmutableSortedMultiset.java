// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.collect;

import javax.annotation.Nullable;
import java.util.Comparator;

final class DescendingImmutableSortedMultiset<E> extends ImmutableSortedMultiset<E>
{
    private final transient ImmutableSortedMultiset<E> forward;
    
    DescendingImmutableSortedMultiset(final ImmutableSortedMultiset<E> forward) {
        super(forward.reverseComparator());
        this.forward = forward;
    }
    
    public int count(@Nullable final Object element) {
        return this.forward.count(element);
    }
    
    public Multiset.Entry<E> firstEntry() {
        return this.forward.lastEntry();
    }
    
    public Multiset.Entry<E> lastEntry() {
        return this.forward.firstEntry();
    }
    
    public int size() {
        return this.forward.size();
    }
    
    @Override
    ImmutableSortedSet<E> createElementSet() {
        return this.forward.createDescendingElementSet();
    }
    
    @Override
    ImmutableSortedSet<E> createDescendingElementSet() {
        return this.forward.elementSet();
    }
    
    @Override
    UnmodifiableIterator<Multiset.Entry<E>> descendingEntryIterator() {
        return this.forward.entryIterator();
    }
    
    @Override
    public ImmutableSortedMultiset<E> descendingMultiset() {
        return this.forward;
    }
    
    @Override
    public ImmutableSortedMultiset<E> headMultiset(final E upperBound, final BoundType boundType) {
        return this.forward.tailMultiset(upperBound, boundType).descendingMultiset();
    }
    
    @Override
    public ImmutableSortedMultiset<E> tailMultiset(final E lowerBound, final BoundType boundType) {
        return this.forward.headMultiset(lowerBound, boundType).descendingMultiset();
    }
    
    @Override
    UnmodifiableIterator<Multiset.Entry<E>> entryIterator() {
        return this.forward.descendingEntryIterator();
    }
    
    @Override
    int distinctElements() {
        return this.forward.distinctElements();
    }
    
    @Override
    boolean isPartialView() {
        return this.forward.isPartialView();
    }
}
