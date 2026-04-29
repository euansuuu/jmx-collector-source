// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import java.io.DataInput;
import org.apache.hadoop.io.Text;
import java.io.DataOutput;
import java.io.IOException;
import org.apache.hadoop.fs.permission.FsPermission;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.io.Writable;

@InterfaceAudience.Public
@InterfaceStability.Stable
public class FileStatus implements Writable, Comparable
{
    private Path path;
    private long length;
    private boolean isdir;
    private short block_replication;
    private long blocksize;
    private long modification_time;
    private long access_time;
    private FsPermission permission;
    private String owner;
    private String group;
    private Path symlink;
    
    public FileStatus() {
        this(0L, false, 0, 0L, 0L, 0L, null, null, null, null);
    }
    
    public FileStatus(final long length, final boolean isdir, final int block_replication, final long blocksize, final long modification_time, final Path path) {
        this(length, isdir, block_replication, blocksize, modification_time, 0L, null, null, null, path);
    }
    
    public FileStatus(final long length, final boolean isdir, final int block_replication, final long blocksize, final long modification_time, final long access_time, final FsPermission permission, final String owner, final String group, final Path path) {
        this(length, isdir, block_replication, blocksize, modification_time, access_time, permission, owner, group, null, path);
    }
    
    public FileStatus(final long length, final boolean isdir, final int block_replication, final long blocksize, final long modification_time, final long access_time, final FsPermission permission, final String owner, final String group, final Path symlink, final Path path) {
        this.length = length;
        this.isdir = isdir;
        this.block_replication = (short)block_replication;
        this.blocksize = blocksize;
        this.modification_time = modification_time;
        this.access_time = access_time;
        if (permission != null) {
            this.permission = permission;
        }
        else if (isdir) {
            this.permission = FsPermission.getDirDefault();
        }
        else if (symlink != null) {
            this.permission = FsPermission.getDefault();
        }
        else {
            this.permission = FsPermission.getFileDefault();
        }
        this.owner = ((owner == null) ? "" : owner);
        this.group = ((group == null) ? "" : group);
        this.symlink = symlink;
        this.path = path;
        assert !isdir;
    }
    
    public FileStatus(final FileStatus other) throws IOException {
        this(other.getLen(), other.isDirectory(), other.getReplication(), other.getBlockSize(), other.getModificationTime(), other.getAccessTime(), other.getPermission(), other.getOwner(), other.getGroup(), other.isSymlink() ? other.getSymlink() : null, other.getPath());
    }
    
    public long getLen() {
        return this.length;
    }
    
    public boolean isFile() {
        return !this.isdir && !this.isSymlink();
    }
    
    public boolean isDirectory() {
        return this.isdir;
    }
    
    @Deprecated
    public boolean isDir() {
        return this.isdir;
    }
    
    public boolean isSymlink() {
        return this.symlink != null;
    }
    
    public long getBlockSize() {
        return this.blocksize;
    }
    
    public short getReplication() {
        return this.block_replication;
    }
    
    public long getModificationTime() {
        return this.modification_time;
    }
    
    public long getAccessTime() {
        return this.access_time;
    }
    
    public FsPermission getPermission() {
        return this.permission;
    }
    
    public boolean isEncrypted() {
        return this.permission.getEncryptedBit();
    }
    
    public String getOwner() {
        return this.owner;
    }
    
    public String getGroup() {
        return this.group;
    }
    
    public Path getPath() {
        return this.path;
    }
    
    public void setPath(final Path p) {
        this.path = p;
    }
    
    protected void setPermission(final FsPermission permission) {
        this.permission = ((permission == null) ? FsPermission.getFileDefault() : permission);
    }
    
    protected void setOwner(final String owner) {
        this.owner = ((owner == null) ? "" : owner);
    }
    
    protected void setGroup(final String group) {
        this.group = ((group == null) ? "" : group);
    }
    
    public Path getSymlink() throws IOException {
        if (!this.isSymlink()) {
            throw new IOException("Path " + this.path + " is not a symbolic link");
        }
        return this.symlink;
    }
    
    public void setSymlink(final Path p) {
        this.symlink = p;
    }
    
    @Override
    public void write(final DataOutput out) throws IOException {
        Text.writeString(out, this.getPath().toString(), 1048576);
        out.writeLong(this.getLen());
        out.writeBoolean(this.isDirectory());
        out.writeShort(this.getReplication());
        out.writeLong(this.getBlockSize());
        out.writeLong(this.getModificationTime());
        out.writeLong(this.getAccessTime());
        this.getPermission().write(out);
        Text.writeString(out, this.getOwner(), 1048576);
        Text.writeString(out, this.getGroup(), 1048576);
        out.writeBoolean(this.isSymlink());
        if (this.isSymlink()) {
            Text.writeString(out, this.getSymlink().toString(), 1048576);
        }
    }
    
    @Override
    public void readFields(final DataInput in) throws IOException {
        final String strPath = Text.readString(in, 1048576);
        this.path = new Path(strPath);
        this.length = in.readLong();
        this.isdir = in.readBoolean();
        this.block_replication = in.readShort();
        this.blocksize = in.readLong();
        this.modification_time = in.readLong();
        this.access_time = in.readLong();
        this.permission.readFields(in);
        this.owner = Text.readString(in, 1048576);
        this.group = Text.readString(in, 1048576);
        if (in.readBoolean()) {
            this.symlink = new Path(Text.readString(in, 1048576));
        }
        else {
            this.symlink = null;
        }
    }
    
    @Override
    public int compareTo(final Object o) {
        final FileStatus other = (FileStatus)o;
        return this.getPath().compareTo(other.getPath());
    }
    
    @Override
    public boolean equals(final Object o) {
        if (o == null) {
            return false;
        }
        if (this == o) {
            return true;
        }
        if (!(o instanceof FileStatus)) {
            return false;
        }
        final FileStatus other = (FileStatus)o;
        return this.getPath().equals(other.getPath());
    }
    
    @Override
    public int hashCode() {
        return this.getPath().hashCode();
    }
    
    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder();
        sb.append(this.getClass().getSimpleName());
        sb.append("{");
        sb.append("path=" + this.path);
        sb.append("; isDirectory=" + this.isdir);
        if (!this.isDirectory()) {
            sb.append("; length=" + this.length);
            sb.append("; replication=" + this.block_replication);
            sb.append("; blocksize=" + this.blocksize);
        }
        sb.append("; modification_time=" + this.modification_time);
        sb.append("; access_time=" + this.access_time);
        sb.append("; owner=" + this.owner);
        sb.append("; group=" + this.group);
        sb.append("; permission=" + this.permission);
        sb.append("; isSymlink=" + this.isSymlink());
        if (this.isSymlink()) {
            sb.append("; symlink=" + this.symlink);
        }
        sb.append("}");
        return sb.toString();
    }
}
