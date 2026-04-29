// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.compiler;

@Deprecated
abstract class JCompType extends JType
{
    abstract class JavaCompType extends JavaType
    {
        JavaCompType(final String type, final String suffix, final String wrapper, final String typeIDByteString) {
            super(type, suffix, wrapper, typeIDByteString);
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
        void genClone(final CodeBuffer cb, final String fname) {
            cb.append("_rio_other." + fname + " = (" + this.getType() + ") this." + fname + ".clone();\n");
        }
    }
    
    abstract class CppCompType extends CppType
    {
        CppCompType(final String type) {
            super(type);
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
    }
    
    class CCompType extends CType
    {
    }
}
