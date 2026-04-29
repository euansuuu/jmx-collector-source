// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import org.apache.commons.logging.LogFactory;
import java.util.List;
import java.util.jar.JarOutputStream;
import java.util.jar.Attributes;
import java.util.jar.Manifest;
import java.util.ArrayList;
import org.apache.commons.collections.map.CaseInsensitiveMap;
import java.util.Map;
import org.apache.hadoop.fs.permission.FsAction;
import org.apache.hadoop.fs.permission.FsPermission;
import org.apache.hadoop.io.nativeio.NativeIO;
import org.apache.hadoop.util.StringUtils;
import java.io.BufferedOutputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import java.io.BufferedInputStream;
import java.util.zip.GZIPInputStream;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.apache.commons.io.FileUtils;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.util.Arrays;
import java.io.OutputStream;
import java.io.InputStream;
import java.io.Closeable;
import org.apache.hadoop.io.IOUtils;
import org.apache.hadoop.conf.Configuration;
import java.io.IOException;
import org.apache.hadoop.util.Shell;
import java.io.File;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class FileUtil
{
    private static final Log LOG;
    public static final int SYMLINK_NO_PRIVILEGE = 2;
    
    public static Path[] stat2Paths(final FileStatus[] stats) {
        if (stats == null) {
            return null;
        }
        final Path[] ret = new Path[stats.length];
        for (int i = 0; i < stats.length; ++i) {
            ret[i] = stats[i].getPath();
        }
        return ret;
    }
    
    public static Path[] stat2Paths(final FileStatus[] stats, final Path path) {
        if (stats == null) {
            return new Path[] { path };
        }
        return stat2Paths(stats);
    }
    
    public static boolean fullyDelete(final File dir) {
        return fullyDelete(dir, false);
    }
    
    public static boolean fullyDelete(final File dir, final boolean tryGrantPermissions) {
        if (tryGrantPermissions) {
            final File parent = dir.getParentFile();
            grantPermissions(parent);
        }
        return deleteImpl(dir, false) || (fullyDeleteContents(dir, tryGrantPermissions) && deleteImpl(dir, true));
    }
    
    public static String readLink(final File f) {
        try {
            return Shell.execCommand(Shell.getReadlinkCommand(f.toString())).trim();
        }
        catch (final IOException x) {
            return "";
        }
    }
    
    private static void grantPermissions(final File f) {
        setExecutable(f, true);
        setReadable(f, true);
        setWritable(f, true);
    }
    
    private static boolean deleteImpl(final File f, final boolean doLog) {
        if (f == null) {
            FileUtil.LOG.warn("null file argument.");
            return false;
        }
        final boolean wasDeleted = f.delete();
        if (wasDeleted) {
            return true;
        }
        final boolean ex = f.exists();
        if (doLog && ex) {
            FileUtil.LOG.warn("Failed to delete file or dir [" + f.getAbsolutePath() + "]: it still exists.");
        }
        return !ex;
    }
    
    public static boolean fullyDeleteContents(final File dir) {
        return fullyDeleteContents(dir, false);
    }
    
    public static boolean fullyDeleteContents(final File dir, final boolean tryGrantPermissions) {
        if (tryGrantPermissions) {
            grantPermissions(dir);
        }
        boolean deletionSucceeded = true;
        final File[] contents = dir.listFiles();
        if (contents != null) {
            for (int i = 0; i < contents.length; ++i) {
                if (contents[i].isFile()) {
                    if (!deleteImpl(contents[i], true)) {
                        deletionSucceeded = false;
                    }
                }
                else {
                    boolean b = false;
                    b = deleteImpl(contents[i], false);
                    if (!b) {
                        if (!fullyDelete(contents[i], tryGrantPermissions)) {
                            deletionSucceeded = false;
                        }
                    }
                }
            }
        }
        return deletionSucceeded;
    }
    
    @Deprecated
    public static void fullyDelete(final FileSystem fs, final Path dir) throws IOException {
        fs.delete(dir, true);
    }
    
    private static void checkDependencies(final FileSystem srcFS, final Path src, final FileSystem dstFS, final Path dst) throws IOException {
        if (srcFS == dstFS) {
            final String srcq = src.makeQualified(srcFS).toString() + "/";
            final String dstq = dst.makeQualified(dstFS).toString() + "/";
            if (dstq.startsWith(srcq)) {
                if (srcq.length() == dstq.length()) {
                    throw new IOException("Cannot copy " + src + " to itself.");
                }
                throw new IOException("Cannot copy " + src + " to its subdirectory " + dst);
            }
        }
    }
    
    public static boolean copy(final FileSystem srcFS, final Path src, final FileSystem dstFS, final Path dst, final boolean deleteSource, final Configuration conf) throws IOException {
        return copy(srcFS, src, dstFS, dst, deleteSource, true, conf);
    }
    
    public static boolean copy(final FileSystem srcFS, final Path[] srcs, final FileSystem dstFS, final Path dst, final boolean deleteSource, final boolean overwrite, final Configuration conf) throws IOException {
        boolean gotException = false;
        boolean returnVal = true;
        final StringBuilder exceptions = new StringBuilder();
        if (srcs.length == 1) {
            return copy(srcFS, srcs[0], dstFS, dst, deleteSource, overwrite, conf);
        }
        if (!dstFS.exists(dst)) {
            throw new IOException("`" + dst + "': specified destination directory " + "does not exist");
        }
        final FileStatus sdst = dstFS.getFileStatus(dst);
        if (!sdst.isDirectory()) {
            throw new IOException("copying multiple files, but last argument `" + dst + "' is not a directory");
        }
        for (final Path src : srcs) {
            try {
                if (!copy(srcFS, src, dstFS, dst, deleteSource, overwrite, conf)) {
                    returnVal = false;
                }
            }
            catch (final IOException e) {
                gotException = true;
                exceptions.append(e.getMessage());
                exceptions.append("\n");
            }
        }
        if (gotException) {
            throw new IOException(exceptions.toString());
        }
        return returnVal;
    }
    
    public static boolean copy(final FileSystem srcFS, final Path src, final FileSystem dstFS, final Path dst, final boolean deleteSource, final boolean overwrite, final Configuration conf) throws IOException {
        final FileStatus fileStatus = srcFS.getFileStatus(src);
        return copy(srcFS, fileStatus, dstFS, dst, deleteSource, overwrite, conf);
    }
    
    public static boolean copy(final FileSystem srcFS, final FileStatus srcStatus, final FileSystem dstFS, Path dst, final boolean deleteSource, final boolean overwrite, final Configuration conf) throws IOException {
        final Path src = srcStatus.getPath();
        dst = checkDest(src.getName(), dstFS, dst, overwrite);
        if (srcStatus.isDirectory()) {
            checkDependencies(srcFS, src, dstFS, dst);
            if (!dstFS.mkdirs(dst)) {
                return false;
            }
            final FileStatus[] contents = srcFS.listStatus(src);
            for (int i = 0; i < contents.length; ++i) {
                copy(srcFS, contents[i], dstFS, new Path(dst, contents[i].getPath().getName()), deleteSource, overwrite, conf);
            }
        }
        else {
            InputStream in = null;
            OutputStream out = null;
            try {
                in = srcFS.open(src);
                out = dstFS.create(dst, overwrite);
                IOUtils.copyBytes(in, out, conf, true);
            }
            catch (final IOException e) {
                IOUtils.closeStream(out);
                IOUtils.closeStream(in);
                throw e;
            }
        }
        return !deleteSource || srcFS.delete(src, true);
    }
    
    public static boolean copyMerge(final FileSystem srcFS, final Path srcDir, final FileSystem dstFS, Path dstFile, final boolean deleteSource, final Configuration conf, final String addString) throws IOException {
        dstFile = checkDest(srcDir.getName(), dstFS, dstFile, false);
        if (!srcFS.getFileStatus(srcDir).isDirectory()) {
            return false;
        }
        final OutputStream out = dstFS.create(dstFile);
        try {
            final FileStatus[] contents = srcFS.listStatus(srcDir);
            Arrays.sort(contents);
            for (int i = 0; i < contents.length; ++i) {
                if (contents[i].isFile()) {
                    final InputStream in = srcFS.open(contents[i].getPath());
                    try {
                        IOUtils.copyBytes(in, out, conf, false);
                        if (addString != null) {
                            out.write(addString.getBytes("UTF-8"));
                        }
                    }
                    finally {
                        in.close();
                    }
                }
            }
        }
        finally {
            out.close();
        }
        return !deleteSource || srcFS.delete(srcDir, true);
    }
    
    public static boolean copy(final File src, final FileSystem dstFS, Path dst, final boolean deleteSource, final Configuration conf) throws IOException {
        dst = checkDest(src.getName(), dstFS, dst, false);
        if (src.isDirectory()) {
            if (!dstFS.mkdirs(dst)) {
                return false;
            }
            final File[] contents = listFiles(src);
            for (int i = 0; i < contents.length; ++i) {
                copy(contents[i], dstFS, new Path(dst, contents[i].getName()), deleteSource, conf);
            }
        }
        else {
            if (!src.isFile()) {
                throw new IOException(src.toString() + ": No such file or directory");
            }
            InputStream in = null;
            OutputStream out = null;
            try {
                in = new FileInputStream(src);
                out = dstFS.create(dst);
                IOUtils.copyBytes(in, out, conf);
            }
            catch (final IOException e) {
                IOUtils.closeStream(out);
                IOUtils.closeStream(in);
                throw e;
            }
        }
        return !deleteSource || fullyDelete(src);
    }
    
    public static boolean copy(final FileSystem srcFS, final Path src, final File dst, final boolean deleteSource, final Configuration conf) throws IOException {
        final FileStatus filestatus = srcFS.getFileStatus(src);
        return copy(srcFS, filestatus, dst, deleteSource, conf);
    }
    
    private static boolean copy(final FileSystem srcFS, final FileStatus srcStatus, final File dst, final boolean deleteSource, final Configuration conf) throws IOException {
        final Path src = srcStatus.getPath();
        if (srcStatus.isDirectory()) {
            if (!dst.mkdirs()) {
                return false;
            }
            final FileStatus[] contents = srcFS.listStatus(src);
            for (int i = 0; i < contents.length; ++i) {
                copy(srcFS, contents[i], new File(dst, contents[i].getPath().getName()), deleteSource, conf);
            }
        }
        else {
            final InputStream in = srcFS.open(src);
            IOUtils.copyBytes(in, new FileOutputStream(dst), conf);
        }
        return !deleteSource || srcFS.delete(src, true);
    }
    
    private static Path checkDest(final String srcName, final FileSystem dstFS, final Path dst, final boolean overwrite) throws IOException {
        if (dstFS.exists(dst)) {
            final FileStatus sdst = dstFS.getFileStatus(dst);
            if (sdst.isDirectory()) {
                if (null == srcName) {
                    throw new IOException("Target " + dst + " is a directory");
                }
                return checkDest(null, dstFS, new Path(dst, srcName), overwrite);
            }
            else if (!overwrite) {
                throw new IOException("Target " + dst + " already exists");
            }
        }
        return dst;
    }
    
    public static String makeShellPath(final String filename) throws IOException {
        return filename;
    }
    
    public static String makeShellPath(final File file) throws IOException {
        return makeShellPath(file, false);
    }
    
    public static String makeShellPath(final File file, final boolean makeCanonicalPath) throws IOException {
        if (makeCanonicalPath) {
            return makeShellPath(file.getCanonicalPath());
        }
        return makeShellPath(file.toString());
    }
    
    public static long getDU(final File dir) {
        long size = 0L;
        if (!dir.exists()) {
            return 0L;
        }
        if (!dir.isDirectory()) {
            return dir.length();
        }
        final File[] allFiles = dir.listFiles();
        if (allFiles != null) {
            for (int i = 0; i < allFiles.length; ++i) {
                boolean isSymLink;
                try {
                    isSymLink = FileUtils.isSymlink(allFiles[i]);
                }
                catch (final IOException ioe) {
                    isSymLink = true;
                }
                if (!isSymLink) {
                    size += getDU(allFiles[i]);
                }
            }
        }
        return size;
    }
    
    public static void unZip(final File inFile, final File unzipDir) throws IOException {
        final ZipFile zipFile = new ZipFile(inFile);
        try {
            final Enumeration<? extends ZipEntry> entries = zipFile.entries();
            while (entries.hasMoreElements()) {
                final ZipEntry entry = (ZipEntry)entries.nextElement();
                if (!entry.isDirectory()) {
                    final InputStream in = zipFile.getInputStream(entry);
                    try {
                        final File file = new File(unzipDir, entry.getName());
                        if (!file.getParentFile().mkdirs() && !file.getParentFile().isDirectory()) {
                            throw new IOException("Mkdirs failed to create " + file.getParentFile().toString());
                        }
                        final OutputStream out = new FileOutputStream(file);
                        try {
                            final byte[] buffer = new byte[8192];
                            int i;
                            while ((i = in.read(buffer)) != -1) {
                                out.write(buffer, 0, i);
                            }
                        }
                        finally {
                            out.close();
                        }
                    }
                    finally {
                        in.close();
                    }
                }
            }
        }
        finally {
            zipFile.close();
        }
    }
    
    public static void unTar(final File inFile, final File untarDir) throws IOException {
        if (!untarDir.mkdirs() && !untarDir.isDirectory()) {
            throw new IOException("Mkdirs failed to create " + untarDir);
        }
        final boolean gzipped = inFile.toString().endsWith("gz");
        if (Shell.WINDOWS) {
            unTarUsingJava(inFile, untarDir, gzipped);
        }
        else {
            unTarUsingTar(inFile, untarDir, gzipped);
        }
    }
    
    private static void unTarUsingTar(final File inFile, final File untarDir, final boolean gzipped) throws IOException {
        final StringBuffer untarCommand = new StringBuffer();
        if (gzipped) {
            untarCommand.append(" gzip -dc '");
            untarCommand.append(makeShellPath(inFile));
            untarCommand.append("' | (");
        }
        untarCommand.append("cd '");
        untarCommand.append(makeShellPath(untarDir));
        untarCommand.append("' ; ");
        untarCommand.append("tar -xf ");
        if (gzipped) {
            untarCommand.append(" -)");
        }
        else {
            untarCommand.append(makeShellPath(inFile));
        }
        final String[] shellCmd = { "bash", "-c", untarCommand.toString() };
        final Shell.ShellCommandExecutor shexec = new Shell.ShellCommandExecutor(shellCmd);
        shexec.execute();
        final int exitcode = shexec.getExitCode();
        if (exitcode != 0) {
            throw new IOException("Error untarring file " + inFile + ". Tar process exited with exit code " + exitcode);
        }
    }
    
    private static void unTarUsingJava(final File inFile, final File untarDir, final boolean gzipped) throws IOException {
        InputStream inputStream = null;
        TarArchiveInputStream tis = null;
        try {
            if (gzipped) {
                inputStream = new BufferedInputStream(new GZIPInputStream(new FileInputStream(inFile)));
            }
            else {
                inputStream = new BufferedInputStream(new FileInputStream(inFile));
            }
            tis = new TarArchiveInputStream(inputStream);
            for (TarArchiveEntry entry = tis.getNextTarEntry(); entry != null; entry = tis.getNextTarEntry()) {
                unpackEntries(tis, entry, untarDir);
            }
        }
        finally {
            IOUtils.cleanup(FileUtil.LOG, tis, inputStream);
        }
    }
    
    private static void unpackEntries(final TarArchiveInputStream tis, final TarArchiveEntry entry, final File outputDir) throws IOException {
        if (entry.isDirectory()) {
            final File subDir = new File(outputDir, entry.getName());
            if (!subDir.mkdirs() && !subDir.isDirectory()) {
                throw new IOException("Mkdirs failed to create tar internal dir " + outputDir);
            }
            for (final TarArchiveEntry e : entry.getDirectoryEntries()) {
                unpackEntries(tis, e, subDir);
            }
        }
        else {
            final File outputFile = new File(outputDir, entry.getName());
            if (!outputFile.getParentFile().exists() && !outputFile.getParentFile().mkdirs()) {
                throw new IOException("Mkdirs failed to create tar internal dir " + outputDir);
            }
            final byte[] data = new byte[2048];
            try (final BufferedOutputStream outputStream = new BufferedOutputStream(new FileOutputStream(outputFile))) {
                int count;
                while ((count = tis.read(data)) != -1) {
                    outputStream.write(data, 0, count);
                }
                outputStream.flush();
            }
        }
    }
    
    public static int symLink(final String target, final String linkname) throws IOException {
        final File targetFile = new File(Path.getPathWithoutSchemeAndAuthority(new Path(target)).toString());
        final File linkFile = new File(Path.getPathWithoutSchemeAndAuthority(new Path(linkname)).toString());
        if (Shell.WINDOWS && !Shell.isJava7OrAbove() && targetFile.isFile()) {
            try {
                FileUtil.LOG.warn("FileUtil#symlink: On Windows+Java6, copying file instead of creating a symlink. Copying " + target + " -> " + linkname);
                if (!linkFile.getParentFile().exists()) {
                    FileUtil.LOG.warn("Parent directory " + linkFile.getParent() + " does not exist.");
                    return 1;
                }
                FileUtils.copyFile(targetFile, linkFile);
            }
            catch (final IOException ex) {
                FileUtil.LOG.warn("FileUtil#symlink failed to copy the file with error: " + ex.getMessage());
                return 1;
            }
            return 0;
        }
        final String[] cmd = Shell.getSymlinkCommand(targetFile.toString(), linkFile.toString());
        Shell.ShellCommandExecutor shExec;
        try {
            if (Shell.WINDOWS && linkFile.getParentFile() != null && !new Path(target).isAbsolute()) {
                shExec = new Shell.ShellCommandExecutor(cmd, linkFile.getParentFile());
            }
            else {
                shExec = new Shell.ShellCommandExecutor(cmd);
            }
            shExec.execute();
        }
        catch (final Shell.ExitCodeException ec) {
            final int returnVal = ec.getExitCode();
            if (Shell.WINDOWS && returnVal == 2) {
                FileUtil.LOG.warn("Fail to create symbolic links on Windows. The default security settings in Windows disallow non-elevated administrators and all non-administrators from creating symbolic links. This behavior can be changed in the Local Security Policy management console");
            }
            else if (returnVal != 0) {
                FileUtil.LOG.warn("Command '" + StringUtils.join(" ", cmd) + "' failed " + returnVal + " with: " + ec.getMessage());
            }
            return returnVal;
        }
        catch (final IOException e) {
            if (FileUtil.LOG.isDebugEnabled()) {
                FileUtil.LOG.debug("Error while create symlink " + linkname + " to " + target + "." + " Exception: " + StringUtils.stringifyException(e));
            }
            throw e;
        }
        return shExec.getExitCode();
    }
    
    public static int chmod(final String filename, final String perm) throws IOException, InterruptedException {
        return chmod(filename, perm, false);
    }
    
    public static int chmod(final String filename, final String perm, final boolean recursive) throws IOException {
        final String[] cmd = Shell.getSetPermissionCommand(perm, recursive);
        final String[] args = new String[cmd.length + 1];
        System.arraycopy(cmd, 0, args, 0, cmd.length);
        args[cmd.length] = new File(filename).getPath();
        final Shell.ShellCommandExecutor shExec = new Shell.ShellCommandExecutor(args);
        try {
            shExec.execute();
        }
        catch (final IOException e) {
            if (FileUtil.LOG.isDebugEnabled()) {
                FileUtil.LOG.debug("Error while changing permission : " + filename + " Exception: " + StringUtils.stringifyException(e));
            }
        }
        return shExec.getExitCode();
    }
    
    public static void setOwner(final File file, final String username, final String groupname) throws IOException {
        if (username == null && groupname == null) {
            throw new IOException("username == null && groupname == null");
        }
        final String arg = ((username == null) ? "" : username) + ((groupname == null) ? "" : (":" + groupname));
        final String[] cmd = Shell.getSetOwnerCommand(arg);
        execCommand(file, cmd);
    }
    
    public static boolean setReadable(final File f, final boolean readable) {
        if (Shell.WINDOWS) {
            try {
                final String permission = readable ? "u+r" : "u-r";
                chmod(f.getCanonicalPath(), permission, false);
                return true;
            }
            catch (final IOException ex) {
                return false;
            }
        }
        return f.setReadable(readable);
    }
    
    public static boolean setWritable(final File f, final boolean writable) {
        if (Shell.WINDOWS) {
            try {
                final String permission = writable ? "u+w" : "u-w";
                chmod(f.getCanonicalPath(), permission, false);
                return true;
            }
            catch (final IOException ex) {
                return false;
            }
        }
        return f.setWritable(writable);
    }
    
    public static boolean setExecutable(final File f, final boolean executable) {
        if (Shell.WINDOWS) {
            try {
                final String permission = executable ? "u+x" : "u-x";
                chmod(f.getCanonicalPath(), permission, false);
                return true;
            }
            catch (final IOException ex) {
                return false;
            }
        }
        return f.setExecutable(executable);
    }
    
    public static boolean canRead(final File f) {
        if (Shell.WINDOWS) {
            try {
                return NativeIO.Windows.access(f.getCanonicalPath(), NativeIO.Windows.AccessRight.ACCESS_READ);
            }
            catch (final IOException e) {
                return false;
            }
        }
        return f.canRead();
    }
    
    public static boolean canWrite(final File f) {
        if (Shell.WINDOWS) {
            try {
                return NativeIO.Windows.access(f.getCanonicalPath(), NativeIO.Windows.AccessRight.ACCESS_WRITE);
            }
            catch (final IOException e) {
                return false;
            }
        }
        return f.canWrite();
    }
    
    public static boolean canExecute(final File f) {
        if (Shell.WINDOWS) {
            try {
                return NativeIO.Windows.access(f.getCanonicalPath(), NativeIO.Windows.AccessRight.ACCESS_EXECUTE);
            }
            catch (final IOException e) {
                return false;
            }
        }
        return f.canExecute();
    }
    
    public static void setPermission(final File f, final FsPermission permission) throws IOException {
        final FsAction user = permission.getUserAction();
        final FsAction group = permission.getGroupAction();
        final FsAction other = permission.getOtherAction();
        if (group != other || NativeIO.isAvailable() || Shell.WINDOWS) {
            execSetPermission(f, permission);
            return;
        }
        boolean rv = true;
        rv = f.setReadable(group.implies(FsAction.READ), false);
        checkReturnValue(rv, f, permission);
        if (group.implies(FsAction.READ) != user.implies(FsAction.READ)) {
            rv = f.setReadable(user.implies(FsAction.READ), true);
            checkReturnValue(rv, f, permission);
        }
        rv = f.setWritable(group.implies(FsAction.WRITE), false);
        checkReturnValue(rv, f, permission);
        if (group.implies(FsAction.WRITE) != user.implies(FsAction.WRITE)) {
            rv = f.setWritable(user.implies(FsAction.WRITE), true);
            checkReturnValue(rv, f, permission);
        }
        rv = f.setExecutable(group.implies(FsAction.EXECUTE), false);
        checkReturnValue(rv, f, permission);
        if (group.implies(FsAction.EXECUTE) != user.implies(FsAction.EXECUTE)) {
            rv = f.setExecutable(user.implies(FsAction.EXECUTE), true);
            checkReturnValue(rv, f, permission);
        }
    }
    
    private static void checkReturnValue(final boolean rv, final File p, final FsPermission permission) throws IOException {
        if (!rv) {
            throw new IOException("Failed to set permissions of path: " + p + " to " + String.format("%04o", permission.toShort()));
        }
    }
    
    private static void execSetPermission(final File f, final FsPermission permission) throws IOException {
        if (NativeIO.isAvailable()) {
            NativeIO.POSIX.chmod(f.getCanonicalPath(), permission.toShort());
        }
        else {
            execCommand(f, Shell.getSetPermissionCommand(String.format("%04o", permission.toShort()), false));
        }
    }
    
    static String execCommand(final File f, final String... cmd) throws IOException {
        final String[] args = new String[cmd.length + 1];
        System.arraycopy(cmd, 0, args, 0, cmd.length);
        args[cmd.length] = f.getCanonicalPath();
        final String output = Shell.execCommand(args);
        return output;
    }
    
    public static final File createLocalTempFile(final File basefile, final String prefix, final boolean isDeleteOnExit) throws IOException {
        final File tmp = File.createTempFile(prefix + basefile.getName(), "", basefile.getParentFile());
        if (isDeleteOnExit) {
            tmp.deleteOnExit();
        }
        return tmp;
    }
    
    public static void replaceFile(final File src, final File target) throws IOException {
        if (!src.renameTo(target)) {
            int retries = 5;
            while (target.exists() && !target.delete() && retries-- >= 0) {
                try {
                    Thread.sleep(1000L);
                    continue;
                }
                catch (final InterruptedException e) {
                    throw new IOException("replaceFile interrupted.");
                }
                break;
            }
            if (!src.renameTo(target)) {
                throw new IOException("Unable to rename " + src + " to " + target);
            }
        }
    }
    
    public static File[] listFiles(final File dir) throws IOException {
        final File[] files = dir.listFiles();
        if (files == null) {
            throw new IOException("Invalid directory or I/O error occurred for dir: " + dir.toString());
        }
        return files;
    }
    
    public static String[] list(final File dir) throws IOException {
        final String[] fileNames = dir.list();
        if (fileNames == null) {
            throw new IOException("Invalid directory or I/O error occurred for dir: " + dir.toString());
        }
        return fileNames;
    }
    
    public static String[] createJarWithClassPath(final String inputClassPath, final Path pwd, final Map<String, String> callerEnv) throws IOException {
        return createJarWithClassPath(inputClassPath, pwd, pwd, callerEnv);
    }
    
    public static String[] createJarWithClassPath(final String inputClassPath, final Path pwd, final Path targetDir, final Map<String, String> callerEnv) throws IOException {
        final Map<String, String> env = Shell.WINDOWS ? new CaseInsensitiveMap(callerEnv) : callerEnv;
        final String[] classPathEntries = inputClassPath.split(File.pathSeparator);
        for (int i = 0; i < classPathEntries.length; ++i) {
            classPathEntries[i] = StringUtils.replaceTokens(classPathEntries[i], StringUtils.ENV_VAR_PATTERN, env);
        }
        final File workingDir = new File(pwd.toString());
        if (!workingDir.mkdirs()) {
            FileUtil.LOG.debug("mkdirs false for " + workingDir + ", execution will continue");
        }
        final StringBuilder unexpandedWildcardClasspath = new StringBuilder();
        final List<String> classPathEntryList = new ArrayList<String>(classPathEntries.length);
        for (final String classPathEntry : classPathEntries) {
            if (classPathEntry.length() != 0) {
                if (classPathEntry.endsWith("*")) {
                    boolean foundWildCardJar = false;
                    final Path globPath = new Path(classPathEntry).suffix("{.jar,.JAR}");
                    final FileStatus[] wildcardJars = FileContext.getLocalFSFileContext().util().globStatus(globPath);
                    if (wildcardJars != null) {
                        for (final FileStatus wildcardJar : wildcardJars) {
                            foundWildCardJar = true;
                            classPathEntryList.add(wildcardJar.getPath().toUri().toURL().toExternalForm());
                        }
                    }
                    if (!foundWildCardJar) {
                        unexpandedWildcardClasspath.append(File.pathSeparator);
                        unexpandedWildcardClasspath.append(classPathEntry);
                    }
                }
                else {
                    File fileCpEntry = null;
                    if (!new Path(classPathEntry).isAbsolute()) {
                        fileCpEntry = new File(targetDir.toString(), classPathEntry);
                    }
                    else {
                        fileCpEntry = new File(classPathEntry);
                    }
                    String classPathEntryUrl = fileCpEntry.toURI().toURL().toExternalForm();
                    if (classPathEntry.endsWith("/") && !classPathEntryUrl.endsWith("/")) {
                        classPathEntryUrl += "/";
                    }
                    classPathEntryList.add(classPathEntryUrl);
                }
            }
        }
        final String jarClassPath = StringUtils.join(" ", classPathEntryList);
        final Manifest jarManifest = new Manifest();
        jarManifest.getMainAttributes().putValue(Attributes.Name.MANIFEST_VERSION.toString(), "1.0");
        jarManifest.getMainAttributes().putValue(Attributes.Name.CLASS_PATH.toString(), jarClassPath);
        final File classPathJar = File.createTempFile("classpath-", ".jar", workingDir);
        FileOutputStream fos = null;
        BufferedOutputStream bos = null;
        JarOutputStream jos = null;
        try {
            fos = new FileOutputStream(classPathJar);
            bos = new BufferedOutputStream(fos);
            jos = new JarOutputStream(bos, jarManifest);
        }
        finally {
            IOUtils.cleanup(FileUtil.LOG, jos, bos, fos);
        }
        final String[] jarCp = { classPathJar.getCanonicalPath(), unexpandedWildcardClasspath.toString() };
        return jarCp;
    }
    
    static {
        LOG = LogFactory.getLog(FileUtil.class);
    }
    
    @Deprecated
    public static class HardLink extends org.apache.hadoop.fs.HardLink
    {
    }
}
