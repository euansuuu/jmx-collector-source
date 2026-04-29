// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.collect;

import java.util.NoSuchElementException;
import java.util.Iterator;
import java.util.ListIterator;
import java.util.List;
import java.util.Collection;
import javax.annotation.Nullable;
import com.google.common.base.Preconditions;
import com.google.common.annotations.GwtCompatible;

@GwtCompatible(serializable = true, emulated = true)
final class EmptyImmutableList extends ImmutableList<Object>
{
    static final EmptyImmutableList INSTANCE;
    static final UnmodifiableListIterator<Object> ITERATOR;
    private static final Object[] EMPTY_ARRAY;
    private static final long serialVersionUID = 0L;
    
    private EmptyImmutableList() {
    }
    
    public int size() {
        return 0;
    }
    
    @Override
    public boolean isEmpty() {
        return true;
    }
    
    @Override
    boolean isPartialView() {
        return false;
    }
    
    @Override
    public boolean contains(final Object target) {
        return false;
    }
    
    @Override
    public UnmodifiableIterator<Object> iterator() {
        return Iterators.emptyIterator();
    }
    
    @Override
    public Object[] toArray() {
        return EmptyImmutableList.EMPTY_ARRAY;
    }
    
    @Override
    public <T> T[] toArray(final T[] a) {
        if (a.length > 0) {
            a[0] = null;
        }
        return a;
    }
    
    public Object get(final int index) {
        Preconditions.checkElementIndex(index, 0);
        throw new AssertionError((Object)"unreachable");
    }
    
    @Override
    public int indexOf(@Nullable final Object target) {
        return -1;
    }
    
    @Override
    public int lastIndexOf(@Nullable final Object target) {
        return -1;
    }
    
    @Override
    public ImmutableList<Object> subList(final int fromIndex, final int toIndex) {
        Preconditions.checkPositionIndexes(fromIndex, toIndex, 0);
        return this;
    }
    
    @Override
    public ImmutableList<Object> reverse() {
        return this;
    }
    
    @Override
    public UnmodifiableListIterator<Object> listIterator() {
        return EmptyImmutableList.ITERATOR;
    }
    
    @Override
    public UnmodifiableListIterator<Object> listIterator(final int start) {
        Preconditions.checkPositionIndex(start, 0);
        return EmptyImmutableList.ITERATOR;
    }
    
    @Override
    public boolean containsAll(final Collection<?> targets) {
        return targets.isEmpty();
    }
    
    @Override
    public boolean equals(@Nullable final Object object) {
        if (object instanceof List) {
            final List<?> that = (List<?>)object;
            return that.isEmpty();
        }
        return false;
    }
    
    @Override
    public int hashCode() {
        return 1;
    }
    
    @Override
    public String toString() {
        return "[]";
    }
    
    Object readResolve() {
        return EmptyImmutableList.INSTANCE;
    }
    
    static {
        INSTANCE = new EmptyImmutableList();
        ITERATOR = new UnmodifiableListIterator<Object>() {
            public boolean hasNext() {
                return false;
            }
            
            public boolean hasPrevious() {
                return false;
            }
            
            public Object next() {
                throw new NoSuchElementException();
            }
            
            public int nextIndex() {
                return 0;
            }
            
            public Object previous() {
                throw new NoSuchElementException();
            }
            
            public int previousIndex() {
                return -1;
            }
        };
        EMPTY_ARRAY = new Object[0];
    }
}
