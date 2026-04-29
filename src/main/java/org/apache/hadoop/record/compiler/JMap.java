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
public class JMap extends JCompType
{
    private static int level;
    private JType keyType;
    private JType valueType;
    
    private static String getLevel() {
        return Integer.toString(JMap.level);
    }
    
    private static void incrLevel() {
        ++JMap.level;
    }
    
    private static void decrLevel() {
        --JMap.level;
    }
    
    private static String getId(final String id) {
        return id + getLevel();
    }
    
    public JMap(final JType t1, final JType t2) {
        this.setJavaType(new JavaMap(t1.getJavaType(), t2.getJavaType()));
        this.setCppType(new CppMap(t1.getCppType(), t2.getCppType()));
        this.setCType(new CType());
        this.keyType = t1;
        this.valueType = t2;
    }
    
    @Override
    String getSignature() {
        return "{" + this.keyType.getSignature() + this.valueType.getSignature() + "}";
    }
    
    static {
        JMap.level = 0;
    }
    
    class JavaMap extends JavaCompType
    {
        JavaType key;
        JavaType value;
        
        JavaMap(final JavaType key, final JavaType value) {
            super("java.util.TreeMap<" + key.getWrapperType() + "," + value.getWrapperType() + ">", "Map", "java.util.TreeMap<" + key.getWrapperType() + "," + value.getWrapperType() + ">", "TypeID.RIOType.MAP");
            this.key = key;
            this.value = value;
        }
        
        @Override
        String getTypeIDObjectString() {
            return "new org.apache.hadoop.record.meta.MapTypeID(" + this.key.getTypeIDObjectString() + ", " + this.value.getTypeIDObjectString() + ")";
        }
        
        @Override
        void genSetRTIFilter(final CodeBuffer cb, final Map<String, Integer> nestedStructMap) {
            this.key.genSetRTIFilter(cb, nestedStructMap);
            this.value.genSetRTIFilter(cb, nestedStructMap);
        }
        
        @Override
        void genCompareTo(final CodeBuffer cb, final String fname, final String other) {
            final String setType = "java.util.Set<" + this.key.getWrapperType() + "> ";
            final String iterType = "java.util.Iterator<" + this.key.getWrapperType() + "> ";
            cb.append("{\n");
            cb.append(setType + getId("_rio_set1") + " = " + fname + ".keySet();\n");
            cb.append(setType + getId("_rio_set2") + " = " + other + ".keySet();\n");
            cb.append(iterType + getId("_rio_miter1") + " = " + getId("_rio_set1") + ".iterator();\n");
            cb.append(iterType + getId("_rio_miter2") + " = " + getId("_rio_set2") + ".iterator();\n");
            cb.append("for(; " + getId("_rio_miter1") + ".hasNext() && " + getId("_rio_miter2") + ".hasNext();) {\n");
            cb.append(this.key.getType() + " " + getId("_rio_k1") + " = " + getId("_rio_miter1") + ".next();\n");
            cb.append(this.key.getType() + " " + getId("_rio_k2") + " = " + getId("_rio_miter2") + ".next();\n");
            this.key.genCompareTo(cb, getId("_rio_k1"), getId("_rio_k2"));
            cb.append("if (_rio_ret != 0) { return _rio_ret; }\n");
            cb.append("}\n");
            cb.append("_rio_ret = (" + getId("_rio_set1") + ".size() - " + getId("_rio_set2") + ".size());\n");
            cb.append("}\n");
        }
        
        @Override
        void genReadMethod(final CodeBuffer cb, final String fname, final String tag, final boolean decl) {
            if (decl) {
                cb.append(this.getType() + " " + fname + ";\n");
            }
            cb.append("{\n");
            incrLevel();
            cb.append("org.apache.hadoop.record.Index " + getId("_rio_midx") + " = " + "_rio_a" + ".startMap(\"" + tag + "\");\n");
            cb.append(fname + "=new " + this.getType() + "();\n");
            cb.append("for (; !" + getId("_rio_midx") + ".done(); " + getId("_rio_midx") + ".incr()) {\n");
            this.key.genReadMethod(cb, getId("_rio_k"), getId("_rio_k"), true);
            this.value.genReadMethod(cb, getId("_rio_v"), getId("_rio_v"), true);
            cb.append(fname + ".put(" + getId("_rio_k") + "," + getId("_rio_v") + ");\n");
            cb.append("}\n");
            cb.append("_rio_a.endMap(\"" + tag + "\");\n");
            decrLevel();
            cb.append("}\n");
        }
        
        @Override
        void genWriteMethod(final CodeBuffer cb, final String fname, final String tag) {
            final String setType = "java.util.Set<java.util.Map.Entry<" + this.key.getWrapperType() + "," + this.value.getWrapperType() + ">> ";
            final String entryType = "java.util.Map.Entry<" + this.key.getWrapperType() + "," + this.value.getWrapperType() + "> ";
            final String iterType = "java.util.Iterator<java.util.Map.Entry<" + this.key.getWrapperType() + "," + this.value.getWrapperType() + ">> ";
            cb.append("{\n");
            incrLevel();
            cb.append("_rio_a.startMap(" + fname + ",\"" + tag + "\");\n");
            cb.append(setType + getId("_rio_es") + " = " + fname + ".entrySet();\n");
            cb.append("for(" + iterType + getId("_rio_midx") + " = " + getId("_rio_es") + ".iterator(); " + getId("_rio_midx") + ".hasNext();) {\n");
            cb.append(entryType + getId("_rio_me") + " = " + getId("_rio_midx") + ".next();\n");
            cb.append(this.key.getType() + " " + getId("_rio_k") + " = " + getId("_rio_me") + ".getKey();\n");
            cb.append(this.value.getType() + " " + getId("_rio_v") + " = " + getId("_rio_me") + ".getValue();\n");
            this.key.genWriteMethod(cb, getId("_rio_k"), getId("_rio_k"));
            this.value.genWriteMethod(cb, getId("_rio_v"), getId("_rio_v"));
            cb.append("}\n");
            cb.append("_rio_a.endMap(" + fname + ",\"" + tag + "\");\n");
            cb.append("}\n");
            decrLevel();
        }
        
        @Override
        void genSlurpBytes(final CodeBuffer cb, final String b, final String s, final String l) {
            cb.append("{\n");
            incrLevel();
            cb.append("int " + getId("mi") + " = org.apache.hadoop.record.Utils.readVInt(" + b + ", " + s + ");\n");
            cb.append("int " + getId("mz") + " = org.apache.hadoop.record.Utils.getVIntSize(" + getId("mi") + ");\n");
            cb.append(s + "+=" + getId("mz") + "; " + l + "-=" + getId("mz") + ";\n");
            cb.append("for (int " + getId("midx") + " = 0; " + getId("midx") + " < " + getId("mi") + "; " + getId("midx") + "++) {");
            this.key.genSlurpBytes(cb, b, s, l);
            this.value.genSlurpBytes(cb, b, s, l);
            cb.append("}\n");
            decrLevel();
            cb.append("}\n");
        }
        
        @Override
        void genCompareBytes(final CodeBuffer cb) {
            cb.append("{\n");
            incrLevel();
            cb.append("int " + getId("mi1") + " = org.apache.hadoop.record.Utils.readVInt(b1, s1);\n");
            cb.append("int " + getId("mi2") + " = org.apache.hadoop.record.Utils.readVInt(b2, s2);\n");
            cb.append("int " + getId("mz1") + " = org.apache.hadoop.record.Utils.getVIntSize(" + getId("mi1") + ");\n");
            cb.append("int " + getId("mz2") + " = org.apache.hadoop.record.Utils.getVIntSize(" + getId("mi2") + ");\n");
            cb.append("s1+=" + getId("mz1") + "; s2+=" + getId("mz2") + "; l1-=" + getId("mz1") + "; l2-=" + getId("mz2") + ";\n");
            cb.append("for (int " + getId("midx") + " = 0; " + getId("midx") + " < " + getId("mi1") + " && " + getId("midx") + " < " + getId("mi2") + "; " + getId("midx") + "++) {");
            this.key.genCompareBytes(cb);
            this.value.genSlurpBytes(cb, "b1", "s1", "l1");
            this.value.genSlurpBytes(cb, "b2", "s2", "l2");
            cb.append("}\n");
            cb.append("if (" + getId("mi1") + " != " + getId("mi2") + ") { return (" + getId("mi1") + "<" + getId("mi2") + ")?-1:0; }\n");
            decrLevel();
            cb.append("}\n");
        }
    }
    
    class CppMap extends CppCompType
    {
        CppType key;
        CppType value;
        
        CppMap(final CppType key, final CppType value) {
            super("::std::map< " + key.getType() + ", " + value.getType() + " >");
            this.key = key;
            this.value = value;
        }
        
        @Override
        String getTypeIDObjectString() {
            return "new ::hadoop::MapTypeID(" + this.key.getTypeIDObjectString() + ", " + this.value.getTypeIDObjectString() + ")";
        }
        
        @Override
        void genSetRTIFilter(final CodeBuffer cb) {
            this.key.genSetRTIFilter(cb);
            this.value.genSetRTIFilter(cb);
        }
    }
}
