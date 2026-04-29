// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.jmx;

import java.util.logging.Level;
import javax.management.openmbean.TabularType;
import javax.management.openmbean.CompositeType;
import java.util.TreeSet;
import javax.management.openmbean.TabularData;
import java.util.Collection;
import javax.management.openmbean.CompositeData;
import java.util.Date;
import javax.management.AttributeList;
import javax.management.MBeanInfo;
import java.util.LinkedList;
import javax.management.Attribute;
import javax.management.MBeanAttributeInfo;
import java.util.LinkedHashMap;
import javax.management.JMException;
import java.io.IOException;
import java.util.Iterator;
import java.util.Set;
import javax.management.MBeanServerConnection;
import javax.management.remote.JMXConnector;
import javax.management.ObjectInstance;
import javax.management.QueryExp;
import java.util.HashSet;
import java.util.Map;
import javax.management.remote.JMXConnectorFactory;
import javax.management.remote.JMXServiceURL;
import javax.rmi.ssl.SslRMIClientSocketFactory;
import java.util.HashMap;
import java.lang.management.ManagementFactory;
import javax.management.ObjectName;
import java.util.List;
import java.util.logging.Logger;

class JmxScraper
{
    private static final Logger logger;
    private final MBeanReceiver receiver;
    private final String jmxUrl;
    private final String username;
    private final String password;
    private final boolean ssl;
    private final List<ObjectName> whitelistObjectNames;
    private final List<ObjectName> blacklistObjectNames;
    private final JmxMBeanPropertyCache jmxMBeanPropertyCache;
    private final OptionalValueExtractor optionalValueExtractor;
    
    public JmxScraper(final String jmxUrl, final String username, final String password, final boolean ssl, final List<ObjectName> whitelistObjectNames, final List<ObjectName> blacklistObjectNames, final MBeanReceiver receiver, final JmxMBeanPropertyCache jmxMBeanPropertyCache) {
        this.optionalValueExtractor = new OptionalValueExtractor();
        this.jmxUrl = jmxUrl;
        this.receiver = receiver;
        this.username = username;
        this.password = password;
        this.ssl = ssl;
        this.whitelistObjectNames = whitelistObjectNames;
        this.blacklistObjectNames = blacklistObjectNames;
        this.jmxMBeanPropertyCache = jmxMBeanPropertyCache;
    }
    
    public void doScrape() throws Exception {
        JMXConnector jmxc = null;
        MBeanServerConnection beanConn;
        if (this.jmxUrl.isEmpty()) {
            beanConn = ManagementFactory.getPlatformMBeanServer();
        }
        else {
            final Map<String, Object> environment = new HashMap<String, Object>();
            if (this.username != null && this.username.length() != 0 && this.password != null && this.password.length() != 0) {
                final String[] credent = { this.username, this.password };
                environment.put("jmx.remote.credentials", credent);
            }
            if (this.ssl) {
                environment.put("java.naming.security.protocol", "ssl");
                final SslRMIClientSocketFactory clientSocketFactory = new SslRMIClientSocketFactory();
                environment.put("jmx.remote.rmi.client.socket.factory", clientSocketFactory);
                environment.put("com.sun.jndi.rmi.factory.socket", clientSocketFactory);
            }
            jmxc = JMXConnectorFactory.connect(new JMXServiceURL(this.jmxUrl), environment);
            beanConn = jmxc.getMBeanServerConnection();
        }
        try {
            final Set<ObjectName> mBeanNames = new HashSet<ObjectName>();
            for (final ObjectName name : this.whitelistObjectNames) {
                for (final ObjectInstance instance : beanConn.queryMBeans(name, null)) {
                    mBeanNames.add(instance.getObjectName());
                }
            }
            for (final ObjectName name : this.blacklistObjectNames) {
                for (final ObjectInstance instance : beanConn.queryMBeans(name, null)) {
                    mBeanNames.remove(instance.getObjectName());
                }
            }
            this.jmxMBeanPropertyCache.onlyKeepMBeans(mBeanNames);
            for (final ObjectName objectName : mBeanNames) {
                final long start = System.nanoTime();
                this.scrapeBean(beanConn, objectName);
                JmxScraper.logger.fine("TIME: " + (System.nanoTime() - start) + " ns for " + objectName.toString());
            }
        }
        finally {
            if (jmxc != null) {
                jmxc.close();
            }
        }
    }
    
    private void scrapeBean(final MBeanServerConnection beanConn, final ObjectName mbeanName) {
        MBeanInfo info;
        try {
            info = beanConn.getMBeanInfo(mbeanName);
        }
        catch (final IOException e) {
            logScrape(mbeanName.toString(), "getMBeanInfo Fail: " + e);
            return;
        }
        catch (final JMException e2) {
            logScrape(mbeanName.toString(), "getMBeanInfo Fail: " + e2);
            return;
        }
        final MBeanAttributeInfo[] attrInfos = info.getAttributes();
        final Map<String, MBeanAttributeInfo> name2AttrInfo = new LinkedHashMap<String, MBeanAttributeInfo>();
        for (int idx = 0; idx < attrInfos.length; ++idx) {
            final MBeanAttributeInfo attr = attrInfos[idx];
            if (!attr.isReadable()) {
                logScrape(mbeanName, attr, "not readable");
            }
            else {
                name2AttrInfo.put(attr.getName(), attr);
            }
        }
        AttributeList attributes;
        try {
            attributes = beanConn.getAttributes(mbeanName, name2AttrInfo.keySet().toArray(new String[0]));
            if (attributes == null) {
                logScrape(mbeanName.toString(), "getAttributes Fail: attributes are null");
                return;
            }
        }
        catch (final Exception e3) {
            logScrape(mbeanName, name2AttrInfo.keySet(), "Fail: " + e3);
            return;
        }
        for (final Object attributeObj : attributes.asList()) {
            if (Attribute.class.isInstance(attributeObj)) {
                final Attribute attribute = (Attribute)attributeObj;
                final MBeanAttributeInfo attr2 = name2AttrInfo.get(attribute.getName());
                logScrape(mbeanName, attr2, "process");
                this.processBeanValue(mbeanName.getDomain(), this.jmxMBeanPropertyCache.getKeyPropertyList(mbeanName), new LinkedList<String>(), attr2.getName(), attr2.getType(), attr2.getDescription(), attribute.getValue());
            }
        }
    }
    
    private void processBeanValue(final String domain, final LinkedHashMap<String, String> beanProperties, LinkedList<String> attrKeys, final String attrName, String attrType, final String attrDescription, Object value) {
        if (value == null) {
            logScrape(domain + beanProperties + attrName, "null");
        }
        else if (value instanceof Number || value instanceof String || value instanceof Boolean || value instanceof Date) {
            if (value instanceof Date) {
                attrType = "java.lang.Double";
                value = ((Date)value).getTime() / 1000.0;
            }
            logScrape(domain + beanProperties + attrName, value.toString());
            this.receiver.recordBean(domain, beanProperties, attrKeys, attrName, attrType, attrDescription, value);
        }
        else if (value instanceof CompositeData) {
            logScrape(domain + beanProperties + attrName, "compositedata");
            final CompositeData composite = (CompositeData)value;
            final CompositeType type = composite.getCompositeType();
            attrKeys = new LinkedList<String>(attrKeys);
            attrKeys.add(attrName);
            for (final String key : type.keySet()) {
                final String typ = type.getType(key).getTypeName();
                final Object valu = composite.get(key);
                this.processBeanValue(domain, beanProperties, attrKeys, key, typ, type.getDescription(), valu);
            }
        }
        else if (value instanceof TabularData) {
            logScrape(domain + beanProperties + attrName, "tabulardata");
            final TabularData tds = (TabularData)value;
            final TabularType tt = tds.getTabularType();
            final List<String> rowKeys = tt.getIndexNames();
            final CompositeType type2 = tt.getRowType();
            final Set<String> valueKeys = new TreeSet<String>(type2.keySet());
            valueKeys.removeAll(rowKeys);
            final LinkedList<String> extendedAttrKeys = new LinkedList<String>(attrKeys);
            extendedAttrKeys.add(attrName);
            for (final Object valu2 : tds.values()) {
                if (valu2 instanceof CompositeData) {
                    final CompositeData composite2 = (CompositeData)valu2;
                    final LinkedHashMap<String, String> l2s = new LinkedHashMap<String, String>(beanProperties);
                    for (String idx : rowKeys) {
                        final Object obj = composite2.get(idx);
                        if (obj != null) {
                            while (l2s.containsKey(idx)) {
                                idx += "_";
                            }
                            l2s.put(idx, obj.toString());
                        }
                    }
                    for (final String valueIdx : valueKeys) {
                        LinkedList<String> attrNames = extendedAttrKeys;
                        final String typ2 = type2.getType(valueIdx).getTypeName();
                        String name = valueIdx;
                        if (valueIdx.toLowerCase().equals("value")) {
                            attrNames = attrKeys;
                            name = attrName;
                        }
                        this.processBeanValue(domain, l2s, attrNames, name, typ2, type2.getDescription(), composite2.get(valueIdx));
                    }
                }
                else {
                    logScrape(domain, "not a correct tabulardata format");
                }
            }
        }
        else if (value.getClass().isArray()) {
            logScrape(domain, "arrays are unsupported");
        }
        else if (this.optionalValueExtractor.isOptional(value)) {
            logScrape(domain + beanProperties + attrName, "java.util.Optional");
            this.processBeanValue(domain, beanProperties, attrKeys, attrName, attrType, attrDescription, this.optionalValueExtractor.getOptionalValueOrNull(value));
        }
        else {
            logScrape(domain + beanProperties, attrType + " is not exported");
        }
    }
    
    private static void logScrape(final ObjectName mbeanName, final Set<String> names, final String msg) {
        logScrape(mbeanName + "_" + names, msg);
    }
    
    private static void logScrape(final ObjectName mbeanName, final MBeanAttributeInfo attr, final String msg) {
        logScrape(mbeanName + "'_'" + attr.getName(), msg);
    }
    
    private static void logScrape(final String name, final String msg) {
        JmxScraper.logger.log(Level.FINE, "scrape: '" + name + "': " + msg);
    }
    
    public static void main(final String[] args) throws Exception {
        final List<ObjectName> objectNames = new LinkedList<ObjectName>();
        objectNames.add(null);
        if (args.length >= 3) {
            new JmxScraper(args[0], args[1], args[2], false, objectNames, new LinkedList<ObjectName>(), new StdoutWriter(), new JmxMBeanPropertyCache()).doScrape();
        }
        else if (args.length > 0) {
            new JmxScraper(args[0], "", "", false, objectNames, new LinkedList<ObjectName>(), new StdoutWriter(), new JmxMBeanPropertyCache()).doScrape();
        }
        else {
            new JmxScraper("", "", "", false, objectNames, new LinkedList<ObjectName>(), new StdoutWriter(), new JmxMBeanPropertyCache()).doScrape();
        }
    }
    
    static {
        logger = Logger.getLogger(JmxScraper.class.getName());
    }
    
    private static class StdoutWriter implements MBeanReceiver
    {
        @Override
        public void recordBean(final String domain, final LinkedHashMap<String, String> beanProperties, final LinkedList<String> attrKeys, final String attrName, final String attrType, final String attrDescription, final Object value) {
            System.out.println(domain + beanProperties + attrKeys + attrName + ": " + value);
        }
    }
    
    public interface MBeanReceiver
    {
        void recordBean(final String p0, final LinkedHashMap<String, String> p1, final LinkedList<String> p2, final String p3, final String p4, final String p5, final Object p6);
    }
}
