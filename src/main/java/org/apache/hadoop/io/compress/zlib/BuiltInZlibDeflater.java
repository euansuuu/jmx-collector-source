// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.io.compress.zlib;

import org.apache.commons.logging.LogFactory;
import org.apache.hadoop.conf.Configuration;
import java.io.IOException;
import org.apache.commons.logging.Log;
import org.apache.hadoop.io.compress.Compressor;
import java.util.zip.Deflater;

public class BuiltInZlibDeflater extends Deflater implements Compressor
{
    private static final Log LOG;
    
    public BuiltInZlibDeflater(final int level, final boolean nowrap) {
        super(level, nowrap);
    }
    
    public BuiltInZlibDeflater(final int level) {
        super(level);
    }
    
    public BuiltInZlibDeflater() {
    }
    
    @Override
    public synchronized int compress(final byte[] b, final int off, final int len) throws IOException {
        return super.deflate(b, off, len);
    }
    
    @Override
    public void reinit(final Configuration conf) {
        this.reset();
        if (conf == null) {
            return;
        }
        this.setLevel(ZlibFactory.getCompressionLevel(conf).compressionLevel());
        final ZlibCompressor.CompressionStrategy strategy = ZlibFactory.getCompressionStrategy(conf);
        try {
            this.setStrategy(strategy.compressionStrategy());
        }
        catch (final IllegalArgumentException ill) {
            BuiltInZlibDeflater.LOG.warn(strategy + " not supported by BuiltInZlibDeflater.");
            this.setStrategy(0);
        }
        if (BuiltInZlibDeflater.LOG.isDebugEnabled()) {
            BuiltInZlibDeflater.LOG.debug("Reinit compressor with new compression configuration");
        }
    }
    
    static {
        LOG = LogFactory.getLog(BuiltInZlibDeflater.class);
    }
}
