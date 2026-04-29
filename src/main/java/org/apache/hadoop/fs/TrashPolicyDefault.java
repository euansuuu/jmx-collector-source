// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import java.text.SimpleDateFormat;
import org.apache.hadoop.fs.permission.FsAction;
import org.apache.commons.logging.LogFactory;
import java.text.ParseException;
import java.util.Date;
import org.apache.hadoop.util.Time;
import java.io.FileNotFoundException;
import java.io.IOException;
import org.apache.hadoop.conf.Configuration;
import java.text.DateFormat;
import org.apache.hadoop.fs.permission.FsPermission;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Evolving
public class TrashPolicyDefault extends TrashPolicy
{
    private static final Log LOG;
    private static final Path CURRENT;
    private static final Path TRASH;
    private static final FsPermission PERMISSION;
    private static final DateFormat CHECKPOINT;
    private static final DateFormat OLD_CHECKPOINT;
    private static final int MSECS_PER_MINUTE = 60000;
    private Path current;
    private Path homesParent;
    private long emptierInterval;
    
    public TrashPolicyDefault() {
    }
    
    private TrashPolicyDefault(final FileSystem fs, final Path home, final Configuration conf) throws IOException {
        this.initialize(conf, fs, home);
    }
    
    @Override
    public void initialize(final Configuration conf, final FileSystem fs, final Path home) {
        this.fs = fs;
        this.trash = new Path(home, TrashPolicyDefault.TRASH);
        this.homesParent = home.getParent();
        this.current = new Path(this.trash, TrashPolicyDefault.CURRENT);
        this.deletionInterval = (long)(conf.getFloat("fs.trash.interval", 0.0f) * 60000.0f);
        this.emptierInterval = (long)(conf.getFloat("fs.trash.checkpoint.interval", 0.0f) * 60000.0f);
        TrashPolicyDefault.LOG.info("Namenode trash configuration: Deletion interval = " + this.deletionInterval / 60000L + " minutes, Emptier interval = " + this.emptierInterval / 60000L + " minutes.");
    }
    
    private Path makeTrashRelativePath(final Path basePath, final Path rmFilePath) {
        return Path.mergePaths(basePath, rmFilePath);
    }
    
    @Override
    public boolean isEnabled() {
        return this.deletionInterval != 0L;
    }
    
    @Override
    public boolean moveToTrash(Path path) throws IOException {
        if (!this.isEnabled()) {
            return false;
        }
        if (!path.isAbsolute()) {
            path = new Path(this.fs.getWorkingDirectory(), path);
        }
        if (!this.fs.exists(path)) {
            throw new FileNotFoundException(path.toString());
        }
        final String qpath = this.fs.makeQualified(path).toString();
        if (qpath.startsWith(this.trash.toString())) {
            return false;
        }
        if (this.trash.getParent().toString().startsWith(qpath)) {
            throw new IOException("Cannot move \"" + path + "\" to the trash, as it contains the trash");
        }
        Path trashPath = this.makeTrashRelativePath(this.current, path);
        final Path baseTrashPath = this.makeTrashRelativePath(this.current, path.getParent());
        IOException cause = null;
        for (int i = 0; i < 2; ++i) {
            try {
                if (!this.fs.mkdirs(baseTrashPath, TrashPolicyDefault.PERMISSION)) {
                    TrashPolicyDefault.LOG.warn("Can't create(mkdir) trash directory: " + baseTrashPath);
                    return false;
                }
            }
            catch (final IOException e) {
                TrashPolicyDefault.LOG.warn("Can't create trash directory: " + baseTrashPath, e);
                cause = e;
                break;
            }
            try {
                for (String orig = trashPath.toString(); this.fs.exists(trashPath); trashPath = new Path(orig + Time.now())) {}
                if (this.fs.rename(path, trashPath)) {
                    return true;
                }
            }
            catch (final IOException e) {
                cause = e;
            }
        }
        throw (IOException)new IOException("Failed to move to trash: " + path).initCause(cause);
    }
    
    @Override
    public void createCheckpoint() throws IOException {
        if (!this.fs.exists(this.current)) {
            return;
        }
        final Path checkpointBase;
        synchronized (TrashPolicyDefault.CHECKPOINT) {
            checkpointBase = new Path(this.trash, TrashPolicyDefault.CHECKPOINT.format(new Date()));
        }
        Path checkpoint = checkpointBase;
        int attempt = 0;
        while (true) {
            try {
                this.fs.rename(this.current, checkpoint, Options.Rename.NONE);
            }
            catch (final FileAlreadyExistsException e) {
                if (++attempt > 1000) {
                    throw new IOException("Failed to checkpoint trash: " + checkpoint);
                }
                checkpoint = checkpointBase.suffix("-" + attempt);
                continue;
            }
            break;
        }
        TrashPolicyDefault.LOG.info("Created trash checkpoint: " + checkpoint.toUri().getPath());
    }
    
    @Override
    public void deleteCheckpoint() throws IOException {
        FileStatus[] dirs = null;
        try {
            dirs = this.fs.listStatus(this.trash);
        }
        catch (final FileNotFoundException fnfe) {
            return;
        }
        final long now = Time.now();
        for (int i = 0; i < dirs.length; ++i) {
            final Path path = dirs[i].getPath();
            final String dir = path.toUri().getPath();
            final String name = path.getName();
            if (!name.equals(TrashPolicyDefault.CURRENT.getName())) {
                long time;
                try {
                    time = this.getTimeFromCheckpoint(name);
                }
                catch (final ParseException e) {
                    TrashPolicyDefault.LOG.warn("Unexpected item in trash: " + dir + ". Ignoring.");
                    continue;
                }
                if (now - this.deletionInterval > time) {
                    if (this.fs.delete(path, true)) {
                        TrashPolicyDefault.LOG.info("Deleted trash checkpoint: " + dir);
                    }
                    else {
                        TrashPolicyDefault.LOG.warn("Couldn't delete checkpoint: " + dir + " Ignoring.");
                    }
                }
            }
        }
    }
    
    @Override
    public Path getCurrentTrashDir() {
        return this.current;
    }
    
    @Override
    public Runnable getEmptier() throws IOException {
        return new Emptier(this.getConf(), this.emptierInterval);
    }
    
    private long getTimeFromCheckpoint(final String name) throws ParseException {
        long time;
        try {
            synchronized (TrashPolicyDefault.CHECKPOINT) {
                time = TrashPolicyDefault.CHECKPOINT.parse(name).getTime();
            }
        }
        catch (final ParseException pe) {
            synchronized (TrashPolicyDefault.OLD_CHECKPOINT) {
                time = TrashPolicyDefault.OLD_CHECKPOINT.parse(name).getTime();
            }
        }
        return time;
    }
    
    static {
        LOG = LogFactory.getLog(TrashPolicyDefault.class);
        CURRENT = new Path("Current");
        TRASH = new Path(".Trash/");
        PERMISSION = new FsPermission(FsAction.ALL, FsAction.NONE, FsAction.NONE);
        CHECKPOINT = new SimpleDateFormat("yyMMddHHmmss");
        OLD_CHECKPOINT = new SimpleDateFormat("yyMMddHHmm");
    }
    
    private class Emptier implements Runnable
    {
        private Configuration conf;
        private long emptierInterval;
        
        Emptier(final Configuration conf, final long emptierInterval) throws IOException {
            this.conf = conf;
            this.emptierInterval = emptierInterval;
            if (emptierInterval > TrashPolicyDefault.this.deletionInterval || emptierInterval == 0L) {
                TrashPolicyDefault.LOG.info("The configured checkpoint interval is " + emptierInterval / 60000L + " minutes." + " Using an interval of " + TrashPolicyDefault.this.deletionInterval / 60000L + " minutes that is used for deletion instead");
                this.emptierInterval = TrashPolicyDefault.this.deletionInterval;
            }
        }
        
        @Override
        public void run() {
            if (this.emptierInterval == 0L) {
                return;
            }
            long now = Time.now();
            while (true) {
                final long end = this.ceiling(now, this.emptierInterval);
                Label_0038: {
                    try {
                        Thread.sleep(end - now);
                        break Label_0038;
                    }
                    catch (final InterruptedException e) {
                        try {
                            TrashPolicyDefault.this.fs.close();
                        }
                        catch (final IOException e2) {
                            TrashPolicyDefault.LOG.warn("Trash cannot close FileSystem: ", e2);
                        }
                        return;
                        try {
                            now = Time.now();
                            if (now < end) {
                                continue;
                            }
                            FileStatus[] homes = null;
                            try {
                                homes = TrashPolicyDefault.this.fs.listStatus(TrashPolicyDefault.this.homesParent);
                            }
                            catch (final IOException e3) {
                                TrashPolicyDefault.LOG.warn("Trash can't list homes: " + e3 + " Sleeping.");
                                continue;
                            }
                            for (final FileStatus home : homes) {
                                if (home.isDirectory()) {
                                    try {
                                        final TrashPolicyDefault trash = new TrashPolicyDefault(TrashPolicyDefault.this.fs, home.getPath(), this.conf, null);
                                        trash.deleteCheckpoint();
                                        trash.createCheckpoint();
                                    }
                                    catch (final IOException e4) {
                                        TrashPolicyDefault.LOG.warn("Trash caught: " + e4 + ". Skipping " + home.getPath() + ".");
                                    }
                                }
                            }
                        }
                        catch (final Exception e5) {
                            TrashPolicyDefault.LOG.warn("RuntimeException during Trash.Emptier.run(): ", e5);
                        }
                    }
                }
            }
        }
        
        private long ceiling(final long time, final long interval) {
            return this.floor(time, interval) + interval;
        }
        
        private long floor(final long time, final long interval) {
            return time / interval * interval;
        }
    }
}
