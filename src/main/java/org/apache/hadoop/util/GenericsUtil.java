// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import java.lang.reflect.Array;
import java.util.List;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Unstable
public class GenericsUtil
{
    public static <T> Class<T> getClass(final T t) {
        final Class<T> clazz = (Class<T>)t.getClass();
        return clazz;
    }
    
    public static <T> T[] toArray(final Class<T> c, final List<T> list) {
        final T[] ta = (T[])Array.newInstance(c, list.size());
        for (int i = 0; i < list.size(); ++i) {
            ta[i] = list.get(i);
        }
        return ta;
    }
    
    public static <T> T[] toArray(final List<T> list) {
        return toArray((Class<T>)getClass((T)list.get(0)), list);
    }
}
