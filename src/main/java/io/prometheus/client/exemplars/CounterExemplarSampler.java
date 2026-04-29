// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client.exemplars;

public interface CounterExemplarSampler
{
    Exemplar sample(final double p0, final Exemplar p1);
}
