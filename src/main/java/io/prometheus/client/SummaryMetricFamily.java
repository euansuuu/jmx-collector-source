// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

import java.util.Collection;
import java.util.Collections;
import java.util.ArrayList;
import java.util.List;

public class SummaryMetricFamily extends Collector.MetricFamilySamples
{
    private final List<String> labelNames;
    private final List<Double> quantiles;
    
    public SummaryMetricFamily(final String name, final String help, final double count, final double sum) {
        super(name, Collector.Type.SUMMARY, help, new ArrayList<Sample>());
        this.labelNames = Collections.emptyList();
        this.quantiles = Collections.emptyList();
        this.addMetric(Collections.emptyList(), count, sum);
    }
    
    public SummaryMetricFamily(final String name, final String help, final List<String> labelNames) {
        this(name, help, labelNames, Collections.emptyList());
    }
    
    public SummaryMetricFamily(final String name, final String help, final List<String> labelNames, final List<Double> quantiles) {
        super(name, Collector.Type.SUMMARY, help, new ArrayList<Sample>());
        this.labelNames = labelNames;
        this.quantiles = quantiles;
    }
    
    public SummaryMetricFamily addMetric(final List<String> labelValues, final double count, final double sum) {
        return this.addMetric(labelValues, count, sum, Collections.emptyList());
    }
    
    public SummaryMetricFamily addMetric(final List<String> labelValues, final double count, final double sum, final List<Double> quantiles) {
        if (labelValues.size() != this.labelNames.size()) {
            throw new IllegalArgumentException("Incorrect number of labels.");
        }
        if (this.quantiles.size() != quantiles.size()) {
            throw new IllegalArgumentException("Incorrect number of quantiles.");
        }
        this.samples.add(new Sample(this.name + "_count", this.labelNames, labelValues, count));
        this.samples.add(new Sample(this.name + "_sum", this.labelNames, labelValues, sum));
        final List<String> labelNamesWithQuantile = new ArrayList<String>(this.labelNames);
        labelNamesWithQuantile.add("quantile");
        for (int i = 0; i < quantiles.size(); ++i) {
            final List<String> labelValuesWithQuantile = new ArrayList<String>(labelValues);
            labelValuesWithQuantile.add(Collector.doubleToGoString(this.quantiles.get(i)));
            this.samples.add(new Sample(this.name, labelNamesWithQuantile, labelValuesWithQuantile, quantiles.get(i)));
        }
        return this;
    }
}
