// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import org.apache.commons.logging.LogFactory;
import org.apache.hadoop.conf.Configuration;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Unstable
public class NativeCodeLoader
{
    private static final Log LOG;
    private static boolean nativeCodeLoaded;
    
    public static boolean isNativeCodeLoaded() {
        return NativeCodeLoader.nativeCodeLoaded;
    }
    
    public static native boolean buildSupportsSnappy();
    
    public static native boolean buildSupportsOpenssl();
    
    public static native String getLibraryName();
    
    public boolean getLoadNativeLibraries(final Configuration conf) {
        return conf.getBoolean("io.native.lib.available", true);
    }
    
    public void setLoadNativeLibraries(final Configuration conf, final boolean loadNativeLibraries) {
        conf.setBoolean("io.native.lib.available", loadNativeLibraries);
    }
    
    static {
        LOG = LogFactory.getLog(NativeCodeLoader.class);
        NativeCodeLoader.nativeCodeLoaded = false;
        if (NativeCodeLoader.LOG.isDebugEnabled()) {
            NativeCodeLoader.LOG.debug("Trying to load the custom-built native-hadoop library...");
        }
        try {
            System.loadLibrary("hadoop");
            NativeCodeLoader.LOG.debug("Loaded the native-hadoop library");
            NativeCodeLoader.nativeCodeLoaded = true;
        }
        catch (final Throwable t) {
            if (NativeCodeLoader.LOG.isDebugEnabled()) {
                NativeCodeLoader.LOG.debug("Failed to load native-hadoop with error: " + t);
                NativeCodeLoader.LOG.debug("java.library.path=" + System.getProperty("java.library.path"));
            }
        }
        if (!NativeCodeLoader.nativeCodeLoaded) {
            NativeCodeLoader.LOG.warn("Unable to load native-hadoop library for your platform... using builtin-java classes where applicable");
        }
    }
}
