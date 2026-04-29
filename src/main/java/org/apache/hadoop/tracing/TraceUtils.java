// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.tracing;

import java.util.Collections;
import java.util.Iterator;
import java.util.HashMap;
import org.apache.htrace.HTraceConfiguration;
import org.apache.hadoop.conf.Configuration;
import java.util.List;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
public class TraceUtils
{
    private static List<SpanReceiverInfo.ConfigurationPair> EMPTY;
    
    public static HTraceConfiguration wrapHadoopConf(final String prefix, final Configuration conf) {
        return wrapHadoopConf(prefix, conf, TraceUtils.EMPTY);
    }
    
    public static HTraceConfiguration wrapHadoopConf(final String prefix, final Configuration conf, final List<SpanReceiverInfo.ConfigurationPair> extraConfig) {
        final HashMap<String, String> extraMap = new HashMap<String, String>();
        for (final SpanReceiverInfo.ConfigurationPair pair : extraConfig) {
            extraMap.put(pair.getKey(), pair.getValue());
        }
        return new HTraceConfiguration() {
            @Override
            public String get(final String key) {
                if (extraMap.containsKey(key)) {
                    return extraMap.get(key);
                }
                return conf.get(prefix + key, "");
            }
            
            @Override
            public String get(final String key, final String defaultValue) {
                if (extraMap.containsKey(key)) {
                    return extraMap.get(key);
                }
                return conf.get(prefix + key, defaultValue);
            }
        };
    }
    
    static {
        TraceUtils.EMPTY = Collections.emptyList();
    }
}
