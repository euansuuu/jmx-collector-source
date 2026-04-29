// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security.ssl;

import java.io.IOException;
import java.util.ArrayList;
import javax.net.ssl.SSLServerSocket;
import java.net.ServerSocket;
import org.mortbay.jetty.security.SslSocketConnector;

public class SslSocketConnectorSecure extends SslSocketConnector
{
    @Override
    protected ServerSocket newServerSocket(final String host, final int port, final int backlog) throws IOException {
        final SSLServerSocket socket = (SSLServerSocket)super.newServerSocket(host, port, backlog);
        final ArrayList<String> nonSSLProtocols = new ArrayList<String>();
        for (final String p : socket.getEnabledProtocols()) {
            if (!p.contains("SSLv3")) {
                nonSSLProtocols.add(p);
            }
        }
        socket.setEnabledProtocols(nonSSLProtocols.toArray(new String[nonSSLProtocols.size()]));
        return socket;
    }
}
