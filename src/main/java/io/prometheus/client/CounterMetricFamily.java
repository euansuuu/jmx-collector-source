// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

import java.util.Collections;
import java.util.ArrayList;
import java.util.List;

public class CounterMetricFamily extends Collector.MetricFamilySamples
{
    private final List<String> labelNames;
    
    public CounterMetricFamily(final String name, final String help, final double value) {
        super(name, Collector.Type.COUNTER, help, new ArrayList<Sample>());
        this.labelNames = Collections.emptyList();
        this.samples.add(new Sample(this.name + "_total", this.labelNames, Collections.emptyList(), value));
    }
    
    public CounterMetricFamily(final String name, final String help, final List<String> labelNames) {
        super(name, Collector.Type.COUNTER, help, new ArrayList<Sample>());
        this.labelNames = labelNames;
    }
    
    public CounterMetricFamily addMetric(final List<String> labelValues, final double value) {
        if (labelValues.size() != this.labelNames.size()) {
            throw new IllegalArgumentException("Incorrect number of labels.");
        }
        this.samples.add(new Sample(this.name + "_total", this.labelNames, labelValues, value));
        return this;
    }
}
