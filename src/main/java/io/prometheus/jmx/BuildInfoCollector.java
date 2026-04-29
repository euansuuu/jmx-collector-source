// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.jmx;

import io.prometheus.client.GaugeMetricFamily;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import io.prometheus.client.Collector;

public class BuildInfoCollector extends Collector
{
    @Override
    public List<MetricFamilySamples> collect() {
        final List<MetricFamilySamples> mfs = new ArrayList<MetricFamilySamples>();
        final GaugeMetricFamily artifactInfo = new GaugeMetricFamily("jmx_exporter_build_info", "A metric with a constant '1' value labeled with the version of the JMX exporter.", Arrays.asList("version", "name"));
        final Package pkg = this.getClass().getPackage();
        final String version = pkg.getImplementationVersion();
        final String name = pkg.getImplementationTitle();
        artifactInfo.addMetric(Arrays.asList((version != null) ? version : "unknown", (name != null) ? name : "unknown"), 1.0);
        mfs.add(artifactInfo);
        return mfs;
    }
}
