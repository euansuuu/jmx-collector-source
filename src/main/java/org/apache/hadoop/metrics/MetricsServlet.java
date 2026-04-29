// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics;

import javax.servlet.ServletException;
import java.io.PrintWriter;
import org.mortbay.util.ajax.JSON;
import org.apache.hadoop.http.HttpServer2;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpServletRequest;
import java.io.IOException;
import org.apache.hadoop.metrics.spi.AbstractMetricsContext;
import java.util.Iterator;
import java.util.ArrayList;
import org.apache.hadoop.metrics.spi.OutputRecord;
import java.util.TreeMap;
import java.util.List;
import java.util.Map;
import java.util.Collection;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import javax.servlet.http.HttpServlet;

@InterfaceAudience.Private
@InterfaceStability.Evolving
public class MetricsServlet extends HttpServlet
{
    Map<String, Map<String, List<TagsMetricsPair>>> makeMap(final Collection<MetricsContext> contexts) throws IOException {
        final Map<String, Map<String, List<TagsMetricsPair>>> map = new TreeMap<String, Map<String, List<TagsMetricsPair>>>();
        for (final MetricsContext context : contexts) {
            final Map<String, List<TagsMetricsPair>> records = new TreeMap<String, List<TagsMetricsPair>>();
            map.put(context.getContextName(), records);
            for (final Map.Entry<String, Collection<OutputRecord>> r : context.getAllRecords().entrySet()) {
                final List<TagsMetricsPair> metricsAndTags = new ArrayList<TagsMetricsPair>();
                records.put(r.getKey(), metricsAndTags);
                for (final OutputRecord outputRecord : r.getValue()) {
                    final AbstractMetricsContext.TagMap tagMap = outputRecord.getTagsCopy();
                    final AbstractMetricsContext.MetricMap metricMap = outputRecord.getMetricsCopy();
                    metricsAndTags.add(new TagsMetricsPair(tagMap, metricMap));
                }
            }
        }
        return map;
    }
    
    public void doGet(final HttpServletRequest request, final HttpServletResponse response) throws ServletException, IOException {
        if (!HttpServer2.isInstrumentationAccessAllowed(this.getServletContext(), request, response)) {
            return;
        }
        final String format = request.getParameter("format");
        final Collection<MetricsContext> allContexts = ContextFactory.getFactory().getAllContexts();
        if ("json".equals(format)) {
            response.setContentType("application/json; charset=utf-8");
            final PrintWriter out = response.getWriter();
            try {
                out.print(new JSON().toJSON(this.makeMap(allContexts)));
            }
            finally {
                out.close();
            }
        }
        else {
            final PrintWriter out = response.getWriter();
            try {
                this.printMap(out, this.makeMap(allContexts));
            }
            finally {
                out.close();
            }
        }
    }
    
    void printMap(final PrintWriter out, final Map<String, Map<String, List<TagsMetricsPair>>> map) {
        for (final Map.Entry<String, Map<String, List<TagsMetricsPair>>> context : map.entrySet()) {
            out.print(context.getKey());
            out.print("\n");
            for (final Map.Entry<String, List<TagsMetricsPair>> record : context.getValue().entrySet()) {
                this.indent(out, 1);
                out.print(record.getKey());
                out.print("\n");
                for (final TagsMetricsPair pair : record.getValue()) {
                    this.indent(out, 2);
                    out.print("{");
                    boolean first = true;
                    for (final Map.Entry<String, Object> tagValue : pair.tagMap.entrySet()) {
                        if (first) {
                            first = false;
                        }
                        else {
                            out.print(",");
                        }
                        out.print(tagValue.getKey());
                        out.print("=");
                        out.print(tagValue.getValue().toString());
                    }
                    out.print("}:\n");
                    for (final Map.Entry<String, Number> metricValue : pair.metricMap.entrySet()) {
                        this.indent(out, 3);
                        out.print(metricValue.getKey());
                        out.print("=");
                        out.print(metricValue.getValue().toString());
                        out.print("\n");
                    }
                }
            }
        }
    }
    
    private void indent(final PrintWriter out, final int indent) {
        for (int i = 0; i < indent; ++i) {
            out.append("  ");
        }
    }
    
    static class TagsMetricsPair implements JSON.Convertible
    {
        final AbstractMetricsContext.TagMap tagMap;
        final AbstractMetricsContext.MetricMap metricMap;
        
        public TagsMetricsPair(final AbstractMetricsContext.TagMap tagMap, final AbstractMetricsContext.MetricMap metricMap) {
            this.tagMap = tagMap;
            this.metricMap = metricMap;
        }
        
        @Override
        public void fromJSON(final Map map) {
            throw new UnsupportedOperationException();
        }
        
        @Override
        public void toJSON(final JSON.Output out) {
            out.add(new Object[] { this.tagMap, this.metricMap });
        }
    }
}
