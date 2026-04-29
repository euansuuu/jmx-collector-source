// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics;

import java.io.InputStream;
import java.util.Properties;
import org.apache.hadoop.metrics.spi.NullContext;
import java.util.ArrayList;
import java.util.Collection;
import java.io.IOException;
import java.util.Iterator;
import java.util.HashMap;
import java.util.Map;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Evolving
public class ContextFactory
{
    private static final String PROPERTIES_FILE = "/hadoop-metrics.properties";
    private static final String CONTEXT_CLASS_SUFFIX = ".class";
    private static final String DEFAULT_CONTEXT_CLASSNAME = "org.apache.hadoop.metrics.spi.NullContext";
    private static ContextFactory theFactory;
    private Map<String, Object> attributeMap;
    private Map<String, MetricsContext> contextMap;
    private static Map<String, MetricsContext> nullContextMap;
    
    protected ContextFactory() {
        this.attributeMap = new HashMap<String, Object>();
        this.contextMap = new HashMap<String, MetricsContext>();
    }
    
    public Object getAttribute(final String attributeName) {
        return this.attributeMap.get(attributeName);
    }
    
    public String[] getAttributeNames() {
        final String[] result = new String[this.attributeMap.size()];
        int i = 0;
        final Iterator it = this.attributeMap.keySet().iterator();
        while (it.hasNext()) {
            result[i++] = it.next();
        }
        return result;
    }
    
    public void setAttribute(final String attributeName, final Object value) {
        this.attributeMap.put(attributeName, value);
    }
    
    public void removeAttribute(final String attributeName) {
        this.attributeMap.remove(attributeName);
    }
    
    public synchronized MetricsContext getContext(final String refName, final String contextName) throws IOException, ClassNotFoundException, InstantiationException, IllegalAccessException {
        MetricsContext metricsContext = this.contextMap.get(refName);
        if (metricsContext == null) {
            final String classNameAttribute = refName + ".class";
            String className = (String)this.getAttribute(classNameAttribute);
            if (className == null) {
                className = "org.apache.hadoop.metrics.spi.NullContext";
            }
            final Class contextClass = Class.forName(className);
            metricsContext = contextClass.newInstance();
            metricsContext.init(contextName, this);
            this.contextMap.put(contextName, metricsContext);
        }
        return metricsContext;
    }
    
    public synchronized MetricsContext getContext(final String contextName) throws IOException, ClassNotFoundException, InstantiationException, IllegalAccessException {
        return this.getContext(contextName, contextName);
    }
    
    public synchronized Collection<MetricsContext> getAllContexts() {
        return new ArrayList<MetricsContext>(this.contextMap.values());
    }
    
    public static synchronized MetricsContext getNullContext(final String contextName) {
        MetricsContext nullContext = ContextFactory.nullContextMap.get(contextName);
        if (nullContext == null) {
            nullContext = new NullContext();
            ContextFactory.nullContextMap.put(contextName, nullContext);
        }
        return nullContext;
    }
    
    public static synchronized ContextFactory getFactory() throws IOException {
        if (ContextFactory.theFactory == null) {
            (ContextFactory.theFactory = new ContextFactory()).setAttributes();
        }
        return ContextFactory.theFactory;
    }
    
    private void setAttributes() throws IOException {
        final InputStream is = this.getClass().getResourceAsStream("/hadoop-metrics.properties");
        if (is != null) {
            try {
                final Properties properties = new Properties();
                properties.load(is);
                for (final String propertyName : properties.keySet()) {
                    final String propertyValue = properties.getProperty(propertyName);
                    this.setAttribute(propertyName, propertyValue);
                }
            }
            finally {
                is.close();
            }
        }
    }
    
    static {
        ContextFactory.theFactory = null;
        ContextFactory.nullContextMap = new HashMap<String, MetricsContext>();
    }
}
