// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.service;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class ServiceStateException extends RuntimeException
{
    private static final long serialVersionUID = 1110000352259232646L;
    
    public ServiceStateException(final String message) {
        super(message);
    }
    
    public ServiceStateException(final String message, final Throwable cause) {
        super(message, cause);
    }
    
    public ServiceStateException(final Throwable cause) {
        super(cause);
    }
    
    public static RuntimeException convert(final Throwable fault) {
        if (fault instanceof RuntimeException) {
            return (RuntimeException)fault;
        }
        return new ServiceStateException(fault);
    }
    
    public static RuntimeException convert(final String text, final Throwable fault) {
        if (fault instanceof RuntimeException) {
            return (RuntimeException)fault;
        }
        return new ServiceStateException(text, fault);
    }
}
