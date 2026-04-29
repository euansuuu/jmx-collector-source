// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.jmx;

import java.util.HashSet;
import java.util.Set;
import java.util.Iterator;
import java.util.concurrent.ConcurrentHashMap;
import java.util.HashMap;
import java.util.Collection;
import java.util.Map;

public class MatchedRulesCache
{
    private final Map<JmxCollector.Rule, Map<String, MatchedRule>> cachedRules;
    
    public MatchedRulesCache(final Collection<JmxCollector.Rule> rules) {
        this.cachedRules = new HashMap<JmxCollector.Rule, Map<String, MatchedRule>>(rules.size());
        for (final JmxCollector.Rule rule : rules) {
            this.cachedRules.put(rule, new ConcurrentHashMap<String, MatchedRule>());
        }
    }
    
    public void put(final JmxCollector.Rule rule, final String cacheKey, final MatchedRule matchedRule) {
        final Map<String, MatchedRule> cachedRulesForRule = this.cachedRules.get(rule);
        cachedRulesForRule.put(cacheKey, matchedRule);
    }
    
    public MatchedRule get(final JmxCollector.Rule rule, final String cacheKey) {
        return (MatchedRule)this.cachedRules.get(rule).get(cacheKey);
    }
    
    public void evictStaleEntries(final StalenessTracker stalenessTracker) {
        for (final Map.Entry<JmxCollector.Rule, Map<String, MatchedRule>> entry : this.cachedRules.entrySet()) {
            final JmxCollector.Rule rule = entry.getKey();
            final Map<String, MatchedRule> cachedRulesForRule = entry.getValue();
            for (final String cacheKey : cachedRulesForRule.keySet()) {
                if (!stalenessTracker.contains(rule, cacheKey)) {
                    cachedRulesForRule.remove(cacheKey);
                }
            }
        }
    }
    
    public static class StalenessTracker
    {
        private final Map<JmxCollector.Rule, Set<String>> lastCachedEntries;
        
        public StalenessTracker() {
            this.lastCachedEntries = new HashMap<JmxCollector.Rule, Set<String>>();
        }
        
        public void add(final JmxCollector.Rule rule, final String cacheKey) {
            Set<String> lastCachedEntriesForRule = this.lastCachedEntries.get(rule);
            if (lastCachedEntriesForRule == null) {
                lastCachedEntriesForRule = new HashSet<String>();
                this.lastCachedEntries.put(rule, lastCachedEntriesForRule);
            }
            lastCachedEntriesForRule.add(cacheKey);
        }
        
        public boolean contains(final JmxCollector.Rule rule, final String cacheKey) {
            final Set<String> lastCachedEntriesForRule = this.lastCachedEntries.get(rule);
            return lastCachedEntriesForRule != null && lastCachedEntriesForRule.contains(cacheKey);
        }
        
        public long cachedCount() {
            long count = 0L;
            for (final Set<String> cacheKeys : this.lastCachedEntries.values()) {
                count += cacheKeys.size();
            }
            return count;
        }
    }
}
