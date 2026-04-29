// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

import java.io.ObjectInputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.Serializable;

public class DoubleAdder extends Striped64 implements Serializable
{
    private static final long serialVersionUID = 7249069246863182397L;
    
    @Override
    final long fn(final long v, final long x) {
        return Double.doubleToRawLongBits(Double.longBitsToDouble(v) + Double.longBitsToDouble(x));
    }
    
    public void add(final double x) {
        final Cell[] as;
        final long b;
        if ((as = this.cells) != null || !this.casBase(b = this.base, Double.doubleToRawLongBits(Double.longBitsToDouble(b) + x))) {
            boolean uncontended = true;
            final int[] hc;
            final int n;
            final Cell a;
            final long v;
            if ((hc = DoubleAdder.threadHashCode.get()) == null || as == null || (n = as.length) < 1 || (a = as[n - 1 & hc[0]]) == null || !(uncontended = a.cas(v = a.value, Double.doubleToRawLongBits(Double.longBitsToDouble(v) + x)))) {
                this.retryUpdate(Double.doubleToRawLongBits(x), hc, uncontended);
            }
        }
    }
    
    public double sum() {
        Cell[] as;
        long b;
        for (as = this.cells, b = this.base; as != null && (this.busy != 0 || this.cells != as || this.base != b); as = this.cells, b = this.base) {
            Thread.yield();
        }
        double sum = Double.longBitsToDouble(b);
        if (as != null) {
            for (final Cell a : as) {
                if (a != null) {
                    sum += Double.longBitsToDouble(a.value);
                }
            }
        }
        return sum;
    }
    
    public void reset() {
        this.internalReset(0L);
    }
    
    public void set(final double x) {
        Cell[] as;
        while ((as = this.cells) != null) {
            if (this.busy == 0 && this.casBusy()) {
                try {
                    if (this.cells == as) {
                        this.cells = null;
                        this.base = Double.doubleToLongBits(x);
                        return;
                    }
                    continue;
                }
                finally {
                    this.busy = 0;
                }
                continue;
            }
        }
        this.base = Double.doubleToLongBits(x);
    }
    
    public double sumThenReset() {
        final Cell[] as = this.cells;
        double sum = Double.longBitsToDouble(this.base);
        this.base = 0L;
        if (as != null) {
            for (final Cell a : as) {
                if (a != null) {
                    final long v = a.value;
                    a.value = 0L;
                    sum += Double.longBitsToDouble(v);
                }
            }
        }
        return sum;
    }
    
    @Override
    public String toString() {
        return Double.toString(this.sum());
    }
    
    @Override
    public double doubleValue() {
        return this.sum();
    }
    
    @Override
    public long longValue() {
        return (long)this.sum();
    }
    
    @Override
    public int intValue() {
        return (int)this.sum();
    }
    
    @Override
    public float floatValue() {
        return (float)this.sum();
    }
    
    private void writeObject(final ObjectOutputStream s) throws IOException {
        s.defaultWriteObject();
        s.writeDouble(this.sum());
    }
    
    private void readObject(final ObjectInputStream s) throws IOException, ClassNotFoundException {
        s.defaultReadObject();
        this.busy = 0;
        this.cells = null;
        this.base = Double.doubleToRawLongBits(s.readDouble());
    }
}
