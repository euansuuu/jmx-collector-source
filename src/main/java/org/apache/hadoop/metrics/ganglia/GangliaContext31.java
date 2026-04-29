// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.ganglia;

import org.apache.commons.logging.LogFactory;
import java.io.IOException;
import java.util.Iterator;
import java.net.DatagramPacket;
import java.net.SocketAddress;
import java.net.UnknownHostException;
import org.apache.hadoop.net.DNS;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.metrics.ContextFactory;
import org.apache.commons.logging.Log;

public class GangliaContext31 extends GangliaContext
{
    String hostName;
    private static final Log LOG;
    
    public GangliaContext31() {
        this.hostName = "UNKNOWN.example.com";
    }
    
    @Override
    public void init(final String contextName, final ContextFactory factory) {
        super.init(contextName, factory);
        GangliaContext31.LOG.debug("Initializing the GangliaContext31 for Ganglia 3.1 metrics.");
        final Configuration conf = new Configuration();
        if (conf.get("slave.host.name") != null) {
            this.hostName = conf.get("slave.host.name");
        }
        else {
            try {
                this.hostName = DNS.getDefaultHost(conf.get("dfs.datanode.dns.interface", "default"), conf.get("dfs.datanode.dns.nameserver", "default"));
            }
            catch (final UnknownHostException uhe) {
                GangliaContext31.LOG.error(uhe);
                this.hostName = "UNKNOWN.example.com";
            }
        }
    }
    
    @Override
    protected void emitMetric(final String name, final String type, final String value) throws IOException {
        if (name == null) {
            GangliaContext31.LOG.warn("Metric was emitted with no name.");
            return;
        }
        if (value == null) {
            GangliaContext31.LOG.warn("Metric name " + name + " was emitted with a null value.");
            return;
        }
        if (type == null) {
            GangliaContext31.LOG.warn("Metric name " + name + ", value " + value + " has no type.");
            return;
        }
        GangliaContext31.LOG.debug("Emitting metric " + name + ", type " + type + ", value " + value + " from hostname" + this.hostName);
        final String units = this.getUnits(name);
        final int slope = this.getSlope(name);
        final int tmax = this.getTmax(name);
        final int dmax = this.getDmax(name);
        this.offset = 0;
        final String groupName = name.substring(0, name.lastIndexOf("."));
        this.xdr_int(128);
        this.xdr_string(this.hostName);
        this.xdr_string(name);
        this.xdr_int(0);
        this.xdr_string(type);
        this.xdr_string(name);
        this.xdr_string(units);
        this.xdr_int(slope);
        this.xdr_int(tmax);
        this.xdr_int(dmax);
        this.xdr_int(1);
        this.xdr_string("GROUP");
        this.xdr_string(groupName);
        for (final SocketAddress socketAddress : this.metricsServers) {
            final DatagramPacket packet = new DatagramPacket(this.buffer, this.offset, socketAddress);
            this.datagramSocket.send(packet);
        }
        this.offset = 0;
        this.xdr_int(133);
        this.xdr_string(this.hostName);
        this.xdr_string(name);
        this.xdr_int(0);
        this.xdr_string("%s");
        this.xdr_string(value);
        for (final SocketAddress socketAddress : this.metricsServers) {
            final DatagramPacket packet = new DatagramPacket(this.buffer, this.offset, socketAddress);
            this.datagramSocket.send(packet);
        }
    }
    
    static {
        LOG = LogFactory.getLog("org.apache.hadoop.util.GangliaContext31");
    }
}
