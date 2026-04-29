// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs.shell;

import org.apache.hadoop.fs.PathIsNotEmptyDirectoryException;
import org.apache.hadoop.fs.PathIsNotDirectoryException;
import java.io.FileNotFoundException;
import org.apache.hadoop.fs.Trash;
import org.apache.hadoop.fs.PathIOException;
import org.apache.hadoop.fs.PathIsDirectoryException;
import org.apache.hadoop.fs.PathNotFoundException;
import java.io.IOException;
import java.util.List;
import java.util.LinkedList;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Evolving
class Delete
{
    public static void registerCommands(final CommandFactory factory) {
        factory.addClass(Rm.class, "-rm");
        factory.addClass(Rmdir.class, "-rmdir");
        factory.addClass(Rmr.class, "-rmr");
        factory.addClass(Expunge.class, "-expunge");
    }
    
    public static class Rm extends FsCommand
    {
        public static final String NAME = "rm";
        public static final String USAGE = "[-f] [-r|-R] [-skipTrash] <src> ...";
        public static final String DESCRIPTION = "Delete all files that match the specified file pattern. Equivalent to the Unix command \"rm <src>\"\n-skipTrash: option bypasses trash, if enabled, and immediately deletes <src>\n-f: If the file does not exist, do not display a diagnostic message or modify the exit status to reflect an error.\n-[rR]:  Recursively deletes directories";
        private boolean skipTrash;
        private boolean deleteDirs;
        private boolean ignoreFNF;
        
        public Rm() {
            this.skipTrash = false;
            this.deleteDirs = false;
            this.ignoreFNF = false;
        }
        
        @Override
        protected void processOptions(final LinkedList<String> args) throws IOException {
            final CommandFormat cf = new CommandFormat(1, Integer.MAX_VALUE, new String[] { "f", "r", "R", "skipTrash" });
            cf.parse(args);
            this.ignoreFNF = cf.getOpt("f");
            this.deleteDirs = (cf.getOpt("r") || cf.getOpt("R"));
            this.skipTrash = cf.getOpt("skipTrash");
        }
        
        @Override
        protected List<PathData> expandArgument(final String arg) throws IOException {
            try {
                return super.expandArgument(arg);
            }
            catch (final PathNotFoundException e) {
                if (!this.ignoreFNF) {
                    throw e;
                }
                return new LinkedList<PathData>();
            }
        }
        
        @Override
        protected void processNonexistentPath(final PathData item) throws IOException {
            if (!this.ignoreFNF) {
                super.processNonexistentPath(item);
            }
        }
        
        @Override
        protected void processPath(final PathData item) throws IOException {
            if (item.stat.isDirectory() && !this.deleteDirs) {
                throw new PathIsDirectoryException(item.toString());
            }
            if (this.moveToTrash(item)) {
                return;
            }
            if (!item.fs.delete(item.path, this.deleteDirs)) {
                throw new PathIOException(item.toString());
            }
            this.out.println("Deleted " + item);
        }
        
        private boolean moveToTrash(final PathData item) throws IOException {
            boolean success = false;
            if (!this.skipTrash) {
                try {
                    success = Trash.moveToAppropriateTrash(item.fs, item.path, this.getConf());
                }
                catch (final FileNotFoundException fnfe) {
                    throw fnfe;
                }
                catch (final IOException ioe) {
                    String msg = ioe.getMessage();
                    if (ioe.getCause() != null) {
                        msg = msg + ": " + ioe.getCause().getMessage();
                    }
                    throw new IOException(msg + ". Consider using -skipTrash option", ioe);
                }
            }
            return success;
        }
    }
    
    static class Rmr extends Rm
    {
        public static final String NAME = "rmr";
        
        @Override
        protected void processOptions(final LinkedList<String> args) throws IOException {
            args.addFirst("-r");
            super.processOptions(args);
        }
        
        @Override
        public String getReplacementCommand() {
            return "rm -r";
        }
    }
    
    static class Rmdir extends FsCommand
    {
        public static final String NAME = "rmdir";
        public static final String USAGE = "[--ignore-fail-on-non-empty] <dir> ...";
        public static final String DESCRIPTION = "Removes the directory entry specified by each directory argument, provided it is empty.\n";
        private boolean ignoreNonEmpty;
        
        Rmdir() {
            this.ignoreNonEmpty = false;
        }
        
        @Override
        protected void processOptions(final LinkedList<String> args) throws IOException {
            final CommandFormat cf = new CommandFormat(1, Integer.MAX_VALUE, new String[] { "-ignore-fail-on-non-empty" });
            cf.parse(args);
            this.ignoreNonEmpty = cf.getOpt("-ignore-fail-on-non-empty");
        }
        
        @Override
        protected void processPath(final PathData item) throws IOException {
            if (!item.stat.isDirectory()) {
                throw new PathIsNotDirectoryException(item.toString());
            }
            if (item.fs.listStatus(item.path).length == 0) {
                if (!item.fs.delete(item.path, false)) {
                    throw new PathIOException(item.toString());
                }
            }
            else if (!this.ignoreNonEmpty) {
                throw new PathIsNotEmptyDirectoryException(item.toString());
            }
        }
    }
    
    static class Expunge extends FsCommand
    {
        public static final String NAME = "expunge";
        public static final String USAGE = "";
        public static final String DESCRIPTION = "Delete files from the trash that are older than the retention threshold";
        
        @Override
        protected void processOptions(final LinkedList<String> args) throws IOException {
            final CommandFormat cf = new CommandFormat(0, 0, new String[0]);
            cf.parse(args);
        }
        
        @Override
        protected void processArguments(final LinkedList<PathData> args) throws IOException {
            final Trash trash = new Trash(this.getConf());
            trash.expunge();
            trash.checkpoint();
        }
    }
}
