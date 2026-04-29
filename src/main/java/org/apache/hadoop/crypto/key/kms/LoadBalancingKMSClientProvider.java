// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.crypto.key.kms;

import org.slf4j.LoggerFactory;
import java.util.Collections;
import java.util.Arrays;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.security.GeneralSecurityException;
import org.apache.hadoop.security.token.Token;
import org.apache.hadoop.security.Credentials;
import java.io.IOException;
import com.google.common.annotations.VisibleForTesting;
import org.apache.hadoop.util.Time;
import org.apache.hadoop.conf.Configuration;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.apache.hadoop.crypto.key.KeyProviderDelegationTokenExtension;
import org.apache.hadoop.crypto.key.KeyProviderCryptoExtension;
import org.apache.hadoop.crypto.key.KeyProvider;

public class LoadBalancingKMSClientProvider extends KeyProvider implements KeyProviderCryptoExtension.CryptoExtension, KeyProviderDelegationTokenExtension.DelegationTokenExtension
{
    public static Logger LOG;
    private final KMSClientProvider[] providers;
    private final AtomicInteger currentIdx;
    
    public LoadBalancingKMSClientProvider(final KMSClientProvider[] providers, final Configuration conf) {
        this(shuffle(providers), Time.monotonicNow(), conf);
    }
    
    @VisibleForTesting
    LoadBalancingKMSClientProvider(final KMSClientProvider[] providers, final long seed, final Configuration conf) {
        super(conf);
        this.providers = providers;
        this.currentIdx = new AtomicInteger((int)(seed % providers.length));
    }
    
    @VisibleForTesting
    KMSClientProvider[] getProviders() {
        return this.providers;
    }
    
    private <T> T doOp(final ProviderCallable<T> op, final int currPos) throws IOException {
        IOException ex = null;
        for (int i = 0; i < this.providers.length; ++i) {
            final KMSClientProvider provider = this.providers[(currPos + i) % this.providers.length];
            try {
                return op.call(provider);
            }
            catch (final IOException ioe) {
                LoadBalancingKMSClientProvider.LOG.warn("KMS provider at [{}] threw an IOException [{}]!!", provider.getKMSUrl(), ioe.getMessage());
                ex = ioe;
            }
            catch (final Exception e) {
                if (e instanceof RuntimeException) {
                    throw (RuntimeException)e;
                }
                throw new WrapperException(e);
            }
        }
        if (ex != null) {
            LoadBalancingKMSClientProvider.LOG.warn("Aborting since the Request has failed with all KMS providers in the group. !!");
            throw ex;
        }
        throw new IOException("No providers configured !!");
    }
    
    private int nextIdx() {
        int current;
        int next;
        do {
            current = this.currentIdx.get();
            next = (current + 1) % this.providers.length;
        } while (!this.currentIdx.compareAndSet(current, next));
        return current;
    }
    
    @Override
    public Token<?>[] addDelegationTokens(final String renewer, final Credentials credentials) throws IOException {
        return this.doOp((ProviderCallable<Token[]>)new ProviderCallable<Token<?>[]>() {
            @Override
            public Token<?>[] call(final KMSClientProvider provider) throws IOException {
                return provider.addDelegationTokens(renewer, credentials);
            }
        }, this.nextIdx());
    }
    
    @Override
    public void warmUpEncryptedKeys(final String... keyNames) throws IOException {
        for (final KMSClientProvider provider : this.providers) {
            try {
                provider.warmUpEncryptedKeys(keyNames);
            }
            catch (final IOException ioe) {
                LoadBalancingKMSClientProvider.LOG.error("Error warming up keys for provider with url[" + provider.getKMSUrl() + "]");
            }
        }
    }
    
    @Override
    public void drain(final String keyName) {
        for (final KMSClientProvider provider : this.providers) {
            provider.drain(keyName);
        }
    }
    
    @Override
    public KeyProviderCryptoExtension.EncryptedKeyVersion generateEncryptedKey(final String encryptionKeyName) throws IOException, GeneralSecurityException {
        try {
            return this.doOp((ProviderCallable<KeyProviderCryptoExtension.EncryptedKeyVersion>)new ProviderCallable<KeyProviderCryptoExtension.EncryptedKeyVersion>() {
                @Override
                public KeyProviderCryptoExtension.EncryptedKeyVersion call(final KMSClientProvider provider) throws IOException, GeneralSecurityException {
                    return provider.generateEncryptedKey(encryptionKeyName);
                }
            }, this.nextIdx());
        }
        catch (final WrapperException we) {
            throw (GeneralSecurityException)we.getCause();
        }
    }
    
    @Override
    public KeyVersion decryptEncryptedKey(final KeyProviderCryptoExtension.EncryptedKeyVersion encryptedKeyVersion) throws IOException, GeneralSecurityException {
        try {
            return this.doOp((ProviderCallable<KeyVersion>)new ProviderCallable<KeyVersion>() {
                @Override
                public KeyVersion call(final KMSClientProvider provider) throws IOException, GeneralSecurityException {
                    return provider.decryptEncryptedKey(encryptedKeyVersion);
                }
            }, this.nextIdx());
        }
        catch (final WrapperException we) {
            throw (GeneralSecurityException)we.getCause();
        }
    }
    
    @Override
    public KeyVersion getKeyVersion(final String versionName) throws IOException {
        return this.doOp((ProviderCallable<KeyVersion>)new ProviderCallable<KeyVersion>() {
            @Override
            public KeyVersion call(final KMSClientProvider provider) throws IOException {
                return provider.getKeyVersion(versionName);
            }
        }, this.nextIdx());
    }
    
    @Override
    public List<String> getKeys() throws IOException {
        return this.doOp((ProviderCallable<List<String>>)new ProviderCallable<List<String>>() {
            @Override
            public List<String> call(final KMSClientProvider provider) throws IOException {
                return provider.getKeys();
            }
        }, this.nextIdx());
    }
    
    @Override
    public Metadata[] getKeysMetadata(final String... names) throws IOException {
        return this.doOp((ProviderCallable<Metadata[]>)new ProviderCallable<Metadata[]>() {
            @Override
            public Metadata[] call(final KMSClientProvider provider) throws IOException {
                return provider.getKeysMetadata(names);
            }
        }, this.nextIdx());
    }
    
    @Override
    public List<KeyVersion> getKeyVersions(final String name) throws IOException {
        return this.doOp((ProviderCallable<List<KeyVersion>>)new ProviderCallable<List<KeyVersion>>() {
            @Override
            public List<KeyVersion> call(final KMSClientProvider provider) throws IOException {
                return provider.getKeyVersions(name);
            }
        }, this.nextIdx());
    }
    
    @Override
    public KeyVersion getCurrentKey(final String name) throws IOException {
        return this.doOp((ProviderCallable<KeyVersion>)new ProviderCallable<KeyVersion>() {
            @Override
            public KeyVersion call(final KMSClientProvider provider) throws IOException {
                return provider.getCurrentKey(name);
            }
        }, this.nextIdx());
    }
    
    @Override
    public Metadata getMetadata(final String name) throws IOException {
        return this.doOp((ProviderCallable<Metadata>)new ProviderCallable<Metadata>() {
            @Override
            public Metadata call(final KMSClientProvider provider) throws IOException {
                return provider.getMetadata(name);
            }
        }, this.nextIdx());
    }
    
    @Override
    public KeyVersion createKey(final String name, final byte[] material, final Options options) throws IOException {
        return this.doOp((ProviderCallable<KeyVersion>)new ProviderCallable<KeyVersion>() {
            @Override
            public KeyVersion call(final KMSClientProvider provider) throws IOException {
                return provider.createKey(name, material, options);
            }
        }, this.nextIdx());
    }
    
    @Override
    public KeyVersion createKey(final String name, final Options options) throws NoSuchAlgorithmException, IOException {
        try {
            return this.doOp((ProviderCallable<KeyVersion>)new ProviderCallable<KeyVersion>() {
                @Override
                public KeyVersion call(final KMSClientProvider provider) throws IOException, NoSuchAlgorithmException {
                    return provider.createKey(name, options);
                }
            }, this.nextIdx());
        }
        catch (final WrapperException e) {
            throw (NoSuchAlgorithmException)e.getCause();
        }
    }
    
    @Override
    public void deleteKey(final String name) throws IOException {
        this.doOp((ProviderCallable<Object>)new ProviderCallable<Void>() {
            @Override
            public Void call(final KMSClientProvider provider) throws IOException {
                provider.deleteKey(name);
                return null;
            }
        }, this.nextIdx());
    }
    
    @Override
    public KeyVersion rollNewVersion(final String name, final byte[] material) throws IOException {
        return this.doOp((ProviderCallable<KeyVersion>)new ProviderCallable<KeyVersion>() {
            @Override
            public KeyVersion call(final KMSClientProvider provider) throws IOException {
                return provider.rollNewVersion(name, material);
            }
        }, this.nextIdx());
    }
    
    @Override
    public KeyVersion rollNewVersion(final String name) throws NoSuchAlgorithmException, IOException {
        try {
            return this.doOp((ProviderCallable<KeyVersion>)new ProviderCallable<KeyVersion>() {
                @Override
                public KeyVersion call(final KMSClientProvider provider) throws IOException, NoSuchAlgorithmException {
                    return provider.rollNewVersion(name);
                }
            }, this.nextIdx());
        }
        catch (final WrapperException e) {
            throw (NoSuchAlgorithmException)e.getCause();
        }
    }
    
    @Override
    public void close() throws IOException {
        for (final KMSClientProvider provider : this.providers) {
            try {
                provider.close();
            }
            catch (final IOException ioe) {
                LoadBalancingKMSClientProvider.LOG.error("Error closing provider with url[" + provider.getKMSUrl() + "]");
            }
        }
    }
    
    @Override
    public void flush() throws IOException {
        for (final KMSClientProvider provider : this.providers) {
            try {
                provider.flush();
            }
            catch (final IOException ioe) {
                LoadBalancingKMSClientProvider.LOG.error("Error flushing provider with url[" + provider.getKMSUrl() + "]");
            }
        }
    }
    
    private static KMSClientProvider[] shuffle(final KMSClientProvider[] providers) {
        final List<KMSClientProvider> list = Arrays.asList(providers);
        Collections.shuffle(list);
        return list.toArray(providers);
    }
    
    static {
        LoadBalancingKMSClientProvider.LOG = LoggerFactory.getLogger(LoadBalancingKMSClientProvider.class);
    }
    
    static class WrapperException extends RuntimeException
    {
        public WrapperException(final Throwable cause) {
            super(cause);
        }
    }
    
    interface ProviderCallable<T>
    {
        T call(final KMSClientProvider p0) throws IOException, Exception;
    }
}
