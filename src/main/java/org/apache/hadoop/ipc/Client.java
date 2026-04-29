// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.ipc;

import org.apache.hadoop.io.retry.RetryPolicies;
import java.net.SocketTimeoutException;
import java.io.FilterInputStream;
import java.util.Map;
import java.io.DataInput;
import org.apache.hadoop.util.ReflectionUtils;
import com.google.protobuf.CodedOutputStream;
import java.util.concurrent.Future;
import java.util.concurrent.ExecutionException;
import java.io.Closeable;
import org.apache.hadoop.io.IOUtils;
import org.apache.hadoop.io.DataOutputBuffer;
import org.apache.hadoop.ipc.protobuf.IpcConnectionContextProtos;
import java.io.DataOutput;
import com.google.protobuf.Message;
import java.io.BufferedOutputStream;
import java.io.BufferedInputStream;
import org.apache.htrace.Trace;
import java.security.PrivilegedExceptionAction;
import java.util.Random;
import java.net.InetAddress;
import org.apache.hadoop.net.ConnectTimeoutException;
import java.net.SocketAddress;
import org.apache.hadoop.security.SecurityUtil;
import org.apache.hadoop.security.KerberosInfo;
import java.io.InputStream;
import org.apache.hadoop.util.Time;
import java.io.OutputStream;
import org.apache.hadoop.util.ProtoUtil;
import java.net.UnknownHostException;
import java.util.concurrent.atomic.AtomicLong;
import java.io.ByteArrayOutputStream;
import org.apache.hadoop.io.retry.RetryPolicy;
import java.io.DataOutputStream;
import java.io.DataInputStream;
import java.net.Socket;
import org.apache.hadoop.security.SaslRpcClient;
import org.apache.hadoop.security.SaslRpcServer;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import org.apache.commons.logging.LogFactory;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import java.util.Set;
import java.io.InterruptedIOException;
import java.util.concurrent.RejectedExecutionException;
import org.apache.hadoop.security.UserGroupInformation;
import java.net.InetSocketAddress;
import java.util.Iterator;
import org.apache.hadoop.net.NetUtils;
import java.io.IOException;
import org.apache.hadoop.util.StringUtils;
import java.util.Arrays;
import java.io.EOFException;
import org.apache.hadoop.ipc.protobuf.RpcHeaderProtos;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Preconditions;
import java.util.concurrent.ExecutorService;
import javax.net.SocketFactory;
import org.apache.hadoop.conf.Configuration;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.hadoop.io.Writable;
import java.util.Hashtable;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.commons.logging.Log;

public class Client
{
    public static final Log LOG;
    private static final AtomicInteger callIdCounter;
    private static final ThreadLocal<Integer> callId;
    private static final ThreadLocal<Integer> retryCount;
    private Hashtable<ConnectionId, Connection> connections;
    private Class<? extends Writable> valueClass;
    private AtomicBoolean running;
    private final Configuration conf;
    private SocketFactory socketFactory;
    private int refCount;
    private final int connectionTimeout;
    private final boolean fallbackAllowed;
    private final byte[] clientId;
    static final int CONNECTION_CONTEXT_CALL_ID = -3;
    private final ExecutorService sendParamsExecutor;
    private static final ClientExecutorServiceFactory clientExcecutorFactory;
    
    public static void setCallIdAndRetryCount(final int cid, final int rc) {
        Preconditions.checkArgument(cid != -2);
        Preconditions.checkState(Client.callId.get() == null);
        Preconditions.checkArgument(rc != -1);
        Client.callId.set(cid);
        Client.retryCount.set(rc);
    }
    
    static final void setPingInterval(final Configuration conf, final int pingInterval) {
        conf.setInt("ipc.ping.interval", pingInterval);
    }
    
    static final int getPingInterval(final Configuration conf) {
        return conf.getInt("ipc.ping.interval", 60000);
    }
    
    public static final int getTimeout(final Configuration conf) {
        if (!conf.getBoolean("ipc.client.ping", true)) {
            return getPingInterval(conf);
        }
        return -1;
    }
    
    public static final void setConnectTimeout(final Configuration conf, final int timeout) {
        conf.setInt("ipc.client.connect.timeout", timeout);
    }
    
    @VisibleForTesting
    public static final ExecutorService getClientExecutor() {
        return Client.clientExcecutorFactory.clientExecutor;
    }
    
    synchronized void incCount() {
        ++this.refCount;
    }
    
    synchronized void decCount() {
        --this.refCount;
    }
    
    synchronized boolean isZeroReference() {
        return this.refCount == 0;
    }
    
    void checkResponse(final RpcHeaderProtos.RpcResponseHeaderProto header) throws IOException {
        if (header == null) {
            throw new EOFException("Response is null.");
        }
        if (header.hasClientId()) {
            final byte[] id = header.getClientId().toByteArray();
            if (!Arrays.equals(id, RpcConstants.DUMMY_CLIENT_ID) && !Arrays.equals(id, this.clientId)) {
                throw new IOException("Client IDs not matched: local ID=" + StringUtils.byteToHexString(this.clientId) + ", ID in response=" + StringUtils.byteToHexString(header.getClientId().toByteArray()));
            }
        }
    }
    
    Call createCall(final RPC.RpcKind rpcKind, final Writable rpcRequest) {
        return new Call(rpcKind, rpcRequest);
    }
    
    public Client(final Class<? extends Writable> valueClass, final Configuration conf, final SocketFactory factory) {
        this.connections = new Hashtable<ConnectionId, Connection>();
        this.running = new AtomicBoolean(true);
        this.refCount = 1;
        this.valueClass = valueClass;
        this.conf = conf;
        this.socketFactory = factory;
        this.connectionTimeout = conf.getInt("ipc.client.connect.timeout", 20000);
        this.fallbackAllowed = conf.getBoolean("ipc.client.fallback-to-simple-auth-allowed", false);
        this.clientId = ClientId.getClientId();
        this.sendParamsExecutor = Client.clientExcecutorFactory.refAndGetInstance();
    }
    
    public Client(final Class<? extends Writable> valueClass, final Configuration conf) {
        this(valueClass, conf, NetUtils.getDefaultSocketFactory(conf));
    }
    
    SocketFactory getSocketFactory() {
        return this.socketFactory;
    }
    
    public void stop() {
        if (Client.LOG.isDebugEnabled()) {
            Client.LOG.debug("Stopping client");
        }
        if (!this.running.compareAndSet(true, false)) {
            return;
        }
        synchronized (this.connections) {
            for (final Connection conn : this.connections.values()) {
                conn.interrupt();
            }
        }
        while (!this.connections.isEmpty()) {
            try {
                Thread.sleep(100L);
            }
            catch (final InterruptedException ex) {}
        }
        Client.clientExcecutorFactory.unrefAndCleanup();
    }
    
    public Writable call(final Writable param, final InetSocketAddress address) throws IOException {
        return this.call(RPC.RpcKind.RPC_BUILTIN, param, address);
    }
    
    @Deprecated
    public Writable call(final RPC.RpcKind rpcKind, final Writable param, final InetSocketAddress address) throws IOException {
        return this.call(rpcKind, param, address, null);
    }
    
    @Deprecated
    public Writable call(final RPC.RpcKind rpcKind, final Writable param, final InetSocketAddress addr, final UserGroupInformation ticket) throws IOException {
        final ConnectionId remoteId = ConnectionId.getConnectionId(addr, null, ticket, 0, this.conf);
        return this.call(rpcKind, param, remoteId);
    }
    
    @Deprecated
    public Writable call(final RPC.RpcKind rpcKind, final Writable param, final InetSocketAddress addr, final Class<?> protocol, final UserGroupInformation ticket, final int rpcTimeout) throws IOException {
        final ConnectionId remoteId = ConnectionId.getConnectionId(addr, protocol, ticket, rpcTimeout, this.conf);
        return this.call(rpcKind, param, remoteId);
    }
    
    public Writable call(final Writable param, final InetSocketAddress addr, final Class<?> protocol, final UserGroupInformation ticket, final int rpcTimeout, final Configuration conf) throws IOException {
        final ConnectionId remoteId = ConnectionId.getConnectionId(addr, protocol, ticket, rpcTimeout, conf);
        return this.call(RPC.RpcKind.RPC_BUILTIN, param, remoteId);
    }
    
    public Writable call(final Writable param, final InetSocketAddress addr, final Class<?> protocol, final UserGroupInformation ticket, final int rpcTimeout, final int serviceClass, final Configuration conf) throws IOException {
        final ConnectionId remoteId = ConnectionId.getConnectionId(addr, protocol, ticket, rpcTimeout, conf);
        return this.call(RPC.RpcKind.RPC_BUILTIN, param, remoteId, serviceClass);
    }
    
    public Writable call(final RPC.RpcKind rpcKind, final Writable param, final InetSocketAddress addr, final Class<?> protocol, final UserGroupInformation ticket, final int rpcTimeout, final Configuration conf) throws IOException {
        final ConnectionId remoteId = ConnectionId.getConnectionId(addr, protocol, ticket, rpcTimeout, conf);
        return this.call(rpcKind, param, remoteId);
    }
    
    public Writable call(final Writable param, final ConnectionId remoteId) throws IOException {
        return this.call(RPC.RpcKind.RPC_BUILTIN, param, remoteId);
    }
    
    public Writable call(final RPC.RpcKind rpcKind, final Writable rpcRequest, final ConnectionId remoteId) throws IOException {
        return this.call(rpcKind, rpcRequest, remoteId, 0);
    }
    
    public Writable call(final RPC.RpcKind rpcKind, final Writable rpcRequest, final ConnectionId remoteId, final AtomicBoolean fallbackToSimpleAuth) throws IOException {
        return this.call(rpcKind, rpcRequest, remoteId, 0, fallbackToSimpleAuth);
    }
    
    public Writable call(final RPC.RpcKind rpcKind, final Writable rpcRequest, final ConnectionId remoteId, final int serviceClass) throws IOException {
        return this.call(rpcKind, rpcRequest, remoteId, serviceClass, null);
    }
    
    public Writable call(final RPC.RpcKind rpcKind, final Writable rpcRequest, final ConnectionId remoteId, final int serviceClass, final AtomicBoolean fallbackToSimpleAuth) throws IOException {
        final Call call = this.createCall(rpcKind, rpcRequest);
        final Connection connection = this.getConnection(remoteId, call, serviceClass, fallbackToSimpleAuth);
        try {
            connection.sendRpcRequest(call);
        }
        catch (final RejectedExecutionException e) {
            throw new IOException("connection has been closed", e);
        }
        catch (final InterruptedException e2) {
            Thread.currentThread().interrupt();
            Client.LOG.warn("interrupted waiting to send rpc request to server", e2);
            throw new IOException(e2);
        }
        synchronized (call) {
            while (!call.done) {
                try {
                    call.wait();
                    continue;
                }
                catch (final InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new InterruptedIOException("Call interrupted");
                }
                break;
            }
            if (call.error == null) {
                return call.getRpcResponse();
            }
            if (call.error instanceof RemoteException) {
                call.error.fillInStackTrace();
                throw call.error;
            }
            final InetSocketAddress address = connection.getRemoteAddress();
            throw NetUtils.wrapException(address.getHostName(), address.getPort(), NetUtils.getHostname(), 0, call.error);
        }
    }
    
    @InterfaceAudience.Private
    @InterfaceStability.Unstable
    Set<ConnectionId> getConnectionIds() {
        synchronized (this.connections) {
            return this.connections.keySet();
        }
    }
    
    private Connection getConnection(final ConnectionId remoteId, final Call call, final int serviceClass, final AtomicBoolean fallbackToSimpleAuth) throws IOException {
        if (!this.running.get()) {
            throw new IOException("The client is stopped");
        }
        Connection connection;
        do {
            synchronized (this.connections) {
                connection = this.connections.get(remoteId);
                if (connection != null) {
                    continue;
                }
                connection = new Connection(remoteId, serviceClass);
                this.connections.put(remoteId, connection);
            }
        } while (!connection.addCall(call));
        connection.setupIOstreams(fallbackToSimpleAuth);
        return connection;
    }
    
    public static int nextCallId() {
        return Client.callIdCounter.getAndIncrement() & Integer.MAX_VALUE;
    }
    
    static {
        LOG = LogFactory.getLog(Client.class);
        callIdCounter = new AtomicInteger();
        callId = new ThreadLocal<Integer>();
        retryCount = new ThreadLocal<Integer>();
        clientExcecutorFactory = new ClientExecutorServiceFactory();
    }
    
    private static class ClientExecutorServiceFactory
    {
        private int executorRefCount;
        private ExecutorService clientExecutor;
        
        private ClientExecutorServiceFactory() {
            this.executorRefCount = 0;
            this.clientExecutor = null;
        }
        
        synchronized ExecutorService refAndGetInstance() {
            if (this.executorRefCount == 0) {
                this.clientExecutor = Executors.newCachedThreadPool(new ThreadFactoryBuilder().setDaemon(true).setNameFormat("IPC Parameter Sending Thread #%d").build());
            }
            ++this.executorRefCount;
            return this.clientExecutor;
        }
        
        synchronized ExecutorService unrefAndCleanup() {
            --this.executorRefCount;
            assert this.executorRefCount >= 0;
            if (this.executorRefCount == 0) {
                this.clientExecutor.shutdown();
                try {
                    if (!this.clientExecutor.awaitTermination(1L, TimeUnit.MINUTES)) {
                        this.clientExecutor.shutdownNow();
                    }
                }
                catch (final InterruptedException e) {
                    Client.LOG.warn("Interrupted while waiting for clientExecutor to stop");
                    this.clientExecutor.shutdownNow();
                    Thread.currentThread().interrupt();
                }
                this.clientExecutor = null;
            }
            return this.clientExecutor;
        }
    }
    
    static class Call
    {
        final int id;
        final int retry;
        final Writable rpcRequest;
        Writable rpcResponse;
        IOException error;
        final RPC.RpcKind rpcKind;
        boolean done;
        
        private Call(final RPC.RpcKind rpcKind, final Writable param) {
            this.rpcKind = rpcKind;
            this.rpcRequest = param;
            final Integer id = Client.callId.get();
            if (id == null) {
                this.id = Client.nextCallId();
            }
            else {
                Client.callId.set(null);
                this.id = id;
            }
            final Integer rc = Client.retryCount.get();
            if (rc == null) {
                this.retry = 0;
            }
            else {
                this.retry = rc;
            }
        }
        
        protected synchronized void callComplete() {
            this.done = true;
            this.notify();
        }
        
        public synchronized void setException(final IOException error) {
            this.error = error;
            this.callComplete();
        }
        
        public synchronized void setRpcResponse(final Writable rpcResponse) {
            this.rpcResponse = rpcResponse;
            this.callComplete();
        }
        
        public synchronized Writable getRpcResponse() {
            return this.rpcResponse;
        }
    }
    
    private class Connection extends Thread
    {
        private InetSocketAddress server;
        private final ConnectionId remoteId;
        private SaslRpcServer.AuthMethod authMethod;
        private Server.AuthProtocol authProtocol;
        private int serviceClass;
        private SaslRpcClient saslRpcClient;
        private Socket socket;
        private DataInputStream in;
        private DataOutputStream out;
        private int rpcTimeout;
        private int maxIdleTime;
        private final RetryPolicy connectionRetryPolicy;
        private final int maxRetriesOnSasl;
        private int maxRetriesOnSocketTimeouts;
        private boolean tcpNoDelay;
        private boolean doPing;
        private int pingInterval;
        private ByteArrayOutputStream pingRequest;
        private Hashtable<Integer, Call> calls;
        private AtomicLong lastActivity;
        private AtomicBoolean shouldCloseConnection;
        private IOException closeException;
        private final Object sendRpcRequestLock;
        
        public Connection(final ConnectionId remoteId, final int serviceClass) throws IOException {
            this.socket = null;
            this.calls = new Hashtable<Integer, Call>();
            this.lastActivity = new AtomicLong();
            this.shouldCloseConnection = new AtomicBoolean();
            this.sendRpcRequestLock = new Object();
            this.remoteId = remoteId;
            this.server = remoteId.getAddress();
            if (this.server.isUnresolved()) {
                throw NetUtils.wrapException(this.server.getHostName(), this.server.getPort(), null, 0, new UnknownHostException());
            }
            this.rpcTimeout = remoteId.getRpcTimeout();
            this.maxIdleTime = remoteId.getMaxIdleTime();
            this.connectionRetryPolicy = remoteId.connectionRetryPolicy;
            this.maxRetriesOnSasl = remoteId.getMaxRetriesOnSasl();
            this.maxRetriesOnSocketTimeouts = remoteId.getMaxRetriesOnSocketTimeouts();
            this.tcpNoDelay = remoteId.getTcpNoDelay();
            this.doPing = remoteId.getDoPing();
            if (this.doPing) {
                this.pingRequest = new ByteArrayOutputStream();
                final RpcHeaderProtos.RpcRequestHeaderProto pingHeader = ProtoUtil.makeRpcRequestHeader(RPC.RpcKind.RPC_PROTOCOL_BUFFER, RpcHeaderProtos.RpcRequestHeaderProto.OperationProto.RPC_FINAL_PACKET, -4, -1, Client.this.clientId);
                pingHeader.writeDelimitedTo(this.pingRequest);
            }
            this.pingInterval = remoteId.getPingInterval();
            this.serviceClass = serviceClass;
            if (Client.LOG.isDebugEnabled()) {
                Client.LOG.debug("The ping interval is " + this.pingInterval + " ms.");
            }
            final UserGroupInformation ticket = remoteId.getTicket();
            final boolean trySasl = UserGroupInformation.isSecurityEnabled() || (ticket != null && !ticket.getTokens().isEmpty());
            this.authProtocol = (trySasl ? Server.AuthProtocol.SASL : Server.AuthProtocol.NONE);
            this.setName("IPC Client (" + Client.this.socketFactory.hashCode() + ") connection to " + this.server.toString() + " from " + ((ticket == null) ? "an unknown user" : ticket.getUserName()));
            this.setDaemon(true);
        }
        
        private void touch() {
            this.lastActivity.set(Time.now());
        }
        
        private synchronized boolean addCall(final Call call) {
            if (this.shouldCloseConnection.get()) {
                return false;
            }
            this.calls.put(call.id, call);
            this.notify();
            return true;
        }
        
        private synchronized void disposeSasl() {
            if (this.saslRpcClient != null) {
                try {
                    this.saslRpcClient.dispose();
                    this.saslRpcClient = null;
                }
                catch (final IOException ex) {}
            }
        }
        
        private synchronized boolean shouldAuthenticateOverKrb() throws IOException {
            final UserGroupInformation loginUser = UserGroupInformation.getLoginUser();
            final UserGroupInformation currentUser = UserGroupInformation.getCurrentUser();
            final UserGroupInformation realUser = currentUser.getRealUser();
            return this.authMethod == SaslRpcServer.AuthMethod.KERBEROS && loginUser != null && loginUser.hasKerberosCredentials() && (loginUser.equals(currentUser) || loginUser.equals(realUser));
        }
        
        private synchronized SaslRpcServer.AuthMethod setupSaslConnection(final InputStream in2, final OutputStream out2) throws IOException {
            this.saslRpcClient = new SaslRpcClient(this.remoteId.getTicket(), this.remoteId.getProtocol(), this.remoteId.getAddress(), this.remoteId.conf);
            return this.saslRpcClient.saslConnect(in2, out2);
        }
        
        private synchronized boolean updateAddress() throws IOException {
            final InetSocketAddress currentAddr = NetUtils.createSocketAddrForHost(this.server.getHostName(), this.server.getPort());
            if (!this.server.equals(currentAddr)) {
                Client.LOG.warn("Address change detected. Old: " + this.server.toString() + " New: " + currentAddr.toString());
                this.server = currentAddr;
                return true;
            }
            return false;
        }
        
        private synchronized void setupConnection() throws IOException {
            short ioFailures = 0;
            short timeoutFailures = 0;
            while (true) {
                try {
                    (this.socket = Client.this.socketFactory.createSocket()).setTcpNoDelay(this.tcpNoDelay);
                    this.socket.setKeepAlive(true);
                    final UserGroupInformation ticket = this.remoteId.getTicket();
                    if (ticket != null && ticket.hasKerberosCredentials()) {
                        final KerberosInfo krbInfo = this.remoteId.getProtocol().getAnnotation(KerberosInfo.class);
                        if (krbInfo != null && krbInfo.clientPrincipal() != null) {
                            final String host = SecurityUtil.getHostFromPrincipal(this.remoteId.getTicket().getUserName());
                            final InetAddress localAddr = NetUtils.getLocalInetAddress(host);
                            if (localAddr != null) {
                                this.socket.bind(new InetSocketAddress(localAddr, 0));
                            }
                        }
                    }
                    NetUtils.connect(this.socket, this.server, Client.this.connectionTimeout);
                    if (this.rpcTimeout > 0) {
                        this.pingInterval = this.rpcTimeout;
                    }
                    this.socket.setSoTimeout(this.pingInterval);
                }
                catch (final ConnectTimeoutException toe) {
                    if (this.updateAddress()) {
                        ioFailures = (timeoutFailures = 0);
                    }
                    final short curRetries = timeoutFailures;
                    ++timeoutFailures;
                    this.handleConnectionTimeout(curRetries, this.maxRetriesOnSocketTimeouts, toe);
                    continue;
                }
                catch (final IOException ie) {
                    if (this.updateAddress()) {
                        ioFailures = (timeoutFailures = 0);
                    }
                    final short curRetries2 = ioFailures;
                    ++ioFailures;
                    this.handleConnectionFailure(curRetries2, ie);
                    continue;
                }
                break;
            }
        }
        
        private synchronized void handleSaslConnectionFailure(final int currRetries, final int maxRetries, final Exception ex, final Random rand, final UserGroupInformation ugi) throws IOException, InterruptedException {
            ugi.doAs((PrivilegedExceptionAction<Object>)new PrivilegedExceptionAction<Object>() {
                @Override
                public Object run() throws IOException, InterruptedException {
                    final short MAX_BACKOFF = 5000;
                    Connection.this.closeConnection();
                    Connection.this.disposeSasl();
                    if (Connection.this.shouldAuthenticateOverKrb()) {
                        if (currRetries < maxRetries) {
                            if (Client.LOG.isDebugEnabled()) {
                                Client.LOG.debug("Exception encountered while connecting to the server : " + ex);
                            }
                            if (UserGroupInformation.isLoginKeytabBased()) {
                                UserGroupInformation.getLoginUser().reloginFromKeytab();
                            }
                            else if (UserGroupInformation.isLoginTicketBased()) {
                                UserGroupInformation.getLoginUser().reloginFromTicketCache();
                            }
                            Thread.sleep(rand.nextInt(5000) + 1);
                            return null;
                        }
                        final String msg = "Couldn't setup connection for " + UserGroupInformation.getLoginUser().getUserName() + " to " + Connection.this.remoteId;
                        Client.LOG.warn(msg, ex);
                        throw (IOException)new IOException(msg).initCause(ex);
                    }
                    else {
                        Client.LOG.warn("Exception encountered while connecting to the server : " + ex);
                        if (ex instanceof RemoteException) {
                            throw (RemoteException)ex;
                        }
                        throw new IOException(ex);
                    }
                }
            });
        }
        
        private synchronized void setupIOstreams(final AtomicBoolean fallbackToSimpleAuth) {
            if (this.socket != null || this.shouldCloseConnection.get()) {
                return;
            }
            try {
                if (Client.LOG.isDebugEnabled()) {
                    Client.LOG.debug("Connecting to " + this.server);
                }
                if (Trace.isTracing()) {
                    Trace.addTimelineAnnotation("IPC client connecting to " + this.server);
                }
                short numRetries = 0;
                Random rand = null;
                InputStream inStream;
                OutputStream outStream;
                while (true) {
                    this.setupConnection();
                    inStream = NetUtils.getInputStream(this.socket);
                    outStream = NetUtils.getOutputStream(this.socket);
                    this.writeConnectionHeader(outStream);
                    if (this.authProtocol != Server.AuthProtocol.SASL) {
                        break;
                    }
                    final InputStream in2 = inStream;
                    final OutputStream out2 = outStream;
                    UserGroupInformation ticket = this.remoteId.getTicket();
                    if (ticket.getRealUser() != null) {
                        ticket = ticket.getRealUser();
                    }
                    try {
                        this.authMethod = ticket.doAs((PrivilegedExceptionAction<SaslRpcServer.AuthMethod>)new PrivilegedExceptionAction<SaslRpcServer.AuthMethod>() {
                            @Override
                            public SaslRpcServer.AuthMethod run() throws IOException, InterruptedException {
                                return Connection.this.setupSaslConnection(in2, out2);
                            }
                        });
                    }
                    catch (final Exception ex) {
                        this.authMethod = this.saslRpcClient.getAuthMethod();
                        if (rand == null) {
                            rand = new Random();
                        }
                        final short currRetries = numRetries;
                        ++numRetries;
                        this.handleSaslConnectionFailure(currRetries, this.maxRetriesOnSasl, ex, rand, ticket);
                        continue;
                    }
                    if (this.authMethod != SaslRpcServer.AuthMethod.SIMPLE) {
                        inStream = this.saslRpcClient.getInputStream(inStream);
                        outStream = this.saslRpcClient.getOutputStream(outStream);
                        this.remoteId.saslQop = (String)this.saslRpcClient.getNegotiatedProperty("javax.security.sasl.qop");
                        Client.LOG.debug("Negotiated QOP is :" + this.remoteId.saslQop);
                        if (fallbackToSimpleAuth != null) {
                            fallbackToSimpleAuth.set(false);
                            break;
                        }
                        break;
                    }
                    else {
                        if (!UserGroupInformation.isSecurityEnabled()) {
                            break;
                        }
                        if (!Client.this.fallbackAllowed) {
                            throw new IOException("Server asks us to fall back to SIMPLE auth, but this client is configured to only allow secure connections.");
                        }
                        if (fallbackToSimpleAuth != null) {
                            fallbackToSimpleAuth.set(true);
                            break;
                        }
                        break;
                    }
                }
                if (this.doPing) {
                    inStream = new PingInputStream(inStream);
                }
                this.in = new DataInputStream(new BufferedInputStream(inStream));
                if (!(outStream instanceof BufferedOutputStream)) {
                    outStream = new BufferedOutputStream(outStream);
                }
                this.out = new DataOutputStream(outStream);
                this.writeConnectionContext(this.remoteId, this.authMethod);
                this.touch();
                if (Trace.isTracing()) {
                    Trace.addTimelineAnnotation("IPC client connected to " + this.server);
                }
                this.start();
            }
            catch (final Throwable t) {
                if (t instanceof IOException) {
                    this.markClosed((IOException)t);
                }
                else {
                    this.markClosed(new IOException("Couldn't set up IO streams", t));
                }
                this.close();
            }
        }
        
        private void closeConnection() {
            if (this.socket == null) {
                return;
            }
            try {
                this.socket.close();
            }
            catch (final IOException e) {
                Client.LOG.warn("Not able to close a socket", e);
            }
            this.socket = null;
        }
        
        private void handleConnectionTimeout(final int curRetries, final int maxRetries, final IOException ioe) throws IOException {
            this.closeConnection();
            if (curRetries >= maxRetries) {
                throw ioe;
            }
            Client.LOG.info("Retrying connect to server: " + this.server + ". Already tried " + curRetries + " time(s); maxRetries=" + maxRetries);
        }
        
        private void handleConnectionFailure(final int curRetries, final IOException ioe) throws IOException {
            this.closeConnection();
            RetryPolicy.RetryAction action;
            try {
                action = this.connectionRetryPolicy.shouldRetry(ioe, curRetries, 0, true);
            }
            catch (final Exception e) {
                throw (e instanceof IOException) ? e : new IOException(e);
            }
            if (action.action == RetryPolicy.RetryAction.RetryDecision.FAIL) {
                if (action.reason != null) {
                    Client.LOG.warn("Failed to connect to server: " + this.server + ": " + action.reason, ioe);
                }
                throw ioe;
            }
            if (Thread.currentThread().isInterrupted()) {
                Client.LOG.warn("Interrupted while trying for connection");
                throw ioe;
            }
            try {
                Thread.sleep(action.delayMillis);
            }
            catch (final InterruptedException e2) {
                throw (IOException)new InterruptedIOException("Interrupted: action=" + action + ", retry policy=" + this.connectionRetryPolicy).initCause(e2);
            }
            Client.LOG.info("Retrying connect to server: " + this.server + ". Already tried " + curRetries + " time(s); retry policy is " + this.connectionRetryPolicy);
        }
        
        private void writeConnectionHeader(final OutputStream outStream) throws IOException {
            final DataOutputStream out = new DataOutputStream(new BufferedOutputStream(outStream));
            out.write(RpcConstants.HEADER.array());
            out.write(9);
            out.write(this.serviceClass);
            out.write(this.authProtocol.callId);
            out.flush();
        }
        
        private void writeConnectionContext(final ConnectionId remoteId, final SaslRpcServer.AuthMethod authMethod) throws IOException {
            final IpcConnectionContextProtos.IpcConnectionContextProto message = ProtoUtil.makeIpcConnectionContext(RPC.getProtocolName(remoteId.getProtocol()), remoteId.getTicket(), authMethod);
            final RpcHeaderProtos.RpcRequestHeaderProto connectionContextHeader = ProtoUtil.makeRpcRequestHeader(RPC.RpcKind.RPC_PROTOCOL_BUFFER, RpcHeaderProtos.RpcRequestHeaderProto.OperationProto.RPC_FINAL_PACKET, -3, -1, Client.this.clientId);
            final ProtobufRpcEngine.RpcRequestMessageWrapper request = new ProtobufRpcEngine.RpcRequestMessageWrapper(connectionContextHeader, message);
            this.out.writeInt(request.getLength());
            request.write(this.out);
        }
        
        private synchronized boolean waitForWork() {
            if (this.calls.isEmpty() && !this.shouldCloseConnection.get() && Client.this.running.get()) {
                final long timeout = this.maxIdleTime - (Time.now() - this.lastActivity.get());
                if (timeout > 0L) {
                    try {
                        this.wait(timeout);
                    }
                    catch (final InterruptedException ex) {}
                }
            }
            if (!this.calls.isEmpty() && !this.shouldCloseConnection.get() && Client.this.running.get()) {
                return true;
            }
            if (this.shouldCloseConnection.get()) {
                return false;
            }
            if (this.calls.isEmpty()) {
                this.markClosed(null);
                return false;
            }
            this.markClosed((IOException)new IOException().initCause(new InterruptedException()));
            return false;
        }
        
        public InetSocketAddress getRemoteAddress() {
            return this.server;
        }
        
        private synchronized void sendPing() throws IOException {
            final long curTime = Time.now();
            if (curTime - this.lastActivity.get() >= this.pingInterval) {
                this.lastActivity.set(curTime);
                synchronized (this.out) {
                    this.out.writeInt(this.pingRequest.size());
                    this.pingRequest.writeTo(this.out);
                    this.out.flush();
                }
            }
        }
        
        @Override
        public void run() {
            if (Client.LOG.isDebugEnabled()) {
                Client.LOG.debug(this.getName() + ": starting, having connections " + Client.this.connections.size());
            }
            try {
                while (this.waitForWork()) {
                    this.receiveRpcResponse();
                }
            }
            catch (final Throwable t) {
                Client.LOG.warn("Unexpected error reading responses on connection " + this, t);
                this.markClosed(new IOException("Error reading responses", t));
            }
            this.close();
            if (Client.LOG.isDebugEnabled()) {
                Client.LOG.debug(this.getName() + ": stopped, remaining connections " + Client.this.connections.size());
            }
        }
        
        public void sendRpcRequest(final Call call) throws InterruptedException, IOException {
            if (this.shouldCloseConnection.get()) {
                return;
            }
            final DataOutputBuffer d = new DataOutputBuffer();
            final RpcHeaderProtos.RpcRequestHeaderProto header = ProtoUtil.makeRpcRequestHeader(call.rpcKind, RpcHeaderProtos.RpcRequestHeaderProto.OperationProto.RPC_FINAL_PACKET, call.id, call.retry, Client.this.clientId);
            header.writeDelimitedTo(d);
            call.rpcRequest.write(d);
            synchronized (this.sendRpcRequestLock) {
                final Future<?> senderFuture = Client.this.sendParamsExecutor.submit(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            synchronized (Connection.this.out) {
                                if (Connection.this.shouldCloseConnection.get()) {
                                    return;
                                }
                                if (Client.LOG.isDebugEnabled()) {
                                    Client.LOG.debug(Connection.this.getName() + " sending #" + call.id);
                                }
                                final byte[] data = d.getData();
                                final int totalLength = d.getLength();
                                Connection.this.out.writeInt(totalLength);
                                Connection.this.out.write(data, 0, totalLength);
                                Connection.this.out.flush();
                            }
                        }
                        catch (final IOException e) {
                            Connection.this.markClosed(e);
                        }
                        finally {
                            IOUtils.closeStream(d);
                        }
                    }
                });
                try {
                    senderFuture.get();
                }
                catch (final ExecutionException e) {
                    final Throwable cause = e.getCause();
                    if (cause instanceof RuntimeException) {
                        throw (RuntimeException)cause;
                    }
                    throw new RuntimeException("unexpected checked exception", cause);
                }
            }
        }
        
        private void receiveRpcResponse() {
            if (this.shouldCloseConnection.get()) {
                return;
            }
            this.touch();
            try {
                final int totalLen = this.in.readInt();
                final RpcHeaderProtos.RpcResponseHeaderProto header = RpcHeaderProtos.RpcResponseHeaderProto.parseDelimitedFrom(this.in);
                Client.this.checkResponse(header);
                int headerLen = header.getSerializedSize();
                headerLen += CodedOutputStream.computeRawVarint32Size(headerLen);
                final int callId = header.getCallId();
                if (Client.LOG.isDebugEnabled()) {
                    Client.LOG.debug(this.getName() + " got value #" + callId);
                }
                final Call call = this.calls.get(callId);
                final RpcHeaderProtos.RpcResponseHeaderProto.RpcStatusProto status = header.getStatus();
                if (status == RpcHeaderProtos.RpcResponseHeaderProto.RpcStatusProto.SUCCESS) {
                    final Writable value = ReflectionUtils.newInstance(Client.this.valueClass, Client.this.conf);
                    value.readFields(this.in);
                    this.calls.remove(callId);
                    call.setRpcResponse(value);
                    if (call.getRpcResponse() instanceof ProtobufRpcEngine.RpcWrapper) {
                        final ProtobufRpcEngine.RpcWrapper resWrapper = (ProtobufRpcEngine.RpcWrapper)call.getRpcResponse();
                        if (totalLen != headerLen + resWrapper.getLength()) {
                            throw new RpcClientException("RPC response length mismatch on rpc success");
                        }
                    }
                }
                else {
                    if (totalLen != headerLen) {
                        throw new RpcClientException("RPC response length mismatch on rpc error");
                    }
                    final String exceptionClassName = header.hasExceptionClassName() ? header.getExceptionClassName() : "ServerDidNotSetExceptionClassName";
                    final String errorMsg = header.hasErrorMsg() ? header.getErrorMsg() : "ServerDidNotSetErrorMsg";
                    final RpcHeaderProtos.RpcResponseHeaderProto.RpcErrorCodeProto erCode = header.hasErrorDetail() ? header.getErrorDetail() : null;
                    if (erCode == null) {
                        Client.LOG.warn("Detailed error code not set by server on rpc error");
                    }
                    final RemoteException re = (erCode == null) ? new RemoteException(exceptionClassName, errorMsg) : new RemoteException(exceptionClassName, errorMsg, erCode);
                    if (status == RpcHeaderProtos.RpcResponseHeaderProto.RpcStatusProto.ERROR) {
                        this.calls.remove(callId);
                        call.setException(re);
                    }
                    else if (status == RpcHeaderProtos.RpcResponseHeaderProto.RpcStatusProto.FATAL) {
                        this.markClosed(re);
                    }
                }
            }
            catch (final IOException e) {
                this.markClosed(e);
            }
        }
        
        private synchronized void markClosed(final IOException e) {
            if (this.shouldCloseConnection.compareAndSet(false, true)) {
                this.closeException = e;
                this.notifyAll();
            }
        }
        
        private synchronized void close() {
            if (!this.shouldCloseConnection.get()) {
                Client.LOG.error("The connection is not in the closed state");
                return;
            }
            synchronized (Client.this.connections) {
                if (Client.this.connections.get(this.remoteId) == this) {
                    Client.this.connections.remove(this.remoteId);
                }
            }
            IOUtils.closeStream(this.out);
            IOUtils.closeStream(this.in);
            this.disposeSasl();
            if (this.closeException == null) {
                if (!this.calls.isEmpty()) {
                    Client.LOG.warn("A connection is closed for no cause and calls are not empty");
                    this.closeException = new IOException("Unexpected closed connection");
                    this.cleanupCalls();
                }
            }
            else {
                if (Client.LOG.isDebugEnabled()) {
                    Client.LOG.debug("closing ipc connection to " + this.server + ": " + this.closeException.getMessage(), this.closeException);
                }
                this.cleanupCalls();
            }
            this.closeConnection();
            if (Client.LOG.isDebugEnabled()) {
                Client.LOG.debug(this.getName() + ": closed");
            }
        }
        
        private void cleanupCalls() {
            final Iterator<Map.Entry<Integer, Call>> itor = this.calls.entrySet().iterator();
            while (itor.hasNext()) {
                final Call c = (Call)itor.next().getValue();
                itor.remove();
                c.setException(this.closeException);
            }
        }
        
        private class PingInputStream extends FilterInputStream
        {
            protected PingInputStream(final InputStream in) {
                super(in);
            }
            
            private void handleTimeout(final SocketTimeoutException e) throws IOException {
                if (Connection.this.shouldCloseConnection.get() || !Client.this.running.get() || Connection.this.rpcTimeout > 0) {
                    throw e;
                }
                Connection.this.sendPing();
            }
            
            @Override
            public int read() throws IOException {
                try {
                    return super.read();
                }
                catch (final SocketTimeoutException e) {
                    this.handleTimeout(e);
                    return super.read();
                }
            }
            
            @Override
            public int read(final byte[] buf, final int off, final int len) throws IOException {
                try {
                    return super.read(buf, off, len);
                }
                catch (final SocketTimeoutException e) {
                    this.handleTimeout(e);
                    return super.read(buf, off, len);
                }
            }
        }
    }
    
    @InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
    @InterfaceStability.Evolving
    public static class ConnectionId
    {
        InetSocketAddress address;
        UserGroupInformation ticket;
        final Class<?> protocol;
        private static final int PRIME = 16777619;
        private final int rpcTimeout;
        private final int maxIdleTime;
        private final RetryPolicy connectionRetryPolicy;
        private final int maxRetriesOnSasl;
        private final int maxRetriesOnSocketTimeouts;
        private final boolean tcpNoDelay;
        private final boolean doPing;
        private final int pingInterval;
        private String saslQop;
        private final Configuration conf;
        
        ConnectionId(final InetSocketAddress address, final Class<?> protocol, final UserGroupInformation ticket, final int rpcTimeout, final RetryPolicy connectionRetryPolicy, final Configuration conf) {
            this.protocol = protocol;
            this.address = address;
            this.ticket = ticket;
            this.rpcTimeout = rpcTimeout;
            this.connectionRetryPolicy = connectionRetryPolicy;
            this.maxIdleTime = conf.getInt("ipc.client.connection.maxidletime", 10000);
            this.maxRetriesOnSasl = conf.getInt("ipc.client.connect.max.retries.on.sasl", 5);
            this.maxRetriesOnSocketTimeouts = conf.getInt("ipc.client.connect.max.retries.on.timeouts", 45);
            this.tcpNoDelay = conf.getBoolean("ipc.client.tcpnodelay", true);
            this.doPing = conf.getBoolean("ipc.client.ping", true);
            this.pingInterval = (this.doPing ? Client.getPingInterval(conf) : 0);
            this.conf = conf;
        }
        
        InetSocketAddress getAddress() {
            return this.address;
        }
        
        Class<?> getProtocol() {
            return this.protocol;
        }
        
        UserGroupInformation getTicket() {
            return this.ticket;
        }
        
        private int getRpcTimeout() {
            return this.rpcTimeout;
        }
        
        int getMaxIdleTime() {
            return this.maxIdleTime;
        }
        
        public int getMaxRetriesOnSasl() {
            return this.maxRetriesOnSasl;
        }
        
        public int getMaxRetriesOnSocketTimeouts() {
            return this.maxRetriesOnSocketTimeouts;
        }
        
        boolean getTcpNoDelay() {
            return this.tcpNoDelay;
        }
        
        boolean getDoPing() {
            return this.doPing;
        }
        
        int getPingInterval() {
            return this.pingInterval;
        }
        
        @VisibleForTesting
        String getSaslQop() {
            return this.saslQop;
        }
        
        static ConnectionId getConnectionId(final InetSocketAddress addr, final Class<?> protocol, final UserGroupInformation ticket, final int rpcTimeout, final Configuration conf) throws IOException {
            return getConnectionId(addr, protocol, ticket, rpcTimeout, null, conf);
        }
        
        static ConnectionId getConnectionId(final InetSocketAddress addr, final Class<?> protocol, final UserGroupInformation ticket, final int rpcTimeout, RetryPolicy connectionRetryPolicy, final Configuration conf) throws IOException {
            if (connectionRetryPolicy == null) {
                final int max = conf.getInt("ipc.client.connect.max.retries", 10);
                final int retryInterval = conf.getInt("ipc.client.connect.retry.interval", 1000);
                connectionRetryPolicy = RetryPolicies.retryUpToMaximumCountWithFixedSleep(max, retryInterval, TimeUnit.MILLISECONDS);
            }
            return new ConnectionId(addr, protocol, ticket, rpcTimeout, connectionRetryPolicy, conf);
        }
        
        static boolean isEqual(final Object a, final Object b) {
            return (a == null) ? (b == null) : a.equals(b);
        }
        
        @Override
        public boolean equals(final Object obj) {
            if (obj == this) {
                return true;
            }
            if (obj instanceof ConnectionId) {
                final ConnectionId that = (ConnectionId)obj;
                return isEqual(this.address, that.address) && this.doPing == that.doPing && this.maxIdleTime == that.maxIdleTime && isEqual(this.connectionRetryPolicy, that.connectionRetryPolicy) && this.pingInterval == that.pingInterval && isEqual(this.protocol, that.protocol) && this.rpcTimeout == that.rpcTimeout && this.tcpNoDelay == that.tcpNoDelay && isEqual(this.ticket, that.ticket);
            }
            return false;
        }
        
        @Override
        public int hashCode() {
            int result = this.connectionRetryPolicy.hashCode();
            result = 16777619 * result + ((this.address == null) ? 0 : this.address.hashCode());
            result = 16777619 * result + (this.doPing ? 1231 : 1237);
            result = 16777619 * result + this.maxIdleTime;
            result = 16777619 * result + this.pingInterval;
            result = 16777619 * result + ((this.protocol == null) ? 0 : this.protocol.hashCode());
            result = 16777619 * result + this.rpcTimeout;
            result = 16777619 * result + (this.tcpNoDelay ? 1231 : 1237);
            result = 16777619 * result + ((this.ticket == null) ? 0 : this.ticket.hashCode());
            return result;
        }
        
        @Override
        public String toString() {
            return this.address.toString();
        }
    }
}
