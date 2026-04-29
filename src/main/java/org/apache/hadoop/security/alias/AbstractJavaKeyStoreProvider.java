// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security.alias;

import java.security.cert.Certificate;
import java.security.Key;
import java.util.Enumeration;
import java.util.ArrayList;
import java.util.List;
import com.google.common.base.Charsets;
import java.security.UnrecoverableKeyException;
import javax.crypto.spec.SecretKeySpec;
import org.apache.hadoop.security.ProviderUtils;
import java.io.OutputStream;
import java.util.concurrent.locks.ReadWriteLock;
import java.net.URL;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.security.cert.CertificateException;
import java.security.NoSuchAlgorithmException;
import java.security.KeyStoreException;
import java.io.IOException;
import java.io.InputStream;
import org.apache.commons.io.IOUtils;
import java.util.HashMap;
import org.apache.hadoop.conf.Configuration;
import java.util.Map;
import java.util.concurrent.locks.Lock;
import java.security.KeyStore;
import java.net.URI;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
public abstract class AbstractJavaKeyStoreProvider extends CredentialProvider
{
    public static final String CREDENTIAL_PASSWORD_NAME = "HADOOP_CREDSTORE_PASSWORD";
    public static final String KEYSTORE_PASSWORD_FILE_KEY = "hadoop.security.credstore.java-keystore-provider.password-file";
    public static final String KEYSTORE_PASSWORD_DEFAULT = "none";
    private Path path;
    private final URI uri;
    private final KeyStore keyStore;
    private char[] password;
    private boolean changed;
    private Lock readLock;
    private Lock writeLock;
    private final Map<String, CredentialEntry> cache;
    
    protected AbstractJavaKeyStoreProvider(final URI uri, final Configuration conf) throws IOException {
        this.password = null;
        this.changed = false;
        this.cache = new HashMap<String, CredentialEntry>();
        this.initFileSystem(this.uri = uri, conf);
        if (System.getenv().containsKey("HADOOP_CREDSTORE_PASSWORD")) {
            this.password = System.getenv("HADOOP_CREDSTORE_PASSWORD").toCharArray();
        }
        if (this.password == null) {
            final String pwFile = conf.get("hadoop.security.credstore.java-keystore-provider.password-file");
            if (pwFile != null) {
                final ClassLoader cl = Thread.currentThread().getContextClassLoader();
                final URL pwdFile = cl.getResource(pwFile);
                if (pwdFile != null) {
                    try (final InputStream is = pwdFile.openStream()) {
                        this.password = IOUtils.toString(is).trim().toCharArray();
                    }
                }
            }
        }
        if (this.password == null) {
            this.password = "none".toCharArray();
        }
        try {
            this.keyStore = KeyStore.getInstance("jceks");
            if (this.keystoreExists()) {
                this.stashOriginalFilePermissions();
                try (final InputStream in = this.getInputStreamForFile()) {
                    this.keyStore.load(in, this.password);
                }
            }
            else {
                this.createPermissions("700");
                this.keyStore.load(null, this.password);
            }
        }
        catch (final KeyStoreException e) {
            throw new IOException("Can't create keystore", e);
        }
        catch (final NoSuchAlgorithmException e2) {
            throw new IOException("Can't load keystore " + this.getPathAsString(), e2);
        }
        catch (final CertificateException e3) {
            throw new IOException("Can't load keystore " + this.getPathAsString(), e3);
        }
        final ReadWriteLock lock = new ReentrantReadWriteLock(true);
        this.readLock = lock.readLock();
        this.writeLock = lock.writeLock();
    }
    
    public Path getPath() {
        return this.path;
    }
    
    public void setPath(final Path p) {
        this.path = p;
    }
    
    public char[] getPassword() {
        return this.password;
    }
    
    public void setPassword(final char[] pass) {
        this.password = pass;
    }
    
    public boolean isChanged() {
        return this.changed;
    }
    
    public void setChanged(final boolean chg) {
        this.changed = chg;
    }
    
    public Lock getReadLock() {
        return this.readLock;
    }
    
    public void setReadLock(final Lock rl) {
        this.readLock = rl;
    }
    
    public Lock getWriteLock() {
        return this.writeLock;
    }
    
    public void setWriteLock(final Lock wl) {
        this.writeLock = wl;
    }
    
    public URI getUri() {
        return this.uri;
    }
    
    public KeyStore getKeyStore() {
        return this.keyStore;
    }
    
    public Map<String, CredentialEntry> getCache() {
        return this.cache;
    }
    
    protected final String getPathAsString() {
        return this.getPath().toString();
    }
    
    protected abstract String getSchemeName();
    
    protected abstract OutputStream getOutputStreamForKeystore() throws IOException;
    
    protected abstract boolean keystoreExists() throws IOException;
    
    protected abstract InputStream getInputStreamForFile() throws IOException;
    
    protected abstract void createPermissions(final String p0) throws IOException;
    
    protected abstract void stashOriginalFilePermissions() throws IOException;
    
    protected void initFileSystem(final URI keystoreUri, final Configuration conf) throws IOException {
        this.path = ProviderUtils.unnestUri(keystoreUri);
    }
    
    @Override
    public CredentialEntry getCredentialEntry(final String alias) throws IOException {
        this.readLock.lock();
        try {
            SecretKeySpec key = null;
            try {
                if (this.cache.containsKey(alias)) {
                    return this.cache.get(alias);
                }
                if (!this.keyStore.containsAlias(alias)) {
                    return null;
                }
                key = (SecretKeySpec)this.keyStore.getKey(alias, this.password);
            }
            catch (final KeyStoreException e) {
                throw new IOException("Can't get credential " + alias + " from " + this.getPathAsString(), e);
            }
            catch (final NoSuchAlgorithmException e2) {
                throw new IOException("Can't get algorithm for credential " + alias + " from " + this.getPathAsString(), e2);
            }
            catch (final UnrecoverableKeyException e3) {
                throw new IOException("Can't recover credential " + alias + " from " + this.getPathAsString(), e3);
            }
            return new CredentialEntry(alias, bytesToChars(key.getEncoded()));
        }
        finally {
            this.readLock.unlock();
        }
    }
    
    public static char[] bytesToChars(final byte[] bytes) throws IOException {
        final String pass = new String(bytes, Charsets.UTF_8);
        return pass.toCharArray();
    }
    
    @Override
    public List<String> getAliases() throws IOException {
        this.readLock.lock();
        try {
            final ArrayList<String> list = new ArrayList<String>();
            String alias = null;
            try {
                final Enumeration<String> e = this.keyStore.aliases();
                while (e.hasMoreElements()) {
                    alias = e.nextElement();
                    list.add(alias);
                }
            }
            catch (final KeyStoreException e2) {
                throw new IOException("Can't get alias " + alias + " from " + this.getPathAsString(), e2);
            }
            return list;
        }
        finally {
            this.readLock.unlock();
        }
    }
    
    @Override
    public CredentialEntry createCredentialEntry(final String alias, final char[] credential) throws IOException {
        this.writeLock.lock();
        try {
            if (this.keyStore.containsAlias(alias) || this.cache.containsKey(alias)) {
                throw new IOException("Credential " + alias + " already exists in " + this);
            }
            return this.innerSetCredential(alias, credential);
        }
        catch (final KeyStoreException e) {
            throw new IOException("Problem looking up credential " + alias + " in " + this, e);
        }
        finally {
            this.writeLock.unlock();
        }
    }
    
    @Override
    public void deleteCredentialEntry(final String name) throws IOException {
        this.writeLock.lock();
        try {
            try {
                if (!this.keyStore.containsAlias(name)) {
                    throw new IOException("Credential " + name + " does not exist in " + this);
                }
                this.keyStore.deleteEntry(name);
            }
            catch (final KeyStoreException e) {
                throw new IOException("Problem removing " + name + " from " + this, e);
            }
            this.cache.remove(name);
            this.changed = true;
        }
        finally {
            this.writeLock.unlock();
        }
    }
    
    CredentialEntry innerSetCredential(final String alias, final char[] material) throws IOException {
        this.writeLock.lock();
        try {
            this.keyStore.setKeyEntry(alias, new SecretKeySpec(new String(material).getBytes("UTF-8"), "AES"), this.password, null);
        }
        catch (final KeyStoreException e) {
            throw new IOException("Can't store credential " + alias + " in " + this, e);
        }
        finally {
            this.writeLock.unlock();
        }
        this.changed = true;
        return new CredentialEntry(alias, material);
    }
    
    @Override
    public void flush() throws IOException {
        this.writeLock.lock();
        try {
            if (!this.changed) {
                return;
            }
            try (final OutputStream out = this.getOutputStreamForKeystore()) {
                this.keyStore.store(out, this.password);
            }
            catch (final KeyStoreException e) {
                throw new IOException("Can't store keystore " + this, e);
            }
            catch (final NoSuchAlgorithmException e2) {
                throw new IOException("No such algorithm storing keystore " + this, e2);
            }
            catch (final CertificateException e3) {
                throw new IOException("Certificate exception storing keystore " + this, e3);
            }
            this.changed = false;
        }
        finally {
            this.writeLock.unlock();
        }
    }
    
    @Override
    public String toString() {
        return this.uri.toString();
    }
}
