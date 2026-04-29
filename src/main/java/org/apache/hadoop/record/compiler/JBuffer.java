// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.compiler;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class JBuffer extends JCompType
{
    public JBuffer() {
        this.setJavaType(new JavaBuffer());
        this.setCppType(new CppBuffer());
        this.setCType(new CCompType());
    }
    
    @Override
    String getSignature() {
        return "B";
    }
    
    class JavaBuffer extends JavaCompType
    {
        JavaBuffer() {
            super("org.apache.hadoop.record.Buffer", "Buffer", "org.apache.hadoop.record.Buffer", "TypeID.RIOType.BUFFER");
        }
        
        @Override
        String getTypeIDObjectString() {
            return "org.apache.hadoop.record.meta.TypeID.BufferTypeID";
        }
        
        @Override
        void genCompareTo(final CodeBuffer cb, final String fname, final String other) {
            cb.append("_rio_ret = " + fname + ".compareTo(" + other + ");\n");
        }
        
        @Override
        void genEquals(final CodeBuffer cb, final String fname, final String peer) {
            cb.append("_rio_ret = " + fname + ".equals(" + peer + ");\n");
        }
        
        @Override
        void genHashCode(final CodeBuffer cb, final String fname) {
            cb.append("_rio_ret = " + fname + ".hashCode();\n");
        }
        
        @Override
        void genSlurpBytes(final CodeBuffer cb, final String b, final String s, final String l) {
            cb.append("{\n");
            cb.append("int i = org.apache.hadoop.record.Utils.readVInt(" + b + ", " + s + ");\n");
            cb.append("int z = org.apache.hadoop.record.Utils.getVIntSize(i);\n");
            cb.append(s + " += z+i; " + l + " -= (z+i);\n");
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
    }
    
    class CppBuffer extends CppCompType
    {
        CppBuffer() {
            super(" ::std::string");
        }
        
        @Override
        void genGetSet(final CodeBuffer cb, final String fname) {
            cb.append("virtual const " + this.getType() + "& get" + JType.toCamelCase(fname) + "() const {\n");
            cb.append("return " + fname + ";\n");
            cb.append("}\n");
            cb.append("virtual " + this.getType() + "& get" + JType.toCamelCase(fname) + "() {\n");
            cb.append("return " + fname + ";\n");
            cb.append("}\n");
        }
        
        @Override
        String getTypeIDObjectString() {
            return "new ::hadoop::TypeID(::hadoop::RIOTYPE_BUFFER)";
        }
    }
}
