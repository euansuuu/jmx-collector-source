// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs.shell;

import java.util.Iterator;
import java.io.PrintStream;
import java.util.ArrayList;
import org.apache.hadoop.fs.FsStatus;
import java.io.IOException;
import java.util.List;
import java.util.LinkedList;
import org.apache.hadoop.util.StringUtils;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Evolving
class FsUsage extends FsCommand
{
    protected boolean humanReadable;
    protected TableBuilder usagesTable;
    
    FsUsage() {
        this.humanReadable = false;
    }
    
    public static void registerCommands(final CommandFactory factory) {
        factory.addClass(Df.class, "-df");
        factory.addClass(Du.class, "-du");
        factory.addClass(Dus.class, "-dus");
    }
    
    protected String formatSize(final long size) {
        return this.humanReadable ? StringUtils.TraditionalBinaryPrefix.long2String(size, "", 1) : String.valueOf(size);
    }
    
    public static class Df extends FsUsage
    {
        public static final String NAME = "df";
        public static final String USAGE = "[-h] [<path> ...]";
        public static final String DESCRIPTION = "Shows the capacity, free and used space of the filesystem. If the filesystem has multiple partitions, and no path to a particular partition is specified, then the status of the root partitions will be shown.\n-h: Formats the sizes of files in a human-readable fashion rather than a number of bytes.";
        
        @Override
        protected void processOptions(final LinkedList<String> args) throws IOException {
            final CommandFormat cf = new CommandFormat(0, Integer.MAX_VALUE, new String[] { "h" });
            cf.parse(args);
            this.humanReadable = cf.getOpt("h");
            if (args.isEmpty()) {
                args.add("/");
            }
        }
        
        @Override
        protected void processArguments(final LinkedList<PathData> args) throws IOException {
            (this.usagesTable = new TableBuilder(new Object[] { "Filesystem", "Size", "Used", "Available", "Use%" })).setRightAlign(1, 2, 3, 4);
            super.processArguments(args);
            if (!this.usagesTable.isEmpty()) {
                this.usagesTable.printToStream(this.out);
            }
        }
        
        @Override
        protected void processPath(final PathData item) throws IOException {
            final FsStatus fsStats = item.fs.getStatus(item.path);
            final long size = fsStats.getCapacity();
            final long used = fsStats.getUsed();
            final long free = fsStats.getRemaining();
            this.usagesTable.addRow(item.fs.getUri(), this.formatSize(size), this.formatSize(used), this.formatSize(free), StringUtils.formatPercent(used / (double)size, 0));
        }
    }
    
    public static class Du extends FsUsage
    {
        public static final String NAME = "du";
        public static final String USAGE = "[-s] [-h] <path> ...";
        public static final String DESCRIPTION = "Show the amount of space, in bytes, used by the files that match the specified file pattern. The following flags are optional:\n-s: Rather than showing the size of each individual file that matches the pattern, shows the total (summary) size.\n-h: Formats the sizes of files in a human-readable fashion rather than a number of bytes.\n\nNote that, even without the -s option, this only shows size summaries one level deep into a directory.\n\nThe output is in the form \n\tsize\tname(full path)\n";
        protected boolean summary;
        
        public Du() {
            this.summary = false;
        }
        
        @Override
        protected void processOptions(final LinkedList<String> args) throws IOException {
            final CommandFormat cf = new CommandFormat(0, Integer.MAX_VALUE, new String[] { "h", "s" });
            cf.parse(args);
            this.humanReadable = cf.getOpt("h");
            this.summary = cf.getOpt("s");
            if (args.isEmpty()) {
                args.add(".");
            }
        }
        
        @Override
        protected void processPathArgument(final PathData item) throws IOException {
            this.usagesTable = new TableBuilder(2);
            if (!this.summary && item.stat.isDirectory()) {
                this.recursePath(item);
            }
            else {
                super.processPathArgument(item);
            }
            this.usagesTable.printToStream(this.out);
        }
        
        @Override
        protected void processPath(final PathData item) throws IOException {
            long length;
            if (item.stat.isDirectory()) {
                length = item.fs.getContentSummary(item.path).getLength();
            }
            else {
                length = item.stat.getLen();
            }
            this.usagesTable.addRow(this.formatSize(length), item);
        }
    }
    
    public static class Dus extends Du
    {
        public static final String NAME = "dus";
        
        @Override
        protected void processOptions(final LinkedList<String> args) throws IOException {
            args.addFirst("-s");
            super.processOptions(args);
        }
        
        @Override
        public String getReplacementCommand() {
            return "du -s";
        }
    }
    
    private static class TableBuilder
    {
        protected boolean hasHeader;
        protected List<String[]> rows;
        protected int[] widths;
        protected boolean[] rightAlign;
        
        public TableBuilder(final int columns) {
            this.hasHeader = false;
            this.rows = new ArrayList<String[]>();
            this.widths = new int[columns];
            this.rightAlign = new boolean[columns];
        }
        
        public TableBuilder(final Object... headers) {
            this(headers.length);
            this.addRow(headers);
            this.hasHeader = true;
        }
        
        public void setRightAlign(final int... indexes) {
            for (final int i : indexes) {
                this.rightAlign[i] = true;
            }
        }
        
        public void addRow(final Object... objects) {
            final String[] row = new String[this.widths.length];
            for (int col = 0; col < this.widths.length; ++col) {
                row[col] = String.valueOf(objects[col]);
                this.widths[col] = Math.max(this.widths[col], row[col].length());
            }
            this.rows.add(row);
        }
        
        public void printToStream(final PrintStream out) {
            if (this.isEmpty()) {
                return;
            }
            final StringBuilder fmt = new StringBuilder();
            for (int i = 0; i < this.widths.length; ++i) {
                if (fmt.length() != 0) {
                    fmt.append("  ");
                }
                if (this.rightAlign[i]) {
                    fmt.append("%" + this.widths[i] + "s");
                }
                else if (i != this.widths.length - 1) {
                    fmt.append("%-" + this.widths[i] + "s");
                }
                else {
                    fmt.append("%s");
                }
            }
            for (final Object[] row : this.rows) {
                out.println(String.format(fmt.toString(), row));
            }
        }
        
        public int size() {
            return this.rows.size() - (this.hasHeader ? 1 : 0);
        }
        
        public boolean isEmpty() {
            return this.size() == 0;
        }
    }
}
