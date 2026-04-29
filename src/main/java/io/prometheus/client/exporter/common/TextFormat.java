// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client.exporter.common;

import java.util.Iterator;
import java.util.Map;
import java.util.Collections;
import java.util.List;
import java.util.ArrayList;
import java.util.TreeMap;
import java.io.IOException;
import io.prometheus.client.Collector;
import java.util.Enumeration;
import java.io.Writer;

public class TextFormat
{
    public static final String CONTENT_TYPE_004 = "text/plain; version=0.0.4; charset=utf-8";
    public static final String CONTENT_TYPE_OPENMETRICS_100 = "application/openmetrics-text; version=1.0.0; charset=utf-8";
    
    public static String chooseContentType(final String acceptHeader) {
        if (acceptHeader == null) {
            return "text/plain; version=0.0.4; charset=utf-8";
        }
        for (final String accepts : acceptHeader.split(",")) {
            if ("application/openmetrics-text".equals(accepts.split(";")[0].trim())) {
                return "application/openmetrics-text; version=1.0.0; charset=utf-8";
            }
        }
        return "text/plain; version=0.0.4; charset=utf-8";
    }
    
    public static void writeFormat(final String contentType, final Writer writer, final Enumeration<Collector.MetricFamilySamples> mfs) throws IOException {
        if ("text/plain; version=0.0.4; charset=utf-8".equals(contentType)) {
            write004(writer, mfs);
            return;
        }
        if ("application/openmetrics-text; version=1.0.0; charset=utf-8".equals(contentType)) {
            writeOpenMetrics100(writer, mfs);
            return;
        }
        throw new IllegalArgumentException("Unknown contentType " + contentType);
    }
    
    public static void write004(final Writer writer, final Enumeration<Collector.MetricFamilySamples> mfs) throws IOException {
        final Map<String, Collector.MetricFamilySamples> omFamilies = new TreeMap<String, Collector.MetricFamilySamples>();
        while (mfs.hasMoreElements()) {
            final Collector.MetricFamilySamples metricFamilySamples = mfs.nextElement();
            final String name = metricFamilySamples.name;
            writer.write("# HELP ");
            writer.write(name);
            if (metricFamilySamples.type == Collector.Type.COUNTER) {
                writer.write("_total");
            }
            if (metricFamilySamples.type == Collector.Type.INFO) {
                writer.write("_info");
            }
            writer.write(32);
            writeEscapedHelp(writer, metricFamilySamples.help);
            writer.write(10);
            writer.write("# TYPE ");
            writer.write(name);
            if (metricFamilySamples.type == Collector.Type.COUNTER) {
                writer.write("_total");
            }
            if (metricFamilySamples.type == Collector.Type.INFO) {
                writer.write("_info");
            }
            writer.write(32);
            writer.write(typeString(metricFamilySamples.type));
            writer.write(10);
            final String createdName = name + "_created";
            final String gcountName = name + "_gcount";
            final String gsumName = name + "_gsum";
            for (final Collector.MetricFamilySamples.Sample sample : metricFamilySamples.samples) {
                if (sample.name.equals(createdName) || sample.name.equals(gcountName) || sample.name.equals(gsumName)) {
                    Collector.MetricFamilySamples omFamily = omFamilies.get(sample.name);
                    if (omFamily == null) {
                        omFamily = new Collector.MetricFamilySamples(sample.name, Collector.Type.GAUGE, metricFamilySamples.help, new ArrayList<Collector.MetricFamilySamples.Sample>());
                        omFamilies.put(sample.name, omFamily);
                    }
                    omFamily.samples.add(sample);
                }
                else {
                    writer.write(sample.name);
                    if (sample.labelNames.size() > 0) {
                        writer.write(123);
                        for (int i = 0; i < sample.labelNames.size(); ++i) {
                            writer.write(sample.labelNames.get(i));
                            writer.write("=\"");
                            writeEscapedLabelValue(writer, sample.labelValues.get(i));
                            writer.write("\",");
                        }
                        writer.write(125);
                    }
                    writer.write(32);
                    writer.write(Collector.doubleToGoString(sample.value));
                    if (sample.timestampMs != null) {
                        writer.write(32);
                        writer.write(sample.timestampMs.toString());
                    }
                    writer.write(10);
                }
            }
        }
        if (!omFamilies.isEmpty()) {
            write004(writer, Collections.enumeration(omFamilies.values()));
        }
    }
    
    private static void writeEscapedHelp(final Writer writer, final String s) throws IOException {
        for (int i = 0; i < s.length(); ++i) {
            final char c = s.charAt(i);
            switch (c) {
                case '\\': {
                    writer.append((CharSequence)"\\\\");
                    break;
                }
                case '\n': {
                    writer.append((CharSequence)"\\n");
                    break;
                }
                default: {
                    writer.append(c);
                    break;
                }
            }
        }
    }
    
    private static void writeEscapedLabelValue(final Writer writer, final String s) throws IOException {
        for (int i = 0; i < s.length(); ++i) {
            final char c = s.charAt(i);
            switch (c) {
                case '\\': {
                    writer.append((CharSequence)"\\\\");
                    break;
                }
                case '\"': {
                    writer.append((CharSequence)"\\\"");
                    break;
                }
                case '\n': {
                    writer.append((CharSequence)"\\n");
                    break;
                }
                default: {
                    writer.append(c);
                    break;
                }
            }
        }
    }
    
    private static String typeString(final Collector.Type t) {
        switch (t) {
            case GAUGE: {
                return "gauge";
            }
            case COUNTER: {
                return "counter";
            }
            case SUMMARY: {
                return "summary";
            }
            case HISTOGRAM: {
                return "histogram";
            }
            case GAUGE_HISTOGRAM: {
                return "histogram";
            }
            case STATE_SET: {
                return "gauge";
            }
            case INFO: {
                return "gauge";
            }
            default: {
                return "untyped";
            }
        }
    }
    
    public static void writeOpenMetrics100(final Writer writer, final Enumeration<Collector.MetricFamilySamples> mfs) throws IOException {
        while (mfs.hasMoreElements()) {
            final Collector.MetricFamilySamples metricFamilySamples = mfs.nextElement();
            final String name = metricFamilySamples.name;
            writer.write("# TYPE ");
            writer.write(name);
            writer.write(32);
            writer.write(omTypeString(metricFamilySamples.type));
            writer.write(10);
            if (!metricFamilySamples.unit.isEmpty()) {
                writer.write("# UNIT ");
                writer.write(name);
                writer.write(32);
                writer.write(metricFamilySamples.unit);
                writer.write(10);
            }
            writer.write("# HELP ");
            writer.write(name);
            writer.write(32);
            writeEscapedLabelValue(writer, metricFamilySamples.help);
            writer.write(10);
            for (final Collector.MetricFamilySamples.Sample sample : metricFamilySamples.samples) {
                writer.write(sample.name);
                if (sample.labelNames.size() > 0) {
                    writer.write(123);
                    for (int i = 0; i < sample.labelNames.size(); ++i) {
                        if (i > 0) {
                            writer.write(",");
                        }
                        writer.write(sample.labelNames.get(i));
                        writer.write("=\"");
                        writeEscapedLabelValue(writer, sample.labelValues.get(i));
                        writer.write("\"");
                    }
                    writer.write(125);
                }
                writer.write(32);
                writer.write(Collector.doubleToGoString(sample.value));
                if (sample.timestampMs != null) {
                    writer.write(32);
                    omWriteTimestamp(writer, sample.timestampMs);
                }
                if (sample.exemplar != null) {
                    writer.write(" # {");
                    for (int i = 0; i < sample.exemplar.getNumberOfLabels(); ++i) {
                        if (i > 0) {
                            writer.write(",");
                        }
                        writer.write(sample.exemplar.getLabelName(i));
                        writer.write("=\"");
                        writeEscapedLabelValue(writer, sample.exemplar.getLabelValue(i));
                        writer.write("\"");
                    }
                    writer.write("} ");
                    writer.write(Collector.doubleToGoString(sample.exemplar.getValue()));
                    if (sample.exemplar.getTimestampMs() != null) {
                        writer.write(32);
                        omWriteTimestamp(writer, sample.exemplar.getTimestampMs());
                    }
                }
                writer.write(10);
            }
        }
        writer.write("# EOF\n");
    }
    
    static void omWriteTimestamp(final Writer writer, final long timestampMs) throws IOException {
        writer.write(Long.toString(timestampMs / 1000L));
        writer.write(".");
        final long ms = timestampMs % 1000L;
        if (ms < 100L) {
            writer.write("0");
        }
        if (ms < 10L) {
            writer.write("0");
        }
        writer.write(Long.toString(timestampMs % 1000L));
    }
    
    private static String omTypeString(final Collector.Type t) {
        switch (t) {
            case GAUGE: {
                return "gauge";
            }
            case COUNTER: {
                return "counter";
            }
            case SUMMARY: {
                return "summary";
            }
            case HISTOGRAM: {
                return "histogram";
            }
            case GAUGE_HISTOGRAM: {
                return "gauge_histogram";
            }
            case STATE_SET: {
                return "stateset";
            }
            case INFO: {
                return "info";
            }
            default: {
                return "unknown";
            }
        }
    }
}
