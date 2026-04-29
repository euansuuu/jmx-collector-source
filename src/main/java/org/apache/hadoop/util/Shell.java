// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import org.apache.commons.logging.LogFactory;
import java.io.InputStream;
import java.io.Reader;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.TimerTask;
import java.util.Timer;
import java.util.Arrays;
import java.io.IOException;
import java.io.File;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Unstable
public abstract class Shell
{
    public static final Log LOG;
    private static boolean IS_JAVA7_OR_ABOVE;
    public static final int WINDOWS_MAX_SHELL_LENGHT = 8191;
    public static final String USER_NAME_COMMAND = "whoami";
    public static final Object WindowsProcessLaunchLock;
    public static final OSType osType;
    public static final boolean WINDOWS;
    public static final boolean SOLARIS;
    public static final boolean MAC;
    public static final boolean FREEBSD;
    public static final boolean LINUX;
    public static final boolean OTHER;
    public static final boolean PPC_64;
    public static final String SET_PERMISSION_COMMAND = "chmod";
    public static final String SET_OWNER_COMMAND = "chown";
    public static final String SET_GROUP_COMMAND = "chgrp";
    public static final String LINK_COMMAND = "ln";
    public static final String READ_LINK_COMMAND = "readlink";
    protected long timeOutInterval;
    private AtomicBoolean timedOut;
    protected boolean inheritParentEnv;
    private static String HADOOP_HOME_DIR;
    public static final String WINUTILS;
    public static final boolean isSetsidAvailable;
    public static final String TOKEN_SEPARATOR_REGEX;
    private long interval;
    private long lastTime;
    private final boolean redirectErrorStream;
    private Map<String, String> environment;
    private File dir;
    private Process process;
    private int exitCode;
    private volatile AtomicBoolean completed;
    
    public static boolean isJava7OrAbove() {
        return Shell.IS_JAVA7_OR_ABOVE;
    }
    
    public static void checkWindowsCommandLineLength(final String... commands) throws IOException {
        int len = 0;
        for (final String s : commands) {
            len += s.length();
        }
        if (len > 8191) {
            throw new IOException(String.format("The command line has a length of %d exceeds maximum allowed length of %d. Command starts with: %s", len, 8191, StringUtils.join("", commands).substring(0, 100)));
        }
    }
    
    static String bashQuote(final String arg) {
        final StringBuilder buffer = new StringBuilder(arg.length() + 2);
        buffer.append('\'');
        buffer.append(arg.replace("'", "'\\''"));
        buffer.append('\'');
        return buffer.toString();
    }
    
    private static OSType getOSType() {
        final String osName = System.getProperty("os.name");
        if (osName.startsWith("Windows")) {
            return OSType.OS_TYPE_WIN;
        }
        if (osName.contains("SunOS") || osName.contains("Solaris")) {
            return OSType.OS_TYPE_SOLARIS;
        }
        if (osName.contains("Mac")) {
            return OSType.OS_TYPE_MAC;
        }
        if (osName.contains("FreeBSD")) {
            return OSType.OS_TYPE_FREEBSD;
        }
        if (osName.startsWith("Linux")) {
            return OSType.OS_TYPE_LINUX;
        }
        return OSType.OS_TYPE_OTHER;
    }
    
    public static String[] getGroupsCommand() {
        return Shell.WINDOWS ? new String[] { "cmd", "/c", "groups" } : new String[] { "groups" };
    }
    
    public static String[] getGroupsForUserCommand(final String user) {
        if (Shell.WINDOWS) {
            return new String[] { getWinUtilsPath(), "groups", "-F", "\"" + user + "\"" };
        }
        final String quotedUser = bashQuote(user);
        return new String[] { "bash", "-c", "id -gn " + quotedUser + "; id -Gn " + quotedUser };
    }
    
    public static String[] getUsersForNetgroupCommand(final String netgroup) {
        return new String[] { "getent", "netgroup", netgroup };
    }
    
    public static String[] getGetPermissionCommand() {
        return Shell.WINDOWS ? new String[] { Shell.WINUTILS, "ls", "-F" } : new String[] { "/bin/ls", "-ld" };
    }
    
    public static String[] getSetPermissionCommand(final String perm, final boolean recursive) {
        if (recursive) {
            return Shell.WINDOWS ? new String[] { Shell.WINUTILS, "chmod", "-R", perm } : new String[] { "chmod", "-R", perm };
        }
        return Shell.WINDOWS ? new String[] { Shell.WINUTILS, "chmod", perm } : new String[] { "chmod", perm };
    }
    
    public static String[] getSetPermissionCommand(final String perm, final boolean recursive, final String file) {
        final String[] baseCmd = getSetPermissionCommand(perm, recursive);
        final String[] cmdWithFile = Arrays.copyOf(baseCmd, baseCmd.length + 1);
        cmdWithFile[cmdWithFile.length - 1] = file;
        return cmdWithFile;
    }
    
    public static String[] getSetOwnerCommand(final String owner) {
        return Shell.WINDOWS ? new String[] { Shell.WINUTILS, "chown", "\"" + owner + "\"" } : new String[] { "chown", owner };
    }
    
    public static String[] getSymlinkCommand(final String target, final String link) {
        return Shell.WINDOWS ? new String[] { Shell.WINUTILS, "symlink", link, target } : new String[] { "ln", "-s", target, link };
    }
    
    public static String[] getReadlinkCommand(final String link) {
        return Shell.WINDOWS ? new String[] { Shell.WINUTILS, "readlink", link } : new String[] { "readlink", link };
    }
    
    public static String[] getCheckProcessIsAliveCommand(final String pid) {
        String[] array2 = null;
        if (Shell.WINDOWS) {
            final String[] array = { Shell.WINUTILS, "task", "isAlive", pid };
        }
        else {
            array2 = new String[] { "kill", "-0", Shell.isSetsidAvailable ? ("-" + pid) : pid };
        }
        return array2;
    }
    
    public static String[] getSignalKillCommand(final int code, final String pid) {
        String[] array2 = null;
        if (Shell.WINDOWS) {
            final String[] array = { Shell.WINUTILS, "task", "kill", pid };
        }
        else {
            array2 = new String[] { "kill", "-" + code, Shell.isSetsidAvailable ? ("-" + pid) : pid };
        }
        return array2;
    }
    
    public static String getEnvironmentVariableRegex() {
        return Shell.WINDOWS ? "%([A-Za-z_][A-Za-z0-9_]*?)%" : "\\$([A-Za-z_][A-Za-z0-9_]*)";
    }
    
    public static File appendScriptExtension(final File parent, final String basename) {
        return new File(parent, appendScriptExtension(basename));
    }
    
    public static String appendScriptExtension(final String basename) {
        return basename + (Shell.WINDOWS ? ".cmd" : ".sh");
    }
    
    public static String[] getRunScriptCommand(final File script) {
        final String absolutePath = script.getAbsolutePath();
        return Shell.WINDOWS ? new String[] { "cmd", "/c", absolutePath } : new String[] { "/bin/bash", bashQuote(absolutePath) };
    }
    
    private static String checkHadoopHome() {
        String home = System.getProperty("hadoop.home.dir");
        if (home == null) {
            home = System.getenv("HADOOP_HOME");
        }
        try {
            if (home == null) {
                throw new IOException("HADOOP_HOME or hadoop.home.dir are not set.");
            }
            if (home.startsWith("\"") && home.endsWith("\"")) {
                home = home.substring(1, home.length() - 1);
            }
            final File homedir = new File(home);
            if (!homedir.isAbsolute() || !homedir.exists() || !homedir.isDirectory()) {
                throw new IOException("Hadoop home directory " + homedir + " does not exist, is not a directory, or is not an absolute path.");
            }
            home = homedir.getCanonicalPath();
        }
        catch (final IOException ioe) {
            if (Shell.LOG.isDebugEnabled()) {
                Shell.LOG.debug("Failed to detect a valid hadoop home directory", ioe);
            }
            home = null;
        }
        return home;
    }
    
    public static final String getHadoopHome() throws IOException {
        if (Shell.HADOOP_HOME_DIR == null) {
            throw new IOException("Misconfigured HADOOP_HOME cannot be referenced.");
        }
        return Shell.HADOOP_HOME_DIR;
    }
    
    public static final String getQualifiedBinPath(final String executable) throws IOException {
        final String fullExeName = Shell.HADOOP_HOME_DIR + File.separator + "bin" + File.separator + executable;
        final File exeFile = new File(fullExeName);
        if (!exeFile.exists()) {
            throw new IOException("Could not locate executable " + fullExeName + " in the Hadoop binaries.");
        }
        return exeFile.getCanonicalPath();
    }
    
    public static final String getWinUtilsPath() {
        String winUtilsPath = null;
        try {
            if (Shell.WINDOWS) {
                winUtilsPath = getQualifiedBinPath("winutils.exe");
            }
        }
        catch (final IOException ioe) {
            Shell.LOG.error("Failed to locate the winutils binary in the hadoop binary path", ioe);
        }
        return winUtilsPath;
    }
    
    private static boolean isSetsidSupported() {
        if (Shell.WINDOWS) {
            return false;
        }
        ShellCommandExecutor shexec = null;
        boolean setsidSupported = true;
        try {
            final String[] args = { "setsid", "bash", "-c", "echo $$" };
            shexec = new ShellCommandExecutor(args);
            shexec.execute();
        }
        catch (final IOException ioe) {
            Shell.LOG.debug("setsid is not available on this machine. So not using it.");
            setsidSupported = false;
        }
        finally {
            if (Shell.LOG.isDebugEnabled()) {
                Shell.LOG.debug("setsid exited with exit code " + ((shexec != null) ? Integer.valueOf(shexec.getExitCode()) : "(null executor)"));
            }
        }
        return setsidSupported;
    }
    
    public Shell() {
        this(0L);
    }
    
    public Shell(final long interval) {
        this(interval, false);
    }
    
    public Shell(final long interval, final boolean redirectErrorStream) {
        this.timeOutInterval = 0L;
        this.inheritParentEnv = true;
        this.interval = interval;
        this.lastTime = ((interval < 0L) ? 0L : (-interval));
        this.redirectErrorStream = redirectErrorStream;
    }
    
    protected void setEnvironment(final Map<String, String> env) {
        this.environment = env;
    }
    
    protected void setWorkingDirectory(final File dir) {
        this.dir = dir;
    }
    
    protected void run() throws IOException {
        if (this.lastTime + this.interval > Time.monotonicNow()) {
            return;
        }
        this.exitCode = 0;
        this.runCommand();
    }
    
    private void runCommand() throws IOException {
        final ProcessBuilder builder = new ProcessBuilder(this.getExecString());
        Timer timeOutTimer = null;
        ShellTimeoutTimerTask timeoutTimerTask = null;
        this.timedOut = new AtomicBoolean(false);
        this.completed = new AtomicBoolean(false);
        if (this.environment != null) {
            builder.environment().putAll(this.environment);
        }
        if (!this.inheritParentEnv) {
            builder.environment().remove("HADOOP_CREDSTORE_PASSWORD");
        }
        if (this.dir != null) {
            builder.directory(this.dir);
        }
        builder.redirectErrorStream(this.redirectErrorStream);
        if (Shell.WINDOWS) {
            synchronized (Shell.WindowsProcessLaunchLock) {
                this.process = builder.start();
            }
        }
        else {
            this.process = builder.start();
        }
        if (this.timeOutInterval > 0L) {
            timeOutTimer = new Timer("Shell command timeout");
            timeoutTimerTask = new ShellTimeoutTimerTask(this);
            timeOutTimer.schedule(timeoutTimerTask, this.timeOutInterval);
        }
        final BufferedReader errReader = new BufferedReader(new InputStreamReader(this.process.getErrorStream(), Charset.defaultCharset()));
        final BufferedReader inReader = new BufferedReader(new InputStreamReader(this.process.getInputStream(), Charset.defaultCharset()));
        final StringBuffer errMsg = new StringBuffer();
        final Thread errThread = new Thread() {
            @Override
            public void run() {
                try {
                    for (String line = errReader.readLine(); line != null && !this.isInterrupted(); line = errReader.readLine()) {
                        errMsg.append(line);
                        errMsg.append(System.getProperty("line.separator"));
                    }
                }
                catch (final IOException ioe) {
                    Shell.LOG.warn("Error reading the error stream", ioe);
                }
            }
        };
        try {
            errThread.start();
        }
        catch (final IllegalStateException ex) {}
        catch (final OutOfMemoryError oe) {
            Shell.LOG.error("Caught " + oe + ". One possible reason is that ulimit" + " setting of 'max user processes' is too low. If so, do" + " 'ulimit -u <largerNum>' and try again.");
            throw oe;
        }
        try {
            this.parseExecResult(inReader);
            for (String line = inReader.readLine(); line != null; line = inReader.readLine()) {}
            this.exitCode = this.process.waitFor();
            joinThread(errThread);
            this.completed.set(true);
            if (this.exitCode != 0) {
                throw new ExitCodeException(this.exitCode, errMsg.toString());
            }
        }
        catch (final InterruptedException ie) {
            throw new IOException(ie.toString());
        }
        finally {
            if (timeOutTimer != null) {
                timeOutTimer.cancel();
            }
            try {
                final InputStream stdout = this.process.getInputStream();
                synchronized (stdout) {
                    inReader.close();
                }
            }
            catch (final IOException ioe) {
                Shell.LOG.warn("Error while closing the input stream", ioe);
            }
            if (!this.completed.get()) {
                errThread.interrupt();
                joinThread(errThread);
            }
            try {
                final InputStream stderr = this.process.getErrorStream();
                synchronized (stderr) {
                    errReader.close();
                }
            }
            catch (final IOException ioe) {
                Shell.LOG.warn("Error while closing the error stream", ioe);
            }
            this.process.destroy();
            this.lastTime = Time.monotonicNow();
        }
    }
    
    private static void joinThread(final Thread t) {
        while (t.isAlive()) {
            try {
                t.join();
            }
            catch (final InterruptedException ie) {
                if (Shell.LOG.isWarnEnabled()) {
                    Shell.LOG.warn("Interrupted while joining on: " + t, ie);
                }
                t.interrupt();
            }
        }
    }
    
    protected abstract String[] getExecString();
    
    protected abstract void parseExecResult(final BufferedReader p0) throws IOException;
    
    public String getEnvironment(final String env) {
        return this.environment.get(env);
    }
    
    public Process getProcess() {
        return this.process;
    }
    
    public int getExitCode() {
        return this.exitCode;
    }
    
    public boolean isTimedOut() {
        return this.timedOut.get();
    }
    
    private void setTimedOut() {
        this.timedOut.set(true);
    }
    
    public static String execCommand(final String... cmd) throws IOException {
        return execCommand(null, cmd, 0L);
    }
    
    public static String execCommand(final Map<String, String> env, final String[] cmd, final long timeout) throws IOException {
        final ShellCommandExecutor exec = new ShellCommandExecutor(cmd, null, env, timeout);
        exec.execute();
        return exec.getOutput();
    }
    
    public static String execCommand(final Map<String, String> env, final String... cmd) throws IOException {
        return execCommand(env, cmd, 0L);
    }
    
    static {
        LOG = LogFactory.getLog(Shell.class);
        Shell.IS_JAVA7_OR_ABOVE = (System.getProperty("java.version").substring(0, 3).compareTo("1.7") >= 0);
        WindowsProcessLaunchLock = new Object();
        osType = getOSType();
        WINDOWS = (Shell.osType == OSType.OS_TYPE_WIN);
        SOLARIS = (Shell.osType == OSType.OS_TYPE_SOLARIS);
        MAC = (Shell.osType == OSType.OS_TYPE_MAC);
        FREEBSD = (Shell.osType == OSType.OS_TYPE_FREEBSD);
        LINUX = (Shell.osType == OSType.OS_TYPE_LINUX);
        OTHER = (Shell.osType == OSType.OS_TYPE_OTHER);
        PPC_64 = System.getProperties().getProperty("os.arch").contains("ppc64");
        Shell.HADOOP_HOME_DIR = checkHadoopHome();
        WINUTILS = getWinUtilsPath();
        isSetsidAvailable = isSetsidSupported();
        TOKEN_SEPARATOR_REGEX = (Shell.WINDOWS ? "[|\n\r]" : "[ \t\n\r\f]");
    }
    
    public enum OSType
    {
        OS_TYPE_LINUX, 
        OS_TYPE_WIN, 
        OS_TYPE_SOLARIS, 
        OS_TYPE_MAC, 
        OS_TYPE_FREEBSD, 
        OS_TYPE_OTHER;
    }
    
    public static class ExitCodeException extends IOException
    {
        private final int exitCode;
        
        public ExitCodeException(final int exitCode, final String message) {
            super(message);
            this.exitCode = exitCode;
        }
        
        public int getExitCode() {
            return this.exitCode;
        }
        
        @Override
        public String toString() {
            final StringBuilder sb = new StringBuilder("ExitCodeException ");
            sb.append("exitCode=").append(this.exitCode).append(": ");
            sb.append(super.getMessage());
            return sb.toString();
        }
    }
    
    public static class ShellCommandExecutor extends Shell implements CommandExecutor
    {
        private String[] command;
        private StringBuffer output;
        
        public ShellCommandExecutor(final String[] execString) {
            this(execString, null);
        }
        
        public ShellCommandExecutor(final String[] execString, final File dir) {
            this(execString, dir, null);
        }
        
        public ShellCommandExecutor(final String[] execString, final File dir, final Map<String, String> env) {
            this(execString, dir, env, 0L);
        }
        
        public ShellCommandExecutor(final String[] execString, final File dir, final Map<String, String> env, final long timeout) {
            this(execString, dir, env, timeout, true);
        }
        
        public ShellCommandExecutor(final String[] execString, final File dir, final Map<String, String> env, final long timeout, final boolean inheritParentEnv) {
            this.command = execString.clone();
            if (dir != null) {
                this.setWorkingDirectory(dir);
            }
            if (env != null) {
                this.setEnvironment(env);
            }
            this.timeOutInterval = timeout;
            this.inheritParentEnv = inheritParentEnv;
        }
        
        @Override
        public void execute() throws IOException {
            for (final String s : this.command) {
                if (s == null) {
                    throw new IOException("(null) entry in command string: " + StringUtils.join(" ", this.command));
                }
            }
            this.run();
        }
        
        public String[] getExecString() {
            return this.command;
        }
        
        @Override
        protected void parseExecResult(final BufferedReader lines) throws IOException {
            this.output = new StringBuffer();
            final char[] buf = new char[512];
            int nRead;
            while ((nRead = lines.read(buf, 0, buf.length)) > 0) {
                this.output.append(buf, 0, nRead);
            }
        }
        
        @Override
        public String getOutput() {
            return (this.output == null) ? "" : this.output.toString();
        }
        
        @Override
        public String toString() {
            final StringBuilder builder = new StringBuilder();
            final String[] execString;
            final String[] args = execString = this.getExecString();
            for (final String s : execString) {
                if (s.indexOf(32) >= 0) {
                    builder.append('\"').append(s).append('\"');
                }
                else {
                    builder.append(s);
                }
                builder.append(' ');
            }
            return builder.toString();
        }
        
        @Override
        public void close() {
        }
    }
    
    private static class ShellTimeoutTimerTask extends TimerTask
    {
        private Shell shell;
        
        public ShellTimeoutTimerTask(final Shell shell) {
            this.shell = shell;
        }
        
        @Override
        public void run() {
            final Process p = this.shell.getProcess();
            try {
                p.exitValue();
            }
            catch (final Exception e) {
                if (p != null && !this.shell.completed.get()) {
                    this.shell.setTimedOut();
                    p.destroy();
                }
            }
        }
    }
    
    public interface CommandExecutor
    {
        void execute() throws IOException;
        
        int getExitCode() throws IOException;
        
        String getOutput() throws IOException;
        
        void close();
    }
}
