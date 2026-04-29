// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client.exporter;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.ThreadFactory;
import java.util.zip.GZIPOutputStream;
import java.io.Writer;
import io.prometheus.client.exporter.common.TextFormat;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.Charset;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.net.InetSocketAddress;
import com.sun.net.httpserver.HttpHandler;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import io.prometheus.client.CollectorRegistry;
import java.io.IOException;
import java.net.URLDecoder;
import java.util.HashSet;
import java.util.Set;
import java.util.Iterator;
import java.util.List;
import com.sun.net.httpserver.HttpExchange;
import java.util.concurrent.ExecutorService;
import com.sun.net.httpserver.HttpServer;

public class HTTPServer
{
    protected final HttpServer server;
    protected final ExecutorService executorService;
    
    protected static boolean shouldUseCompression(final HttpExchange exchange) {
        final List<String> encodingHeaders = exchange.getRequestHeaders().get((Object)"Accept-Encoding");
        if (encodingHeaders == null) {
            return false;
        }
        for (final String encodingHeader : encodingHeaders) {
            final String[] split;
            final String[] encodings = split = encodingHeader.split(",");
            for (final String encoding : split) {
                if (encoding.trim().equalsIgnoreCase("gzip")) {
                    return true;
                }
            }
        }
        return false;
    }
    
    protected static Set<String> parseQuery(final String query) throws IOException {
        final Set<String> names = new HashSet<String>();
        if (query != null) {
            final String[] split;
            final String[] pairs = split = query.split("&");
            for (final String pair : split) {
                final int idx = pair.indexOf("=");
                if (idx != -1 && URLDecoder.decode(pair.substring(0, idx), "UTF-8").equals("name[]")) {
                    names.add(URLDecoder.decode(pair.substring(idx + 1), "UTF-8"));
                }
            }
        }
        return names;
    }
    
    public HTTPServer(final HttpServer httpServer, final CollectorRegistry registry, final boolean daemon) throws IOException {
        if (httpServer.getAddress() == null) {
            throw new IllegalArgumentException("HttpServer hasn't been bound to an address");
        }
        this.server = httpServer;
        final HttpHandler mHandler = new HTTPMetricHandler(registry);
        this.server.createContext("/", mHandler);
        this.server.createContext("/metrics", mHandler);
        this.server.createContext("/-/healthy", mHandler);
        this.executorService = Executors.newFixedThreadPool(5, NamedDaemonThreadFactory.defaultThreadFactory(daemon));
        this.server.setExecutor(this.executorService);
        this.start(daemon);
    }
    
    public HTTPServer(final InetSocketAddress addr, final CollectorRegistry registry, final boolean daemon) throws IOException {
        this(HttpServer.create(addr, 3), registry, daemon);
    }
    
    public HTTPServer(final InetSocketAddress addr, final CollectorRegistry registry) throws IOException {
        this(addr, registry, false);
    }
    
    public HTTPServer(final int port, final boolean daemon) throws IOException {
        this(new InetSocketAddress(port), CollectorRegistry.defaultRegistry, daemon);
    }
    
    public HTTPServer(final int port) throws IOException {
        this(port, false);
    }
    
    public HTTPServer(final String host, final int port, final boolean daemon) throws IOException {
        this(new InetSocketAddress(host, port), CollectorRegistry.defaultRegistry, daemon);
    }
    
    public HTTPServer(final String host, final int port) throws IOException {
        this(new InetSocketAddress(host, port), CollectorRegistry.defaultRegistry, false);
    }
    
    private void start(final boolean daemon) {
        if (daemon == Thread.currentThread().isDaemon()) {
            this.server.start();
        }
        else {
            final FutureTask<Void> startTask = new FutureTask<Void>(new Runnable() {
                @Override
                public void run() {
                    HTTPServer.this.server.start();
                }
            }, null);
            NamedDaemonThreadFactory.defaultThreadFactory(daemon).newThread(startTask).start();
            try {
                startTask.get();
            }
            catch (final ExecutionException e) {
                throw new RuntimeException("Unexpected exception on starting HTTPSever", e);
            }
            catch (final InterruptedException e2) {
                Thread.currentThread().interrupt();
            }
        }
    }
    
    public void stop() {
        this.server.stop(0);
        this.executorService.shutdown();
    }
    
    public int getPort() {
        return this.server.getAddress().getPort();
    }
    
    static {
        if (!System.getProperties().containsKey("sun.net.httpserver.maxReqTime")) {
            System.setProperty("sun.net.httpserver.maxReqTime", "60");
        }
        if (!System.getProperties().containsKey("sun.net.httpserver.maxRspTime")) {
            System.setProperty("sun.net.httpserver.maxRspTime", "600");
        }
    }
    
    private static class LocalByteArray extends ThreadLocal<ByteArrayOutputStream>
    {
        @Override
        protected ByteArrayOutputStream initialValue() {
            return new ByteArrayOutputStream(1048576);
        }
    }
    
    public static class HTTPMetricHandler implements HttpHandler
    {
        private final CollectorRegistry registry;
        private final LocalByteArray response;
        private static final String HEALTHY_RESPONSE = "Exporter is Healthy.";
        
        HTTPMetricHandler(final CollectorRegistry registry) {
            this.response = new LocalByteArray();
            this.registry = registry;
        }
        
        @Override
        public void handle(final HttpExchange t) throws IOException {
            final String query = t.getRequestURI().getRawQuery();
            final String contextPath = t.getHttpContext().getPath();
            final ByteArrayOutputStream response = this.response.get();
            response.reset();
            final OutputStreamWriter osw = new OutputStreamWriter(response, Charset.forName("UTF-8"));
            if ("/-/healthy".equals(contextPath)) {
                osw.write("Exporter is Healthy.");
            }
            else {
                final String contentType = TextFormat.chooseContentType(t.getRequestHeaders().getFirst("Accept"));
                t.getResponseHeaders().set("Content-Type", contentType);
                TextFormat.writeFormat(contentType, osw, this.registry.filteredMetricFamilySamples(HTTPServer.parseQuery(query)));
            }
            osw.close();
            if (HTTPServer.shouldUseCompression(t)) {
                t.getResponseHeaders().set("Content-Encoding", "gzip");
                t.sendResponseHeaders(200, 0L);
                final GZIPOutputStream os = new GZIPOutputStream(t.getResponseBody());
                try {
                    response.writeTo(os);
                }
                finally {
                    os.close();
                }
            }
            else {
                t.getResponseHeaders().set("Content-Length", String.valueOf(response.size()));
                t.sendResponseHeaders(200, response.size());
                response.writeTo(t.getResponseBody());
            }
            t.close();
        }
    }
    
    static class NamedDaemonThreadFactory implements ThreadFactory
    {
        private static final AtomicInteger POOL_NUMBER;
        private final int poolNumber;
        private final AtomicInteger threadNumber;
        private final ThreadFactory delegate;
        private final boolean daemon;
        
        NamedDaemonThreadFactory(final ThreadFactory delegate, final boolean daemon) {
            this.poolNumber = NamedDaemonThreadFactory.POOL_NUMBER.getAndIncrement();
            this.threadNumber = new AtomicInteger(1);
            this.delegate = delegate;
            this.daemon = daemon;
        }
        
        @Override
        public Thread newThread(final Runnable r) {
            final Thread t = this.delegate.newThread(r);
            t.setName(String.format("prometheus-http-%d-%d", this.poolNumber, this.threadNumber.getAndIncrement()));
            t.setDaemon(this.daemon);
            return t;
        }
        
        static ThreadFactory defaultThreadFactory(final boolean daemon) {
            return new NamedDaemonThreadFactory(Executors.defaultThreadFactory(), daemon);
        }
        
        static {
            POOL_NUMBER = new AtomicInteger(1);
        }
    }
}
