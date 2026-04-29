// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.jmx;

import io.prometheus.client.SimpleCollector;
import java.util.regex.Matcher;
import java.util.LinkedList;
import java.util.LinkedHashMap;
import java.io.Writer;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Iterator;
import java.util.Collection;
import java.util.ArrayList;
import java.util.TreeMap;
import java.util.regex.Pattern;
import javax.management.ObjectName;
import java.util.List;
import java.util.HashMap;
import java.io.InputStream;
import java.io.Reader;
import java.io.FileReader;
import org.yaml.snakeyaml.Yaml;
import java.util.Map;
import javax.management.MalformedObjectNameException;
import java.io.IOException;
import java.io.File;
import java.util.logging.Logger;
import io.prometheus.client.Counter;
import io.prometheus.client.Collector;

public class JmxCollector extends Collector implements Describable
{
    private final boolean jmxUrlRequired;
    static final Counter configReloadSuccess;
    static final Counter configReloadFailure;
    private static final Logger LOGGER;
    private Config config;
    private File configFile;
    private long createTimeNanoSecs;
    private final JmxMBeanPropertyCache jmxMBeanPropertyCache;
    
    public JmxCollector(final File in) throws IOException, MalformedObjectNameException {
        this(in, false);
    }
    
    public JmxCollector(final File in, final boolean jmxUrlRequired) throws IOException, MalformedObjectNameException {
        this.createTimeNanoSecs = System.nanoTime();
        this.jmxMBeanPropertyCache = new JmxMBeanPropertyCache();
        this.configFile = in;
        this.jmxUrlRequired = jmxUrlRequired;
        this.config = this.loadConfig(new Yaml().load(new FileReader(in)));
        this.config.lastUpdate = this.configFile.lastModified();
        this.exitIfJmxUrlMissing();
    }
    
    public JmxCollector(final String yamlConfig) throws MalformedObjectNameException {
        this.createTimeNanoSecs = System.nanoTime();
        this.jmxMBeanPropertyCache = new JmxMBeanPropertyCache();
        this.config = this.loadConfig(new Yaml().load(yamlConfig));
        this.jmxUrlRequired = false;
    }
    
    public JmxCollector(final InputStream inputStream) throws MalformedObjectNameException {
        this.createTimeNanoSecs = System.nanoTime();
        this.jmxMBeanPropertyCache = new JmxMBeanPropertyCache();
        this.config = this.loadConfig(new Yaml().load(inputStream));
        this.jmxUrlRequired = false;
    }
    
    private void exitIfJmxUrlMissing() {
        if (this.jmxUrlRequired && this.config.jmxUrl.isEmpty()) {
            JmxCollector.LOGGER.severe("configuration error: one of jmxUrl or hostPort is required");
            System.exit(-1);
        }
    }
    
    private void reloadConfig() {
        try {
            final FileReader fr = new FileReader(this.configFile);
            try {
                final Map<String, Object> newYamlConfig = new Yaml().load(fr);
                this.config = this.loadConfig(newYamlConfig);
                this.config.lastUpdate = this.configFile.lastModified();
                JmxCollector.configReloadSuccess.inc();
            }
            catch (final Exception e) {
                JmxCollector.LOGGER.severe("Configuration reload failed: " + e.toString());
                JmxCollector.configReloadFailure.inc();
            }
            finally {
                fr.close();
            }
        }
        catch (final IOException e2) {
            JmxCollector.LOGGER.severe("Configuration reload failed: " + e2.toString());
            JmxCollector.configReloadFailure.inc();
        }
    }
    
    private synchronized Config getLatestConfig() {
        if (this.configFile != null) {
            final long mtime = this.configFile.lastModified();
            if (mtime > this.config.lastUpdate) {
                JmxCollector.LOGGER.fine("Configuration file changed, reloading...");
                this.reloadConfig();
            }
        }
        this.exitIfJmxUrlMissing();
        return this.config;
    }
    
    private Config loadConfig(Map<String, Object> yamlConfig) throws MalformedObjectNameException {
        final Config cfg = new Config();
        if (yamlConfig == null) {
            yamlConfig = new HashMap<String, Object>();
        }
        if (yamlConfig.containsKey("startDelaySeconds")) {
            try {
                cfg.startDelaySeconds = yamlConfig.get("startDelaySeconds");
            }
            catch (final NumberFormatException e) {
                throw new IllegalArgumentException("Invalid number provided for startDelaySeconds", e);
            }
        }
        if (yamlConfig.containsKey("hostPort")) {
            if (yamlConfig.containsKey("jmxUrl")) {
                throw new IllegalArgumentException("At most one of hostPort and jmxUrl must be provided");
            }
            cfg.jmxUrl = "service:jmx:rmi:///jndi/rmi://" + yamlConfig.get("hostPort") + "/jmxrmi";
        }
        else if (yamlConfig.containsKey("jmxUrl")) {
            cfg.jmxUrl = yamlConfig.get("jmxUrl");
        }
        if (yamlConfig.containsKey("username")) {
            cfg.username = yamlConfig.get("username");
        }
        if (yamlConfig.containsKey("password")) {
            cfg.password = yamlConfig.get("password");
        }
        if (yamlConfig.containsKey("ssl")) {
            cfg.ssl = yamlConfig.get("ssl");
        }
        if (yamlConfig.containsKey("lowercaseOutputName")) {
            cfg.lowercaseOutputName = yamlConfig.get("lowercaseOutputName");
        }
        if (yamlConfig.containsKey("lowercaseOutputLabelNames")) {
            cfg.lowercaseOutputLabelNames = yamlConfig.get("lowercaseOutputLabelNames");
        }
        if (yamlConfig.containsKey("whitelistObjectNames")) {
            final List<Object> names = yamlConfig.get("whitelistObjectNames");
            for (final Object name : names) {
                cfg.whitelistObjectNames.add(new ObjectName((String)name));
            }
        }
        else {
            cfg.whitelistObjectNames.add(null);
        }
        if (yamlConfig.containsKey("blacklistObjectNames")) {
            final List<Object> names = yamlConfig.get("blacklistObjectNames");
            for (final Object name : names) {
                cfg.blacklistObjectNames.add(new ObjectName((String)name));
            }
        }
        if (yamlConfig.containsKey("rules")) {
            final List<Map<String, Object>> configRules = yamlConfig.get("rules");
            for (final Map<String, Object> yamlRule : configRules) {
                final Map<String, Object> ruleObject = yamlRule;
                final Rule rule = new Rule();
                cfg.rules.add(rule);
                if (yamlRule.containsKey("pattern")) {
                    rule.pattern = Pattern.compile("^.*(?:" + yamlRule.get("pattern") + ").*$");
                }
                if (yamlRule.containsKey("name")) {
                    rule.name = yamlRule.get("name");
                }
                if (yamlRule.containsKey("value")) {
                    rule.value = String.valueOf(yamlRule.get("value"));
                }
                if (yamlRule.containsKey("valueFactor")) {
                    final String valueFactor = String.valueOf(yamlRule.get("valueFactor"));
                    try {
                        rule.valueFactor = Double.valueOf(valueFactor);
                    }
                    catch (final NumberFormatException ex) {}
                }
                if (yamlRule.containsKey("attrNameSnakeCase")) {
                    rule.attrNameSnakeCase = yamlRule.get("attrNameSnakeCase");
                }
                if (yamlRule.containsKey("cache")) {
                    rule.cache = yamlRule.get("cache");
                }
                if (yamlRule.containsKey("type")) {
                    String t = yamlRule.get("type");
                    if ("UNTYPED".equals(t)) {
                        t = "UNKNOWN";
                    }
                    rule.type = Type.valueOf(t);
                }
                if (yamlRule.containsKey("help")) {
                    rule.help = yamlRule.get("help");
                }
                if (yamlRule.containsKey("labels")) {
                    final TreeMap labels = new TreeMap(yamlRule.get("labels"));
                    rule.labelNames = new ArrayList<String>();
                    rule.labelValues = new ArrayList<String>();
                    for (final Map.Entry<String, Object> entry : labels.entrySet()) {
                        rule.labelNames.add(entry.getKey());
                        rule.labelValues.add(entry.getValue());
                    }
                }
                if ((rule.labelNames != null || rule.help != null) && rule.name == null) {
                    throw new IllegalArgumentException("Must provide name, if help or labels are given: " + yamlRule);
                }
                if (rule.name != null && rule.pattern == null) {
                    throw new IllegalArgumentException("Must provide pattern, if name is given: " + yamlRule);
                }
            }
        }
        else {
            cfg.rules.add(new Rule());
        }
        cfg.rulesCache = new MatchedRulesCache(cfg.rules);
        return cfg;
    }
    
    static String toSnakeAndLowerCase(final String attrName) {
        if (attrName == null || attrName.isEmpty()) {
            return attrName;
        }
        final char firstChar = attrName.subSequence(0, 1).charAt(0);
        boolean prevCharIsUpperCaseOrUnderscore = Character.isUpperCase(firstChar) || firstChar == '_';
        final StringBuilder resultBuilder = new StringBuilder(attrName.length()).append(Character.toLowerCase(firstChar));
        for (final char attrChar : attrName.substring(1).toCharArray()) {
            final boolean charIsUpperCase = Character.isUpperCase(attrChar);
            if (!prevCharIsUpperCaseOrUnderscore && charIsUpperCase) {
                resultBuilder.append("_");
            }
            resultBuilder.append(Character.toLowerCase(attrChar));
            prevCharIsUpperCaseOrUnderscore = (charIsUpperCase || attrChar == '_');
        }
        return resultBuilder.toString();
    }
    
    static String safeName(final String name) {
        if (name == null) {
            return null;
        }
        boolean prevCharIsUnderscore = false;
        final StringBuilder safeNameBuilder = new StringBuilder(name.length());
        if (!name.isEmpty() && Character.isDigit(name.charAt(0))) {
            safeNameBuilder.append("_");
        }
        for (final char nameChar : name.toCharArray()) {
            final boolean isUnsafeChar = !isLegalCharacter(nameChar);
            if (isUnsafeChar || nameChar == '_') {
                if (!prevCharIsUnderscore) {
                    safeNameBuilder.append("_");
                    prevCharIsUnderscore = true;
                }
            }
            else {
                safeNameBuilder.append(nameChar);
                prevCharIsUnderscore = false;
            }
        }
        return safeNameBuilder.toString();
    }
    
    private static boolean isLegalCharacter(final char input) {
        return input == ':' || input == '_' || (input >= 'a' && input <= 'z') || (input >= 'A' && input <= 'Z') || (input >= '0' && input <= '9');
    }
    
    @Override
    public List<MetricFamilySamples> collect() {
        final Config config = this.getLatestConfig();
        final MatchedRulesCache.StalenessTracker stalenessTracker = new MatchedRulesCache.StalenessTracker();
        final Receiver receiver = new Receiver(config, stalenessTracker);
        final JmxScraper scraper = new JmxScraper(config.jmxUrl, config.username, config.password, config.ssl, config.whitelistObjectNames, config.blacklistObjectNames, receiver, this.jmxMBeanPropertyCache);
        final long start = System.nanoTime();
        double error = 0.0;
        if (config.startDelaySeconds > 0 && (start - this.createTimeNanoSecs) / 1000000000L < config.startDelaySeconds) {
            throw new IllegalStateException("JMXCollector waiting for startDelaySeconds");
        }
        try {
            scraper.doScrape();
        }
        catch (final Exception e) {
            error = 1.0;
            final StringWriter sw = new StringWriter();
            e.printStackTrace(new PrintWriter(sw));
            JmxCollector.LOGGER.severe("JMX scrape failed: " + sw.toString());
        }
        config.rulesCache.evictStaleEntries(stalenessTracker);
        final List<MetricFamilySamples> mfsList = new ArrayList<MetricFamilySamples>();
        mfsList.addAll(receiver.metricFamilySamplesMap.values());
        List<MetricFamilySamples.Sample> samples = new ArrayList<MetricFamilySamples.Sample>();
        samples.add(new MetricFamilySamples.Sample("jmx_scrape_duration_seconds", new ArrayList<String>(), new ArrayList<String>(), (System.nanoTime() - start) / 1.0E9));
        mfsList.add(new MetricFamilySamples("jmx_scrape_duration_seconds", Type.GAUGE, "Time this JMX scrape took, in seconds.", samples));
        samples = new ArrayList<MetricFamilySamples.Sample>();
        samples.add(new MetricFamilySamples.Sample("jmx_scrape_error", new ArrayList<String>(), new ArrayList<String>(), error));
        mfsList.add(new MetricFamilySamples("jmx_scrape_error", Type.GAUGE, "Non-zero if this scrape failed.", samples));
        samples = new ArrayList<MetricFamilySamples.Sample>();
        samples.add(new MetricFamilySamples.Sample("jmx_scrape_cached_beans", new ArrayList<String>(), new ArrayList<String>(), (double)stalenessTracker.cachedCount()));
        mfsList.add(new MetricFamilySamples("jmx_scrape_cached_beans", Type.GAUGE, "Number of beans with their matching rule cached", samples));
        return mfsList;
    }
    
    @Override
    public List<MetricFamilySamples> describe() {
        final List<MetricFamilySamples> sampleFamilies = new ArrayList<MetricFamilySamples>();
        sampleFamilies.add(new MetricFamilySamples("jmx_scrape_duration_seconds", Type.GAUGE, "Time this JMX scrape took, in seconds.", new ArrayList<MetricFamilySamples.Sample>()));
        sampleFamilies.add(new MetricFamilySamples("jmx_scrape_error", Type.GAUGE, "Non-zero if this scrape failed.", new ArrayList<MetricFamilySamples.Sample>()));
        sampleFamilies.add(new MetricFamilySamples("jmx_scrape_cached_beans", Type.GAUGE, "Number of beans with their matching rule cached", new ArrayList<MetricFamilySamples.Sample>()));
        return sampleFamilies;
    }
    
    public static void main(final String[] args) throws Exception {
        String hostPort = "";
        if (args.length > 0) {
            hostPort = args[0];
        }
        final JmxCollector jc = new JmxCollector(("{`hostPort`: `" + hostPort + "`,}").replace('`', '\"'));
        for (final MetricFamilySamples mfs : jc.collect()) {
            System.out.println(mfs);
        }
    }
    
    static {
        configReloadSuccess = ((SimpleCollector.Builder<B, Counter>)((SimpleCollector.Builder<Counter.Builder, C>)((SimpleCollector.Builder<Counter.Builder, C>)Counter.build()).name("jmx_config_reload_success_total")).help("Number of times configuration have successfully been reloaded.")).register();
        configReloadFailure = ((SimpleCollector.Builder<B, Counter>)((SimpleCollector.Builder<Counter.Builder, C>)((SimpleCollector.Builder<Counter.Builder, C>)Counter.build()).name("jmx_config_reload_failure_total")).help("Number of times configuration have failed to be reloaded.")).register();
        LOGGER = Logger.getLogger(JmxCollector.class.getName());
    }
    
    static class Rule
    {
        Pattern pattern;
        String name;
        String value;
        Double valueFactor;
        String help;
        boolean attrNameSnakeCase;
        boolean cache;
        Type type;
        ArrayList<String> labelNames;
        ArrayList<String> labelValues;
        
        Rule() {
            this.valueFactor = 1.0;
            this.cache = false;
            this.type = Type.UNKNOWN;
        }
    }
    
    private static class Config
    {
        Integer startDelaySeconds;
        String jmxUrl;
        String username;
        String password;
        boolean ssl;
        boolean lowercaseOutputName;
        boolean lowercaseOutputLabelNames;
        List<ObjectName> whitelistObjectNames;
        List<ObjectName> blacklistObjectNames;
        List<Rule> rules;
        long lastUpdate;
        MatchedRulesCache rulesCache;
        
        private Config() {
            this.startDelaySeconds = 0;
            this.jmxUrl = "";
            this.username = "";
            this.password = "";
            this.ssl = false;
            this.whitelistObjectNames = new ArrayList<ObjectName>();
            this.blacklistObjectNames = new ArrayList<ObjectName>();
            this.rules = new ArrayList<Rule>();
            this.lastUpdate = 0L;
        }
    }
    
    class Receiver implements JmxScraper.MBeanReceiver
    {
        Map<String, MetricFamilySamples> metricFamilySamplesMap;
        Config config;
        MatchedRulesCache.StalenessTracker stalenessTracker;
        private static final char SEP = '_';
        
        Receiver(final Config config, final MatchedRulesCache.StalenessTracker stalenessTracker) {
            this.metricFamilySamplesMap = new HashMap<String, MetricFamilySamples>();
            this.config = config;
            this.stalenessTracker = stalenessTracker;
        }
        
        private String angleBrackets(final String s) {
            return "<" + s.substring(1, s.length() - 1) + ">";
        }
        
        void addSample(final MetricFamilySamples.Sample sample, final Type type, final String help) {
            MetricFamilySamples mfs = this.metricFamilySamplesMap.get(sample.name);
            if (mfs == null) {
                mfs = new MetricFamilySamples(sample.name, type, help, new ArrayList<MetricFamilySamples.Sample>());
                this.metricFamilySamplesMap.put(sample.name, mfs);
            }
            mfs.samples.add(sample);
        }
        
        private void addToCache(final Rule rule, final String cacheKey, final MatchedRule matchedRule) {
            if (rule.cache) {
                this.config.rulesCache.put(rule, cacheKey, matchedRule);
                this.stalenessTracker.add(rule, cacheKey);
            }
        }
        
        private MatchedRule defaultExport(final String matchName, final String domain, final LinkedHashMap<String, String> beanProperties, final LinkedList<String> attrKeys, final String attrName, final String help, final Double value, final double valueFactor, final Type type) {
            final StringBuilder name = new StringBuilder();
            name.append(domain);
            if (beanProperties.size() > 0) {
                name.append('_');
                name.append(beanProperties.values().iterator().next());
            }
            for (final String k : attrKeys) {
                name.append('_');
                name.append(k);
            }
            name.append('_');
            name.append(attrName);
            String fullname = JmxCollector.safeName(name.toString());
            if (this.config.lowercaseOutputName) {
                fullname = fullname.toLowerCase();
            }
            final List<String> labelNames = new ArrayList<String>();
            final List<String> labelValues = new ArrayList<String>();
            if (beanProperties.size() > 1) {
                final Iterator<Map.Entry<String, String>> iter = beanProperties.entrySet().iterator();
                iter.next();
                while (iter.hasNext()) {
                    final Map.Entry<String, String> entry = iter.next();
                    String labelName = JmxCollector.safeName(entry.getKey());
                    if (this.config.lowercaseOutputLabelNames) {
                        labelName = labelName.toLowerCase();
                    }
                    labelNames.add(labelName);
                    labelValues.add(entry.getValue());
                }
            }
            return new MatchedRule(fullname, matchName, type, help, labelNames, labelValues, value, valueFactor);
        }
        
        @Override
        public void recordBean(final String domain, final LinkedHashMap<String, String> beanProperties, final LinkedList<String> attrKeys, final String attrName, final String attrType, final String attrDescription, Object beanValue) {
            final String beanName = domain + this.angleBrackets(beanProperties.toString()) + this.angleBrackets(attrKeys.toString());
            String help = attrDescription + " (" + beanName + attrName + ")";
            final String attrNameSnakeCase = JmxCollector.toSnakeAndLowerCase(attrName);
            MatchedRule matchedRule = MatchedRule.unmatched();
            for (final Rule rule : this.config.rules) {
                final Object matchBeanValue = rule.cache ? "<cache>" : beanValue;
                final String matchName = beanName + (rule.attrNameSnakeCase ? attrNameSnakeCase : attrName) + ": " + matchBeanValue;
                if (rule.cache) {
                    final MatchedRule cachedRule = this.config.rulesCache.get(rule, matchName);
                    if (cachedRule != null) {
                        this.stalenessTracker.add(rule, matchName);
                        if (cachedRule.isMatched()) {
                            matchedRule = cachedRule;
                            break;
                        }
                        continue;
                    }
                }
                Matcher matcher = null;
                if (rule.pattern != null) {
                    matcher = rule.pattern.matcher(matchName);
                    if (!matcher.matches()) {
                        this.addToCache(rule, matchName, MatchedRule.unmatched());
                        continue;
                    }
                }
                Double value = null;
                if (rule.value != null && !rule.value.isEmpty()) {
                    final String val = matcher.replaceAll(rule.value);
                    try {
                        value = Double.valueOf(val);
                    }
                    catch (final NumberFormatException e) {
                        JmxCollector.LOGGER.fine("Unable to parse configured value '" + val + "' to number for bean: " + beanName + attrName + ": " + beanValue);
                        return;
                    }
                }
                if (rule.name == null) {
                    matchedRule = this.defaultExport(matchName, domain, beanProperties, attrKeys, rule.attrNameSnakeCase ? attrNameSnakeCase : attrName, help, value, rule.valueFactor, rule.type);
                    this.addToCache(rule, matchName, matchedRule);
                    break;
                }
                String name = JmxCollector.safeName(matcher.replaceAll(rule.name));
                if (name.isEmpty()) {
                    return;
                }
                if (this.config.lowercaseOutputName) {
                    name = name.toLowerCase();
                }
                if (rule.help != null) {
                    help = matcher.replaceAll(rule.help);
                }
                final ArrayList<String> labelNames = new ArrayList<String>();
                final ArrayList<String> labelValues = new ArrayList<String>();
                if (rule.labelNames != null) {
                    for (int i = 0; i < rule.labelNames.size(); ++i) {
                        final String unsafeLabelName = rule.labelNames.get(i);
                        final String labelValReplacement = rule.labelValues.get(i);
                        try {
                            String labelName = JmxCollector.safeName(matcher.replaceAll(unsafeLabelName));
                            final String labelValue = matcher.replaceAll(labelValReplacement);
                            if (this.config.lowercaseOutputLabelNames) {
                                labelName = labelName.toLowerCase();
                            }
                            if (!labelName.isEmpty() && !labelValue.isEmpty()) {
                                labelNames.add(labelName);
                                labelValues.add(labelValue);
                            }
                        }
                        catch (final Exception e2) {
                            throw new RuntimeException(String.format("Matcher '%s' unable to use: '%s' value: '%s'", matcher, unsafeLabelName, labelValReplacement), e2);
                        }
                    }
                }
                matchedRule = new MatchedRule(name, matchName, rule.type, help, labelNames, labelValues, value, rule.valueFactor);
                this.addToCache(rule, matchName, matchedRule);
                break;
            }
            if (matchedRule.isUnmatched()) {
                return;
            }
            if (matchedRule.value != null) {
                beanValue = matchedRule.value;
            }
            Number value2;
            if (beanValue instanceof Number) {
                value2 = ((Number)beanValue).doubleValue() * matchedRule.valueFactor;
            }
            else {
                if (!(beanValue instanceof Boolean)) {
                    JmxCollector.LOGGER.fine("Ignoring unsupported bean: " + beanName + attrName + ": " + beanValue);
                    return;
                }
                value2 = (((boolean)beanValue) ? 1 : 0);
            }
            JmxCollector.LOGGER.fine("add metric sample: " + matchedRule.name + " " + matchedRule.labelNames + " " + matchedRule.labelValues + " " + value2.doubleValue());
            this.addSample(new MetricFamilySamples.Sample(matchedRule.name, matchedRule.labelNames, matchedRule.labelValues, value2.doubleValue()), matchedRule.type, matchedRule.help);
        }
    }
}
