// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics2.util;

import org.apache.commons.logging.LogFactory;
import org.apache.hadoop.metrics2.lib.DefaultMetricsSystem;
import javax.management.MBeanServer;
import javax.management.InstanceAlreadyExistsException;
import java.lang.management.ManagementFactory;
import javax.management.ObjectName;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Stable
public class MBeans
{
    private static final Log LOG;
    
    public static ObjectName register(final String serviceName, final String nameName, final Object theMbean) {
        final MBeanServer mbs = ManagementFactory.getPlatformMBeanServer();
        final ObjectName name = getMBeanName(serviceName, nameName);
        try {
            mbs.registerMBean(theMbean, name);
            MBeans.LOG.debug("Registered " + name);
            return name;
        }
        catch (final InstanceAlreadyExistsException iaee) {
            if (MBeans.LOG.isTraceEnabled()) {
                MBeans.LOG.trace("Failed to register MBean \"" + name + "\"", iaee);
            }
            else {
                MBeans.LOG.warn("Failed to register MBean \"" + name + "\": Instance already exists.");
            }
        }
        catch (final Exception e) {
            MBeans.LOG.warn("Failed to register MBean \"" + name + "\"", e);
        }
        return null;
    }
    
    public static void unregister(final ObjectName mbeanName) {
        MBeans.LOG.debug("Unregistering " + mbeanName);
        final MBeanServer mbs = ManagementFactory.getPlatformMBeanServer();
        if (mbeanName == null) {
            MBeans.LOG.debug("Stacktrace: ", new Throwable());
            return;
        }
        try {
            mbs.unregisterMBean(mbeanName);
        }
        catch (final Exception e) {
            MBeans.LOG.warn("Error unregistering " + mbeanName, e);
        }
        DefaultMetricsSystem.removeMBeanName(mbeanName);
    }
    
    private static ObjectName getMBeanName(final String serviceName, final String nameName) {
        ObjectName name = null;
        final String nameStr = "Hadoop:service=" + serviceName + ",name=" + nameName;
        try {
            name = DefaultMetricsSystem.newMBeanName(nameStr);
        }
        catch (final Exception e) {
            MBeans.LOG.warn("Error creating MBean object name: " + nameStr, e);
        }
        return name;
    }
    
    static {
        LOG = LogFactory.getLog(MBeans.class);
    }
}
