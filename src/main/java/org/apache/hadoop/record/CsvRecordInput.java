// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record;

import java.io.UnsupportedEncodingException;
import java.io.Reader;
import java.io.InputStreamReader;
import java.io.InputStream;
import java.io.IOException;
import java.io.PushbackReader;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class CsvRecordInput implements RecordInput
{
    private PushbackReader stream;
    
    private void throwExceptionOnError(final String tag) throws IOException {
        throw new IOException("Error deserializing " + tag);
    }
    
    private String readField(final String tag) throws IOException {
        try {
            final StringBuilder buf = new StringBuilder();
            while (true) {
                final char c = (char)this.stream.read();
                switch (c) {
                    case ',': {
                        return buf.toString();
                    }
                    case '\n':
                    case '\r':
                    case '}': {
                        this.stream.unread(c);
                        return buf.toString();
                    }
                    default: {
                        buf.append(c);
                        continue;
                    }
                }
            }
        }
        catch (final IOException ex) {
            throw new IOException("Error reading " + tag);
        }
    }
    
    public CsvRecordInput(final InputStream in) {
        try {
            this.stream = new PushbackReader(new InputStreamReader(in, "UTF-8"));
        }
        catch (final UnsupportedEncodingException ex) {
            throw new RuntimeException(ex);
        }
    }
    
    @Override
    public byte readByte(final String tag) throws IOException {
        return (byte)this.readLong(tag);
    }
    
    @Override
    public boolean readBool(final String tag) throws IOException {
        final String sval = this.readField(tag);
        return "T".equals(sval);
    }
    
    @Override
    public int readInt(final String tag) throws IOException {
        return (int)this.readLong(tag);
    }
    
    @Override
    public long readLong(final String tag) throws IOException {
        final String sval = this.readField(tag);
        try {
            final long lval = Long.parseLong(sval);
            return lval;
        }
        catch (final NumberFormatException ex) {
            throw new IOException("Error deserializing " + tag);
        }
    }
    
    @Override
    public float readFloat(final String tag) throws IOException {
        return (float)this.readDouble(tag);
    }
    
    @Override
    public double readDouble(final String tag) throws IOException {
        final String sval = this.readField(tag);
        try {
            final double dval = Double.parseDouble(sval);
            return dval;
        }
        catch (final NumberFormatException ex) {
            throw new IOException("Error deserializing " + tag);
        }
    }
    
    @Override
    public String readString(final String tag) throws IOException {
        final String sval = this.readField(tag);
        return Utils.fromCSVString(sval);
    }
    
    @Override
    public Buffer readBuffer(final String tag) throws IOException {
        final String sval = this.readField(tag);
        return Utils.fromCSVBuffer(sval);
    }
    
    @Override
    public void startRecord(final String tag) throws IOException {
        if (tag != null && !tag.isEmpty()) {
            final char c1 = (char)this.stream.read();
            final char c2 = (char)this.stream.read();
            if (c1 != 's' || c2 != '{') {
                throw new IOException("Error deserializing " + tag);
            }
        }
    }
    
    @Override
    public void endRecord(final String tag) throws IOException {
        char c = (char)this.stream.read();
        if (tag == null || tag.isEmpty()) {
            if (c != '\n' && c != '\r') {
                throw new IOException("Error deserializing record.");
            }
        }
        else {
            if (c != '}') {
                throw new IOException("Error deserializing " + tag);
            }
            c = (char)this.stream.read();
            if (c != ',') {
                this.stream.unread(c);
            }
        }
    }
    
    @Override
    public Index startVector(final String tag) throws IOException {
        final char c1 = (char)this.stream.read();
        final char c2 = (char)this.stream.read();
        if (c1 != 'v' || c2 != '{') {
            throw new IOException("Error deserializing " + tag);
        }
        return new CsvIndex();
    }
    
    @Override
    public void endVector(final String tag) throws IOException {
        char c = (char)this.stream.read();
        if (c != '}') {
            throw new IOException("Error deserializing " + tag);
        }
        c = (char)this.stream.read();
        if (c != ',') {
            this.stream.unread(c);
        }
    }
    
    @Override
    public Index startMap(final String tag) throws IOException {
        final char c1 = (char)this.stream.read();
        final char c2 = (char)this.stream.read();
        if (c1 != 'm' || c2 != '{') {
            throw new IOException("Error deserializing " + tag);
        }
        return new CsvIndex();
    }
    
    @Override
    public void endMap(final String tag) throws IOException {
        char c = (char)this.stream.read();
        if (c != '}') {
            throw new IOException("Error deserializing " + tag);
        }
        c = (char)this.stream.read();
        if (c != ',') {
            this.stream.unread(c);
        }
    }
    
    private class CsvIndex implements Index
    {
        @Override
        public boolean done() {
            char c = '\0';
            try {
                c = (char)CsvRecordInput.this.stream.read();
                CsvRecordInput.this.stream.unread(c);
            }
            catch (final IOException ex) {}
            return c == '}';
        }
        
        @Override
        public void incr() {
        }
    }
}
