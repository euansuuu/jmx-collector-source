// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import java.io.EOFException;
import java.io.IOException;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import java.io.InputStream;

@InterfaceAudience.LimitedPrivate({ "HDFS" })
@InterfaceStability.Unstable
public abstract class FSInputStream extends InputStream implements Seekable, PositionedReadable
{
    @Override
    public abstract void seek(final long p0) throws IOException;
    
    @Override
    public abstract long getPos() throws IOException;
    
    @Override
    public abstract boolean seekToNewSource(final long p0) throws IOException;
    
    @Override
    public int read(final long position, final byte[] buffer, final int offset, final int length) throws IOException {
        synchronized (this) {
            final long oldPos = this.getPos();
            int nread = -1;
            try {
                this.seek(position);
                nread = this.read(buffer, offset, length);
            }
            finally {
                this.seek(oldPos);
            }
            return nread;
        }
    }
    
    @Override
    public void readFully(final long position, final byte[] buffer, final int offset, final int length) throws IOException {
        int nbytes;
        for (int nread = 0; nread < length; nread += nbytes) {
            nbytes = this.read(position + nread, buffer, offset + nread, length - nread);
            if (nbytes < 0) {
                throw new EOFException("End of file reached before reading fully.");
            }
        }
    }
    
    @Override
    public void readFully(final long position, final byte[] buffer) throws IOException {
        this.readFully(position, buffer, 0, buffer.length);
    }
}
