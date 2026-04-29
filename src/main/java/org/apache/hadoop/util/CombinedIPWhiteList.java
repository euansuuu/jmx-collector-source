// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import org.apache.commons.logging.LogFactory;
import org.apache.commons.logging.Log;

public class CombinedIPWhiteList implements IPList
{
    public static final Log LOG;
    private static final String LOCALHOST_IP = "127.0.0.1";
    private final IPList[] networkLists;
    
    public CombinedIPWhiteList(final String fixedWhiteListFile, final String variableWhiteListFile, final long cacheExpiryInSeconds) {
        final IPList fixedNetworkList = new FileBasedIPList(fixedWhiteListFile);
        if (variableWhiteListFile != null) {
            final IPList variableNetworkList = new CacheableIPList(new FileBasedIPList(variableWhiteListFile), cacheExpiryInSeconds);
            this.networkLists = new IPList[] { fixedNetworkList, variableNetworkList };
        }
        else {
            this.networkLists = new IPList[] { fixedNetworkList };
        }
    }
    
    @Override
    public boolean isIn(final String ipAddress) {
        if (ipAddress == null) {
            throw new IllegalArgumentException("ipAddress is null");
        }
        if ("127.0.0.1".equals(ipAddress)) {
            return true;
        }
        for (final IPList networkList : this.networkLists) {
            if (networkList.isIn(ipAddress)) {
                return true;
            }
        }
        return false;
    }
    
    static {
        LOG = LogFactory.getLog(CombinedIPWhiteList.class);
    }
}
