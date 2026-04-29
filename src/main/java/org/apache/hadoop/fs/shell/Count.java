// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs.shell;

import java.io.IOException;
import org.apache.hadoop.fs.ContentSummary;
import java.util.List;
import java.util.LinkedList;
import java.util.Arrays;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Evolving
public class Count extends FsCommand
{
    private static final String OPTION_QUOTA = "q";
    private static final String OPTION_HUMAN = "h";
    public static final String NAME = "count";
    public static final String USAGE = "[-q] [-h] <path> ...";
    public static final String DESCRIPTION = "Count the number of directories, files and bytes under the paths\nthat match the specified file pattern.  The output columns are:\nDIR_COUNT FILE_COUNT CONTENT_SIZE FILE_NAME or\nQUOTA REMAINING_QUOTA SPACE_QUOTA REMAINING_SPACE_QUOTA \n      DIR_COUNT FILE_COUNT CONTENT_SIZE FILE_NAME\nThe -h option shows file sizes in human readable format.";
    private boolean showQuotas;
    private boolean humanReadable;
    
    public static void registerCommands(final CommandFactory factory) {
        factory.addClass(Count.class, "-count");
    }
    
    public Count() {
    }
    
    @Deprecated
    public Count(final String[] cmd, final int pos, final Configuration conf) {
        super(conf);
        this.args = Arrays.copyOfRange(cmd, pos, cmd.length);
    }
    
    @Override
    protected void processOptions(final LinkedList<String> args) {
        final CommandFormat cf = new CommandFormat(1, Integer.MAX_VALUE, new String[] { "q", "h" });
        cf.parse(args);
        if (args.isEmpty()) {
            args.add(".");
        }
        this.showQuotas = cf.getOpt("q");
        this.humanReadable = cf.getOpt("h");
    }
    
    @Override
    protected void processPath(final PathData src) throws IOException {
        final ContentSummary summary = src.fs.getContentSummary(src.path);
        this.out.println(summary.toString(this.showQuotas, this.isHumanReadable()) + src);
    }
    
    @InterfaceAudience.Private
    boolean isShowQuotas() {
        return this.showQuotas;
    }
    
    @InterfaceAudience.Private
    boolean isHumanReadable() {
        return this.humanReadable;
    }
}
