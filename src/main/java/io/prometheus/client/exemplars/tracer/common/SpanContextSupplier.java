// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client.exemplars.tracer.common;

public interface SpanContextSupplier
{
    String getTraceId();
    
    String getSpanId();
}
