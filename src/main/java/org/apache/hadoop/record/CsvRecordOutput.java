// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record;

import java.util.TreeMap;
import java.util.ArrayList;
import java.io.UnsupportedEncodingException;
import java.io.OutputStream;
import java.io.IOException;
import java.io.PrintStream;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class CsvRecordOutput implements RecordOutput
{
    private PrintStream stream;
    private boolean isFirst;
    
    private void throwExceptionOnError(final String tag) throws IOException {
        if (this.stream.checkError()) {
            throw new IOException("Error serializing " + tag);
        }
    }
    
    private void printCommaUnlessFirst() {
        if (!this.isFirst) {
            this.stream.print(",");
        }
        this.isFirst = false;
    }
    
    public CsvRecordOutput(final OutputStream out) {
        this.isFirst = true;
        try {
            this.stream = new PrintStream(out, true, "UTF-8");
        }
        catch (final UnsupportedEncodingException ex) {
            throw new RuntimeException(ex);
        }
    }
    
    @Override
    public void writeByte(final byte b, final String tag) throws IOException {
        this.writeLong(b, tag);
    }
    
    @Override
    public void writeBool(final boolean b, final String tag) throws IOException {
        this.printCommaUnlessFirst();
        final String val = b ? "T" : "F";
        this.stream.print(val);
        this.throwExceptionOnError(tag);
    }
    
    @Override
    public void writeInt(final int i, final String tag) throws IOException {
        this.writeLong(i, tag);
    }
    
    @Override
    public void writeLong(final long l, final String tag) throws IOException {
        this.printCommaUnlessFirst();
        this.stream.print(l);
        this.throwExceptionOnError(tag);
    }
    
    @Override
    public void writeFloat(final float f, final String tag) throws IOException {
        this.writeDouble(f, tag);
    }
    
    @Override
    public void writeDouble(final double d, final String tag) throws IOException {
        this.printCommaUnlessFirst();
        this.stream.print(d);
        this.throwExceptionOnError(tag);
    }
    
    @Override
    public void writeString(final String s, final String tag) throws IOException {
        this.printCommaUnlessFirst();
        this.stream.print(Utils.toCSVString(s));
        this.throwExceptionOnError(tag);
    }
    
    @Override
    public void writeBuffer(final Buffer buf, final String tag) throws IOException {
        this.printCommaUnlessFirst();
        this.stream.print(Utils.toCSVBuffer(buf));
        this.throwExceptionOnError(tag);
    }
    
    @Override
    public void startRecord(final Record r, final String tag) throws IOException {
        if (tag != null && !tag.isEmpty()) {
            this.printCommaUnlessFirst();
            this.stream.print("s{");
            this.isFirst = true;
        }
    }
    
    @Override
    public void endRecord(final Record r, final String tag) throws IOException {
        if (tag == null || tag.isEmpty()) {
            this.stream.print("\n");
            this.isFirst = true;
        }
        else {
            this.stream.print("}");
            this.isFirst = false;
        }
    }
    
    @Override
    public void startVector(final ArrayList v, final String tag) throws IOException {
        this.printCommaUnlessFirst();
        this.stream.print("v{");
        this.isFirst = true;
    }
    
    @Override
    public void endVector(final ArrayList v, final String tag) throws IOException {
        this.stream.print("}");
        this.isFirst = false;
    }
    
    @Override
    public void startMap(final TreeMap v, final String tag) throws IOException {
        this.printCommaUnlessFirst();
        this.stream.print("m{");
        this.isFirst = true;
    }
    
    @Override
    public void endMap(final TreeMap v, final String tag) throws IOException {
        this.stream.print("}");
        this.isFirst = false;
    }
}
