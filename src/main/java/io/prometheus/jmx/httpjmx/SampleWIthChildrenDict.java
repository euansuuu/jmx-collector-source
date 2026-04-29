// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.jmx.httpjmx;

import java.util.regex.Pattern;
import com.alibaba.fastjson.JSONArray;
import java.util.Iterator;
import com.alibaba.fastjson.JSONObject;
import java.util.Map;
import com.alibaba.fastjson.JSON;
import java.util.Collection;
import java.util.ArrayList;
import io.prometheus.client.Collector;
import java.util.List;

public class SampleWIthChildrenDict
{
    private final List<Collector.MetricFamilySamples.Sample> samples;
    private String dictString;
    private final List<String> beanName;
    private final List<String> lableName;
    private final List<String> lableValue;
    private final ConfigLoad.Config config;
    List<CurrentDictWithNameAndLable> children;
    
    public SampleWIthChildrenDict(final String dictString, final List<String> beanName, final List<String> lableName, final List<String> lableValue, final ConfigLoad.Config config) {
        this.samples = new ArrayList<Collector.MetricFamilySamples.Sample>();
        this.children = new ArrayList<CurrentDictWithNameAndLable>();
        this.dictString = dictString;
        this.beanName = new ArrayList<String>(beanName);
        this.lableName = new ArrayList<String>(lableName);
        this.lableValue = new ArrayList<String>(lableValue);
        this.config = config;
    }
    
    public SampleWIthChildrenDict(final CurrentDictWithNameAndLable currentDictwnal) {
        this(currentDictwnal.getDictString(), currentDictwnal.getBeanName(), currentDictwnal.getLableName(), currentDictwnal.getLableValue(), currentDictwnal.getConfig());
    }
    
    public SampleWIthChildrenDict process() {
        if (this.dictString.startsWith("{")) {
            final Object key = "key";
            final Object value = "value";
            final JSONObject jsonObject = JSON.parseObject(this.dictString);
            if (jsonObject.size() == 2 && jsonObject.containsKey(key) && jsonObject.containsKey(value) && !this.lableName.contains(key)) {
                this.lableName.add("key");
                this.lableValue.add(jsonObject.getString("key"));
                final CurrentDictWithNameAndLable child = new CurrentDictWithNameAndLable(jsonObject.getString("value"), this.beanName, this.lableName, this.lableValue, this.config);
                this.children.add(child);
                return this;
            }
            for (final Map.Entry<String, Object> jsonObjectItem : jsonObject.entrySet()) {
                String itemValue = jsonObjectItem.getValue().toString();
                final String itemKey = jsonObjectItem.getKey();
                if (itemValue.startsWith("[")) {
                    final JSONArray jsonArray = JSON.parseArray(itemValue);
                    for (final Object oItem : jsonArray) {
                        final String arrayItem = oItem.toString();
                        if (arrayItem.startsWith("{")) {
                            final List<String> beanNamenew = new ArrayList<String>(this.beanName);
                            beanNamenew.add(itemKey);
                            final CurrentDictWithNameAndLable child2 = new CurrentDictWithNameAndLable(itemValue, beanNamenew, this.lableName, this.lableValue, this.config);
                            this.children.add(child2);
                        }
                    }
                }
                else if (itemValue.startsWith("{")) {
                    final List<String> beanNamenew2 = new ArrayList<String>(this.beanName);
                    beanNamenew2.add(itemKey);
                    final CurrentDictWithNameAndLable child3 = new CurrentDictWithNameAndLable(itemValue, beanNamenew2, this.lableName, this.lableValue, this.config);
                    this.children.add(child3);
                }
                else {
                    if (this.config.valueReplace.containsKey(itemValue)) {
                        itemValue = this.config.valueReplace.get(itemValue);
                    }
                    if (!isInteger(itemValue)) {
                        continue;
                    }
                    final double values = Double.parseDouble(itemValue);
                    final String beannameLast = listToString(this.beanName, '_') + "_" + itemKey;
                    this.addSample(beannameLast, this.lableName, this.lableValue, values);
                }
            }
        }
        else if (this.dictString.startsWith("[")) {
            final JSONArray jsonArray2 = JSON.parseArray(this.dictString);
            for (final Object oItem2 : jsonArray2) {
                final String arrayItem2 = oItem2.toString();
                if (arrayItem2.startsWith("{")) {
                    final CurrentDictWithNameAndLable child4 = new CurrentDictWithNameAndLable(arrayItem2, this.beanName, this.lableName, this.lableValue, this.config);
                    this.children.add(child4);
                }
            }
        }
        else {
            if (this.config.valueReplace.containsKey(this.dictString)) {
                this.dictString = this.config.valueReplace.get(this.dictString);
            }
            if (isInteger(this.dictString)) {
                final double values2 = Double.parseDouble(this.dictString);
                final String beannameLast2 = listToString(this.beanName, '_');
                this.addSample(beannameLast2, this.lableName, this.lableValue, values2);
            }
        }
        return this;
    }
    
    public static String listToString(final List<String> list, final char separator) {
        final StringBuilder sb = new StringBuilder();
        for (final String sItem : list) {
            sb.append(sItem).append(separator);
        }
        return list.isEmpty() ? "" : sb.substring(0, sb.toString().length() - 1);
    }
    
    public static boolean isInteger(final String str) {
        final Pattern pattern = Pattern.compile("^(-?\\d+)(\\.\\d+)?$");
        return pattern.matcher(str).matches();
    }
    
    public void addSample(final String beanName, final List<String> lableName, final List<String> lableValue, final double values) {
        final Collector.MetricFamilySamples.Sample sample = new Collector.MetricFamilySamples.Sample(this.safeName(beanName), lableName, lableValue, values);
        this.samples.add(sample);
    }
    
    public List<Collector.MetricFamilySamples.Sample> getSamples() {
        return this.samples;
    }
    
    public List<CurrentDictWithNameAndLable> getChildren() {
        return this.children;
    }
    
    public String safeName(final String name) {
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
    
    static class CurrentDictWithNameAndLable
    {
        private final String dictString;
        private final List<String> beanName;
        private final List<String> lableName;
        private final List<String> lableValue;
        private final ConfigLoad.Config config;
        
        public CurrentDictWithNameAndLable(final String dictString, final List<String> beanName, final List<String> lableName, final List<String> lableValue, final ConfigLoad.Config config) {
            this.dictString = dictString;
            this.beanName = new ArrayList<String>(beanName);
            this.lableName = new ArrayList<String>(lableName);
            this.lableValue = new ArrayList<String>(lableValue);
            this.config = config;
        }
        
        public String getDictString() {
            return this.dictString;
        }
        
        public List<String> getBeanName() {
            return this.beanName;
        }
        
        public List<String> getLableName() {
            return this.lableName;
        }
        
        public List<String> getLableValue() {
            return this.lableValue;
        }
        
        public ConfigLoad.Config getConfig() {
            return this.config;
        }
        
        @Override
        public String toString() {
            return "CurrentDictWithNameAndLable{dictString='" + this.dictString + '\'' + ", beanName=" + this.beanName + ", lableName=" + this.lableName + ", lableValue=" + this.lableValue + '}';
        }
    }
}
