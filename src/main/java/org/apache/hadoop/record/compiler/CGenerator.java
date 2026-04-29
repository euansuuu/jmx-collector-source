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

class CGenerator extends CodeGenerator
{
    @Override
    void genCode(String name, final ArrayList<JFile> ilist, final ArrayList<JRecord> rlist, final String destDir, final ArrayList<String> options) throws IOException {
        name = new File(destDir, new File(name).getName()).getAbsolutePath();
        final FileWriter cc = new FileWriter(name + ".c");
        try {
            final FileWriter hh = new FileWriter(name + ".h");
            try {
                hh.write("#ifndef __" + StringUtils.toUpperCase(name).replace('.', '_') + "__\n");
                hh.write("#define __" + StringUtils.toUpperCase(name).replace('.', '_') + "__\n");
                hh.write("#include \"recordio.h\"\n");
                final Iterator<JFile> iter = ilist.iterator();
                while (iter.hasNext()) {
                    hh.write("#include \"" + iter.next().getName() + ".h\"\n");
                }
                cc.write("#include \"" + name + ".h\"\n");
                hh.write("#endif //" + StringUtils.toUpperCase(name).replace('.', '_') + "__\n");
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
