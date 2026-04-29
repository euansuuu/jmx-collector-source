// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.spi;

import java.util.SortedMap;
import org.apache.hadoop.metrics.MetricsException;
import java.util.List;
import java.util.TreeMap;
import java.util.Iterator;
import java.util.Collection;
import java.util.ArrayList;
import java.util.TimerTask;
import org.apache.hadoop.metrics.MetricsRecord;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import org.apache.hadoop.metrics.ContextFactory;
import org.apache.hadoop.metrics.Updater;
import java.util.Set;
import java.util.Timer;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.metrics.MetricsContext;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public abstract class AbstractMetricsContext implements MetricsContext
{
    private int period;
    private Timer timer;
    private Set<Updater> updaters;
    private volatile boolean isMonitoring;
    private ContextFactory factory;
    private String contextName;
    private Map<String, RecordMap> bufferedData;
    
    protected AbstractMetricsContext() {
        this.period = 5;
        this.timer = null;
        this.updaters = new HashSet<Updater>(1);
        this.isMonitoring = false;
        this.factory = null;
        this.contextName = null;
        this.bufferedData = new HashMap<String, RecordMap>();
    }
    
    @Override
    public void init(final String contextName, final ContextFactory factory) {
        this.contextName = contextName;
        this.factory = factory;
    }
    
    protected String getAttribute(final String attributeName) {
        final String factoryAttribute = this.contextName + "." + attributeName;
        return (String)this.factory.getAttribute(factoryAttribute);
    }
    
    protected Map<String, String> getAttributeTable(final String tableName) {
        final String prefix = this.contextName + "." + tableName + ".";
        final Map<String, String> result = new HashMap<String, String>();
        for (final String attributeName : this.factory.getAttributeNames()) {
            if (attributeName.startsWith(prefix)) {
                final String name = attributeName.substring(prefix.length());
                final String value = (String)this.factory.getAttribute(attributeName);
                result.put(name, value);
            }
        }
        return result;
    }
    
    @Override
    public String getContextName() {
        return this.contextName;
    }
    
    public ContextFactory getContextFactory() {
        return this.factory;
    }
    
    @Override
    public synchronized void startMonitoring() throws IOException {
        if (!this.isMonitoring) {
            this.startTimer();
            this.isMonitoring = true;
        }
    }
    
    @Override
    public synchronized void stopMonitoring() {
        if (this.isMonitoring) {
            this.stopTimer();
            this.isMonitoring = false;
        }
    }
    
    @Override
    public boolean isMonitoring() {
        return this.isMonitoring;
    }
    
    @Override
    public synchronized void close() {
        this.stopMonitoring();
        this.clearUpdaters();
    }
    
    @Override
    public final synchronized MetricsRecord createRecord(final String recordName) {
        if (this.bufferedData.get(recordName) == null) {
            this.bufferedData.put(recordName, new RecordMap());
        }
        return this.newRecord(recordName);
    }
    
    protected MetricsRecord newRecord(final String recordName) {
        return new MetricsRecordImpl(recordName, this);
    }
    
    @Override
    public synchronized void registerUpdater(final Updater updater) {
        if (!this.updaters.contains(updater)) {
            this.updaters.add(updater);
        }
    }
    
    @Override
    public synchronized void unregisterUpdater(final Updater updater) {
        this.updaters.remove(updater);
    }
    
    private synchronized void clearUpdaters() {
        this.updaters.clear();
    }
    
    private synchronized void startTimer() {
        if (this.timer == null) {
            this.timer = new Timer("Timer thread for monitoring " + this.getContextName(), true);
            final TimerTask task = new TimerTask() {
                @Override
                public void run() {
                    try {
                        AbstractMetricsContext.this.timerEvent();
                    }
                    catch (final IOException ioe) {
                        ioe.printStackTrace();
                    }
                }
            };
            final long millis = this.period * 1000;
            this.timer.scheduleAtFixedRate(task, millis, millis);
        }
    }
    
    private synchronized void stopTimer() {
        if (this.timer != null) {
            this.timer.cancel();
            this.timer = null;
        }
    }
    
    private void timerEvent() throws IOException {
        if (this.isMonitoring) {
            final Collection<Updater> myUpdaters;
            synchronized (this) {
                myUpdaters = new ArrayList<Updater>(this.updaters);
            }
            for (final Updater updater : myUpdaters) {
                try {
                    updater.doUpdates(this);
                }
                catch (final Throwable throwable) {
                    throwable.printStackTrace();
                }
            }
            this.emitRecords();
        }
    }
    
    private synchronized void emitRecords() throws IOException {
        for (final Map.Entry<String, RecordMap> recordEntry : this.bufferedData.entrySet()) {
            final RecordMap recordMap = recordEntry.getValue();
            synchronized (recordMap) {
                final Set<Map.Entry<TagMap, MetricMap>> entrySet = recordMap.entrySet();
                for (final Map.Entry<TagMap, MetricMap> entry : entrySet) {
                    final OutputRecord outRec = new OutputRecord(entry.getKey(), entry.getValue());
                    this.emitRecord(this.contextName, recordEntry.getKey(), outRec);
                }
            }
        }
        this.flush();
    }
    
    @Override
    public synchronized Map<String, Collection<OutputRecord>> getAllRecords() {
        final Map<String, Collection<OutputRecord>> out = new TreeMap<String, Collection<OutputRecord>>();
        for (final Map.Entry<String, RecordMap> recordEntry : this.bufferedData.entrySet()) {
            final RecordMap recordMap = recordEntry.getValue();
            synchronized (recordMap) {
                final List<OutputRecord> records = new ArrayList<OutputRecord>();
                final Set<Map.Entry<TagMap, MetricMap>> entrySet = recordMap.entrySet();
                for (final Map.Entry<TagMap, MetricMap> entry : entrySet) {
                    final OutputRecord outRec = new OutputRecord(entry.getKey(), entry.getValue());
                    records.add(outRec);
                }
                out.put(recordEntry.getKey(), records);
            }
        }
        return out;
    }
    
    protected abstract void emitRecord(final String p0, final String p1, final OutputRecord p2) throws IOException;
    
    protected void flush() throws IOException {
    }
    
    protected void update(final MetricsRecordImpl record) {
        final String recordName = record.getRecordName();
        final TagMap tagTable = record.getTagTable();
        final Map<String, MetricValue> metricUpdates = record.getMetricTable();
        final RecordMap recordMap = this.getRecordMap(recordName);
        synchronized (recordMap) {
            MetricMap metricMap = ((HashMap<K, MetricMap>)recordMap).get(tagTable);
            if (metricMap == null) {
                metricMap = new MetricMap();
                final TagMap tagMap = new TagMap(tagTable);
                recordMap.put(tagMap, metricMap);
            }
            final Set<Map.Entry<String, MetricValue>> entrySet = metricUpdates.entrySet();
            for (final Map.Entry<String, MetricValue> entry : entrySet) {
                final String metricName = entry.getKey();
                final MetricValue updateValue = entry.getValue();
                final Number updateNumber = updateValue.getNumber();
                final Number currentNumber = ((TreeMap<K, Number>)metricMap).get(metricName);
                if (currentNumber == null || updateValue.isAbsolute()) {
                    metricMap.put(metricName, updateNumber);
                }
                else {
                    final Number newNumber = this.sum(updateNumber, currentNumber);
                    metricMap.put(metricName, newNumber);
                }
            }
        }
    }
    
    private synchronized RecordMap getRecordMap(final String recordName) {
        return this.bufferedData.get(recordName);
    }
    
    private Number sum(final Number a, final Number b) {
        if (a instanceof Integer) {
            return a.intValue() + b.intValue();
        }
        if (a instanceof Float) {
            return new Float(a.floatValue() + b.floatValue());
        }
        if (a instanceof Short) {
            return (short)(a.shortValue() + b.shortValue());
        }
        if (a instanceof Byte) {
            return (byte)(a.byteValue() + b.byteValue());
        }
        if (a instanceof Long) {
            return a.longValue() + b.longValue();
        }
        throw new MetricsException("Invalid number type");
    }
    
    protected void remove(final MetricsRecordImpl record) {
        final String recordName = record.getRecordName();
        final TagMap tagTable = record.getTagTable();
        final RecordMap recordMap = this.getRecordMap(recordName);
        synchronized (recordMap) {
            final Iterator<TagMap> it = ((HashMap<TagMap, V>)recordMap).keySet().iterator();
            while (it.hasNext()) {
                final TagMap rowTags = it.next();
                if (rowTags.containsAll(tagTable)) {
                    it.remove();
                }
            }
        }
    }
    
    @Override
    public int getPeriod() {
        return this.period;
    }
    
    protected void setPeriod(final int period) {
        this.period = period;
    }
    
    protected void parseAndSetPeriod(final String attributeName) {
        final String periodStr = this.getAttribute(attributeName);
        if (periodStr != null) {
            int period = 0;
            try {
                period = Integer.parseInt(periodStr);
            }
            catch (final NumberFormatException ex) {}
            if (period <= 0) {
                throw new MetricsException("Invalid period: " + periodStr);
            }
            this.setPeriod(period);
        }
    }
    
    @InterfaceAudience.Private
    public static class TagMap extends TreeMap<String, Object>
    {
        private static final long serialVersionUID = 3546309335061952993L;
        
        TagMap() {
        }
        
        TagMap(final TagMap orig) {
            super(orig);
        }
        
        public boolean containsAll(final TagMap other) {
            for (final Map.Entry<String, Object> entry : other.entrySet()) {
                final Object value = ((TreeMap<K, Object>)this).get(entry.getKey());
                if (value == null || !value.equals(entry.getValue())) {
                    return false;
                }
            }
            return true;
        }
    }
    
    @InterfaceAudience.Private
    public static class MetricMap extends TreeMap<String, Number>
    {
        private static final long serialVersionUID = -7495051861141631609L;
        
        MetricMap() {
        }
        
        MetricMap(final MetricMap orig) {
            super(orig);
        }
    }
    
    static class RecordMap extends HashMap<TagMap, MetricMap>
    {
        private static final long serialVersionUID = 259835619700264611L;
    }
}
