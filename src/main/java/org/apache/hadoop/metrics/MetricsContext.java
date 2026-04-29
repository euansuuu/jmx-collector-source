// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics;

import org.apache.hadoop.metrics.spi.OutputRecord;
import java.util.Collection;
import java.util.Map;
import java.io.IOException;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Evolving
public interface MetricsContext
{
    public static final int DEFAULT_PERIOD = 5;
    
    void init(final String p0, final ContextFactory p1);
    
    String getContextName();
    
    void startMonitoring() throws IOException;
    
    void stopMonitoring();
    
    boolean isMonitoring();
    
    void close();
    
    MetricsRecord createRecord(final String p0);
    
    void registerUpdater(final Updater p0);
    
    void unregisterUpdater(final Updater p0);
    
    int getPeriod();
    
    Map<String, Collection<OutputRecord>> getAllRecords();
}
