// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

public class PathAccessDeniedException extends PathIOException
{
    static final long serialVersionUID = 0L;
    
    public PathAccessDeniedException(final String path) {
        super(path, "Permission denied");
    }
}
