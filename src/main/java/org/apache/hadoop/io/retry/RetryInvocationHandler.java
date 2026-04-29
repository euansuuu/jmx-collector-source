// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.io.retry;

import org.apache.commons.logging.LogFactory;
import org.apache.hadoop.ipc.RPC;
import java.io.IOException;
import com.google.common.annotations.VisibleForTesting;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import org.apache.hadoop.ipc.ProtocolTranslator;
import java.lang.reflect.InvocationTargetException;
import java.lang.annotation.Annotation;
import org.apache.hadoop.ipc.Client;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceAudience;
import org.apache.hadoop.ipc.RpcInvocationHandler;

@InterfaceAudience.Private
public class RetryInvocationHandler<T> implements RpcInvocationHandler
{
    public static final Log LOG;
    private final FailoverProxyProvider<T> proxyProvider;
    private long proxyProviderFailoverCount;
    private volatile boolean hasMadeASuccessfulCall;
    private final RetryPolicy defaultPolicy;
    private final Map<String, RetryPolicy> methodNameToPolicyMap;
    private FailoverProxyProvider.ProxyInfo<T> currentProxy;
    
    protected RetryInvocationHandler(final FailoverProxyProvider<T> proxyProvider, final RetryPolicy retryPolicy) {
        this(proxyProvider, retryPolicy, Collections.emptyMap());
    }
    
    protected RetryInvocationHandler(final FailoverProxyProvider<T> proxyProvider, final RetryPolicy defaultPolicy, final Map<String, RetryPolicy> methodNameToPolicyMap) {
        this.proxyProviderFailoverCount = 0L;
        this.hasMadeASuccessfulCall = false;
        this.proxyProvider = proxyProvider;
        this.defaultPolicy = defaultPolicy;
        this.methodNameToPolicyMap = methodNameToPolicyMap;
        this.currentProxy = proxyProvider.getProxy();
    }
    
    @Override
    public Object invoke(final Object proxy, final Method method, final Object[] args) throws Throwable {
        RetryPolicy policy = this.methodNameToPolicyMap.get(method.getName());
        if (policy == null) {
            policy = this.defaultPolicy;
        }
        int invocationFailoverCount = 0;
        final boolean isRpc = isRpcInvocation(this.currentProxy.proxy);
        final int callId = isRpc ? Client.nextCallId() : -2;
        int retries = 0;
        while (true) {
            final long invocationAttemptFailoverCount;
            synchronized (this.proxyProvider) {
                invocationAttemptFailoverCount = this.proxyProviderFailoverCount;
            }
            if (isRpc) {
                Client.setCallIdAndRetryCount(callId, retries);
            }
            try {
                final Object ret = this.invokeMethod(method, args);
                this.hasMadeASuccessfulCall = true;
                return ret;
            }
            catch (final Exception e) {
                if (Thread.currentThread().isInterrupted()) {
                    throw e;
                }
                boolean isIdempotentOrAtMostOnce = this.proxyProvider.getInterface().getMethod(method.getName(), method.getParameterTypes()).isAnnotationPresent(Idempotent.class);
                if (!isIdempotentOrAtMostOnce) {
                    isIdempotentOrAtMostOnce = this.proxyProvider.getInterface().getMethod(method.getName(), method.getParameterTypes()).isAnnotationPresent(AtMostOnce.class);
                }
                final RetryPolicy.RetryAction action = policy.shouldRetry(e, retries++, invocationFailoverCount, isIdempotentOrAtMostOnce);
                if (action.action == RetryPolicy.RetryAction.RetryDecision.FAIL) {
                    if (action.reason != null) {
                        RetryInvocationHandler.LOG.warn("Exception while invoking " + this.currentProxy.proxy.getClass() + "." + method.getName() + " over " + this.currentProxy.proxyInfo + ". Not retrying because " + action.reason, e);
                    }
                    throw e;
                }
                boolean worthLogging = invocationFailoverCount != 0 || this.hasMadeASuccessfulCall;
                worthLogging |= RetryInvocationHandler.LOG.isDebugEnabled();
                if (action.action == RetryPolicy.RetryAction.RetryDecision.FAILOVER_AND_RETRY && worthLogging) {
                    String msg = "Exception while invoking " + method.getName() + " of class " + this.currentProxy.proxy.getClass().getSimpleName() + " over " + this.currentProxy.proxyInfo;
                    if (invocationFailoverCount > 0) {
                        msg = msg + " after " + invocationFailoverCount + " fail over attempts";
                    }
                    msg = msg + ". Trying to fail over " + formatSleepMessage(action.delayMillis);
                    RetryInvocationHandler.LOG.info(msg, e);
                }
                else if (RetryInvocationHandler.LOG.isDebugEnabled()) {
                    RetryInvocationHandler.LOG.debug("Exception while invoking " + method.getName() + " of class " + this.currentProxy.proxy.getClass().getSimpleName() + " over " + this.currentProxy.proxyInfo + ". Retrying " + formatSleepMessage(action.delayMillis), e);
                }
                if (action.delayMillis > 0L) {
                    Thread.sleep(action.delayMillis);
                }
                if (action.action != RetryPolicy.RetryAction.RetryDecision.FAILOVER_AND_RETRY) {
                    continue;
                }
                synchronized (this.proxyProvider) {
                    if (invocationAttemptFailoverCount == this.proxyProviderFailoverCount) {
                        this.proxyProvider.performFailover(this.currentProxy.proxy);
                        ++this.proxyProviderFailoverCount;
                    }
                    else {
                        RetryInvocationHandler.LOG.warn("A failover has occurred since the start of this method invocation attempt.");
                    }
                    this.currentProxy = this.proxyProvider.getProxy();
                }
                ++invocationFailoverCount;
            }
        }
    }
    
    private static String formatSleepMessage(final long millis) {
        if (millis > 0L) {
            return "after sleeping for " + millis + "ms.";
        }
        return "immediately.";
    }
    
    protected Object invokeMethod(final Method method, final Object[] args) throws Throwable {
        try {
            if (!method.isAccessible()) {
                method.setAccessible(true);
            }
            return method.invoke(this.currentProxy.proxy, args);
        }
        catch (final InvocationTargetException e) {
            throw e.getCause();
        }
    }
    
    @VisibleForTesting
    static boolean isRpcInvocation(Object proxy) {
        if (proxy instanceof ProtocolTranslator) {
            proxy = ((ProtocolTranslator)proxy).getUnderlyingProxyObject();
        }
        if (!Proxy.isProxyClass(proxy.getClass())) {
            return false;
        }
        final InvocationHandler ih = Proxy.getInvocationHandler(proxy);
        return ih instanceof RpcInvocationHandler;
    }
    
    @Override
    public void close() throws IOException {
        this.proxyProvider.close();
    }
    
    @Override
    public Client.ConnectionId getConnectionId() {
        return RPC.getConnectionIdForProxy(this.currentProxy.proxy);
    }
    
    static {
        LOG = LogFactory.getLog(RetryInvocationHandler.class);
    }
}
