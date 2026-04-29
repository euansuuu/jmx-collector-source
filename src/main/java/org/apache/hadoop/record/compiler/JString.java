// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.compiler;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class JString extends JCompType
{
    public JString() {
        this.setJavaType(new JavaString());
        this.setCppType(new CppString());
        this.setCType(new CCompType());
    }
    
    @Override
    String getSignature() {
        return "s";
    }
    
    class JavaString extends JavaCompType
    {
        JavaString() {
            super("String", "String", "String", "TypeID.RIOType.STRING");
        }
        
        @Override
        String getTypeIDObjectString() {
            return "org.apache.hadoop.record.meta.TypeID.StringTypeID";
        }
        
        @Override
        void genSlurpBytes(final CodeBuffer cb, final String b, final String s, final String l) {
            cb.append("{\n");
            cb.append("int i = org.apache.hadoop.record.Utils.readVInt(" + b + ", " + s + ");\n");
            cb.append("int z = org.apache.hadoop.record.Utils.getVIntSize(i);\n");
            cb.append(s + "+=(z+i); " + l + "-= (z+i);\n");
            cb.append("}\n");
        }
        
        @Override
        void genCompareBytes(final CodeBuffer cb) {
            cb.append("{\n");
            cb.append("int i1 = org.apache.hadoop.record.Utils.readVInt(b1, s1);\n");
            cb.append("int i2 = org.apache.hadoop.record.Utils.readVInt(b2, s2);\n");
            cb.append("int z1 = org.apache.hadoop.record.Utils.getVIntSize(i1);\n");
            cb.append("int z2 = org.apache.hadoop.record.Utils.getVIntSize(i2);\n");
            cb.append("s1+=z1; s2+=z2; l1-=z1; l2-=z2;\n");
            cb.append("int r1 = org.apache.hadoop.record.Utils.compareBytes(b1,s1,i1,b2,s2,i2);\n");
            cb.append("if (r1 != 0) { return (r1<0)?-1:0; }\n");
            cb.append("s1+=i1; s2+=i2; l1-=i1; l1-=i2;\n");
            cb.append("}\n");
        }
        
        @Override
        void genClone(final CodeBuffer cb, final String fname) {
            cb.append("_rio_other." + fname + " = this." + fname + ";\n");
        }
    }
    
    class CppString extends CppCompType
    {
        CppString() {
            super("::std::string");
        }
        
        @Override
        String getTypeIDObjectString() {
            return "new ::hadoop::TypeID(::hadoop::RIOTYPE_STRING)";
        }
    }
}
