// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record.compiler;

import java.util.ArrayList;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class CodeBuffer
{
    private static ArrayList<Character> startMarkers;
    private static ArrayList<Character> endMarkers;
    private int level;
    private int numSpaces;
    private boolean firstChar;
    private StringBuffer sb;
    
    static void addMarkers(final char ch1, final char ch2) {
        CodeBuffer.startMarkers.add(ch1);
        CodeBuffer.endMarkers.add(ch2);
    }
    
    CodeBuffer() {
        this(2, "");
    }
    
    CodeBuffer(final String s) {
        this(2, s);
    }
    
    CodeBuffer(final int numSpaces, final String s) {
        this.level = 0;
        this.numSpaces = 2;
        this.firstChar = true;
        this.sb = new StringBuffer();
        this.numSpaces = numSpaces;
        this.append(s);
    }
    
    void append(final String s) {
        for (int length = s.length(), idx = 0; idx < length; ++idx) {
            final char ch = s.charAt(idx);
            this.append(ch);
        }
    }
    
    void append(final char ch) {
        if (CodeBuffer.endMarkers.contains(ch)) {
            --this.level;
        }
        if (this.firstChar) {
            for (int idx = 0; idx < this.level; ++idx) {
                for (int num = 0; num < this.numSpaces; ++num) {
                    this.rawAppend(' ');
                }
            }
        }
        this.rawAppend(ch);
        this.firstChar = false;
        if (CodeBuffer.startMarkers.contains(ch)) {
            ++this.level;
        }
        if (ch == '\n') {
            this.firstChar = true;
        }
    }
    
    private void rawAppend(final char ch) {
        this.sb.append(ch);
    }
    
    @Override
    public String toString() {
        return this.sb.toString();
    }
    
    static {
        CodeBuffer.startMarkers = new ArrayList<Character>();
        CodeBuffer.endMarkers = new ArrayList<Character>();
        addMarkers('{', '}');
        addMarkers('(', ')');
    }
}
