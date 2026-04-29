// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.io;

import java.util.List;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import java.io.IOException;

@InterfaceAudience.Public
@InterfaceStability.Stable
public class MultipleIOException extends IOException
{
    private static final long serialVersionUID = 1L;
    private final List<IOException> exceptions;
    
    private MultipleIOException(final List<IOException> exceptions) {
        super(exceptions.size() + " exceptions " + exceptions);
        this.exceptions = exceptions;
    }
    
    public List<IOException> getExceptions() {
        return this.exceptions;
    }
    
    public static IOException createIOException(final List<IOException> exceptions) {
        if (exceptions == null || exceptions.isEmpty()) {
            return null;
        }
        if (exceptions.size() == 1) {
            return exceptions.get(0);
        }
        return new MultipleIOException(exceptions);
    }
}
