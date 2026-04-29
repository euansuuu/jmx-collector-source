// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import org.apache.commons.logging.LogFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ExecutorService;
import com.google.common.annotations.VisibleForTesting;
import org.apache.commons.logging.Log;

public class ShutdownThreadsHelper
{
    private static Log LOG;
    @VisibleForTesting
    static final int SHUTDOWN_WAIT_MS = 3000;
    
    public static boolean shutdownThread(final Thread thread) {
        return shutdownThread(thread, 3000L);
    }
    
    public static boolean shutdownThread(final Thread thread, final long timeoutInMilliSeconds) {
        if (thread == null) {
            return true;
        }
        try {
            thread.interrupt();
            thread.join(timeoutInMilliSeconds);
            return true;
        }
        catch (final InterruptedException ie) {
            ShutdownThreadsHelper.LOG.warn("Interrupted while shutting down thread - " + thread.getName());
            return false;
        }
    }
    
    public static boolean shutdownExecutorService(final ExecutorService service) throws InterruptedException {
        return shutdownExecutorService(service, 3000L);
    }
    
    public static boolean shutdownExecutorService(final ExecutorService service, final long timeoutInMs) throws InterruptedException {
        if (service == null) {
            return true;
        }
        service.shutdown();
        if (!service.awaitTermination(timeoutInMs, TimeUnit.MILLISECONDS)) {
            service.shutdownNow();
            return service.awaitTermination(timeoutInMs, TimeUnit.MILLISECONDS);
        }
        return true;
    }
    
    static {
        ShutdownThreadsHelper.LOG = LogFactory.getLog(ShutdownThreadsHelper.class);
    }
}
