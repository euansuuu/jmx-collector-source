// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.meta;

import java.util.Iterator;
import org.apache.hadoop.record.Index;
import java.io.IOException;
import org.apache.hadoop.record.RecordInput;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class Utils
{
    private Utils() {
    }
    
    public static void skip(final RecordInput rin, final String tag, final TypeID typeID) throws IOException {
        switch (typeID.typeVal) {
            case 1: {
                rin.readBool(tag);
                break;
            }
            case 2: {
                rin.readBuffer(tag);
                break;
            }
            case 3: {
                rin.readByte(tag);
                break;
            }
            case 4: {
                rin.readDouble(tag);
                break;
            }
            case 5: {
                rin.readFloat(tag);
                break;
            }
            case 6: {
                rin.readInt(tag);
                break;
            }
            case 7: {
                rin.readLong(tag);
                break;
            }
            case 8: {
                final Index midx1 = rin.startMap(tag);
                final MapTypeID mtID = (MapTypeID)typeID;
                while (!midx1.done()) {
                    skip(rin, tag, mtID.getKeyTypeID());
                    skip(rin, tag, mtID.getValueTypeID());
                    midx1.incr();
                }
                rin.endMap(tag);
                break;
            }
            case 9: {
                rin.readString(tag);
                break;
            }
            case 10: {
                rin.startRecord(tag);
                final StructTypeID stID = (StructTypeID)typeID;
                for (final FieldTypeInfo tInfo : stID.getFieldTypeInfos()) {
                    skip(rin, tag, tInfo.getTypeID());
                }
                rin.endRecord(tag);
                break;
            }
            case 11: {
                final Index vidx1 = rin.startVector(tag);
                final VectorTypeID vtID = (VectorTypeID)typeID;
                while (!vidx1.done()) {
                    skip(rin, tag, vtID.getElementTypeID());
                    vidx1.incr();
                }
                rin.endVector(tag);
                break;
            }
            default: {
                throw new IOException("Unknown typeID when skipping bytes");
            }
        }
    }
}
