// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import com.google.common.collect.Interners;
import com.google.common.collect.Interner;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Stable
public class StringInterner
{
    private static final Interner<String> strongInterner;
    private static final Interner<String> weakInterner;
    
    public static String strongIntern(final String sample) {
        if (sample == null) {
            return null;
        }
        return StringInterner.strongInterner.intern(sample);
    }
    
    public static String weakIntern(final String sample) {
        if (sample == null) {
            return null;
        }
        return StringInterner.weakInterner.intern(sample);
    }
    
    static {
        strongInterner = Interners.newStrongInterner();
        weakInterner = Interners.newWeakInterner();
    }
}
