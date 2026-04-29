// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.compiler;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class JBoolean extends JType
{
    public JBoolean() {
        this.setJavaType(new JavaBoolean());
        this.setCppType(new CppBoolean());
        this.setCType(new CType());
    }
    
    @Override
    String getSignature() {
        return "z";
    }
    
    class JavaBoolean extends JavaType
    {
        JavaBoolean() {
            super("boolean", "Bool", "Boolean", "TypeID.RIOType.BOOL");
        }
        
        @Override
        void genCompareTo(final CodeBuffer cb, final String fname, final String other) {
            cb.append("_rio_ret = (" + fname + " == " + other + ")? 0 : (" + fname + "?1:-1);\n");
        }
        
        @Override
        String getTypeIDObjectString() {
            return "org.apache.hadoop.record.meta.TypeID.BoolTypeID";
        }
        
        @Override
        void genHashCode(final CodeBuffer cb, final String fname) {
            cb.append("_rio_ret = (" + fname + ")?0:1;\n");
        }
        
        @Override
        void genSlurpBytes(final CodeBuffer cb, final String b, final String s, final String l) {
            cb.append("{\n");
            cb.append("if (" + l + "<1) {\n");
            cb.append("throw new java.io.IOException(\"Boolean is exactly 1 byte. Provided buffer is smaller.\");\n");
            cb.append("}\n");
            cb.append(s + "++; " + l + "--;\n");
            cb.append("}\n");
        }
        
        @Override
        void genCompareBytes(final CodeBuffer cb) {
            cb.append("{\n");
            cb.append("if (l1<1 || l2<1) {\n");
            cb.append("throw new java.io.IOException(\"Boolean is exactly 1 byte. Provided buffer is smaller.\");\n");
            cb.append("}\n");
            cb.append("if (b1[s1] != b2[s2]) {\n");
            cb.append("return (b1[s1]<b2[s2])? -1 : 0;\n");
            cb.append("}\n");
            cb.append("s1++; s2++; l1--; l2--;\n");
            cb.append("}\n");
        }
    }
    
    class CppBoolean extends CppType
    {
        CppBoolean() {
            super("bool");
        }
        
        @Override
        String getTypeIDObjectString() {
            return "new ::hadoop::TypeID(::hadoop::RIOTYPE_BOOL)";
        }
    }
}
