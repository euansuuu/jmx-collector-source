// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import org.apache.commons.logging.LogFactory;
import java.io.PrintStream;
import org.apache.commons.cli.CommandLineParser;
import org.apache.commons.cli.ParseException;
import org.apache.commons.cli.HelpFormatter;
import org.apache.commons.cli.GnuParser;
import java.net.URISyntaxException;
import java.net.URI;
import java.util.List;
import java.util.ArrayList;
import java.net.URL;
import org.apache.hadoop.security.Credentials;
import org.apache.hadoop.security.UserGroupInformation;
import java.io.FileNotFoundException;
import java.net.URLClassLoader;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.fs.FileSystem;
import org.apache.commons.cli.Option;
import org.apache.commons.cli.OptionBuilder;
import java.io.IOException;
import org.apache.commons.cli.Options;
import org.apache.commons.cli.CommandLine;
import org.apache.hadoop.conf.Configuration;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Evolving
public class GenericOptionsParser
{
    private static final Log LOG;
    private Configuration conf;
    private CommandLine commandLine;
    
    public GenericOptionsParser(final Options opts, final String[] args) throws IOException {
        this(new Configuration(), opts, args);
    }
    
    public GenericOptionsParser(final String[] args) throws IOException {
        this(new Configuration(), new Options(), args);
    }
    
    public GenericOptionsParser(final Configuration conf, final String[] args) throws IOException {
        this(conf, new Options(), args);
    }
    
    public GenericOptionsParser(final Configuration conf, final Options options, final String[] args) throws IOException {
        this.parseGeneralOptions(options, conf, args);
        this.conf = conf;
    }
    
    public String[] getRemainingArgs() {
        return (this.commandLine == null) ? new String[0] : this.commandLine.getArgs();
    }
    
    public Configuration getConfiguration() {
        return this.conf;
    }
    
    public CommandLine getCommandLine() {
        return this.commandLine;
    }
    
    private static Options buildGeneralOptions(final Options opts) {
        OptionBuilder.withArgName("local|namenode:port");
        OptionBuilder.hasArg();
        OptionBuilder.withDescription("specify a namenode");
        final Option fs = OptionBuilder.create("fs");
        OptionBuilder.withArgName("local|resourcemanager:port");
        OptionBuilder.hasArg();
        OptionBuilder.withDescription("specify a ResourceManager");
        final Option jt = OptionBuilder.create("jt");
        OptionBuilder.withArgName("configuration file");
        OptionBuilder.hasArg();
        OptionBuilder.withDescription("specify an application configuration file");
        final Option oconf = OptionBuilder.create("conf");
        OptionBuilder.withArgName("property=value");
        OptionBuilder.hasArg();
        OptionBuilder.withDescription("use value for given property");
        final Option property = OptionBuilder.create('D');
        OptionBuilder.withArgName("paths");
        OptionBuilder.hasArg();
        OptionBuilder.withDescription("comma separated jar files to include in the classpath.");
        final Option libjars = OptionBuilder.create("libjars");
        OptionBuilder.withArgName("paths");
        OptionBuilder.hasArg();
        OptionBuilder.withDescription("comma separated files to be copied to the map reduce cluster");
        final Option files = OptionBuilder.create("files");
        OptionBuilder.withArgName("paths");
        OptionBuilder.hasArg();
        OptionBuilder.withDescription("comma separated archives to be unarchived on the compute machines.");
        final Option archives = OptionBuilder.create("archives");
        OptionBuilder.withArgName("tokensFile");
        OptionBuilder.hasArg();
        OptionBuilder.withDescription("name of the file with the tokens");
        final Option tokensFile = OptionBuilder.create("tokenCacheFile");
        opts.addOption(fs);
        opts.addOption(jt);
        opts.addOption(oconf);
        opts.addOption(property);
        opts.addOption(libjars);
        opts.addOption(files);
        opts.addOption(archives);
        opts.addOption(tokensFile);
        return opts;
    }
    
    private void processGeneralOptions(final Configuration conf, final CommandLine line) throws IOException {
        if (line.hasOption("fs")) {
            FileSystem.setDefaultUri(conf, line.getOptionValue("fs"));
        }
        if (line.hasOption("jt")) {
            final String optionValue = line.getOptionValue("jt");
            if (optionValue.equalsIgnoreCase("local")) {
                conf.set("mapreduce.framework.name", optionValue);
            }
            conf.set("yarn.resourcemanager.address", optionValue, "from -jt command line option");
        }
        if (line.hasOption("conf")) {
            final String[] optionValues;
            final String[] values = optionValues = line.getOptionValues("conf");
            for (final String value : optionValues) {
                conf.addResource(new Path(value));
            }
        }
        if (line.hasOption('D')) {
            final String[] optionValues2;
            final String[] property = optionValues2 = line.getOptionValues('D');
            for (final String prop : optionValues2) {
                final String[] keyval = prop.split("=", 2);
                if (keyval.length == 2) {
                    conf.set(keyval[0], keyval[1], "from command line");
                }
            }
        }
        if (line.hasOption("libjars")) {
            conf.set("tmpjars", this.validateFiles(line.getOptionValue("libjars"), conf), "from -libjars command line option");
            final URL[] libjars = getLibJars(conf);
            if (libjars != null && libjars.length > 0) {
                conf.setClassLoader(new URLClassLoader(libjars, conf.getClassLoader()));
                Thread.currentThread().setContextClassLoader(new URLClassLoader(libjars, Thread.currentThread().getContextClassLoader()));
            }
        }
        if (line.hasOption("files")) {
            conf.set("tmpfiles", this.validateFiles(line.getOptionValue("files"), conf), "from -files command line option");
        }
        if (line.hasOption("archives")) {
            conf.set("tmparchives", this.validateFiles(line.getOptionValue("archives"), conf), "from -archives command line option");
        }
        conf.setBoolean("mapreduce.client.genericoptionsparser.used", true);
        if (line.hasOption("tokenCacheFile")) {
            final String fileName = line.getOptionValue("tokenCacheFile");
            final FileSystem localFs = FileSystem.getLocal(conf);
            final Path p = localFs.makeQualified(new Path(fileName));
            if (!localFs.exists(p)) {
                throw new FileNotFoundException("File " + fileName + " does not exist.");
            }
            if (GenericOptionsParser.LOG.isDebugEnabled()) {
                GenericOptionsParser.LOG.debug("setting conf tokensFile: " + fileName);
            }
            UserGroupInformation.getCurrentUser().addCredentials(Credentials.readTokenStorageFile(p, conf));
            conf.set("mapreduce.job.credentials.binary", p.toString(), "from -tokenCacheFile command line option");
        }
    }
    
    public static URL[] getLibJars(final Configuration conf) throws IOException {
        final String jars = conf.get("tmpjars");
        if (jars == null) {
            return null;
        }
        final String[] files = jars.split(",");
        final List<URL> cp = new ArrayList<URL>();
        for (final String file : files) {
            final Path tmp = new Path(file);
            if (tmp.getFileSystem(conf).equals(FileSystem.getLocal(conf))) {
                cp.add(FileSystem.getLocal(conf).pathToFile(tmp).toURI().toURL());
            }
            else {
                GenericOptionsParser.LOG.warn("The libjars file " + tmp + " is not on the local " + "filesystem. Ignoring.");
            }
        }
        return cp.toArray(new URL[0]);
    }
    
    private String validateFiles(final String files, final Configuration conf) throws IOException {
        if (files == null) {
            return null;
        }
        final String[] fileArr = files.split(",");
        if (fileArr.length == 0) {
            throw new IllegalArgumentException("File name can't be empty string");
        }
        final String[] finalArr = new String[fileArr.length];
        for (int i = 0; i < fileArr.length; ++i) {
            final String tmp = fileArr[i];
            if (tmp.isEmpty()) {
                throw new IllegalArgumentException("File name can't be empty string");
            }
            URI pathURI;
            try {
                pathURI = new URI(tmp);
            }
            catch (final URISyntaxException e) {
                throw new IllegalArgumentException(e);
            }
            final Path path = new Path(pathURI);
            final FileSystem localFs = FileSystem.getLocal(conf);
            String finalPath;
            if (pathURI.getScheme() == null) {
                if (!localFs.exists(path)) {
                    throw new FileNotFoundException("File " + tmp + " does not exist.");
                }
                finalPath = path.makeQualified(localFs.getUri(), localFs.getWorkingDirectory()).toString();
            }
            else {
                final FileSystem fs = path.getFileSystem(conf);
                if (!fs.exists(path)) {
                    throw new FileNotFoundException("File " + tmp + " does not exist.");
                }
                finalPath = path.makeQualified(fs.getUri(), fs.getWorkingDirectory()).toString();
            }
            finalArr[i] = finalPath;
        }
        return StringUtils.arrayToString(finalArr);
    }
    
    private String[] preProcessForWindows(final String[] args) {
        if (!Shell.WINDOWS) {
            return args;
        }
        if (args == null) {
            return null;
        }
        final List<String> newArgs = new ArrayList<String>(args.length);
        for (int i = 0; i < args.length; ++i) {
            String prop = null;
            if (args[i].equals("-D")) {
                newArgs.add(args[i]);
                if (i < args.length - 1) {
                    prop = args[++i];
                }
            }
            else if (args[i].startsWith("-D")) {
                prop = args[i];
            }
            else {
                newArgs.add(args[i]);
            }
            if (prop != null) {
                if (!prop.contains("=")) {
                    if (i < args.length - 1) {
                        prop = prop + "=" + args[++i];
                    }
                }
                newArgs.add(prop);
            }
        }
        return newArgs.toArray(new String[newArgs.size()]);
    }
    
    private void parseGeneralOptions(Options opts, final Configuration conf, final String[] args) throws IOException {
        opts = buildGeneralOptions(opts);
        final CommandLineParser parser = new GnuParser();
        try {
            this.processGeneralOptions(conf, this.commandLine = parser.parse(opts, this.preProcessForWindows(args), true));
        }
        catch (final ParseException e) {
            GenericOptionsParser.LOG.warn("options parsing failed: " + e.getMessage());
            final HelpFormatter formatter = new HelpFormatter();
            formatter.printHelp("general options are: ", opts);
        }
    }
    
    public static void printGenericCommandUsage(final PrintStream out) {
        out.println("Generic options supported are");
        out.println("-conf <configuration file>     specify an application configuration file");
        out.println("-D <property=value>            use value for given property");
        out.println("-fs <local|namenode:port>      specify a namenode");
        out.println("-jt <local|resourcemanager:port>    specify a ResourceManager");
        out.println("-files <comma separated list of files>    specify comma separated files to be copied to the map reduce cluster");
        out.println("-libjars <comma separated list of jars>    specify comma separated jar files to include in the classpath.");
        out.println("-archives <comma separated list of archives>    specify comma separated archives to be unarchived on the compute machines.\n");
        out.println("The general command line syntax is");
        out.println("bin/hadoop command [genericOptions] [commandOptions]\n");
    }
    
    static {
        LOG = LogFactory.getLog(GenericOptionsParser.class);
    }
}
