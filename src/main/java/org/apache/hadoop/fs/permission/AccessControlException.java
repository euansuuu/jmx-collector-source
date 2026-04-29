// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs.permission;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import java.io.IOException;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class AccessControlException extends IOException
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
