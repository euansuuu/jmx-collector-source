// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security.ssl;

import org.apache.hadoop.util.PlatformName;
import javax.net.ssl.HttpsURLConnection;
import java.net.HttpURLConnection;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.SSLServerSocketFactory;
import javax.net.ssl.SSLEngine;
import org.apache.hadoop.util.StringUtils;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import org.apache.hadoop.util.ReflectionUtils;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLContext;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.security.authentication.client.ConnectionConfigurator;

@InterfaceAudience.Private
@InterfaceStability.Evolving
public class SSLFactory implements ConnectionConfigurator
{
    public static final String SSL_REQUIRE_CLIENT_CERT_KEY = "hadoop.ssl.require.client.cert";
    public static final String SSL_HOSTNAME_VERIFIER_KEY = "hadoop.ssl.hostname.verifier";
    public static final String SSL_CLIENT_CONF_KEY = "hadoop.ssl.client.conf";
    public static final String SSL_SERVER_CONF_KEY = "hadoop.ssl.server.conf";
    public static final String SSLCERTIFICATE;
    public static final boolean DEFAULT_SSL_REQUIRE_CLIENT_CERT = false;
    public static final String KEYSTORES_FACTORY_CLASS_KEY = "hadoop.ssl.keystores.factory.class";
    public static final String SSL_ENABLED_PROTOCOLS = "hadoop.ssl.enabled.protocols";
    public static final String DEFAULT_SSL_ENABLED_PROTOCOLS = "TLSv1";
    private Configuration conf;
    private Mode mode;
    private boolean requireClientCert;
    private SSLContext context;
    private HostnameVerifier hostnameVerifier;
    private KeyStoresFactory keystoresFactory;
    private String[] enabledProtocols;
    
    public SSLFactory(final Mode mode, final Configuration conf) {
        this.enabledProtocols = null;
        this.conf = conf;
        if (mode == null) {
            throw new IllegalArgumentException("mode cannot be NULL");
        }
        this.mode = mode;
        this.requireClientCert = conf.getBoolean("hadoop.ssl.require.client.cert", false);
        final Configuration sslConf = this.readSSLConfiguration(mode);
        final Class<? extends KeyStoresFactory> klass = conf.getClass("hadoop.ssl.keystores.factory.class", FileBasedKeyStoresFactory.class, KeyStoresFactory.class);
        this.keystoresFactory = ReflectionUtils.newInstance(klass, sslConf);
        this.enabledProtocols = conf.getStrings("hadoop.ssl.enabled.protocols", "TLSv1");
    }
    
    private Configuration readSSLConfiguration(final Mode mode) {
        final Configuration sslConf = new Configuration(false);
        sslConf.setBoolean("hadoop.ssl.require.client.cert", this.requireClientCert);
        String sslConfResource;
        if (mode == Mode.CLIENT) {
            sslConfResource = this.conf.get("hadoop.ssl.client.conf", "ssl-client.xml");
        }
        else {
            sslConfResource = this.conf.get("hadoop.ssl.server.conf", "ssl-server.xml");
        }
        sslConf.addResource(sslConfResource);
        return sslConf;
    }
    
    public void init() throws GeneralSecurityException, IOException {
        this.keystoresFactory.init(this.mode);
        (this.context = SSLContext.getInstance("TLS")).init(this.keystoresFactory.getKeyManagers(), this.keystoresFactory.getTrustManagers(), null);
        this.context.getDefaultSSLParameters().setProtocols(this.enabledProtocols);
        this.hostnameVerifier = this.getHostnameVerifier(this.conf);
    }
    
    private HostnameVerifier getHostnameVerifier(final Configuration conf) throws GeneralSecurityException, IOException {
        return getHostnameVerifier(StringUtils.toUpperCase(conf.get("hadoop.ssl.hostname.verifier", "DEFAULT").trim()));
    }
    
    public static HostnameVerifier getHostnameVerifier(final String verifier) throws GeneralSecurityException, IOException {
        HostnameVerifier hostnameVerifier;
        if (verifier.equals("DEFAULT")) {
            hostnameVerifier = SSLHostnameVerifier.DEFAULT;
        }
        else if (verifier.equals("DEFAULT_AND_LOCALHOST")) {
            hostnameVerifier = SSLHostnameVerifier.DEFAULT_AND_LOCALHOST;
        }
        else if (verifier.equals("STRICT")) {
            hostnameVerifier = SSLHostnameVerifier.STRICT;
        }
        else if (verifier.equals("STRICT_IE6")) {
            hostnameVerifier = SSLHostnameVerifier.STRICT_IE6;
        }
        else {
            if (!verifier.equals("ALLOW_ALL")) {
                throw new GeneralSecurityException("Invalid hostname verifier: " + verifier);
            }
            hostnameVerifier = SSLHostnameVerifier.ALLOW_ALL;
        }
        return hostnameVerifier;
    }
    
    public void destroy() {
        this.keystoresFactory.destroy();
    }
    
    public KeyStoresFactory getKeystoresFactory() {
        return this.keystoresFactory;
    }
    
    public SSLEngine createSSLEngine() throws GeneralSecurityException, IOException {
        final SSLEngine sslEngine = this.context.createSSLEngine();
        if (this.mode == Mode.CLIENT) {
            sslEngine.setUseClientMode(true);
        }
        else {
            sslEngine.setUseClientMode(false);
            sslEngine.setNeedClientAuth(this.requireClientCert);
        }
        sslEngine.setEnabledProtocols(this.enabledProtocols);
        return sslEngine;
    }
    
    public SSLServerSocketFactory createSSLServerSocketFactory() throws GeneralSecurityException, IOException {
        if (this.mode != Mode.SERVER) {
            throw new IllegalStateException("Factory is in CLIENT mode");
        }
        return this.context.getServerSocketFactory();
    }
    
    public SSLSocketFactory createSSLSocketFactory() throws GeneralSecurityException, IOException {
        if (this.mode != Mode.CLIENT) {
            throw new IllegalStateException("Factory is in CLIENT mode");
        }
        return this.context.getSocketFactory();
    }
    
    public HostnameVerifier getHostnameVerifier() {
        if (this.mode != Mode.CLIENT) {
            throw new IllegalStateException("Factory is in CLIENT mode");
        }
        return this.hostnameVerifier;
    }
    
    public boolean isClientCertRequired() {
        return this.requireClientCert;
    }
    
    @Override
    public HttpURLConnection configure(HttpURLConnection conn) throws IOException {
        if (conn instanceof HttpsURLConnection) {
            final HttpsURLConnection sslConn = (HttpsURLConnection)conn;
            try {
                sslConn.setSSLSocketFactory(this.createSSLSocketFactory());
            }
            catch (final GeneralSecurityException ex) {
                throw new IOException(ex);
            }
            sslConn.setHostnameVerifier(this.getHostnameVerifier());
            conn = sslConn;
        }
        return conn;
    }
    
    static {
        SSLCERTIFICATE = (PlatformName.IBM_JAVA ? "ibmX509" : "SunX509");
    }
    
    @InterfaceAudience.Private
    public enum Mode
    {
        CLIENT, 
        SERVER;
    }
}
