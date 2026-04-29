// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.ipc;

public interface FairCallQueueMXBean
{
    int[] getQueueSizes();
    
    long[] getOverflowedCalls();
    
    int getRevision();
}
