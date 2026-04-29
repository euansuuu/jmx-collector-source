// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.util;

import javax.management.MalformedObjectNameException;
import javax.management.InstanceNotFoundException;
import javax.management.MBeanServer;
import javax.management.InstanceAlreadyExistsException;
import java.lang.management.ManagementFactory;
import javax.management.ObjectName;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
public class MBeanUtil
{
    public static ObjectName registerMBean(final String serviceName, final String nameName, final Object theMbean) {
        final MBeanServer mbs = ManagementFactory.getPlatformMBeanServer();
        final ObjectName name = getMBeanName(serviceName, nameName);
        try {
            mbs.registerMBean(theMbean, name);
            return name;
        }
        catch (final InstanceAlreadyExistsException ex) {}
        catch (final Exception e) {
            e.printStackTrace();
        }
        return null;
    }
    
    public static void unregisterMBean(final ObjectName mbeanName) {
        final MBeanServer mbs = ManagementFactory.getPlatformMBeanServer();
        if (mbeanName == null) {
            return;
        }
        try {
            mbs.unregisterMBean(mbeanName);
        }
        catch (final InstanceNotFoundException ex) {}
        catch (final Exception e) {
            e.printStackTrace();
        }
    }
    
    private static ObjectName getMBeanName(final String serviceName, final String nameName) {
        ObjectName name = null;
        try {
            name = new ObjectName("hadoop:service=" + serviceName + ",name=" + nameName);
        }
        catch (final MalformedObjectNameException e) {
            e.printStackTrace();
        }
        return name;
    }
}
