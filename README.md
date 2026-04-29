# JMX Collector - Hadoop HTTP JMX Version

This is a custom JMX Exporter implementation specifically designed for Hadoop environments. It supports fetching JMX metrics over HTTP and includes Kerberos authentication support.

## Overview

This collector is based on Prometheus JMX Exporter with the following enhancements:

- HTTP JMX API support for Hadoop services
- Kerberos authentication with automatic ticket renewal
- Multi-service metrics collection
- Configurable via YAML

## Features

### Core Components

1. **HadoopCollector** - Main entry point for HTTP JMX collection
   - Fetches metrics from Hadoop HTTP JMX endpoints
   - Supports Kerberos authentication
   - Concurrent collection from multiple services
   - Configurable timeout and refresh intervals

2. **JmxCommonHTTP** - HTTP client with Kerberos support
   - SPNEGO/Kerberos authentication
   - Connection pooling
   - Configurable timeouts

3. **ConfigLoad** - YAML configuration loader
   - Hot-reload support
   - Flexible configuration options

4. **WebServer** - Simple JMX WebServer (standalone mode)

## Usage

### Running the Hadoop Collector

```bash
java -jar collector-0.16.2-SNAPSHOT.jar <port> <config-file>
```

Example:

```bash
java -jar collector-0.16.2-SNAPSHOT.jar 9004 httpjmx.yaml
```

### Configuration

#### httpjmx.yaml Example

```yaml
# HTTP timeout in seconds
httpTimeout: 10

# List of HTTP JMX endpoints
httpUrl:
  - "namenode|http://localhost:50071/jmx"
  - "datanode|http://localhost:50075/jmx"

# Blacklist specific object names/attributes
blacklistObjectNames:
  - "Hadoop:service=NameNode,name=NameNodeInfo|LiveNodes|DeadNodes"
  - "Hadoop:service=NameNode,name=FSNamesystemState|TopUserOpCounts"
  - "Hadoop:service=DataNode,name=DataNodeInfo|DatanodeNetworkCounts"

# Value replacement mapping
valueReplace:
  - "true:1"
  - "false:0"
  - "active:1"
  - "standby:0"

# Kerberos configuration
krbSwitch: 0                    # 0 = disabled, 1 = enabled
krbPrinciple: "hive/hive@HADOOP.CHINATELECOM.CN"
krbKeyTab: "/home/hive.keytab"
krbUseTicketCache: "true"
krbRenewTGT: "true"
krbRefreshKrb5Config: "true"
krbStoreKey: "false"
krbIsInitiator: "true"
krbDebug: "true"

# Debug mode
debug: 0
```

#### jmx.yaml Example (Standalone Mode)

```yaml
startDelaySeconds: 0
hostPort: 127.0.0.1:9004
username:
password:
ssl: false
lowercaseOutputName: false
lowercaseOutputLabelNames: false
```

## Security Note - Basic Auth Integration

### ⚠️ Important Note

This version **does NOT include Basic Auth** for the `/metrics` HTTP endpoint** out of the box**. This is the security vulnerability reported by Beijing Unicom security scan.

### Solution Options

#### Option 1: Nginx Reverse Proxy (Recommended)

Add Nginx as a reverse proxy with Basic Auth enabled:

```nginx
server {
    listen 9004;
    location / {
        auth_basic "Restricted Access";
        auth_basic_user_file /etc/nginx/.htpasswd;
        proxy_pass http://127.0.0.1:9005;
        proxy_set_header Host $host;
    }
}
```

#### Option 2: Upgrade to Official JMX Exporter

Official JMX Exporter 0.20.0+ supports built-in Basic Auth:

```yaml
httpServer:
  authentication:
    basicAuth:
      username: admin
      password: YourSecurePassword
```

## Metrics

The collector exposes all JMX MBean attributes as Prometheus metrics. Example metrics:

- `jmx_http_beans` - Gauge metric with JMX bean values

## Build

```bash
mvn clean package
```

## License

Apache License 2.0 - Same as upstream Prometheus JMX Exporter

## Origin

This is a decompiled and reconstructed version of collector-0.16.2-SNAPSHOT.jar, originally used for Hadoop JMX metrics collection.
