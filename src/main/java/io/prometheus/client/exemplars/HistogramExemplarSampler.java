// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client.exemplars;

public interface HistogramExemplarSampler
{
    Exemplar sample(final double p0, final double p1, final double p2, final Exemplar p3);
}
