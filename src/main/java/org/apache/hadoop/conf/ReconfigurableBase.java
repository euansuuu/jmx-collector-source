// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.conf;

import java.util.Iterator;
import java.util.Collections;
import com.google.common.collect.Maps;
import org.apache.commons.logging.LogFactory;
import org.apache.hadoop.util.Time;
import java.io.IOException;
import java.util.Collection;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Preconditions;
import com.google.common.base.Optional;
import java.util.Map;
import org.apache.commons.logging.Log;

public abstract class ReconfigurableBase extends Configured implements Reconfigurable
{
    private static final Log LOG;
    private ReconfigurationUtil reconfigurationUtil;
    private Thread reconfigThread;
    private volatile boolean shouldRun;
    private Object reconfigLock;
    private long startTime;
    private long endTime;
    private Map<ReconfigurationUtil.PropertyChange, Optional<String>> status;
    
    public ReconfigurableBase() {
        super(new Configuration());
        this.reconfigurationUtil = new ReconfigurationUtil();
        this.reconfigThread = null;
        this.shouldRun = true;
        this.reconfigLock = new Object();
        this.startTime = 0L;
        this.endTime = 0L;
        this.status = null;
    }
    
    public ReconfigurableBase(final Configuration conf) {
        super((conf == null) ? new Configuration() : conf);
        this.reconfigurationUtil = new ReconfigurationUtil();
        this.reconfigThread = null;
        this.shouldRun = true;
        this.reconfigLock = new Object();
        this.startTime = 0L;
        this.endTime = 0L;
        this.status = null;
    }
    
    @VisibleForTesting
    public void setReconfigurationUtil(final ReconfigurationUtil ru) {
        this.reconfigurationUtil = Preconditions.checkNotNull(ru);
    }
    
    @VisibleForTesting
    public Collection<ReconfigurationUtil.PropertyChange> getChangedProperties(final Configuration newConf, final Configuration oldConf) {
        return this.reconfigurationUtil.parseChangedProperties(newConf, oldConf);
    }
    
    public void startReconfigurationTask() throws IOException {
        synchronized (this.reconfigLock) {
            if (!this.shouldRun) {
                final String errorMessage = "The server is stopped.";
                ReconfigurableBase.LOG.warn(errorMessage);
                throw new IOException(errorMessage);
            }
            if (this.reconfigThread != null) {
                final String errorMessage = "Another reconfiguration task is running.";
                ReconfigurableBase.LOG.warn(errorMessage);
                throw new IOException(errorMessage);
            }
            (this.reconfigThread = new ReconfigurationThread(this)).setDaemon(true);
            this.reconfigThread.setName("Reconfiguration Task");
            this.reconfigThread.start();
            this.startTime = Time.now();
        }
    }
    
    public ReconfigurationTaskStatus getReconfigurationTaskStatus() {
        synchronized (this.reconfigLock) {
            if (this.reconfigThread != null) {
                return new ReconfigurationTaskStatus(this.startTime, 0L, null);
            }
            return new ReconfigurationTaskStatus(this.startTime, this.endTime, this.status);
        }
    }
    
    public void shutdownReconfigurationTask() {
        final Thread tempThread;
        synchronized (this.reconfigLock) {
            this.shouldRun = false;
            if (this.reconfigThread == null) {
                return;
            }
            tempThread = this.reconfigThread;
            this.reconfigThread = null;
        }
        try {
            tempThread.join();
        }
        catch (final InterruptedException ex) {}
    }
    
    @Override
    public final String reconfigureProperty(final String property, final String newVal) throws ReconfigurationException {
        if (this.isPropertyReconfigurable(property)) {
            ReconfigurableBase.LOG.info("changing property " + property + " to " + newVal);
            final String oldVal;
            synchronized (this.getConf()) {
                oldVal = this.getConf().get(property);
                this.reconfigurePropertyImpl(property, newVal);
                if (newVal != null) {
                    this.getConf().set(property, newVal);
                }
                else {
                    this.getConf().unset(property);
                }
            }
            return oldVal;
        }
        throw new ReconfigurationException(property, newVal, this.getConf().get(property));
    }
    
    @Override
    public abstract Collection<String> getReconfigurableProperties();
    
    @Override
    public boolean isPropertyReconfigurable(final String property) {
        return this.getReconfigurableProperties().contains(property);
    }
    
    protected abstract void reconfigurePropertyImpl(final String p0, final String p1) throws ReconfigurationException;
    
    static {
        LOG = LogFactory.getLog(ReconfigurableBase.class);
    }
    
    private static class ReconfigurationThread extends Thread
    {
        private ReconfigurableBase parent;
        
        ReconfigurationThread(final ReconfigurableBase base) {
            this.parent = base;
        }
        
        @Override
        public void run() {
            ReconfigurableBase.LOG.info("Starting reconfiguration task.");
            final Configuration oldConf = this.parent.getConf();
            final Configuration newConf = new Configuration();
            final Collection<ReconfigurationUtil.PropertyChange> changes = this.parent.getChangedProperties(newConf, oldConf);
            final Map<ReconfigurationUtil.PropertyChange, Optional<String>> results = (Map<ReconfigurationUtil.PropertyChange, Optional<String>>)Maps.newHashMap();
            for (final ReconfigurationUtil.PropertyChange change : changes) {
                String errorMessage = null;
                if (!this.parent.isPropertyReconfigurable(change.prop)) {
                    errorMessage = "Property " + change.prop + " is not reconfigurable";
                    ReconfigurableBase.LOG.info(errorMessage);
                    results.put(change, Optional.of(errorMessage));
                }
                else {
                    ReconfigurableBase.LOG.info("Change property: " + change.prop + " from \"" + ((change.oldVal == null) ? "<default>" : change.oldVal) + "\" to \"" + ((change.newVal == null) ? "<default>" : change.newVal) + "\".");
                    try {
                        this.parent.reconfigurePropertyImpl(change.prop, change.newVal);
                    }
                    catch (final ReconfigurationException e) {
                        errorMessage = e.getCause().getMessage();
                    }
                    results.put(change, Optional.fromNullable(errorMessage));
                }
            }
            synchronized (this.parent.reconfigLock) {
                this.parent.endTime = Time.now();
                this.parent.status = (Map<ReconfigurationUtil.PropertyChange, Optional<String>>)Collections.unmodifiableMap((Map<?, ?>)results);
                this.parent.reconfigThread = null;
            }
        }
    }
}
