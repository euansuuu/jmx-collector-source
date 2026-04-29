// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.collect;

import javax.annotation.Nullable;
import com.google.common.annotations.GwtCompatible;

@GwtCompatible
interface BstAggregate<N extends BstNode<?, N>>
{
    long treeValue(@Nullable final N p0);
    
    int entryValue(final N p0);
}
