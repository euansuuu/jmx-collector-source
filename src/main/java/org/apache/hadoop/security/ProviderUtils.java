// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security;

import org.apache.hadoop.fs.Path;
import java.net.URI;

public class ProviderUtils
{
    public static Path unnestUri(final URI nestedUri) {
        final String[] parts = nestedUri.getAuthority().split("@", 2);
        final StringBuilder result = new StringBuilder(parts[0]);
        result.append("://");
        if (parts.length == 2) {
            result.append(parts[1]);
        }
        result.append(nestedUri.getPath());
        if (nestedUri.getQuery() != null) {
            result.append("?");
            result.append(nestedUri.getQuery());
        }
        if (nestedUri.getFragment() != null) {
            result.append("#");
            result.append(nestedUri.getFragment());
        }
        return new Path(result.toString());
    }
}
