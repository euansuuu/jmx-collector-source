// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.http;

import org.apache.log4j.Appender;
import org.apache.log4j.Logger;
import org.mortbay.jetty.NCSARequestLog;
import org.apache.commons.logging.LogConfigurationException;
import org.apache.commons.logging.impl.Log4JLogger;
import org.apache.commons.logging.LogFactory;
import org.mortbay.jetty.RequestLog;
import java.util.HashMap;
import org.apache.commons.logging.Log;

public class HttpRequestLog
{
    public static final Log LOG;
    private static final HashMap<String, String> serverToComponent;
    
    public static RequestLog getRequestLog(String name) {
        final String lookup = HttpRequestLog.serverToComponent.get(name);
        if (lookup != null) {
            name = lookup;
        }
        final String loggerName = "http.requests." + name;
        final String appenderName = name + "requestlog";
        final Log logger = LogFactory.getLog(loggerName);
        boolean isLog4JLogger;
        try {
            isLog4JLogger = (logger instanceof Log4JLogger);
        }
        catch (final NoClassDefFoundError err) {
            HttpRequestLog.LOG.debug("Could not load Log4JLogger class", err);
            isLog4JLogger = false;
        }
        if (!isLog4JLogger) {
            HttpRequestLog.LOG.warn("Jetty request log can only be enabled using Log4j");
            return null;
        }
        final Log4JLogger httpLog4JLog = (Log4JLogger)logger;
        final Logger httpLogger = httpLog4JLog.getLogger();
        Appender appender = null;
        try {
            appender = httpLogger.getAppender(appenderName);
        }
        catch (final LogConfigurationException e) {
            HttpRequestLog.LOG.warn("Http request log for " + loggerName + " could not be created");
            throw e;
        }
        if (appender == null) {
            HttpRequestLog.LOG.info("Http request log for " + loggerName + " is not defined");
            return null;
        }
        if (appender instanceof HttpRequestLogAppender) {
            final HttpRequestLogAppender requestLogAppender = (HttpRequestLogAppender)appender;
            final NCSARequestLog requestLog = new NCSARequestLog();
            requestLog.setFilename(requestLogAppender.getFilename());
            requestLog.setRetainDays(requestLogAppender.getRetainDays());
            return requestLog;
        }
        HttpRequestLog.LOG.warn("Jetty request log for " + loggerName + " was of the wrong class");
        return null;
    }
    
    static {
        LOG = LogFactory.getLog(HttpRequestLog.class);
        (serverToComponent = new HashMap<String, String>()).put("cluster", "resourcemanager");
        HttpRequestLog.serverToComponent.put("hdfs", "namenode");
        HttpRequestLog.serverToComponent.put("node", "nodemanager");
    }
}
