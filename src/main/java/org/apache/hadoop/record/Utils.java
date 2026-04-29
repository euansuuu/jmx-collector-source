// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record;

import org.apache.hadoop.io.WritableUtils;
import org.apache.hadoop.io.WritableComparator;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class Utils
{
    public static final char[] hexchars;
    private static final int B10;
    private static final int B110;
    private static final int B1110;
    private static final int B11110;
    private static final int B11;
    private static final int B111;
    private static final int B1111;
    private static final int B11111;
    
    private Utils() {
    }
    
    static String toXMLString(final String s) {
        final StringBuilder sb = new StringBuilder();
        for (int idx = 0; idx < s.length(); ++idx) {
            final char ch = s.charAt(idx);
            if (ch == '<') {
                sb.append("&lt;");
            }
            else if (ch == '&') {
                sb.append("&amp;");
            }
            else if (ch == '%') {
                sb.append("%0025");
            }
            else if (ch < ' ' || (ch > '\ud7ff' && ch < '\ue000') || ch > '\ufffd') {
                sb.append("%");
                sb.append(Utils.hexchars[(ch & '\uf000') >> 12]);
                sb.append(Utils.hexchars[(ch & '\u0f00') >> 8]);
                sb.append(Utils.hexchars[(ch & '\u00f0') >> 4]);
                sb.append(Utils.hexchars[ch & '\u000f']);
            }
            else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }
    
    private static int h2c(final char ch) {
        if (ch >= '0' && ch <= '9') {
            return ch - '0';
        }
        if (ch >= 'A' && ch <= 'F') {
            return ch - 'A' + 10;
        }
        if (ch >= 'a' && ch <= 'f') {
            return ch - 'a' + 10;
        }
        return 0;
    }
    
    static String fromXMLString(final String s) {
        final StringBuilder sb = new StringBuilder();
        int idx = 0;
        while (idx < s.length()) {
            final char ch = s.charAt(idx++);
            if (ch == '%') {
                final int ch2 = h2c(s.charAt(idx++)) << 12;
                final int ch3 = h2c(s.charAt(idx++)) << 8;
                final int ch4 = h2c(s.charAt(idx++)) << 4;
                final int ch5 = h2c(s.charAt(idx++));
                final char res = (char)(ch2 | ch3 | ch4 | ch5);
                sb.append(res);
            }
            else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }
    
    static String toCSVString(final String s) {
        final StringBuilder sb = new StringBuilder(s.length() + 1);
        sb.append('\'');
        for (int len = s.length(), i = 0; i < len; ++i) {
            final char c = s.charAt(i);
            switch (c) {
                case '\0': {
                    sb.append("%00");
                    break;
                }
                case '\n': {
                    sb.append("%0A");
                    break;
                }
                case '\r': {
                    sb.append("%0D");
                    break;
                }
                case ',': {
                    sb.append("%2C");
                    break;
                }
                case '}': {
                    sb.append("%7D");
                    break;
                }
                case '%': {
                    sb.append("%25");
                    break;
                }
                default: {
                    sb.append(c);
                    break;
                }
            }
        }
        return sb.toString();
    }
    
    static String fromCSVString(final String s) throws IOException {
        if (s.charAt(0) != '\'') {
            throw new IOException("Error deserializing string.");
        }
        final int len = s.length();
        final StringBuilder sb = new StringBuilder(len - 1);
        for (int i = 1; i < len; ++i) {
            final char c = s.charAt(i);
            if (c == '%') {
                final char ch1 = s.charAt(i + 1);
                final char ch2 = s.charAt(i + 2);
                i += 2;
                if (ch1 == '0' && ch2 == '0') {
                    sb.append('\0');
                }
                else if (ch1 == '0' && ch2 == 'A') {
                    sb.append('\n');
                }
                else if (ch1 == '0' && ch2 == 'D') {
                    sb.append('\r');
                }
                else if (ch1 == '2' && ch2 == 'C') {
                    sb.append(',');
                }
                else if (ch1 == '7' && ch2 == 'D') {
                    sb.append('}');
                }
                else {
                    if (ch1 != '2' || ch2 != '5') {
                        throw new IOException("Error deserializing string.");
                    }
                    sb.append('%');
                }
            }
            else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
    
    static String toXMLBuffer(final Buffer s) {
        return s.toString();
    }
    
    static Buffer fromXMLBuffer(final String s) throws IOException {
        if (s.length() == 0) {
            return new Buffer();
        }
        final int blen = s.length() / 2;
        final byte[] barr = new byte[blen];
        for (int idx = 0; idx < blen; ++idx) {
            final char c1 = s.charAt(2 * idx);
            final char c2 = s.charAt(2 * idx + 1);
            barr[idx] = (byte)Integer.parseInt("" + c1 + c2, 16);
        }
        return new Buffer(barr);
    }
    
    static String toCSVBuffer(final Buffer buf) {
        final StringBuilder sb = new StringBuilder("#");
        sb.append(buf.toString());
        return sb.toString();
    }
    
    static Buffer fromCSVBuffer(final String s) throws IOException {
        if (s.charAt(0) != '#') {
            throw new IOException("Error deserializing buffer.");
        }
        if (s.length() == 1) {
            return new Buffer();
        }
        final int blen = (s.length() - 1) / 2;
        final byte[] barr = new byte[blen];
        for (int idx = 0; idx < blen; ++idx) {
            final char c1 = s.charAt(2 * idx + 1);
            final char c2 = s.charAt(2 * idx + 2);
            barr[idx] = (byte)Integer.parseInt("" + c1 + c2, 16);
        }
        return new Buffer(barr);
    }
    
    private static int utf8LenForCodePoint(final int cpt) throws IOException {
        if (cpt >= 0 && cpt <= 127) {
            return 1;
        }
        if (cpt >= 128 && cpt <= 2047) {
            return 2;
        }
        if ((cpt >= 2048 && cpt < 55296) || (cpt > 57343 && cpt <= 65533)) {
            return 3;
        }
        if (cpt >= 65536 && cpt <= 1114111) {
            return 4;
        }
        throw new IOException("Illegal Unicode Codepoint " + Integer.toHexString(cpt) + " in string.");
    }
    
    private static int writeUtf8(int cpt, final byte[] bytes, final int offset) throws IOException {
        if (cpt >= 0 && cpt <= 127) {
            bytes[offset] = (byte)cpt;
            return 1;
        }
        if (cpt >= 128 && cpt <= 2047) {
            bytes[offset + 1] = (byte)(Utils.B10 | (cpt & 0x3F));
            cpt >>= 6;
            bytes[offset] = (byte)(Utils.B110 | (cpt & 0x1F));
            return 2;
        }
        if ((cpt >= 2048 && cpt < 55296) || (cpt > 57343 && cpt <= 65533)) {
            bytes[offset + 2] = (byte)(Utils.B10 | (cpt & 0x3F));
            cpt >>= 6;
            bytes[offset + 1] = (byte)(Utils.B10 | (cpt & 0x3F));
            cpt >>= 6;
            bytes[offset] = (byte)(Utils.B1110 | (cpt & 0xF));
            return 3;
        }
        if (cpt >= 65536 && cpt <= 1114111) {
            bytes[offset + 3] = (byte)(Utils.B10 | (cpt & 0x3F));
            cpt >>= 6;
            bytes[offset + 2] = (byte)(Utils.B10 | (cpt & 0x3F));
            cpt >>= 6;
            bytes[offset + 1] = (byte)(Utils.B10 | (cpt & 0x3F));
            cpt >>= 6;
            bytes[offset] = (byte)(Utils.B11110 | (cpt & 0x7));
            return 4;
        }
        throw new IOException("Illegal Unicode Codepoint " + Integer.toHexString(cpt) + " in string.");
    }
    
    static void toBinaryString(final DataOutput out, final String str) throws IOException {
        final int strlen = str.length();
        final byte[] bytes = new byte[strlen * 4];
        int utf8Len = 0;
        int cpt;
        for (int idx = 0; idx < strlen; idx += (Character.isSupplementaryCodePoint(cpt) ? 2 : 1), utf8Len += writeUtf8(cpt, bytes, utf8Len)) {
            cpt = str.codePointAt(idx);
        }
        writeVInt(out, utf8Len);
        out.write(bytes, 0, utf8Len);
    }
    
    static boolean isValidCodePoint(final int cpt) {
        return cpt <= 1114111 && (cpt < 55296 || cpt > 57343) && (cpt < 65534 || cpt > 65535);
    }
    
    private static int utf8ToCodePoint(final int b1, final int b2, final int b3, final int b4) {
        int cpt = 0;
        cpt = ((b1 & ~Utils.B11111) << 18 | (b2 & ~Utils.B11) << 12 | (b3 & ~Utils.B11) << 6 | (b4 & ~Utils.B11));
        return cpt;
    }
    
    private static int utf8ToCodePoint(final int b1, final int b2, final int b3) {
        int cpt = 0;
        cpt = ((b1 & ~Utils.B1111) << 12 | (b2 & ~Utils.B11) << 6 | (b3 & ~Utils.B11));
        return cpt;
    }
    
    private static int utf8ToCodePoint(final int b1, final int b2) {
        int cpt = 0;
        cpt = ((b1 & ~Utils.B111) << 6 | (b2 & ~Utils.B11));
        return cpt;
    }
    
    private static void checkB10(final int b) throws IOException {
        if ((b & Utils.B11) != Utils.B10) {
            throw new IOException("Invalid UTF-8 representation.");
        }
    }
    
    static String fromBinaryString(final DataInput din) throws IOException {
        final int utf8Len = readVInt(din);
        final byte[] bytes = new byte[utf8Len];
        din.readFully(bytes);
        int len = 0;
        final StringBuilder sb = new StringBuilder(utf8Len);
        while (len < utf8Len) {
            int cpt = 0;
            final int b1 = bytes[len++] & 0xFF;
            if (b1 <= 127) {
                cpt = b1;
            }
            else if ((b1 & Utils.B11111) == Utils.B11110) {
                final int b2 = bytes[len++] & 0xFF;
                checkB10(b2);
                final int b3 = bytes[len++] & 0xFF;
                checkB10(b3);
                final int b4 = bytes[len++] & 0xFF;
                checkB10(b4);
                cpt = utf8ToCodePoint(b1, b2, b3, b4);
            }
            else if ((b1 & Utils.B1111) == Utils.B1110) {
                final int b2 = bytes[len++] & 0xFF;
                checkB10(b2);
                final int b3 = bytes[len++] & 0xFF;
                checkB10(b3);
                cpt = utf8ToCodePoint(b1, b2, b3);
            }
            else {
                if ((b1 & Utils.B111) != Utils.B110) {
                    throw new IOException("Invalid UTF-8 byte " + Integer.toHexString(b1) + " at offset " + (len - 1) + " in length of " + utf8Len);
                }
                final int b2 = bytes[len++] & 0xFF;
                checkB10(b2);
                cpt = utf8ToCodePoint(b1, b2);
            }
            if (!isValidCodePoint(cpt)) {
                throw new IOException("Illegal Unicode Codepoint " + Integer.toHexString(cpt) + " in stream.");
            }
            sb.appendCodePoint(cpt);
        }
        return sb.toString();
    }
    
    public static float readFloat(final byte[] bytes, final int start) {
        return WritableComparator.readFloat(bytes, start);
    }
    
    public static double readDouble(final byte[] bytes, final int start) {
        return WritableComparator.readDouble(bytes, start);
    }
    
    public static long readVLong(final byte[] bytes, final int start) throws IOException {
        return WritableComparator.readVLong(bytes, start);
    }
    
    public static int readVInt(final byte[] bytes, final int start) throws IOException {
        return WritableComparator.readVInt(bytes, start);
    }
    
    public static long readVLong(final DataInput in) throws IOException {
        return WritableUtils.readVLong(in);
    }
    
    public static int readVInt(final DataInput in) throws IOException {
        return WritableUtils.readVInt(in);
    }
    
    public static int getVIntSize(final long i) {
        return WritableUtils.getVIntSize(i);
    }
    
    public static void writeVLong(final DataOutput stream, final long i) throws IOException {
        WritableUtils.writeVLong(stream, i);
    }
    
    public static void writeVInt(final DataOutput stream, final int i) throws IOException {
        WritableUtils.writeVInt(stream, i);
    }
    
    public static int compareBytes(final byte[] b1, final int s1, final int l1, final byte[] b2, final int s2, final int l2) {
        return WritableComparator.compareBytes(b1, s1, l1, b2, s2, l2);
    }
    
    static {
        hexchars = new char[] { '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'A', 'B', 'C', 'D', 'E', 'F' };
        B10 = Integer.parseInt("10000000", 2);
        B110 = Integer.parseInt("11000000", 2);
        B1110 = Integer.parseInt("11100000", 2);
        B11110 = Integer.parseInt("11110000", 2);
        B11 = Integer.parseInt("11000000", 2);
        B111 = Integer.parseInt("11100000", 2);
        B1111 = Integer.parseInt("11110000", 2);
        B11111 = Integer.parseInt("11111000", 2);
    }
}
