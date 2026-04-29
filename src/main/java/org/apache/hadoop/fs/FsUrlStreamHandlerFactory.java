// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.net.URLStreamHandler;
import java.util.Map;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import java.net.URLStreamHandlerFactory;

@InterfaceAudience.Private
@InterfaceStability.Unstable
public class FsUrlStreamHandlerFactory implements URLStreamHandlerFactory
{
    private Configuration conf;
    private Map<String, Boolean> protocols;
    private URLStreamHandler handler;
    
    public FsUrlStreamHandlerFactory() {
        this(new Configuration());
    }
    
    public FsUrlStreamHandlerFactory(final Configuration conf) {
        this.protocols = new ConcurrentHashMap<String, Boolean>();
        this.conf = new Configuration(conf);
        try {
            FileSystem.getFileSystemClass("file", conf);
        }
        catch (final IOException io) {
            throw new RuntimeException(io);
        }
        this.handler = new FsUrlStreamHandler(this.conf);
    }
    
    @Override
    public URLStreamHandler createURLStreamHandler(final String protocol) {
        if (!this.protocols.containsKey(protocol)) {
            boolean known = true;
            try {
                FileSystem.getFileSystemClass(protocol, this.conf);
            }
            catch (final IOException ex) {
                known = false;
            }
            this.protocols.put(protocol, known);
        }
        if (this.protocols.get(protocol)) {
            return this.handler;
        }
        return null;
    }
}
