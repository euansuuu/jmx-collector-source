// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security.authorize;

import java.io.PrintWriter;
import java.io.PrintStream;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.security.AccessControlException;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce", "YARN" })
@InterfaceStability.Evolving
public class AuthorizationException extends AccessControlException
{
    private static final long serialVersionUID = 1L;
    private static StackTraceElement[] stackTrace;
    
    public AuthorizationException() {
    }
    
    public AuthorizationException(final String message) {
        super(message);
    }
    
    public AuthorizationException(final Throwable cause) {
        super(cause);
    }
    
    @Override
    public StackTraceElement[] getStackTrace() {
        return AuthorizationException.stackTrace;
    }
    
    @Override
    public void printStackTrace() {
    }
    
    @Override
    public void printStackTrace(final PrintStream s) {
    }
    
    @Override
    public void printStackTrace(final PrintWriter s) {
    }
    
    static {
        AuthorizationException.stackTrace = new StackTraceElement[0];
    }
}
