// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.metrics2.filter;

import org.apache.hadoop.fs.GlobPattern;
import java.util.regex.Pattern;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Public
@InterfaceStability.Evolving
public class GlobFilter extends AbstractPatternFilter
{
    @Override
    protected Pattern compile(final String s) {
        return GlobPattern.compile(s);
    }
}
