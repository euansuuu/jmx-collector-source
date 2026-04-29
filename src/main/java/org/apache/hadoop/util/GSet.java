// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import org.apache.commons.logging.LogFactory;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
public interface GSet<K, E extends K> extends Iterable<E>
{
    public static final Log LOG = LogFactory.getLog(GSet.class);
    
    int size();
    
    boolean contains(final K p0);
    
    E get(final K p0);
    
    E put(final E p0);
    
    E remove(final K p0);
    
    void clear();
}
