// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.compiler;

import java.io.IOException;
import java.util.ArrayList;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class JFile
{
    private String mName;
    private ArrayList<JFile> mInclFiles;
    private ArrayList<JRecord> mRecords;
    
    public JFile(final String name, final ArrayList<JFile> inclFiles, final ArrayList<JRecord> recList) {
        this.mName = name;
        this.mInclFiles = inclFiles;
        this.mRecords = recList;
    }
    
    String getName() {
        final int idx = this.mName.lastIndexOf(47);
        return (idx > 0) ? this.mName.substring(idx) : this.mName;
    }
    
    public int genCode(final String language, final String destDir, final ArrayList<String> options) throws IOException {
        final CodeGenerator gen = CodeGenerator.get(language);
        if (gen != null) {
            gen.genCode(this.mName, this.mInclFiles, this.mRecords, destDir, options);
            return 0;
        }
        System.err.println("Cannnot recognize language:" + language);
        return 1;
    }
}
