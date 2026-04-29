// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics.spi;

import org.apache.hadoop.net.NetUtils;
import java.util.ArrayList;
import java.net.InetSocketAddress;
import java.util.List;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class Util
{
    private Util() {
    }
    
    public static List<InetSocketAddress> parse(final String specs, final int defaultPort) {
        final List<InetSocketAddress> result = new ArrayList<InetSocketAddress>(1);
        if (specs == null) {
            result.add(new InetSocketAddress("localhost", defaultPort));
        }
        else {
            final String[] split;
            final String[] specStrings = split = specs.split("[ ,]+");
            for (final String specString : split) {
                result.add(NetUtils.createSocketAddr(specString, defaultPort));
            }
        }
        return result;
    }
}
