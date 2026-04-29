// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security;

import org.apache.commons.io.Charsets;
import org.apache.commons.logging.LogFactory;
import java.util.Iterator;
import org.apache.hadoop.io.WritableUtils;
import org.apache.hadoop.fs.FSDataOutputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.DataInput;
import java.util.Arrays;
import java.io.InputStream;
import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.File;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.io.IOUtils;
import java.io.Closeable;
import java.io.IOException;
import java.io.DataInputStream;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Collection;
import java.util.HashMap;
import org.apache.hadoop.security.token.TokenIdentifier;
import org.apache.hadoop.security.token.Token;
import org.apache.hadoop.io.Text;
import java.util.Map;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.io.Writable;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Evolving
public class Credentials implements Writable
{
    private static final Log LOG;
    private Map<Text, byte[]> secretKeysMap;
    private Map<Text, Token<? extends TokenIdentifier>> tokenMap;
    private static final byte[] TOKEN_STORAGE_MAGIC;
    private static final byte TOKEN_STORAGE_VERSION = 0;
    
    public Credentials() {
        this.secretKeysMap = new HashMap<Text, byte[]>();
        this.tokenMap = new HashMap<Text, Token<? extends TokenIdentifier>>();
    }
    
    public Credentials(final Credentials credentials) {
        this.secretKeysMap = new HashMap<Text, byte[]>();
        this.tokenMap = new HashMap<Text, Token<? extends TokenIdentifier>>();
        this.addAll(credentials);
    }
    
    public Token<? extends TokenIdentifier> getToken(final Text alias) {
        return this.tokenMap.get(alias);
    }
    
    public void addToken(final Text alias, final Token<? extends TokenIdentifier> t) {
        if (t != null) {
            this.tokenMap.put(alias, t);
        }
        else {
            Credentials.LOG.warn("Null token ignored for " + alias);
        }
    }
    
    public Collection<Token<? extends TokenIdentifier>> getAllTokens() {
        return this.tokenMap.values();
    }
    
    public int numberOfTokens() {
        return this.tokenMap.size();
    }
    
    public byte[] getSecretKey(final Text alias) {
        return this.secretKeysMap.get(alias);
    }
    
    public int numberOfSecretKeys() {
        return this.secretKeysMap.size();
    }
    
    public void addSecretKey(final Text alias, final byte[] key) {
        this.secretKeysMap.put(alias, key);
    }
    
    public void removeSecretKey(final Text alias) {
        this.secretKeysMap.remove(alias);
    }
    
    public List<Text> getAllSecretKeys() {
        final List<Text> list = new ArrayList<Text>();
        list.addAll(this.secretKeysMap.keySet());
        return list;
    }
    
    public static Credentials readTokenStorageFile(final Path filename, final Configuration conf) throws IOException {
        FSDataInputStream in = null;
        final Credentials credentials = new Credentials();
        try {
            in = filename.getFileSystem(conf).open(filename);
            credentials.readTokenStorageStream(in);
            in.close();
            return credentials;
        }
        catch (final IOException ioe) {
            throw new IOException("Exception reading " + filename, ioe);
        }
        finally {
            IOUtils.cleanup(Credentials.LOG, in);
        }
    }
    
    public static Credentials readTokenStorageFile(final File filename, final Configuration conf) throws IOException {
        DataInputStream in = null;
        final Credentials credentials = new Credentials();
        try {
            in = new DataInputStream(new BufferedInputStream(new FileInputStream(filename)));
            credentials.readTokenStorageStream(in);
            return credentials;
        }
        catch (final IOException ioe) {
            throw new IOException("Exception reading " + filename, ioe);
        }
        finally {
            IOUtils.cleanup(Credentials.LOG, in);
        }
    }
    
    public void readTokenStorageStream(final DataInputStream in) throws IOException {
        final byte[] magic = new byte[Credentials.TOKEN_STORAGE_MAGIC.length];
        in.readFully(magic);
        if (!Arrays.equals(magic, Credentials.TOKEN_STORAGE_MAGIC)) {
            throw new IOException("Bad header found in token storage.");
        }
        final byte version = in.readByte();
        if (version != 0) {
            throw new IOException("Unknown version " + version + " in token storage.");
        }
        this.readFields(in);
    }
    
    public void writeTokenStorageToStream(final DataOutputStream os) throws IOException {
        os.write(Credentials.TOKEN_STORAGE_MAGIC);
        os.write(0);
        this.write(os);
    }
    
    public void writeTokenStorageFile(final Path filename, final Configuration conf) throws IOException {
        final FSDataOutputStream os = filename.getFileSystem(conf).create(filename);
        this.writeTokenStorageToStream(os);
        os.close();
    }
    
    @Override
    public void write(final DataOutput out) throws IOException {
        WritableUtils.writeVInt(out, this.tokenMap.size());
        for (final Map.Entry<Text, Token<? extends TokenIdentifier>> e : this.tokenMap.entrySet()) {
            e.getKey().write(out);
            e.getValue().write(out);
        }
        WritableUtils.writeVInt(out, this.secretKeysMap.size());
        for (final Map.Entry<Text, byte[]> e2 : this.secretKeysMap.entrySet()) {
            e2.getKey().write(out);
            WritableUtils.writeVInt(out, e2.getValue().length);
            out.write(e2.getValue());
        }
    }
    
    @Override
    public void readFields(final DataInput in) throws IOException {
        this.secretKeysMap.clear();
        this.tokenMap.clear();
        for (int size = WritableUtils.readVInt(in), i = 0; i < size; ++i) {
            final Text alias = new Text();
            alias.readFields(in);
            final Token<? extends TokenIdentifier> t = new Token<TokenIdentifier>();
            t.readFields(in);
            this.tokenMap.put(alias, t);
        }
        for (int size = WritableUtils.readVInt(in), i = 0; i < size; ++i) {
            final Text alias = new Text();
            alias.readFields(in);
            final int len = WritableUtils.readVInt(in);
            final byte[] value = new byte[len];
            in.readFully(value);
            this.secretKeysMap.put(alias, value);
        }
    }
    
    public void addAll(final Credentials other) {
        this.addAll(other, true);
    }
    
    public void mergeAll(final Credentials other) {
        this.addAll(other, false);
    }
    
    private void addAll(final Credentials other, final boolean overwrite) {
        for (final Map.Entry<Text, byte[]> secret : other.secretKeysMap.entrySet()) {
            final Text key = secret.getKey();
            if (!this.secretKeysMap.containsKey(key) || overwrite) {
                this.secretKeysMap.put(key, secret.getValue());
            }
        }
        for (final Map.Entry<Text, Token<?>> token : other.tokenMap.entrySet()) {
            final Text key = token.getKey();
            if (!this.tokenMap.containsKey(key) || overwrite) {
                this.tokenMap.put(key, token.getValue());
            }
        }
    }
    
    static {
        LOG = LogFactory.getLog(Credentials.class);
        TOKEN_STORAGE_MAGIC = "HDTS".getBytes(Charsets.UTF_8);
    }
}
