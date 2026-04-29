// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs.crypto;

import java.io.IOException;
import org.apache.hadoop.fs.FileSystem;
import java.io.OutputStream;
import org.apache.hadoop.crypto.CryptoOutputStream;
import org.apache.hadoop.crypto.CryptoCodec;
import org.apache.hadoop.fs.FSDataOutputStream;

public class CryptoFSDataOutputStream extends FSDataOutputStream
{
    private final FSDataOutputStream fsOut;
    
    public CryptoFSDataOutputStream(final FSDataOutputStream out, final CryptoCodec codec, final int bufferSize, final byte[] key, final byte[] iv) throws IOException {
        super(new CryptoOutputStream(out, codec, bufferSize, key, iv, out.getPos()), null, out.getPos());
        this.fsOut = out;
    }
    
    public CryptoFSDataOutputStream(final FSDataOutputStream out, final CryptoCodec codec, final byte[] key, final byte[] iv) throws IOException {
        super(new CryptoOutputStream(out, codec, key, iv, out.getPos()), null, out.getPos());
        this.fsOut = out;
    }
    
    @Override
    public long getPos() throws IOException {
        return this.fsOut.getPos();
    }
}
