// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

import java.util.Arrays;
import java.util.ListIterator;
import java.util.LinkedList;

class CKMSQuantiles
{
    private int count;
    private int compressIdx;
    protected LinkedList<Item> sample;
    private double[] buffer;
    private int bufferCount;
    private final Quantile[] quantiles;
    
    public CKMSQuantiles(final Quantile[] quantiles) {
        this.count = 0;
        this.compressIdx = 0;
        this.buffer = new double[500];
        this.bufferCount = 0;
        this.quantiles = quantiles;
        this.sample = new LinkedList<Item>();
    }
    
    public void insert(final double value) {
        this.buffer[this.bufferCount] = value;
        ++this.bufferCount;
        if (this.bufferCount == this.buffer.length) {
            this.insertBatch();
            this.compress();
        }
    }
    
    public double get(final double q) {
        this.insertBatch();
        this.compress();
        if (this.sample.size() == 0) {
            return Double.NaN;
        }
        int rankMin = 0;
        final int desired = (int)(q * this.count);
        final ListIterator<Item> it = this.sample.listIterator();
        Item cur = it.next();
        while (it.hasNext()) {
            final Item prev = cur;
            cur = it.next();
            rankMin += prev.g;
            if (rankMin + cur.g + cur.delta > desired + this.allowableError(desired) / 2.0) {
                return prev.value;
            }
        }
        return this.sample.getLast().value;
    }
    
    private double allowableError(final int rank) {
        final int size = this.sample.size();
        double minError = size + 1;
        for (final Quantile q : this.quantiles) {
            double error;
            if (rank <= q.quantile * size) {
                error = q.u * (size - rank);
            }
            else {
                error = q.v * rank;
            }
            if (error < minError) {
                minError = error;
            }
        }
        return minError;
    }
    
    private boolean insertBatch() {
        if (this.bufferCount == 0) {
            return false;
        }
        Arrays.sort(this.buffer, 0, this.bufferCount);
        int start = 0;
        if (this.sample.size() == 0) {
            final Item newItem = new Item(this.buffer[0], 1, 0);
            this.sample.add(newItem);
            ++start;
            ++this.count;
        }
        final ListIterator<Item> it = this.sample.listIterator();
        Item item = it.next();
        for (int i = start; i < this.bufferCount; ++i) {
            double v;
            for (v = this.buffer[i]; it.nextIndex() < this.sample.size() && item.value < v; item = it.next()) {}
            if (item.value > v) {
                it.previous();
            }
            int delta;
            if (it.previousIndex() == 0 || it.nextIndex() == this.sample.size()) {
                delta = 0;
            }
            else {
                delta = (int)Math.floor(this.allowableError(it.nextIndex())) - 1;
            }
            final Item newItem2 = new Item(v, 1, delta);
            it.add(newItem2);
            ++this.count;
            item = newItem2;
        }
        this.bufferCount = 0;
        return true;
    }
    
    private void compress() {
        if (this.sample.size() < 2) {
            return;
        }
        final ListIterator<Item> it = this.sample.listIterator();
        int removed = 0;
        Item prev = null;
        Item next = it.next();
        while (it.hasNext()) {
            prev = next;
            next = it.next();
            if (prev.g + next.g + next.delta <= this.allowableError(it.previousIndex())) {
                final Item item = next;
                item.g += prev.g;
                it.previous();
                it.previous();
                it.remove();
                it.next();
                ++removed;
            }
        }
    }
    
    private class Item
    {
        public final double value;
        public int g;
        public final int delta;
        
        public Item(final double value, final int lower_delta, final int delta) {
            this.value = value;
            this.g = lower_delta;
            this.delta = delta;
        }
        
        @Override
        public String toString() {
            return String.format("I{val=%.3f, g=%d, del=%d}", this.value, this.g, this.delta);
        }
    }
    
    public static class Quantile
    {
        public final double quantile;
        public final double error;
        public final double u;
        public final double v;
        
        public Quantile(final double quantile, final double error) {
            this.quantile = quantile;
            this.error = error;
            this.u = 2.0 * error / (1.0 - quantile);
            this.v = 2.0 * error / quantile;
        }
        
        @Override
        public String toString() {
            return String.format("Q{q=%.3f, eps=%.3f}", this.quantile, this.error);
        }
    }
}
