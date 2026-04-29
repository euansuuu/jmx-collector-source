// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.spi;

import java.lang.reflect.Method;
import org.apache.commons.logging.LogFactory;
import org.apache.hadoop.metrics.Updater;
import java.util.Iterator;
import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import org.apache.hadoop.metrics.MetricsRecord;
import org.apache.hadoop.metrics.MetricsUtil;
import org.apache.hadoop.metrics.ContextFactory;
import org.apache.hadoop.metrics.MetricsContext;
import java.util.ArrayList;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class CompositeContext extends AbstractMetricsContext
{
    private static final Log LOG;
    private static final String ARITY_LABEL = "arity";
    private static final String SUB_FMT = "%s.sub%d";
    private final ArrayList<MetricsContext> subctxt;
    
    @InterfaceAudience.Private
    public CompositeContext() {
        this.subctxt = new ArrayList<MetricsContext>();
    }
    
    @InterfaceAudience.Private
    @Override
    public void init(final String contextName, final ContextFactory factory) {
        super.init(contextName, factory);
        int nKids;
        try {
            final String sKids = this.getAttribute("arity");
            nKids = Integer.parseInt(sKids);
        }
        catch (final Exception e) {
            CompositeContext.LOG.error("Unable to initialize composite metric " + contextName + ": could not init arity", e);
            return;
        }
        for (int i = 0; i < nKids; ++i) {
            final MetricsContext ctxt = MetricsUtil.getContext(String.format("%s.sub%d", contextName, i), contextName);
            if (null != ctxt) {
                this.subctxt.add(ctxt);
            }
        }
    }
    
    @InterfaceAudience.Private
    public MetricsRecord newRecord(final String recordName) {
        return (MetricsRecord)Proxy.newProxyInstance(MetricsRecord.class.getClassLoader(), new Class[] { MetricsRecord.class }, new MetricsRecordDelegator(recordName, this.subctxt));
    }
    
    @InterfaceAudience.Private
    @Override
    protected void emitRecord(final String contextName, final String recordName, final OutputRecord outRec) throws IOException {
        for (final MetricsContext ctxt : this.subctxt) {
            try {
                ((AbstractMetricsContext)ctxt).emitRecord(contextName, recordName, outRec);
                if (contextName == null || recordName == null || outRec == null) {
                    throw new IOException(contextName + ":" + recordName + ":" + outRec);
                }
                continue;
            }
            catch (final IOException e) {
                CompositeContext.LOG.warn("emitRecord failed: " + ctxt.getContextName(), e);
            }
        }
    }
    
    @InterfaceAudience.Private
    @Override
    protected void flush() throws IOException {
        for (final MetricsContext ctxt : this.subctxt) {
            try {
                ((AbstractMetricsContext)ctxt).flush();
            }
            catch (final IOException e) {
                CompositeContext.LOG.warn("flush failed: " + ctxt.getContextName(), e);
            }
        }
    }
    
    @InterfaceAudience.Private
    @Override
    public void startMonitoring() throws IOException {
        for (final MetricsContext ctxt : this.subctxt) {
            try {
                ctxt.startMonitoring();
            }
            catch (final IOException e) {
                CompositeContext.LOG.warn("startMonitoring failed: " + ctxt.getContextName(), e);
            }
        }
    }
    
    @InterfaceAudience.Private
    @Override
    public void stopMonitoring() {
        for (final MetricsContext ctxt : this.subctxt) {
            ctxt.stopMonitoring();
        }
    }
    
    @InterfaceAudience.Private
    @Override
    public boolean isMonitoring() {
        boolean ret = true;
        for (final MetricsContext ctxt : this.subctxt) {
            ret &= ctxt.isMonitoring();
        }
        return ret;
    }
    
    @InterfaceAudience.Private
    @Override
    public void close() {
        for (final MetricsContext ctxt : this.subctxt) {
            ctxt.close();
        }
    }
    
    @InterfaceAudience.Private
    @Override
    public void registerUpdater(final Updater updater) {
        for (final MetricsContext ctxt : this.subctxt) {
            ctxt.registerUpdater(updater);
        }
    }
    
    @InterfaceAudience.Private
    @Override
    public void unregisterUpdater(final Updater updater) {
        for (final MetricsContext ctxt : this.subctxt) {
            ctxt.unregisterUpdater(updater);
        }
    }
    
    static {
        LOG = LogFactory.getLog(CompositeContext.class);
    }
    
    private static class MetricsRecordDelegator implements InvocationHandler
    {
        private static final Method m_getRecordName;
        private final String recordName;
        private final ArrayList<MetricsRecord> subrecs;
        
        private static Method initMethod() {
            try {
                return MetricsRecord.class.getMethod("getRecordName", (Class<?>[])new Class[0]);
            }
            catch (final Exception e) {
                throw new RuntimeException("Internal error", e);
            }
        }
        
        MetricsRecordDelegator(final String recordName, final ArrayList<MetricsContext> ctxts) {
            this.recordName = recordName;
            this.subrecs = new ArrayList<MetricsRecord>(ctxts.size());
            for (final MetricsContext ctxt : ctxts) {
                this.subrecs.add(ctxt.createRecord(recordName));
            }
        }
        
        @Override
        public Object invoke(final Object p, final Method m, final Object[] args) throws Throwable {
            if (MetricsRecordDelegator.m_getRecordName.equals(m)) {
                return this.recordName;
            }
            assert Void.TYPE.equals(m.getReturnType());
            for (final MetricsRecord rec : this.subrecs) {
                m.invoke(rec, args);
            }
            return null;
        }
        
        static {
            m_getRecordName = initMethod();
        }
    }
}
