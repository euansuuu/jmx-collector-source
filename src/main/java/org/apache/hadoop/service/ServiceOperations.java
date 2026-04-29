// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.service;

import java.util.ArrayList;
import java.util.List;
import org.apache.commons.logging.LogFactory;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public final class ServiceOperations
{
    private static final Log LOG;
    
    private ServiceOperations() {
    }
    
    public static void stop(final Service service) {
        if (service != null) {
            service.stop();
        }
    }
    
    public static Exception stopQuietly(final Service service) {
        return stopQuietly(ServiceOperations.LOG, service);
    }
    
    public static Exception stopQuietly(final Log log, final Service service) {
        try {
            stop(service);
        }
        catch (final Exception e) {
            log.warn("When stopping the service " + service.getName() + " : " + e, e);
            return e;
        }
        return null;
    }
    
    static {
        LOG = LogFactory.getLog(AbstractService.class);
    }
    
    public static class ServiceListeners
    {
        private final List<ServiceStateChangeListener> listeners;
        
        public ServiceListeners() {
            this.listeners = new ArrayList<ServiceStateChangeListener>();
        }
        
        public synchronized void add(final ServiceStateChangeListener l) {
            if (!this.listeners.contains(l)) {
                this.listeners.add(l);
            }
        }
        
        public synchronized boolean remove(final ServiceStateChangeListener l) {
            return this.listeners.remove(l);
        }
        
        public synchronized void reset() {
            this.listeners.clear();
        }
        
        public void notifyListeners(final Service service) {
            final ServiceStateChangeListener[] callbacks;
            synchronized (this) {
                callbacks = this.listeners.toArray(new ServiceStateChangeListener[this.listeners.size()]);
            }
            for (final ServiceStateChangeListener l : callbacks) {
                l.stateChanged(service);
            }
        }
    }
}
