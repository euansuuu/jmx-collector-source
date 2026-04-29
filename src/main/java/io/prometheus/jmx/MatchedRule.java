// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.jmx;

import java.util.List;
import io.prometheus.client.Collector;

public class MatchedRule
{
    final String name;
    final String matchName;
    final Collector.Type type;
    final String help;
    final List<String> labelNames;
    final List<String> labelValues;
    final Double value;
    final double valueFactor;
    private static final MatchedRule _unmatched;
    
    private MatchedRule() {
        this.name = null;
        this.matchName = null;
        this.type = null;
        this.help = null;
        this.labelNames = null;
        this.labelValues = null;
        this.value = null;
        this.valueFactor = 1.0;
    }
    
    public MatchedRule(final String name, final String matchName, final Collector.Type type, final String help, final List<String> labelNames, final List<String> labelValues, final Double value, final double valueFactor) {
        this.name = name;
        this.matchName = matchName;
        this.type = type;
        this.help = help;
        this.labelNames = labelNames;
        this.labelValues = labelValues;
        this.value = value;
        this.valueFactor = valueFactor;
    }
    
    public static MatchedRule unmatched() {
        return MatchedRule._unmatched;
    }
    
    public boolean isUnmatched() {
        return this == MatchedRule._unmatched;
    }
    
    public boolean isMatched() {
        return !this.isUnmatched();
    }
    
    static {
        _unmatched = new MatchedRule();
    }
}
