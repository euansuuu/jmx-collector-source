// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

import io.prometheus.client.exemplars.Exemplar;
import java.util.Iterator;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public abstract class Collector
{
    public static final double NANOSECONDS_PER_SECOND = 1.0E9;
    public static final double MILLISECONDS_PER_SECOND = 1000.0;
    private static final Pattern METRIC_NAME_RE;
    private static final Pattern METRIC_LABEL_NAME_RE;
    private static final Pattern RESERVED_METRIC_LABEL_NAME_RE;
    private static final Pattern SANITIZE_PREFIX_PATTERN;
    private static final Pattern SANITIZE_BODY_PATTERN;
    
    public abstract List<MetricFamilySamples> collect();
    
    public <T extends Collector> T register() {
        return this.register(CollectorRegistry.defaultRegistry);
    }
    
    public <T extends Collector> T register(final CollectorRegistry registry) {
        registry.register(this);
        return (T)this;
    }
    
    protected static void checkMetricName(final String name) {
        if (!Collector.METRIC_NAME_RE.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid metric name: " + name);
        }
    }
    
    public static String sanitizeMetricName(final String metricName) {
        return Collector.SANITIZE_BODY_PATTERN.matcher(Collector.SANITIZE_PREFIX_PATTERN.matcher(metricName).replaceFirst("_")).replaceAll("_");
    }
    
    protected static void checkMetricLabelName(final String name) {
        if (!Collector.METRIC_LABEL_NAME_RE.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid metric label name: " + name);
        }
        if (Collector.RESERVED_METRIC_LABEL_NAME_RE.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid metric label name, reserved for internal use: " + name);
        }
    }
    
    public static String doubleToGoString(final double d) {
        if (d == Double.POSITIVE_INFINITY) {
            return "+Inf";
        }
        if (d == Double.NEGATIVE_INFINITY) {
            return "-Inf";
        }
        return Double.toString(d);
    }
    
    static {
        METRIC_NAME_RE = Pattern.compile("[a-zA-Z_:][a-zA-Z0-9_:]*");
        METRIC_LABEL_NAME_RE = Pattern.compile("[a-zA-Z_][a-zA-Z0-9_]*");
        RESERVED_METRIC_LABEL_NAME_RE = Pattern.compile("__.*");
        SANITIZE_PREFIX_PATTERN = Pattern.compile("^[^a-zA-Z_:]");
        SANITIZE_BODY_PATTERN = Pattern.compile("[^a-zA-Z0-9_:]");
    }
    
    public enum Type
    {
        UNKNOWN, 
        COUNTER, 
        GAUGE, 
        STATE_SET, 
        INFO, 
        HISTOGRAM, 
        GAUGE_HISTOGRAM, 
        SUMMARY;
    }
    
    public static class MetricFamilySamples
    {
        public final String name;
        public final String unit;
        public final Type type;
        public final String help;
        public final List<Sample> samples;
        
        public MetricFamilySamples(String name, final String unit, final Type type, final String help, final List<Sample> samples) {
            if (!unit.isEmpty() && !name.endsWith("_" + unit)) {
                throw new IllegalArgumentException("Metric's unit is not the suffix of the metric name: " + name);
            }
            if ((type == Type.INFO || type == Type.STATE_SET) && !unit.isEmpty()) {
                throw new IllegalArgumentException("Metric is of a type that cannot have a unit: " + name);
            }
            List<Sample> mungedSamples = samples;
            if (type == Type.COUNTER) {
                if (name.endsWith("_total")) {
                    name = name.substring(0, name.length() - 6);
                }
                final String withTotal = name + "_total";
                mungedSamples = new ArrayList<Sample>(samples.size());
                for (final Sample s : samples) {
                    String n = s.name;
                    if (name.equals(n)) {
                        n = withTotal;
                    }
                    mungedSamples.add(new Sample(n, s.labelNames, s.labelValues, s.value, s.exemplar, s.timestampMs));
                }
            }
            this.name = name;
            this.unit = unit;
            this.type = type;
            this.help = help;
            this.samples = mungedSamples;
        }
        
        public MetricFamilySamples(final String name, final Type type, final String help, final List<Sample> samples) {
            this(name, "", type, help, samples);
        }
        
        @Override
        public boolean equals(final Object obj) {
            if (!(obj instanceof MetricFamilySamples)) {
                return false;
            }
            final MetricFamilySamples other = (MetricFamilySamples)obj;
            return other.name.equals(this.name) && other.unit.equals(this.unit) && other.type.equals(this.type) && other.help.equals(this.help) && other.samples.equals(this.samples);
        }
        
        @Override
        public int hashCode() {
            int hash = 1;
            hash = 37 * hash + this.name.hashCode();
            hash = 37 * hash + this.unit.hashCode();
            hash = 37 * hash + this.type.hashCode();
            hash = 37 * hash + this.help.hashCode();
            hash = 37 * hash + this.samples.hashCode();
            return hash;
        }
        
        @Override
        public String toString() {
            return "Name: " + this.name + " Unit:" + this.unit + " Type: " + this.type + " Help: " + this.help + " Samples: " + this.samples;
        }
        
        public static class Sample
        {
            public final String name;
            public final List<String> labelNames;
            public final List<String> labelValues;
            public final double value;
            public final Exemplar exemplar;
            public final Long timestampMs;
            
            public Sample(final String name, final List<String> labelNames, final List<String> labelValues, final double value, final Exemplar exemplar, final Long timestampMs) {
                this.name = name;
                this.labelNames = labelNames;
                this.labelValues = labelValues;
                this.value = value;
                this.exemplar = exemplar;
                this.timestampMs = timestampMs;
            }
            
            public Sample(final String name, final List<String> labelNames, final List<String> labelValues, final double value, final Long timestampMs) {
                this(name, labelNames, labelValues, value, null, timestampMs);
            }
            
            public Sample(final String name, final List<String> labelNames, final List<String> labelValues, final double value, final Exemplar exemplar) {
                this(name, labelNames, labelValues, value, exemplar, null);
            }
            
            public Sample(final String name, final List<String> labelNames, final List<String> labelValues, final double value) {
                this(name, labelNames, labelValues, value, null, null);
            }
            
            @Override
            public boolean equals(final Object obj) {
                if (!(obj instanceof Sample)) {
                    return false;
                }
                final Sample other = (Sample)obj;
                return other.name.equals(this.name) && other.labelNames.equals(this.labelNames) && other.labelValues.equals(this.labelValues) && other.value == this.value && ((this.exemplar == null && other.exemplar == null) || (other.exemplar != null && other.exemplar.equals(this.exemplar))) && ((this.timestampMs == null && other.timestampMs == null) || (other.timestampMs != null && other.timestampMs.equals(this.timestampMs)));
            }
            
            @Override
            public int hashCode() {
                int hash = 1;
                hash = 37 * hash + this.name.hashCode();
                hash = 37 * hash + this.labelNames.hashCode();
                hash = 37 * hash + this.labelValues.hashCode();
                final long d = Double.doubleToLongBits(this.value);
                hash = 37 * hash + (int)(d ^ d >>> 32);
                if (this.timestampMs != null) {
                    hash = 37 * hash + this.timestampMs.hashCode();
                }
                if (this.exemplar != null) {
                    hash = 37 * this.exemplar.hashCode();
                }
                return hash;
            }
            
            @Override
            public String toString() {
                return "Name: " + this.name + " LabelNames: " + this.labelNames + " labelValues: " + this.labelValues + " Value: " + this.value + " TimestampMs: " + this.timestampMs;
            }
        }
    }
    
    public interface Describable
    {
        List<MetricFamilySamples> describe();
    }
}
