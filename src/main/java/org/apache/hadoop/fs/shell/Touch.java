// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs.shell;

import org.apache.hadoop.fs.PathNotFoundException;
import java.io.IOException;
import org.apache.hadoop.fs.PathIOException;
import org.apache.hadoop.fs.PathIsDirectoryException;
import java.util.List;
import java.util.LinkedList;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Unstable
class Touch extends FsCommand
{
    public static void registerCommands(final CommandFactory factory) {
        factory.addClass(Touchz.class, "-touchz");
    }
    
    public static class Touchz extends Touch
    {
        public static final String NAME = "touchz";
        public static final String USAGE = "<path> ...";
        public static final String DESCRIPTION = "Creates a file of zero length at <path> with current time as the timestamp of that <path>. An error is returned if the file exists with non-zero length\n";
        
        @Override
        protected void processOptions(final LinkedList<String> args) {
            final CommandFormat cf = new CommandFormat(1, Integer.MAX_VALUE, new String[0]);
            cf.parse(args);
        }
        
        @Override
        protected void processPath(final PathData item) throws IOException {
            if (item.stat.isDirectory()) {
                throw new PathIsDirectoryException(item.toString());
            }
            if (item.stat.getLen() != 0L) {
                throw new PathIOException(item.toString(), "Not a zero-length file");
            }
            this.touchz(item);
        }
        
        @Override
        protected void processNonexistentPath(final PathData item) throws IOException {
            if (!item.parentExists()) {
                throw new PathNotFoundException(item.toString());
            }
            this.touchz(item);
        }
        
        private void touchz(final PathData item) throws IOException {
            item.fs.create(item.path).close();
        }
    }
}
