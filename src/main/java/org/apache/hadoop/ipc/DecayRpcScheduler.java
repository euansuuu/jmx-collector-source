// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.ipc;

import org.apache.hadoop.metrics2.util.MBeans;
import java.lang.ref.WeakReference;
import org.apache.commons.logging.LogFactory;
import org.codehaus.jackson.map.ObjectMapper;
import com.google.common.annotations.VisibleForTesting;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.TimerTask;
import java.util.Timer;
import org.apache.hadoop.conf.Configuration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.commons.logging.Log;

public class DecayRpcScheduler implements RpcScheduler, DecayRpcSchedulerMXBean
{
    public static final String IPC_CALLQUEUE_DECAYSCHEDULER_PERIOD_KEY = "faircallqueue.decay-scheduler.period-ms";
    public static final long IPC_CALLQUEUE_DECAYSCHEDULER_PERIOD_DEFAULT = 5000L;
    public static final String IPC_CALLQUEUE_DECAYSCHEDULER_FACTOR_KEY = "faircallqueue.decay-scheduler.decay-factor";
    public static final double IPC_CALLQUEUE_DECAYSCHEDULER_FACTOR_DEFAULT = 0.5;
    public static final String IPC_CALLQUEUE_DECAYSCHEDULER_THRESHOLDS_KEY = "faircallqueue.decay-scheduler.thresholds";
    public static final String DECAYSCHEDULER_UNKNOWN_IDENTITY = "IdentityProvider.Unknown";
    public static final Log LOG;
    private final ConcurrentHashMap<Object, AtomicLong> callCounts;
    private final AtomicLong totalCalls;
    private final AtomicReference<Map<Object, Integer>> scheduleCacheRef;
    private final long decayPeriodMillis;
    private final double decayFactor;
    private final int numQueues;
    private final double[] thresholds;
    private final IdentityProvider identityProvider;
    
    public DecayRpcScheduler(final int numQueues, final String ns, final Configuration conf) {
        this.callCounts = new ConcurrentHashMap<Object, AtomicLong>();
        this.totalCalls = new AtomicLong();
        this.scheduleCacheRef = new AtomicReference<Map<Object, Integer>>();
        if (numQueues < 1) {
            throw new IllegalArgumentException("number of queues must be > 0");
        }
        this.numQueues = numQueues;
        this.decayFactor = parseDecayFactor(ns, conf);
        this.decayPeriodMillis = parseDecayPeriodMillis(ns, conf);
        this.identityProvider = this.parseIdentityProvider(ns, conf);
        this.thresholds = parseThresholds(ns, conf, numQueues);
        final Timer timer = new Timer();
        final DecayTask task = new DecayTask(this, timer);
        timer.scheduleAtFixedRate(task, 0L, this.decayPeriodMillis);
        final MetricsProxy prox = MetricsProxy.getInstance(ns);
        prox.setDelegate(this);
    }
    
    private IdentityProvider parseIdentityProvider(final String ns, final Configuration conf) {
        final List<IdentityProvider> providers = conf.getInstances(ns + "." + "identity-provider.impl", IdentityProvider.class);
        if (providers.size() < 1) {
            DecayRpcScheduler.LOG.info("IdentityProvider not specified, defaulting to UserIdentityProvider");
            return new UserIdentityProvider();
        }
        return providers.get(0);
    }
    
    private static double parseDecayFactor(final String ns, final Configuration conf) {
        final double factor = conf.getDouble(ns + "." + "faircallqueue.decay-scheduler.decay-factor", 0.5);
        if (factor <= 0.0 || factor >= 1.0) {
            throw new IllegalArgumentException("Decay Factor must be between 0 and 1");
        }
        return factor;
    }
    
    private static long parseDecayPeriodMillis(final String ns, final Configuration conf) {
        final long period = conf.getLong(ns + "." + "faircallqueue.decay-scheduler.period-ms", 5000L);
        if (period <= 0L) {
            throw new IllegalArgumentException("Period millis must be >= 0");
        }
        return period;
    }
    
    private static double[] parseThresholds(final String ns, final Configuration conf, final int numQueues) {
        final int[] percentages = conf.getInts(ns + "." + "faircallqueue.decay-scheduler.thresholds");
        if (percentages.length == 0) {
            return getDefaultThresholds(numQueues);
        }
        if (percentages.length != numQueues - 1) {
            throw new IllegalArgumentException("Number of thresholds should be " + (numQueues - 1) + ". Was: " + percentages.length);
        }
        final double[] decimals = new double[percentages.length];
        for (int i = 0; i < percentages.length; ++i) {
            decimals[i] = percentages[i] / 100.0;
        }
        return decimals;
    }
    
    private static double[] getDefaultThresholds(final int numQueues) {
        final double[] ret = new double[numQueues - 1];
        final double div = Math.pow(2.0, numQueues - 1);
        for (int i = 0; i < ret.length; ++i) {
            ret[i] = Math.pow(2.0, i) / div;
        }
        return ret;
    }
    
    private void decayCurrentCounts() {
        long total = 0L;
        final Iterator<Map.Entry<Object, AtomicLong>> it = this.callCounts.entrySet().iterator();
        while (it.hasNext()) {
            final Map.Entry<Object, AtomicLong> entry = it.next();
            final AtomicLong count = entry.getValue();
            final long currentValue = count.get();
            final long nextValue = (long)(currentValue * this.decayFactor);
            total += nextValue;
            count.set(nextValue);
            if (nextValue == 0L) {
                it.remove();
            }
        }
        this.totalCalls.set(total);
        this.recomputeScheduleCache();
    }
    
    private void recomputeScheduleCache() {
        final Map<Object, Integer> nextCache = new HashMap<Object, Integer>();
        for (final Map.Entry<Object, AtomicLong> entry : this.callCounts.entrySet()) {
            final Object id = entry.getKey();
            final AtomicLong value = entry.getValue();
            final long snapshot = value.get();
            final int computedLevel = this.computePriorityLevel(snapshot);
            nextCache.put(id, computedLevel);
        }
        this.scheduleCacheRef.set(Collections.unmodifiableMap((Map<?, ? extends Integer>)nextCache));
    }
    
    private long getAndIncrement(final Object identity) throws InterruptedException {
        AtomicLong count = this.callCounts.get(identity);
        if (count == null) {
            count = new AtomicLong(0L);
            final AtomicLong otherCount = this.callCounts.putIfAbsent(identity, count);
            if (otherCount != null) {
                count = otherCount;
            }
        }
        this.totalCalls.getAndIncrement();
        return count.getAndIncrement();
    }
    
    private int computePriorityLevel(final long occurrences) {
        final long totalCallSnapshot = this.totalCalls.get();
        double proportion = 0.0;
        if (totalCallSnapshot > 0L) {
            proportion = occurrences / (double)totalCallSnapshot;
        }
        for (int i = this.numQueues - 1; i > 0; --i) {
            if (proportion >= this.thresholds[i - 1]) {
                return i;
            }
        }
        return 0;
    }
    
    private int cachedOrComputedPriorityLevel(final Object identity) {
        try {
            final long occurrences = this.getAndIncrement(identity);
            final Map<Object, Integer> scheduleCache = this.scheduleCacheRef.get();
            if (scheduleCache != null) {
                final Integer priority = scheduleCache.get(identity);
                if (priority != null) {
                    return priority;
                }
            }
            return this.computePriorityLevel(occurrences);
        }
        catch (final InterruptedException ie) {
            DecayRpcScheduler.LOG.warn("Caught InterruptedException, returning low priority queue");
            return this.numQueues - 1;
        }
    }
    
    @Override
    public int getPriorityLevel(final Schedulable obj) {
        String identity = this.identityProvider.makeIdentity(obj);
        if (identity == null) {
            identity = "IdentityProvider.Unknown";
        }
        return this.cachedOrComputedPriorityLevel(identity);
    }
    
    @VisibleForTesting
    public double getDecayFactor() {
        return this.decayFactor;
    }
    
    @VisibleForTesting
    public long getDecayPeriodMillis() {
        return this.decayPeriodMillis;
    }
    
    @VisibleForTesting
    public double[] getThresholds() {
        return this.thresholds;
    }
    
    @VisibleForTesting
    public void forceDecay() {
        this.decayCurrentCounts();
    }
    
    @VisibleForTesting
    public Map<Object, Long> getCallCountSnapshot() {
        final HashMap<Object, Long> snapshot = new HashMap<Object, Long>();
        for (final Map.Entry<Object, AtomicLong> entry : this.callCounts.entrySet()) {
            snapshot.put(entry.getKey(), entry.getValue().get());
        }
        return Collections.unmodifiableMap((Map<?, ? extends Long>)snapshot);
    }
    
    @VisibleForTesting
    public long getTotalCallSnapshot() {
        return this.totalCalls.get();
    }
    
    @Override
    public int getUniqueIdentityCount() {
        return this.callCounts.size();
    }
    
    @Override
    public long getTotalCallVolume() {
        return this.totalCalls.get();
    }
    
    @Override
    public String getSchedulingDecisionSummary() {
        final Map<Object, Integer> decisions = this.scheduleCacheRef.get();
        if (decisions == null) {
            return "{}";
        }
        try {
            final ObjectMapper om = new ObjectMapper();
            return om.writeValueAsString(decisions);
        }
        catch (final Exception e) {
            return "Error: " + e.getMessage();
        }
    }
    
    @Override
    public String getCallVolumeSummary() {
        try {
            final ObjectMapper om = new ObjectMapper();
            return om.writeValueAsString(this.callCounts);
        }
        catch (final Exception e) {
            return "Error: " + e.getMessage();
        }
    }
    
    static {
        LOG = LogFactory.getLog(DecayRpcScheduler.class);
    }
    
    public static class DecayTask extends TimerTask
    {
        private WeakReference<DecayRpcScheduler> schedulerRef;
        private Timer timer;
        
        public DecayTask(final DecayRpcScheduler scheduler, final Timer timer) {
            this.schedulerRef = new WeakReference<DecayRpcScheduler>(scheduler);
            this.timer = timer;
        }
        
        @Override
        public void run() {
            final DecayRpcScheduler sched = this.schedulerRef.get();
            if (sched != null) {
                sched.decayCurrentCounts();
            }
            else {
                this.timer.cancel();
                this.timer.purge();
            }
        }
    }
    
    private static final class MetricsProxy implements DecayRpcSchedulerMXBean
    {
        private static final HashMap<String, MetricsProxy> INSTANCES;
        private WeakReference<DecayRpcScheduler> delegate;
        
        private MetricsProxy(final String namespace) {
            MBeans.register(namespace, "DecayRpcScheduler", this);
        }
        
        public static synchronized MetricsProxy getInstance(final String namespace) {
            MetricsProxy mp = MetricsProxy.INSTANCES.get(namespace);
            if (mp == null) {
                mp = new MetricsProxy(namespace);
                MetricsProxy.INSTANCES.put(namespace, mp);
            }
            return mp;
        }
        
        public void setDelegate(final DecayRpcScheduler obj) {
            this.delegate = new WeakReference<DecayRpcScheduler>(obj);
        }
        
        @Override
        public String getSchedulingDecisionSummary() {
            final DecayRpcScheduler scheduler = this.delegate.get();
            if (scheduler == null) {
                return "No Active Scheduler";
            }
            return scheduler.getSchedulingDecisionSummary();
        }
        
        @Override
        public String getCallVolumeSummary() {
            final DecayRpcScheduler scheduler = this.delegate.get();
            if (scheduler == null) {
                return "No Active Scheduler";
            }
            return scheduler.getCallVolumeSummary();
        }
        
        @Override
        public int getUniqueIdentityCount() {
            final DecayRpcScheduler scheduler = this.delegate.get();
            if (scheduler == null) {
                return -1;
            }
            return scheduler.getUniqueIdentityCount();
        }
        
        @Override
        public long getTotalCallVolume() {
            final DecayRpcScheduler scheduler = this.delegate.get();
            if (scheduler == null) {
                return -1L;
            }
            return scheduler.getTotalCallVolume();
        }
        
        static {
            INSTANCES = new HashMap<String, MetricsProxy>();
        }
    }
}
