// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.jvm;

import org.apache.commons.logging.LogFactory;
import org.apache.hadoop.log.metrics.EventCounter;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.Iterator;
import java.util.List;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.MemoryMXBean;
import java.lang.management.ManagementFactory;
import org.apache.hadoop.metrics.MetricsContext;
import org.apache.hadoop.metrics.MetricsUtil;
import org.apache.hadoop.metrics.MetricsRecord;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.metrics.Updater;

@InterfaceAudience.Private
@InterfaceStability.Evolving
public class JvmMetrics implements Updater
{
    private static final float M = 1048576.0f;
    private static JvmMetrics theInstance;
    private static Log log;
    private MetricsRecord metrics;
    private long gcCount;
    private long gcTimeMillis;
    private long fatalCount;
    private long errorCount;
    private long warnCount;
    private long infoCount;
    
    public static synchronized JvmMetrics init(final String processName, final String sessionId) {
        return init(processName, sessionId, "metrics");
    }
    
    public static synchronized JvmMetrics init(final String processName, final String sessionId, final String recordName) {
        if (JvmMetrics.theInstance != null) {
            JvmMetrics.log.info("Cannot initialize JVM Metrics with processName=" + processName + ", sessionId=" + sessionId + " - already initialized");
        }
        else {
            JvmMetrics.log.info("Initializing JVM Metrics with processName=" + processName + ", sessionId=" + sessionId);
            JvmMetrics.theInstance = new JvmMetrics(processName, sessionId, recordName);
        }
        return JvmMetrics.theInstance;
    }
    
    private JvmMetrics(final String processName, final String sessionId, final String recordName) {
        this.gcCount = 0L;
        this.gcTimeMillis = 0L;
        this.fatalCount = 0L;
        this.errorCount = 0L;
        this.warnCount = 0L;
        this.infoCount = 0L;
        final MetricsContext context = MetricsUtil.getContext("jvm");
        (this.metrics = MetricsUtil.createRecord(context, recordName)).setTag("processName", processName);
        this.metrics.setTag("sessionId", sessionId);
        context.registerUpdater(this);
    }
    
    @Override
    public void doUpdates(final MetricsContext context) {
        this.doMemoryUpdates();
        this.doGarbageCollectionUpdates();
        this.doThreadUpdates();
        this.doEventCountUpdates();
        this.metrics.update();
    }
    
    private void doMemoryUpdates() {
        final MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
        final MemoryUsage memNonHeap = memoryMXBean.getNonHeapMemoryUsage();
        final MemoryUsage memHeap = memoryMXBean.getHeapMemoryUsage();
        final Runtime runtime = Runtime.getRuntime();
        this.metrics.setMetric("memNonHeapUsedM", memNonHeap.getUsed() / 1048576.0f);
        this.metrics.setMetric("memNonHeapCommittedM", memNonHeap.getCommitted() / 1048576.0f);
        this.metrics.setMetric("memHeapUsedM", memHeap.getUsed() / 1048576.0f);
        this.metrics.setMetric("memHeapCommittedM", memHeap.getCommitted() / 1048576.0f);
        this.metrics.setMetric("maxMemoryM", runtime.maxMemory() / 1048576.0f);
    }
    
    private void doGarbageCollectionUpdates() {
        final List<GarbageCollectorMXBean> gcBeans = ManagementFactory.getGarbageCollectorMXBeans();
        long count = 0L;
        long timeMillis = 0L;
        for (final GarbageCollectorMXBean gcBean : gcBeans) {
            count += gcBean.getCollectionCount();
            timeMillis += gcBean.getCollectionTime();
        }
        this.metrics.incrMetric("gcCount", (int)(count - this.gcCount));
        this.metrics.incrMetric("gcTimeMillis", (int)(timeMillis - this.gcTimeMillis));
        this.gcCount = count;
        this.gcTimeMillis = timeMillis;
    }
    
    private void doThreadUpdates() {
        final ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();
        final long[] threadIds = threadMXBean.getAllThreadIds();
        final ThreadInfo[] threadInfos = threadMXBean.getThreadInfo(threadIds, 0);
        int threadsNew = 0;
        int threadsRunnable = 0;
        int threadsBlocked = 0;
        int threadsWaiting = 0;
        int threadsTimedWaiting = 0;
        int threadsTerminated = 0;
        for (final ThreadInfo threadInfo : threadInfos) {
            if (threadInfo != null) {
                final Thread.State state = threadInfo.getThreadState();
                if (state == Thread.State.NEW) {
                    ++threadsNew;
                }
                else if (state == Thread.State.RUNNABLE) {
                    ++threadsRunnable;
                }
                else if (state == Thread.State.BLOCKED) {
                    ++threadsBlocked;
                }
                else if (state == Thread.State.WAITING) {
                    ++threadsWaiting;
                }
                else if (state == Thread.State.TIMED_WAITING) {
                    ++threadsTimedWaiting;
                }
                else if (state == Thread.State.TERMINATED) {
                    ++threadsTerminated;
                }
            }
        }
        this.metrics.setMetric("threadsNew", threadsNew);
        this.metrics.setMetric("threadsRunnable", threadsRunnable);
        this.metrics.setMetric("threadsBlocked", threadsBlocked);
        this.metrics.setMetric("threadsWaiting", threadsWaiting);
        this.metrics.setMetric("threadsTimedWaiting", threadsTimedWaiting);
        this.metrics.setMetric("threadsTerminated", threadsTerminated);
    }
    
    private void doEventCountUpdates() {
        final long newFatal = EventCounter.getFatal();
        final long newError = EventCounter.getError();
        final long newWarn = EventCounter.getWarn();
        final long newInfo = EventCounter.getInfo();
        this.metrics.incrMetric("logFatal", (int)(newFatal - this.fatalCount));
        this.metrics.incrMetric("logError", (int)(newError - this.errorCount));
        this.metrics.incrMetric("logWarn", (int)(newWarn - this.warnCount));
        this.metrics.incrMetric("logInfo", (int)(newInfo - this.infoCount));
        this.fatalCount = newFatal;
        this.errorCount = newError;
        this.warnCount = newWarn;
        this.infoCount = newInfo;
    }
    
    static {
        JvmMetrics.theInstance = null;
        JvmMetrics.log = LogFactory.getLog(JvmMetrics.class);
    }
}
