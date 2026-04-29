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
public abstract class JType
{
    JavaType javaType;
    CppType cppType;
    CType cType;
    
    static String toCamelCase(final String name) {
        final char firstChar = name.charAt(0);
        if (Character.isLowerCase(firstChar)) {
            return "" + Character.toUpperCase(firstChar) + name.substring(1);
        }
        return name;
    }
    
    abstract String getSignature();
    
    void setJavaType(final JavaType jType) {
        this.javaType = jType;
    }
    
    JavaType getJavaType() {
        return this.javaType;
    }
    
    void setCppType(final CppType cppType) {
        this.cppType = cppType;
    }
    
    CppType getCppType() {
        return this.cppType;
    }
    
    void setCType(final CType cType) {
        this.cType = cType;
    }
    
    CType getCType() {
        return this.cType;
    }
    
    abstract class JavaType
    {
        private String name;
        private String methodSuffix;
        private String wrapper;
        private String typeIDByteString;
        
        JavaType(final String javaname, final String suffix, final String wrapper, final String typeIDByteString) {
            this.name = javaname;
            this.methodSuffix = suffix;
            this.wrapper = wrapper;
            this.typeIDByteString = typeIDByteString;
        }
        
        void genDecl(final CodeBuffer cb, final String fname) {
            cb.append("private " + this.name + " " + fname + ";\n");
        }
        
        void genStaticTypeInfo(final CodeBuffer cb, final String fname) {
            cb.append("_rio_recTypeInfo.addField(\"" + fname + "\", " + this.getTypeIDObjectString() + ");\n");
        }
        
        abstract String getTypeIDObjectString();
        
        void genSetRTIFilter(final CodeBuffer cb, final Map<String, Integer> nestedStructMap) {
        }
        
        void genConstructorParam(final CodeBuffer cb, final String fname) {
            cb.append("final " + this.name + " " + fname);
        }
        
        void genGetSet(final CodeBuffer cb, final String fname) {
            cb.append("public " + this.name + " get" + JType.toCamelCase(fname) + "() {\n");
            cb.append("return " + fname + ";\n");
            cb.append("}\n");
            cb.append("public void set" + JType.toCamelCase(fname) + "(final " + this.name + " " + fname + ") {\n");
            cb.append("this." + fname + "=" + fname + ";\n");
            cb.append("}\n");
        }
        
        String getType() {
            return this.name;
        }
        
        String getWrapperType() {
            return this.wrapper;
        }
        
        String getMethodSuffix() {
            return this.methodSuffix;
        }
        
        String getTypeIDByteString() {
            return this.typeIDByteString;
        }
        
        void genWriteMethod(final CodeBuffer cb, final String fname, final String tag) {
            cb.append("_rio_a.write" + this.methodSuffix + "(" + fname + ",\"" + tag + "\");\n");
        }
        
        void genReadMethod(final CodeBuffer cb, final String fname, final String tag, final boolean decl) {
            if (decl) {
                cb.append(this.name + " " + fname + ";\n");
            }
            cb.append(fname + "=" + "_rio_a" + ".read" + this.methodSuffix + "(\"" + tag + "\");\n");
        }
        
        void genCompareTo(final CodeBuffer cb, final String fname, final String other) {
            cb.append("_rio_ret = (" + fname + " == " + other + ")? 0 :((" + fname + "<" + other + ")?-1:1);\n");
        }
        
        abstract void genCompareBytes(final CodeBuffer p0);
        
        abstract void genSlurpBytes(final CodeBuffer p0, final String p1, final String p2, final String p3);
        
        void genEquals(final CodeBuffer cb, final String fname, final String peer) {
            cb.append("_rio_ret = (" + fname + "==" + peer + ");\n");
        }
        
        void genHashCode(final CodeBuffer cb, final String fname) {
            cb.append("_rio_ret = (int)" + fname + ";\n");
        }
        
        void genConstructorSet(final CodeBuffer cb, final String fname) {
            cb.append("this." + fname + " = " + fname + ";\n");
        }
        
        void genClone(final CodeBuffer cb, final String fname) {
            cb.append("_rio_other." + fname + " = this." + fname + ";\n");
        }
    }
    
    abstract class CppType
    {
        private String name;
        
        CppType(final String cppname) {
            this.name = cppname;
        }
        
        void genDecl(final CodeBuffer cb, final String fname) {
            cb.append(this.name + " " + fname + ";\n");
        }
        
        void genStaticTypeInfo(final CodeBuffer cb, final String fname) {
            cb.append("p->addField(new ::std::string(\"" + fname + "\"), " + this.getTypeIDObjectString() + ");\n");
        }
        
        void genGetSet(final CodeBuffer cb, final String fname) {
            cb.append("virtual " + this.name + " get" + JType.toCamelCase(fname) + "() const {\n");
            cb.append("return " + fname + ";\n");
            cb.append("}\n");
            cb.append("virtual void set" + JType.toCamelCase(fname) + "(" + this.name + " m_) {\n");
            cb.append(fname + "=m_;\n");
            cb.append("}\n");
        }
        
        abstract String getTypeIDObjectString();
        
        void genSetRTIFilter(final CodeBuffer cb) {
        }
        
        String getType() {
            return this.name;
        }
    }
    
    class CType
    {
    }
}
