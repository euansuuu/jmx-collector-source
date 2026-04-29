// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.io.retry;

import org.apache.hadoop.classification.InterfaceStability;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Retention;
import java.lang.annotation.Inherited;

@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.METHOD })
@InterfaceStability.Evolving
public @interface AtMostOnce {
}
