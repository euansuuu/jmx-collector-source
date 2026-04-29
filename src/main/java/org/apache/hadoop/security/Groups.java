// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security;

import org.apache.commons.logging.LogFactory;
import java.util.concurrent.ExecutionException;
import java.io.IOException;
import java.util.Iterator;
import java.util.Collection;
import org.apache.hadoop.HadoopIllegalArgumentException;
import org.apache.hadoop.util.StringUtils;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.cache.Cache;
import java.util.Collections;
import com.google.common.cache.CacheLoader;
import com.google.common.base.Ticker;
import java.util.concurrent.TimeUnit;
import com.google.common.cache.CacheBuilder;
import org.apache.hadoop.util.ReflectionUtils;
import java.util.HashMap;
import org.apache.hadoop.conf.Configuration;
import java.util.Set;
import org.apache.hadoop.util.Timer;
import java.util.Map;
import java.util.List;
import com.google.common.cache.LoadingCache;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Evolving
public class Groups
{
    private static final Log LOG;
    private final GroupMappingServiceProvider impl;
    private final LoadingCache<String, List<String>> cache;
    private final Map<String, List<String>> staticUserToGroupsMap;
    private final long cacheTimeout;
    private final long negativeCacheTimeout;
    private final long warningDeltaMs;
    private final Timer timer;
    private Set<String> negativeCache;
    private static Groups GROUPS;
    
    public Groups(final Configuration conf) {
        this(conf, new Timer());
    }
    
    public Groups(final Configuration conf, final Timer timer) {
        this.staticUserToGroupsMap = new HashMap<String, List<String>>();
        this.impl = ReflectionUtils.newInstance(conf.getClass("hadoop.security.group.mapping", ShellBasedUnixGroupsMapping.class, GroupMappingServiceProvider.class), conf);
        this.cacheTimeout = conf.getLong("hadoop.security.groups.cache.secs", 300L) * 1000L;
        this.negativeCacheTimeout = conf.getLong("hadoop.security.groups.negative-cache.secs", 30L) * 1000L;
        this.warningDeltaMs = conf.getLong("hadoop.security.groups.cache.warn.after.ms", 5000L);
        this.parseStaticMapping(conf);
        this.timer = timer;
        this.cache = CacheBuilder.newBuilder().refreshAfterWrite(this.cacheTimeout, TimeUnit.MILLISECONDS).ticker(new TimerToTickerAdapter(timer)).expireAfterWrite(10L * this.cacheTimeout, TimeUnit.MILLISECONDS).build((CacheLoader<? super String, List<String>>)new GroupCacheLoader());
        if (this.negativeCacheTimeout > 0L) {
            final Cache<String, Boolean> tempMap = CacheBuilder.newBuilder().expireAfterWrite(this.negativeCacheTimeout, TimeUnit.MILLISECONDS).ticker(new TimerToTickerAdapter(timer)).build();
            this.negativeCache = Collections.newSetFromMap(tempMap.asMap());
        }
        if (Groups.LOG.isDebugEnabled()) {
            Groups.LOG.debug("Group mapping impl=" + this.impl.getClass().getName() + "; cacheTimeout=" + this.cacheTimeout + "; warningDeltaMs=" + this.warningDeltaMs);
        }
    }
    
    @VisibleForTesting
    Set<String> getNegativeCache() {
        return this.negativeCache;
    }
    
    private void parseStaticMapping(final Configuration conf) {
        final String staticMapping = conf.get("hadoop.user.group.static.mapping.overrides", "dr.who=;");
        final Collection<String> mappings = StringUtils.getStringCollection(staticMapping, ";");
        for (final String users : mappings) {
            final Collection<String> userToGroups = StringUtils.getStringCollection(users, "=");
            if (userToGroups.size() < 1 || userToGroups.size() > 2) {
                throw new HadoopIllegalArgumentException("Configuration hadoop.user.group.static.mapping.overrides is invalid");
            }
            final String[] userToGroupsArray = userToGroups.toArray(new String[userToGroups.size()]);
            final String user = userToGroupsArray[0];
            List<String> groups = Collections.emptyList();
            if (userToGroupsArray.length == 2) {
                groups = (List)StringUtils.getStringCollection(userToGroupsArray[1]);
            }
            this.staticUserToGroupsMap.put(user, groups);
        }
    }
    
    private boolean isNegativeCacheEnabled() {
        return this.negativeCacheTimeout > 0L;
    }
    
    private IOException noGroupsForUser(final String user) {
        return new IOException("No groups found for user " + user);
    }
    
    public List<String> getGroups(final String user) throws IOException {
        final List<String> staticMapping = this.staticUserToGroupsMap.get(user);
        if (staticMapping != null) {
            return staticMapping;
        }
        if (this.isNegativeCacheEnabled() && this.negativeCache.contains(user)) {
            throw this.noGroupsForUser(user);
        }
        try {
            return this.cache.get(user);
        }
        catch (final ExecutionException e) {
            throw (IOException)e.getCause();
        }
    }
    
    public void refresh() {
        Groups.LOG.info("clearing userToGroupsMap cache");
        try {
            this.impl.cacheGroupsRefresh();
        }
        catch (final IOException e) {
            Groups.LOG.warn("Error refreshing groups cache", e);
        }
        this.cache.invalidateAll();
        if (this.isNegativeCacheEnabled()) {
            this.negativeCache.clear();
        }
    }
    
    public void cacheGroupsAdd(final List<String> groups) {
        try {
            this.impl.cacheGroupsAdd(groups);
        }
        catch (final IOException e) {
            Groups.LOG.warn("Error caching groups", e);
        }
    }
    
    public static Groups getUserToGroupsMappingService() {
        return getUserToGroupsMappingService(new Configuration());
    }
    
    public static synchronized Groups getUserToGroupsMappingService(final Configuration conf) {
        if (Groups.GROUPS == null) {
            if (Groups.LOG.isDebugEnabled()) {
                Groups.LOG.debug(" Creating new Groups object");
            }
            Groups.GROUPS = new Groups(conf);
        }
        return Groups.GROUPS;
    }
    
    @InterfaceAudience.Private
    public static synchronized Groups getUserToGroupsMappingServiceWithLoadedConfiguration(final Configuration conf) {
        return Groups.GROUPS = new Groups(conf);
    }
    
    static {
        LOG = LogFactory.getLog(Groups.class);
        Groups.GROUPS = null;
    }
    
    private static class TimerToTickerAdapter extends Ticker
    {
        private Timer timer;
        
        public TimerToTickerAdapter(final Timer timer) {
            this.timer = timer;
        }
        
        @Override
        public long read() {
            final long NANOSECONDS_PER_MS = 1000000L;
            return this.timer.monotonicNow() * 1000000L;
        }
    }
    
    private class GroupCacheLoader extends CacheLoader<String, List<String>>
    {
        @Override
        public List<String> load(final String user) throws Exception {
            final List<String> groups = this.fetchGroupList(user);
            if (groups.isEmpty()) {
                if (Groups.this.isNegativeCacheEnabled()) {
                    Groups.this.negativeCache.add(user);
                }
                throw Groups.this.noGroupsForUser(user);
            }
            return groups;
        }
        
        private List<String> fetchGroupList(final String user) throws IOException {
            final long startMs = Groups.this.timer.monotonicNow();
            final List<String> groupList = Groups.this.impl.getGroups(user);
            final long endMs = Groups.this.timer.monotonicNow();
            final long deltaMs = endMs - startMs;
            UserGroupInformation.metrics.addGetGroups(deltaMs);
            if (deltaMs > Groups.this.warningDeltaMs) {
                Groups.LOG.warn("Potential performance problem: getGroups(user=" + user + ") " + "took " + deltaMs + " milliseconds.");
            }
            return groupList;
        }
    }
}
