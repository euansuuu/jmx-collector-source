// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import java.io.IOException;

public class InvalidRequestException extends IOException
{
    static final long serialVersionUID = 0L;
    
    public InvalidRequestException(final String str) {
        super(str);
    }
}
