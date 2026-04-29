// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import org.apache.commons.logging.LogFactory;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;

@InterfaceStability.Evolving
public class ThreadUtil
{
    private static final Log LOG;
    
    public static void sleepAtLeastIgnoreInterrupts(final long millis) {
        final long start = Time.now();
        while (Time.now() - start < millis) {
            final long timeToSleep = millis - (Time.now() - start);
            try {
                Thread.sleep(timeToSleep);
            }
            catch (final InterruptedException ie) {
                ThreadUtil.LOG.warn("interrupted while sleeping", ie);
            }
        }
    }
    
    static {
        LOG = LogFactory.getLog(ThreadUtil.class);
    }
}
