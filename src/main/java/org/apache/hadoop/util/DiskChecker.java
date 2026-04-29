// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import org.apache.hadoop.fs.FileUtil;
import org.apache.hadoop.fs.permission.FsPermission;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.fs.LocalFileSystem;
import java.io.IOException;
import java.io.File;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Unstable
public class DiskChecker
{
    public static boolean mkdirsWithExistsCheck(final File dir) {
        if (dir.mkdir() || dir.exists()) {
            return true;
        }
        File canonDir = null;
        try {
            canonDir = dir.getCanonicalFile();
        }
        catch (final IOException e) {
            return false;
        }
        final String parent = canonDir.getParent();
        return parent != null && mkdirsWithExistsCheck(new File(parent)) && (canonDir.mkdir() || canonDir.exists());
    }
    
    public static void checkDirs(final File dir) throws DiskErrorException {
        checkDir(dir);
        for (final File child : dir.listFiles()) {
            if (child.isDirectory()) {
                checkDirs(child);
            }
        }
    }
    
    public static void checkDir(final File dir) throws DiskErrorException {
        if (!mkdirsWithExistsCheck(dir)) {
            throw new DiskErrorException("Cannot create directory: " + dir.toString());
        }
        checkDirAccess(dir);
    }
    
    public static void mkdirsWithExistsAndPermissionCheck(final LocalFileSystem localFS, final Path dir, final FsPermission expected) throws IOException {
        final File directory = localFS.pathToFile(dir);
        boolean created = false;
        if (!directory.exists()) {
            created = mkdirsWithExistsCheck(directory);
        }
        if (created || !localFS.getFileStatus(dir).getPermission().equals(expected)) {
            localFS.setPermission(dir, expected);
        }
    }
    
    public static void checkDir(final LocalFileSystem localFS, final Path dir, final FsPermission expected) throws DiskErrorException, IOException {
        mkdirsWithExistsAndPermissionCheck(localFS, dir, expected);
        checkDirAccess(localFS.pathToFile(dir));
    }
    
    private static void checkDirAccess(final File dir) throws DiskErrorException {
        if (!dir.isDirectory()) {
            throw new DiskErrorException("Not a directory: " + dir.toString());
        }
        checkAccessByFileMethods(dir);
    }
    
    private static void checkAccessByFileMethods(final File dir) throws DiskErrorException {
        if (!FileUtil.canRead(dir)) {
            throw new DiskErrorException("Directory is not readable: " + dir.toString());
        }
        if (!FileUtil.canWrite(dir)) {
            throw new DiskErrorException("Directory is not writable: " + dir.toString());
        }
        if (!FileUtil.canExecute(dir)) {
            throw new DiskErrorException("Directory is not executable: " + dir.toString());
        }
    }
    
    public static class DiskErrorException extends IOException
    {
        public DiskErrorException(final String msg) {
            super(msg);
        }
        
        public DiskErrorException(final String msg, final Throwable cause) {
            super(msg, cause);
        }
    }
    
    public static class DiskOutOfSpaceException extends IOException
    {
        public DiskOutOfSpaceException(final String msg) {
            super(msg);
        }
    }
}
