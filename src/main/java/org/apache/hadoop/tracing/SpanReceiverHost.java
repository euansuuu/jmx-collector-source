// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.tracing;

import java.util.Collections;
import org.apache.commons.logging.LogFactory;
import java.util.Map;
import java.util.Iterator;
import org.apache.htrace.SpanReceiverBuilder;
import org.apache.htrace.Trace;
import java.io.File;
import java.util.UUID;
import org.apache.hadoop.io.IOUtils;
import java.io.Closeable;
import java.io.IOException;
import java.io.EOFException;
import java.io.Reader;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import org.apache.commons.io.Charsets;
import java.io.FileInputStream;
import org.apache.hadoop.util.ShutdownHookManager;
import java.util.List;
import org.apache.hadoop.conf.Configuration;
import org.apache.htrace.SpanReceiver;
import java.util.TreeMap;
import java.util.HashMap;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
public class SpanReceiverHost implements TraceAdminProtocol
{
    public static final String SPAN_RECEIVERS_CONF_SUFFIX = "spanreceiver.classes";
    private static final Log LOG;
    private static final HashMap<String, SpanReceiverHost> hosts;
    private final TreeMap<Long, SpanReceiver> receivers;
    private final String confPrefix;
    private Configuration config;
    private boolean closed;
    private long highestId;
    private static final String LOCAL_FILE_SPAN_RECEIVER_PATH_SUFFIX = "local-file-span-receiver.path";
    private static List<SpanReceiverInfo.ConfigurationPair> EMPTY;
    
    public static SpanReceiverHost get(final Configuration conf, final String confPrefix) {
        synchronized (SpanReceiverHost.class) {
            final SpanReceiverHost host = SpanReceiverHost.hosts.get(confPrefix);
            if (host != null) {
                return host;
            }
            final SpanReceiverHost newHost = new SpanReceiverHost(confPrefix);
            newHost.loadSpanReceivers(conf);
            ShutdownHookManager.get().addShutdownHook(new Runnable() {
                @Override
                public void run() {
                    newHost.closeReceivers();
                }
            }, 0);
            SpanReceiverHost.hosts.put(confPrefix, newHost);
            return newHost;
        }
    }
    
    private static String getUniqueLocalTraceFileName() {
        final String tmp = System.getProperty("java.io.tmpdir", "/tmp");
        String nonce = null;
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(new FileInputStream("/proc/self/stat"), Charsets.UTF_8));
            final String line = reader.readLine();
            if (line == null) {
                throw new EOFException();
            }
            nonce = line.split(" ")[0];
        }
        catch (final IOException ex) {}
        finally {
            IOUtils.cleanup(SpanReceiverHost.LOG, reader);
        }
        if (nonce == null) {
            nonce = UUID.randomUUID().toString();
        }
        return new File(tmp, nonce).getAbsolutePath();
    }
    
    private SpanReceiverHost(final String confPrefix) {
        this.receivers = new TreeMap<Long, SpanReceiver>();
        this.closed = false;
        this.highestId = 1L;
        this.confPrefix = confPrefix;
    }
    
    public synchronized void loadSpanReceivers(final Configuration conf) {
        this.config = new Configuration(conf);
        final String receiverKey = this.confPrefix + "spanreceiver.classes";
        final String[] receiverNames = this.config.getTrimmedStrings(receiverKey);
        if (receiverNames == null || receiverNames.length == 0) {
            if (SpanReceiverHost.LOG.isTraceEnabled()) {
                SpanReceiverHost.LOG.trace("No span receiver names found in " + receiverKey + ".");
            }
            return;
        }
        final String pathKey = this.confPrefix + "local-file-span-receiver.path";
        if (this.config.get(pathKey) == null) {
            final String uniqueFile = getUniqueLocalTraceFileName();
            this.config.set(pathKey, uniqueFile);
            if (SpanReceiverHost.LOG.isTraceEnabled()) {
                SpanReceiverHost.LOG.trace("Set " + pathKey + " to " + uniqueFile);
            }
        }
        for (final String className : receiverNames) {
            try {
                final SpanReceiver rcvr = this.loadInstance(className, SpanReceiverHost.EMPTY);
                Trace.addReceiver(rcvr);
                this.receivers.put(this.highestId++, rcvr);
                SpanReceiverHost.LOG.info("Loaded SpanReceiver " + className + " successfully.");
            }
            catch (final IOException e) {
                SpanReceiverHost.LOG.error("Failed to load SpanReceiver", e);
            }
        }
    }
    
    private synchronized SpanReceiver loadInstance(final String className, final List<SpanReceiverInfo.ConfigurationPair> extraConfig) throws IOException {
        final SpanReceiverBuilder builder = new SpanReceiverBuilder(TraceUtils.wrapHadoopConf(this.confPrefix, this.config, extraConfig));
        final SpanReceiver rcvr = builder.spanReceiverClass(className.trim()).build();
        if (rcvr == null) {
            throw new IOException("Failed to load SpanReceiver " + className);
        }
        return rcvr;
    }
    
    public synchronized void closeReceivers() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        for (final SpanReceiver rcvr : this.receivers.values()) {
            try {
                rcvr.close();
            }
            catch (final IOException e) {
                SpanReceiverHost.LOG.warn("Unable to close SpanReceiver correctly: " + e.getMessage(), e);
            }
        }
        this.receivers.clear();
    }
    
    @Override
    public synchronized SpanReceiverInfo[] listSpanReceivers() throws IOException {
        final SpanReceiverInfo[] info = new SpanReceiverInfo[this.receivers.size()];
        int i = 0;
        for (final Map.Entry<Long, SpanReceiver> entry : this.receivers.entrySet()) {
            info[i] = new SpanReceiverInfo(entry.getKey(), entry.getValue().getClass().getName());
            ++i;
        }
        return info;
    }
    
    @Override
    public synchronized long addSpanReceiver(final SpanReceiverInfo info) throws IOException {
        final StringBuilder configStringBuilder = new StringBuilder();
        String prefix = "";
        for (final SpanReceiverInfo.ConfigurationPair pair : info.configPairs) {
            configStringBuilder.append(prefix).append(pair.getKey()).append(" = ").append(pair.getValue());
            prefix = ", ";
        }
        SpanReceiver rcvr = null;
        try {
            rcvr = this.loadInstance(info.getClassName(), info.configPairs);
        }
        catch (final IOException e) {
            SpanReceiverHost.LOG.info("Failed to add SpanReceiver " + info.getClassName() + " with configuration " + configStringBuilder.toString(), e);
            throw e;
        }
        catch (final RuntimeException e2) {
            SpanReceiverHost.LOG.info("Failed to add SpanReceiver " + info.getClassName() + " with configuration " + configStringBuilder.toString(), e2);
            throw e2;
        }
        Trace.addReceiver(rcvr);
        final long newId = this.highestId++;
        this.receivers.put(newId, rcvr);
        SpanReceiverHost.LOG.info("Successfully added SpanReceiver " + info.getClassName() + " with configuration " + configStringBuilder.toString());
        return newId;
    }
    
    @Override
    public synchronized void removeSpanReceiver(final long spanReceiverId) throws IOException {
        final SpanReceiver rcvr = this.receivers.remove(spanReceiverId);
        if (rcvr == null) {
            throw new IOException("There is no span receiver with id " + spanReceiverId);
        }
        Trace.removeReceiver(rcvr);
        rcvr.close();
        SpanReceiverHost.LOG.info("Successfully removed SpanReceiver " + spanReceiverId + " with class " + rcvr.getClass().getName());
    }
    
    static {
        LOG = LogFactory.getLog(SpanReceiverHost.class);
        hosts = new HashMap<String, SpanReceiverHost>(1);
        SpanReceiverHost.EMPTY = Collections.emptyList();
    }
}
