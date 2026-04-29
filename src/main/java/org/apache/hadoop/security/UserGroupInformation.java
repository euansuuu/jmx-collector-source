// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security;

import java.util.Arrays;
import java.util.List;
import javax.security.auth.spi.LoginModule;
import org.apache.hadoop.metrics2.lib.DefaultMetricsSystem;
import org.apache.hadoop.metrics2.annotation.Metric;
import org.apache.hadoop.metrics2.lib.MutableRate;
import org.apache.hadoop.metrics2.lib.MetricsRegistry;
import org.apache.hadoop.metrics2.annotation.Metrics;
import org.apache.commons.logging.LogFactory;
import java.security.PrivilegedActionException;
import java.lang.reflect.UndeclaredThrowableException;
import java.security.PrivilegedExceptionAction;
import java.security.PrivilegedAction;
import org.apache.hadoop.util.StringUtils;
import java.util.LinkedHashSet;
import java.util.Collections;
import java.util.ArrayList;
import java.util.Collection;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.security.token.Token;
import org.apache.hadoop.security.token.TokenIdentifier;
import org.apache.hadoop.util.Shell;
import org.apache.hadoop.util.Time;
import java.util.Iterator;
import java.io.File;
import javax.security.auth.kerberos.KerberosPrincipal;
import java.util.Set;
import javax.security.auth.login.AppConfigurationEntry;
import org.apache.hadoop.security.authentication.util.KerberosUtil;
import java.util.Map;
import java.util.HashMap;
import java.security.AccessControlContext;
import java.security.AccessController;
import javax.security.auth.kerberos.KerberosTicket;
import javax.security.auth.kerberos.KeyTab;
import javax.security.auth.login.LoginException;
import javax.security.auth.callback.CallbackHandler;
import javax.security.auth.login.LoginContext;
import org.apache.hadoop.util.PlatformName;
import org.apache.hadoop.security.authentication.util.KerberosName;
import org.apache.hadoop.metrics2.lib.MutableQuantiles;
import java.io.IOException;
import com.google.common.annotations.VisibleForTesting;
import java.security.Principal;
import javax.security.auth.Subject;
import org.apache.hadoop.conf.Configuration;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce", "HBase", "Hive", "Oozie" })
@InterfaceStability.Evolving
public class UserGroupInformation
{
    private static final Log LOG;
    private static final float TICKET_RENEW_WINDOW = 0.8f;
    private static boolean shouldRenewImmediatelyForTests;
    static final String HADOOP_USER_NAME = "HADOOP_USER_NAME";
    static final String HADOOP_PROXY_USER = "HADOOP_PROXY_USER";
    static UgiMetrics metrics;
    private static AuthenticationMethod authenticationMethod;
    private static Groups groups;
    private static Configuration conf;
    private static final long MIN_TIME_BEFORE_RELOGIN = 600000L;
    public static final String HADOOP_TOKEN_FILE_LOCATION = "HADOOP_TOKEN_FILE_LOCATION";
    private static UserGroupInformation loginUser;
    private static String keytabPrincipal;
    private static String keytabFile;
    private final Subject subject;
    private final User user;
    private final boolean isKeytab;
    private final boolean isKrbTkt;
    private static String OS_LOGIN_MODULE_NAME;
    private static Class<? extends Principal> OS_PRINCIPAL_CLASS;
    private static final boolean windows;
    private static final boolean is64Bit;
    private static final boolean aix;
    
    @VisibleForTesting
    static void setShouldRenewImmediatelyForTests(final boolean immediate) {
        UserGroupInformation.shouldRenewImmediatelyForTests = immediate;
    }
    
    private static void ensureInitialized() {
        if (UserGroupInformation.conf == null) {
            synchronized (UserGroupInformation.class) {
                if (UserGroupInformation.conf == null) {
                    initialize(new Configuration(), false);
                }
            }
        }
    }
    
    private static synchronized void initialize(final Configuration conf, final boolean overrideNameRules) {
        UserGroupInformation.authenticationMethod = SecurityUtil.getAuthenticationMethod(conf);
        Label_0036: {
            if (!overrideNameRules) {
                if (HadoopKerberosName.hasRulesBeenSet()) {
                    break Label_0036;
                }
            }
            try {
                HadoopKerberosName.setConfiguration(conf);
            }
            catch (final IOException ioe) {
                throw new RuntimeException("Problem with Kerberos auth_to_local name configuration", ioe);
            }
        }
        if (!(UserGroupInformation.groups instanceof TestingGroups)) {
            UserGroupInformation.groups = Groups.getUserToGroupsMappingService(conf);
        }
        UserGroupInformation.conf = conf;
        if (UserGroupInformation.metrics.getGroupsQuantiles == null) {
            final int[] intervals = conf.getInts("hadoop.user.group.metrics.percentiles.intervals");
            if (intervals != null && intervals.length > 0) {
                final int length = intervals.length;
                final MutableQuantiles[] getGroupsQuantiles = new MutableQuantiles[length];
                for (int i = 0; i < length; ++i) {
                    getGroupsQuantiles[i] = UserGroupInformation.metrics.registry.newQuantiles("getGroups" + intervals[i] + "s", "Get groups", "ops", "latency", intervals[i]);
                }
                UserGroupInformation.metrics.getGroupsQuantiles = getGroupsQuantiles;
            }
        }
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static void setConfiguration(final Configuration conf) {
        initialize(conf, true);
    }
    
    @InterfaceAudience.Private
    @VisibleForTesting
    static void reset() {
        UserGroupInformation.authenticationMethod = null;
        UserGroupInformation.conf = null;
        UserGroupInformation.groups = null;
        setLoginUser(null);
        KerberosName.setRules(null);
    }
    
    public static boolean isSecurityEnabled() {
        return !isAuthenticationMethodEnabled(AuthenticationMethod.SIMPLE);
    }
    
    @InterfaceAudience.Private
    @InterfaceStability.Evolving
    private static boolean isAuthenticationMethodEnabled(final AuthenticationMethod method) {
        ensureInitialized();
        return UserGroupInformation.authenticationMethod == method;
    }
    
    private static String getOSLoginModuleName() {
        if (!PlatformName.IBM_JAVA) {
            return UserGroupInformation.windows ? "com.sun.security.auth.module.NTLoginModule" : "com.sun.security.auth.module.UnixLoginModule";
        }
        if (UserGroupInformation.windows) {
            return UserGroupInformation.is64Bit ? "com.ibm.security.auth.module.Win64LoginModule" : "com.ibm.security.auth.module.NTLoginModule";
        }
        if (UserGroupInformation.aix) {
            return UserGroupInformation.is64Bit ? "com.ibm.security.auth.module.AIX64LoginModule" : "com.ibm.security.auth.module.AIXLoginModule";
        }
        return "com.ibm.security.auth.module.LinuxLoginModule";
    }
    
    private static Class<? extends Principal> getOsPrincipalClass() {
        final ClassLoader cl = ClassLoader.getSystemClassLoader();
        try {
            String principalClass = null;
            if (PlatformName.IBM_JAVA) {
                if (UserGroupInformation.is64Bit) {
                    principalClass = "com.ibm.security.auth.UsernamePrincipal";
                }
                else if (UserGroupInformation.windows) {
                    principalClass = "com.ibm.security.auth.NTUserPrincipal";
                }
                else if (UserGroupInformation.aix) {
                    principalClass = "com.ibm.security.auth.AIXPrincipal";
                }
                else {
                    principalClass = "com.ibm.security.auth.LinuxPrincipal";
                }
            }
            else {
                principalClass = (UserGroupInformation.windows ? "com.sun.security.auth.NTUserPrincipal" : "com.sun.security.auth.UnixPrincipal");
            }
            return (Class<? extends Principal>)cl.loadClass(principalClass);
        }
        catch (final ClassNotFoundException e) {
            UserGroupInformation.LOG.error("Unable to find JAAS classes:" + e.getMessage());
            return null;
        }
    }
    
    private static String prependFileAuthority(final String keytabPath) {
        return keytabPath.startsWith("file://") ? keytabPath : ("file://" + keytabPath);
    }
    
    private static LoginContext newLoginContext(final String appName, final Subject subject, final javax.security.auth.login.Configuration loginConf) throws LoginException {
        final Thread t = Thread.currentThread();
        final ClassLoader oldCCL = t.getContextClassLoader();
        t.setContextClassLoader(HadoopLoginModule.class.getClassLoader());
        try {
            return new LoginContext(appName, subject, null, loginConf);
        }
        finally {
            t.setContextClassLoader(oldCCL);
        }
    }
    
    private LoginContext getLogin() {
        return this.user.getLogin();
    }
    
    private void setLogin(final LoginContext login) {
        this.user.setLogin(login);
    }
    
    UserGroupInformation(final Subject subject) {
        this.subject = subject;
        this.user = subject.getPrincipals(User.class).iterator().next();
        this.isKeytab = !subject.getPrivateCredentials(KeyTab.class).isEmpty();
        this.isKrbTkt = !subject.getPrivateCredentials(KerberosTicket.class).isEmpty();
    }
    
    public boolean hasKerberosCredentials() {
        return this.isKeytab || this.isKrbTkt;
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static synchronized UserGroupInformation getCurrentUser() throws IOException {
        final AccessControlContext context = AccessController.getContext();
        final Subject subject = Subject.getSubject(context);
        if (subject == null || subject.getPrincipals(User.class).isEmpty()) {
            return getLoginUser();
        }
        return new UserGroupInformation(subject);
    }
    
    public static UserGroupInformation getBestUGI(final String ticketCachePath, final String user) throws IOException {
        if (ticketCachePath != null) {
            return getUGIFromTicketCache(ticketCachePath, user);
        }
        if (user == null) {
            return getCurrentUser();
        }
        return createRemoteUser(user);
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static UserGroupInformation getUGIFromTicketCache(final String ticketCache, final String user) throws IOException {
        if (!isAuthenticationMethodEnabled(AuthenticationMethod.KERBEROS)) {
            return getBestUGI(null, user);
        }
        try {
            final Map<String, String> krbOptions = new HashMap<String, String>();
            if (PlatformName.IBM_JAVA) {
                krbOptions.put("useDefaultCcache", "true");
                System.setProperty("KRB5CCNAME", ticketCache);
            }
            else {
                krbOptions.put("doNotPrompt", "true");
                krbOptions.put("useTicketCache", "true");
                krbOptions.put("useKeyTab", "false");
                krbOptions.put("ticketCache", ticketCache);
            }
            krbOptions.put("renewTGT", "false");
            krbOptions.putAll(HadoopConfiguration.BASIC_JAAS_OPTIONS);
            final AppConfigurationEntry ace = new AppConfigurationEntry(KerberosUtil.getKrb5LoginModuleName(), AppConfigurationEntry.LoginModuleControlFlag.REQUIRED, krbOptions);
            final DynamicConfiguration dynConf = new DynamicConfiguration(new AppConfigurationEntry[] { ace });
            final LoginContext login = newLoginContext("hadoop-user-kerberos", null, dynConf);
            login.login();
            final Subject loginSubject = login.getSubject();
            final Set<Principal> loginPrincipals = loginSubject.getPrincipals();
            if (loginPrincipals.isEmpty()) {
                throw new RuntimeException("No login principals found!");
            }
            if (loginPrincipals.size() != 1) {
                UserGroupInformation.LOG.warn("found more than one principal in the ticket cache file " + ticketCache);
            }
            final User ugiUser = new User(loginPrincipals.iterator().next().getName(), AuthenticationMethod.KERBEROS, login);
            loginSubject.getPrincipals().add(ugiUser);
            final UserGroupInformation ugi = new UserGroupInformation(loginSubject);
            ugi.setLogin(login);
            ugi.setAuthenticationMethod(AuthenticationMethod.KERBEROS);
            return ugi;
        }
        catch (final LoginException le) {
            throw new IOException("failure to login using ticket cache file " + ticketCache, le);
        }
    }
    
    public static UserGroupInformation getUGIFromSubject(final Subject subject) throws IOException {
        if (subject == null) {
            throw new IOException("Subject must not be null");
        }
        if (subject.getPrincipals(KerberosPrincipal.class).isEmpty()) {
            throw new IOException("Provided Subject must contain a KerberosPrincipal");
        }
        final KerberosPrincipal principal = subject.getPrincipals(KerberosPrincipal.class).iterator().next();
        final User ugiUser = new User(principal.getName(), AuthenticationMethod.KERBEROS, null);
        subject.getPrincipals().add(ugiUser);
        final UserGroupInformation ugi = new UserGroupInformation(subject);
        ugi.setLogin(null);
        ugi.setAuthenticationMethod(AuthenticationMethod.KERBEROS);
        return ugi;
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static synchronized UserGroupInformation getLoginUser() throws IOException {
        if (UserGroupInformation.loginUser == null) {
            loginUserFromSubject(null);
        }
        return UserGroupInformation.loginUser;
    }
    
    public static String trimLoginMethod(String userName) {
        final int spaceIndex = userName.indexOf(32);
        if (spaceIndex >= 0) {
            userName = userName.substring(0, spaceIndex);
        }
        return userName;
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static synchronized void loginUserFromSubject(Subject subject) throws IOException {
        ensureInitialized();
        try {
            if (subject == null) {
                subject = new Subject();
            }
            final LoginContext login = newLoginContext(UserGroupInformation.authenticationMethod.getLoginAppName(), subject, new HadoopConfiguration());
            login.login();
            UserGroupInformation realUser = new UserGroupInformation(subject);
            realUser.setLogin(login);
            realUser.setAuthenticationMethod(UserGroupInformation.authenticationMethod);
            realUser = new UserGroupInformation(login.getSubject());
            String proxyUser = System.getenv("HADOOP_PROXY_USER");
            if (proxyUser == null) {
                proxyUser = System.getProperty("HADOOP_PROXY_USER");
            }
            UserGroupInformation.loginUser = ((proxyUser == null) ? realUser : createProxyUser(proxyUser, realUser));
            final String fileLocation = System.getenv("HADOOP_TOKEN_FILE_LOCATION");
            if (fileLocation != null) {
                final Credentials cred = Credentials.readTokenStorageFile(new File(fileLocation), UserGroupInformation.conf);
                UserGroupInformation.loginUser.addCredentials(cred);
            }
            UserGroupInformation.loginUser.spawnAutoRenewalThreadForUserCreds();
        }
        catch (final LoginException le) {
            UserGroupInformation.LOG.debug("failure to login", le);
            throw new IOException("failure to login", le);
        }
        if (UserGroupInformation.LOG.isDebugEnabled()) {
            UserGroupInformation.LOG.debug("UGI loginUser:" + UserGroupInformation.loginUser);
        }
    }
    
    @InterfaceAudience.Private
    @InterfaceStability.Unstable
    @VisibleForTesting
    public static synchronized void setLoginUser(final UserGroupInformation ugi) {
        UserGroupInformation.loginUser = ugi;
    }
    
    public boolean isFromKeytab() {
        return this.isKeytab;
    }
    
    private synchronized KerberosTicket getTGT() {
        final Set<KerberosTicket> tickets = this.subject.getPrivateCredentials(KerberosTicket.class);
        for (final KerberosTicket ticket : tickets) {
            if (SecurityUtil.isOriginalTGT(ticket)) {
                if (UserGroupInformation.LOG.isDebugEnabled()) {
                    UserGroupInformation.LOG.debug("Found tgt " + ticket);
                }
                return ticket;
            }
        }
        return null;
    }
    
    private long getRefreshTime(final KerberosTicket tgt) {
        final long start = tgt.getStartTime().getTime();
        final long end = tgt.getEndTime().getTime();
        return start + (long)((end - start) * 0.8f);
    }
    
    private void spawnAutoRenewalThreadForUserCreds() {
        if (isSecurityEnabled() && this.user.getAuthenticationMethod() == AuthenticationMethod.KERBEROS && !this.isKeytab) {
            final Thread t = new Thread(new Runnable() {
                @Override
                public void run() {
                    final String cmd = UserGroupInformation.conf.get("hadoop.kerberos.kinit.command", "kinit");
                    KerberosTicket tgt = UserGroupInformation.this.getTGT();
                    if (tgt == null) {
                        return;
                    }
                    long nextRefresh = UserGroupInformation.this.getRefreshTime(tgt);
                    try {
                        while (true) {
                            final long now = Time.now();
                            if (UserGroupInformation.LOG.isDebugEnabled()) {
                                UserGroupInformation.LOG.debug("Current time is " + now);
                                UserGroupInformation.LOG.debug("Next refresh is " + nextRefresh);
                            }
                            if (now < nextRefresh) {
                                Thread.sleep(nextRefresh - now);
                            }
                            Shell.execCommand(cmd, "-R");
                            if (UserGroupInformation.LOG.isDebugEnabled()) {
                                UserGroupInformation.LOG.debug("renewed ticket");
                            }
                            UserGroupInformation.this.reloginFromTicketCache();
                            tgt = UserGroupInformation.this.getTGT();
                            if (tgt == null) {
                                break;
                            }
                            nextRefresh = Math.max(UserGroupInformation.this.getRefreshTime(tgt), now + 600000L);
                        }
                        UserGroupInformation.LOG.warn("No TGT after renewal. Aborting renew thread for " + UserGroupInformation.this.getUserName());
                    }
                    catch (final InterruptedException ie) {
                        UserGroupInformation.LOG.warn("Terminating renewal thread");
                    }
                    catch (final IOException ie2) {
                        UserGroupInformation.LOG.warn("Exception encountered while running the renewal command. Aborting renew thread. " + ie2);
                    }
                }
            });
            t.setDaemon(true);
            t.setName("TGT Renewer for " + this.getUserName());
            t.start();
        }
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static synchronized void loginUserFromKeytab(final String user, final String path) throws IOException {
        if (!isSecurityEnabled()) {
            return;
        }
        UserGroupInformation.keytabFile = path;
        UserGroupInformation.keytabPrincipal = user;
        final Subject subject = new Subject();
        long start = 0L;
        try {
            final LoginContext login = newLoginContext("hadoop-keytab-kerberos", subject, new HadoopConfiguration());
            start = Time.now();
            login.login();
            UserGroupInformation.metrics.loginSuccess.add(Time.now() - start);
            (UserGroupInformation.loginUser = new UserGroupInformation(subject)).setLogin(login);
            UserGroupInformation.loginUser.setAuthenticationMethod(AuthenticationMethod.KERBEROS);
        }
        catch (final LoginException le) {
            if (start > 0L) {
                UserGroupInformation.metrics.loginFailure.add(Time.now() - start);
            }
            throw new IOException("Login failure for " + user + " from keytab " + path + ": " + le, le);
        }
        UserGroupInformation.LOG.info("Login successful for user " + UserGroupInformation.keytabPrincipal + " using keytab file " + UserGroupInformation.keytabFile);
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public void logoutUserFromKeytab() throws IOException {
        if (!isSecurityEnabled() || this.user.getAuthenticationMethod() != AuthenticationMethod.KERBEROS) {
            return;
        }
        final LoginContext login = this.getLogin();
        if (login == null || UserGroupInformation.keytabFile == null) {
            throw new IOException("loginUserFromKeytab must be done first");
        }
        try {
            if (UserGroupInformation.LOG.isDebugEnabled()) {
                UserGroupInformation.LOG.debug("Initiating logout for " + this.getUserName());
            }
            synchronized (UserGroupInformation.class) {
                login.logout();
            }
        }
        catch (final LoginException le) {
            throw new IOException("Logout failure for " + this.user + " from keytab " + UserGroupInformation.keytabFile, le);
        }
        UserGroupInformation.LOG.info("Logout successful for user " + UserGroupInformation.keytabPrincipal + " using keytab file " + UserGroupInformation.keytabFile);
    }
    
    public synchronized void checkTGTAndReloginFromKeytab() throws IOException {
        if (!isSecurityEnabled() || this.user.getAuthenticationMethod() != AuthenticationMethod.KERBEROS || !this.isKeytab) {
            return;
        }
        final KerberosTicket tgt = this.getTGT();
        if (tgt != null && !UserGroupInformation.shouldRenewImmediatelyForTests && Time.now() < this.getRefreshTime(tgt)) {
            return;
        }
        this.reloginFromKeytab();
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public synchronized void reloginFromKeytab() throws IOException {
        if (!isSecurityEnabled() || this.user.getAuthenticationMethod() != AuthenticationMethod.KERBEROS || !this.isKeytab) {
            return;
        }
        final long now = Time.now();
        if (!UserGroupInformation.shouldRenewImmediatelyForTests && !this.hasSufficientTimeElapsed(now)) {
            return;
        }
        final KerberosTicket tgt = this.getTGT();
        if (tgt != null && !UserGroupInformation.shouldRenewImmediatelyForTests && now < this.getRefreshTime(tgt)) {
            return;
        }
        LoginContext login = this.getLogin();
        if (login == null || UserGroupInformation.keytabFile == null) {
            throw new IOException("loginUserFromKeyTab must be done first");
        }
        long start = 0L;
        this.user.setLastLogin(now);
        try {
            if (UserGroupInformation.LOG.isDebugEnabled()) {
                UserGroupInformation.LOG.debug("Initiating logout for " + this.getUserName());
            }
            synchronized (UserGroupInformation.class) {
                login.logout();
                login = newLoginContext("hadoop-keytab-kerberos", this.getSubject(), new HadoopConfiguration());
                if (UserGroupInformation.LOG.isDebugEnabled()) {
                    UserGroupInformation.LOG.debug("Initiating re-login for " + UserGroupInformation.keytabPrincipal);
                }
                start = Time.now();
                login.login();
                UserGroupInformation.metrics.loginSuccess.add(Time.now() - start);
                this.setLogin(login);
            }
        }
        catch (final LoginException le) {
            if (start > 0L) {
                UserGroupInformation.metrics.loginFailure.add(Time.now() - start);
            }
            throw new IOException("Login failure for " + UserGroupInformation.keytabPrincipal + " from keytab " + UserGroupInformation.keytabFile, le);
        }
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public synchronized void reloginFromTicketCache() throws IOException {
        if (!isSecurityEnabled() || this.user.getAuthenticationMethod() != AuthenticationMethod.KERBEROS || !this.isKrbTkt) {
            return;
        }
        LoginContext login = this.getLogin();
        if (login == null) {
            throw new IOException("login must be done first");
        }
        final long now = Time.now();
        if (!this.hasSufficientTimeElapsed(now)) {
            return;
        }
        this.user.setLastLogin(now);
        try {
            if (UserGroupInformation.LOG.isDebugEnabled()) {
                UserGroupInformation.LOG.debug("Initiating logout for " + this.getUserName());
            }
            login.logout();
            login = newLoginContext("hadoop-user-kerberos", this.getSubject(), new HadoopConfiguration());
            if (UserGroupInformation.LOG.isDebugEnabled()) {
                UserGroupInformation.LOG.debug("Initiating re-login for " + this.getUserName());
            }
            login.login();
            this.setLogin(login);
        }
        catch (final LoginException le) {
            throw new IOException("Login failure for " + this.getUserName(), le);
        }
    }
    
    public static synchronized UserGroupInformation loginUserFromKeytabAndReturnUGI(final String user, final String path) throws IOException {
        if (!isSecurityEnabled()) {
            return getCurrentUser();
        }
        String oldKeytabFile = null;
        String oldKeytabPrincipal = null;
        long start = 0L;
        try {
            oldKeytabFile = UserGroupInformation.keytabFile;
            oldKeytabPrincipal = UserGroupInformation.keytabPrincipal;
            UserGroupInformation.keytabFile = path;
            UserGroupInformation.keytabPrincipal = user;
            final Subject subject = new Subject();
            final LoginContext login = newLoginContext("hadoop-keytab-kerberos", subject, new HadoopConfiguration());
            start = Time.now();
            login.login();
            UserGroupInformation.metrics.loginSuccess.add(Time.now() - start);
            final UserGroupInformation newLoginUser = new UserGroupInformation(subject);
            newLoginUser.setLogin(login);
            newLoginUser.setAuthenticationMethod(AuthenticationMethod.KERBEROS);
            return newLoginUser;
        }
        catch (final LoginException le) {
            if (start > 0L) {
                UserGroupInformation.metrics.loginFailure.add(Time.now() - start);
            }
            throw new IOException("Login failure for " + user + " from keytab " + path, le);
        }
        finally {
            if (oldKeytabFile != null) {
                UserGroupInformation.keytabFile = oldKeytabFile;
            }
            if (oldKeytabPrincipal != null) {
                UserGroupInformation.keytabPrincipal = oldKeytabPrincipal;
            }
        }
    }
    
    private boolean hasSufficientTimeElapsed(final long now) {
        if (now - this.user.getLastLogin() < 600000L) {
            UserGroupInformation.LOG.warn("Not attempting to re-login since the last re-login was attempted less than 600 seconds before.");
            return false;
        }
        return true;
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static synchronized boolean isLoginKeytabBased() throws IOException {
        return getLoginUser().isKeytab;
    }
    
    public static boolean isLoginTicketBased() throws IOException {
        return getLoginUser().isKrbTkt;
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static UserGroupInformation createRemoteUser(final String user) {
        return createRemoteUser(user, SaslRpcServer.AuthMethod.SIMPLE);
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static UserGroupInformation createRemoteUser(final String user, final SaslRpcServer.AuthMethod authMethod) {
        if (user == null || user.isEmpty()) {
            throw new IllegalArgumentException("Null user");
        }
        final Subject subject = new Subject();
        subject.getPrincipals().add(new User(user));
        final UserGroupInformation result = new UserGroupInformation(subject);
        result.setAuthenticationMethod(authMethod);
        return result;
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static UserGroupInformation createProxyUser(final String user, final UserGroupInformation realUser) {
        if (user == null || user.isEmpty()) {
            throw new IllegalArgumentException("Null user");
        }
        if (realUser == null) {
            throw new IllegalArgumentException("Null real user");
        }
        final Subject subject = new Subject();
        final Set<Principal> principals = subject.getPrincipals();
        principals.add(new User(user));
        principals.add(new RealUser(realUser));
        final UserGroupInformation result = new UserGroupInformation(subject);
        result.setAuthenticationMethod(AuthenticationMethod.PROXY);
        return result;
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public UserGroupInformation getRealUser() {
        final Iterator<RealUser> iterator = this.subject.getPrincipals(RealUser.class).iterator();
        if (iterator.hasNext()) {
            final RealUser p = iterator.next();
            return p.getRealUser();
        }
        return null;
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public static UserGroupInformation createUserForTesting(final String user, final String[] userGroups) {
        ensureInitialized();
        final UserGroupInformation ugi = createRemoteUser(user);
        if (!(UserGroupInformation.groups instanceof TestingGroups)) {
            UserGroupInformation.groups = new TestingGroups(UserGroupInformation.groups);
        }
        ((TestingGroups)UserGroupInformation.groups).setUserGroups(ugi.getShortUserName(), userGroups);
        return ugi;
    }
    
    public static UserGroupInformation createProxyUserForTesting(final String user, final UserGroupInformation realUser, final String[] userGroups) {
        ensureInitialized();
        final UserGroupInformation ugi = createProxyUser(user, realUser);
        if (!(UserGroupInformation.groups instanceof TestingGroups)) {
            UserGroupInformation.groups = new TestingGroups(UserGroupInformation.groups);
        }
        ((TestingGroups)UserGroupInformation.groups).setUserGroups(ugi.getShortUserName(), userGroups);
        return ugi;
    }
    
    public String getShortUserName() {
        final Iterator<User> iterator = this.subject.getPrincipals(User.class).iterator();
        if (iterator.hasNext()) {
            final User p = iterator.next();
            return p.getShortName();
        }
        return null;
    }
    
    public String getPrimaryGroupName() throws IOException {
        final String[] groups = this.getGroupNames();
        if (groups.length == 0) {
            throw new IOException("There is no primary group for UGI " + this);
        }
        return groups[0];
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public String getUserName() {
        return this.user.getName();
    }
    
    public synchronized boolean addTokenIdentifier(final TokenIdentifier tokenId) {
        return this.subject.getPublicCredentials().add(tokenId);
    }
    
    public synchronized Set<TokenIdentifier> getTokenIdentifiers() {
        return this.subject.getPublicCredentials(TokenIdentifier.class);
    }
    
    public boolean addToken(final Token<? extends TokenIdentifier> token) {
        return token != null && this.addToken(token.getService(), token);
    }
    
    public boolean addToken(final Text alias, final Token<? extends TokenIdentifier> token) {
        synchronized (this.subject) {
            this.getCredentialsInternal().addToken(alias, token);
            return true;
        }
    }
    
    public Collection<Token<? extends TokenIdentifier>> getTokens() {
        synchronized (this.subject) {
            return Collections.unmodifiableCollection((Collection<? extends Token<? extends TokenIdentifier>>)new ArrayList<Token<? extends TokenIdentifier>>(this.getCredentialsInternal().getAllTokens()));
        }
    }
    
    public Credentials getCredentials() {
        synchronized (this.subject) {
            final Credentials creds = new Credentials(this.getCredentialsInternal());
            final Iterator<Token<?>> iter = (Iterator<Token<?>>)creds.getAllTokens().iterator();
            while (iter.hasNext()) {
                if (iter.next() instanceof Token.PrivateToken) {
                    iter.remove();
                }
            }
            return creds;
        }
    }
    
    public void addCredentials(final Credentials credentials) {
        synchronized (this.subject) {
            this.getCredentialsInternal().addAll(credentials);
        }
    }
    
    private synchronized Credentials getCredentialsInternal() {
        final Set<Credentials> credentialsSet = this.subject.getPrivateCredentials(Credentials.class);
        Credentials credentials;
        if (!credentialsSet.isEmpty()) {
            credentials = credentialsSet.iterator().next();
        }
        else {
            credentials = new Credentials();
            this.subject.getPrivateCredentials().add(credentials);
        }
        return credentials;
    }
    
    public synchronized String[] getGroupNames() {
        ensureInitialized();
        try {
            final Set<String> result = new LinkedHashSet<String>(UserGroupInformation.groups.getGroups(this.getShortUserName()));
            return result.toArray(new String[result.size()]);
        }
        catch (final IOException ie) {
            if (UserGroupInformation.LOG.isDebugEnabled()) {
                UserGroupInformation.LOG.debug("Failed to get groups for user " + this.getShortUserName() + " by " + ie);
                UserGroupInformation.LOG.trace("TRACE", ie);
            }
            return StringUtils.emptyStringArray;
        }
    }
    
    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder(this.getUserName());
        sb.append(" (auth:" + this.getAuthenticationMethod() + ")");
        if (this.getRealUser() != null) {
            sb.append(" via ").append(this.getRealUser().toString());
        }
        return sb.toString();
    }
    
    public synchronized void setAuthenticationMethod(final AuthenticationMethod authMethod) {
        this.user.setAuthenticationMethod(authMethod);
    }
    
    public void setAuthenticationMethod(final SaslRpcServer.AuthMethod authMethod) {
        this.user.setAuthenticationMethod(AuthenticationMethod.valueOf(authMethod));
    }
    
    public synchronized AuthenticationMethod getAuthenticationMethod() {
        return this.user.getAuthenticationMethod();
    }
    
    public synchronized AuthenticationMethod getRealAuthenticationMethod() {
        UserGroupInformation ugi = this.getRealUser();
        if (ugi == null) {
            ugi = this;
        }
        return ugi.getAuthenticationMethod();
    }
    
    public static AuthenticationMethod getRealAuthenticationMethod(final UserGroupInformation ugi) {
        AuthenticationMethod authMethod = ugi.getAuthenticationMethod();
        if (authMethod == AuthenticationMethod.PROXY) {
            authMethod = ugi.getRealUser().getAuthenticationMethod();
        }
        return authMethod;
    }
    
    @Override
    public boolean equals(final Object o) {
        return o == this || (o != null && this.getClass() == o.getClass() && this.subject == ((UserGroupInformation)o).subject);
    }
    
    @Override
    public int hashCode() {
        return System.identityHashCode(this.subject);
    }
    
    protected Subject getSubject() {
        return this.subject;
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public <T> T doAs(final PrivilegedAction<T> action) {
        this.logPrivilegedAction(this.subject, action);
        return Subject.doAs(this.subject, action);
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public <T> T doAs(final PrivilegedExceptionAction<T> action) throws IOException, InterruptedException {
        try {
            this.logPrivilegedAction(this.subject, action);
            return Subject.doAs(this.subject, action);
        }
        catch (final PrivilegedActionException pae) {
            final Throwable cause = pae.getCause();
            if (UserGroupInformation.LOG.isDebugEnabled()) {
                UserGroupInformation.LOG.debug("PrivilegedActionException as:" + this + " cause:" + cause);
            }
            if (cause instanceof IOException) {
                throw (IOException)cause;
            }
            if (cause instanceof Error) {
                throw (Error)cause;
            }
            if (cause instanceof RuntimeException) {
                throw (RuntimeException)cause;
            }
            if (cause instanceof InterruptedException) {
                throw (InterruptedException)cause;
            }
            throw new UndeclaredThrowableException(cause);
        }
    }
    
    private void logPrivilegedAction(final Subject subject, final Object action) {
        if (UserGroupInformation.LOG.isDebugEnabled()) {
            final String where = new Throwable().getStackTrace()[2].toString();
            UserGroupInformation.LOG.debug("PrivilegedAction as:" + this + " from:" + where);
        }
    }
    
    private void print() throws IOException {
        System.out.println("User: " + this.getUserName());
        System.out.print("Group Ids: ");
        System.out.println();
        final String[] groups = this.getGroupNames();
        System.out.print("Groups: ");
        for (int i = 0; i < groups.length; ++i) {
            System.out.print(groups[i] + " ");
        }
        System.out.println();
    }
    
    public static void main(final String[] args) throws Exception {
        System.out.println("Getting UGI for current user");
        final UserGroupInformation ugi = getCurrentUser();
        ugi.print();
        System.out.println("UGI: " + ugi);
        System.out.println("Auth method " + ugi.user.getAuthenticationMethod());
        System.out.println("Keytab " + ugi.isKeytab);
        System.out.println("============================================================");
        if (args.length == 2) {
            System.out.println("Getting UGI from keytab....");
            loginUserFromKeytab(args[0], args[1]);
            getCurrentUser().print();
            System.out.println("Keytab: " + ugi);
            System.out.println("Auth method " + UserGroupInformation.loginUser.user.getAuthenticationMethod());
            System.out.println("Keytab " + UserGroupInformation.loginUser.isKeytab);
        }
    }
    
    static {
        LOG = LogFactory.getLog(UserGroupInformation.class);
        UserGroupInformation.shouldRenewImmediatelyForTests = false;
        UserGroupInformation.metrics = UgiMetrics.create();
        UserGroupInformation.loginUser = null;
        UserGroupInformation.keytabPrincipal = null;
        UserGroupInformation.keytabFile = null;
        windows = System.getProperty("os.name").startsWith("Windows");
        is64Bit = System.getProperty("os.arch").contains("64");
        aix = System.getProperty("os.name").equals("AIX");
        UserGroupInformation.OS_LOGIN_MODULE_NAME = getOSLoginModuleName();
        UserGroupInformation.OS_PRINCIPAL_CLASS = getOsPrincipalClass();
    }
    
    @Metrics(about = "User and group related metrics", context = "ugi")
    static class UgiMetrics
    {
        final MetricsRegistry registry;
        @Metric({ "Rate of successful kerberos logins and latency (milliseconds)" })
        MutableRate loginSuccess;
        @Metric({ "Rate of failed kerberos logins and latency (milliseconds)" })
        MutableRate loginFailure;
        @Metric({ "GetGroups" })
        MutableRate getGroups;
        MutableQuantiles[] getGroupsQuantiles;
        
        UgiMetrics() {
            this.registry = new MetricsRegistry("UgiMetrics");
        }
        
        static UgiMetrics create() {
            return DefaultMetricsSystem.instance().register(new UgiMetrics());
        }
        
        void addGetGroups(final long latency) {
            this.getGroups.add(latency);
            if (this.getGroupsQuantiles != null) {
                for (final MutableQuantiles q : this.getGroupsQuantiles) {
                    q.add(latency);
                }
            }
        }
    }
    
    @InterfaceAudience.Private
    public static class HadoopLoginModule implements LoginModule
    {
        private Subject subject;
        
        @Override
        public boolean abort() throws LoginException {
            return true;
        }
        
        private <T extends Principal> T getCanonicalUser(final Class<T> cls) {
            final Iterator<T> iterator = this.subject.getPrincipals(cls).iterator();
            if (iterator.hasNext()) {
                final T user = iterator.next();
                return user;
            }
            return null;
        }
        
        @Override
        public boolean commit() throws LoginException {
            if (UserGroupInformation.LOG.isDebugEnabled()) {
                UserGroupInformation.LOG.debug("hadoop login commit");
            }
            if (!this.subject.getPrincipals(User.class).isEmpty()) {
                if (UserGroupInformation.LOG.isDebugEnabled()) {
                    UserGroupInformation.LOG.debug("using existing subject:" + this.subject.getPrincipals());
                }
                return true;
            }
            Principal user = null;
            if (isAuthenticationMethodEnabled(AuthenticationMethod.KERBEROS)) {
                user = this.getCanonicalUser(KerberosPrincipal.class);
                if (UserGroupInformation.LOG.isDebugEnabled()) {
                    UserGroupInformation.LOG.debug("using kerberos user:" + user);
                }
            }
            if (!UserGroupInformation.isSecurityEnabled() && user == null) {
                String envUser = System.getenv("HADOOP_USER_NAME");
                if (envUser == null) {
                    envUser = System.getProperty("HADOOP_USER_NAME");
                }
                user = ((envUser == null) ? null : new User(envUser));
            }
            if (user == null) {
                user = this.getCanonicalUser(UserGroupInformation.OS_PRINCIPAL_CLASS);
                if (UserGroupInformation.LOG.isDebugEnabled()) {
                    UserGroupInformation.LOG.debug("using local user:" + user);
                }
            }
            if (user != null) {
                if (UserGroupInformation.LOG.isDebugEnabled()) {
                    UserGroupInformation.LOG.debug("Using user: \"" + user + "\" with name " + user.getName());
                }
                User userEntry = null;
                try {
                    userEntry = new User(user.getName());
                }
                catch (final Exception e) {
                    throw (LoginException)new LoginException(e.toString()).initCause(e);
                }
                if (UserGroupInformation.LOG.isDebugEnabled()) {
                    UserGroupInformation.LOG.debug("User entry: \"" + userEntry.toString() + "\"");
                }
                this.subject.getPrincipals().add(userEntry);
                return true;
            }
            UserGroupInformation.LOG.error("Can't find user in " + this.subject);
            throw new LoginException("Can't find user name");
        }
        
        @Override
        public void initialize(final Subject subject, final CallbackHandler callbackHandler, final Map<String, ?> sharedState, final Map<String, ?> options) {
            this.subject = subject;
        }
        
        @Override
        public boolean login() throws LoginException {
            if (UserGroupInformation.LOG.isDebugEnabled()) {
                UserGroupInformation.LOG.debug("hadoop login");
            }
            return true;
        }
        
        @Override
        public boolean logout() throws LoginException {
            if (UserGroupInformation.LOG.isDebugEnabled()) {
                UserGroupInformation.LOG.debug("hadoop logout");
            }
            return true;
        }
    }
    
    private static class RealUser implements Principal
    {
        private final UserGroupInformation realUser;
        
        RealUser(final UserGroupInformation realUser) {
            this.realUser = realUser;
        }
        
        @Override
        public String getName() {
            return this.realUser.getUserName();
        }
        
        public UserGroupInformation getRealUser() {
            return this.realUser;
        }
        
        @Override
        public boolean equals(final Object o) {
            return this == o || (o != null && this.getClass() == o.getClass() && this.realUser.equals(((RealUser)o).realUser));
        }
        
        @Override
        public int hashCode() {
            return this.realUser.hashCode();
        }
        
        @Override
        public String toString() {
            return this.realUser.toString();
        }
    }
    
    private static class HadoopConfiguration extends Configuration
    {
        private static final String SIMPLE_CONFIG_NAME = "hadoop-simple";
        private static final String USER_KERBEROS_CONFIG_NAME = "hadoop-user-kerberos";
        private static final String KEYTAB_KERBEROS_CONFIG_NAME = "hadoop-keytab-kerberos";
        private static final Map<String, String> BASIC_JAAS_OPTIONS;
        private static final AppConfigurationEntry OS_SPECIFIC_LOGIN;
        private static final AppConfigurationEntry HADOOP_LOGIN;
        private static final Map<String, String> USER_KERBEROS_OPTIONS;
        private static final AppConfigurationEntry USER_KERBEROS_LOGIN;
        private static final Map<String, String> KEYTAB_KERBEROS_OPTIONS;
        private static final AppConfigurationEntry KEYTAB_KERBEROS_LOGIN;
        private static final AppConfigurationEntry[] SIMPLE_CONF;
        private static final AppConfigurationEntry[] USER_KERBEROS_CONF;
        private static final AppConfigurationEntry[] KEYTAB_KERBEROS_CONF;
        
        @Override
        public AppConfigurationEntry[] getAppConfigurationEntry(final String appName) {
            if ("hadoop-simple".equals(appName)) {
                return HadoopConfiguration.SIMPLE_CONF;
            }
            if ("hadoop-user-kerberos".equals(appName)) {
                return HadoopConfiguration.USER_KERBEROS_CONF;
            }
            if ("hadoop-keytab-kerberos".equals(appName)) {
                if (PlatformName.IBM_JAVA) {
                    HadoopConfiguration.KEYTAB_KERBEROS_OPTIONS.put("useKeytab", prependFileAuthority(UserGroupInformation.keytabFile));
                }
                else {
                    HadoopConfiguration.KEYTAB_KERBEROS_OPTIONS.put("keyTab", UserGroupInformation.keytabFile);
                }
                HadoopConfiguration.KEYTAB_KERBEROS_OPTIONS.put("principal", UserGroupInformation.keytabPrincipal);
                return HadoopConfiguration.KEYTAB_KERBEROS_CONF;
            }
            return null;
        }
        
        static {
            BASIC_JAAS_OPTIONS = new HashMap<String, String>();
            final String jaasEnvVar = System.getenv("HADOOP_JAAS_DEBUG");
            if (jaasEnvVar != null && "true".equalsIgnoreCase(jaasEnvVar)) {
                HadoopConfiguration.BASIC_JAAS_OPTIONS.put("debug", "true");
            }
            OS_SPECIFIC_LOGIN = new AppConfigurationEntry(UserGroupInformation.OS_LOGIN_MODULE_NAME, AppConfigurationEntry.LoginModuleControlFlag.REQUIRED, HadoopConfiguration.BASIC_JAAS_OPTIONS);
            HADOOP_LOGIN = new AppConfigurationEntry(HadoopLoginModule.class.getName(), AppConfigurationEntry.LoginModuleControlFlag.REQUIRED, HadoopConfiguration.BASIC_JAAS_OPTIONS);
            USER_KERBEROS_OPTIONS = new HashMap<String, String>();
            if (PlatformName.IBM_JAVA) {
                HadoopConfiguration.USER_KERBEROS_OPTIONS.put("useDefaultCcache", "true");
            }
            else {
                HadoopConfiguration.USER_KERBEROS_OPTIONS.put("doNotPrompt", "true");
                HadoopConfiguration.USER_KERBEROS_OPTIONS.put("useTicketCache", "true");
            }
            final String ticketCache = System.getenv("KRB5CCNAME");
            if (ticketCache != null) {
                if (PlatformName.IBM_JAVA) {
                    System.setProperty("KRB5CCNAME", ticketCache);
                }
                else {
                    HadoopConfiguration.USER_KERBEROS_OPTIONS.put("ticketCache", ticketCache);
                }
            }
            HadoopConfiguration.USER_KERBEROS_OPTIONS.put("renewTGT", "true");
            HadoopConfiguration.USER_KERBEROS_OPTIONS.putAll(HadoopConfiguration.BASIC_JAAS_OPTIONS);
            USER_KERBEROS_LOGIN = new AppConfigurationEntry(KerberosUtil.getKrb5LoginModuleName(), AppConfigurationEntry.LoginModuleControlFlag.OPTIONAL, HadoopConfiguration.USER_KERBEROS_OPTIONS);
            KEYTAB_KERBEROS_OPTIONS = new HashMap<String, String>();
            if (PlatformName.IBM_JAVA) {
                HadoopConfiguration.KEYTAB_KERBEROS_OPTIONS.put("credsType", "both");
            }
            else {
                HadoopConfiguration.KEYTAB_KERBEROS_OPTIONS.put("doNotPrompt", "true");
                HadoopConfiguration.KEYTAB_KERBEROS_OPTIONS.put("useKeyTab", "true");
                HadoopConfiguration.KEYTAB_KERBEROS_OPTIONS.put("storeKey", "true");
            }
            HadoopConfiguration.KEYTAB_KERBEROS_OPTIONS.put("refreshKrb5Config", "true");
            HadoopConfiguration.KEYTAB_KERBEROS_OPTIONS.putAll(HadoopConfiguration.BASIC_JAAS_OPTIONS);
            KEYTAB_KERBEROS_LOGIN = new AppConfigurationEntry(KerberosUtil.getKrb5LoginModuleName(), AppConfigurationEntry.LoginModuleControlFlag.REQUIRED, HadoopConfiguration.KEYTAB_KERBEROS_OPTIONS);
            SIMPLE_CONF = new AppConfigurationEntry[] { HadoopConfiguration.OS_SPECIFIC_LOGIN, HadoopConfiguration.HADOOP_LOGIN };
            USER_KERBEROS_CONF = new AppConfigurationEntry[] { HadoopConfiguration.OS_SPECIFIC_LOGIN, HadoopConfiguration.USER_KERBEROS_LOGIN, HadoopConfiguration.HADOOP_LOGIN };
            KEYTAB_KERBEROS_CONF = new AppConfigurationEntry[] { HadoopConfiguration.KEYTAB_KERBEROS_LOGIN, HadoopConfiguration.HADOOP_LOGIN };
        }
    }
    
    private static class DynamicConfiguration extends Configuration
    {
        private AppConfigurationEntry[] ace;
        
        DynamicConfiguration(final AppConfigurationEntry[] ace) {
            this.ace = ace;
        }
        
        @Override
        public AppConfigurationEntry[] getAppConfigurationEntry(final String appName) {
            return this.ace;
        }
    }
    
    @InterfaceAudience.Public
    @InterfaceStability.Evolving
    public enum AuthenticationMethod
    {
        SIMPLE(SaslRpcServer.AuthMethod.SIMPLE, "hadoop-simple"), 
        KERBEROS(SaslRpcServer.AuthMethod.KERBEROS, "hadoop-user-kerberos"), 
        TOKEN(SaslRpcServer.AuthMethod.TOKEN), 
        CERTIFICATE((SaslRpcServer.AuthMethod)null), 
        KERBEROS_SSL((SaslRpcServer.AuthMethod)null), 
        PROXY((SaslRpcServer.AuthMethod)null);
        
        private final SaslRpcServer.AuthMethod authMethod;
        private final String loginAppName;
        
        private AuthenticationMethod(final SaslRpcServer.AuthMethod authMethod) {
            this(authMethod, null);
        }
        
        private AuthenticationMethod(final SaslRpcServer.AuthMethod authMethod, final String loginAppName) {
            this.authMethod = authMethod;
            this.loginAppName = loginAppName;
        }
        
        public SaslRpcServer.AuthMethod getAuthMethod() {
            return this.authMethod;
        }
        
        String getLoginAppName() {
            if (this.loginAppName == null) {
                throw new UnsupportedOperationException(this + " login authentication is not supported");
            }
            return this.loginAppName;
        }
        
        public static AuthenticationMethod valueOf(final SaslRpcServer.AuthMethod authMethod) {
            for (final AuthenticationMethod value : values()) {
                if (value.getAuthMethod() == authMethod) {
                    return value;
                }
            }
            throw new IllegalArgumentException("no authentication method for " + authMethod);
        }
    }
    
    private static class TestingGroups extends Groups
    {
        private final Map<String, List<String>> userToGroupsMapping;
        private Groups underlyingImplementation;
        
        private TestingGroups(final Groups underlyingImplementation) {
            super(new Configuration());
            this.userToGroupsMapping = new HashMap<String, List<String>>();
            this.underlyingImplementation = underlyingImplementation;
        }
        
        @Override
        public List<String> getGroups(final String user) throws IOException {
            List<String> result = this.userToGroupsMapping.get(user);
            if (result == null) {
                result = this.underlyingImplementation.getGroups(user);
            }
            return result;
        }
        
        private void setUserGroups(final String user, final String[] groups) {
            this.userToGroupsMapping.put(user, Arrays.asList(groups));
        }
    }
}
