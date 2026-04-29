// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.hash;

import java.io.UnsupportedEncodingException;
import java.nio.charset.Charset;
import com.google.common.base.Preconditions;
import java.nio.ByteOrder;
import java.nio.ByteBuffer;
import java.security.NoSuchAlgorithmException;
import java.security.MessageDigest;

final class MessageDigestHashFunction extends AbstractStreamingHashFunction
{
    private final String algorithmName;
    private final int bits;
    
    MessageDigestHashFunction(final String algorithmName) {
        this.algorithmName = algorithmName;
        this.bits = getMessageDigest(algorithmName).getDigestLength() * 8;
    }
    
    public int bits() {
        return this.bits;
    }
    
    private static MessageDigest getMessageDigest(final String algorithmName) {
        try {
            return MessageDigest.getInstance(algorithmName);
        }
        catch (final NoSuchAlgorithmException e) {
            throw new AssertionError((Object)e);
        }
    }
    
    public Hasher newHasher() {
        return new MessageDigestHasher(getMessageDigest(this.algorithmName));
    }
    
    private static class MessageDigestHasher implements Hasher
    {
        private final MessageDigest digest;
        private final ByteBuffer scratch;
        private boolean done;
        
        private MessageDigestHasher(final MessageDigest digest) {
            this.digest = digest;
            this.scratch = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
        }
        
        public Hasher putByte(final byte b) {
            this.checkNotDone();
            this.digest.update(b);
            return this;
        }
        
        public Hasher putBytes(final byte[] bytes) {
            this.checkNotDone();
            this.digest.update(bytes);
            return this;
        }
        
        public Hasher putBytes(final byte[] bytes, final int off, final int len) {
            this.checkNotDone();
            Preconditions.checkPositionIndexes(off, off + len, bytes.length);
            this.digest.update(bytes, off, len);
            return this;
        }
        
        public Hasher putShort(final short s) {
            this.checkNotDone();
            this.scratch.putShort(s);
            this.digest.update(this.scratch.array(), 0, 2);
            this.scratch.clear();
            return this;
        }
        
        public Hasher putInt(final int i) {
            this.checkNotDone();
            this.scratch.putInt(i);
            this.digest.update(this.scratch.array(), 0, 4);
            this.scratch.clear();
            return this;
        }
        
        public Hasher putLong(final long l) {
            this.checkNotDone();
            this.scratch.putLong(l);
            this.digest.update(this.scratch.array(), 0, 8);
            this.scratch.clear();
            return this;
        }
        
        public Hasher putFloat(final float f) {
            this.checkNotDone();
            this.scratch.putFloat(f);
            this.digest.update(this.scratch.array(), 0, 4);
            this.scratch.clear();
            return this;
        }
        
        public Hasher putDouble(final double d) {
            this.checkNotDone();
            this.scratch.putDouble(d);
            this.digest.update(this.scratch.array(), 0, 8);
            this.scratch.clear();
            return this;
        }
        
        public Hasher putBoolean(final boolean b) {
            return this.putByte((byte)(byte)(b ? 1 : 0));
        }
        
        public Hasher putChar(final char c) {
            this.checkNotDone();
            this.scratch.putChar(c);
            this.digest.update(this.scratch.array(), 0, 2);
            this.scratch.clear();
            return this;
        }
        
        public Hasher putString(final CharSequence charSequence) {
            for (int i = 0; i < charSequence.length(); ++i) {
                this.putChar(charSequence.charAt(i));
            }
            return this;
        }
        
        public Hasher putString(final CharSequence charSequence, final Charset charset) {
            try {
                return this.putBytes(charSequence.toString().getBytes(charset.name()));
            }
            catch (final UnsupportedEncodingException impossible) {
                throw new AssertionError((Object)impossible);
            }
        }
        
        public <T> Hasher putObject(final T instance, final Funnel<? super T> funnel) {
            this.checkNotDone();
            funnel.funnel(instance, this);
            return this;
        }
        
        private void checkNotDone() {
            Preconditions.checkState(!this.done, (Object)"Cannot use Hasher after calling #hash() on it");
        }
        
        public HashCode hash() {
            this.done = true;
            return HashCodes.fromBytes(this.digest.digest());
        }
    }
}
