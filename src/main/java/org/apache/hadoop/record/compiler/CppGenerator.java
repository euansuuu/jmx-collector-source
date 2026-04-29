// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.compiler;

import java.io.IOException;
import java.util.Iterator;
import org.apache.hadoop.util.StringUtils;
import java.io.FileWriter;
import java.io.File;
import java.util.ArrayList;

class CppGenerator extends CodeGenerator
{
    @Override
    void genCode(String name, final ArrayList<JFile> ilist, final ArrayList<JRecord> rlist, final String destDir, final ArrayList<String> options) throws IOException {
        name = new File(destDir, new File(name).getName()).getAbsolutePath();
        final FileWriter cc = new FileWriter(name + ".cc");
        try {
            final FileWriter hh = new FileWriter(name + ".hh");
            try {
                final String fileName = new File(name).getName();
                hh.write("#ifndef __" + StringUtils.toUpperCase(fileName).replace('.', '_') + "__\n");
                hh.write("#define __" + StringUtils.toUpperCase(fileName).replace('.', '_') + "__\n");
                hh.write("#include \"recordio.hh\"\n");
                hh.write("#include \"recordTypeInfo.hh\"\n");
                final Iterator<JFile> iter = ilist.iterator();
                while (iter.hasNext()) {
                    hh.write("#include \"" + iter.next().getName() + ".hh\"\n");
                }
                cc.write("#include \"" + fileName + ".hh\"\n");
                cc.write("#include \"utils.hh\"\n");
                final Iterator<JRecord> iter2 = rlist.iterator();
                while (iter2.hasNext()) {
                    iter2.next().genCppCode(hh, cc, options);
                }
                hh.write("#endif //" + StringUtils.toUpperCase(fileName).replace('.', '_') + "__\n");
            }
            finally {
                hh.close();
            }
        }
        finally {
            cc.close();
        }
    }
}
