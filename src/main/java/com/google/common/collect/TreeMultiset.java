// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.collect;

import java.util.Set;
import java.util.SortedSet;
import java.io.ObjectInputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import com.google.common.base.Preconditions;
import java.util.ConcurrentModificationException;
import com.google.common.primitives.Ints;
import java.util.Iterator;
import java.util.Collection;
import javax.annotation.Nullable;
import java.util.Comparator;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.GwtCompatible;
import java.io.Serializable;

@GwtCompatible(emulated = true)
public final class TreeMultiset<E> extends AbstractSortedMultiset<E> implements Serializable
{
    private final transient GeneralRange<E> range;
    private final transient Reference<Node<E>> rootReference;
    private static final BstAggregate<Node<Object>> DISTINCT_AGGREGATE;
    private static final BstAggregate<Node<Object>> SIZE_AGGREGATE;
    private static final BstNodeFactory<Node<Object>> NODE_FACTORY;
    @GwtIncompatible("not needed in emulated source")
    private static final long serialVersionUID = 1L;
    
    public static <E extends Comparable> TreeMultiset<E> create() {
        return new TreeMultiset<E>(Ordering.natural());
    }
    
    public static <E> TreeMultiset<E> create(@Nullable final Comparator<? super E> comparator) {
        return (comparator == null) ? new TreeMultiset<E>((Comparator<? super E>)Ordering.natural()) : new TreeMultiset<E>(comparator);
    }
    
    public static <E extends Comparable> TreeMultiset<E> create(final Iterable<? extends E> elements) {
        final TreeMultiset<E> multiset = create();
        Iterables.addAll(multiset, elements);
        return multiset;
    }
    
    @Override
    public Iterator<E> iterator() {
        return super.iterator();
    }
    
    private TreeMultiset(final Comparator<? super E> comparator) {
        super(comparator);
        this.range = GeneralRange.all(comparator);
        this.rootReference = new Reference<Node<E>>();
    }
    
    private TreeMultiset(final GeneralRange<E> range, final Reference<Node<E>> root) {
        super(range.comparator());
        this.range = range;
        this.rootReference = root;
    }
    
    E checkElement(final Object o) {
        return (E)o;
    }
    
    @Override
    int distinctElements() {
        final Node<E> root = this.rootReference.get();
        return Ints.checkedCast(BstRangeOps.totalInRange(this.distinctAggregate(), this.range, root));
    }
    
    @Override
    public int size() {
        final Node<E> root = this.rootReference.get();
        return Ints.saturatedCast(BstRangeOps.totalInRange(this.sizeAggregate(), this.range, root));
    }
    
    @Override
    public int count(@Nullable final Object element) {
        try {
            final E e = this.checkElement(element);
            if (this.range.contains(e)) {
                final Node<E> node = BstOperations.seek(this.comparator(), this.rootReference.get(), e);
                return countOrZero(node);
            }
            return 0;
        }
        catch (final ClassCastException e2) {
            return 0;
        }
        catch (final NullPointerException e3) {
            return 0;
        }
    }
    
    private int mutate(@Nullable final E e, final MultisetModifier modifier) {
        final BstMutationRule<E, Node<E>> mutationRule = BstMutationRule.createRule((BstModifier<E, Node<E>>)modifier, (BstBalancePolicy<Node<E>>)BstCountBasedBalancePolicies.singleRebalancePolicy((BstAggregate<N>)this.distinctAggregate()), this.nodeFactory());
        final BstMutationResult<E, Node<E>> mutationResult = BstOperations.mutate(this.comparator(), mutationRule, this.rootReference.get(), e);
        if (!this.rootReference.compareAndSet(mutationResult.getOriginalRoot(), mutationResult.getChangedRoot())) {
            throw new ConcurrentModificationException();
        }
        final Node<E> original = mutationResult.getOriginalTarget();
        return countOrZero(original);
    }
    
    @Override
    public int add(final E element, final int occurrences) {
        this.checkElement(element);
        if (occurrences == 0) {
            return this.count(element);
        }
        Preconditions.checkArgument(this.range.contains(element));
        return this.mutate(element, new AddModifier(occurrences));
    }
    
    @Override
    public int remove(@Nullable final Object element, final int occurrences) {
        if (element == null) {
            return 0;
        }
        if (occurrences == 0) {
            return this.count(element);
        }
        try {
            final E e = this.checkElement(element);
            return this.range.contains(e) ? this.mutate(e, new RemoveModifier(occurrences)) : 0;
        }
        catch (final ClassCastException e2) {
            return 0;
        }
    }
    
    @Override
    public boolean setCount(final E element, final int oldCount, final int newCount) {
        this.checkElement(element);
        Preconditions.checkArgument(this.range.contains(element));
        return this.mutate(element, new ConditionalSetCountModifier(oldCount, newCount)) == oldCount;
    }
    
    @Override
    public int setCount(final E element, final int count) {
        this.checkElement(element);
        Preconditions.checkArgument(this.range.contains(element));
        return this.mutate(element, new SetCountModifier(count));
    }
    
    private BstPathFactory<Node<E>, BstInOrderPath<Node<E>>> pathFactory() {
        return BstInOrderPath.inOrderFactory();
    }
    
    @Override
    Iterator<Multiset.Entry<E>> entryIterator() {
        final Node<E> root = this.rootReference.get();
        final BstInOrderPath<Node<E>> startingPath = BstRangeOps.furthestPath(this.range, BstSide.LEFT, this.pathFactory(), root);
        return this.iteratorInDirection(startingPath, BstSide.RIGHT);
    }
    
    @Override
    Iterator<Multiset.Entry<E>> descendingEntryIterator() {
        final Node<E> root = this.rootReference.get();
        final BstInOrderPath<Node<E>> startingPath = BstRangeOps.furthestPath(this.range, BstSide.RIGHT, this.pathFactory(), root);
        return this.iteratorInDirection(startingPath, BstSide.LEFT);
    }
    
    private Iterator<Multiset.Entry<E>> iteratorInDirection(@Nullable final BstInOrderPath<Node<E>> start, final BstSide direction) {
        final Iterator<BstInOrderPath<Node<E>>> pathIterator = new AbstractLinkedIterator<BstInOrderPath<Node<E>>>(start) {
            @Override
            protected BstInOrderPath<Node<E>> computeNext(final BstInOrderPath<Node<E>> previous) {
                if (!previous.hasNext(direction)) {
                    return null;
                }
                final BstInOrderPath<Node<E>> next = previous.next(direction);
                return TreeMultiset.this.range.contains(next.getTip().getKey()) ? next : null;
            }
        };
        return new Iterator<Multiset.Entry<E>>() {
            E toRemove = null;
            
            public boolean hasNext() {
                return pathIterator.hasNext();
            }
            
            public Multiset.Entry<E> next() {
                final BstInOrderPath<Node<E>> path = pathIterator.next();
                return new LiveEntry((Object)(this.toRemove = (E)path.getTip().getKey()), path.getTip().elemCount());
            }
            
            public void remove() {
                Preconditions.checkState(this.toRemove != null);
                TreeMultiset.this.setCount(this.toRemove, 0);
                this.toRemove = null;
            }
        };
    }
    
    @Override
    public void clear() {
        final Node<E> root = this.rootReference.get();
        final Node<E> cleared = BstRangeOps.minusRange(this.range, (BstBalancePolicy<Node<E>>)BstCountBasedBalancePolicies.fullRebalancePolicy((BstAggregate<N>)this.distinctAggregate()), this.nodeFactory(), root);
        if (!this.rootReference.compareAndSet(root, cleared)) {
            throw new ConcurrentModificationException();
        }
    }
    
    public SortedMultiset<E> headMultiset(final E upperBound, final BoundType boundType) {
        Preconditions.checkNotNull(upperBound);
        return new TreeMultiset((GeneralRange<Object>)this.range.intersect(GeneralRange.upTo(this.comparator, upperBound, boundType)), (Reference<Node<Object>>)this.rootReference);
    }
    
    public SortedMultiset<E> tailMultiset(final E lowerBound, final BoundType boundType) {
        Preconditions.checkNotNull(lowerBound);
        return new TreeMultiset((GeneralRange<Object>)this.range.intersect(GeneralRange.downTo(this.comparator, lowerBound, boundType)), (Reference<Node<Object>>)this.rootReference);
    }
    
    @Override
    public Comparator<? super E> comparator() {
        return super.comparator();
    }
    
    private static long sizeOrZero(@Nullable final Node<?> node) {
        return (node == null) ? 0L : ((Node<Object>)node).size;
    }
    
    private static int distinctOrZero(@Nullable final Node<?> node) {
        return (node == null) ? 0 : ((Node<Object>)node).distinct;
    }
    
    private static int countOrZero(@Nullable final Node<?> entry) {
        return (entry == null) ? 0 : entry.elemCount();
    }
    
    private BstAggregate<Node<E>> distinctAggregate() {
        return (BstAggregate<Node<E>>)TreeMultiset.DISTINCT_AGGREGATE;
    }
    
    private BstAggregate<Node<E>> sizeAggregate() {
        return (BstAggregate<Node<E>>)TreeMultiset.SIZE_AGGREGATE;
    }
    
    private BstNodeFactory<Node<E>> nodeFactory() {
        return (BstNodeFactory<Node<E>>)TreeMultiset.NODE_FACTORY;
    }
    
    @GwtIncompatible("java.io.ObjectOutputStream")
    private void writeObject(final ObjectOutputStream stream) throws IOException {
        stream.defaultWriteObject();
        stream.writeObject(this.elementSet().comparator());
        Serialization.writeMultiset((Multiset<Object>)this, stream);
    }
    
    @GwtIncompatible("java.io.ObjectInputStream")
    private void readObject(final ObjectInputStream stream) throws IOException, ClassNotFoundException {
        stream.defaultReadObject();
        final Comparator<? super E> comparator = (Comparator<? super E>)stream.readObject();
        Serialization.getFieldSetter((Class<TreeMultiset>)AbstractSortedMultiset.class, "comparator").set(this, comparator);
        Serialization.getFieldSetter(TreeMultiset.class, "range").set(this, GeneralRange.all((Comparator<? super Object>)comparator));
        Serialization.getFieldSetter(TreeMultiset.class, "rootReference").set(this, new Reference());
        Serialization.populateMultiset((Multiset<Object>)this, stream);
    }
    
    static {
        DISTINCT_AGGREGATE = new BstAggregate<Node<Object>>() {
            public int entryValue(final Node<Object> entry) {
                return 1;
            }
            
            public long treeValue(@Nullable final Node<Object> tree) {
                return distinctOrZero(tree);
            }
        };
        SIZE_AGGREGATE = new BstAggregate<Node<Object>>() {
            public int entryValue(final Node<Object> entry) {
                return entry.elemCount();
            }
            
            public long treeValue(@Nullable final Node<Object> tree) {
                return sizeOrZero(tree);
            }
        };
        NODE_FACTORY = new BstNodeFactory<Node<Object>>() {
            @Override
            public Node<Object> createNode(final Node<Object> source, @Nullable final Node<Object> left, @Nullable final Node<Object> right) {
                return new Node<Object>(source.getKey(), source.elemCount(), left, right);
            }
        };
    }
    
    static final class Reference<T>
    {
        T value;
        
        public Reference() {
        }
        
        public T get() {
            return this.value;
        }
        
        public boolean compareAndSet(final T expected, final T newValue) {
            if (this.value == expected) {
                this.value = newValue;
                return true;
            }
            return false;
        }
    }
    
    class LiveEntry extends Multisets.AbstractEntry<E>
    {
        private Node<E> expectedRoot;
        private final E element;
        private int count;
        
        private LiveEntry(final E element, final int count) {
            this.expectedRoot = TreeMultiset.this.rootReference.get();
            this.element = element;
            this.count = count;
        }
        
        public E getElement() {
            return this.element;
        }
        
        public int getCount() {
            if (TreeMultiset.this.rootReference.get() == this.expectedRoot) {
                return this.count;
            }
            this.expectedRoot = TreeMultiset.this.rootReference.get();
            return this.count = TreeMultiset.this.count(this.element);
        }
    }
    
    private static final class Node<E> extends BstNode<E, Node<E>> implements Serializable
    {
        private final long size;
        private final int distinct;
        private static final long serialVersionUID = 0L;
        
        private Node(final E key, final int elemCount, @Nullable final Node<E> left, @Nullable final Node<E> right) {
            super(key, left, right);
            Preconditions.checkArgument(elemCount > 0);
            this.size = elemCount + sizeOrZero(left) + sizeOrZero(right);
            this.distinct = 1 + distinctOrZero(left) + distinctOrZero(right);
        }
        
        int elemCount() {
            final long result = this.size - sizeOrZero(this.childOrNull(BstSide.LEFT)) - sizeOrZero(this.childOrNull(BstSide.RIGHT));
            return Ints.checkedCast(result);
        }
        
        private Node(final E key, final int elemCount) {
            this(key, elemCount, null, null);
        }
    }
    
    private abstract class MultisetModifier implements BstModifier<E, Node<E>>
    {
        abstract int newCount(final int p0);
        
        @Nullable
        public BstModificationResult<Node<E>> modify(final E key, @Nullable final Node<E> originalEntry) {
            final int oldCount = countOrZero(originalEntry);
            final int newCount = this.newCount(oldCount);
            if (oldCount == newCount) {
                return BstModificationResult.identity(originalEntry);
            }
            if (newCount == 0) {
                return BstModificationResult.rebalancingChange(originalEntry, null);
            }
            if (oldCount == 0) {
                return BstModificationResult.rebalancingChange(null, new Node<E>((Object)key, newCount));
            }
            return BstModificationResult.rebuildingChange(originalEntry, new Node<E>(originalEntry.getKey(), newCount));
        }
    }
    
    private final class AddModifier extends MultisetModifier
    {
        private final int countToAdd;
        
        private AddModifier(final int countToAdd) {
            Preconditions.checkArgument(countToAdd > 0);
            this.countToAdd = countToAdd;
        }
        
        @Override
        int newCount(final int oldCount) {
            Preconditions.checkArgument(this.countToAdd <= Integer.MAX_VALUE - oldCount, (Object)"Cannot add this many elements");
            return oldCount + this.countToAdd;
        }
    }
    
    private final class RemoveModifier extends MultisetModifier
    {
        private final int countToRemove;
        
        private RemoveModifier(final int countToRemove) {
            Preconditions.checkArgument(countToRemove > 0);
            this.countToRemove = countToRemove;
        }
        
        @Override
        int newCount(final int oldCount) {
            return Math.max(0, oldCount - this.countToRemove);
        }
    }
    
    private final class SetCountModifier extends MultisetModifier
    {
        private final int countToSet;
        
        private SetCountModifier(final int countToSet) {
            Preconditions.checkArgument(countToSet >= 0);
            this.countToSet = countToSet;
        }
        
        @Override
        int newCount(final int oldCount) {
            return this.countToSet;
        }
    }
    
    private final class ConditionalSetCountModifier extends MultisetModifier
    {
        private final int expectedCount;
        private final int setCount;
        
        private ConditionalSetCountModifier(final int expectedCount, final int setCount) {
            Preconditions.checkArgument(setCount >= 0 & expectedCount >= 0);
            this.expectedCount = expectedCount;
            this.setCount = setCount;
        }
        
        @Override
        int newCount(final int oldCount) {
            return (oldCount == this.expectedCount) ? this.setCount : oldCount;
        }
    }
}
