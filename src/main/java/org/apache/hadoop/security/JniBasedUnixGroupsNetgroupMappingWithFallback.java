// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security;

import org.apache.commons.logging.LogFactory;
import java.io.IOException;
import java.util.List;
import org.apache.hadoop.util.NativeCodeLoader;
import org.apache.commons.logging.Log;

public class JniBasedUnixGroupsNetgroupMappingWithFallback implements GroupMappingServiceProvider
{
    private static final Log LOG;
    private GroupMappingServiceProvider impl;
    
    public JniBasedUnixGroupsNetgroupMappingWithFallback() {
        if (NativeCodeLoader.isNativeCodeLoaded()) {
            this.impl = new JniBasedUnixGroupsNetgroupMapping();
        }
        else {
            JniBasedUnixGroupsNetgroupMappingWithFallback.LOG.info("Falling back to shell based");
            this.impl = new ShellBasedUnixGroupsNetgroupMapping();
        }
        if (JniBasedUnixGroupsNetgroupMappingWithFallback.LOG.isDebugEnabled()) {
            JniBasedUnixGroupsNetgroupMappingWithFallback.LOG.debug("Group mapping impl=" + this.impl.getClass().getName());
        }
    }
    
    @Override
    public List<String> getGroups(final String user) throws IOException {
        return this.impl.getGroups(user);
    }
    
    @Override
    public void cacheGroupsRefresh() throws IOException {
        this.impl.cacheGroupsRefresh();
    }
    
    @Override
    public void cacheGroupsAdd(final List<String> groups) throws IOException {
        this.impl.cacheGroupsAdd(groups);
    }
    
    static {
        LOG = LogFactory.getLog(JniBasedUnixGroupsNetgroupMappingWithFallback.class);
    }
}
