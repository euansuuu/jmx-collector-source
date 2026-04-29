// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.compiler;

import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class JDouble extends JType
{
    public JDouble() {
        this.setJavaType(new JavaDouble());
        this.setCppType(new CppDouble());
        this.setCType(new CType());
    }
    
    @Override
    String getSignature() {
        return "d";
    }
    
    class JavaDouble extends JavaType
    {
        JavaDouble() {
            super("double", "Double", "Double", "TypeID.RIOType.DOUBLE");
        }
        
        @Override
        String getTypeIDObjectString() {
            return "org.apache.hadoop.record.meta.TypeID.DoubleTypeID";
        }
        
        @Override
        void genHashCode(final CodeBuffer cb, final String fname) {
            final String tmp = "Double.doubleToLongBits(" + fname + ")";
            cb.append("_rio_ret = (int)(" + tmp + "^(" + tmp + ">>>32));\n");
        }
        
        @Override
        void genSlurpBytes(final CodeBuffer cb, final String b, final String s, final String l) {
            cb.append("{\n");
            cb.append("if (" + l + "<8) {\n");
            cb.append("throw new java.io.IOException(\"Double is exactly 8 bytes. Provided buffer is smaller.\");\n");
            cb.append("}\n");
            cb.append(s + "+=8; " + l + "-=8;\n");
            cb.append("}\n");
        }
        
        @Override
        void genCompareBytes(final CodeBuffer cb) {
            cb.append("{\n");
            cb.append("if (l1<8 || l2<8) {\n");
            cb.append("throw new java.io.IOException(\"Double is exactly 8 bytes. Provided buffer is smaller.\");\n");
            cb.append("}\n");
            cb.append("double d1 = org.apache.hadoop.record.Utils.readDouble(b1, s1);\n");
            cb.append("double d2 = org.apache.hadoop.record.Utils.readDouble(b2, s2);\n");
            cb.append("if (d1 != d2) {\n");
            cb.append("return ((d1-d2) < 0) ? -1 : 0;\n");
            cb.append("}\n");
            cb.append("s1+=8; s2+=8; l1-=8; l2-=8;\n");
            cb.append("}\n");
        }
    }
    
    class CppDouble extends CppType
    {
        CppDouble() {
            super("double");
        }
        
        @Override
        String getTypeIDObjectString() {
            return "new ::hadoop::TypeID(::hadoop::RIOTYPE_DOUBLE)";
        }
    }
}
