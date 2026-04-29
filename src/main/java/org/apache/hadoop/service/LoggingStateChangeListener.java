// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.service;

import org.apache.commons.logging.LogFactory;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class LoggingStateChangeListener implements ServiceStateChangeListener
{
    private static final Log LOG;
    private final Log log;
    
    public LoggingStateChangeListener(final Log log) {
        log.isDebugEnabled();
        this.log = log;
    }
    
    public LoggingStateChangeListener() {
        this(LoggingStateChangeListener.LOG);
    }
    
    @Override
    public void stateChanged(final Service service) {
        this.log.info("Entry to state " + service.getServiceState() + " for " + service.getName());
    }
    
    static {
        LOG = LogFactory.getLog(LoggingStateChangeListener.class);
    }
}
