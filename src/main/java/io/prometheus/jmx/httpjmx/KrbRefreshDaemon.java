// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.jmx.httpjmx;

import java.io.IOException;
import org.apache.hadoop.security.UserGroupInformation;
import org.apache.hadoop.conf.Configuration;

@Deprecated
public class KrbRefreshDaemon implements Runnable
{
    private boolean start;
    private ConfigLoad.Config cfg;
    
    public KrbRefreshDaemon(final ConfigLoad.Config cfg) {
        this.start = true;
        this.cfg = cfg;
    }
    
    @Override
    public void run() {
        while (this.start) {
            try {
                final Configuration conf = new Configuration();
                conf.set("hadoop.security.authentication", "Kerberos");
                UserGroupInformation.setConfiguration(conf);
                UserGroupInformation.loginUserFromKeytab(this.cfg.krbPrincipal, this.cfg.krbKeyTab);
                Thread.sleep(86400000L);
            }
            catch (final IOException e) {
                e.printStackTrace();
            }
            catch (final InterruptedException e2) {
                e2.printStackTrace();
            }
        }
    }
}
