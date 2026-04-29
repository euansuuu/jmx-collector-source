// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security;

import org.apache.commons.logging.LogFactory;
import java.io.Reader;
import java.io.InputStream;
import java.io.InputStreamReader;
import org.apache.commons.io.Charsets;
import java.io.FileInputStream;
import java.io.IOException;
import javax.naming.directory.InitialDirContext;
import com.sun.jndi.ldap.LdapCtxFactory;
import java.util.Hashtable;
import javax.naming.directory.Attribute;
import javax.naming.NamingEnumeration;
import javax.naming.directory.SearchResult;
import java.util.ArrayList;
import java.util.Collections;
import javax.naming.NamingException;
import java.util.List;
import org.apache.hadoop.conf.Configuration;
import javax.naming.directory.DirContext;
import javax.naming.directory.SearchControls;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.conf.Configurable;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Evolving
public class LdapGroupsMapping implements GroupMappingServiceProvider, Configurable
{
    public static final String LDAP_CONFIG_PREFIX = "hadoop.security.group.mapping.ldap";
    public static final String LDAP_URL_KEY = "hadoop.security.group.mapping.ldap.url";
    public static final String LDAP_URL_DEFAULT = "";
    public static final String LDAP_USE_SSL_KEY = "hadoop.security.group.mapping.ldap.ssl";
    public static final Boolean LDAP_USE_SSL_DEFAULT;
    public static final String LDAP_KEYSTORE_KEY = "hadoop.security.group.mapping.ldap.ssl.keystore";
    public static final String LDAP_KEYSTORE_DEFAULT = "";
    public static final String LDAP_KEYSTORE_PASSWORD_KEY = "hadoop.security.group.mapping.ldap.ssl.keystore.password";
    public static final String LDAP_KEYSTORE_PASSWORD_DEFAULT = "";
    public static final String LDAP_KEYSTORE_PASSWORD_FILE_KEY = "hadoop.security.group.mapping.ldap.ssl.keystore.password.file";
    public static final String LDAP_KEYSTORE_PASSWORD_FILE_DEFAULT = "";
    public static final String BIND_USER_KEY = "hadoop.security.group.mapping.ldap.bind.user";
    public static final String BIND_USER_DEFAULT = "";
    public static final String BIND_PASSWORD_KEY = "hadoop.security.group.mapping.ldap.bind.password";
    public static final String BIND_PASSWORD_DEFAULT = "";
    public static final String BIND_PASSWORD_FILE_KEY = "hadoop.security.group.mapping.ldap.bind.password.file";
    public static final String BIND_PASSWORD_FILE_DEFAULT = "";
    public static final String BASE_DN_KEY = "hadoop.security.group.mapping.ldap.base";
    public static final String BASE_DN_DEFAULT = "";
    public static final String USER_SEARCH_FILTER_KEY = "hadoop.security.group.mapping.ldap.search.filter.user";
    public static final String USER_SEARCH_FILTER_DEFAULT = "(&(objectClass=user)(sAMAccountName={0}))";
    public static final String GROUP_SEARCH_FILTER_KEY = "hadoop.security.group.mapping.ldap.search.filter.group";
    public static final String GROUP_SEARCH_FILTER_DEFAULT = "(objectClass=group)";
    public static final String GROUP_MEMBERSHIP_ATTR_KEY = "hadoop.security.group.mapping.ldap.search.attr.member";
    public static final String GROUP_MEMBERSHIP_ATTR_DEFAULT = "member";
    public static final String GROUP_NAME_ATTR_KEY = "hadoop.security.group.mapping.ldap.search.attr.group.name";
    public static final String GROUP_NAME_ATTR_DEFAULT = "cn";
    public static final String DIRECTORY_SEARCH_TIMEOUT = "hadoop.security.group.mapping.ldap.directory.search.timeout";
    public static final int DIRECTORY_SEARCH_TIMEOUT_DEFAULT = 10000;
    private static final Log LOG;
    private static final SearchControls SEARCH_CONTROLS;
    private DirContext ctx;
    private Configuration conf;
    private String ldapUrl;
    private boolean useSsl;
    private String keystore;
    private String keystorePass;
    private String bindUser;
    private String bindPassword;
    private String baseDN;
    private String groupSearchFilter;
    private String userSearchFilter;
    private String groupMemberAttr;
    private String groupNameAttr;
    public static final int RECONNECT_RETRY_COUNT = 3;
    
    @Override
    public synchronized List<String> getGroups(final String user) {
        int retry = 0;
        while (retry < 3) {
            try {
                return this.doGetGroups(user);
            }
            catch (final NamingException e) {
                LdapGroupsMapping.LOG.warn("Failed to get groups for user " + user + " (retry=" + retry + ") by " + e);
                LdapGroupsMapping.LOG.trace("TRACE", e);
                this.ctx = null;
                ++retry;
                continue;
            }
            break;
        }
        return Collections.emptyList();
    }
    
    List<String> doGetGroups(final String user) throws NamingException {
        final List<String> groups = new ArrayList<String>();
        final DirContext ctx = this.getDirContext();
        final NamingEnumeration<SearchResult> results = ctx.search(this.baseDN, this.userSearchFilter, new Object[] { user }, LdapGroupsMapping.SEARCH_CONTROLS);
        if (results.hasMoreElements()) {
            final SearchResult result = results.nextElement();
            final String userDn = result.getNameInNamespace();
            final NamingEnumeration<SearchResult> groupResults = ctx.search(this.baseDN, "(&" + this.groupSearchFilter + "(" + this.groupMemberAttr + "={0}))", new Object[] { userDn }, LdapGroupsMapping.SEARCH_CONTROLS);
            while (groupResults.hasMoreElements()) {
                final SearchResult groupResult = groupResults.nextElement();
                final Attribute groupName = groupResult.getAttributes().get(this.groupNameAttr);
                groups.add(groupName.get().toString());
            }
        }
        if (LdapGroupsMapping.LOG.isDebugEnabled()) {
            LdapGroupsMapping.LOG.debug("doGetGroups(" + user + ") return " + groups);
        }
        return groups;
    }
    
    DirContext getDirContext() throws NamingException {
        if (this.ctx == null) {
            final Hashtable<String, String> env = new Hashtable<String, String>();
            env.put("java.naming.factory.initial", LdapCtxFactory.class.getName());
            env.put("java.naming.provider.url", this.ldapUrl);
            env.put("java.naming.security.authentication", "simple");
            if (this.useSsl) {
                env.put("java.naming.security.protocol", "ssl");
                System.setProperty("javax.net.ssl.keyStore", this.keystore);
                System.setProperty("javax.net.ssl.keyStorePassword", this.keystorePass);
            }
            env.put("java.naming.security.principal", this.bindUser);
            env.put("java.naming.security.credentials", this.bindPassword);
            this.ctx = new InitialDirContext(env);
        }
        return this.ctx;
    }
    
    @Override
    public void cacheGroupsRefresh() throws IOException {
    }
    
    @Override
    public void cacheGroupsAdd(final List<String> groups) throws IOException {
    }
    
    @Override
    public synchronized Configuration getConf() {
        return this.conf;
    }
    
    @Override
    public synchronized void setConf(final Configuration conf) {
        this.ldapUrl = conf.get("hadoop.security.group.mapping.ldap.url", "");
        if (this.ldapUrl == null || this.ldapUrl.isEmpty()) {
            throw new RuntimeException("LDAP URL is not configured");
        }
        this.useSsl = conf.getBoolean("hadoop.security.group.mapping.ldap.ssl", LdapGroupsMapping.LDAP_USE_SSL_DEFAULT);
        this.keystore = conf.get("hadoop.security.group.mapping.ldap.ssl.keystore", "");
        this.keystorePass = this.getPassword(conf, "hadoop.security.group.mapping.ldap.ssl.keystore.password", "");
        if (this.keystorePass.isEmpty()) {
            this.keystorePass = this.extractPassword(conf.get("hadoop.security.group.mapping.ldap.ssl.keystore.password.file", ""));
        }
        this.bindUser = conf.get("hadoop.security.group.mapping.ldap.bind.user", "");
        this.bindPassword = this.getPassword(conf, "hadoop.security.group.mapping.ldap.bind.password", "");
        if (this.bindPassword.isEmpty()) {
            this.bindPassword = this.extractPassword(conf.get("hadoop.security.group.mapping.ldap.bind.password.file", ""));
        }
        this.baseDN = conf.get("hadoop.security.group.mapping.ldap.base", "");
        this.groupSearchFilter = conf.get("hadoop.security.group.mapping.ldap.search.filter.group", "(objectClass=group)");
        this.userSearchFilter = conf.get("hadoop.security.group.mapping.ldap.search.filter.user", "(&(objectClass=user)(sAMAccountName={0}))");
        this.groupMemberAttr = conf.get("hadoop.security.group.mapping.ldap.search.attr.member", "member");
        this.groupNameAttr = conf.get("hadoop.security.group.mapping.ldap.search.attr.group.name", "cn");
        final int dirSearchTimeout = conf.getInt("hadoop.security.group.mapping.ldap.directory.search.timeout", 10000);
        LdapGroupsMapping.SEARCH_CONTROLS.setTimeLimit(dirSearchTimeout);
        LdapGroupsMapping.SEARCH_CONTROLS.setReturningAttributes(new String[] { this.groupNameAttr });
        this.conf = conf;
    }
    
    String getPassword(final Configuration conf, final String alias, final String defaultPass) {
        String password = null;
        try {
            final char[] passchars = conf.getPassword(alias);
            if (passchars != null) {
                password = new String(passchars);
            }
            else {
                password = defaultPass;
            }
        }
        catch (final IOException ioe) {
            LdapGroupsMapping.LOG.warn("Exception while trying to password for alias " + alias + ": " + ioe.getMessage());
        }
        return password;
    }
    
    String extractPassword(final String pwFile) {
        if (pwFile.isEmpty()) {
            return "";
        }
        final StringBuilder password = new StringBuilder();
        try (final Reader reader = new InputStreamReader(new FileInputStream(pwFile), Charsets.UTF_8)) {
            for (int c = reader.read(); c > -1; c = reader.read()) {
                password.append((char)c);
            }
            return password.toString().trim();
        }
        catch (final IOException ioe) {
            throw new RuntimeException("Could not read password file: " + pwFile, ioe);
        }
    }
    
    static {
        LDAP_USE_SSL_DEFAULT = false;
        LOG = LogFactory.getLog(LdapGroupsMapping.class);
        (SEARCH_CONTROLS = new SearchControls()).setSearchScope(2);
    }
}
