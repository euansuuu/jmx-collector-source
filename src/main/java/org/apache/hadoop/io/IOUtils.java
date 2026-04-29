// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.io;

import java.util.Iterator;
import java.nio.file.DirectoryStream;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.io.FilenameFilter;
import java.io.File;
import java.nio.channels.FileChannel;
import java.nio.ByteBuffer;
import java.nio.channels.WritableByteChannel;
import java.net.Socket;
import org.apache.commons.logging.Log;
import java.io.EOFException;
import org.apache.hadoop.conf.Configuration;
import java.io.PrintStream;
import java.io.IOException;
import java.io.Closeable;
import java.io.OutputStream;
import java.io.InputStream;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class IOUtils
{
    public static void copyBytes(InputStream in, OutputStream out, final int buffSize, final boolean close) throws IOException {
        try {
            copyBytes(in, out, buffSize);
            if (close) {
                out.close();
                out = null;
                in.close();
                in = null;
            }
        }
        finally {
            if (close) {
                closeStream(out);
                closeStream(in);
            }
        }
    }
    
    public static void copyBytes(final InputStream in, final OutputStream out, final int buffSize) throws IOException {
        final PrintStream ps = (out instanceof PrintStream) ? ((PrintStream)out) : null;
        final byte[] buf = new byte[buffSize];
        for (int bytesRead = in.read(buf); bytesRead >= 0; bytesRead = in.read(buf)) {
            out.write(buf, 0, bytesRead);
            if (ps != null && ps.checkError()) {
                throw new IOException("Unable to write to output stream.");
            }
        }
    }
    
    public static void copyBytes(final InputStream in, final OutputStream out, final Configuration conf) throws IOException {
        copyBytes(in, out, conf.getInt("io.file.buffer.size", 4096), true);
    }
    
    public static void copyBytes(final InputStream in, final OutputStream out, final Configuration conf, final boolean close) throws IOException {
        copyBytes(in, out, conf.getInt("io.file.buffer.size", 4096), close);
    }
    
    public static void copyBytes(InputStream in, OutputStream out, final long count, final boolean close) throws IOException {
        final byte[] buf = new byte[4096];
        long bytesRemaining = count;
        try {
            while (bytesRemaining > 0L) {
                final int bytesToRead = (int)((bytesRemaining < buf.length) ? bytesRemaining : buf.length);
                final int bytesRead = in.read(buf, 0, bytesToRead);
                if (bytesRead == -1) {
                    break;
                }
                out.write(buf, 0, bytesRead);
                bytesRemaining -= bytesRead;
            }
            if (close) {
                out.close();
                out = null;
                in.close();
                in = null;
            }
        }
        finally {
            if (close) {
                closeStream(out);
                closeStream(in);
            }
        }
    }
    
    public static int wrappedReadForCompressedData(final InputStream is, final byte[] buf, final int off, final int len) throws IOException {
        try {
            return is.read(buf, off, len);
        }
        catch (final IOException ie) {
            throw ie;
        }
        catch (final Throwable t) {
            throw new IOException("Error while reading compressed data", t);
        }
    }
    
    public static void readFully(final InputStream in, final byte[] buf, int off, final int len) throws IOException {
        int ret;
        for (int toRead = len; toRead > 0; toRead -= ret, off += ret) {
            ret = in.read(buf, off, toRead);
            if (ret < 0) {
                throw new IOException("Premature EOF from inputStream");
            }
        }
    }
    
    public static void skipFully(final InputStream in, final long len) throws IOException {
        long ret;
        for (long amt = len; amt > 0L; amt -= ret) {
            ret = in.skip(amt);
            if (ret == 0L) {
                final int b = in.read();
                if (b == -1) {
                    throw new EOFException("Premature EOF from inputStream after skipping " + (len - amt) + " byte(s).");
                }
                ret = 1L;
            }
        }
    }
    
    public static void cleanup(final Log log, final Closeable... closeables) {
        for (final Closeable c : closeables) {
            if (c != null) {
                try {
                    c.close();
                }
                catch (final IOException e) {
                    if (log != null && log.isDebugEnabled()) {
                        log.debug("Exception in closing " + c, e);
                    }
                }
            }
        }
    }
    
    public static void closeStream(final Closeable stream) {
        cleanup(null, stream);
    }
    
    public static void closeSocket(final Socket sock) {
        if (sock != null) {
            try {
                sock.close();
            }
            catch (final IOException ex) {}
        }
    }
    
    public static void writeFully(final WritableByteChannel bc, final ByteBuffer buf) throws IOException {
        do {
            bc.write(buf);
        } while (buf.remaining() > 0);
    }
    
    public static void writeFully(final FileChannel fc, final ByteBuffer buf, long offset) throws IOException {
        do {
            offset += fc.write(buf, offset);
        } while (buf.remaining() > 0);
    }
    
    public static List<String> listDirectory(final File dir, final FilenameFilter filter) throws IOException {
        final ArrayList<String> list = new ArrayList<String>();
        try (final DirectoryStream<Path> stream = Files.newDirectoryStream(dir.toPath())) {
            for (final Path entry : stream) {
                final String fileName = entry.getFileName().toString();
                if (filter == null || filter.accept(dir, fileName)) {
                    list.add(fileName);
                }
            }
        }
        catch (final DirectoryIteratorException e) {
            throw e.getCause();
        }
        return list;
    }
    
    public static class NullOutputStream extends OutputStream
    {
        @Override
        public void write(final byte[] b, final int off, final int len) throws IOException {
        }
        
        @Override
        public void write(final int b) throws IOException {
        }
    }
}
