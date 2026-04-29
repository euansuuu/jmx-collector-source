// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Evolving
public class AccessControlException extends org.apache.hadoop.fs.permission.AccessControlException
{
    private static final long serialVersionUID = 1L;
    
    public AccessControlException() {
        super("Permission denied.");
    }
    
    public AccessControlException(final String s) {
        super(s);
    }
    
    public AccessControlException(final Throwable cause) {
        super(cause);
    }
}
