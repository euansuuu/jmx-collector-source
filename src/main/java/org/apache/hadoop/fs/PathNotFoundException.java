// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

public class PathNotFoundException extends PathIOException
{
    static final long serialVersionUID = 0L;
    
    public PathNotFoundException(final String path) {
        super(path, "No such file or directory");
    }
}
