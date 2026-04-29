// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record;

import org.apache.hadoop.io.WritableComparable;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.io.WritableComparator;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public abstract class RecordComparator extends WritableComparator
{
    protected RecordComparator(final Class<? extends WritableComparable> recordClass) {
        super(recordClass);
    }
    
    @Override
    public abstract int compare(final byte[] p0, final int p1, final int p2, final byte[] p3, final int p4, final int p5);
    
    public static synchronized void define(final Class c, final RecordComparator comparator) {
        WritableComparator.define(c, comparator);
    }
}
