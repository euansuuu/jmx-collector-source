// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.compiler;

import java.util.Map;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class JVector extends JCompType
{
    private static int level;
    private JType type;
    
    private static String getId(final String id) {
        return id + getLevel();
    }
    
    private static String getLevel() {
        return Integer.toString(JVector.level);
    }
    
    private static void incrLevel() {
        ++JVector.level;
    }
    
    private static void decrLevel() {
        --JVector.level;
    }
    
    public JVector(final JType t) {
        this.type = t;
        this.setJavaType(new JavaVector(t.getJavaType()));
        this.setCppType(new CppVector(t.getCppType()));
        this.setCType(new CCompType());
    }
    
    @Override
    String getSignature() {
        return "[" + this.type.getSignature() + "]";
    }
    
    static {
        JVector.level = 0;
    }
    
    class JavaVector extends JavaCompType
    {
        private JavaType element;
        
        JavaVector(final JavaType t) {
            super("java.util.ArrayList<" + t.getWrapperType() + ">", "Vector", "java.util.ArrayList<" + t.getWrapperType() + ">", "TypeID.RIOType.VECTOR");
            this.element = t;
        }
        
        @Override
        String getTypeIDObjectString() {
            return "new org.apache.hadoop.record.meta.VectorTypeID(" + this.element.getTypeIDObjectString() + ")";
        }
        
        @Override
        void genSetRTIFilter(final CodeBuffer cb, final Map<String, Integer> nestedStructMap) {
            this.element.genSetRTIFilter(cb, nestedStructMap);
        }
        
        @Override
        void genCompareTo(final CodeBuffer cb, final String fname, final String other) {
            cb.append("{\n");
            incrLevel();
            cb.append("int " + getId("_rio_len1") + " = " + fname + ".size();\n");
            cb.append("int " + getId("_rio_len2") + " = " + other + ".size();\n");
            cb.append("for(int " + getId("_rio_vidx") + " = 0; " + getId("_rio_vidx") + "<" + getId("_rio_len1") + " && " + getId("_rio_vidx") + "<" + getId("_rio_len2") + "; " + getId("_rio_vidx") + "++) {\n");
            cb.append(this.element.getType() + " " + getId("_rio_e1") + " = " + fname + ".get(" + getId("_rio_vidx") + ");\n");
            cb.append(this.element.getType() + " " + getId("_rio_e2") + " = " + other + ".get(" + getId("_rio_vidx") + ");\n");
            this.element.genCompareTo(cb, getId("_rio_e1"), getId("_rio_e2"));
            cb.append("if (_rio_ret != 0) { return _rio_ret; }\n");
            cb.append("}\n");
            cb.append("_rio_ret = (" + getId("_rio_len1") + " - " + getId("_rio_len2") + ");\n");
            decrLevel();
            cb.append("}\n");
        }
        
        @Override
        void genReadMethod(final CodeBuffer cb, final String fname, final String tag, final boolean decl) {
            if (decl) {
                cb.append(this.getType() + " " + fname + ";\n");
            }
            cb.append("{\n");
            incrLevel();
            cb.append("org.apache.hadoop.record.Index " + getId("_rio_vidx") + " = " + "_rio_a" + ".startVector(\"" + tag + "\");\n");
            cb.append(fname + "=new " + this.getType() + "();\n");
            cb.append("for (; !" + getId("_rio_vidx") + ".done(); " + getId("_rio_vidx") + ".incr()) {\n");
            this.element.genReadMethod(cb, getId("_rio_e"), getId("_rio_e"), true);
            cb.append(fname + ".add(" + getId("_rio_e") + ");\n");
            cb.append("}\n");
            cb.append("_rio_a.endVector(\"" + tag + "\");\n");
            decrLevel();
            cb.append("}\n");
        }
        
        @Override
        void genWriteMethod(final CodeBuffer cb, final String fname, final String tag) {
            cb.append("{\n");
            incrLevel();
            cb.append("_rio_a.startVector(" + fname + ",\"" + tag + "\");\n");
            cb.append("int " + getId("_rio_len") + " = " + fname + ".size();\n");
            cb.append("for(int " + getId("_rio_vidx") + " = 0; " + getId("_rio_vidx") + "<" + getId("_rio_len") + "; " + getId("_rio_vidx") + "++) {\n");
            cb.append(this.element.getType() + " " + getId("_rio_e") + " = " + fname + ".get(" + getId("_rio_vidx") + ");\n");
            this.element.genWriteMethod(cb, getId("_rio_e"), getId("_rio_e"));
            cb.append("}\n");
            cb.append("_rio_a.endVector(" + fname + ",\"" + tag + "\");\n");
            cb.append("}\n");
            decrLevel();
        }
        
        @Override
        void genSlurpBytes(final CodeBuffer cb, final String b, final String s, final String l) {
            cb.append("{\n");
            incrLevel();
            cb.append("int " + getId("vi") + " = org.apache.hadoop.record.Utils.readVInt(" + b + ", " + s + ");\n");
            cb.append("int " + getId("vz") + " = org.apache.hadoop.record.Utils.getVIntSize(" + getId("vi") + ");\n");
            cb.append(s + "+=" + getId("vz") + "; " + l + "-=" + getId("vz") + ";\n");
            cb.append("for (int " + getId("vidx") + " = 0; " + getId("vidx") + " < " + getId("vi") + "; " + getId("vidx") + "++)");
            this.element.genSlurpBytes(cb, b, s, l);
            decrLevel();
            cb.append("}\n");
        }
        
        @Override
        void genCompareBytes(final CodeBuffer cb) {
            cb.append("{\n");
            incrLevel();
            cb.append("int " + getId("vi1") + " = org.apache.hadoop.record.Utils.readVInt(b1, s1);\n");
            cb.append("int " + getId("vi2") + " = org.apache.hadoop.record.Utils.readVInt(b2, s2);\n");
            cb.append("int " + getId("vz1") + " = org.apache.hadoop.record.Utils.getVIntSize(" + getId("vi1") + ");\n");
            cb.append("int " + getId("vz2") + " = org.apache.hadoop.record.Utils.getVIntSize(" + getId("vi2") + ");\n");
            cb.append("s1+=" + getId("vz1") + "; s2+=" + getId("vz2") + "; l1-=" + getId("vz1") + "; l2-=" + getId("vz2") + ";\n");
            cb.append("for (int " + getId("vidx") + " = 0; " + getId("vidx") + " < " + getId("vi1") + " && " + getId("vidx") + " < " + getId("vi2") + "; " + getId("vidx") + "++)");
            this.element.genCompareBytes(cb);
            cb.append("if (" + getId("vi1") + " != " + getId("vi2") + ") { return (" + getId("vi1") + "<" + getId("vi2") + ")?-1:0; }\n");
            decrLevel();
            cb.append("}\n");
        }
    }
    
    class CppVector extends CppCompType
    {
        private CppType element;
        
        CppVector(final CppType t) {
            super("::std::vector< " + t.getType() + " >");
            this.element = t;
        }
        
        @Override
        String getTypeIDObjectString() {
            return "new ::hadoop::VectorTypeID(" + this.element.getTypeIDObjectString() + ")";
        }
        
        @Override
        void genSetRTIFilter(final CodeBuffer cb) {
            this.element.genSetRTIFilter(cb);
        }
    }
}
