// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.util;

import javax.management.InvalidAttributeValueException;
import javax.management.Attribute;
import javax.management.AttributeList;
import javax.management.ReflectionException;
import javax.management.MBeanException;
import javax.management.AttributeNotFoundException;
import java.util.Iterator;
import java.util.List;
import javax.management.MBeanNotificationInfo;
import javax.management.MBeanConstructorInfo;
import javax.management.MBeanParameterInfo;
import javax.management.MBeanOperationInfo;
import org.apache.hadoop.metrics.MetricsUtil;
import javax.management.MBeanAttributeInfo;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import javax.management.MBeanInfo;
import org.apache.hadoop.classification.InterfaceAudience;
import javax.management.DynamicMBean;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
public abstract class MetricsDynamicMBeanBase implements DynamicMBean
{
    private static final String AVG_TIME = "AvgTime";
    private static final String MIN_TIME = "MinTime";
    private static final String MAX_TIME = "MaxTime";
    private static final String NUM_OPS = "NumOps";
    private static final String RESET_ALL_MIN_MAX_OP = "resetAllMinMax";
    private MetricsRegistry metricsRegistry;
    private MBeanInfo mbeanInfo;
    private Map<String, MetricsBase> metricsRateAttributeMod;
    private int numEntriesInRegistry;
    private String mbeanDescription;
    
    protected MetricsDynamicMBeanBase(final MetricsRegistry mr, final String aMBeanDescription) {
        this.numEntriesInRegistry = 0;
        this.metricsRegistry = mr;
        this.mbeanDescription = aMBeanDescription;
        this.metricsRateAttributeMod = new ConcurrentHashMap<String, MetricsBase>();
        this.createMBeanInfo();
    }
    
    private void updateMbeanInfoIfMetricsListChanged() {
        if (this.numEntriesInRegistry != this.metricsRegistry.size()) {
            this.createMBeanInfo();
        }
    }
    
    private void createMBeanInfo() {
        boolean needsMinMaxResetOperation = false;
        final List<MBeanAttributeInfo> attributesInfo = new ArrayList<MBeanAttributeInfo>();
        MBeanOperationInfo[] operationsInfo = null;
        this.numEntriesInRegistry = this.metricsRegistry.size();
        for (final MetricsBase o : this.metricsRegistry.getMetricsList()) {
            if (MetricsTimeVaryingRate.class.isInstance(o)) {
                attributesInfo.add(new MBeanAttributeInfo(o.getName() + "NumOps", "java.lang.Integer", o.getDescription(), true, false, false));
                attributesInfo.add(new MBeanAttributeInfo(o.getName() + "AvgTime", "java.lang.Long", o.getDescription(), true, false, false));
                attributesInfo.add(new MBeanAttributeInfo(o.getName() + "MinTime", "java.lang.Long", o.getDescription(), true, false, false));
                attributesInfo.add(new MBeanAttributeInfo(o.getName() + "MaxTime", "java.lang.Long", o.getDescription(), true, false, false));
                needsMinMaxResetOperation = true;
                this.metricsRateAttributeMod.put(o.getName() + "NumOps", o);
                this.metricsRateAttributeMod.put(o.getName() + "AvgTime", o);
                this.metricsRateAttributeMod.put(o.getName() + "MinTime", o);
                this.metricsRateAttributeMod.put(o.getName() + "MaxTime", o);
            }
            else if (MetricsIntValue.class.isInstance(o) || MetricsTimeVaryingInt.class.isInstance(o)) {
                attributesInfo.add(new MBeanAttributeInfo(o.getName(), "java.lang.Integer", o.getDescription(), true, false, false));
            }
            else if (MetricsLongValue.class.isInstance(o) || MetricsTimeVaryingLong.class.isInstance(o)) {
                attributesInfo.add(new MBeanAttributeInfo(o.getName(), "java.lang.Long", o.getDescription(), true, false, false));
            }
            else {
                MetricsUtil.LOG.error("unknown metrics type: " + o.getClass().getName());
            }
            if (needsMinMaxResetOperation) {
                operationsInfo = new MBeanOperationInfo[] { new MBeanOperationInfo("resetAllMinMax", "Reset (zero) All Min Max", null, "void", 1) };
            }
        }
        final MBeanAttributeInfo[] attrArray = new MBeanAttributeInfo[attributesInfo.size()];
        this.mbeanInfo = new MBeanInfo(this.getClass().getName(), this.mbeanDescription, attributesInfo.toArray(attrArray), null, operationsInfo, null);
    }
    
    @Override
    public Object getAttribute(final String attributeName) throws AttributeNotFoundException, MBeanException, ReflectionException {
        if (attributeName == null || attributeName.isEmpty()) {
            throw new IllegalArgumentException();
        }
        this.updateMbeanInfoIfMetricsListChanged();
        Object o = this.metricsRateAttributeMod.get(attributeName);
        if (o == null) {
            o = this.metricsRegistry.get(attributeName);
        }
        if (o == null) {
            throw new AttributeNotFoundException();
        }
        if (o instanceof MetricsIntValue) {
            return ((MetricsIntValue)o).get();
        }
        if (o instanceof MetricsLongValue) {
            return ((MetricsLongValue)o).get();
        }
        if (o instanceof MetricsTimeVaryingInt) {
            return ((MetricsTimeVaryingInt)o).getPreviousIntervalValue();
        }
        if (o instanceof MetricsTimeVaryingLong) {
            return ((MetricsTimeVaryingLong)o).getPreviousIntervalValue();
        }
        if (!(o instanceof MetricsTimeVaryingRate)) {
            MetricsUtil.LOG.error("unknown metrics type: " + o.getClass().getName());
            throw new AttributeNotFoundException();
        }
        final MetricsTimeVaryingRate or = (MetricsTimeVaryingRate)o;
        if (attributeName.endsWith("NumOps")) {
            return or.getPreviousIntervalNumOps();
        }
        if (attributeName.endsWith("AvgTime")) {
            return or.getPreviousIntervalAverageTime();
        }
        if (attributeName.endsWith("MinTime")) {
            return or.getMinTime();
        }
        if (attributeName.endsWith("MaxTime")) {
            return or.getMaxTime();
        }
        MetricsUtil.LOG.error("Unexpected attribute suffix");
        throw new AttributeNotFoundException();
    }
    
    @Override
    public AttributeList getAttributes(final String[] attributeNames) {
        if (attributeNames == null || attributeNames.length == 0) {
            throw new IllegalArgumentException();
        }
        this.updateMbeanInfoIfMetricsListChanged();
        final AttributeList result = new AttributeList(attributeNames.length);
        for (final String iAttributeName : attributeNames) {
            try {
                final Object value = this.getAttribute(iAttributeName);
                result.add(new Attribute(iAttributeName, value));
            }
            catch (final Exception e) {}
        }
        return result;
    }
    
    @Override
    public MBeanInfo getMBeanInfo() {
        return this.mbeanInfo;
    }
    
    @Override
    public Object invoke(final String actionName, final Object[] parms, final String[] signature) throws MBeanException, ReflectionException {
        if (actionName == null || actionName.isEmpty()) {
            throw new IllegalArgumentException();
        }
        if (!actionName.equals("resetAllMinMax") || this.mbeanInfo.getOperations().length != 1) {
            throw new ReflectionException(new NoSuchMethodException(actionName));
        }
        for (final MetricsBase m : this.metricsRegistry.getMetricsList()) {
            if (MetricsTimeVaryingRate.class.isInstance(m)) {
                MetricsTimeVaryingRate.class.cast(m).resetMinMax();
            }
        }
        return null;
    }
    
    @Override
    public void setAttribute(final Attribute attribute) throws AttributeNotFoundException, InvalidAttributeValueException, MBeanException, ReflectionException {
        throw new ReflectionException(new NoSuchMethodException("set" + attribute));
    }
    
    @Override
    public AttributeList setAttributes(final AttributeList attributes) {
        return null;
    }
}
