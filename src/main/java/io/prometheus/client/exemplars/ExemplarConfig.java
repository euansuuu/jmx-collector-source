// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client.exemplars;

public class ExemplarConfig
{
    private static volatile boolean enabled;
    private static volatile HistogramExemplarSampler histogramExemplarSampler;
    private static volatile CounterExemplarSampler counterExemplarSampler;
    
    public static void setCounterExemplarSampler(final CounterExemplarSampler counterExemplarSampler) {
        ExemplarConfig.counterExemplarSampler = counterExemplarSampler;
    }
    
    public static void setHistogramExemplarSampler(final HistogramExemplarSampler histogramExemplarSampler) {
        ExemplarConfig.histogramExemplarSampler = histogramExemplarSampler;
    }
    
    public static void disableExemplars() {
        ExemplarConfig.enabled = false;
    }
    
    public static void enableExemplars() {
        ExemplarConfig.enabled = true;
    }
    
    public static CounterExemplarSampler getCounterExemplarSampler() {
        return ExemplarConfig.counterExemplarSampler;
    }
    
    public static HistogramExemplarSampler getHistogramExemplarSampler() {
        return ExemplarConfig.histogramExemplarSampler;
    }
    
    public static boolean isExemplarsEnabled() {
        return ExemplarConfig.enabled;
    }
    
    static {
        ExemplarConfig.enabled = true;
        final ExemplarSampler defaultExemplarSampler = (ExemplarSampler)(ExemplarConfig.histogramExemplarSampler = (HistogramExemplarSampler)(ExemplarConfig.counterExemplarSampler = new Tracer().initExemplarSampler()));
    }
}
