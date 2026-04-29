// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.meta;

import org.apache.hadoop.record.RecordInput;
import java.io.IOException;
import org.apache.hadoop.record.RecordOutput;
import java.util.Collection;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.record.Record;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class RecordTypeInfo extends Record
{
    private String name;
    StructTypeID sTid;
    
    public RecordTypeInfo() {
        this.sTid = new StructTypeID();
    }
    
    public RecordTypeInfo(final String name) {
        this.name = name;
        this.sTid = new StructTypeID();
    }
    
    private RecordTypeInfo(final String name, final StructTypeID stid) {
        this.sTid = stid;
        this.name = name;
    }
    
    public String getName() {
        return this.name;
    }
    
    public void setName(final String name) {
        this.name = name;
    }
    
    public void addField(final String fieldName, final TypeID tid) {
        this.sTid.getFieldTypeInfos().add(new FieldTypeInfo(fieldName, tid));
    }
    
    private void addAll(final Collection<FieldTypeInfo> tis) {
        this.sTid.getFieldTypeInfos().addAll(tis);
    }
    
    public Collection<FieldTypeInfo> getFieldTypeInfos() {
        return this.sTid.getFieldTypeInfos();
    }
    
    public RecordTypeInfo getNestedStructTypeInfo(final String name) {
        final StructTypeID stid = this.sTid.findStruct(name);
        if (null == stid) {
            return null;
        }
        return new RecordTypeInfo(name, stid);
    }
    
    @Override
    public void serialize(final RecordOutput rout, final String tag) throws IOException {
        rout.startRecord(this, tag);
        rout.writeString(this.name, tag);
        this.sTid.writeRest(rout, tag);
        rout.endRecord(this, tag);
    }
    
    @Override
    public void deserialize(final RecordInput rin, final String tag) throws IOException {
        rin.startRecord(tag);
        this.name = rin.readString(tag);
        this.sTid.read(rin, tag);
        rin.endRecord(tag);
    }
    
    @Override
    public int compareTo(final Object peer_) throws ClassCastException {
        if (!(peer_ instanceof RecordTypeInfo)) {
            throw new ClassCastException("Comparing different types of records.");
        }
        throw new UnsupportedOperationException("compareTo() is not supported");
    }
}
