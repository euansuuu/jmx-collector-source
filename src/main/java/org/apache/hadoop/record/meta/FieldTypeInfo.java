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
public class FieldTypeInfo
{
    private String fieldID;
    private TypeID typeID;
    
    FieldTypeInfo(final String fieldID, final TypeID typeID) {
        this.fieldID = fieldID;
        this.typeID = typeID;
    }
    
    public TypeID getTypeID() {
        return this.typeID;
    }
    
    public String getFieldID() {
        return this.fieldID;
    }
    
    void write(final RecordOutput rout, final String tag) throws IOException {
        rout.writeString(this.fieldID, tag);
        this.typeID.write(rout, tag);
    }
    
    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FieldTypeInfo)) {
            return false;
        }
        final FieldTypeInfo fti = (FieldTypeInfo)o;
        return this.fieldID.equals(fti.fieldID) && this.typeID.equals(fti.typeID);
    }
    
    @Override
    public int hashCode() {
        return 629 + this.typeID.hashCode() + 629 + this.fieldID.hashCode();
    }
    
    public boolean equals(final FieldTypeInfo ti) {
        return this.fieldID.equals(ti.fieldID) && this.typeID.equals(ti.typeID);
    }
}
