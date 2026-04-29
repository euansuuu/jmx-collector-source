// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import java.net.MalformedURLException;
import java.util.List;
import java.net.URLClassLoader;
import java.net.URL;
import java.util.ArrayList;
import java.lang.reflect.Method;
import java.util.jar.Manifest;
import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;
import java.lang.reflect.Array;
import org.apache.hadoop.fs.FileUtil;
import java.io.OutputStream;
import java.io.InputStream;
import java.util.Enumeration;
import org.apache.hadoop.io.IOUtils;
import java.io.FileOutputStream;
import java.util.zip.ZipEntry;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.io.IOException;
import java.io.File;
import java.util.regex.Pattern;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Unstable
public class RunJar
{
    public static final Pattern MATCH_ANY;
    public static final int SHUTDOWN_HOOK_PRIORITY = 10;
    public static final String HADOOP_USE_CLIENT_CLASSLOADER = "HADOOP_USE_CLIENT_CLASSLOADER";
    public static final String HADOOP_CLASSPATH = "HADOOP_CLASSPATH";
    public static final String HADOOP_CLIENT_CLASSLOADER_SYSTEM_CLASSES = "HADOOP_CLIENT_CLASSLOADER_SYSTEM_CLASSES";
    
    public static void unJar(final File jarFile, final File toDir) throws IOException {
        unJar(jarFile, toDir, RunJar.MATCH_ANY);
    }
    
    public static void unJar(final File jarFile, final File toDir, final Pattern unpackRegex) throws IOException {
        final JarFile jar = new JarFile(jarFile);
        try {
            final Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                final JarEntry entry = entries.nextElement();
                if (!entry.isDirectory() && unpackRegex.matcher(entry.getName()).matches()) {
                    final InputStream in = jar.getInputStream(entry);
                    try {
                        final File file = new File(toDir, entry.getName());
                        ensureDirectory(file.getParentFile());
                        final OutputStream out = new FileOutputStream(file);
                        try {
                            IOUtils.copyBytes(in, out, 8192);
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
            jar.close();
        }
    }
    
    private static void ensureDirectory(final File dir) throws IOException {
        if (!dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("Mkdirs failed to create " + dir.toString());
        }
    }
    
    public static void main(final String[] args) throws Throwable {
        new RunJar().run(args);
    }
    
    public void run(final String[] args) throws Throwable {
        final String usage = "RunJar jarFile [mainClass] args...";
        if (args.length < 1) {
            System.err.println(usage);
            System.exit(-1);
        }
        int firstArg = 0;
        final String fileName = args[firstArg++];
        final File file = new File(fileName);
        if (!file.exists() || !file.isFile()) {
            System.err.println("Not a valid JAR: " + file.getCanonicalPath());
            System.exit(-1);
        }
        String mainClassName = null;
        JarFile jarFile;
        try {
            jarFile = new JarFile(fileName);
        }
        catch (final IOException io) {
            throw new IOException("Error opening job jar: " + fileName).initCause(io);
        }
        final Manifest manifest = jarFile.getManifest();
        if (manifest != null) {
            mainClassName = manifest.getMainAttributes().getValue("Main-Class");
        }
        jarFile.close();
        if (mainClassName == null) {
            if (args.length < 2) {
                System.err.println(usage);
                System.exit(-1);
            }
            mainClassName = args[firstArg++];
        }
        mainClassName = mainClassName.replaceAll("/", ".");
        final File tmpDir = new File(System.getProperty("java.io.tmpdir"));
        ensureDirectory(tmpDir);
        File workDir;
        try {
            workDir = File.createTempFile("hadoop-unjar", "", tmpDir);
        }
        catch (final IOException ioe) {
            System.err.println("Error creating temp dir in java.io.tmpdir " + tmpDir + " due to " + ioe.getMessage());
            System.exit(-1);
            return;
        }
        if (!workDir.delete()) {
            System.err.println("Delete failed for " + workDir);
            System.exit(-1);
        }
        ensureDirectory(workDir);
        ShutdownHookManager.get().addShutdownHook(new Runnable() {
            @Override
            public void run() {
                FileUtil.fullyDelete(workDir);
            }
        }, 10);
        unJar(file, workDir);
        final ClassLoader loader = this.createClassLoader(file, workDir);
        Thread.currentThread().setContextClassLoader(loader);
        final Class<?> mainClass = Class.forName(mainClassName, true, loader);
        final Method main = mainClass.getMethod("main", Array.newInstance(String.class, 0).getClass());
        final String[] newArgs = Arrays.asList(args).subList(firstArg, args.length).toArray(new String[0]);
        try {
            main.invoke(null, newArgs);
        }
        catch (final InvocationTargetException e) {
            throw e.getTargetException();
        }
    }
    
    private ClassLoader createClassLoader(final File file, final File workDir) throws MalformedURLException {
        ClassLoader loader;
        if (this.useClientClassLoader()) {
            final StringBuilder sb = new StringBuilder();
            sb.append(workDir + "/").append(File.pathSeparator).append(file).append(File.pathSeparator).append(workDir + "/classes/").append(File.pathSeparator).append(workDir + "/lib/*");
            final String hadoopClasspath = this.getHadoopClasspath();
            if (hadoopClasspath != null && !hadoopClasspath.isEmpty()) {
                sb.append(File.pathSeparator).append(hadoopClasspath);
            }
            final String clientClasspath = sb.toString();
            final String systemClasses = this.getSystemClasses();
            final List<String> systemClassesList = (systemClasses == null) ? null : Arrays.asList(StringUtils.getTrimmedStrings(systemClasses));
            loader = new ApplicationClassLoader(clientClasspath, this.getClass().getClassLoader(), systemClassesList);
        }
        else {
            final List<URL> classPath = new ArrayList<URL>();
            classPath.add(new File(workDir + "/").toURI().toURL());
            classPath.add(file.toURI().toURL());
            classPath.add(new File(workDir, "classes/").toURI().toURL());
            final File[] libs = new File(workDir, "lib").listFiles();
            if (libs != null) {
                for (int i = 0; i < libs.length; ++i) {
                    classPath.add(libs[i].toURI().toURL());
                }
            }
            loader = new URLClassLoader(classPath.toArray(new URL[0]));
        }
        return loader;
    }
    
    boolean useClientClassLoader() {
        return Boolean.parseBoolean(System.getenv("HADOOP_USE_CLIENT_CLASSLOADER"));
    }
    
    String getHadoopClasspath() {
        return System.getenv("HADOOP_CLASSPATH");
    }
    
    String getSystemClasses() {
        return System.getenv("HADOOP_CLIENT_CLASSLOADER_SYSTEM_CLASSES");
    }
    
    static {
        MATCH_ANY = Pattern.compile(".*");
    }
}
