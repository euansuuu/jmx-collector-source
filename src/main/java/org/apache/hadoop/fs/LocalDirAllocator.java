// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import java.util.NoSuchElementException;
import java.util.Iterator;
import org.apache.hadoop.util.DiskChecker;
import java.util.ArrayList;
import org.apache.hadoop.util.StringUtils;
import org.apache.commons.logging.LogFactory;
import java.util.Random;
import org.apache.commons.logging.Log;
import java.util.TreeMap;
import java.io.File;
import java.io.IOException;
import org.apache.hadoop.conf.Configuration;
import java.util.Map;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Unstable
public class LocalDirAllocator
{
    private static Map<String, AllocatorPerContext> contexts;
    private String contextCfgItemName;
    public static final int SIZE_UNKNOWN = -1;
    
    public LocalDirAllocator(final String contextCfgItemName) {
        this.contextCfgItemName = contextCfgItemName;
    }
    
    private AllocatorPerContext obtainContext(final String contextCfgItemName) {
        synchronized (LocalDirAllocator.contexts) {
            AllocatorPerContext l = LocalDirAllocator.contexts.get(contextCfgItemName);
            if (l == null) {
                LocalDirAllocator.contexts.put(contextCfgItemName, l = new AllocatorPerContext(contextCfgItemName));
            }
            return l;
        }
    }
    
    public Path getLocalPathForWrite(final String pathStr, final Configuration conf) throws IOException {
        return this.getLocalPathForWrite(pathStr, -1L, conf);
    }
    
    public Path getLocalPathForWrite(final String pathStr, final long size, final Configuration conf) throws IOException {
        return this.getLocalPathForWrite(pathStr, size, conf, true);
    }
    
    public Path getLocalPathForWrite(final String pathStr, final long size, final Configuration conf, final boolean checkWrite) throws IOException {
        final AllocatorPerContext context = this.obtainContext(this.contextCfgItemName);
        return context.getLocalPathForWrite(pathStr, size, conf, checkWrite);
    }
    
    public Path getLocalPathToRead(final String pathStr, final Configuration conf) throws IOException {
        final AllocatorPerContext context = this.obtainContext(this.contextCfgItemName);
        return context.getLocalPathToRead(pathStr, conf);
    }
    
    public Iterable<Path> getAllLocalPathsToRead(final String pathStr, final Configuration conf) throws IOException {
        final AllocatorPerContext context;
        synchronized (this) {
            context = this.obtainContext(this.contextCfgItemName);
        }
        return context.getAllLocalPathsToRead(pathStr, conf);
    }
    
    public File createTmpFileForWrite(final String pathStr, final long size, final Configuration conf) throws IOException {
        final AllocatorPerContext context = this.obtainContext(this.contextCfgItemName);
        return context.createTmpFileForWrite(pathStr, size, conf);
    }
    
    public static boolean isContextValid(final String contextCfgItemName) {
        synchronized (LocalDirAllocator.contexts) {
            return LocalDirAllocator.contexts.containsKey(contextCfgItemName);
        }
    }
    
    @Deprecated
    @InterfaceAudience.LimitedPrivate({ "MapReduce" })
    public static void removeContext(final String contextCfgItemName) {
        synchronized (LocalDirAllocator.contexts) {
            LocalDirAllocator.contexts.remove(contextCfgItemName);
        }
    }
    
    public boolean ifExists(final String pathStr, final Configuration conf) {
        final AllocatorPerContext context = this.obtainContext(this.contextCfgItemName);
        return context.ifExists(pathStr, conf);
    }
    
    int getCurrentDirectoryIndex() {
        final AllocatorPerContext context = this.obtainContext(this.contextCfgItemName);
        return context.getCurrentDirectoryIndex();
    }
    
    static {
        LocalDirAllocator.contexts = new TreeMap<String, AllocatorPerContext>();
    }
    
    private static class AllocatorPerContext
    {
        private final Log LOG;
        private int dirNumLastAccessed;
        private Random dirIndexRandomizer;
        private FileSystem localFS;
        private DF[] dirDF;
        private String contextCfgItemName;
        private String[] localDirs;
        private String savedLocalDirs;
        
        public AllocatorPerContext(final String contextCfgItemName) {
            this.LOG = LogFactory.getLog(AllocatorPerContext.class);
            this.dirIndexRandomizer = new Random();
            this.savedLocalDirs = "";
            this.contextCfgItemName = contextCfgItemName;
        }
        
        private synchronized void confChanged(final Configuration conf) throws IOException {
            final String newLocalDirs = conf.get(this.contextCfgItemName);
            if (!newLocalDirs.equals(this.savedLocalDirs)) {
                this.localDirs = StringUtils.getTrimmedStrings(newLocalDirs);
                this.localFS = FileSystem.getLocal(conf);
                final int numDirs = this.localDirs.length;
                final ArrayList<String> dirs = new ArrayList<String>(numDirs);
                final ArrayList<DF> dfList = new ArrayList<DF>(numDirs);
                for (int i = 0; i < numDirs; ++i) {
                    try {
                        final Path tmpDir = new Path(this.localDirs[i]);
                        Label_0269: {
                            if (!this.localFS.mkdirs(tmpDir)) {
                                if (!this.localFS.exists(tmpDir)) {
                                    this.LOG.warn("Failed to create " + this.localDirs[i]);
                                    break Label_0269;
                                }
                            }
                            try {
                                final File tmpFile = tmpDir.isAbsolute() ? new File(this.localFS.makeQualified(tmpDir).toUri()) : new File(this.localDirs[i]);
                                DiskChecker.checkDir(tmpFile);
                                dirs.add(tmpFile.getPath());
                                dfList.add(new DF(tmpFile, 30000L));
                            }
                            catch (final DiskChecker.DiskErrorException de) {
                                this.LOG.warn(this.localDirs[i] + " is not writable\n", de);
                            }
                        }
                    }
                    catch (final IOException ie) {
                        this.LOG.warn("Failed to create " + this.localDirs[i] + ": " + ie.getMessage() + "\n", ie);
                    }
                }
                this.localDirs = dirs.toArray(new String[dirs.size()]);
                this.dirDF = dfList.toArray(new DF[dirs.size()]);
                this.savedLocalDirs = newLocalDirs;
                this.dirNumLastAccessed = this.dirIndexRandomizer.nextInt(dirs.size());
            }
        }
        
        private Path createPath(final String path, final boolean checkWrite) throws IOException {
            final Path file = new Path(new Path(this.localDirs[this.dirNumLastAccessed]), path);
            if (checkWrite) {
                try {
                    DiskChecker.checkDir(new File(file.getParent().toUri().getPath()));
                    return file;
                }
                catch (final DiskChecker.DiskErrorException d) {
                    this.LOG.warn("Disk Error Exception: ", d);
                    return null;
                }
            }
            return file;
        }
        
        int getCurrentDirectoryIndex() {
            return this.dirNumLastAccessed;
        }
        
        public synchronized Path getLocalPathForWrite(String pathStr, final long size, final Configuration conf, final boolean checkWrite) throws IOException {
            this.confChanged(conf);
            final int numDirs = this.localDirs.length;
            int numDirsSearched = 0;
            if (pathStr.startsWith("/")) {
                pathStr = pathStr.substring(1);
            }
            Path returnPath = null;
            if (size == -1L) {
                final long[] availableOnDisk = new long[this.dirDF.length];
                long totalAvailable = 0L;
                for (int i = 0; i < this.dirDF.length; ++i) {
                    availableOnDisk[i] = this.dirDF[i].getAvailable();
                    totalAvailable += availableOnDisk[i];
                }
                if (totalAvailable == 0L) {
                    throw new DiskChecker.DiskErrorException("No space available in any of the local directories.");
                }
                final Random r = new Random();
                while (numDirsSearched < numDirs && returnPath == null) {
                    long randomPosition;
                    int dir;
                    for (randomPosition = (r.nextLong() >>> 1) % totalAvailable, dir = 0; randomPosition > availableOnDisk[dir]; randomPosition -= availableOnDisk[dir], ++dir) {}
                    this.dirNumLastAccessed = dir;
                    returnPath = this.createPath(pathStr, checkWrite);
                    if (returnPath == null) {
                        totalAvailable -= availableOnDisk[dir];
                        availableOnDisk[dir] = 0L;
                        ++numDirsSearched;
                    }
                }
            }
            else {
                while (numDirsSearched < numDirs && returnPath == null) {
                    final long capacity = this.dirDF[this.dirNumLastAccessed].getAvailable();
                    if (capacity > size) {
                        returnPath = this.createPath(pathStr, checkWrite);
                    }
                    ++this.dirNumLastAccessed;
                    this.dirNumLastAccessed %= numDirs;
                    ++numDirsSearched;
                }
            }
            if (returnPath != null) {
                return returnPath;
            }
            throw new DiskChecker.DiskErrorException("Could not find any valid local directory for " + pathStr);
        }
        
        public File createTmpFileForWrite(final String pathStr, final long size, final Configuration conf) throws IOException {
            final Path path = this.getLocalPathForWrite(pathStr, size, conf, true);
            final File dir = new File(path.getParent().toUri().getPath());
            final String prefix = path.getName();
            final File result = File.createTempFile(prefix, null, dir);
            result.deleteOnExit();
            return result;
        }
        
        public synchronized Path getLocalPathToRead(String pathStr, final Configuration conf) throws IOException {
            this.confChanged(conf);
            final int numDirs = this.localDirs.length;
            int numDirsSearched = 0;
            if (pathStr.startsWith("/")) {
                pathStr = pathStr.substring(1);
            }
            while (numDirsSearched < numDirs) {
                final Path file = new Path(this.localDirs[numDirsSearched], pathStr);
                if (this.localFS.exists(file)) {
                    return file;
                }
                ++numDirsSearched;
            }
            throw new DiskChecker.DiskErrorException("Could not find " + pathStr + " in any of" + " the configured local directories");
        }
        
        synchronized Iterable<Path> getAllLocalPathsToRead(String pathStr, final Configuration conf) throws IOException {
            this.confChanged(conf);
            if (pathStr.startsWith("/")) {
                pathStr = pathStr.substring(1);
            }
            return new PathIterator(this.localFS, pathStr, this.localDirs);
        }
        
        public synchronized boolean ifExists(String pathStr, final Configuration conf) {
            try {
                final int numDirs = this.localDirs.length;
                int numDirsSearched = 0;
                if (pathStr.startsWith("/")) {
                    pathStr = pathStr.substring(1);
                }
                while (numDirsSearched < numDirs) {
                    final Path file = new Path(this.localDirs[numDirsSearched], pathStr);
                    if (this.localFS.exists(file)) {
                        return true;
                    }
                    ++numDirsSearched;
                }
            }
            catch (final IOException ex) {}
            return false;
        }
        
        private static class PathIterator implements Iterator<Path>, Iterable<Path>
        {
            private final FileSystem fs;
            private final String pathStr;
            private int i;
            private final String[] rootDirs;
            private Path next;
            
            private PathIterator(final FileSystem fs, final String pathStr, final String[] rootDirs) throws IOException {
                this.i = 0;
                this.next = null;
                this.fs = fs;
                this.pathStr = pathStr;
                this.rootDirs = rootDirs;
                this.advance();
            }
            
            @Override
            public boolean hasNext() {
                return this.next != null;
            }
            
            private void advance() throws IOException {
                while (this.i < this.rootDirs.length) {
                    this.next = new Path(this.rootDirs[this.i++], this.pathStr);
                    if (this.fs.exists(this.next)) {
                        return;
                    }
                }
                this.next = null;
            }
            
            @Override
            public Path next() {
                final Path result = this.next;
                try {
                    this.advance();
                }
                catch (final IOException ie) {
                    throw new RuntimeException("Can't check existance of " + this.next, ie);
                }
                if (result == null) {
                    throw new NoSuchElementException();
                }
                return result;
            }
            
            @Override
            public void remove() {
                throw new UnsupportedOperationException("read only iterator");
            }
            
            @Override
            public Iterator<Path> iterator() {
                return this;
            }
        }
    }
}
