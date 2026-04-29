// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import org.apache.hadoop.util.StringUtils;
import java.io.DataInput;
import java.io.IOException;
import java.io.DataOutput;
import java.util.Iterator;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.io.Writable;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class ContentSummary implements Writable
{
    private long length;
    private long fileCount;
    private long directoryCount;
    private long quota;
    private long spaceConsumed;
    private long spaceQuota;
    private long[] typeConsumed;
    private long[] typeQuota;
    private static final String STRING_FORMAT = "%12s %12s %18s ";
    private static final String QUOTA_STRING_FORMAT = "%12s %15s ";
    private static final String SPACE_QUOTA_STRING_FORMAT = "%15s %15s ";
    private static final String HEADER;
    private static final String QUOTA_HEADER;
    
    @Deprecated
    public ContentSummary() {
    }
    
    @Deprecated
    public ContentSummary(final long length, final long fileCount, final long directoryCount) {
        this(length, fileCount, directoryCount, -1L, length, -1L);
    }
    
    @Deprecated
    public ContentSummary(final long length, final long fileCount, final long directoryCount, final long quota, final long spaceConsumed, final long spaceQuota) {
        this.length = length;
        this.fileCount = fileCount;
        this.directoryCount = directoryCount;
        this.quota = quota;
        this.spaceConsumed = spaceConsumed;
        this.spaceQuota = spaceQuota;
    }
    
    private ContentSummary(final long length, final long fileCount, final long directoryCount, final long quota, final long spaceConsumed, final long spaceQuota, final long[] typeConsumed, final long[] typeQuota) {
        this.length = length;
        this.fileCount = fileCount;
        this.directoryCount = directoryCount;
        this.quota = quota;
        this.spaceConsumed = spaceConsumed;
        this.spaceQuota = spaceQuota;
        this.typeConsumed = typeConsumed;
        this.typeQuota = typeQuota;
    }
    
    public long getLength() {
        return this.length;
    }
    
    public long getDirectoryCount() {
        return this.directoryCount;
    }
    
    public long getFileCount() {
        return this.fileCount;
    }
    
    public long getQuota() {
        return this.quota;
    }
    
    public long getSpaceConsumed() {
        return this.spaceConsumed;
    }
    
    public long getSpaceQuota() {
        return this.spaceQuota;
    }
    
    public long getTypeQuota(final StorageType type) {
        return (this.typeQuota != null) ? this.typeQuota[type.ordinal()] : -1L;
    }
    
    public long getTypeConsumed(final StorageType type) {
        return (this.typeConsumed != null) ? this.typeConsumed[type.ordinal()] : 0L;
    }
    
    public boolean isTypeQuotaSet() {
        if (this.typeQuota == null) {
            return false;
        }
        for (final StorageType t : StorageType.getTypesSupportingQuota()) {
            if (this.typeQuota[t.ordinal()] > 0L) {
                return true;
            }
        }
        return false;
    }
    
    public boolean isTypeConsumedAvailable() {
        if (this.typeConsumed == null) {
            return false;
        }
        for (final StorageType t : StorageType.getTypesSupportingQuota()) {
            if (this.typeConsumed[t.ordinal()] > 0L) {
                return true;
            }
        }
        return false;
    }
    
    @InterfaceAudience.Private
    @Override
    public void write(final DataOutput out) throws IOException {
        out.writeLong(this.length);
        out.writeLong(this.fileCount);
        out.writeLong(this.directoryCount);
        out.writeLong(this.quota);
        out.writeLong(this.spaceConsumed);
        out.writeLong(this.spaceQuota);
    }
    
    @InterfaceAudience.Private
    @Override
    public void readFields(final DataInput in) throws IOException {
        this.length = in.readLong();
        this.fileCount = in.readLong();
        this.directoryCount = in.readLong();
        this.quota = in.readLong();
        this.spaceConsumed = in.readLong();
        this.spaceQuota = in.readLong();
    }
    
    public static String getHeader(final boolean qOption) {
        return qOption ? ContentSummary.QUOTA_HEADER : ContentSummary.HEADER;
    }
    
    @Override
    public String toString() {
        return this.toString(true);
    }
    
    public String toString(final boolean qOption) {
        return this.toString(qOption, false);
    }
    
    public String toString(final boolean qOption, final boolean hOption) {
        String prefix = "";
        if (qOption) {
            String quotaStr = "none";
            String quotaRem = "inf";
            String spaceQuotaStr = "none";
            String spaceQuotaRem = "inf";
            if (this.quota > 0L) {
                quotaStr = this.formatSize(this.quota, hOption);
                quotaRem = this.formatSize(this.quota - (this.directoryCount + this.fileCount), hOption);
            }
            if (this.spaceQuota > 0L) {
                spaceQuotaStr = this.formatSize(this.spaceQuota, hOption);
                spaceQuotaRem = this.formatSize(this.spaceQuota - this.spaceConsumed, hOption);
            }
            prefix = String.format("%12s %15s %15s %15s ", quotaStr, quotaRem, spaceQuotaStr, spaceQuotaRem);
        }
        return prefix + String.format("%12s %12s %18s ", this.formatSize(this.directoryCount, hOption), this.formatSize(this.fileCount, hOption), this.formatSize(this.length, hOption));
    }
    
    private String formatSize(final long size, final boolean humanReadable) {
        return humanReadable ? StringUtils.TraditionalBinaryPrefix.long2String(size, "", 1) : String.valueOf(size);
    }
    
    static {
        HEADER = String.format("%12s %12s %18s ".replace('d', 's'), "directories", "files", "bytes");
        QUOTA_HEADER = String.format("%12s %15s %15s %15s ", "name quota", "rem name quota", "space quota", "rem space quota") + ContentSummary.HEADER;
    }
    
    public static class Builder
    {
        private long length;
        private long fileCount;
        private long directoryCount;
        private long quota;
        private long spaceConsumed;
        private long spaceQuota;
        private long[] typeConsumed;
        private long[] typeQuota;
        
        public Builder() {
            this.quota = -1L;
            this.spaceQuota = -1L;
            this.typeConsumed = new long[StorageType.values().length];
            this.typeQuota = new long[StorageType.values().length];
            for (int i = 0; i < this.typeQuota.length; ++i) {
                this.typeQuota[i] = -1L;
            }
        }
        
        public Builder length(final long length) {
            this.length = length;
            return this;
        }
        
        public Builder fileCount(final long fileCount) {
            this.fileCount = fileCount;
            return this;
        }
        
        public Builder directoryCount(final long directoryCount) {
            this.directoryCount = directoryCount;
            return this;
        }
        
        public Builder quota(final long quota) {
            this.quota = quota;
            return this;
        }
        
        public Builder spaceConsumed(final long spaceConsumed) {
            this.spaceConsumed = spaceConsumed;
            return this;
        }
        
        public Builder spaceQuota(final long spaceQuota) {
            this.spaceQuota = spaceQuota;
            return this;
        }
        
        public Builder typeConsumed(final long[] typeConsumed) {
            for (int i = 0; i < typeConsumed.length; ++i) {
                this.typeConsumed[i] = typeConsumed[i];
            }
            return this;
        }
        
        public Builder typeQuota(final StorageType type, final long quota) {
            this.typeQuota[type.ordinal()] = quota;
            return this;
        }
        
        public Builder typeConsumed(final StorageType type, final long consumed) {
            this.typeConsumed[type.ordinal()] = consumed;
            return this;
        }
        
        public Builder typeQuota(final long[] typeQuota) {
            for (int i = 0; i < typeQuota.length; ++i) {
                this.typeQuota[i] = typeQuota[i];
            }
            return this;
        }
        
        public ContentSummary build() {
            return new ContentSummary(this.length, this.fileCount, this.directoryCount, this.quota, this.spaceConsumed, this.spaceQuota, this.typeConsumed, this.typeQuota, null);
        }
    }
}
