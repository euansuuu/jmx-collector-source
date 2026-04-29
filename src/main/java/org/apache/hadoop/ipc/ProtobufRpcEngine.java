// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.ipc;

import com.google.protobuf.Descriptors;
import com.google.protobuf.RpcController;
import com.google.protobuf.BlockingService;
import org.apache.hadoop.ipc.protobuf.RpcHeaderProtos;
import com.google.protobuf.CodedOutputStream;
import org.apache.hadoop.util.ProtoUtil;
import java.io.DataInput;
import java.io.OutputStream;
import org.apache.hadoop.io.DataOutputOutputStream;
import java.io.DataOutput;
import com.google.protobuf.GeneratedMessage;
import org.apache.htrace.TraceScope;
import com.google.protobuf.MessageOrBuilder;
import com.google.protobuf.TextFormat;
import org.apache.htrace.Trace;
import com.google.protobuf.ServiceException;
import org.apache.hadoop.util.Time;
import org.apache.hadoop.ipc.protobuf.ProtobufRpcEngineProtos;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;
import com.google.protobuf.Message;
import java.util.Map;
import org.apache.commons.logging.LogFactory;
import org.apache.hadoop.security.token.TokenIdentifier;
import org.apache.hadoop.security.token.SecretManager;
import com.google.common.annotations.VisibleForTesting;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.io.Writable;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicBoolean;
import java.io.IOException;
import org.apache.hadoop.io.retry.RetryPolicy;
import javax.net.SocketFactory;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.security.UserGroupInformation;
import java.net.InetSocketAddress;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;

@InterfaceStability.Evolving
public class ProtobufRpcEngine implements RpcEngine
{
    public static final Log LOG;
    private static final ClientCache CLIENTS;
    
    public <T> ProtocolProxy<T> getProxy(final Class<T> protocol, final long clientVersion, final InetSocketAddress addr, final UserGroupInformation ticket, final Configuration conf, final SocketFactory factory, final int rpcTimeout) throws IOException {
        return this.getProxy(protocol, clientVersion, addr, ticket, conf, factory, rpcTimeout, null);
    }
    
    @Override
    public <T> ProtocolProxy<T> getProxy(final Class<T> protocol, final long clientVersion, final InetSocketAddress addr, final UserGroupInformation ticket, final Configuration conf, final SocketFactory factory, final int rpcTimeout, final RetryPolicy connectionRetryPolicy) throws IOException {
        return this.getProxy(protocol, clientVersion, addr, ticket, conf, factory, rpcTimeout, connectionRetryPolicy, null);
    }
    
    @Override
    public <T> ProtocolProxy<T> getProxy(final Class<T> protocol, final long clientVersion, final InetSocketAddress addr, final UserGroupInformation ticket, final Configuration conf, final SocketFactory factory, final int rpcTimeout, final RetryPolicy connectionRetryPolicy, final AtomicBoolean fallbackToSimpleAuth) throws IOException {
        final Invoker invoker = new Invoker((Class)protocol, addr, ticket, conf, factory, rpcTimeout, connectionRetryPolicy, fallbackToSimpleAuth);
        return new ProtocolProxy<T>(protocol, (T)Proxy.newProxyInstance(protocol.getClassLoader(), new Class[] { protocol }, invoker), false);
    }
    
    @Override
    public ProtocolProxy<ProtocolMetaInfoPB> getProtocolMetaInfoProxy(final Client.ConnectionId connId, final Configuration conf, final SocketFactory factory) throws IOException {
        final Class<ProtocolMetaInfoPB> protocol = ProtocolMetaInfoPB.class;
        return new ProtocolProxy<ProtocolMetaInfoPB>(protocol, (ProtocolMetaInfoPB)Proxy.newProxyInstance(protocol.getClassLoader(), new Class[] { protocol }, new Invoker((Class)protocol, connId, conf, factory)), false);
    }
    
    @InterfaceAudience.Private
    @InterfaceStability.Unstable
    @VisibleForTesting
    static Client getClient(final Configuration conf) {
        return ProtobufRpcEngine.CLIENTS.getClient(conf, SocketFactory.getDefault(), RpcResponseWrapper.class);
    }
    
    @Override
    public RPC.Server getServer(final Class<?> protocol, final Object protocolImpl, final String bindAddress, final int port, final int numHandlers, final int numReaders, final int queueSizePerHandler, final boolean verbose, final Configuration conf, final SecretManager<? extends TokenIdentifier> secretManager, final String portRangeConfig) throws IOException {
        return new Server(protocol, protocolImpl, conf, bindAddress, port, numHandlers, numReaders, queueSizePerHandler, verbose, secretManager, portRangeConfig);
    }
    
    static {
        LOG = LogFactory.getLog(ProtobufRpcEngine.class);
        org.apache.hadoop.ipc.Server.registerProtocolEngine(RPC.RpcKind.RPC_PROTOCOL_BUFFER, RpcRequestWrapper.class, new Server.ProtoBufRpcInvoker());
        CLIENTS = new ClientCache();
    }
    
    private static class Invoker implements RpcInvocationHandler
    {
        private final Map<String, Message> returnTypes;
        private boolean isClosed;
        private final Client.ConnectionId remoteId;
        private final Client client;
        private final long clientProtocolVersion;
        private final String protocolName;
        private AtomicBoolean fallbackToSimpleAuth;
        
        private Invoker(final Class<?> protocol, final InetSocketAddress addr, final UserGroupInformation ticket, final Configuration conf, final SocketFactory factory, final int rpcTimeout, final RetryPolicy connectionRetryPolicy, final AtomicBoolean fallbackToSimpleAuth) throws IOException {
            this(protocol, Client.ConnectionId.getConnectionId(addr, protocol, ticket, rpcTimeout, connectionRetryPolicy, conf), conf, factory);
            this.fallbackToSimpleAuth = fallbackToSimpleAuth;
        }
        
        private Invoker(final Class<?> protocol, final Client.ConnectionId connId, final Configuration conf, final SocketFactory factory) {
            this.returnTypes = new ConcurrentHashMap<String, Message>();
            this.isClosed = false;
            this.remoteId = connId;
            this.client = ProtobufRpcEngine.CLIENTS.getClient(conf, factory, RpcResponseWrapper.class);
            this.protocolName = RPC.getProtocolName(protocol);
            this.clientProtocolVersion = RPC.getProtocolVersion(protocol);
        }
        
        private ProtobufRpcEngineProtos.RequestHeaderProto constructRpcRequestHeader(final Method method) {
            final ProtobufRpcEngineProtos.RequestHeaderProto.Builder builder = ProtobufRpcEngineProtos.RequestHeaderProto.newBuilder();
            builder.setMethodName(method.getName());
            builder.setDeclaringClassProtocolName(this.protocolName);
            builder.setClientProtocolVersion(this.clientProtocolVersion);
            return builder.build();
        }
        
        @Override
        public Object invoke(final Object proxy, final Method method, final Object[] args) throws ServiceException {
            long startTime = 0L;
            if (ProtobufRpcEngine.LOG.isDebugEnabled()) {
                startTime = Time.now();
            }
            if (args.length != 2) {
                throw new ServiceException("Too many parameters for request. Method: [" + method.getName() + "]" + ", Expected: 2, Actual: " + args.length);
            }
            if (args[1] == null) {
                throw new ServiceException("null param while calling Method: [" + method.getName() + "]");
            }
            TraceScope traceScope = null;
            if (Trace.isTracing()) {
                traceScope = Trace.startSpan(RpcClientUtil.methodToTraceString(method));
            }
            final ProtobufRpcEngineProtos.RequestHeaderProto rpcRequestHeader = this.constructRpcRequestHeader(method);
            if (ProtobufRpcEngine.LOG.isTraceEnabled()) {
                ProtobufRpcEngine.LOG.trace(Thread.currentThread().getId() + ": Call -> " + this.remoteId + ": " + method.getName() + " {" + TextFormat.shortDebugString((MessageOrBuilder)args[1]) + "}");
            }
            final Message theRequest = (Message)args[1];
            RpcResponseWrapper val;
            try {
                val = (RpcResponseWrapper)this.client.call(RPC.RpcKind.RPC_PROTOCOL_BUFFER, new RpcRequestWrapper(rpcRequestHeader, theRequest), this.remoteId, this.fallbackToSimpleAuth);
            }
            catch (final Throwable e) {
                if (ProtobufRpcEngine.LOG.isTraceEnabled()) {
                    ProtobufRpcEngine.LOG.trace(Thread.currentThread().getId() + ": Exception <- " + this.remoteId + ": " + method.getName() + " {" + e + "}");
                }
                if (Trace.isTracing()) {
                    traceScope.getSpan().addTimelineAnnotation("Call got exception: " + e.getMessage());
                }
                throw new ServiceException(e);
            }
            finally {
                if (traceScope != null) {
                    traceScope.close();
                }
            }
            if (ProtobufRpcEngine.LOG.isDebugEnabled()) {
                final long callTime = Time.now() - startTime;
                ProtobufRpcEngine.LOG.debug("Call: " + method.getName() + " took " + callTime + "ms");
            }
            Message prototype = null;
            try {
                prototype = this.getReturnProtoType(method);
            }
            catch (final Exception e2) {
                throw new ServiceException(e2);
            }
            Message returnMessage;
            try {
                returnMessage = prototype.newBuilderForType().mergeFrom(val.theResponseRead).build();
                if (ProtobufRpcEngine.LOG.isTraceEnabled()) {
                    ProtobufRpcEngine.LOG.trace(Thread.currentThread().getId() + ": Response <- " + this.remoteId + ": " + method.getName() + " {" + TextFormat.shortDebugString(returnMessage) + "}");
                }
            }
            catch (final Throwable e3) {
                throw new ServiceException(e3);
            }
            return returnMessage;
        }
        
        @Override
        public void close() throws IOException {
            if (!this.isClosed) {
                this.isClosed = true;
                ProtobufRpcEngine.CLIENTS.stopClient(this.client);
            }
        }
        
        private Message getReturnProtoType(final Method method) throws Exception {
            if (this.returnTypes.containsKey(method.getName())) {
                return this.returnTypes.get(method.getName());
            }
            final Class<?> returnType = method.getReturnType();
            final Method newInstMethod = returnType.getMethod("getDefaultInstance", (Class<?>[])new Class[0]);
            newInstMethod.setAccessible(true);
            final Message prototype = (Message)newInstMethod.invoke(null, (Object[])null);
            this.returnTypes.put(method.getName(), prototype);
            return prototype;
        }
        
        @Override
        public Client.ConnectionId getConnectionId() {
            return this.remoteId;
        }
    }
    
    private abstract static class RpcMessageWithHeader<T extends GeneratedMessage> implements RpcWrapper
    {
        T requestHeader;
        Message theRequest;
        byte[] theRequestRead;
        
        public RpcMessageWithHeader() {
        }
        
        public RpcMessageWithHeader(final T requestHeader, final Message theRequest) {
            this.requestHeader = requestHeader;
            this.theRequest = theRequest;
        }
        
        @Override
        public void write(final DataOutput out) throws IOException {
            final OutputStream os = DataOutputOutputStream.constructOutputStream(out);
            this.requestHeader.writeDelimitedTo(os);
            this.theRequest.writeDelimitedTo(os);
        }
        
        @Override
        public void readFields(final DataInput in) throws IOException {
            this.requestHeader = this.parseHeaderFrom(readVarintBytes(in));
            this.theRequestRead = this.readMessageRequest(in);
        }
        
        abstract T parseHeaderFrom(final byte[] p0) throws IOException;
        
        byte[] readMessageRequest(final DataInput in) throws IOException {
            return readVarintBytes(in);
        }
        
        private static byte[] readVarintBytes(final DataInput in) throws IOException {
            final int length = ProtoUtil.readRawVarint32(in);
            final byte[] bytes = new byte[length];
            in.readFully(bytes);
            return bytes;
        }
        
        public T getMessageHeader() {
            return this.requestHeader;
        }
        
        public byte[] getMessageBytes() {
            return this.theRequestRead;
        }
        
        @Override
        public int getLength() {
            final int headerLen = this.requestHeader.getSerializedSize();
            int reqLen;
            if (this.theRequest != null) {
                reqLen = this.theRequest.getSerializedSize();
            }
            else {
                if (this.theRequestRead == null) {
                    throw new IllegalArgumentException("getLength on uninitialized RpcWrapper");
                }
                reqLen = this.theRequestRead.length;
            }
            return CodedOutputStream.computeRawVarint32Size(headerLen) + headerLen + CodedOutputStream.computeRawVarint32Size(reqLen) + reqLen;
        }
    }
    
    private static class RpcRequestWrapper extends RpcMessageWithHeader<ProtobufRpcEngineProtos.RequestHeaderProto>
    {
        public RpcRequestWrapper() {
        }
        
        public RpcRequestWrapper(final ProtobufRpcEngineProtos.RequestHeaderProto requestHeader, final Message theRequest) {
            super(requestHeader, theRequest);
        }
        
        @Override
        ProtobufRpcEngineProtos.RequestHeaderProto parseHeaderFrom(final byte[] bytes) throws IOException {
            return ProtobufRpcEngineProtos.RequestHeaderProto.parseFrom(bytes);
        }
        
        @Override
        public String toString() {
            return ((ProtobufRpcEngineProtos.RequestHeaderProto)this.requestHeader).getDeclaringClassProtocolName() + "." + ((ProtobufRpcEngineProtos.RequestHeaderProto)this.requestHeader).getMethodName();
        }
    }
    
    @InterfaceAudience.LimitedPrivate({ "RPC" })
    public static class RpcRequestMessageWrapper extends RpcMessageWithHeader<RpcHeaderProtos.RpcRequestHeaderProto>
    {
        public RpcRequestMessageWrapper() {
        }
        
        public RpcRequestMessageWrapper(final RpcHeaderProtos.RpcRequestHeaderProto requestHeader, final Message theRequest) {
            super(requestHeader, theRequest);
        }
        
        @Override
        RpcHeaderProtos.RpcRequestHeaderProto parseHeaderFrom(final byte[] bytes) throws IOException {
            return RpcHeaderProtos.RpcRequestHeaderProto.parseFrom(bytes);
        }
    }
    
    @InterfaceAudience.LimitedPrivate({ "RPC" })
    public static class RpcResponseMessageWrapper extends RpcMessageWithHeader<RpcHeaderProtos.RpcResponseHeaderProto>
    {
        public RpcResponseMessageWrapper() {
        }
        
        public RpcResponseMessageWrapper(final RpcHeaderProtos.RpcResponseHeaderProto responseHeader, final Message theRequest) {
            super(responseHeader, theRequest);
        }
        
        @Override
        byte[] readMessageRequest(final DataInput in) throws IOException {
            switch (((RpcHeaderProtos.RpcResponseHeaderProto)this.requestHeader).getStatus()) {
                case ERROR:
                case FATAL: {
                    return null;
                }
                default: {
                    return super.readMessageRequest(in);
                }
            }
        }
        
        @Override
        RpcHeaderProtos.RpcResponseHeaderProto parseHeaderFrom(final byte[] bytes) throws IOException {
            return RpcHeaderProtos.RpcResponseHeaderProto.parseFrom(bytes);
        }
    }
    
    @InterfaceAudience.LimitedPrivate({ "RPC" })
    public static class RpcResponseWrapper implements RpcWrapper
    {
        Message theResponse;
        byte[] theResponseRead;
        
        public RpcResponseWrapper() {
        }
        
        public RpcResponseWrapper(final Message message) {
            this.theResponse = message;
        }
        
        @Override
        public void write(final DataOutput out) throws IOException {
            final OutputStream os = DataOutputOutputStream.constructOutputStream(out);
            this.theResponse.writeDelimitedTo(os);
        }
        
        @Override
        public void readFields(final DataInput in) throws IOException {
            final int length = ProtoUtil.readRawVarint32(in);
            in.readFully(this.theResponseRead = new byte[length]);
        }
        
        @Override
        public int getLength() {
            int resLen;
            if (this.theResponse != null) {
                resLen = this.theResponse.getSerializedSize();
            }
            else {
                if (this.theResponseRead == null) {
                    throw new IllegalArgumentException("getLength on uninitialized RpcWrapper");
                }
                resLen = this.theResponseRead.length;
            }
            return CodedOutputStream.computeRawVarint32Size(resLen) + resLen;
        }
    }
    
    public static class Server extends RPC.Server
    {
        public Server(final Class<?> protocolClass, final Object protocolImpl, final Configuration conf, final String bindAddress, final int port, final int numHandlers, final int numReaders, final int queueSizePerHandler, final boolean verbose, final SecretManager<? extends TokenIdentifier> secretManager, final String portRangeConfig) throws IOException {
            super(bindAddress, port, null, numHandlers, numReaders, queueSizePerHandler, conf, RPC.Server.classNameBase(protocolImpl.getClass().getName()), secretManager, portRangeConfig);
            this.verbose = verbose;
            this.registerProtocolAndImpl(RPC.RpcKind.RPC_PROTOCOL_BUFFER, protocolClass, protocolImpl);
        }
        
        static class ProtoBufRpcInvoker implements RPC.RpcInvoker
        {
            private static ProtoClassProtoImpl getProtocolImpl(final RPC.Server server, final String protoName, final long clientVersion) throws RpcServerException {
                final ProtoNameVer pv = new ProtoNameVer(protoName, clientVersion);
                final ProtoClassProtoImpl impl = server.getProtocolImplMap(RPC.RpcKind.RPC_PROTOCOL_BUFFER).get(pv);
                if (impl != null) {
                    return impl;
                }
                final VerProtocolImpl highest = server.getHighestSupportedProtocol(RPC.RpcKind.RPC_PROTOCOL_BUFFER, protoName);
                if (highest == null) {
                    throw new RpcNoSuchProtocolException("Unknown protocol: " + protoName);
                }
                throw new RPC.VersionMismatch(protoName, clientVersion, highest.version);
            }
            
            @Override
            public Writable call(final RPC.Server server, final String protocol, final Writable writableRequest, final long receiveTime) throws Exception {
                final RpcRequestWrapper request = (RpcRequestWrapper)writableRequest;
                final ProtobufRpcEngineProtos.RequestHeaderProto rpcRequest = (ProtobufRpcEngineProtos.RequestHeaderProto)request.requestHeader;
                final String methodName = rpcRequest.getMethodName();
                final String protoName = rpcRequest.getDeclaringClassProtocolName();
                final long clientVersion = rpcRequest.getClientProtocolVersion();
                if (server.verbose) {
                    Server.LOG.info("Call: protocol=" + protocol + ", method=" + methodName);
                }
                final ProtoClassProtoImpl protocolImpl = getProtocolImpl(server, protoName, clientVersion);
                final BlockingService service = (BlockingService)protocolImpl.protocolImpl;
                final Descriptors.MethodDescriptor methodDescriptor = service.getDescriptorForType().findMethodByName(methodName);
                if (methodDescriptor == null) {
                    final String msg = "Unknown method " + methodName + " called on " + protocol + " protocol.";
                    Server.LOG.warn(msg);
                    throw new RpcNoSuchMethodException(msg);
                }
                final Message prototype = service.getRequestPrototype(methodDescriptor);
                final Message param = prototype.newBuilderForType().mergeFrom(request.theRequestRead).build();
                final long startTime = Time.now();
                final int qTime = (int)(startTime - receiveTime);
                Exception exception = null;
                Message result;
                try {
                    server.rpcDetailedMetrics.init(protocolImpl.protocolClass);
                    result = service.callBlockingMethod(methodDescriptor, null, param);
                }
                catch (final ServiceException e) {
                    exception = (Exception)e.getCause();
                    throw (Exception)e.getCause();
                }
                catch (final Exception e2) {
                    exception = e2;
                    throw e2;
                }
                finally {
                    final int processingTime = (int)(Time.now() - startTime);
                    if (Server.LOG.isDebugEnabled()) {
                        String msg2 = "Served: " + methodName + " queueTime= " + qTime + " procesingTime= " + processingTime;
                        if (exception != null) {
                            msg2 = msg2 + " exception= " + exception.getClass().getSimpleName();
                        }
                        Server.LOG.debug(msg2);
                    }
                    final String detailedMetricsName = (exception == null) ? methodName : exception.getClass().getSimpleName();
                    server.rpcMetrics.addRpcQueueTime(qTime);
                    server.rpcMetrics.addRpcProcessingTime(processingTime);
                    server.rpcDetailedMetrics.addProcessingTime(detailedMetricsName, processingTime);
                }
                return new RpcResponseWrapper(result);
            }
        }
    }
    
    interface RpcWrapper extends Writable
    {
        int getLength();
    }
}
