// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.crypto.key;

import java.io.IOException;
import org.apache.hadoop.security.token.Token;
import org.apache.hadoop.security.Credentials;

public class KeyProviderDelegationTokenExtension extends KeyProviderExtension<DelegationTokenExtension>
{
    private static DelegationTokenExtension DEFAULT_EXTENSION;
    
    private KeyProviderDelegationTokenExtension(final KeyProvider keyProvider, final DelegationTokenExtension extensions) {
        super(keyProvider, extensions);
    }
    
    public Token<?>[] addDelegationTokens(final String renewer, final Credentials credentials) throws IOException {
        return this.getExtension().addDelegationTokens(renewer, credentials);
    }
    
    public static KeyProviderDelegationTokenExtension createKeyProviderDelegationTokenExtension(final KeyProvider keyProvider) {
        final DelegationTokenExtension delTokExtension = (keyProvider instanceof DelegationTokenExtension) ? keyProvider : KeyProviderDelegationTokenExtension.DEFAULT_EXTENSION;
        return new KeyProviderDelegationTokenExtension(keyProvider, delTokExtension);
    }
    
    static {
        KeyProviderDelegationTokenExtension.DEFAULT_EXTENSION = new DefaultDelegationTokenExtension();
    }
    
    private static class DefaultDelegationTokenExtension implements DelegationTokenExtension
    {
        @Override
        public Token<?>[] addDelegationTokens(final String renewer, final Credentials credentials) {
            return null;
        }
    }
    
    public interface DelegationTokenExtension extends Extension
    {
        Token<?>[] addDelegationTokens(final String p0, final Credentials p1) throws IOException;
    }
}
