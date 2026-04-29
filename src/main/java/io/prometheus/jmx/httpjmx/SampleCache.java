// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.jmx.httpjmx;

public class SampleCache implements Runnable
{
    private final ConfigLoad.Config config;
    private final String serverName;
    
    public SampleCache(final ConfigLoad.Config config, final String serverName) {
        this.serverName = serverName;
        this.config = config;
    }
    
    @Override
    public void run() {
        final JmxCommonHTTP jmxCommonHTTP = new JmxCommonHTTP(this.config, this.serverName);
        String res;
        if (this.config.krbSwitch) {
            res = jmxCommonHTTP.getHttpWithKrb();
        }
        else {
            res = jmxCommonHTTP.getHttp();
        }
        HadoopCollector.samplesWithServerName.put(this.serverName, jmxCommonHTTP.receiveTransfer(res));
    }
}
