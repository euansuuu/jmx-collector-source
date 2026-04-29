// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.jmx.httpjmx;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.io.Reader;
import org.yaml.snakeyaml.Yaml;
import java.util.Map;
import java.io.FileReader;
import java.io.File;

public class ConfigLoad
{
    private final File configFile;
    private static Config config;
    
    public ConfigLoad(final File configFile) {
        this.configFile = configFile;
        ConfigLoad.config = this.load();
        ConfigLoad.config.lastUpdate = this.configFile.lastModified();
    }
    
    public synchronized Config getLatestConfig() {
        if (this.configFile != null) {
            final long lastModified = this.configFile.lastModified();
            if (lastModified > ConfigLoad.config.lastUpdate) {
                ConfigLoad.config = this.load();
                ConfigLoad.config.lastUpdate = lastModified;
            }
        }
        return ConfigLoad.config;
    }
    
    public Config load() {
        final Config cfg = new Config();
        try {
            final FileReader fileReader = new FileReader(this.configFile);
            final Map<String, Object> yamlConfig = new Yaml().load(fileReader);
            if (yamlConfig.containsKey("httpUrl")) {
                final List<String> serviceList = yamlConfig.get("httpUrl");
                for (final String item : serviceList) {
                    final int split = item.indexOf(124);
                    cfg.serviceUrl.put(item.substring(0, split), item.substring(split + 1));
                }
            }
            if (yamlConfig.containsKey("blacklistObjectNames")) {
                cfg.blacklistObjectNames = yamlConfig.get("blacklistObjectNames");
            }
            if (yamlConfig.containsKey("wightlistObjectNames")) {
                cfg.wightlistObjectNames = yamlConfig.get("wightlistObjectNames");
            }
            if (yamlConfig.containsKey("httpTimeout")) {
                cfg.httpTimeout = Integer.parseInt(yamlConfig.get("httpTimeout").toString());
            }
            if (yamlConfig.containsKey("valueReplace")) {
                final List<String> valueReplaceList = yamlConfig.get("valueReplace");
                for (final String item : valueReplaceList) {
                    final int split = item.indexOf(58);
                    cfg.valueReplace.put(item.substring(0, split), item.substring(split + 1));
                }
            }
            if (yamlConfig.containsKey("krbSwitch")) {
                final int flag = Integer.parseInt(yamlConfig.get("krbSwitch").toString());
                if (1 == flag) {
                    cfg.krbSwitch = true;
                }
            }
            if (yamlConfig.containsKey("krbPrincipal")) {
                cfg.krbPrincipal = yamlConfig.get("krbPrincipal").toString();
            }
            if (yamlConfig.containsKey("krbKeyTab")) {
                cfg.krbKeyTab = yamlConfig.get("krbKeyTab").toString();
            }
            if (yamlConfig.containsKey("krbUseTicketCache")) {
                cfg.krbUseTicketCache = yamlConfig.get("krbUseTicketCache").toString();
            }
            if (yamlConfig.containsKey("krbRenewTGT")) {
                cfg.krbRenewTGT = yamlConfig.get("krbRenewTGT").toString();
            }
            if (yamlConfig.containsKey("krbRefreshKrb5Config")) {
                cfg.krbRefreshKrb5Config = yamlConfig.get("krbRefreshKrb5Config").toString();
            }
            if (yamlConfig.containsKey("krbStoreKey")) {
                cfg.krbStoreKey = yamlConfig.get("krbStoreKey").toString();
            }
            if (yamlConfig.containsKey("krbIsInitiator")) {
                cfg.krbIsInitiator = yamlConfig.get("krbIsInitiator").toString();
            }
            if (yamlConfig.containsKey("krbDebug")) {
                cfg.krbDebug = yamlConfig.get("krbDebug").toString();
            }
            if (yamlConfig.containsKey("debug")) {
                final int debug = Integer.parseInt(yamlConfig.get("debug").toString());
                cfg.debug = (1 == debug);
            }
        }
        catch (final FileNotFoundException e) {
            e.printStackTrace();
        }
        return cfg;
    }
    
    public static class Config
    {
        int httpTimeout;
        Map<String, String> serviceUrl;
        long lastUpdate;
        List<String> blacklistObjectNames;
        List<String> wightlistObjectNames;
        Map<String, String> valueReplace;
        boolean krbSwitch;
        String krbPrincipal;
        String krbKeyTab;
        String krbUseTicketCache;
        String krbRenewTGT;
        String krbRefreshKrb5Config;
        String krbStoreKey;
        String krbIsInitiator;
        String krbDebug;
        boolean debug;
        
        public Config() {
            this.httpTimeout = 5;
            this.serviceUrl = new HashMap<String, String>();
            this.lastUpdate = 0L;
            this.blacklistObjectNames = new ArrayList<String>();
            this.wightlistObjectNames = new ArrayList<String>();
            this.valueReplace = new HashMap<String, String>();
            this.krbSwitch = false;
            this.krbPrincipal = "";
            this.krbKeyTab = "";
            this.krbUseTicketCache = "";
            this.krbRenewTGT = "";
            this.krbRefreshKrb5Config = "";
            this.krbStoreKey = "";
            this.krbIsInitiator = "";
            this.krbDebug = "";
            this.debug = false;
        }
    }
}
