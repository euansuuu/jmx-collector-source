// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics;

import org.apache.commons.logging.LogFactory;
import java.net.UnknownHostException;
import java.net.InetAddress;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Evolving
public class MetricsUtil
{
    public static final Log LOG;
    
    private MetricsUtil() {
    }
    
    public static MetricsContext getContext(final String contextName) {
        return getContext(contextName, contextName);
    }
    
    public static MetricsContext getContext(final String refName, final String contextName) {
        MetricsContext metricsContext;
        try {
            metricsContext = ContextFactory.getFactory().getContext(refName, contextName);
            if (!metricsContext.isMonitoring()) {
                metricsContext.startMonitoring();
            }
        }
        catch (final Exception ex) {
            MetricsUtil.LOG.error("Unable to create metrics context " + contextName, ex);
            metricsContext = ContextFactory.getNullContext(contextName);
        }
        return metricsContext;
    }
    
    public static MetricsRecord createRecord(final MetricsContext context, final String recordName) {
        final MetricsRecord metricsRecord = context.createRecord(recordName);
        metricsRecord.setTag("hostName", getHostName());
        return metricsRecord;
    }
    
    private static String getHostName() {
        String hostName = null;
        try {
            hostName = InetAddress.getLocalHost().getHostName();
        }
        catch (final UnknownHostException ex) {
            MetricsUtil.LOG.info("Unable to obtain hostName", ex);
            hostName = "unknown";
        }
        return hostName;
    }
    
    static {
        LOG = LogFactory.getLog(MetricsUtil.class);
    }
}
