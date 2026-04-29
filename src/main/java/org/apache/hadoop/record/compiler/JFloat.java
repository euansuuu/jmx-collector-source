// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.compiler;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class JFloat extends JType
{
    public JFloat() {
        this.setJavaType(new JavaFloat());
        this.setCppType(new CppFloat());
        this.setCType(new CType());
    }
    
    @Override
    String getSignature() {
        return "f";
    }
    
    class JavaFloat extends JavaType
    {
        JavaFloat() {
            super("float", "Float", "Float", "TypeID.RIOType.FLOAT");
        }
        
        @Override
        String getTypeIDObjectString() {
            return "org.apache.hadoop.record.meta.TypeID.FloatTypeID";
        }
        
        @Override
        void genHashCode(final CodeBuffer cb, final String fname) {
            cb.append("_rio_ret = Float.floatToIntBits(" + fname + ");\n");
        }
        
        @Override
        void genSlurpBytes(final CodeBuffer cb, final String b, final String s, final String l) {
            cb.append("{\n");
            cb.append("if (" + l + "<4) {\n");
            cb.append("throw new java.io.IOException(\"Float is exactly 4 bytes. Provided buffer is smaller.\");\n");
            cb.append("}\n");
            cb.append(s + "+=4; " + l + "-=4;\n");
            cb.append("}\n");
        }
        
        @Override
        void genCompareBytes(final CodeBuffer cb) {
            cb.append("{\n");
            cb.append("if (l1<4 || l2<4) {\n");
            cb.append("throw new java.io.IOException(\"Float is exactly 4 bytes. Provided buffer is smaller.\");\n");
            cb.append("}\n");
            cb.append("float f1 = org.apache.hadoop.record.Utils.readFloat(b1, s1);\n");
            cb.append("float f2 = org.apache.hadoop.record.Utils.readFloat(b2, s2);\n");
            cb.append("if (f1 != f2) {\n");
            cb.append("return ((f1-f2) < 0) ? -1 : 0;\n");
            cb.append("}\n");
            cb.append("s1+=4; s2+=4; l1-=4; l2-=4;\n");
            cb.append("}\n");
        }
    }
    
    class CppFloat extends CppType
    {
        CppFloat() {
            super("float");
        }
        
        @Override
        String getTypeIDObjectString() {
            return "new ::hadoop::TypeID(::hadoop::RIOTYPE_FLOAT)";
        }
    }
}
