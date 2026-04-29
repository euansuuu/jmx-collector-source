// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.io.retry;

import org.apache.commons.logging.LogFactory;
import java.io.IOException;
import org.apache.hadoop.ipc.RemoteException;
import org.apache.hadoop.ipc.RetriableException;
import com.google.protobuf.ServiceException;
import org.apache.hadoop.conf.Configuration;
import org.apache.commons.logging.Log;

public class RetryUtils
{
    public static final Log LOG;
    
    public static RetryPolicy getDefaultRetryPolicy(final Configuration conf, final String retryPolicyEnabledKey, final boolean defaultRetryPolicyEnabled, final String retryPolicySpecKey, final String defaultRetryPolicySpec, final Class<? extends Exception> remoteExceptionToRetry) {
        final RetryPolicy multipleLinearRandomRetry = getMultipleLinearRandomRetry(conf, retryPolicyEnabledKey, defaultRetryPolicyEnabled, retryPolicySpecKey, defaultRetryPolicySpec);
        if (RetryUtils.LOG.isDebugEnabled()) {
            RetryUtils.LOG.debug("multipleLinearRandomRetry = " + multipleLinearRandomRetry);
        }
        if (multipleLinearRandomRetry == null) {
            return RetryPolicies.TRY_ONCE_THEN_FAIL;
        }
        return new RetryPolicy() {
            @Override
            public RetryAction shouldRetry(Exception e, final int retries, final int failovers, final boolean isMethodIdempotent) throws Exception {
                if (e instanceof ServiceException) {
                    final Throwable cause = e.getCause();
                    if (cause != null && cause instanceof Exception) {
                        e = (Exception)cause;
                    }
                }
                RetryPolicy p;
                if (e instanceof RetriableException || RetryPolicies.getWrappedRetriableException(e) != null) {
                    p = multipleLinearRandomRetry;
                }
                else if (e instanceof RemoteException) {
                    final RemoteException re = (RemoteException)e;
                    p = (remoteExceptionToRetry.getName().equals(re.getClassName()) ? multipleLinearRandomRetry : RetryPolicies.TRY_ONCE_THEN_FAIL);
                }
                else if (e instanceof IOException || e instanceof ServiceException) {
                    p = multipleLinearRandomRetry;
                }
                else {
                    p = RetryPolicies.TRY_ONCE_THEN_FAIL;
                }
                if (RetryUtils.LOG.isDebugEnabled()) {
                    RetryUtils.LOG.debug("RETRY " + retries + ") policy=" + p.getClass().getSimpleName() + ", exception=" + e);
                }
                return p.shouldRetry(e, retries, failovers, isMethodIdempotent);
            }
            
            @Override
            public String toString() {
                return "RetryPolicy[" + multipleLinearRandomRetry + ", " + RetryPolicies.TRY_ONCE_THEN_FAIL.getClass().getSimpleName() + "]";
            }
        };
    }
    
    public static RetryPolicy getMultipleLinearRandomRetry(final Configuration conf, final String retryPolicyEnabledKey, final boolean defaultRetryPolicyEnabled, final String retryPolicySpecKey, final String defaultRetryPolicySpec) {
        final boolean enabled = conf.getBoolean(retryPolicyEnabledKey, defaultRetryPolicyEnabled);
        if (!enabled) {
            return null;
        }
        final String policy = conf.get(retryPolicySpecKey, defaultRetryPolicySpec);
        final RetryPolicy r = RetryPolicies.MultipleLinearRandomRetry.parseCommaSeparatedString(policy);
        return (r != null) ? r : RetryPolicies.MultipleLinearRandomRetry.parseCommaSeparatedString(defaultRetryPolicySpec);
    }
    
    static {
        LOG = LogFactory.getLog(RetryUtils.class);
    }
}
