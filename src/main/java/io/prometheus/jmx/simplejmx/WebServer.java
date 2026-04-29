// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.jmx.simplejmx;

import io.prometheus.client.CollectorRegistry;
import io.prometheus.client.exporter.HTTPServer;
import io.prometheus.jmx.JmxCollector;
import java.io.File;
import io.prometheus.jmx.BuildInfoCollector;
import java.net.InetSocketAddress;

public class WebServer
{
    public static void main(final String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: WebServer <[hostname:]port> <yaml configuration file>");
            System.exit(1);
        }
        final int colonIndex = args[0].lastIndexOf(58);
        InetSocketAddress socket;
        if (colonIndex < 0) {
            final int port = Integer.parseInt(args[0]);
            socket = new InetSocketAddress(port);
        }
        else {
            final int port = Integer.parseInt(args[0].substring(colonIndex + 1));
            final String host = args[0].substring(0, colonIndex);
            socket = new InetSocketAddress(host, port);
        }
        new BuildInfoCollector().register();
        new JmxCollector(new File(args[1]), true).register();
        new HTTPServer(socket, CollectorRegistry.defaultRegistry);
    }
}
