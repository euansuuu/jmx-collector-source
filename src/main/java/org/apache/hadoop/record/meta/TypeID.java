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
public class TypeID
{
    public static final TypeID BoolTypeID;
    public static final TypeID BufferTypeID;
    public static final TypeID ByteTypeID;
    public static final TypeID DoubleTypeID;
    public static final TypeID FloatTypeID;
    public static final TypeID IntTypeID;
    public static final TypeID LongTypeID;
    public static final TypeID StringTypeID;
    protected byte typeVal;
    
    TypeID(final byte typeVal) {
        this.typeVal = typeVal;
    }
    
    public byte getTypeVal() {
        return this.typeVal;
    }
    
    void write(final RecordOutput rout, final String tag) throws IOException {
        rout.writeByte(this.typeVal, tag);
    }
    
    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null) {
            return false;
        }
        if (this.getClass() != o.getClass()) {
            return false;
        }
        final TypeID oTypeID = (TypeID)o;
        return this.typeVal == oTypeID.typeVal;
    }
    
    @Override
    public int hashCode() {
        return 629 + this.typeVal;
    }
    
    static {
        BoolTypeID = new TypeID((byte)1);
        BufferTypeID = new TypeID((byte)2);
        ByteTypeID = new TypeID((byte)3);
        DoubleTypeID = new TypeID((byte)4);
        FloatTypeID = new TypeID((byte)5);
        IntTypeID = new TypeID((byte)6);
        LongTypeID = new TypeID((byte)7);
        StringTypeID = new TypeID((byte)9);
    }
    
    public static final class RIOType
    {
        public static final byte BOOL = 1;
        public static final byte BUFFER = 2;
        public static final byte BYTE = 3;
        public static final byte DOUBLE = 4;
        public static final byte FLOAT = 5;
        public static final byte INT = 6;
        public static final byte LONG = 7;
        public static final byte MAP = 8;
        public static final byte STRING = 9;
        public static final byte STRUCT = 10;
        public static final byte VECTOR = 11;
    }
}
