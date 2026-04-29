// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs.viewfs;

import java.net.URI;
import org.apache.hadoop.conf.Configuration;

public class ConfigUtil
{
    public static String getConfigViewFsPrefix(final String mountTableName) {
        return "fs.viewfs.mounttable." + mountTableName;
    }
    
    public static String getConfigViewFsPrefix() {
        return getConfigViewFsPrefix("fs.viewfs.mounttable.default");
    }
    
    public static void addLink(final Configuration conf, final String mountTableName, final String src, final URI target) {
        conf.set(getConfigViewFsPrefix(mountTableName) + "." + "link" + "." + src, target.toString());
    }
    
    public static void addLink(final Configuration conf, final String src, final URI target) {
        addLink(conf, "default", src, target);
    }
    
    public static void setHomeDirConf(final Configuration conf, final String homedir) {
        setHomeDirConf(conf, "default", homedir);
    }
    
    public static void setHomeDirConf(final Configuration conf, final String mountTableName, final String homedir) {
        if (!homedir.startsWith("/")) {
            throw new IllegalArgumentException("Home dir should start with /:" + homedir);
        }
        conf.set(getConfigViewFsPrefix(mountTableName) + "." + "homedir", homedir);
    }
    
    public static String getHomeDirValue(final Configuration conf) {
        return getHomeDirValue(conf, "default");
    }
    
    public static String getHomeDirValue(final Configuration conf, final String mountTableName) {
        return conf.get(getConfigViewFsPrefix(mountTableName) + "." + "homedir");
    }
}
