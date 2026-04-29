// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import java.net.URISyntaxException;
import java.io.IOException;
import java.net.URL;
import java.io.InputStream;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import java.net.URLConnection;

@InterfaceAudience.Private
@InterfaceStability.Unstable
class FsUrlConnection extends URLConnection
{
    private Configuration conf;
    private InputStream is;
    
    FsUrlConnection(final Configuration conf, final URL url) {
        super(url);
        this.conf = conf;
    }
    
    @Override
    public void connect() throws IOException {
        try {
            final FileSystem fs = FileSystem.get(this.url.toURI(), this.conf);
            this.is = fs.open(new Path(this.url.getPath()));
        }
        catch (final URISyntaxException e) {
            throw new IOException(e.toString());
        }
    }
    
    @Override
    public InputStream getInputStream() throws IOException {
        if (this.is == null) {
            this.connect();
        }
        return this.is;
    }
}
