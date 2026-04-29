// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import java.io.DataOutputStream;

@InterfaceAudience.Public
@InterfaceStability.Stable
public class FSDataOutputStream extends DataOutputStream implements Syncable, CanSetDropBehind
{
    private final OutputStream wrappedStream;
    
    @Deprecated
    public FSDataOutputStream(final OutputStream out) throws IOException {
        this(out, null);
    }
    
    public FSDataOutputStream(final OutputStream out, final FileSystem.Statistics stats) throws IOException {
        this(out, stats, 0L);
    }
    
    public FSDataOutputStream(final OutputStream out, final FileSystem.Statistics stats, final long startPosition) throws IOException {
        super(new PositionCache(out, stats, startPosition));
        this.wrappedStream = out;
    }
    
    public long getPos() throws IOException {
        return ((PositionCache)this.out).getPos();
    }
    
    @Override
    public void close() throws IOException {
        this.out.close();
    }
    
    @InterfaceAudience.LimitedPrivate({ "HDFS" })
    public OutputStream getWrappedStream() {
        return this.wrappedStream;
    }
    
    @Deprecated
    @Override
    public void sync() throws IOException {
        if (this.wrappedStream instanceof Syncable) {
            ((Syncable)this.wrappedStream).sync();
        }
    }
    
    @Override
    public void hflush() throws IOException {
        if (this.wrappedStream instanceof Syncable) {
            ((Syncable)this.wrappedStream).hflush();
        }
        else {
            this.wrappedStream.flush();
        }
    }
    
    @Override
    public void hsync() throws IOException {
        if (this.wrappedStream instanceof Syncable) {
            ((Syncable)this.wrappedStream).hsync();
        }
        else {
            this.wrappedStream.flush();
        }
    }
    
    @Override
    public void setDropBehind(final Boolean dropBehind) throws IOException {
        try {
            ((CanSetDropBehind)this.wrappedStream).setDropBehind(dropBehind);
        }
        catch (final ClassCastException e) {
            throw new UnsupportedOperationException("the wrapped stream does not support setting the drop-behind caching setting.");
        }
    }
    
    private static class PositionCache extends FilterOutputStream
    {
        private FileSystem.Statistics statistics;
        long position;
        
        public PositionCache(final OutputStream out, final FileSystem.Statistics stats, final long pos) throws IOException {
            super(out);
            this.statistics = stats;
            this.position = pos;
        }
        
        @Override
        public void write(final int b) throws IOException {
            this.out.write(b);
            ++this.position;
            if (this.statistics != null) {
                this.statistics.incrementBytesWritten(1L);
            }
        }
        
        @Override
        public void write(final byte[] b, final int off, final int len) throws IOException {
            this.out.write(b, off, len);
            this.position += len;
            if (this.statistics != null) {
                this.statistics.incrementBytesWritten(len);
            }
        }
        
        public long getPos() throws IOException {
            return this.position;
        }
        
        @Override
        public void close() throws IOException {
            if (this.out != null) {
                this.out.close();
            }
        }
    }
}
