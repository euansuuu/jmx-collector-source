// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.ipc;

public interface DecayRpcSchedulerMXBean
{
    String getSchedulingDecisionSummary();
    
    String getCallVolumeSummary();
    
    int getUniqueIdentityCount();
    
    long getTotalCallVolume();
}
