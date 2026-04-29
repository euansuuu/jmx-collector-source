// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.compiler;

import java.io.IOException;
import java.util.Iterator;
import java.util.ArrayList;

class JavaGenerator extends CodeGenerator
{
    @Override
    void genCode(final String name, final ArrayList<JFile> ilist, final ArrayList<JRecord> rlist, final String destDir, final ArrayList<String> options) throws IOException {
        for (final JRecord rec : rlist) {
            rec.genJavaCode(destDir, options);
        }
    }
}
