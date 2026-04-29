// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.ganglia;

import java.util.HashMap;
import org.apache.commons.io.Charsets;
import java.net.DatagramPacket;
import java.util.Iterator;
import org.apache.hadoop.metrics.spi.OutputRecord;
import java.io.IOException;
import java.net.MulticastSocket;
import org.apache.hadoop.metrics.spi.Util;
import org.apache.hadoop.metrics.ContextFactory;
import org.apache.commons.logging.LogFactory;
import java.net.DatagramSocket;
import java.net.SocketAddress;
import java.util.List;
import java.util.Map;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.metrics.spi.AbstractMetricsContext;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class GangliaContext extends AbstractMetricsContext
{
    private static final String PERIOD_PROPERTY = "period";
    private static final String SERVERS_PROPERTY = "servers";
    private static final String UNITS_PROPERTY = "units";
    private static final String SLOPE_PROPERTY = "slope";
    private static final String TMAX_PROPERTY = "tmax";
    private static final String DMAX_PROPERTY = "dmax";
    private static final String MULTICAST_PROPERTY = "multicast";
    private static final String MULTICAST_TTL_PROPERTY = "multicast.ttl";
    private static final String DEFAULT_UNITS = "";
    private static final String DEFAULT_SLOPE = "both";
    private static final int DEFAULT_TMAX = 60;
    private static final int DEFAULT_DMAX = 0;
    private static final int DEFAULT_PORT = 8649;
    private static final int BUFFER_SIZE = 1500;
    private static final int DEFAULT_MULTICAST_TTL = 1;
    private final Log LOG;
    private static final Map<Class, String> typeTable;
    protected byte[] buffer;
    protected int offset;
    protected List<? extends SocketAddress> metricsServers;
    private Map<String, String> unitsTable;
    private Map<String, String> slopeTable;
    private Map<String, String> tmaxTable;
    private Map<String, String> dmaxTable;
    private boolean multicastEnabled;
    private int multicastTtl;
    protected DatagramSocket datagramSocket;
    
    @InterfaceAudience.Private
    public GangliaContext() {
        this.LOG = LogFactory.getLog(this.getClass());
        this.buffer = new byte[1500];
    }
    
    @InterfaceAudience.Private
    @Override
    public void init(final String contextName, final ContextFactory factory) {
        super.init(contextName, factory);
        this.parseAndSetPeriod("period");
        this.metricsServers = Util.parse(this.getAttribute("servers"), 8649);
        this.unitsTable = this.getAttributeTable("units");
        this.slopeTable = this.getAttributeTable("slope");
        this.tmaxTable = this.getAttributeTable("tmax");
        this.dmaxTable = this.getAttributeTable("dmax");
        this.multicastEnabled = Boolean.parseBoolean(this.getAttribute("multicast"));
        final String multicastTtlValue = this.getAttribute("multicast.ttl");
        if (this.multicastEnabled) {
            if (multicastTtlValue == null) {
                this.multicastTtl = 1;
            }
            else {
                this.multicastTtl = Integer.parseInt(multicastTtlValue);
            }
        }
        try {
            if (this.multicastEnabled) {
                this.LOG.info("Enabling multicast for Ganglia with TTL " + this.multicastTtl);
                this.datagramSocket = new MulticastSocket();
                ((MulticastSocket)this.datagramSocket).setTimeToLive(this.multicastTtl);
            }
            else {
                this.datagramSocket = new DatagramSocket();
            }
        }
        catch (final IOException e) {
            this.LOG.error(e);
        }
    }
    
    @Override
    public void close() {
        super.close();
        if (this.datagramSocket != null) {
            this.datagramSocket.close();
        }
    }
    
    @InterfaceAudience.Private
    public void emitRecord(final String contextName, final String recordName, final OutputRecord outRec) throws IOException {
        final StringBuilder sb = new StringBuilder();
        sb.append(contextName);
        sb.append('.');
        if (contextName.equals("jvm") && outRec.getTag("processName") != null) {
            sb.append(outRec.getTag("processName"));
            sb.append('.');
        }
        sb.append(recordName);
        sb.append('.');
        final int sbBaseLen = sb.length();
        for (final String metricName : outRec.getMetricNames()) {
            final Object metric = outRec.getMetric(metricName);
            final String type = GangliaContext.typeTable.get(metric.getClass());
            if (type != null) {
                sb.append(metricName);
                this.emitMetric(sb.toString(), type, metric.toString());
                sb.setLength(sbBaseLen);
            }
            else {
                this.LOG.warn("Unknown metrics type: " + metric.getClass());
            }
        }
    }
    
    protected void emitMetric(final String name, final String type, final String value) throws IOException {
        final String units = this.getUnits(name);
        final int slope = this.getSlope(name);
        final int tmax = this.getTmax(name);
        final int dmax = this.getDmax(name);
        this.xdr_int(this.offset = 0);
        this.xdr_string(type);
        this.xdr_string(name);
        this.xdr_string(value);
        this.xdr_string(units);
        this.xdr_int(slope);
        this.xdr_int(tmax);
        this.xdr_int(dmax);
        for (final SocketAddress socketAddress : this.metricsServers) {
            final DatagramPacket packet = new DatagramPacket(this.buffer, this.offset, socketAddress);
            this.datagramSocket.send(packet);
        }
    }
    
    protected String getUnits(final String metricName) {
        String result = this.unitsTable.get(metricName);
        if (result == null) {
            result = "";
        }
        return result;
    }
    
    protected int getSlope(final String metricName) {
        String slopeString = this.slopeTable.get(metricName);
        if (slopeString == null) {
            slopeString = "both";
        }
        return "zero".equals(slopeString) ? 0 : 3;
    }
    
    protected int getTmax(final String metricName) {
        if (this.tmaxTable == null) {
            return 60;
        }
        final String tmaxString = this.tmaxTable.get(metricName);
        if (tmaxString == null) {
            return 60;
        }
        return Integer.parseInt(tmaxString);
    }
    
    protected int getDmax(final String metricName) {
        final String dmaxString = this.dmaxTable.get(metricName);
        if (dmaxString == null) {
            return 0;
        }
        return Integer.parseInt(dmaxString);
    }
    
    protected void xdr_string(final String s) {
        final byte[] bytes = s.getBytes(Charsets.UTF_8);
        final int len = bytes.length;
        this.xdr_int(len);
        System.arraycopy(bytes, 0, this.buffer, this.offset, len);
        this.offset += len;
        this.pad();
    }
    
    private void pad() {
        final int newOffset = (this.offset + 3) / 4 * 4;
        while (this.offset < newOffset) {
            this.buffer[this.offset++] = 0;
        }
    }
    
    protected void xdr_int(final int i) {
        this.buffer[this.offset++] = (byte)(i >> 24 & 0xFF);
        this.buffer[this.offset++] = (byte)(i >> 16 & 0xFF);
        this.buffer[this.offset++] = (byte)(i >> 8 & 0xFF);
        this.buffer[this.offset++] = (byte)(i & 0xFF);
    }
    
    static {
        (typeTable = new HashMap<Class, String>(5)).put(String.class, "string");
        GangliaContext.typeTable.put(Byte.class, "int8");
        GangliaContext.typeTable.put(Short.class, "int16");
        GangliaContext.typeTable.put(Integer.class, "int32");
        GangliaContext.typeTable.put(Long.class, "float");
        GangliaContext.typeTable.put(Float.class, "float");
    }
}
