// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.crypto.key;

import org.apache.hadoop.crypto.Decryptor;
import org.apache.hadoop.crypto.Encryptor;
import java.nio.ByteBuffer;
import org.apache.hadoop.crypto.CryptoCodec;
import com.google.common.base.Preconditions;
import java.security.SecureRandom;
import java.security.GeneralSecurityException;
import java.io.IOException;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
public class KeyProviderCryptoExtension extends KeyProviderExtension<CryptoExtension>
{
    public static final String EEK = "EEK";
    public static final String EK = "EK";
    
    protected KeyProviderCryptoExtension(final KeyProvider keyProvider, final CryptoExtension extension) {
        super(keyProvider, extension);
    }
    
    public void warmUpEncryptedKeys(final String... keyNames) throws IOException {
        this.getExtension().warmUpEncryptedKeys(keyNames);
    }
    
    public EncryptedKeyVersion generateEncryptedKey(final String encryptionKeyName) throws IOException, GeneralSecurityException {
        return this.getExtension().generateEncryptedKey(encryptionKeyName);
    }
    
    public KeyVersion decryptEncryptedKey(final EncryptedKeyVersion encryptedKey) throws IOException, GeneralSecurityException {
        return this.getExtension().decryptEncryptedKey(encryptedKey);
    }
    
    public static KeyProviderCryptoExtension createKeyProviderCryptoExtension(final KeyProvider keyProvider) {
        final CryptoExtension cryptoExtension = (keyProvider instanceof CryptoExtension) ? keyProvider : new DefaultCryptoExtension(keyProvider);
        return new KeyProviderCryptoExtension(keyProvider, cryptoExtension);
    }
    
    @Override
    public void close() throws IOException {
        if (this.getKeyProvider() != null) {
            this.getKeyProvider().close();
        }
    }
    
    public static class EncryptedKeyVersion
    {
        private String encryptionKeyName;
        private String encryptionKeyVersionName;
        private byte[] encryptedKeyIv;
        private KeyVersion encryptedKeyVersion;
        
        protected EncryptedKeyVersion(final String keyName, final String encryptionKeyVersionName, final byte[] encryptedKeyIv, final KeyVersion encryptedKeyVersion) {
            this.encryptionKeyName = keyName;
            this.encryptionKeyVersionName = encryptionKeyVersionName;
            this.encryptedKeyIv = encryptedKeyIv;
            this.encryptedKeyVersion = encryptedKeyVersion;
        }
        
        public static EncryptedKeyVersion createForDecryption(final String keyName, final String encryptionKeyVersionName, final byte[] encryptedKeyIv, final byte[] encryptedKeyMaterial) {
            final KeyVersion encryptedKeyVersion = new KeyVersion(null, "EEK", encryptedKeyMaterial);
            return new EncryptedKeyVersion(keyName, encryptionKeyVersionName, encryptedKeyIv, encryptedKeyVersion);
        }
        
        public String getEncryptionKeyName() {
            return this.encryptionKeyName;
        }
        
        public String getEncryptionKeyVersionName() {
            return this.encryptionKeyVersionName;
        }
        
        public byte[] getEncryptedKeyIv() {
            return this.encryptedKeyIv;
        }
        
        public KeyVersion getEncryptedKeyVersion() {
            return this.encryptedKeyVersion;
        }
        
        protected static byte[] deriveIV(final byte[] encryptedKeyIV) {
            final byte[] rIv = new byte[encryptedKeyIV.length];
            for (int i = 0; i < encryptedKeyIV.length; ++i) {
                rIv[i] = (byte)(encryptedKeyIV[i] ^ 0xFF);
            }
            return rIv;
        }
    }
    
    private static class DefaultCryptoExtension implements CryptoExtension
    {
        private final KeyProvider keyProvider;
        private static final ThreadLocal<SecureRandom> RANDOM;
        
        private DefaultCryptoExtension(final KeyProvider keyProvider) {
            this.keyProvider = keyProvider;
        }
        
        @Override
        public EncryptedKeyVersion generateEncryptedKey(final String encryptionKeyName) throws IOException, GeneralSecurityException {
            final KeyVersion encryptionKey = this.keyProvider.getCurrentKey(encryptionKeyName);
            Preconditions.checkNotNull(encryptionKey, "No KeyVersion exists for key '%s' ", encryptionKeyName);
            final CryptoCodec cc = CryptoCodec.getInstance(this.keyProvider.getConf());
            final byte[] newKey = new byte[encryptionKey.getMaterial().length];
            cc.generateSecureRandom(newKey);
            final byte[] iv = new byte[cc.getCipherSuite().getAlgorithmBlockSize()];
            cc.generateSecureRandom(iv);
            final byte[] encryptionIV = EncryptedKeyVersion.deriveIV(iv);
            final Encryptor encryptor = cc.createEncryptor();
            encryptor.init(encryptionKey.getMaterial(), encryptionIV);
            final int keyLen = newKey.length;
            final ByteBuffer bbIn = ByteBuffer.allocateDirect(keyLen);
            final ByteBuffer bbOut = ByteBuffer.allocateDirect(keyLen);
            bbIn.put(newKey);
            bbIn.flip();
            encryptor.encrypt(bbIn, bbOut);
            bbOut.flip();
            final byte[] encryptedKey = new byte[keyLen];
            bbOut.get(encryptedKey);
            return new EncryptedKeyVersion(encryptionKeyName, encryptionKey.getVersionName(), iv, new KeyVersion(encryptionKey.getName(), "EEK", encryptedKey));
        }
        
        @Override
        public KeyVersion decryptEncryptedKey(final EncryptedKeyVersion encryptedKeyVersion) throws IOException, GeneralSecurityException {
            final String encryptionKeyVersionName = encryptedKeyVersion.getEncryptionKeyVersionName();
            final KeyVersion encryptionKey = this.keyProvider.getKeyVersion(encryptionKeyVersionName);
            Preconditions.checkNotNull(encryptionKey, "KeyVersion name '%s' does not exist", encryptionKeyVersionName);
            Preconditions.checkArgument(encryptedKeyVersion.getEncryptedKeyVersion().getVersionName().equals("EEK"), "encryptedKey version name must be '%s', is '%s'", "EEK", encryptedKeyVersion.getEncryptedKeyVersion().getVersionName());
            final byte[] encryptionIV = EncryptedKeyVersion.deriveIV(encryptedKeyVersion.getEncryptedKeyIv());
            final CryptoCodec cc = CryptoCodec.getInstance(this.keyProvider.getConf());
            final Decryptor decryptor = cc.createDecryptor();
            decryptor.init(encryptionKey.getMaterial(), encryptionIV);
            final KeyVersion encryptedKV = encryptedKeyVersion.getEncryptedKeyVersion();
            final int keyLen = encryptedKV.getMaterial().length;
            final ByteBuffer bbIn = ByteBuffer.allocateDirect(keyLen);
            final ByteBuffer bbOut = ByteBuffer.allocateDirect(keyLen);
            bbIn.put(encryptedKV.getMaterial());
            bbIn.flip();
            decryptor.decrypt(bbIn, bbOut);
            bbOut.flip();
            final byte[] decryptedKey = new byte[keyLen];
            bbOut.get(decryptedKey);
            return new KeyVersion(encryptionKey.getName(), "EK", decryptedKey);
        }
        
        @Override
        public void warmUpEncryptedKeys(final String... keyNames) throws IOException {
        }
        
        @Override
        public void drain(final String keyName) {
        }
        
        static {
            RANDOM = new ThreadLocal<SecureRandom>() {
                @Override
                protected SecureRandom initialValue() {
                    return new SecureRandom();
                }
            };
        }
    }
    
    public interface CryptoExtension extends Extension
    {
        void warmUpEncryptedKeys(final String... p0) throws IOException;
        
        void drain(final String p0);
        
        EncryptedKeyVersion generateEncryptedKey(final String p0) throws IOException, GeneralSecurityException;
        
        KeyVersion decryptEncryptedKey(final EncryptedKeyVersion p0) throws IOException, GeneralSecurityException;
    }
}
