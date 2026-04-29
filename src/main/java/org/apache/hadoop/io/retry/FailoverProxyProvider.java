// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.io.retry;

import org.apache.hadoop.classification.InterfaceStability;
import java.io.Closeable;

@InterfaceStability.Evolving
public interface FailoverProxyProvider<T> extends Closeable
{
    ProxyInfo<T> getProxy();
    
    void performFailover(final T p0);
    
    Class<T> getInterface();
    
    public static final class ProxyInfo<T>
    {
        public final T proxy;
        public final String proxyInfo;
        
        public ProxyInfo(final T proxy, final String proxyInfo) {
            this.proxy = proxy;
            this.proxyInfo = proxyInfo;
        }
    }
}
