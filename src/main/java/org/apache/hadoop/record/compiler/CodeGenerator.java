// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.compiler;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;

abstract class CodeGenerator
{
    private static HashMap<String, CodeGenerator> generators;
    
    static void register(final String lang, final CodeGenerator gen) {
        CodeGenerator.generators.put(lang, gen);
    }
    
    static CodeGenerator get(final String lang) {
        return CodeGenerator.generators.get(lang);
    }
    
    abstract void genCode(final String p0, final ArrayList<JFile> p1, final ArrayList<JRecord> p2, final String p3, final ArrayList<String> p4) throws IOException;
    
    static {
        CodeGenerator.generators = new HashMap<String, CodeGenerator>();
        register("c", new CGenerator());
        register("c++", new CppGenerator());
        register("java", new JavaGenerator());
    }
}
