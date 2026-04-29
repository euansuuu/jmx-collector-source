// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import java.io.BufferedReader;
import org.apache.hadoop.conf.Configuration;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicLong;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.util.Shell;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Evolving
public class DU extends Shell
{
    private String dirPath;
    private AtomicLong used;
    private volatile boolean shouldRun;
    private Thread refreshUsed;
    private IOException duException;
    private long refreshInterval;
    
    public DU(final File path, final long interval) throws IOException {
        this(path, interval, -1L);
    }
    
    public DU(final File path, final long interval, final long initialUsed) throws IOException {
        super(0L);
        this.used = new AtomicLong();
        this.shouldRun = true;
        this.duException = null;
        this.refreshInterval = interval;
        this.dirPath = path.getCanonicalPath();
        if (initialUsed < 0L) {
            this.run();
        }
        else {
            this.used.set(initialUsed);
        }
    }
    
    public DU(final File path, final Configuration conf) throws IOException {
        this(path, conf, -1L);
    }
    
    public DU(final File path, final Configuration conf, final long initialUsed) throws IOException {
        this(path, conf.getLong("fs.du.interval", 600000L), initialUsed);
    }
    
    public void decDfsUsed(final long value) {
        this.used.addAndGet(-value);
    }
    
    public void incDfsUsed(final long value) {
        this.used.addAndGet(value);
    }
    
    public long getUsed() throws IOException {
        if (this.refreshUsed == null) {
            this.run();
        }
        else {
            synchronized (this) {
                if (this.duException != null) {
                    final IOException tmp = this.duException;
                    this.duException = null;
                    throw tmp;
                }
            }
        }
        return Math.max(this.used.longValue(), 0L);
    }
    
    public String getDirPath() {
        return this.dirPath;
    }
    
    @Override
    protected void run() throws IOException {
        if (DU.WINDOWS) {
            this.used.set(DUHelper.getFolderUsage(this.dirPath));
            return;
        }
        super.run();
    }
    
    public void start() {
        if (this.refreshInterval > 0L) {
            (this.refreshUsed = new Thread(new DURefreshThread(), "refreshUsed-" + this.dirPath)).setDaemon(true);
            this.refreshUsed.start();
        }
    }
    
    public void shutdown() {
        this.shouldRun = false;
        if (this.refreshUsed != null) {
            this.refreshUsed.interrupt();
        }
    }
    
    @Override
    public String toString() {
        return "du -sk " + this.dirPath + "\n" + this.used + "\t" + this.dirPath;
    }
    
    @Override
    protected String[] getExecString() {
        return new String[] { "du", "-sk", this.dirPath };
    }
    
    @Override
    protected void parseExecResult(final BufferedReader lines) throws IOException {
        final String line = lines.readLine();
        if (line == null) {
            throw new IOException("Expecting a line not the end of stream");
        }
        final String[] tokens = line.split("\t");
        if (tokens.length == 0) {
            throw new IOException("Illegal du output");
        }
        this.used.set(Long.parseLong(tokens[0]) * 1024L);
    }
    
    public static void main(final String[] args) throws Exception {
        String path = ".";
        if (args.length > 0) {
            path = args[0];
        }
        System.out.println(new DU(new File(path), new Configuration()).toString());
    }
    
    class DURefreshThread implements Runnable
    {
        @Override
        public void run() {
            while (DU.this.shouldRun) {
                try {
                    Thread.sleep(DU.this.refreshInterval);
                    try {
                        DU.this.run();
                    }
                    catch (final IOException e) {
                        synchronized (DU.this) {
                            DU.this.duException = e;
                        }
                        Shell.LOG.warn("Could not get disk usage information", e);
                    }
                }
                catch (final InterruptedException ex) {}
            }
        }
    }
}
