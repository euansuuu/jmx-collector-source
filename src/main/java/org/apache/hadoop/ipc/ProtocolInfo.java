// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.ipc;

import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Retention;

@Retention(RetentionPolicy.RUNTIME)
public @interface ProtocolInfo {
    String protocolName();
    
    long protocolVersion() default -1L;
}
