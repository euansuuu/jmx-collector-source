// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.base;

import java.util.Collections;
import java.util.Iterator;
import java.util.Set;
import javax.annotation.Nullable;
import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.Beta;
import java.io.Serializable;

@Beta
@GwtCompatible
public abstract class Optional<T> implements Serializable
{
    private static final long serialVersionUID = 0L;
    
    public static <T> Optional<T> absent() {
        return (Optional<T>)Absent.INSTANCE;
    }
    
    public static <T> Optional<T> of(final T reference) {
        return new Present<T>(Preconditions.checkNotNull(reference));
    }
    
    public static <T> Optional<T> fromNullable(@Nullable final T nullableReference) {
        return (nullableReference == null) ? absent() : new Present<T>(nullableReference);
    }
    
    private Optional() {
    }
    
    public abstract boolean isPresent();
    
    public abstract T get();
    
    public abstract T or(final T p0);
    
    public abstract Optional<T> or(final Optional<? extends T> p0);
    
    public abstract T or(final Supplier<? extends T> p0);
    
    @Nullable
    public abstract T orNull();
    
    public abstract Set<T> asSet();
    
    @Override
    public abstract boolean equals(@Nullable final Object p0);
    
    @Override
    public abstract int hashCode();
    
    @Override
    public abstract String toString();
    
    public static <T> Iterable<T> presentInstances(final Iterable<Optional<T>> optionals) {
        Preconditions.checkNotNull(optionals);
        return new Iterable<T>() {
            public Iterator<T> iterator() {
                return new AbstractIterator<T>() {
                    private final Iterator<Optional<T>> iterator = Preconditions.checkNotNull(optionals.iterator());
                    
                    @Override
                    protected T computeNext() {
                        while (this.iterator.hasNext()) {
                            final Optional<T> optional = this.iterator.next();
                            if (optional.isPresent()) {
                                return optional.get();
                            }
                        }
                        return this.endOfData();
                    }
                };
            }
        };
    }
    
    private static final class Present<T> extends Optional<T>
    {
        private final T reference;
        private static final long serialVersionUID = 0L;
        
        Present(final T reference) {
            super(null);
            this.reference = reference;
        }
        
        @Override
        public boolean isPresent() {
            return true;
        }
        
        @Override
        public T get() {
            return this.reference;
        }
        
        @Override
        public T or(final T defaultValue) {
            Preconditions.checkNotNull(defaultValue, (Object)"use orNull() instead of or(null)");
            return this.reference;
        }
        
        @Override
        public Optional<T> or(final Optional<? extends T> secondChoice) {
            Preconditions.checkNotNull(secondChoice);
            return this;
        }
        
        @Override
        public T or(final Supplier<? extends T> supplier) {
            Preconditions.checkNotNull(supplier);
            return this.reference;
        }
        
        @Override
        public T orNull() {
            return this.reference;
        }
        
        @Override
        public Set<T> asSet() {
            return Collections.singleton(this.reference);
        }
        
        @Override
        public boolean equals(@Nullable final Object object) {
            if (object instanceof Present) {
                final Present<?> other = (Present<?>)object;
                return this.reference.equals(other.reference);
            }
            return false;
        }
        
        @Override
        public int hashCode() {
            return 1502476572 + this.reference.hashCode();
        }
        
        @Override
        public String toString() {
            return "Optional.of(" + this.reference + ")";
        }
    }
    
    private static final class Absent extends Optional<Object>
    {
        private static final Absent INSTANCE;
        private static final long serialVersionUID = 0L;
        
        private Absent() {
            super(null);
        }
        
        @Override
        public boolean isPresent() {
            return false;
        }
        
        @Override
        public Object get() {
            throw new IllegalStateException("value is absent");
        }
        
        @Override
        public Object or(final Object defaultValue) {
            return Preconditions.checkNotNull(defaultValue, (Object)"use orNull() instead of or(null)");
        }
        
        @Override
        public Optional<Object> or(final Optional<?> secondChoice) {
            return Preconditions.checkNotNull(secondChoice);
        }
        
        @Override
        public Object or(final Supplier<?> supplier) {
            return Preconditions.checkNotNull(supplier.get(), (Object)"use orNull() instead of a Supplier that returns null");
        }
        
        @Nullable
        @Override
        public Object orNull() {
            return null;
        }
        
        @Override
        public Set<Object> asSet() {
            return Collections.emptySet();
        }
        
        @Override
        public boolean equals(@Nullable final Object object) {
            return object == this;
        }
        
        @Override
        public int hashCode() {
            return 1502476572;
        }
        
        @Override
        public String toString() {
            return "Optional.absent()";
        }
        
        private Object readResolve() {
            return Absent.INSTANCE;
        }
        
        static {
            INSTANCE = new Absent();
        }
    }
}
