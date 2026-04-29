// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import org.apache.hadoop.fs.permission.FsPermission;
import java.io.IOException;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class LocatedFileStatus extends FileStatus
{
    private BlockLocation[] locations;
    
    public LocatedFileStatus() {
    }
    
    public LocatedFileStatus(final FileStatus stat, final BlockLocation[] locations) throws IOException {
        this(stat.getLen(), stat.isDirectory(), stat.getReplication(), stat.getBlockSize(), stat.getModificationTime(), stat.getAccessTime(), stat.getPermission(), stat.getOwner(), stat.getGroup(), null, stat.getPath(), locations);
        if (stat.isSymlink()) {
            this.setSymlink(stat.getSymlink());
        }
    }
    
    public LocatedFileStatus(final long length, final boolean isdir, final int block_replication, final long blocksize, final long modification_time, final long access_time, final FsPermission permission, final String owner, final String group, final Path symlink, final Path path, final BlockLocation[] locations) {
        super(length, isdir, block_replication, blocksize, modification_time, access_time, permission, owner, group, symlink, path);
        this.locations = locations;
    }
    
    public BlockLocation[] getBlockLocations() {
        return this.locations;
    }
    
    @Override
    public int compareTo(final Object o) {
        return super.compareTo(o);
    }
    
    @Override
    public boolean equals(final Object o) {
        return super.equals(o);
    }
    
    @Override
    public int hashCode() {
        return super.hashCode();
    }
}
