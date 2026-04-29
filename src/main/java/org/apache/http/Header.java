// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.http;

public interface Header extends NameValuePair
{
    HeaderElement[] getElements() throws ParseException;
}
