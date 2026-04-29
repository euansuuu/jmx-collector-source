// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.crypto.key.kms;

import com.google.common.base.Strings;
import org.apache.hadoop.crypto.key.KeyProviderFactory;
import java.util.Collection;
import java.util.Queue;
import org.apache.hadoop.security.SecurityUtil;
import java.net.InetSocketAddress;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.security.token.TokenIdentifier;
import org.apache.hadoop.security.token.Token;
import org.apache.hadoop.security.Credentials;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Preconditions;
import java.util.concurrent.ExecutionException;
import java.net.SocketTimeoutException;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.ArrayList;
import java.io.InputStream;
import org.apache.hadoop.util.HttpExceptionUtils;
import org.apache.hadoop.security.authentication.client.AuthenticationException;
import org.apache.hadoop.security.authentication.client.AuthenticatedURL;
import java.lang.reflect.UndeclaredThrowableException;
import java.security.PrivilegedExceptionAction;
import javax.net.ssl.HttpsURLConnection;
import java.net.HttpURLConnection;
import java.net.URISyntaxException;
import org.apache.http.client.utils.URIBuilder;
import java.net.URLEncoder;
import java.net.MalformedURLException;
import org.apache.hadoop.security.ProviderUtils;
import org.apache.hadoop.fs.Path;
import java.security.GeneralSecurityException;
import java.net.URL;
import org.apache.hadoop.conf.Configuration;
import java.net.URI;
import java.io.IOException;
import java.io.Writer;
import org.codehaus.jackson.map.ObjectMapper;
import java.io.OutputStreamWriter;
import org.apache.commons.io.Charsets;
import java.io.OutputStream;
import java.util.Date;
import java.util.Iterator;
import org.apache.commons.codec.binary.Base64;
import java.util.Map;
import java.util.LinkedList;
import java.util.List;
import org.apache.hadoop.security.UserGroupInformation;
import org.apache.hadoop.security.token.delegation.web.DelegationTokenAuthenticatedURL;
import org.apache.hadoop.security.authentication.client.ConnectionConfigurator;
import org.apache.hadoop.security.ssl.SSLFactory;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.crypto.key.KeyProviderDelegationTokenExtension;
import org.apache.hadoop.crypto.key.KeyProviderCryptoExtension;
import org.apache.hadoop.crypto.key.KeyProvider;

@InterfaceAudience.Private
public class KMSClientProvider extends KeyProvider implements KeyProviderCryptoExtension.CryptoExtension, KeyProviderDelegationTokenExtension.DelegationTokenExtension
{
    private static final String INVALID_SIGNATURE = "Invalid signature";
    private static final String ANONYMOUS_REQUESTS_DISALLOWED = "Anonymous requests are disallowed";
    public static final String TOKEN_KIND = "kms-dt";
    public static final String SCHEME_NAME = "kms";
    private static final String UTF8 = "UTF-8";
    private static final String CONTENT_TYPE = "Content-Type";
    private static final String APPLICATION_JSON_MIME = "application/json";
    private static final String HTTP_GET = "GET";
    private static final String HTTP_POST = "POST";
    private static final String HTTP_PUT = "PUT";
    private static final String HTTP_DELETE = "DELETE";
    private static final String CONFIG_PREFIX = "hadoop.security.kms.client.";
    public static final String TIMEOUT_ATTR = "hadoop.security.kms.client.timeout";
    public static final int DEFAULT_TIMEOUT = 60;
    public static final String AUTH_RETRY = "hadoop.security.kms.client.authentication.retry-count";
    public static final int DEFAULT_AUTH_RETRY = 1;
    private final ValueQueue<KeyProviderCryptoExtension.EncryptedKeyVersion> encKeyVersionQueue;
    private String kmsUrl;
    private SSLFactory sslFactory;
    private ConnectionConfigurator configurator;
    private DelegationTokenAuthenticatedURL.Token authToken;
    private final int authRetry;
    private final UserGroupInformation actualUgi;
    
    private static List<KeyProviderCryptoExtension.EncryptedKeyVersion> parseJSONEncKeyVersion(final String keyName, final List valueList) {
        final List<KeyProviderCryptoExtension.EncryptedKeyVersion> ekvs = new LinkedList<KeyProviderCryptoExtension.EncryptedKeyVersion>();
        if (!valueList.isEmpty()) {
            for (final Object values : valueList) {
                final Map valueMap = (Map)values;
                final String versionName = checkNotNull((String)valueMap.get("versionName"), "versionName");
                final byte[] iv = Base64.decodeBase64(checkNotNull((String)valueMap.get("iv"), "iv"));
                final Map encValueMap = checkNotNull((Map)valueMap.get("encryptedKeyVersion"), "encryptedKeyVersion");
                final String encVersionName = checkNotNull((String)encValueMap.get("versionName"), "versionName");
                final byte[] encKeyMaterial = Base64.decodeBase64(checkNotNull((String)encValueMap.get("material"), "material"));
                ekvs.add(new KMSEncryptedKeyVersion(keyName, versionName, iv, encVersionName, encKeyMaterial));
            }
        }
        return ekvs;
    }
    
    private static KeyVersion parseJSONKeyVersion(final Map valueMap) {
        KeyVersion keyVersion = null;
        if (!valueMap.isEmpty()) {
            final byte[] material = (byte[])(valueMap.containsKey("material") ? Base64.decodeBase64(valueMap.get("material")) : null);
            final String versionName = valueMap.get("versionName");
            final String keyName = valueMap.get("name");
            keyVersion = new KMSKeyVersion(keyName, versionName, material);
        }
        return keyVersion;
    }
    
    private static Metadata parseJSONMetadata(final Map valueMap) {
        Metadata metadata = null;
        if (!valueMap.isEmpty()) {
            metadata = new KMSMetadata(valueMap.get("cipher"), valueMap.get("length"), valueMap.get("description"), valueMap.get("attributes"), new Date(valueMap.get("created")), valueMap.get("versions"));
        }
        return metadata;
    }
    
    private static void writeJson(final Map map, final OutputStream os) throws IOException {
        final Writer writer = new OutputStreamWriter(os, Charsets.UTF_8);
        final ObjectMapper jsonMapper = new ObjectMapper();
        jsonMapper.writerWithDefaultPrettyPrinter().writeValue(writer, map);
    }
    
    public static <T> T checkNotNull(final T o, final String name) throws IllegalArgumentException {
        if (o == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' cannot be null");
        }
        return o;
    }
    
    public static String checkNotEmpty(final String s, final String name) throws IllegalArgumentException {
        checkNotNull(s, name);
        if (s.isEmpty()) {
            throw new IllegalArgumentException("Parameter '" + name + "' cannot be empty");
        }
        return s;
    }
    
    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("KMSClientProvider[");
        sb.append(this.kmsUrl).append("]");
        return sb.toString();
    }
    
    public KMSClientProvider(final URI uri, final Configuration conf) throws IOException {
        super(conf);
        this.kmsUrl = createServiceURL(extractKMSPath(uri));
        if ("https".equalsIgnoreCase(new URL(this.kmsUrl).getProtocol())) {
            this.sslFactory = new SSLFactory(SSLFactory.Mode.CLIENT, conf);
            try {
                this.sslFactory.init();
            }
            catch (final GeneralSecurityException ex) {
                throw new IOException(ex);
            }
        }
        final int timeout = conf.getInt("hadoop.security.kms.client.timeout", 60);
        this.authRetry = conf.getInt("hadoop.security.kms.client.authentication.retry-count", 1);
        this.configurator = new TimeoutConnConfigurator(timeout, this.sslFactory);
        this.encKeyVersionQueue = new ValueQueue<KeyProviderCryptoExtension.EncryptedKeyVersion>(conf.getInt("hadoop.security.kms.client.encrypted.key.cache.size", 500), conf.getFloat("hadoop.security.kms.client.encrypted.key.cache.low-watermark", 0.3f), conf.getInt("hadoop.security.kms.client.encrypted.key.cache.expiry", 43200000), conf.getInt("hadoop.security.kms.client.encrypted.key.cache.num.refill.threads", 2), new EncryptedQueueRefiller());
        this.authToken = new DelegationTokenAuthenticatedURL.Token();
        this.actualUgi = ((UserGroupInformation.getCurrentUser().getAuthenticationMethod() == UserGroupInformation.AuthenticationMethod.PROXY) ? UserGroupInformation.getCurrentUser().getRealUser() : UserGroupInformation.getCurrentUser());
    }
    
    private static Path extractKMSPath(final URI uri) throws MalformedURLException, IOException {
        return ProviderUtils.unnestUri(uri);
    }
    
    private static String createServiceURL(final Path path) throws IOException {
        String str = new URL(path.toString()).toExternalForm();
        if (str.endsWith("/")) {
            str = str.substring(0, str.length() - 1);
        }
        return new URL(str + "/v1" + "/").toExternalForm();
    }
    
    private URL createURL(final String collection, final String resource, final String subResource, final Map<String, ?> parameters) throws IOException {
        try {
            final StringBuilder sb = new StringBuilder();
            sb.append(this.kmsUrl);
            if (collection != null) {
                sb.append(collection);
                if (resource != null) {
                    sb.append("/").append(URLEncoder.encode(resource, "UTF-8"));
                    if (subResource != null) {
                        sb.append("/").append(subResource);
                    }
                }
            }
            final URIBuilder uriBuilder = new URIBuilder(sb.toString());
            if (parameters != null) {
                for (final Map.Entry<String, ?> param : parameters.entrySet()) {
                    final Object value = param.getValue();
                    if (value instanceof String) {
                        uriBuilder.addParameter(param.getKey(), (String)value);
                    }
                    else {
                        for (final String s : (String[])value) {
                            uriBuilder.addParameter(param.getKey(), s);
                        }
                    }
                }
            }
            return uriBuilder.build().toURL();
        }
        catch (final URISyntaxException ex) {
            throw new IOException(ex);
        }
    }
    
    private HttpURLConnection configureConnection(final HttpURLConnection conn) throws IOException {
        if (this.sslFactory != null) {
            final HttpsURLConnection httpsConn = (HttpsURLConnection)conn;
            try {
                httpsConn.setSSLSocketFactory(this.sslFactory.createSSLSocketFactory());
            }
            catch (final GeneralSecurityException ex) {
                throw new IOException(ex);
            }
            httpsConn.setHostnameVerifier(this.sslFactory.getHostnameVerifier());
        }
        return conn;
    }
    
    private HttpURLConnection createConnection(final URL url, final String method) throws IOException {
        HttpURLConnection conn;
        try {
            final UserGroupInformation currentUgi = UserGroupInformation.getCurrentUser();
            final String doAsUser = (currentUgi.getAuthenticationMethod() == UserGroupInformation.AuthenticationMethod.PROXY) ? currentUgi.getShortUserName() : null;
            conn = this.actualUgi.doAs((PrivilegedExceptionAction<HttpURLConnection>)new PrivilegedExceptionAction<HttpURLConnection>() {
                @Override
                public HttpURLConnection run() throws Exception {
                    final DelegationTokenAuthenticatedURL authUrl = new DelegationTokenAuthenticatedURL(KMSClientProvider.this.configurator);
                    return authUrl.openConnection(url, KMSClientProvider.this.authToken, doAsUser);
                }
            });
        }
        catch (final IOException ex) {
            throw ex;
        }
        catch (final UndeclaredThrowableException ex2) {
            throw new IOException(ex2.getUndeclaredThrowable());
        }
        catch (final Exception ex3) {
            throw new IOException(ex3);
        }
        conn.setUseCaches(false);
        conn.setRequestMethod(method);
        if (method.equals("POST") || method.equals("PUT")) {
            conn.setDoOutput(true);
        }
        conn = this.configureConnection(conn);
        return conn;
    }
    
    private <T> T call(final HttpURLConnection conn, final Map jsonOutput, final int expectedResponse, final Class<T> klass) throws IOException {
        return this.call(conn, jsonOutput, expectedResponse, klass, this.authRetry);
    }
    
    private <T> T call(HttpURLConnection conn, final Map jsonOutput, final int expectedResponse, final Class<T> klass, final int authRetryCount) throws IOException {
        T ret = null;
        try {
            if (jsonOutput != null) {
                writeJson(jsonOutput, conn.getOutputStream());
            }
        }
        catch (final IOException ex) {
            conn.getInputStream().close();
            throw ex;
        }
        if ((conn.getResponseCode() == 403 && (conn.getResponseMessage().equals("Anonymous requests are disallowed") || conn.getResponseMessage().contains("Invalid signature"))) || conn.getResponseCode() == 401) {
            this.authToken = new DelegationTokenAuthenticatedURL.Token();
            if (authRetryCount > 0) {
                final String contentType = conn.getRequestProperty("Content-Type");
                final String requestMethod = conn.getRequestMethod();
                final URL url = conn.getURL();
                conn = this.createConnection(url, requestMethod);
                conn.setRequestProperty("Content-Type", contentType);
                return (T)this.call(conn, jsonOutput, expectedResponse, (Class<Object>)klass, authRetryCount - 1);
            }
        }
        try {
            AuthenticatedURL.extractToken(conn, this.authToken);
        }
        catch (final AuthenticationException ex3) {}
        HttpExceptionUtils.validateResponse(conn, expectedResponse);
        if ("application/json".equalsIgnoreCase(conn.getContentType()) && klass != null) {
            final ObjectMapper mapper = new ObjectMapper();
            InputStream is = null;
            try {
                is = conn.getInputStream();
                ret = mapper.readValue(is, klass);
            }
            catch (final IOException ex2) {
                if (is != null) {
                    is.close();
                }
                throw ex2;
            }
            finally {
                if (is != null) {
                    is.close();
                }
            }
        }
        return ret;
    }
    
    @Override
    public KeyVersion getKeyVersion(final String versionName) throws IOException {
        checkNotEmpty(versionName, "versionName");
        final URL url = this.createURL("keyversion", versionName, null, null);
        final HttpURLConnection conn = this.createConnection(url, "GET");
        final Map response = this.call(conn, null, 200, Map.class);
        return parseJSONKeyVersion(response);
    }
    
    @Override
    public KeyVersion getCurrentKey(final String name) throws IOException {
        checkNotEmpty(name, "name");
        final URL url = this.createURL("key", name, "_currentversion", null);
        final HttpURLConnection conn = this.createConnection(url, "GET");
        final Map response = this.call(conn, null, 200, Map.class);
        return parseJSONKeyVersion(response);
    }
    
    @Override
    public List<String> getKeys() throws IOException {
        final URL url = this.createURL("keys/names", null, null, null);
        final HttpURLConnection conn = this.createConnection(url, "GET");
        final List response = this.call(conn, null, 200, List.class);
        return response;
    }
    
    private List<String[]> createKeySets(final String[] keyNames) {
        final List<String[]> list = new ArrayList<String[]>();
        List<String> batch = new ArrayList<String>();
        int batchLen = 0;
        for (final String name : keyNames) {
            final int additionalLen = "key".length() + 1 + name.length();
            batchLen += additionalLen;
            if (batchLen > 1500) {
                list.add(batch.toArray(new String[batch.size()]));
                batch = new ArrayList<String>();
                batchLen = additionalLen;
            }
            batch.add(name);
        }
        if (!batch.isEmpty()) {
            list.add(batch.toArray(new String[batch.size()]));
        }
        return list;
    }
    
    @Override
    public Metadata[] getKeysMetadata(final String... keyNames) throws IOException {
        final List<Metadata> keysMetadata = new ArrayList<Metadata>();
        final List<String[]> keySets = this.createKeySets(keyNames);
        for (final String[] keySet : keySets) {
            if (keyNames.length > 0) {
                final Map<String, Object> queryStr = new HashMap<String, Object>();
                queryStr.put("key", keySet);
                final URL url = this.createURL("keys/metadata", null, null, queryStr);
                final HttpURLConnection conn = this.createConnection(url, "GET");
                final List<Map> list = this.call(conn, null, 200, List.class);
                for (final Map map : list) {
                    keysMetadata.add(parseJSONMetadata(map));
                }
            }
        }
        return keysMetadata.toArray(new Metadata[keysMetadata.size()]);
    }
    
    private KeyVersion createKeyInternal(final String name, final byte[] material, final Options options) throws NoSuchAlgorithmException, IOException {
        checkNotEmpty(name, "name");
        checkNotNull(options, "options");
        final Map<String, Object> jsonKey = new HashMap<String, Object>();
        jsonKey.put("name", name);
        jsonKey.put("cipher", options.getCipher());
        jsonKey.put("length", options.getBitLength());
        if (material != null) {
            jsonKey.put("material", Base64.encodeBase64String(material));
        }
        if (options.getDescription() != null) {
            jsonKey.put("description", options.getDescription());
        }
        if (options.getAttributes() != null && !options.getAttributes().isEmpty()) {
            jsonKey.put("attributes", options.getAttributes());
        }
        final URL url = this.createURL("keys", null, null, null);
        final HttpURLConnection conn = this.createConnection(url, "POST");
        conn.setRequestProperty("Content-Type", "application/json");
        final Map response = this.call(conn, jsonKey, 201, Map.class);
        return parseJSONKeyVersion(response);
    }
    
    @Override
    public KeyVersion createKey(final String name, final Options options) throws NoSuchAlgorithmException, IOException {
        return this.createKeyInternal(name, null, options);
    }
    
    @Override
    public KeyVersion createKey(final String name, final byte[] material, final Options options) throws IOException {
        checkNotNull(material, "material");
        try {
            return this.createKeyInternal(name, material, options);
        }
        catch (final NoSuchAlgorithmException ex) {
            throw new RuntimeException("It should not happen", ex);
        }
    }
    
    private KeyVersion rollNewVersionInternal(final String name, final byte[] material) throws NoSuchAlgorithmException, IOException {
        checkNotEmpty(name, "name");
        final Map<String, String> jsonMaterial = new HashMap<String, String>();
        if (material != null) {
            jsonMaterial.put("material", Base64.encodeBase64String(material));
        }
        final URL url = this.createURL("key", name, null, null);
        final HttpURLConnection conn = this.createConnection(url, "POST");
        conn.setRequestProperty("Content-Type", "application/json");
        final Map response = this.call(conn, jsonMaterial, 200, Map.class);
        final KeyVersion keyVersion = parseJSONKeyVersion(response);
        this.encKeyVersionQueue.drain(name);
        return keyVersion;
    }
    
    @Override
    public KeyVersion rollNewVersion(final String name) throws NoSuchAlgorithmException, IOException {
        return this.rollNewVersionInternal(name, null);
    }
    
    @Override
    public KeyVersion rollNewVersion(final String name, final byte[] material) throws IOException {
        checkNotNull(material, "material");
        try {
            return this.rollNewVersionInternal(name, material);
        }
        catch (final NoSuchAlgorithmException ex) {
            throw new RuntimeException("It should not happen", ex);
        }
    }
    
    @Override
    public KeyProviderCryptoExtension.EncryptedKeyVersion generateEncryptedKey(final String encryptionKeyName) throws IOException, GeneralSecurityException {
        try {
            return this.encKeyVersionQueue.getNext(encryptionKeyName);
        }
        catch (final ExecutionException e) {
            if (e.getCause() instanceof SocketTimeoutException) {
                throw (SocketTimeoutException)e.getCause();
            }
            throw new IOException(e);
        }
    }
    
    @Override
    public KeyVersion decryptEncryptedKey(final KeyProviderCryptoExtension.EncryptedKeyVersion encryptedKeyVersion) throws IOException, GeneralSecurityException {
        checkNotNull(encryptedKeyVersion.getEncryptionKeyVersionName(), "versionName");
        checkNotNull(encryptedKeyVersion.getEncryptedKeyIv(), "iv");
        Preconditions.checkArgument(encryptedKeyVersion.getEncryptedKeyVersion().getVersionName().equals("EEK"), "encryptedKey version name must be '%s', is '%s'", "EEK", encryptedKeyVersion.getEncryptedKeyVersion().getVersionName());
        checkNotNull(encryptedKeyVersion.getEncryptedKeyVersion(), "encryptedKey");
        final Map<String, String> params = new HashMap<String, String>();
        params.put("eek_op", "decrypt");
        final Map<String, Object> jsonPayload = new HashMap<String, Object>();
        jsonPayload.put("name", encryptedKeyVersion.getEncryptionKeyName());
        jsonPayload.put("iv", Base64.encodeBase64String(encryptedKeyVersion.getEncryptedKeyIv()));
        jsonPayload.put("material", Base64.encodeBase64String(encryptedKeyVersion.getEncryptedKeyVersion().getMaterial()));
        final URL url = this.createURL("keyversion", encryptedKeyVersion.getEncryptionKeyVersionName(), "_eek", params);
        final HttpURLConnection conn = this.createConnection(url, "POST");
        conn.setRequestProperty("Content-Type", "application/json");
        final Map response = this.call(conn, jsonPayload, 200, Map.class);
        return parseJSONKeyVersion(response);
    }
    
    @Override
    public List<KeyVersion> getKeyVersions(final String name) throws IOException {
        checkNotEmpty(name, "name");
        final URL url = this.createURL("key", name, "_versions", null);
        final HttpURLConnection conn = this.createConnection(url, "GET");
        final List response = this.call(conn, null, 200, List.class);
        List<KeyVersion> versions = null;
        if (!response.isEmpty()) {
            versions = new ArrayList<KeyVersion>();
            for (final Object obj : response) {
                versions.add(parseJSONKeyVersion((Map)obj));
            }
        }
        return versions;
    }
    
    @Override
    public Metadata getMetadata(final String name) throws IOException {
        checkNotEmpty(name, "name");
        final URL url = this.createURL("key", name, "_metadata", null);
        final HttpURLConnection conn = this.createConnection(url, "GET");
        final Map response = this.call(conn, null, 200, Map.class);
        return parseJSONMetadata(response);
    }
    
    @Override
    public void deleteKey(final String name) throws IOException {
        checkNotEmpty(name, "name");
        final URL url = this.createURL("key", name, null, null);
        final HttpURLConnection conn = this.createConnection(url, "DELETE");
        this.call(conn, null, 200, (Class<Object>)null);
    }
    
    @Override
    public void flush() throws IOException {
    }
    
    @Override
    public void warmUpEncryptedKeys(final String... keyNames) throws IOException {
        try {
            this.encKeyVersionQueue.initializeQueuesForKeys(keyNames);
        }
        catch (final ExecutionException e) {
            throw new IOException(e);
        }
    }
    
    @Override
    public void drain(final String keyName) {
        this.encKeyVersionQueue.drain(keyName);
    }
    
    @VisibleForTesting
    public int getEncKeyQueueSize(final String keyName) throws IOException {
        try {
            return this.encKeyVersionQueue.getSize(keyName);
        }
        catch (final ExecutionException e) {
            throw new IOException(e);
        }
    }
    
    @Override
    public Token<?>[] addDelegationTokens(final String renewer, final Credentials credentials) throws IOException {
        Token<?>[] tokens = null;
        final Text dtService = this.getDelegationTokenService();
        Token<?> token = credentials.getToken(dtService);
        if (token == null) {
            final URL url = this.createURL(null, null, null, null);
            final DelegationTokenAuthenticatedURL authUrl = new DelegationTokenAuthenticatedURL(this.configurator);
            try {
                final UserGroupInformation currentUgi = UserGroupInformation.getCurrentUser();
                final String doAsUser = (currentUgi.getAuthenticationMethod() == UserGroupInformation.AuthenticationMethod.PROXY) ? currentUgi.getShortUserName() : null;
                token = this.actualUgi.doAs((PrivilegedExceptionAction<Token<?>>)new PrivilegedExceptionAction<Token<?>>() {
                    @Override
                    public Token<?> run() throws Exception {
                        return authUrl.getDelegationToken(url, new DelegationTokenAuthenticatedURL.Token(), renewer, doAsUser);
                    }
                });
                if (token == null) {
                    throw new IOException("Got NULL as delegation token");
                }
                credentials.addToken(token.getService(), (Token<? extends TokenIdentifier>)token);
                tokens = new Token[] { token };
            }
            catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            catch (final Exception e2) {
                throw new IOException(e2);
            }
        }
        return tokens;
    }
    
    private Text getDelegationTokenService() throws IOException {
        final URL url = new URL(this.kmsUrl);
        final InetSocketAddress addr = new InetSocketAddress(url.getHost(), url.getPort());
        final Text dtService = SecurityUtil.buildTokenService(addr);
        return dtService;
    }
    
    @Override
    public void close() throws IOException {
        try {
            this.encKeyVersionQueue.shutdown();
        }
        catch (final Exception e) {
            throw new IOException(e);
        }
        finally {
            if (this.sslFactory != null) {
                this.sslFactory.destroy();
            }
        }
    }
    
    @VisibleForTesting
    String getKMSUrl() {
        return this.kmsUrl;
    }
    
    private class EncryptedQueueRefiller implements ValueQueue.QueueRefiller<KeyProviderCryptoExtension.EncryptedKeyVersion>
    {
        @Override
        public void fillQueueForKey(final String keyName, final Queue<KeyProviderCryptoExtension.EncryptedKeyVersion> keyQueue, final int numEKVs) throws IOException {
            KMSClientProvider.checkNotNull(keyName, "keyName");
            final Map<String, String> params = new HashMap<String, String>();
            params.put("eek_op", "generate");
            params.put("num_keys", "" + numEKVs);
            final URL url = KMSClientProvider.this.createURL("key", keyName, "_eek", params);
            final HttpURLConnection conn = KMSClientProvider.this.createConnection(url, "GET");
            conn.setRequestProperty("Content-Type", "application/json");
            final List response = (List)KMSClientProvider.this.call(conn, null, 200, (Class<Object>)List.class);
            final List<KeyProviderCryptoExtension.EncryptedKeyVersion> ekvs = parseJSONEncKeyVersion(keyName, response);
            keyQueue.addAll((Collection<?>)ekvs);
        }
    }
    
    public static class KMSEncryptedKeyVersion extends KeyProviderCryptoExtension.EncryptedKeyVersion
    {
        public KMSEncryptedKeyVersion(final String keyName, final String keyVersionName, final byte[] iv, final String encryptedVersionName, final byte[] keyMaterial) {
            super(keyName, keyVersionName, iv, new KMSKeyVersion(null, encryptedVersionName, keyMaterial));
        }
    }
    
    public static class Factory extends KeyProviderFactory
    {
        @Override
        public KeyProvider createProvider(final URI providerUri, final Configuration conf) throws IOException {
            if (!"kms".equals(providerUri.getScheme())) {
                return null;
            }
            final URL origUrl = new URL(extractKMSPath(providerUri).toString());
            final String authority = origUrl.getAuthority();
            if (Strings.isNullOrEmpty(authority)) {
                throw new IOException("No valid authority in kms uri [" + origUrl + "]");
            }
            int port = -1;
            String hostsPart = authority;
            if (authority.contains(":")) {
                final String[] t = authority.split(":");
                try {
                    port = Integer.parseInt(t[1]);
                }
                catch (final Exception e) {
                    throw new IOException("Could not parse port in kms uri [" + origUrl + "]");
                }
                hostsPart = t[0];
            }
            return this.createProvider(providerUri, conf, origUrl, port, hostsPart);
        }
        
        private KeyProvider createProvider(final URI providerUri, final Configuration conf, final URL origUrl, final int port, final String hostsPart) throws IOException {
            final String[] hosts = hostsPart.split(";");
            if (hosts.length == 1) {
                return new KMSClientProvider(providerUri, conf);
            }
            final KMSClientProvider[] providers = new KMSClientProvider[hosts.length];
            for (int i = 0; i < hosts.length; ++i) {
                try {
                    providers[i] = new KMSClientProvider(new URI("kms", origUrl.getProtocol(), hosts[i], port, origUrl.getPath(), null, null), conf);
                }
                catch (final URISyntaxException e) {
                    throw new IOException("Could not instantiate KMSProvider..", e);
                }
            }
            return new LoadBalancingKMSClientProvider(providers, conf);
        }
    }
    
    private static class TimeoutConnConfigurator implements ConnectionConfigurator
    {
        private ConnectionConfigurator cc;
        private int timeout;
        
        public TimeoutConnConfigurator(final int timeout, final ConnectionConfigurator cc) {
            this.timeout = timeout;
            this.cc = cc;
        }
        
        @Override
        public HttpURLConnection configure(HttpURLConnection conn) throws IOException {
            if (this.cc != null) {
                conn = this.cc.configure(conn);
            }
            conn.setConnectTimeout(this.timeout * 1000);
            conn.setReadTimeout(this.timeout * 1000);
            return conn;
        }
    }
    
    public static class KMSKeyVersion extends KeyVersion
    {
        public KMSKeyVersion(final String keyName, final String versionName, final byte[] material) {
            super(keyName, versionName, material);
        }
    }
    
    public static class KMSMetadata extends Metadata
    {
        public KMSMetadata(final String cipher, final int bitLength, final String description, final Map<String, String> attributes, final Date created, final int versions) {
            super(cipher, bitLength, description, attributes, created, versions);
        }
    }
}
