// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs.shell;

import org.apache.hadoop.fs.FileStatus;
import java.util.Date;
import java.io.IOException;
import java.util.List;
import java.util.LinkedList;
import org.apache.hadoop.util.StringUtils;
import java.text.SimpleDateFormat;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Unstable
class Ls extends FsCommand
{
    public static final String NAME = "ls";
    public static final String USAGE = "[-d] [-h] [-R] [<path> ...]";
    public static final String DESCRIPTION = "List the contents that match the specified file pattern. If path is not specified, the contents of /user/<currentUser> will be listed. Directory entries are of the form:\n\tpermissions - userId groupId sizeOfDirectory(in bytes) modificationDate(yyyy-MM-dd HH:mm) directoryName\n\nand file entries are of the form:\n\tpermissions numberOfReplicas userId groupId sizeOfFile(in bytes) modificationDate(yyyy-MM-dd HH:mm) fileName\n-d:  Directories are listed as plain files.\n-h:  Formats the sizes of files in a human-readable fashion rather than a number of bytes.\n-R:  Recursively list the contents of directories.";
    protected final SimpleDateFormat dateFormat;
    protected int maxRepl;
    protected int maxLen;
    protected int maxOwner;
    protected int maxGroup;
    protected String lineFormat;
    protected boolean dirRecurse;
    protected boolean humanReadable;
    
    Ls() {
        this.dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        this.maxRepl = 3;
        this.maxLen = 10;
        this.maxOwner = 0;
        this.maxGroup = 0;
        this.humanReadable = false;
    }
    
    public static void registerCommands(final CommandFactory factory) {
        factory.addClass(Ls.class, "-ls");
        factory.addClass(Lsr.class, "-lsr");
    }
    
    protected String formatSize(final long size) {
        return this.humanReadable ? StringUtils.TraditionalBinaryPrefix.long2String(size, "", 1) : String.valueOf(size);
    }
    
    @Override
    protected void processOptions(final LinkedList<String> args) throws IOException {
        final CommandFormat cf = new CommandFormat(0, Integer.MAX_VALUE, new String[] { "d", "h", "R" });
        cf.parse(args);
        this.dirRecurse = !cf.getOpt("d");
        this.setRecursive(cf.getOpt("R") && this.dirRecurse);
        this.humanReadable = cf.getOpt("h");
        if (args.isEmpty()) {
            args.add(".");
        }
    }
    
    @Override
    protected void processPathArgument(final PathData item) throws IOException {
        if (this.dirRecurse && item.stat.isDirectory()) {
            this.recursePath(item);
        }
        else {
            super.processPathArgument(item);
        }
    }
    
    @Override
    protected void processPaths(final PathData parent, final PathData... items) throws IOException {
        if (parent != null && !this.isRecursive() && items.length != 0) {
            this.out.println("Found " + items.length + " items");
        }
        this.adjustColumnWidths(items);
        super.processPaths(parent, items);
    }
    
    @Override
    protected void processPath(final PathData item) throws IOException {
        final FileStatus stat = item.stat;
        final String line = String.format(this.lineFormat, stat.isDirectory() ? "d" : "-", stat.getPermission() + (stat.getPermission().getAclBit() ? "+" : " "), stat.isFile() ? Short.valueOf(stat.getReplication()) : "-", stat.getOwner(), stat.getGroup(), this.formatSize(stat.getLen()), this.dateFormat.format(new Date(stat.getModificationTime())), item);
        this.out.println(line);
    }
    
    private void adjustColumnWidths(final PathData[] items) {
        for (final PathData item : items) {
            final FileStatus stat = item.stat;
            this.maxRepl = this.maxLength(this.maxRepl, stat.getReplication());
            this.maxLen = this.maxLength(this.maxLen, stat.getLen());
            this.maxOwner = this.maxLength(this.maxOwner, stat.getOwner());
            this.maxGroup = this.maxLength(this.maxGroup, stat.getGroup());
        }
        final StringBuilder fmt = new StringBuilder();
        fmt.append("%s%s");
        fmt.append("%" + this.maxRepl + "s ");
        fmt.append((this.maxOwner > 0) ? ("%-" + this.maxOwner + "s ") : "%s");
        fmt.append((this.maxGroup > 0) ? ("%-" + this.maxGroup + "s ") : "%s");
        fmt.append("%" + this.maxLen + "s ");
        fmt.append("%s %s");
        this.lineFormat = fmt.toString();
    }
    
    private int maxLength(final int n, final Object value) {
        return Math.max(n, (value != null) ? String.valueOf(value).length() : 0);
    }
    
    public static class Lsr extends Ls
    {
        public static final String NAME = "lsr";
        
        @Override
        protected void processOptions(final LinkedList<String> args) throws IOException {
            args.addFirst("-R");
            super.processOptions(args);
        }
        
        @Override
        public String getReplacementCommand() {
            return "ls -R";
        }
    }
}
