// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.client;

import java.util.concurrent.TimeUnit;

class TimeWindowQuantiles
{
    private final CKMSQuantiles.Quantile[] quantiles;
    private final CKMSQuantiles[] ringBuffer;
    private int currentBucket;
    private long lastRotateTimestampMillis;
    private final long durationBetweenRotatesMillis;
    
    public TimeWindowQuantiles(final CKMSQuantiles.Quantile[] quantiles, final long maxAgeSeconds, final int ageBuckets) {
        this.quantiles = quantiles;
        this.ringBuffer = new CKMSQuantiles[ageBuckets];
        for (int i = 0; i < ageBuckets; ++i) {
            this.ringBuffer[i] = new CKMSQuantiles(quantiles);
        }
        this.currentBucket = 0;
        this.lastRotateTimestampMillis = System.currentTimeMillis();
        this.durationBetweenRotatesMillis = TimeUnit.SECONDS.toMillis(maxAgeSeconds) / ageBuckets;
    }
    
    public synchronized double get(final double q) {
        final CKMSQuantiles currentBucket = this.rotate();
        return currentBucket.get(q);
    }
    
    public synchronized void insert(final double value) {
        this.rotate();
        for (final CKMSQuantiles ckmsQuantiles : this.ringBuffer) {
            ckmsQuantiles.insert(value);
        }
    }
    
    private CKMSQuantiles rotate() {
        for (long timeSinceLastRotateMillis = System.currentTimeMillis() - this.lastRotateTimestampMillis; timeSinceLastRotateMillis > this.durationBetweenRotatesMillis; timeSinceLastRotateMillis -= this.durationBetweenRotatesMillis, this.lastRotateTimestampMillis += this.durationBetweenRotatesMillis) {
            this.ringBuffer[this.currentBucket] = new CKMSQuantiles(this.quantiles);
            if (++this.currentBucket >= this.ringBuffer.length) {
                this.currentBucket = 0;
            }
        }
        return this.ringBuffer[this.currentBucket];
    }
}
