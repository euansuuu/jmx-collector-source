// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security;

import java.util.Arrays;
import sun.net.util.IPAddressUtil;
import sun.net.dns.ResolverConfiguration;
import java.util.List;
import org.apache.commons.logging.LogFactory;
import java.security.PrivilegedExceptionAction;
import java.security.PrivilegedAction;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.security.token.Token;
import org.apache.hadoop.security.token.TokenInfo;
import java.util.Iterator;
import java.net.InetSocketAddress;
import org.apache.hadoop.net.NetUtils;
import java.net.URI;
import org.apache.hadoop.conf.Configuration;
import java.net.UnknownHostException;
import org.apache.hadoop.util.StringUtils;
import java.net.InetAddress;
import java.io.IOException;
import javax.security.auth.kerberos.KerberosTicket;
import javax.security.auth.kerberos.KerberosPrincipal;
import java.util.ServiceLoader;
import com.google.common.annotations.VisibleForTesting;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Evolving
public class SecurityUtil
{
    public static final Log LOG;
    public static final String HOSTNAME_PATTERN = "_HOST";
    public static final String FAILED_TO_GET_UGI_MSG_HEADER = "Failed to obtain user group information:";
    @VisibleForTesting
    static boolean useIpForTokenService;
    @VisibleForTesting
    static HostResolver hostResolver;
    private static ServiceLoader<SecurityInfo> securityInfoProviders;
    private static SecurityInfo[] testProviders;
    
    @InterfaceAudience.Private
    @VisibleForTesting
    public static void setTokenServiceUseIp(final boolean flag) {
        SecurityUtil.hostResolver = ((SecurityUtil.useIpForTokenService = flag) ? new StandardHostResolver() : new QualifiedHostResolver());
    }
    
    static boolean isTGSPrincipal(final KerberosPrincipal principal) {
        return principal != null && principal.getName().equals("krbtgt/" + principal.getRealm() + "@" + principal.getRealm());
    }
    
    protected static boolean isOriginalTGT(final KerberosTicket ticket) {
        return isTGSPrincipal(ticket.getServer());
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static String getServerPrincipal(final String principalConfig, final String hostname) throws IOException {
        final String[] components = getComponents(principalConfig);
        if (components == null || components.length != 3 || !components[1].equals("_HOST")) {
            return principalConfig;
        }
        return replacePattern(components, hostname);
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static String getServerPrincipal(final String principalConfig, final InetAddress addr) throws IOException {
        final String[] components = getComponents(principalConfig);
        if (components == null || components.length != 3 || !components[1].equals("_HOST")) {
            return principalConfig;
        }
        if (addr == null) {
            throw new IOException("Can't replace _HOST pattern since client address is null");
        }
        return replacePattern(components, addr.getCanonicalHostName());
    }
    
    private static String[] getComponents(final String principalConfig) {
        if (principalConfig == null) {
            return null;
        }
        return principalConfig.split("[/@]");
    }
    
    private static String replacePattern(final String[] components, final String hostname) throws IOException {
        String fqdn = hostname;
        if (fqdn == null || fqdn.isEmpty() || fqdn.equals("0.0.0.0")) {
            fqdn = getLocalHostName();
        }
        return components[0] + "/" + StringUtils.toLowerCase(fqdn) + "@" + components[2];
    }
    
    static String getLocalHostName() throws UnknownHostException {
        return InetAddress.getLocalHost().getCanonicalHostName();
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static void login(final Configuration conf, final String keytabFileKey, final String userNameKey) throws IOException {
        login(conf, keytabFileKey, userNameKey, getLocalHostName());
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static void login(final Configuration conf, final String keytabFileKey, final String userNameKey, final String hostname) throws IOException {
        if (!UserGroupInformation.isSecurityEnabled()) {
            return;
        }
        final String keytabFilename = conf.get(keytabFileKey);
        if (keytabFilename == null || keytabFilename.length() == 0) {
            throw new IOException("Running in secure mode, but config doesn't have a keytab");
        }
        final String principalConfig = conf.get(userNameKey, System.getProperty("user.name"));
        final String principalName = getServerPrincipal(principalConfig, hostname);
        UserGroupInformation.loginUserFromKeytab(principalName, keytabFilename);
    }
    
    public static String buildDTServiceName(final URI uri, final int defPort) {
        final String authority = uri.getAuthority();
        if (authority == null) {
            return null;
        }
        final InetSocketAddress addr = NetUtils.createSocketAddr(authority, defPort);
        return buildTokenService(addr).toString();
    }
    
    public static String getHostFromPrincipal(final String principalName) {
        return new HadoopKerberosName(principalName).getHostName();
    }
    
    @InterfaceAudience.Private
    public static void setSecurityInfoProviders(final SecurityInfo... providers) {
        SecurityUtil.testProviders = providers;
    }
    
    public static KerberosInfo getKerberosInfo(final Class<?> protocol, final Configuration conf) {
        for (final SecurityInfo provider : SecurityUtil.testProviders) {
            final KerberosInfo result = provider.getKerberosInfo(protocol, conf);
            if (result != null) {
                return result;
            }
        }
        synchronized (SecurityUtil.securityInfoProviders) {
            for (final SecurityInfo provider2 : SecurityUtil.securityInfoProviders) {
                final KerberosInfo result2 = provider2.getKerberosInfo(protocol, conf);
                if (result2 != null) {
                    return result2;
                }
            }
        }
        return null;
    }
    
    public static TokenInfo getTokenInfo(final Class<?> protocol, final Configuration conf) {
        for (final SecurityInfo provider : SecurityUtil.testProviders) {
            final TokenInfo result = provider.getTokenInfo(protocol, conf);
            if (result != null) {
                return result;
            }
        }
        synchronized (SecurityUtil.securityInfoProviders) {
            for (final SecurityInfo provider2 : SecurityUtil.securityInfoProviders) {
                final TokenInfo result2 = provider2.getTokenInfo(protocol, conf);
                if (result2 != null) {
                    return result2;
                }
            }
        }
        return null;
    }
    
    public static InetSocketAddress getTokenServiceAddr(final Token<?> token) {
        return NetUtils.createSocketAddr(token.getService().toString());
    }
    
    public static void setTokenService(final Token<?> token, final InetSocketAddress addr) {
        final Text service = buildTokenService(addr);
        if (token != null) {
            token.setService(service);
            if (SecurityUtil.LOG.isDebugEnabled()) {
                SecurityUtil.LOG.debug("Acquired token " + token);
            }
        }
        else {
            SecurityUtil.LOG.warn("Failed to get token for service " + service);
        }
    }
    
    public static Text buildTokenService(final InetSocketAddress addr) {
        String host = null;
        if (SecurityUtil.useIpForTokenService) {
            if (addr.isUnresolved()) {
                throw new IllegalArgumentException(new UnknownHostException(addr.getHostName()));
            }
            host = addr.getAddress().getHostAddress();
        }
        else {
            host = StringUtils.toLowerCase(addr.getHostName());
        }
        return new Text(host + ":" + addr.getPort());
    }
    
    public static Text buildTokenService(final URI uri) {
        return buildTokenService(NetUtils.createSocketAddr(uri.getAuthority()));
    }
    
    public static <T> T doAsLoginUserOrFatal(final PrivilegedAction<T> action) {
        if (UserGroupInformation.isSecurityEnabled()) {
            UserGroupInformation ugi = null;
            try {
                ugi = UserGroupInformation.getLoginUser();
            }
            catch (final IOException e) {
                SecurityUtil.LOG.fatal("Exception while getting login user", e);
                e.printStackTrace();
                Runtime.getRuntime().exit(-1);
            }
            return ugi.doAs(action);
        }
        return action.run();
    }
    
    public static <T> T doAsLoginUser(final PrivilegedExceptionAction<T> action) throws IOException {
        return doAsUser(UserGroupInformation.getLoginUser(), action);
    }
    
    public static <T> T doAsCurrentUser(final PrivilegedExceptionAction<T> action) throws IOException {
        return doAsUser(UserGroupInformation.getCurrentUser(), action);
    }
    
    private static <T> T doAsUser(final UserGroupInformation ugi, final PrivilegedExceptionAction<T> action) throws IOException {
        try {
            return ugi.doAs(action);
        }
        catch (final InterruptedException ie) {
            throw new IOException(ie);
        }
    }
    
    @InterfaceAudience.Private
    public static InetAddress getByName(final String hostname) throws UnknownHostException {
        return SecurityUtil.hostResolver.getByName(hostname);
    }
    
    public static UserGroupInformation.AuthenticationMethod getAuthenticationMethod(final Configuration conf) {
        final String value = conf.get("hadoop.security.authentication", "simple");
        try {
            return Enum.valueOf(UserGroupInformation.AuthenticationMethod.class, StringUtils.toUpperCase(value));
        }
        catch (final IllegalArgumentException iae) {
            throw new IllegalArgumentException("Invalid attribute value for hadoop.security.authentication of " + value);
        }
    }
    
    public static void setAuthenticationMethod(UserGroupInformation.AuthenticationMethod authenticationMethod, final Configuration conf) {
        if (authenticationMethod == null) {
            authenticationMethod = UserGroupInformation.AuthenticationMethod.SIMPLE;
        }
        conf.set("hadoop.security.authentication", StringUtils.toLowerCase(authenticationMethod.toString()));
    }
    
    public static boolean isPrivilegedPort(final int port) {
        return port < 1024;
    }
    
    static {
        LOG = LogFactory.getLog(SecurityUtil.class);
        final Configuration conf = new Configuration();
        final boolean useIp = conf.getBoolean("hadoop.security.token.service.use_ip", true);
        setTokenServiceUseIp(useIp);
        SecurityUtil.securityInfoProviders = ServiceLoader.load(SecurityInfo.class);
        SecurityUtil.testProviders = new SecurityInfo[0];
    }
    
    static class StandardHostResolver implements HostResolver
    {
        @Override
        public InetAddress getByName(final String host) throws UnknownHostException {
            return InetAddress.getByName(host);
        }
    }
    
    protected static class QualifiedHostResolver implements HostResolver
    {
        private List<String> searchDomains;
        
        protected QualifiedHostResolver() {
            this.searchDomains = ResolverConfiguration.open().searchlist();
        }
        
        @Override
        public InetAddress getByName(final String host) throws UnknownHostException {
            InetAddress addr = null;
            if (IPAddressUtil.isIPv4LiteralAddress(host)) {
                final byte[] ip = IPAddressUtil.textToNumericFormatV4(host);
                addr = InetAddress.getByAddress(host, ip);
            }
            else if (IPAddressUtil.isIPv6LiteralAddress(host)) {
                final byte[] ip = IPAddressUtil.textToNumericFormatV6(host);
                addr = InetAddress.getByAddress(host, ip);
            }
            else if (host.endsWith(".")) {
                addr = this.getByExactName(host);
            }
            else if (host.contains(".")) {
                addr = this.getByExactName(host);
                if (addr == null) {
                    addr = this.getByNameWithSearch(host);
                }
            }
            else {
                final InetAddress loopback = InetAddress.getByName(null);
                if (host.equalsIgnoreCase(loopback.getHostName())) {
                    addr = InetAddress.getByAddress(host, loopback.getAddress());
                }
                else {
                    addr = this.getByNameWithSearch(host);
                    if (addr == null) {
                        addr = this.getByExactName(host);
                    }
                }
            }
            if (addr == null) {
                throw new UnknownHostException(host);
            }
            return addr;
        }
        
        InetAddress getByExactName(final String host) {
            InetAddress addr = null;
            String fqHost = host;
            if (!fqHost.endsWith(".")) {
                fqHost += ".";
            }
            try {
                addr = this.getInetAddressByName(fqHost);
                addr = InetAddress.getByAddress(host, addr.getAddress());
            }
            catch (final UnknownHostException ex) {}
            return addr;
        }
        
        InetAddress getByNameWithSearch(final String host) {
            InetAddress addr = null;
            if (host.endsWith(".")) {
                addr = this.getByExactName(host);
            }
            else {
                for (final String domain : this.searchDomains) {
                    final String dot = domain.startsWith(".") ? "" : ".";
                    addr = this.getByExactName(host + dot + domain);
                    if (addr != null) {
                        break;
                    }
                }
            }
            return addr;
        }
        
        InetAddress getInetAddressByName(final String host) throws UnknownHostException {
            return InetAddress.getByName(host);
        }
        
        void setSearchDomains(final String... domains) {
            this.searchDomains = Arrays.asList(domains);
        }
    }
    
    interface HostResolver
    {
        InetAddress getByName(final String p0) throws UnknownHostException;
    }
}
