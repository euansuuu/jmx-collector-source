// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.base;

import java.util.Arrays;
import javax.annotation.Nullable;
import com.google.common.annotations.GwtCompatible;

@GwtCompatible
public final class Objects
{
    private Objects() {
    }
    
    public static boolean equal(@Nullable final Object a, @Nullable final Object b) {
        return a == b || (a != null && a.equals(b));
    }
    
    public static int hashCode(@Nullable final Object... objects) {
        return Arrays.hashCode(objects);
    }
    
    public static ToStringHelper toStringHelper(final Object self) {
        return new ToStringHelper(simpleName(self.getClass()));
    }
    
    public static ToStringHelper toStringHelper(final Class<?> clazz) {
        return new ToStringHelper(simpleName(clazz));
    }
    
    public static ToStringHelper toStringHelper(final String className) {
        return new ToStringHelper(className);
    }
    
    private static String simpleName(final Class<?> clazz) {
        String name = clazz.getName();
        name = name.replaceAll("\\$[0-9]+", "\\$");
        int start = name.lastIndexOf(36);
        if (start == -1) {
            start = name.lastIndexOf(46);
        }
        return name.substring(start + 1);
    }
    
    public static <T> T firstNonNull(@Nullable final T first, @Nullable final T second) {
        return (first != null) ? first : Preconditions.checkNotNull(second);
    }
    
    public static final class ToStringHelper
    {
        private final StringBuilder builder;
        private boolean needsSeparator;
        
        private ToStringHelper(final String className) {
            this.needsSeparator = false;
            Preconditions.checkNotNull(className);
            this.builder = new StringBuilder(32).append(className).append('{');
        }
        
        public ToStringHelper add(final String name, @Nullable final Object value) {
            this.checkNameAndAppend(name).append(value);
            return this;
        }
        
        public ToStringHelper add(final String name, final boolean value) {
            this.checkNameAndAppend(name).append(value);
            return this;
        }
        
        public ToStringHelper add(final String name, final char value) {
            this.checkNameAndAppend(name).append(value);
            return this;
        }
        
        public ToStringHelper add(final String name, final double value) {
            this.checkNameAndAppend(name).append(value);
            return this;
        }
        
        public ToStringHelper add(final String name, final float value) {
            this.checkNameAndAppend(name).append(value);
            return this;
        }
        
        public ToStringHelper add(final String name, final int value) {
            this.checkNameAndAppend(name).append(value);
            return this;
        }
        
        public ToStringHelper add(final String name, final long value) {
            this.checkNameAndAppend(name).append(value);
            return this;
        }
        
        private StringBuilder checkNameAndAppend(final String name) {
            Preconditions.checkNotNull(name);
            return this.maybeAppendSeparator().append(name).append('=');
        }
        
        public ToStringHelper addValue(@Nullable final Object value) {
            this.maybeAppendSeparator().append(value);
            return this;
        }
        
        public ToStringHelper addValue(final boolean value) {
            this.maybeAppendSeparator().append(value);
            return this;
        }
        
        public ToStringHelper addValue(final char value) {
            this.maybeAppendSeparator().append(value);
            return this;
        }
        
        public ToStringHelper addValue(final double value) {
            this.maybeAppendSeparator().append(value);
            return this;
        }
        
        public ToStringHelper addValue(final float value) {
            this.maybeAppendSeparator().append(value);
            return this;
        }
        
        public ToStringHelper addValue(final int value) {
            this.maybeAppendSeparator().append(value);
            return this;
        }
        
        public ToStringHelper addValue(final long value) {
            this.maybeAppendSeparator().append(value);
            return this;
        }
        
        @Override
        public String toString() {
            try {
                return this.builder.append('}').toString();
            }
            finally {
                this.builder.setLength(this.builder.length() - 1);
            }
        }
        
        private StringBuilder maybeAppendSeparator() {
            if (this.needsSeparator) {
                return this.builder.append(", ");
            }
            this.needsSeparator = true;
            return this.builder;
        }
    }
}
