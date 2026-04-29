// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Unstable
public final class Time
{
    public static long now() {
        return System.currentTimeMillis();
    }
    
    public static long monotonicNow() {
        final long NANOSECONDS_PER_MILLISECOND = 1000000L;
        return System.nanoTime() / 1000000L;
    }
}
