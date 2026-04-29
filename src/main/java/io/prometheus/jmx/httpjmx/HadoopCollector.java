// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.jmx.httpjmx;

import java.util.concurrent.ConcurrentHashMap;
import java.io.IOException;
import io.prometheus.client.CollectorRegistry;
import io.prometheus.client.exporter.HTTPServer;
import io.prometheus.jmx.BuildInfoCollector;
import java.net.InetSocketAddress;
import java.util.Iterator;
import java.util.Collection;
import java.util.concurrent.Executors;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import io.prometheus.client.Collector;

public class HadoopCollector extends Collector
{
    private final ConfigLoad configLoad;
    ExecutorService threadPool;
    static Map<String, List<MetricFamilySamples.Sample>> samplesWithServerName;
    List<MetricFamilySamples.Sample> samples;
    long start;
    boolean firstTime;
    
    public HadoopCollector(final String yamlfile) {
        this.samples = new ArrayList<MetricFamilySamples.Sample>();
        final File configFile = new File(yamlfile);
        this.configLoad = new ConfigLoad(configFile);
        this.threadPool = Executors.newCachedThreadPool();
        this.start = System.currentTimeMillis();
        this.firstTime = true;
    }
    
    @Override
    public List<MetricFamilySamples> collect() {
        final ConfigLoad.Config config = this.configLoad.getLatestConfig();
        final List<MetricFamilySamples> mfs = new ArrayList<MetricFamilySamples>();
        if (this.firstTime) {
            for (final String serviceItem : config.serviceUrl.keySet()) {
                this.threadPool.execute(new SampleCache(config, serviceItem));
            }
            this.firstTime = false;
        }
        final long timeElapsed = System.currentTimeMillis() - this.start;
        if (timeElapsed > config.httpTimeout * 1000L) {
            this.samples = new ArrayList<MetricFamilySamples.Sample>();
            for (final String serviceItem2 : config.serviceUrl.keySet()) {
                this.threadPool.execute(new SampleCache(config, serviceItem2));
            }
            for (final List<MetricFamilySamples.Sample> entry : HadoopCollector.samplesWithServerName.values()) {
                this.samples.addAll(entry);
            }
            this.start = System.currentTimeMillis();
        }
        mfs.add(new MetricFamilySamples("jmx_http_beans", Type.GAUGE, "jmx beans got from http api", this.samples));
        return mfs;
    }
    
    public static void main(final String[] args) throws IOException {
        if (args.length < 1) {
            System.err.println("Usage: HadoopCollector <[hostname:]port> <yaml configuration file>");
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
        new HadoopCollector(args[1]).register();
        new HTTPServer(socket, CollectorRegistry.defaultRegistry);
    }
    
    static {
        HadoopCollector.samplesWithServerName = new ConcurrentHashMap<String, List<MetricFamilySamples.Sample>>();
    }
}
