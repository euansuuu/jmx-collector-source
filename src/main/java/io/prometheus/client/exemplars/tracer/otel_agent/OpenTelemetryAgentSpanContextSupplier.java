// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client.exemplars.tracer.otel_agent;

import io.opentelemetry.javaagent.shaded.io.opentelemetry.api.trace.SpanId;
import io.opentelemetry.javaagent.shaded.io.opentelemetry.api.trace.TraceId;
import io.opentelemetry.javaagent.shaded.io.opentelemetry.api.trace.Span;
import io.prometheus.client.exemplars.tracer.common.SpanContextSupplier;

public class OpenTelemetryAgentSpanContextSupplier implements SpanContextSupplier
{
    public static boolean isAvailable() {
        try {
            if ("inactive".equalsIgnoreCase(System.getProperties().getProperty("io.prometheus.otelExemplars"))) {
                return false;
            }
            final OpenTelemetryAgentSpanContextSupplier test = new OpenTelemetryAgentSpanContextSupplier();
            test.getSpanId();
            test.getTraceId();
            return true;
        }
        catch (final LinkageError ignored) {
            return false;
        }
    }
    
    @Override
    public String getTraceId() {
        final String traceId = Span.current().getSpanContext().getTraceId();
        return TraceId.isValid((CharSequence)traceId) ? traceId : null;
    }
    
    @Override
    public String getSpanId() {
        final String spanId = Span.current().getSpanContext().getSpanId();
        return SpanId.isValid((CharSequence)spanId) ? spanId : null;
    }
}
