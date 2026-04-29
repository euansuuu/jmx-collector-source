// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.meta;

import org.apache.hadoop.record.RecordInput;
import java.io.IOException;
import org.apache.hadoop.record.RecordOutput;
import java.util.Iterator;
import java.util.Collection;
import java.util.ArrayList;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class StructTypeID extends TypeID
{
    private ArrayList<FieldTypeInfo> typeInfos;
    
    StructTypeID() {
        super((byte)10);
        this.typeInfos = new ArrayList<FieldTypeInfo>();
    }
    
    public StructTypeID(final RecordTypeInfo rti) {
        super((byte)10);
        (this.typeInfos = new ArrayList<FieldTypeInfo>()).addAll(rti.getFieldTypeInfos());
    }
    
    void add(final FieldTypeInfo ti) {
        this.typeInfos.add(ti);
    }
    
    public Collection<FieldTypeInfo> getFieldTypeInfos() {
        return this.typeInfos;
    }
    
    StructTypeID findStruct(final String name) {
        for (final FieldTypeInfo ti : this.typeInfos) {
            if (0 == ti.getFieldID().compareTo(name) && ti.getTypeID().getTypeVal() == 10) {
                return (StructTypeID)ti.getTypeID();
            }
        }
        return null;
    }
    
    @Override
    void write(final RecordOutput rout, final String tag) throws IOException {
        rout.writeByte(this.typeVal, tag);
        this.writeRest(rout, tag);
    }
    
    void writeRest(final RecordOutput rout, final String tag) throws IOException {
        rout.writeInt(this.typeInfos.size(), tag);
        for (final FieldTypeInfo ti : this.typeInfos) {
            ti.write(rout, tag);
        }
    }
    
    void read(final RecordInput rin, final String tag) throws IOException {
        for (int numElems = rin.readInt(tag), i = 0; i < numElems; ++i) {
            this.typeInfos.add(this.genericReadTypeInfo(rin, tag));
        }
    }
    
    private FieldTypeInfo genericReadTypeInfo(final RecordInput rin, final String tag) throws IOException {
        final String fieldName = rin.readString(tag);
        final TypeID id = this.genericReadTypeID(rin, tag);
        return new FieldTypeInfo(fieldName, id);
    }
    
    private TypeID genericReadTypeID(final RecordInput rin, final String tag) throws IOException {
        final byte typeVal = rin.readByte(tag);
        switch (typeVal) {
            case 1: {
                return TypeID.BoolTypeID;
            }
            case 2: {
                return TypeID.BufferTypeID;
            }
            case 3: {
                return TypeID.ByteTypeID;
            }
            case 4: {
                return TypeID.DoubleTypeID;
            }
            case 5: {
                return TypeID.FloatTypeID;
            }
            case 6: {
                return TypeID.IntTypeID;
            }
            case 7: {
                return TypeID.LongTypeID;
            }
            case 8: {
                final TypeID tIDKey = this.genericReadTypeID(rin, tag);
                final TypeID tIDValue = this.genericReadTypeID(rin, tag);
                return new MapTypeID(tIDKey, tIDValue);
            }
            case 9: {
                return TypeID.StringTypeID;
            }
            case 10: {
                final StructTypeID stID = new StructTypeID();
                for (int numElems = rin.readInt(tag), i = 0; i < numElems; ++i) {
                    stID.add(this.genericReadTypeInfo(rin, tag));
                }
                return stID;
            }
            case 11: {
                final TypeID tID = this.genericReadTypeID(rin, tag);
                return new VectorTypeID(tID);
            }
            default: {
                throw new IOException("Unknown type read");
            }
        }
    }
    
    @Override
    public boolean equals(final Object o) {
        return super.equals(o);
    }
    
    @Override
    public int hashCode() {
        return super.hashCode();
    }
}
