// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security;

import org.apache.commons.logging.LogFactory;
import java.util.StringTokenizer;
import java.util.LinkedList;
import org.apache.hadoop.util.Shell;
import java.io.IOException;
import java.util.List;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Evolving
public class ShellBasedUnixGroupsMapping implements GroupMappingServiceProvider
{
    private static final Log LOG;
    
    @Override
    public List<String> getGroups(final String user) throws IOException {
        return getUnixGroups(user);
    }
    
    @Override
    public void cacheGroupsRefresh() throws IOException {
    }
    
    @Override
    public void cacheGroupsAdd(final List<String> groups) throws IOException {
    }
    
    private static List<String> getUnixGroups(final String user) throws IOException {
        String result = "";
        try {
            result = Shell.execCommand(Shell.getGroupsForUserCommand(user));
        }
        catch (final Shell.ExitCodeException e) {
            ShellBasedUnixGroupsMapping.LOG.warn("got exception trying to get groups for user " + user + ": " + e.getMessage());
            return new LinkedList<String>();
        }
        final StringTokenizer tokenizer = new StringTokenizer(result, Shell.TOKEN_SEPARATOR_REGEX);
        final List<String> groups = new LinkedList<String>();
        while (tokenizer.hasMoreTokens()) {
            groups.add(tokenizer.nextToken());
        }
        if (!Shell.WINDOWS) {
            for (int i = 1; i < groups.size(); ++i) {
                if (groups.get(i).equals(groups.get(0))) {
                    groups.remove(i);
                    break;
                }
            }
        }
        return groups;
    }
    
    static {
        LOG = LogFactory.getLog(ShellBasedUnixGroupsMapping.class);
    }
}
