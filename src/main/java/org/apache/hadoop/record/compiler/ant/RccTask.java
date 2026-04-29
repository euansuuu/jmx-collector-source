// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.compiler.ant;

import org.apache.hadoop.record.compiler.generated.Rcc;
import org.apache.tools.ant.DirectoryScanner;
import org.apache.tools.ant.Project;
import org.apache.tools.ant.BuildException;
import org.apache.tools.ant.types.FileSet;
import java.util.ArrayList;
import java.io.File;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.tools.ant.Task;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class RccTask extends Task
{
    private String language;
    private File src;
    private File dest;
    private final ArrayList<FileSet> filesets;
    private boolean failOnError;
    
    public RccTask() {
        this.language = "java";
        this.dest = new File(".");
        this.filesets = new ArrayList<FileSet>();
        this.failOnError = true;
    }
    
    public void setLanguage(final String language) {
        this.language = language;
    }
    
    public void setFile(final File file) {
        this.src = file;
    }
    
    public void setFailonerror(final boolean flag) {
        this.failOnError = flag;
    }
    
    public void setDestdir(final File dir) {
        this.dest = dir;
    }
    
    public void addFileset(final FileSet set) {
        this.filesets.add(set);
    }
    
    public void execute() throws BuildException {
        if (this.src == null && this.filesets.size() == 0) {
            throw new BuildException("There must be a file attribute or a fileset child element");
        }
        if (this.src != null) {
            this.doCompile(this.src);
        }
        final Project myProject = this.getProject();
        for (int i = 0; i < this.filesets.size(); ++i) {
            final FileSet fs = this.filesets.get(i);
            final DirectoryScanner ds = fs.getDirectoryScanner(myProject);
            final File dir = fs.getDir(myProject);
            final String[] srcs = ds.getIncludedFiles();
            for (int j = 0; j < srcs.length; ++j) {
                this.doCompile(new File(dir, srcs[j]));
            }
        }
    }
    
    private void doCompile(final File file) throws BuildException {
        final String[] args = { "--language", this.language, "--destdir", this.dest.getPath(), file.getPath() };
        final int retVal = Rcc.driver(args);
        if (retVal != 0 && this.failOnError) {
            throw new BuildException("Hadoop record compiler returned error code " + retVal);
        }
    }
}
