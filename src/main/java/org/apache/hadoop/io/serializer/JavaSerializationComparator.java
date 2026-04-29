// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.io.serializer;

import java.io.IOException;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import java.io.Serializable;

@InterfaceAudience.Public
@InterfaceStability.Unstable
public class JavaSerializationComparator<T extends Serializable & Comparable<T>> extends DeserializerComparator<T>
{
    @InterfaceAudience.Private
    public JavaSerializationComparator() throws IOException {
        super(new JavaSerialization.JavaSerializationDeserializer());
    }
    
    @InterfaceAudience.Private
    @Override
    public int compare(final T o1, final T o2) {
        return o1.compareTo(o2);
    }
}
