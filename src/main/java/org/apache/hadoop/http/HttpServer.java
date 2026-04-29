// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.http;

import java.util.Enumeration;
import org.mortbay.io.Buffer;
import org.mortbay.jetty.MimeTypes;
import org.mortbay.jetty.handler.ContextHandler;
import javax.servlet.http.HttpServletRequestWrapper;
import javax.servlet.FilterChain;
import javax.servlet.ServletResponse;
import javax.servlet.ServletRequest;
import javax.servlet.FilterConfig;
import javax.servlet.Filter;
import javax.servlet.ServletException;
import java.io.OutputStream;
import java.io.PrintStream;
import org.apache.commons.logging.LogFactory;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.ServletContext;
import java.net.BindException;
import org.mortbay.util.MultiException;
import org.apache.hadoop.security.authentication.server.AuthenticationFilter;
import org.apache.hadoop.security.SecurityUtil;
import java.net.InetSocketAddress;
import java.net.URL;
import java.io.FileNotFoundException;
import org.mortbay.jetty.servlet.FilterHolder;
import java.util.Iterator;
import org.mortbay.jetty.servlet.ServletHandler;
import org.mortbay.jetty.servlet.FilterMapping;
import org.apache.hadoop.security.UserGroupInformation;
import org.mortbay.jetty.servlet.ServletHolder;
import com.sun.jersey.spi.container.servlet.ServletContainer;
import org.apache.hadoop.conf.ConfServlet;
import org.apache.hadoop.jmx.JMXJsonServlet;
import org.apache.hadoop.metrics.MetricsServlet;
import org.apache.hadoop.log.LogLevel;
import javax.servlet.http.HttpServlet;
import org.mortbay.jetty.servlet.DefaultServlet;
import org.mortbay.jetty.HandlerContainer;
import org.apache.hadoop.util.ReflectionUtils;
import org.mortbay.jetty.nio.SelectChannelConnector;
import org.apache.hadoop.util.Shell;
import java.util.Collections;
import org.mortbay.jetty.Handler;
import org.mortbay.jetty.handler.ContextHandlerCollection;
import org.mortbay.thread.ThreadPool;
import org.mortbay.thread.QueuedThreadPool;
import javax.net.ssl.SSLServerSocketFactory;
import org.mortbay.jetty.security.SslSocketConnector;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.HashMap;
import java.io.IOException;
import org.apache.hadoop.conf.Configuration;
import java.util.List;
import org.mortbay.jetty.servlet.Context;
import java.util.Map;
import org.mortbay.jetty.webapp.WebAppContext;
import org.mortbay.jetty.Connector;
import org.mortbay.jetty.Server;
import org.apache.hadoop.security.ssl.SSLFactory;
import org.apache.hadoop.security.authorize.AccessControlList;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HBase" })
@InterfaceStability.Evolving
@Deprecated
public class HttpServer implements FilterContainer
{
    public static final Log LOG;
    static final String FILTER_INITIALIZER_PROPERTY = "hadoop.http.filter.initializers";
    static final String HTTP_MAX_THREADS = "hadoop.http.max.threads";
    public static final String CONF_CONTEXT_ATTRIBUTE = "hadoop.conf";
    public static final String ADMINS_ACL = "admins.acl";
    public static final String SPNEGO_FILTER = "SpnegoFilter";
    public static final String NO_CACHE_FILTER = "NoCacheFilter";
    public static final String BIND_ADDRESS = "bind.address";
    private AccessControlList adminsAcl;
    private SSLFactory sslFactory;
    protected final Server webServer;
    protected final Connector listener;
    protected final WebAppContext webAppContext;
    protected final boolean findPort;
    protected final Map<Context, Boolean> defaultContexts;
    protected final List<String> filterNames;
    private static final int MAX_RETRIES = 10;
    static final String STATE_DESCRIPTION_ALIVE = " - alive";
    static final String STATE_DESCRIPTION_NOT_LIVE = " - not live";
    private final boolean listenerStartedExternally;
    
    public HttpServer(final String name, final String bindAddress, final int port, final boolean findPort) throws IOException {
        this(name, bindAddress, port, findPort, new Configuration());
    }
    
    public HttpServer(final String name, final String bindAddress, final int port, final boolean findPort, final Configuration conf, final Connector connector) throws IOException {
        this(name, bindAddress, port, findPort, conf, null, connector, null);
    }
    
    public HttpServer(final String name, final String bindAddress, final int port, final boolean findPort, final Configuration conf, final String[] pathSpecs) throws IOException {
        this(name, bindAddress, port, findPort, conf, null, null, pathSpecs);
    }
    
    public HttpServer(final String name, final String bindAddress, final int port, final boolean findPort, final Configuration conf) throws IOException {
        this(name, bindAddress, port, findPort, conf, null, null, null);
    }
    
    public HttpServer(final String name, final String bindAddress, final int port, final boolean findPort, final Configuration conf, final AccessControlList adminsAcl) throws IOException {
        this(name, bindAddress, port, findPort, conf, adminsAcl, null, null);
    }
    
    public HttpServer(final String name, final String bindAddress, final int port, final boolean findPort, final Configuration conf, final AccessControlList adminsAcl, final Connector connector) throws IOException {
        this(name, bindAddress, port, findPort, conf, adminsAcl, connector, null);
    }
    
    public HttpServer(final String name, final String bindAddress, final int port, final boolean findPort, Configuration conf, final AccessControlList adminsAcl, final Connector connector, final String[] pathSpecs) throws IOException {
        this.defaultContexts = new HashMap<Context, Boolean>();
        this.filterNames = new ArrayList<String>();
        this.webServer = new Server();
        this.findPort = findPort;
        this.adminsAcl = adminsAcl;
        if (connector == null) {
            this.listenerStartedExternally = false;
            if (conf.getBoolean("hadoop.ssl.enabled", false)) {
                this.sslFactory = new SSLFactory(SSLFactory.Mode.SERVER, conf);
                try {
                    this.sslFactory.init();
                }
                catch (final GeneralSecurityException ex) {
                    throw new IOException(ex);
                }
                final SslSocketConnector sslListener = new SslSocketConnector() {
                    @Override
                    protected SSLServerSocketFactory createFactory() throws Exception {
                        return HttpServer.this.sslFactory.createSSLServerSocketFactory();
                    }
                };
                this.listener = sslListener;
            }
            else {
                this.listener = this.createBaseListener(conf);
            }
            this.listener.setHost(bindAddress);
            this.listener.setPort(port);
        }
        else {
            this.listenerStartedExternally = true;
            this.listener = connector;
        }
        this.webServer.addConnector(this.listener);
        final int maxThreads = conf.getInt("hadoop.http.max.threads", -1);
        final QueuedThreadPool threadPool = (maxThreads == -1) ? new QueuedThreadPool() : new QueuedThreadPool(maxThreads);
        threadPool.setDaemon(true);
        this.webServer.setThreadPool(threadPool);
        final String appDir = this.getWebAppsPath(name);
        final ContextHandlerCollection contexts = new ContextHandlerCollection();
        this.webServer.setHandler(contexts);
        (this.webAppContext = new WebAppContext()).setDisplayName(name);
        this.webAppContext.setContextPath("/");
        this.webAppContext.setWar(appDir + "/" + name);
        this.webAppContext.getServletContext().setAttribute("hadoop.conf", conf);
        this.webAppContext.getServletContext().setAttribute("admins.acl", adminsAcl);
        this.addNoCacheFilter(this.webAppContext);
        this.webServer.addHandler(this.webAppContext);
        this.addDefaultApps(contexts, appDir, conf);
        this.addGlobalFilter("safety", QuotingInputFilter.class.getName(), null);
        final FilterInitializer[] initializers = getFilterInitializers(conf);
        if (initializers != null) {
            conf = new Configuration(conf);
            conf.set("bind.address", bindAddress);
            for (final FilterInitializer c : initializers) {
                c.initFilter(this, conf);
            }
        }
        this.addDefaultServlets();
        if (pathSpecs != null) {
            for (final String path : pathSpecs) {
                HttpServer.LOG.info("adding path spec: " + path);
                this.addFilterPathMapping(path, this.webAppContext);
            }
        }
    }
    
    private void addNoCacheFilter(final WebAppContext ctxt) {
        this.defineFilter(ctxt, "NoCacheFilter", NoCacheFilter.class.getName(), Collections.EMPTY_MAP, new String[] { "/*" });
    }
    
    public Connector createBaseListener(final Configuration conf) throws IOException {
        return createDefaultChannelConnector();
    }
    
    @InterfaceAudience.Private
    public static Connector createDefaultChannelConnector() {
        final SelectChannelConnector ret = new SelectChannelConnectorWithSafeStartup();
        ret.setLowResourceMaxIdleTime(10000);
        ret.setAcceptQueueSize(128);
        ret.setResolveNames(false);
        ret.setUseDirectBuffers(false);
        if (Shell.WINDOWS) {
            ret.setReuseAddress(false);
        }
        ret.setHeaderBufferSize(65536);
        return ret;
    }
    
    private static FilterInitializer[] getFilterInitializers(final Configuration conf) {
        if (conf == null) {
            return null;
        }
        final Class<?>[] classes = conf.getClasses("hadoop.http.filter.initializers", (Class<?>[])new Class[0]);
        if (classes == null) {
            return null;
        }
        final FilterInitializer[] initializers = new FilterInitializer[classes.length];
        for (int i = 0; i < classes.length; ++i) {
            initializers[i] = ReflectionUtils.newInstance(classes[i], conf);
        }
        return initializers;
    }
    
    protected void addDefaultApps(final ContextHandlerCollection parent, final String appDir, final Configuration conf) throws IOException {
        final String logDir = System.getProperty("hadoop.log.dir");
        if (logDir != null) {
            final Context logContext = new Context(parent, "/logs");
            logContext.setResourceBase(logDir);
            logContext.addServlet(AdminAuthorizedServlet.class, "/*");
            if (conf.getBoolean("hadoop.jetty.logs.serve.aliases", true)) {
                logContext.getInitParams().put("org.mortbay.jetty.servlet.Default.aliases", "true");
            }
            logContext.setDisplayName("logs");
            this.setContextAttributes(logContext, conf);
            this.addNoCacheFilter(this.webAppContext);
            this.defaultContexts.put(logContext, true);
        }
        final Context staticContext = new Context(parent, "/static");
        staticContext.setResourceBase(appDir + "/static");
        staticContext.addServlet(DefaultServlet.class, "/*");
        staticContext.setDisplayName("static");
        this.setContextAttributes(staticContext, conf);
        this.defaultContexts.put(staticContext, true);
    }
    
    private void setContextAttributes(final Context context, final Configuration conf) {
        context.getServletContext().setAttribute("hadoop.conf", conf);
        context.getServletContext().setAttribute("admins.acl", this.adminsAcl);
    }
    
    protected void addDefaultServlets() {
        this.addServlet("stacks", "/stacks", StackServlet.class);
        this.addServlet("logLevel", "/logLevel", LogLevel.Servlet.class);
        this.addServlet("metrics", "/metrics", MetricsServlet.class);
        this.addServlet("jmx", "/jmx", JMXJsonServlet.class);
        this.addServlet("conf", "/conf", ConfServlet.class);
    }
    
    public void addContext(final Context ctxt, final boolean isFiltered) throws IOException {
        this.webServer.addHandler(ctxt);
        this.addNoCacheFilter(this.webAppContext);
        this.defaultContexts.put(ctxt, isFiltered);
    }
    
    protected void addContext(final String pathSpec, final String dir, final boolean isFiltered) throws IOException {
        if (0 == this.webServer.getHandlers().length) {
            throw new RuntimeException("Couldn't find handler");
        }
        final WebAppContext webAppCtx = new WebAppContext();
        webAppCtx.setContextPath(pathSpec);
        webAppCtx.setWar(dir);
        this.addContext(webAppCtx, true);
    }
    
    public void setAttribute(final String name, final Object value) {
        this.webAppContext.setAttribute(name, value);
    }
    
    public void addJerseyResourcePackage(final String packageName, final String pathSpec) {
        HttpServer.LOG.info("addJerseyResourcePackage: packageName=" + packageName + ", pathSpec=" + pathSpec);
        final ServletHolder sh = new ServletHolder(ServletContainer.class);
        sh.setInitParameter("com.sun.jersey.config.property.resourceConfigClass", "com.sun.jersey.api.core.PackagesResourceConfig");
        sh.setInitParameter("com.sun.jersey.config.property.packages", packageName);
        this.webAppContext.addServlet(sh, pathSpec);
    }
    
    public void addServlet(final String name, final String pathSpec, final Class<? extends HttpServlet> clazz) {
        this.addInternalServlet(name, pathSpec, clazz, false);
        this.addFilterPathMapping(pathSpec, this.webAppContext);
    }
    
    public void addInternalServlet(final String name, final String pathSpec, final Class<? extends HttpServlet> clazz) {
        this.addInternalServlet(name, pathSpec, clazz, false);
    }
    
    public void addInternalServlet(final String name, final String pathSpec, final Class<? extends HttpServlet> clazz, final boolean requireAuth) {
        final ServletHolder holder = new ServletHolder(clazz);
        if (name != null) {
            holder.setName(name);
        }
        this.webAppContext.addServlet(holder, pathSpec);
        if (requireAuth && UserGroupInformation.isSecurityEnabled()) {
            HttpServer.LOG.info("Adding Kerberos (SPNEGO) filter to " + name);
            final ServletHandler handler = this.webAppContext.getServletHandler();
            final FilterMapping fmap = new FilterMapping();
            fmap.setPathSpec(pathSpec);
            fmap.setFilterName("SpnegoFilter");
            fmap.setDispatches(15);
            handler.addFilterMapping(fmap);
        }
    }
    
    @Override
    public void addFilter(final String name, final String classname, final Map<String, String> parameters) {
        final String[] USER_FACING_URLS = { "*.html", "*.jsp" };
        this.defineFilter(this.webAppContext, name, classname, parameters, USER_FACING_URLS);
        HttpServer.LOG.info("Added filter " + name + " (class=" + classname + ") to context " + this.webAppContext.getDisplayName());
        final String[] ALL_URLS = { "/*" };
        for (final Map.Entry<Context, Boolean> e : this.defaultContexts.entrySet()) {
            if (e.getValue()) {
                final Context ctx = e.getKey();
                this.defineFilter(ctx, name, classname, parameters, ALL_URLS);
                HttpServer.LOG.info("Added filter " + name + " (class=" + classname + ") to context " + ctx.getDisplayName());
            }
        }
        this.filterNames.add(name);
    }
    
    @Override
    public void addGlobalFilter(final String name, final String classname, final Map<String, String> parameters) {
        final String[] ALL_URLS = { "/*" };
        this.defineFilter(this.webAppContext, name, classname, parameters, ALL_URLS);
        for (final Context ctx : this.defaultContexts.keySet()) {
            this.defineFilter(ctx, name, classname, parameters, ALL_URLS);
        }
        HttpServer.LOG.info("Added global filter '" + name + "' (class=" + classname + ")");
    }
    
    public void defineFilter(final Context ctx, final String name, final String classname, final Map<String, String> parameters, final String[] urls) {
        final FilterHolder holder = new FilterHolder();
        holder.setName(name);
        holder.setClassName(classname);
        holder.setInitParameters(parameters);
        final FilterMapping fmap = new FilterMapping();
        fmap.setPathSpecs(urls);
        fmap.setDispatches(15);
        fmap.setFilterName(name);
        final ServletHandler handler = ctx.getServletHandler();
        handler.addFilter(holder, fmap);
    }
    
    protected void addFilterPathMapping(final String pathSpec, final Context webAppCtx) {
        final ServletHandler handler = webAppCtx.getServletHandler();
        for (final String name : this.filterNames) {
            final FilterMapping fmap = new FilterMapping();
            fmap.setPathSpec(pathSpec);
            fmap.setFilterName(name);
            fmap.setDispatches(15);
            handler.addFilterMapping(fmap);
        }
    }
    
    public Object getAttribute(final String name) {
        return this.webAppContext.getAttribute(name);
    }
    
    public WebAppContext getWebAppContext() {
        return this.webAppContext;
    }
    
    protected String getWebAppsPath(final String appName) throws FileNotFoundException {
        final URL url = this.getClass().getClassLoader().getResource("webapps/" + appName);
        if (url == null) {
            throw new FileNotFoundException("webapps/" + appName + " not found in CLASSPATH");
        }
        final String urlString = url.toString();
        return urlString.substring(0, urlString.lastIndexOf(47));
    }
    
    public int getPort() {
        return this.webServer.getConnectors()[0].getLocalPort();
    }
    
    public void setThreads(final int min, final int max) {
        final QueuedThreadPool pool = (QueuedThreadPool)this.webServer.getThreadPool();
        pool.setMinThreads(min);
        pool.setMaxThreads(max);
    }
    
    @Deprecated
    public void addSslListener(final InetSocketAddress addr, final String keystore, final String storPass, final String keyPass) throws IOException {
        if (this.webServer.isStarted()) {
            throw new IOException("Failed to add ssl listener");
        }
        final SslSocketConnector sslListener = new SslSocketConnector();
        sslListener.setHost(addr.getHostName());
        sslListener.setPort(addr.getPort());
        sslListener.setKeystore(keystore);
        sslListener.setPassword(storPass);
        sslListener.setKeyPassword(keyPass);
        this.webServer.addConnector(sslListener);
    }
    
    public void addSslListener(final InetSocketAddress addr, final Configuration sslConf, final boolean needCertsAuth) throws IOException {
        if (this.webServer.isStarted()) {
            throw new IOException("Failed to add ssl listener");
        }
        if (needCertsAuth) {
            System.setProperty("javax.net.ssl.trustStore", sslConf.get("ssl.server.truststore.location", ""));
            System.setProperty("javax.net.ssl.trustStorePassword", sslConf.get("ssl.server.truststore.password", ""));
            System.setProperty("javax.net.ssl.trustStoreType", sslConf.get("ssl.server.truststore.type", "jks"));
        }
        final SslSocketConnector sslListener = new SslSocketConnector();
        sslListener.setHost(addr.getHostName());
        sslListener.setPort(addr.getPort());
        sslListener.setKeystore(sslConf.get("ssl.server.keystore.location"));
        sslListener.setPassword(sslConf.get("ssl.server.keystore.password", ""));
        sslListener.setKeyPassword(sslConf.get("ssl.server.keystore.keypassword", ""));
        sslListener.setKeystoreType(sslConf.get("ssl.server.keystore.type", "jks"));
        sslListener.setNeedClientAuth(needCertsAuth);
        this.webServer.addConnector(sslListener);
    }
    
    protected void initSpnego(final Configuration conf, final String usernameConfKey, final String keytabConfKey) throws IOException {
        final Map<String, String> params = new HashMap<String, String>();
        final String principalInConf = conf.get(usernameConfKey);
        if (principalInConf != null && !principalInConf.isEmpty()) {
            params.put("kerberos.principal", SecurityUtil.getServerPrincipal(principalInConf, this.listener.getHost()));
        }
        final String httpKeytab = conf.get(keytabConfKey);
        if (httpKeytab != null && !httpKeytab.isEmpty()) {
            params.put("kerberos.keytab", httpKeytab);
        }
        params.put("type", "kerberos");
        this.defineFilter(this.webAppContext, "SpnegoFilter", AuthenticationFilter.class.getName(), params, null);
    }
    
    public void start() throws IOException {
        try {
            try {
                this.openListener();
                HttpServer.LOG.info("Jetty bound to port " + this.listener.getLocalPort());
                this.webServer.start();
            }
            catch (final IOException ex) {
                HttpServer.LOG.info("HttpServer.start() threw a non Bind IOException", ex);
                throw ex;
            }
            catch (final MultiException ex2) {
                HttpServer.LOG.info("HttpServer.start() threw a MultiException", ex2);
                throw ex2;
            }
            final Handler[] handlers = this.webServer.getHandlers();
            for (int i = 0; i < handlers.length; ++i) {
                if (handlers[i].isFailed()) {
                    throw new IOException("Problem in starting http server. Server handlers failed");
                }
            }
            final Throwable unavailableException = this.webAppContext.getUnavailableException();
            if (unavailableException != null) {
                this.webServer.stop();
                throw new IOException("Unable to initialize WebAppContext", unavailableException);
            }
        }
        catch (final IOException e) {
            throw e;
        }
        catch (final Exception e2) {
            throw new IOException("Problem starting http server", e2);
        }
    }
    
    void openListener() throws Exception {
        if (this.listener.getLocalPort() != -1) {
            return;
        }
        if (this.listenerStartedExternally) {
            throw new Exception("Expected webserver's listener to be started previously but wasn't");
        }
        int port = this.listener.getPort();
        while (true) {
            try {
                this.listener.close();
                this.listener.open();
            }
            catch (final BindException ex) {
                if (port == 0 || !this.findPort) {
                    final BindException be = new BindException("Port in use: " + this.listener.getHost() + ":" + this.listener.getPort());
                    be.initCause(ex);
                    throw be;
                }
                this.listener.setPort(++port);
                Thread.sleep(100L);
                continue;
            }
            break;
        }
    }
    
    public InetSocketAddress getListenerAddress() {
        int port = this.listener.getLocalPort();
        if (port == -1) {
            port = this.listener.getPort();
        }
        return new InetSocketAddress(this.listener.getHost(), port);
    }
    
    public void stop() throws Exception {
        MultiException exception = null;
        try {
            this.listener.close();
        }
        catch (final Exception e) {
            HttpServer.LOG.error("Error while stopping listener for webapp" + this.webAppContext.getDisplayName(), e);
            exception = this.addMultiException(exception, e);
        }
        try {
            if (this.sslFactory != null) {
                this.sslFactory.destroy();
            }
        }
        catch (final Exception e) {
            HttpServer.LOG.error("Error while destroying the SSLFactory" + this.webAppContext.getDisplayName(), e);
            exception = this.addMultiException(exception, e);
        }
        try {
            this.webAppContext.clearAttributes();
            this.webAppContext.stop();
        }
        catch (final Exception e) {
            HttpServer.LOG.error("Error while stopping web app context for webapp " + this.webAppContext.getDisplayName(), e);
            exception = this.addMultiException(exception, e);
        }
        try {
            this.webServer.stop();
        }
        catch (final Exception e) {
            HttpServer.LOG.error("Error while stopping web server for webapp " + this.webAppContext.getDisplayName(), e);
            exception = this.addMultiException(exception, e);
        }
        if (exception != null) {
            exception.ifExceptionThrow();
        }
    }
    
    private MultiException addMultiException(MultiException exception, final Exception e) {
        if (exception == null) {
            exception = new MultiException();
        }
        exception.add(e);
        return exception;
    }
    
    public void join() throws InterruptedException {
        this.webServer.join();
    }
    
    public boolean isAlive() {
        return this.webServer != null && this.webServer.isStarted();
    }
    
    @Override
    public String toString() {
        return (this.listener != null) ? ("HttpServer at http://" + this.listener.getHost() + ":" + this.listener.getLocalPort() + "/" + (this.isAlive() ? " - alive" : " - not live")) : "Inactive HttpServer";
    }
    
    public static boolean isInstrumentationAccessAllowed(final ServletContext servletContext, final HttpServletRequest request, final HttpServletResponse response) throws IOException {
        final Configuration conf = (Configuration)servletContext.getAttribute("hadoop.conf");
        boolean access = true;
        final boolean adminAccess = conf.getBoolean("hadoop.security.instrumentation.requires.admin", false);
        if (adminAccess) {
            access = hasAdministratorAccess(servletContext, request, response);
        }
        return access;
    }
    
    public static boolean hasAdministratorAccess(final ServletContext servletContext, final HttpServletRequest request, final HttpServletResponse response) throws IOException {
        final Configuration conf = (Configuration)servletContext.getAttribute("hadoop.conf");
        if (!conf.getBoolean("hadoop.security.authorization", false)) {
            return true;
        }
        final String remoteUser = request.getRemoteUser();
        if (remoteUser == null) {
            response.sendError(401, "Unauthenticated users are not authorized to access this page.");
            return false;
        }
        if (servletContext.getAttribute("admins.acl") != null && !userHasAdministratorAccess(servletContext, remoteUser)) {
            response.sendError(401, "User " + remoteUser + " is unauthorized to access this page.");
            return false;
        }
        return true;
    }
    
    public static boolean userHasAdministratorAccess(final ServletContext servletContext, final String remoteUser) {
        final AccessControlList adminsAcl = (AccessControlList)servletContext.getAttribute("admins.acl");
        final UserGroupInformation remoteUserUGI = UserGroupInformation.createRemoteUser(remoteUser);
        return adminsAcl != null && adminsAcl.isUserAllowed(remoteUserUGI);
    }
    
    static {
        LOG = LogFactory.getLog(HttpServer.class);
    }
    
    private static class SelectChannelConnectorWithSafeStartup extends SelectChannelConnector
    {
        public SelectChannelConnectorWithSafeStartup() {
        }
        
        @Override
        public boolean isRunning() {
            if (super.isRunning()) {
                return true;
            }
            HttpServer.LOG.warn("HttpServer Acceptor: isRunning is false. Rechecking.");
            try {
                Thread.sleep(10L);
            }
            catch (final InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
            final boolean runState = super.isRunning();
            HttpServer.LOG.warn("HttpServer Acceptor: isRunning is " + runState);
            return runState;
        }
    }
    
    public static class StackServlet extends HttpServlet
    {
        private static final long serialVersionUID = -6284183679759467039L;
        
        public void doGet(final HttpServletRequest request, final HttpServletResponse response) throws ServletException, IOException {
            if (!HttpServer.isInstrumentationAccessAllowed(this.getServletContext(), request, response)) {
                return;
            }
            response.setContentType("text/plain; charset=UTF-8");
            try (final PrintStream out = new PrintStream(response.getOutputStream(), false, "UTF-8")) {
                ReflectionUtils.printThreadInfo(out, "");
            }
            ReflectionUtils.logThreadInfo(HttpServer.LOG, "jsp requested", 1L);
        }
    }
    
    public static class QuotingInputFilter implements Filter
    {
        private FilterConfig config;
        
        @Override
        public void init(final FilterConfig config) throws ServletException {
            this.config = config;
        }
        
        @Override
        public void destroy() {
        }
        
        @Override
        public void doFilter(final ServletRequest request, final ServletResponse response, final FilterChain chain) throws IOException, ServletException {
            final HttpServletRequestWrapper quoted = new RequestQuoter((HttpServletRequest)request);
            final HttpServletResponse httpResponse = (HttpServletResponse)response;
            final String mime = this.inferMimeType(request);
            if (mime == null) {
                httpResponse.setContentType("text/plain; charset=utf-8");
            }
            else if (mime.startsWith("text/html")) {
                httpResponse.setContentType("text/html; charset=utf-8");
            }
            else if (mime.startsWith("application/xml")) {
                httpResponse.setContentType("text/xml; charset=utf-8");
            }
            chain.doFilter(quoted, httpResponse);
        }
        
        private String inferMimeType(final ServletRequest request) {
            final String path = ((HttpServletRequest)request).getRequestURI();
            final ContextHandler.SContext sContext = (ContextHandler.SContext)this.config.getServletContext();
            final MimeTypes mimes = sContext.getContextHandler().getMimeTypes();
            final Buffer mimeBuffer = mimes.getMimeByExtension(path);
            return (mimeBuffer == null) ? null : mimeBuffer.toString();
        }
        
        public static class RequestQuoter extends HttpServletRequestWrapper
        {
            private final HttpServletRequest rawRequest;
            
            public RequestQuoter(final HttpServletRequest rawRequest) {
                super(rawRequest);
                this.rawRequest = rawRequest;
            }
            
            @Override
            public Enumeration<String> getParameterNames() {
                return new Enumeration<String>() {
                    private Enumeration<String> rawIterator = RequestQuoter.this.rawRequest.getParameterNames();
                    
                    @Override
                    public boolean hasMoreElements() {
                        return this.rawIterator.hasMoreElements();
                    }
                    
                    @Override
                    public String nextElement() {
                        return HtmlQuoting.quoteHtmlChars(this.rawIterator.nextElement());
                    }
                };
            }
            
            @Override
            public String getParameter(final String name) {
                return HtmlQuoting.quoteHtmlChars(this.rawRequest.getParameter(HtmlQuoting.unquoteHtmlChars(name)));
            }
            
            @Override
            public String[] getParameterValues(final String name) {
                final String unquoteName = HtmlQuoting.unquoteHtmlChars(name);
                final String[] unquoteValue = this.rawRequest.getParameterValues(unquoteName);
                if (unquoteValue == null) {
                    return null;
                }
                final String[] result = new String[unquoteValue.length];
                for (int i = 0; i < result.length; ++i) {
                    result[i] = HtmlQuoting.quoteHtmlChars(unquoteValue[i]);
                }
                return result;
            }
            
            @Override
            public Map<String, String[]> getParameterMap() {
                final Map<String, String[]> result = new HashMap<String, String[]>();
                final Map<String, String[]> raw = this.rawRequest.getParameterMap();
                for (final Map.Entry<String, String[]> item : raw.entrySet()) {
                    final String[] rawValue = item.getValue();
                    final String[] cookedValue = new String[rawValue.length];
                    for (int i = 0; i < rawValue.length; ++i) {
                        cookedValue[i] = HtmlQuoting.quoteHtmlChars(rawValue[i]);
                    }
                    result.put(HtmlQuoting.quoteHtmlChars(item.getKey()), cookedValue);
                }
                return result;
            }
            
            @Override
            public StringBuffer getRequestURL() {
                final String url = this.rawRequest.getRequestURL().toString();
                return new StringBuffer(HtmlQuoting.quoteHtmlChars(url));
            }
            
            @Override
            public String getServerName() {
                return HtmlQuoting.quoteHtmlChars(this.rawRequest.getServerName());
            }
        }
    }
}
