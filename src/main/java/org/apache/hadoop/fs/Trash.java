// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import org.apache.commons.logging.LogFactory;
import java.io.IOException;
import org.apache.hadoop.conf.Configuration;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.conf.Configured;

@InterfaceAudience.Public
@InterfaceStability.Stable
public class Trash extends Configured
{
    private static final Log LOG;
    private TrashPolicy trashPolicy;
    
    public Trash(final Configuration conf) throws IOException {
        this(FileSystem.get(conf), conf);
    }
    
    public Trash(final FileSystem fs, final Configuration conf) throws IOException {
        super(conf);
        this.trashPolicy = TrashPolicy.getInstance(conf, fs, fs.getHomeDirectory());
    }
    
    public static boolean moveToAppropriateTrash(final FileSystem fs, final Path p, Configuration conf) throws IOException {
        final Path fullyResolvedPath = fs.resolvePath(p);
        final FileSystem fullyResolvedFs = FileSystem.get(fullyResolvedPath.toUri(), conf);
        try {
            final long trashInterval = fullyResolvedFs.getServerDefaults(fullyResolvedPath).getTrashInterval();
            if (0L != trashInterval) {
                final Configuration confCopy = new Configuration(conf);
                confCopy.setLong("fs.trash.interval", trashInterval);
                conf = confCopy;
            }
        }
        catch (final Exception e) {
            Trash.LOG.warn("Failed to get server trash configuration", e);
            throw new IOException("Failed to get server trash configuration", e);
        }
        final Trash trash = new Trash(fullyResolvedFs, conf);
        final boolean success = trash.moveToTrash(fullyResolvedPath);
        if (success) {
            System.out.println("Moved: '" + p + "' to trash at: " + trash.getCurrentTrashDir());
        }
        return success;
    }
    
    public boolean isEnabled() {
        return this.trashPolicy.isEnabled();
    }
    
    public boolean moveToTrash(final Path path) throws IOException {
        return this.trashPolicy.moveToTrash(path);
    }
    
    public void checkpoint() throws IOException {
        this.trashPolicy.createCheckpoint();
    }
    
    public void expunge() throws IOException {
        this.trashPolicy.deleteCheckpoint();
    }
    
    Path getCurrentTrashDir() {
        return this.trashPolicy.getCurrentTrashDir();
    }
    
    TrashPolicy getTrashPolicy() {
        return this.trashPolicy;
    }
    
    public Runnable getEmptier() throws IOException {
        return this.trashPolicy.getEmptier();
    }
    
    static {
        LOG = LogFactory.getLog(Trash.class);
    }
}
