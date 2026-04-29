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
public class MapTypeID extends TypeID
{
    private TypeID typeIDKey;
    private TypeID typeIDValue;
    
    public MapTypeID(final TypeID typeIDKey, final TypeID typeIDValue) {
        super((byte)8);
        this.typeIDKey = typeIDKey;
        this.typeIDValue = typeIDValue;
    }
    
    public TypeID getKeyTypeID() {
        return this.typeIDKey;
    }
    
    public TypeID getValueTypeID() {
        return this.typeIDValue;
    }
    
    @Override
    void write(final RecordOutput rout, final String tag) throws IOException {
        rout.writeByte(this.typeVal, tag);
        this.typeIDKey.write(rout, tag);
        this.typeIDValue.write(rout, tag);
    }
    
    @Override
    public boolean equals(final Object o) {
        if (!super.equals(o)) {
            return false;
        }
        final MapTypeID mti = (MapTypeID)o;
        return this.typeIDKey.equals(mti.typeIDKey) && this.typeIDValue.equals(mti.typeIDValue);
    }
    
    @Override
    public int hashCode() {
        return 629 + this.typeIDKey.hashCode() + 629 + this.typeIDValue.hashCode();
    }
}
