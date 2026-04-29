// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.meta;

import java.io.IOException;
import org.apache.hadoop.record.RecordOutput;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class VectorTypeID extends TypeID
{
    private TypeID typeIDElement;
    
    public VectorTypeID(final TypeID typeIDElement) {
        super((byte)11);
        this.typeIDElement = typeIDElement;
    }
    
    public TypeID getElementTypeID() {
        return this.typeIDElement;
    }
    
    @Override
    void write(final RecordOutput rout, final String tag) throws IOException {
        rout.writeByte(this.typeVal, tag);
        this.typeIDElement.write(rout, tag);
    }
    
    @Override
    public boolean equals(final Object o) {
        if (!super.equals(o)) {
            return false;
        }
        final VectorTypeID vti = (VectorTypeID)o;
        return this.typeIDElement.equals(vti.typeIDElement);
    }
    
    @Override
    public int hashCode() {
        return 629 + this.typeIDElement.hashCode();
    }
}
