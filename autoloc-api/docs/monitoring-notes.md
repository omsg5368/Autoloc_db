# AutoLoc — Prometheus & Grafana Monitoring Notes

This document summarizes the observability setup added in `pom.xml`, `application.properties`, `SecurityConfig.java`, `monitoring/prometheus.yml`, `docker-compose.yml`, and `monitoring/grafana/`.

---

## 1. Architecture

```text
[autoloc-api :8082]
   ├── /actuator/health       (Spring Boot Actuator health details)
   └── /actuator/prometheus   (Micrometer Prometheus text exposition)
           ▲
           │ HTTP scrape every 5s (host.docker.internal:8082)
           │
[Prometheus container :9090]  (autoloc-prometheus)
           ▲
           │ PromQL queries over Docker network (http://prometheus:9090)
           │
[Grafana container :3000]     (autoloc-grafana)
   └── Dashboard: "AutoLoc — Application Monitoring"
```

1. **Spring Boot Actuator** (`spring-boot-starter-actuator`) exposes `/actuator/health` and `/actuator/prometheus`.
2. **Micrometer Prometheus Registry** (`micrometer-registry-prometheus`) formats JVM, CPU, thread, and HTTP server request metrics in Prometheus scrape format.
3. **Prometheus** (`prom/prometheus:latest`) scrapes `host.docker.internal:8082/actuator/prometheus` every `5s` using `monitoring/prometheus.yml`.
4. **Grafana** (`grafana/grafana:latest`) connects to `http://prometheus:9090` (Docker Compose service DNS name) and visualizes the provisioned `AutoLoc — Application Monitoring` dashboard.

---

## 2. Selected Metrics & Dashboard Panels

| Panel | PromQL Query | Visualization | Purpose |
|---|---|---|---|
| **JVM memory used** | `jvm_memory_used_bytes` | Time series (`bytes`) | Tracks heap (`G1 Eden/Old/Survivor`) and non-heap (`Metaspace`, `CodeCache`) memory pressure and leak trends. |
| **CPU usage** | `process_cpu_usage` | Time series (`percentunit`) | Monitors CPU consumption of the Spring Boot JVM process. |
| **HTTP request rate** | `sum(rate(http_server_requests_seconds_count[1m]))` | Time series (`reqps`) | Measures total incoming API throughput (requests/sec) across all HTTP endpoints. |
| **HTTP response time p95** | `histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket[5m])))` | Time series (`s`) | Estimates 95th-percentile tail latency across requests when histogram buckets are enabled. |
| **Live threads** | `jvm_threads_live_threads` | Stat | Shows active JVM thread count for detecting thread leaks or pool saturation. |

---

## 3. Issues Encountered & Resolved

1. **Missing `http_server_requests_seconds_bucket` for p95 latency:**
   - **Symptom:** By default, Spring Boot Actuator publishes `http_server_requests_seconds_count` and `_sum`, not histogram `_bucket` series, causing `histogram_quantile(0.95, ...)` to return empty results.
   - **Resolution:** Added `management.metrics.distribution.percentiles-histogram.http.server.requests=true` in `src/main/resources/application.properties`, enabling bucketed latency distribution metrics for the p95 Grafana panel.
2. **Spring Security blocking Actuator scrapes (`401`):**
   - **Symptom:** With `.anyRequest().authenticated()` active, unauthenticated Prometheus scrapes to `/actuator/prometheus` would be rejected with `401 Unauthorized`.
   - **Resolution:** Added `.requestMatchers("/actuator/health", "/actuator/prometheus").permitAll()` before broader `/api/**` and `anyRequest()` rules in `SecurityConfig.java` without weakening API authentication.
3. **Host port `8080` conflict with local Jenkins service:**
   - **Symptom:** Local `jenkins-lts` occupies TCP port `8080`, while `autoloc-api` runs on port `8082`.
   - **Resolution:** Configured `monitoring/prometheus.yml` target as `host.docker.internal:8082` (with `extra_hosts: ["host.docker.internal:host-gateway"]` in `docker-compose.yml` for Linux compatibility).

---

## 4. Production Hardening Reminders

- Restrict or authenticate `/actuator/prometheus` (e.g., dedicated scrape token or internal network isolation) and set `management.endpoint.health.show-details=when_authorized` in production instead of `always`.
- Change Grafana's default `admin` / `admin` credentials immediately outside local classroom exercises.
