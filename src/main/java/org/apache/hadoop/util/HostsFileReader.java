// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import org.apache.commons.logging.LogFactory;
import java.io.Reader;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import org.apache.commons.io.Charsets;
import java.io.FileInputStream;
import java.io.File;
import java.io.InputStream;
import java.io.IOException;
import java.util.HashSet;
import org.apache.commons.logging.Log;
import java.util.Set;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Unstable
public class HostsFileReader
{
    private Set<String> includes;
    private Set<String> excludes;
    private String includesFile;
    private String excludesFile;
    private static final Log LOG;
    
    public HostsFileReader(final String inFile, final String exFile) throws IOException {
        this.includes = new HashSet<String>();
        this.excludes = new HashSet<String>();
        this.includesFile = inFile;
        this.excludesFile = exFile;
        this.refresh();
    }
    
    @InterfaceAudience.Private
    public HostsFileReader(final String includesFile, final InputStream inFileInputStream, final String excludesFile, final InputStream exFileInputStream) throws IOException {
        this.includes = new HashSet<String>();
        this.excludes = new HashSet<String>();
        this.includesFile = includesFile;
        this.excludesFile = excludesFile;
        this.refresh(inFileInputStream, exFileInputStream);
    }
    
    public static void readFileToSet(final String type, final String filename, final Set<String> set) throws IOException {
        final File file = new File(filename);
        final FileInputStream fis = new FileInputStream(file);
        readFileToSetWithFileInputStream(type, filename, fis, set);
    }
    
    @InterfaceAudience.Private
    public static void readFileToSetWithFileInputStream(final String type, final String filename, final InputStream fileInputStream, final Set<String> set) throws IOException {
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(fileInputStream, Charsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                final String[] nodes = line.split("[ \t\n\f\r]+");
                if (nodes != null) {
                    for (int i = 0; i < nodes.length; ++i) {
                        if (nodes[i].trim().startsWith("#")) {
                            break;
                        }
                        if (!nodes[i].isEmpty()) {
                            HostsFileReader.LOG.info("Adding " + nodes[i] + " to the list of " + type + " hosts from " + filename);
                            set.add(nodes[i]);
                        }
                    }
                }
            }
        }
        finally {
            if (reader != null) {
                reader.close();
            }
            fileInputStream.close();
        }
    }
    
    public synchronized void refresh() throws IOException {
        HostsFileReader.LOG.info("Refreshing hosts (include/exclude) list");
        final Set<String> newIncludes = new HashSet<String>();
        final Set<String> newExcludes = new HashSet<String>();
        boolean switchIncludes = false;
        boolean switchExcludes = false;
        if (!this.includesFile.isEmpty()) {
            readFileToSet("included", this.includesFile, newIncludes);
            switchIncludes = true;
        }
        if (!this.excludesFile.isEmpty()) {
            readFileToSet("excluded", this.excludesFile, newExcludes);
            switchExcludes = true;
        }
        if (switchIncludes) {
            this.includes = newIncludes;
        }
        if (switchExcludes) {
            this.excludes = newExcludes;
        }
    }
    
    @InterfaceAudience.Private
    public synchronized void refresh(final InputStream inFileInputStream, final InputStream exFileInputStream) throws IOException {
        HostsFileReader.LOG.info("Refreshing hosts (include/exclude) list");
        final Set<String> newIncludes = new HashSet<String>();
        final Set<String> newExcludes = new HashSet<String>();
        boolean switchIncludes = false;
        boolean switchExcludes = false;
        if (inFileInputStream != null) {
            readFileToSetWithFileInputStream("included", this.includesFile, inFileInputStream, newIncludes);
            switchIncludes = true;
        }
        if (exFileInputStream != null) {
            readFileToSetWithFileInputStream("excluded", this.excludesFile, exFileInputStream, newExcludes);
            switchExcludes = true;
        }
        if (switchIncludes) {
            this.includes = newIncludes;
        }
        if (switchExcludes) {
            this.excludes = newExcludes;
        }
    }
    
    public synchronized Set<String> getHosts() {
        return this.includes;
    }
    
    public synchronized Set<String> getExcludedHosts() {
        return this.excludes;
    }
    
    public synchronized void setIncludesFile(final String includesFile) {
        HostsFileReader.LOG.info("Setting the includes file to " + includesFile);
        this.includesFile = includesFile;
    }
    
    public synchronized void setExcludesFile(final String excludesFile) {
        HostsFileReader.LOG.info("Setting the excludes file to " + excludesFile);
        this.excludesFile = excludesFile;
    }
    
    public synchronized void updateFileNames(final String includesFile, final String excludesFile) {
        this.setIncludesFile(includesFile);
        this.setExcludesFile(excludesFile);
    }
    
    static {
        LOG = LogFactory.getLog(HostsFileReader.class);
    }
}
