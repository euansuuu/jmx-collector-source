// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client.exemplars;

import io.prometheus.client.exemplars.tracer.otel_agent.OpenTelemetryAgentSpanContextSupplier;
import io.prometheus.client.exemplars.tracer.otel.OpenTelemetrySpanContextSupplier;
import io.prometheus.client.exemplars.tracer.common.SpanContextSupplier;

class Tracer
{
    ExemplarSampler initExemplarSampler() {
        try {
            final Object spanContextSupplier = this.findSpanContextSupplier();
            if (spanContextSupplier != null) {
                return new DefaultExemplarSampler((SpanContextSupplier)spanContextSupplier);
            }
        }
        catch (final NoClassDefFoundError noClassDefFoundError) {}
        return null;
    }
    
    private Object findSpanContextSupplier() {
        try {
            if (OpenTelemetrySpanContextSupplier.isAvailable()) {
                return new OpenTelemetrySpanContextSupplier();
            }
        }
        catch (final NoClassDefFoundError noClassDefFoundError) {}
        catch (final UnsupportedClassVersionError unsupportedClassVersionError) {}
        try {
            if (OpenTelemetryAgentSpanContextSupplier.isAvailable()) {
                return new OpenTelemetryAgentSpanContextSupplier();
            }
        }
        catch (final NoClassDefFoundError noClassDefFoundError2) {}
        catch (final UnsupportedClassVersionError unsupportedClassVersionError2) {}
        return null;
    }
}
