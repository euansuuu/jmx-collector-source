// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.ipc;

import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
public interface IdentityProvider
{
    String makeIdentity(final Schedulable p0);
}
