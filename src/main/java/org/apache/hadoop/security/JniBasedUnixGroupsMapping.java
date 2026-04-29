// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security;

import org.apache.hadoop.util.NativeCodeLoader;
import org.apache.commons.logging.LogFactory;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Evolving
public class JniBasedUnixGroupsMapping implements GroupMappingServiceProvider
{
    private static final Log LOG;
    
    static native void anchorNative();
    
    static native String[] getGroupsForUser(final String p0);
    
    private static void logError(final int groupId, final String error) {
        JniBasedUnixGroupsMapping.LOG.error("error looking up the name of group " + groupId + ": " + error);
    }
    
    @Override
    public List<String> getGroups(final String user) throws IOException {
        String[] groups = new String[0];
        try {
            groups = getGroupsForUser(user);
        }
        catch (final Exception e) {
            if (JniBasedUnixGroupsMapping.LOG.isDebugEnabled()) {
                JniBasedUnixGroupsMapping.LOG.debug("Error getting groups for " + user, e);
            }
            else {
                JniBasedUnixGroupsMapping.LOG.info("Error getting groups for " + user + ": " + e.getMessage());
            }
        }
        return Arrays.asList(groups);
    }
    
    @Override
    public void cacheGroupsRefresh() throws IOException {
    }
    
    @Override
    public void cacheGroupsAdd(final List<String> groups) throws IOException {
    }
    
    static {
        LOG = LogFactory.getLog(JniBasedUnixGroupsMapping.class);
        if (!NativeCodeLoader.isNativeCodeLoaded()) {
            throw new RuntimeException("Bailing out since native library couldn't be loaded");
        }
        anchorNative();
        JniBasedUnixGroupsMapping.LOG.debug("Using JniBasedUnixGroupsMapping for Group resolution");
    }
}
