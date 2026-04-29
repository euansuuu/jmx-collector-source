// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client.exemplars;

import io.prometheus.client.exemplars.tracer.common.SpanContextSupplier;

public class DefaultExemplarSampler implements ExemplarSampler
{
    private static final String SPAN_ID = "span_id";
    private static final String TRACE_ID = "trace_id";
    private final SpanContextSupplier spanContextSupplier;
    private final long minRetentionIntervalMs = 7109L;
    private final Clock clock;
    
    public DefaultExemplarSampler(final SpanContextSupplier spanContextSupplier) {
        this.spanContextSupplier = spanContextSupplier;
        this.clock = new SystemClock();
    }
    
    DefaultExemplarSampler(final SpanContextSupplier spanContextSupplier, final Clock clock) {
        this.spanContextSupplier = spanContextSupplier;
        this.clock = clock;
    }
    
    @Override
    public Exemplar sample(final double increment, final Exemplar previous) {
        return this.doSample(increment, previous);
    }
    
    @Override
    public Exemplar sample(final double value, final double bucketFrom, final double bucketTo, final Exemplar previous) {
        return this.doSample(value, previous);
    }
    
    private Exemplar doSample(final double value, final Exemplar previous) {
        final long timestampMs = this.clock.currentTimeMillis();
        if (previous == null || previous.getTimestampMs() == null || timestampMs - previous.getTimestampMs() > 7109L) {
            final String spanId = this.spanContextSupplier.getSpanId();
            final String traceId = this.spanContextSupplier.getTraceId();
            if (traceId != null && spanId != null) {
                return new Exemplar(value, timestampMs, new String[] { "span_id", spanId, "trace_id", traceId });
            }
        }
        return null;
    }
    
    static class SystemClock implements Clock
    {
        @Override
        public long currentTimeMillis() {
            return System.currentTimeMillis();
        }
    }
    
    interface Clock
    {
        long currentTimeMillis();
    }
}
