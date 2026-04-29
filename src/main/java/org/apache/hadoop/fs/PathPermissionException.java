// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

public class PathPermissionException extends PathIOException
{
    static final long serialVersionUID = 0L;
    
    public PathPermissionException(final String path) {
        super(path, "Operation not permitted");
    }
}
