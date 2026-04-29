// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record;

import java.io.OutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.io.WritableComparable;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public abstract class Record implements WritableComparable, Cloneable
{
    public abstract void serialize(final RecordOutput p0, final String p1) throws IOException;
    
    public abstract void deserialize(final RecordInput p0, final String p1) throws IOException;
    
    @Override
    public abstract int compareTo(final Object p0) throws ClassCastException;
    
    public void serialize(final RecordOutput rout) throws IOException {
        this.serialize(rout, "");
    }
    
    public void deserialize(final RecordInput rin) throws IOException {
        this.deserialize(rin, "");
    }
    
    @Override
    public void write(final DataOutput out) throws IOException {
        final BinaryRecordOutput bout = BinaryRecordOutput.get(out);
        this.serialize(bout);
    }
    
    @Override
    public void readFields(final DataInput din) throws IOException {
        final BinaryRecordInput rin = BinaryRecordInput.get(din);
        this.deserialize(rin);
    }
    
    @Override
    public String toString() {
        try {
            final ByteArrayOutputStream s = new ByteArrayOutputStream();
            final CsvRecordOutput a = new CsvRecordOutput(s);
            this.serialize(a);
            return new String(s.toByteArray(), "UTF-8");
        }
        catch (final Throwable ex) {
            throw new RuntimeException(ex);
        }
    }
}
