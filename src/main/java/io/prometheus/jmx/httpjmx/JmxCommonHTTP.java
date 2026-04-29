// 
// Decompiled by Procyon v0.6.0
// 

package io.prometheus.jmx.httpjmx;

import org.apache.http.auth.AuthSchemeProvider;
import org.apache.http.config.Lookup;
import org.apache.http.client.CredentialsProvider;
import org.apache.http.auth.Credentials;
import org.apache.http.auth.AuthScope;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.apache.http.impl.auth.SPNegoSchemeFactory;
import org.apache.http.config.RegistryBuilder;
import org.apache.http.client.HttpClient;
import java.security.PrivilegedAction;
import org.apache.http.HttpResponse;
import javax.security.auth.callback.CallbackHandler;
import javax.security.auth.login.LoginContext;
import javax.security.auth.Subject;
import javax.security.auth.kerberos.KerberosPrincipal;
import java.security.Principal;
import javax.security.auth.login.AppConfigurationEntry;
import javax.security.auth.login.Configuration;
import org.apache.http.Header;
import org.apache.http.HttpEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.impl.client.CloseableHttpClient;
import java.io.IOException;
import org.apache.http.util.EntityUtils;
import org.apache.http.client.methods.HttpUriRequest;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.HttpGet;
import java.util.Set;
import com.alibaba.fastjson.JSONArray;
import java.util.HashSet;
import com.alibaba.fastjson.JSONObject;
import java.util.LinkedList;
import java.util.LinkedHashMap;
import com.alibaba.fastjson.JSON;
import java.util.Iterator;
import java.util.Collection;
import java.util.Arrays;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.Map;
import io.prometheus.client.Collector;
import java.util.List;
import java.net.URI;

public class JmxCommonHTTP
{
    private final URI uri;
    private final int httpTimeout;
    private final List<Collector.MetricFamilySamples.Sample> samplesAll;
    private final Map<String, List<String>> blackMap;
    private final String serverName;
    private final ConfigLoad.Config config;
    
    public JmxCommonHTTP(final ConfigLoad.Config config, final String serverName) {
        this.samplesAll = new ArrayList<Collector.MetricFamilySamples.Sample>();
        this.serverName = serverName;
        this.uri = URI.create(config.serviceUrl.get(serverName));
        this.httpTimeout = config.httpTimeout * 1000;
        this.blackMap = this.listToMapForBW(config.blacklistObjectNames);
        this.config = config;
    }
    
    public Map<String, List<String>> listToMapForBW(final List<String> src) {
        final Map<String, List<String>> mapForBW = new HashMap<String, List<String>>();
        for (final String listItem : src) {
            final List<String> listBW = new ArrayList<String>(Arrays.asList(listItem.split("\\|")));
            mapForBW.put(listBW.get(0), listBW);
            listBW.remove(0);
        }
        return mapForBW;
    }
    
    public List<Collector.MetricFamilySamples.Sample> receiveTransfer(final String httpsponse) {
        if (httpsponse.length() != 0) {
            final JSONObject jsonObjectHS = JSON.parseObject(httpsponse);
            final JSONArray listhttp = jsonObjectHS.getJSONArray("beans");
            for (final Object objectItem : listhttp) {
                final Map<String, Object> beanmap = new LinkedHashMap<String, Object>();
                final List<String> samplenameList = new LinkedList<String>();
                final List<String> labelNames = new ArrayList<String>();
                final List<String> labelValues = new ArrayList<String>();
                final JSONObject jsonObjectbeans = (JSONObject)objectItem;
                for (final Map.Entry<String, Object> entry : jsonObjectbeans.entrySet()) {
                    final String entryKey = this.safeName(entry.getKey());
                    final Object entryValue = entry.getValue();
                    beanmap.put(entryKey, entryValue);
                }
                if (beanmap.containsKey("name")) {
                    labelNames.add("service");
                    labelValues.add(this.serverName);
                    List<String> excludebean = new ArrayList<String>();
                    if (this.blackMap.containsKey(beanmap.get("name").toString()) && !this.blackMap.get(beanmap.get("name").toString()).isEmpty()) {
                        excludebean = this.blackMap.get(beanmap.get("name").toString());
                    }
                    else if (this.blackMap.containsKey(beanmap.get("name").toString()) && this.blackMap.get(beanmap.get("name").toString()).isEmpty()) {
                        continue;
                    }
                    final String beanNameValue = beanmap.get("name").toString();
                    final String beanName = this.safeName(beanNameValue.substring(0, beanNameValue.indexOf(":")));
                    samplenameList.add(beanName);
                    final String beanNameValueListString = beanNameValue.substring(beanNameValue.indexOf(":") + 1);
                    final Map<String, List<String>> beannameMapWithFirst = this.transferBeanameToMap(beanNameValueListString);
                    if (!beannameMapWithFirst.get("fistValue").isEmpty()) {
                        samplenameList.add(this.safeName(beannameMapWithFirst.get("fistValue").get(0)));
                    }
                    if (beannameMapWithFirst.get("lableName").size() != 0) {
                        labelNames.addAll(beannameMapWithFirst.get("lableName"));
                        labelValues.addAll(beannameMapWithFirst.get("lableValue"));
                    }
                    beanmap.remove("name");
                    for (final Map.Entry<String, Object> beanmapItem : beanmap.entrySet()) {
                        final List<String> samplenameNewList = new ArrayList<String>(samplenameList);
                        if (excludebean.contains(beanmapItem.getKey())) {
                            continue;
                        }
                        samplenameNewList.add(this.safeName(beanmapItem.getKey()));
                        if (beanmapItem.getValue() == null) {
                            continue;
                        }
                        final SampleWIthChildrenDict.CurrentDictWithNameAndLable currentDict = new SampleWIthChildrenDict.CurrentDictWithNameAndLable(beanmapItem.getValue().toString(), samplenameNewList, labelNames, labelValues, this.config);
                        this.addSample(currentDict);
                    }
                }
            }
        }
        final Set<Collector.MetricFamilySamples.Sample> uniquesample = new HashSet<Collector.MetricFamilySamples.Sample>(this.samplesAll);
        return new ArrayList<Collector.MetricFamilySamples.Sample>(uniquesample);
    }
    
    public void addSample(final SampleWIthChildrenDict.CurrentDictWithNameAndLable currentDict) {
        final SampleWIthChildrenDict fatherDicts = new SampleWIthChildrenDict(currentDict).process();
        final List<Collector.MetricFamilySamples.Sample> samples = fatherDicts.getSamples();
        if (!samples.isEmpty()) {
            this.samplesAll.addAll(samples);
        }
        final List<SampleWIthChildrenDict.CurrentDictWithNameAndLable> childdicts = fatherDicts.getChildren();
        if (childdicts.size() > 0) {
            for (final SampleWIthChildrenDict.CurrentDictWithNameAndLable childdictItem : childdicts) {
                this.addSample(childdictItem);
            }
        }
    }
    
    public Map<String, List<String>> transferBeanameToMap(final String beannameString) {
        final List<String> firstValueList = new ArrayList<String>();
        final List<String> lableNameList = new ArrayList<String>();
        final List<String> lableValueList = new ArrayList<String>();
        final Map<String, List<String>> result = new LinkedHashMap<String, List<String>>();
        final String[] beanNameValueArray = beannameString.split(",");
        final List<String> beanNameValueList = new ArrayList<String>(Arrays.asList(beanNameValueArray));
        if (beanNameValueList.size() == 1) {
            firstValueList.add(beanNameValueList.get(0).split("=")[1]);
            beanNameValueList.remove(0);
        }
        else if (beanNameValueList.size() != 0) {
            firstValueList.add(beanNameValueList.get(0).split("=")[1]);
            beanNameValueList.remove(0);
            for (final String item : beanNameValueList) {
                final List<String> keyvaluelist = Arrays.asList(item.split("="));
                if (keyvaluelist.size() == 2) {
                    lableNameList.add(keyvaluelist.get(0));
                    lableValueList.add(keyvaluelist.get(1));
                }
            }
        }
        result.put("fistValue", firstValueList);
        result.put("lableName", lableNameList);
        result.put("lableValue", lableValueList);
        return result;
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
    
    public String getHttp() {
        String httpSponseString = "";
        final HttpGet httpGet = new HttpGet(this.uri);
        final RequestConfig requestConfig = RequestConfig.custom().setConnectTimeout(this.httpTimeout).setConnectionRequestTimeout(this.httpTimeout).setSocketTimeout(this.httpTimeout).setRedirectsEnabled(true).build();
        httpGet.setConfig(requestConfig);
        final CloseableHttpClient httpClient = HttpClientBuilder.create().build();
        CloseableHttpResponse httpResponse = null;
        try {
            httpResponse = httpClient.execute((HttpUriRequest)httpGet);
            final HttpEntity httpEntity = httpResponse.getEntity();
            if (this.config.debug) {
                final Header[] allHeaders2;
                final Header[] allHeaders = allHeaders2 = httpGet.getAllHeaders();
                for (final Header header : allHeaders2) {
                    System.out.println("header: " + header.getName() + "=" + header.getValue());
                }
                System.out.println("status code:" + httpResponse.getStatusLine().getStatusCode());
                System.out.println("response body:" + EntityUtils.toString(httpEntity));
            }
            if (httpResponse.getStatusLine().getStatusCode() == 200) {
                httpSponseString = EntityUtils.toString(httpEntity);
                return httpSponseString;
            }
        }
        catch (final IOException e) {
            e.printStackTrace();
            if (httpClient != null) {
                try {
                    httpClient.close();
                }
                catch (final IOException e) {
                    e.printStackTrace();
                }
            }
            if (httpResponse != null) {
                try {
                    httpResponse.close();
                }
                catch (final IOException e) {
                    e.printStackTrace();
                }
            }
        }
        finally {
            if (httpClient != null) {
                try {
                    httpClient.close();
                }
                catch (final IOException e2) {
                    e2.printStackTrace();
                }
            }
            if (httpResponse != null) {
                try {
                    httpResponse.close();
                }
                catch (final IOException e2) {
                    e2.printStackTrace();
                }
            }
        }
        return httpSponseString;
    }
    
    public String getHttpWithKrb() {
        final Map<String, Object> map = new HashMap<String, Object>();
        map.put("useTicketCache", this.config.krbUseTicketCache);
        map.put("renewTGT", this.config.krbRenewTGT);
        map.put("useKeyTab", "true");
        map.put("keyTab", this.config.krbKeyTab);
        map.put("refreshKrb5Config", this.config.krbRefreshKrb5Config);
        map.put("principal", this.config.krbPrincipal);
        map.put("storeKey", this.config.krbStoreKey);
        map.put("doNotPrompt", "true");
        map.put("isInitiator", this.config.krbIsInitiator);
        map.put("debug", this.config.krbDebug);
        final Configuration conf = new Configuration() {
            @Override
            public AppConfigurationEntry[] getAppConfigurationEntry(final String name) {
                return new AppConfigurationEntry[] { new AppConfigurationEntry("com.sun.security.auth.module.Krb5LoginModule", AppConfigurationEntry.LoginModuleControlFlag.REQUIRED, map) };
            }
        };
        final Set<Principal> princ = new HashSet<Principal>(1);
        princ.add(new KerberosPrincipal(this.config.krbPrincipal));
        final Subject sub = new Subject(false, princ, new HashSet<Object>(), new HashSet<Object>());
        try {
            final LoginContext lc = new LoginContext("Krb5Login", sub, null, conf);
            lc.login();
            final Subject serviceSubject = lc.getSubject();
            final HttpResponse response = Subject.doAs(serviceSubject, (PrivilegedAction<HttpResponse>)new PrivilegedAction<HttpResponse>() {
                HttpResponse httpResponse = null;
                
                @Override
                public HttpResponse run() {
                    try {
                        final HttpUriRequest request = new HttpGet(JmxCommonHTTP.this.uri);
                        final HttpClient spnegoHttpClient = buildSpengoHttpClient();
                        return this.httpResponse = spnegoHttpClient.execute(request);
                    }
                    catch (final IOException ioe) {
                        ioe.printStackTrace();
                        return this.httpResponse;
                    }
                }
            });
            if (this.config.debug) {
                System.out.println("status code:" + response.getStatusLine().getStatusCode());
                System.out.println("response body:" + EntityUtils.toString(response.getEntity()));
            }
            if (response.getStatusLine().getStatusCode() == 200) {
                return EntityUtils.toString(response.getEntity());
            }
        }
        catch (final Exception e) {
            e.printStackTrace();
        }
        return "";
    }
    
    private static HttpClient buildSpengoHttpClient() {
        final HttpClientBuilder builder = HttpClientBuilder.create();
        final Lookup<AuthSchemeProvider> authSchemeRegistry = (Lookup<AuthSchemeProvider>)RegistryBuilder.create().register("Negotiate", new SPNegoSchemeFactory(true)).build();
        builder.setDefaultAuthSchemeRegistry(authSchemeRegistry);
        final BasicCredentialsProvider credentialsProvider = new BasicCredentialsProvider();
        credentialsProvider.setCredentials(new AuthScope(null, -1, null), new Credentials() {
            @Override
            public Principal getUserPrincipal() {
                return null;
            }
            
            @Override
            public String getPassword() {
                return null;
            }
        });
        builder.setDefaultCredentialsProvider(credentialsProvider);
        return builder.build();
    }
}
