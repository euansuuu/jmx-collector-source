// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.jmx;

import java.util.Iterator;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.concurrent.ConcurrentHashMap;
import java.util.LinkedHashMap;
import javax.management.ObjectName;
import java.util.Map;
import java.util.regex.Pattern;

class JmxMBeanPropertyCache
{
    private static final Pattern PROPERTY_PATTERN;
    private final Map<ObjectName, LinkedHashMap<String, String>> keyPropertiesPerBean;
    
    public JmxMBeanPropertyCache() {
        this.keyPropertiesPerBean = new ConcurrentHashMap<ObjectName, LinkedHashMap<String, String>>();
    }
    
    Map<ObjectName, LinkedHashMap<String, String>> getKeyPropertiesPerBean() {
        return this.keyPropertiesPerBean;
    }
    
    public LinkedHashMap<String, String> getKeyPropertyList(final ObjectName mbeanName) {
        LinkedHashMap<String, String> keyProperties = this.keyPropertiesPerBean.get(mbeanName);
        if (keyProperties == null) {
            keyProperties = new LinkedHashMap<String, String>();
            String properties = mbeanName.getKeyPropertyListString();
            final Matcher match = JmxMBeanPropertyCache.PROPERTY_PATTERN.matcher(properties);
            while (match.lookingAt()) {
                keyProperties.put(match.group(1), match.group(2));
                properties = properties.substring(match.end());
                if (properties.startsWith(",")) {
                    properties = properties.substring(1);
                }
                match.reset(properties);
            }
            this.keyPropertiesPerBean.put(mbeanName, keyProperties);
        }
        return keyProperties;
    }
    
    public void onlyKeepMBeans(final Set<ObjectName> latestBeans) {
        for (final ObjectName prevName : this.keyPropertiesPerBean.keySet()) {
            if (!latestBeans.contains(prevName)) {
                this.keyPropertiesPerBean.remove(prevName);
            }
        }
    }
    
    static {
        PROPERTY_PATTERN = Pattern.compile("([^,=:\\*\\?]+)=(\"(?:[^\\\\\"]*(?:\\\\.)?)*\"|[^,=:\"]*)");
    }
}
