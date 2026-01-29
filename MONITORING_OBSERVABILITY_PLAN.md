# Monitoring & Observability Plan

## Overview

Tài liệu này mô tả kế hoạch triển khai hệ thống giám sát, theo dõi và thu thập metrics cho Email Campaign / Notification Service.

---

## 1. Observability Stack

### 1.1 Architecture

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                            Application Layer                                 │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐        │
│  │  Campaign   │  │ Notification│  │   Email     │  │    SMS      │        │
│  │  Service    │  │   Service   │  │   Worker    │  │   Worker    │        │
│  └──────┬──────┘  └──────┬──────┘  └──────┬──────┘  └──────┬──────┘        │
│         │                │                │                │                │
│         └────────────────┴────────────────┴────────────────┘                │
│                                   │                                          │
│                    ┌──────────────┴──────────────┐                          │
│                    ▼                             ▼                          │
│            ┌─────────────┐              ┌─────────────┐                     │
│            │  Micrometer │              │   Logback   │                     │
│            │  (Metrics)  │              │  (Logging)  │                     │
│            └──────┬──────┘              └──────┬──────┘                     │
└───────────────────┼─────────────────────────────┼───────────────────────────┘
                    │                             │
                    ▼                             ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                          Collection Layer                                    │
│                                                                              │
│  ┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐         │
│  │   Prometheus    │    │   Fluent Bit    │    │     Jaeger      │         │
│  │   (Metrics)     │    │   (Logs)        │    │   (Tracing)     │         │
│  └────────┬────────┘    └────────┬────────┘    └────────┬────────┘         │
│           │                      │                      │                   │
└───────────┼──────────────────────┼──────────────────────┼───────────────────┘
            │                      │                      │
            ▼                      ▼                      ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                          Storage Layer                                       │
│                                                                              │
│  ┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐         │
│  │   Prometheus    │    │  Elasticsearch  │    │     Jaeger      │         │
│  │     TSDB        │    │                 │    │    Backend      │         │
│  └────────┬────────┘    └────────┬────────┘    └────────┬────────┘         │
│           │                      │                      │                   │
└───────────┼──────────────────────┼──────────────────────┼───────────────────┘
            │                      │                      │
            ▼                      ▼                      ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                        Visualization Layer                                   │
│                                                                              │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │                           Grafana                                    │   │
│  │  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐              │   │
│  │  │   Metrics    │  │     Logs     │  │    Traces    │              │   │
│  │  │  Dashboards  │  │   Explorer   │  │   Explorer   │              │   │
│  │  └──────────────┘  └──────────────┘  └──────────────┘              │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                                                              │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │                        Alertmanager                                  │   │
│  │            (Slack, Email, PagerDuty, Webhook)                       │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 1.2 Technology Stack

| Component | Technology | Purpose |
|-----------|------------|---------|
| Metrics Collection | Micrometer | Application metrics |
| Metrics Storage | Prometheus | Time-series database |
| Log Aggregation | Fluent Bit / Logstash | Log collection & forwarding |
| Log Storage | Elasticsearch / Loki | Log indexing & search |
| Distributed Tracing | OpenTelemetry + Jaeger | Request tracing |
| Visualization | Grafana | Dashboards & alerts |
| Alerting | Alertmanager | Alert routing & notification |

---

## 2. Metrics Collection

### 2.1 Application Metrics Categories

```
Metrics
├── Business Metrics (What the system does)
│   ├── notifications.total
│   ├── notifications.sent
│   ├── notifications.failed
│   ├── notifications.delivered
│   ├── campaigns.active
│   └── recipients.total
│
├── Performance Metrics (How well the system performs)
│   ├── notification.send.latency
│   ├── queue.processing.time
│   ├── provider.response.time
│   ├── database.query.time
│   └── http.request.duration
│
├── Resource Metrics (What the system uses)
│   ├── jvm.memory.used
│   ├── jvm.gc.pause
│   ├── system.cpu.usage
│   ├── db.connections.active
│   └── rabbitmq.queue.size
│
└── Error Metrics (What goes wrong)
    ├── errors.total
    ├── provider.failures
    ├── retry.count
    └── dead_letter.count
```

### 2.2 Key Metrics Definition

```java
// ==========================================
// NOTIFICATION METRICS
// ==========================================

// Counter: Total notifications by channel and status
notification_total{channel="EMAIL|SMS|PUSH|INAPP", status="SENT|FAILED|DELIVERED"}

// Counter: Notifications sent successfully
notification_sent_total{channel, provider, priority}

// Counter: Notifications failed
notification_failed_total{channel, provider, error_type}

// Histogram: Send latency (time from queue to provider response)
notification_send_duration_seconds{channel, provider}
  - Buckets: 0.1, 0.25, 0.5, 1, 2.5, 5, 10

// Histogram: End-to-end latency (time from API request to delivery)
notification_e2e_duration_seconds{channel}
  - Buckets: 1, 5, 10, 30, 60, 300

// Gauge: Notifications currently in queue
notification_queue_size{queue_name}

// Counter: Retry attempts
notification_retry_total{channel, attempt}

// ==========================================
// CAMPAIGN METRICS
// ==========================================

// Gauge: Active campaigns
campaign_active_total

// Counter: Campaign emails processed
campaign_emails_processed_total{campaign_id, status}

// Gauge: Campaign progress percentage
campaign_progress_percentage{campaign_id}

// Histogram: Campaign completion time
campaign_completion_duration_seconds
  - Buckets: 60, 300, 600, 1800, 3600, 7200

// ==========================================
// PROVIDER METRICS
// ==========================================

// Counter: Provider API calls
provider_requests_total{provider, endpoint, status_code}

// Histogram: Provider response time
provider_response_duration_seconds{provider}
  - Buckets: 0.05, 0.1, 0.25, 0.5, 1, 2.5

// Gauge: Provider quota remaining
provider_quota_remaining{provider}

// Counter: Provider rate limit hits
provider_rate_limit_total{provider}

// Gauge: Provider health status (1=healthy, 0=unhealthy)
provider_health_status{provider}

// ==========================================
// QUEUE METRICS (RabbitMQ)
// ==========================================

// Gauge: Messages in queue
rabbitmq_queue_messages{queue}

// Gauge: Consumer count
rabbitmq_queue_consumers{queue}

// Counter: Messages published
rabbitmq_messages_published_total{exchange, routing_key}

// Counter: Messages consumed
rabbitmq_messages_consumed_total{queue}

// Counter: Messages rejected/dead-lettered
rabbitmq_messages_dead_lettered_total{queue}

// ==========================================
// DATABASE METRICS
// ==========================================

// Gauge: Active connections
db_connections_active

// Histogram: Query duration
db_query_duration_seconds{query_type}

// Counter: Query count
db_queries_total{query_type, status}

// ==========================================
// JVM METRICS (Auto-collected by Micrometer)
// ==========================================

// Gauge: Memory usage
jvm_memory_used_bytes{area, id}
jvm_memory_max_bytes{area, id}

// Counter: GC pauses
jvm_gc_pause_seconds_count{action, cause}
jvm_gc_pause_seconds_sum{action, cause}

// Gauge: Thread count
jvm_threads_live_threads
jvm_threads_daemon_threads

// Gauge: CPU usage
process_cpu_usage
system_cpu_usage
```

### 2.3 Spring Boot Implementation

```java
// pom.xml dependencies
/*
<dependencies>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-actuator</artifactId>
    </dependency>
    <dependency>
        <groupId>io.micrometer</groupId>
        <artifactId>micrometer-registry-prometheus</artifactId>
    </dependency>
    <dependency>
        <groupId>io.micrometer</groupId>
        <artifactId>micrometer-tracing-bridge-otel</artifactId>
    </dependency>
    <dependency>
        <groupId>io.opentelemetry</groupId>
        <artifactId>opentelemetry-exporter-otlp</artifactId>
    </dependency>
</dependencies>
*/

// application.yaml
/*
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
  metrics:
    tags:
      application: ${spring.application.name}
      environment: ${ENVIRONMENT:dev}
    distribution:
      percentiles-histogram:
        http.server.requests: true
        notification.send.duration: true
      percentiles:
        all: 0.5, 0.75, 0.95, 0.99
*/

// ==========================================
// NotificationMetrics.java
// ==========================================
package com.project.emailcampaign.metrics;

import io.micrometer.core.instrument.*;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Component
public class NotificationMetrics {

    private final MeterRegistry registry;

    // Counters
    private final Counter notificationsSentCounter;
    private final Counter notificationsFailedCounter;

    // Timers
    private final Timer sendLatencyTimer;
    private final Timer e2eLatencyTimer;

    // Gauges are registered differently (via registry)

    public NotificationMetrics(MeterRegistry registry) {
        this.registry = registry;

        // Initialize counters
        this.notificationsSentCounter = Counter.builder("notification.sent.total")
            .description("Total notifications sent successfully")
            .register(registry);

        this.notificationsFailedCounter = Counter.builder("notification.failed.total")
            .description("Total notifications failed")
            .register(registry);

        // Initialize timers with histograms
        this.sendLatencyTimer = Timer.builder("notification.send.duration")
            .description("Time to send notification to provider")
            .publishPercentiles(0.5, 0.75, 0.95, 0.99)
            .publishPercentileHistogram()
            .serviceLevelObjectives(
                Duration.ofMillis(100),
                Duration.ofMillis(500),
                Duration.ofSeconds(1),
                Duration.ofSeconds(5)
            )
            .register(registry);

        this.e2eLatencyTimer = Timer.builder("notification.e2e.duration")
            .description("End-to-end notification delivery time")
            .publishPercentiles(0.5, 0.95, 0.99)
            .register(registry);
    }

    // ==========================================
    // Counter Methods
    // ==========================================

    public void incrementSent(String channel, String provider) {
        Counter.builder("notification.sent.total")
            .tag("channel", channel)
            .tag("provider", provider)
            .register(registry)
            .increment();
    }

    public void incrementFailed(String channel, String provider, String errorType) {
        Counter.builder("notification.failed.total")
            .tag("channel", channel)
            .tag("provider", provider)
            .tag("error_type", errorType)
            .register(registry)
            .increment();
    }

    public void incrementRetry(String channel, int attempt) {
        Counter.builder("notification.retry.total")
            .tag("channel", channel)
            .tag("attempt", String.valueOf(attempt))
            .register(registry)
            .increment();
    }

    // ==========================================
    // Timer Methods
    // ==========================================

    public void recordSendLatency(String channel, String provider, long durationMs) {
        Timer.builder("notification.send.duration")
            .tag("channel", channel)
            .tag("provider", provider)
            .register(registry)
            .record(durationMs, TimeUnit.MILLISECONDS);
    }

    public Timer.Sample startTimer() {
        return Timer.start(registry);
    }

    public void stopTimer(Timer.Sample sample, String metricName, String... tags) {
        sample.stop(Timer.builder(metricName)
            .tags(tags)
            .register(registry));
    }

    // ==========================================
    // Gauge Methods
    // ==========================================

    public void registerQueueSizeGauge(String queueName, java.util.function.Supplier<Number> sizeSupplier) {
        Gauge.builder("notification.queue.size", sizeSupplier)
            .tag("queue", queueName)
            .description("Current queue size")
            .register(registry);
    }

    public void registerActiveCampaignsGauge(java.util.function.Supplier<Number> countSupplier) {
        Gauge.builder("campaign.active.total", countSupplier)
            .description("Number of active campaigns")
            .register(registry);
    }

    // ==========================================
    // Distribution Summary (for sizes, counts)
    // ==========================================

    public void recordBatchSize(String channel, int size) {
        DistributionSummary.builder("notification.batch.size")
            .tag("channel", channel)
            .publishPercentiles(0.5, 0.95)
            .register(registry)
            .record(size);
    }
}

// ==========================================
// ProviderMetrics.java
// ==========================================
@Component
public class ProviderMetrics {

    private final MeterRegistry registry;

    public ProviderMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    public void recordProviderCall(String provider, String endpoint, int statusCode, long durationMs) {
        // Counter for requests
        Counter.builder("provider.requests.total")
            .tag("provider", provider)
            .tag("endpoint", endpoint)
            .tag("status_code", String.valueOf(statusCode))
            .register(registry)
            .increment();

        // Timer for duration
        Timer.builder("provider.response.duration")
            .tag("provider", provider)
            .tag("endpoint", endpoint)
            .register(registry)
            .record(durationMs, TimeUnit.MILLISECONDS);
    }

    public void recordRateLimitHit(String provider) {
        Counter.builder("provider.rate_limit.total")
            .tag("provider", provider)
            .register(registry)
            .increment();
    }

    public void updateProviderHealth(String provider, boolean healthy) {
        Gauge.builder("provider.health.status", () -> healthy ? 1 : 0)
            .tag("provider", provider)
            .register(registry);
    }

    public void updateQuotaRemaining(String provider, long remaining) {
        Gauge.builder("provider.quota.remaining", () -> remaining)
            .tag("provider", provider)
            .register(registry);
    }
}

// ==========================================
// Usage in EmailSenderWorker
// ==========================================
@Component
@Slf4j
public class EmailSenderWorker {

    private final NotificationMetrics metrics;
    private final ProviderMetrics providerMetrics;

    @RabbitListener(queues = "${rabbitmq.queues.email-send}")
    public void sendEmail(EmailQueueMessage message) {
        Timer.Sample sample = metrics.startTimer();
        String provider = "unknown";

        try {
            EmailProvider emailProvider = providerFactory.getProviderWithFailover();
            provider = emailProvider.getName();

            long startTime = System.currentTimeMillis();

            String messageId = emailProvider.send(buildEmailMessage(message));

            long duration = System.currentTimeMillis() - startTime;

            // Record metrics
            metrics.incrementSent("EMAIL", provider);
            metrics.recordSendLatency("EMAIL", provider, duration);
            providerMetrics.recordProviderCall(provider, "send", 200, duration);

            log.info("Email sent successfully: {} in {}ms", message.getRecipientEmail(), duration);

        } catch (Exception e) {
            metrics.incrementFailed("EMAIL", provider, e.getClass().getSimpleName());
            providerMetrics.recordProviderCall(provider, "send", 500, 0);

            handleRetry(message, e);
        } finally {
            sample.stop(Timer.builder("notification.process.duration")
                .tag("channel", "EMAIL")
                .register(metrics.getRegistry()));
        }
    }
}
```

---

## 3. Logging Strategy

### 3.1 Log Levels & Guidelines

| Level | Usage | Example |
|-------|-------|---------|
| **ERROR** | Unrecoverable errors, exceptions | Provider connection failed, max retries exceeded |
| **WARN** | Recoverable issues, retries | Rate limit hit, retry scheduled |
| **INFO** | Business events, state changes | Email sent, campaign started |
| **DEBUG** | Detailed flow information | Queue message received, template rendered |
| **TRACE** | Very detailed debugging | Full request/response payloads |

### 3.2 Structured Logging Format

```java
// logback-spring.xml
/*
<configuration>
    <springProperty name="APP_NAME" source="spring.application.name"/>
    <springProperty name="ENVIRONMENT" source="environment" defaultValue="dev"/>

    <appender name="JSON_CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder class="net.logstash.logback.encoder.LogstashEncoder">
            <includeMdcKeyName>traceId</includeMdcKeyName>
            <includeMdcKeyName>spanId</includeMdcKeyName>
            <includeMdcKeyName>userId</includeMdcKeyName>
            <includeMdcKeyName>campaignId</includeMdcKeyName>
            <includeMdcKeyName>notificationId</includeMdcKeyName>
            <customFields>
                {"app":"${APP_NAME}","env":"${ENVIRONMENT}"}
            </customFields>
        </encoder>
    </appender>

    <appender name="FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <file>logs/${APP_NAME}.log</file>
        <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
            <fileNamePattern>logs/${APP_NAME}.%d{yyyy-MM-dd}.%i.log.gz</fileNamePattern>
            <maxFileSize>100MB</maxFileSize>
            <maxHistory>30</maxHistory>
            <totalSizeCap>3GB</totalSizeCap>
        </rollingPolicy>
        <encoder class="net.logstash.logback.encoder.LogstashEncoder"/>
    </appender>

    <root level="INFO">
        <appender-ref ref="JSON_CONSOLE"/>
        <appender-ref ref="FILE"/>
    </root>
</configuration>
*/

// JSON Log Output Example:
{
    "@timestamp": "2024-01-28T10:30:45.123Z",
    "level": "INFO",
    "logger": "c.p.e.worker.EmailSenderWorker",
    "message": "Email sent successfully",
    "app": "notification-service",
    "env": "production",
    "traceId": "abc123def456",
    "spanId": "789xyz",
    "thread": "worker-pool-1",
    "notification_id": "notif-123",
    "campaign_id": "camp-456",
    "channel": "EMAIL",
    "provider": "sendgrid",
    "recipient": "user@example.com",
    "latency_ms": 245,
    "status": "SENT"
}
```

### 3.3 Logging Best Practices Implementation

```java
// ==========================================
// LoggingContext.java - MDC Helper
// ==========================================
@Component
public class LoggingContext {

    public static void setNotificationContext(String notificationId, String campaignId, String channel) {
        MDC.put("notificationId", notificationId);
        MDC.put("campaignId", campaignId);
        MDC.put("channel", channel);
    }

    public static void setUserContext(String userId) {
        MDC.put("userId", userId);
    }

    public static void clear() {
        MDC.clear();
    }

    public static Runnable wrap(Runnable runnable) {
        Map<String, String> context = MDC.getCopyOfContextMap();
        return () -> {
            if (context != null) {
                MDC.setContextMap(context);
            }
            try {
                runnable.run();
            } finally {
                MDC.clear();
            }
        };
    }
}

// ==========================================
// Notification Event Logging
// ==========================================
@Slf4j
@Component
public class NotificationLogger {

    public void logNotificationCreated(Notification notification) {
        log.info("Notification created: id={}, channel={}, recipient={}, priority={}",
            notification.getId(),
            notification.getChannel(),
            maskEmail(notification.getRecipientEmail()),
            notification.getPriority());
    }

    public void logNotificationSent(Notification notification, String provider, long latencyMs) {
        log.info("Notification sent: id={}, channel={}, provider={}, latency_ms={}",
            notification.getId(),
            notification.getChannel(),
            provider,
            latencyMs);
    }

    public void logNotificationFailed(Notification notification, String provider, Exception e) {
        log.error("Notification failed: id={}, channel={}, provider={}, error={}, message={}",
            notification.getId(),
            notification.getChannel(),
            provider,
            e.getClass().getSimpleName(),
            e.getMessage());
    }

    public void logRetryScheduled(Notification notification, int attempt, LocalDateTime nextRetry) {
        log.warn("Notification retry scheduled: id={}, attempt={}, next_retry={}",
            notification.getId(),
            attempt,
            nextRetry);
    }

    public void logDeadLettered(Notification notification, String reason) {
        log.error("Notification dead-lettered: id={}, reason={}",
            notification.getId(),
            reason);
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        String[] parts = email.split("@");
        String local = parts[0];
        String masked = local.length() > 2
            ? local.substring(0, 2) + "***"
            : "***";
        return masked + "@" + parts[1];
    }
}

// ==========================================
// Audit Logging for Compliance
// ==========================================
@Slf4j
@Component
public class AuditLogger {

    private static final Logger auditLog = LoggerFactory.getLogger("AUDIT");

    public void logUserOptOut(String userId, String channel) {
        auditLog.info("USER_OPT_OUT: userId={}, channel={}, timestamp={}",
            userId, channel, Instant.now());
    }

    public void logConsentChange(String userId, String consentType, boolean granted) {
        auditLog.info("CONSENT_CHANGE: userId={}, type={}, granted={}, timestamp={}",
            userId, consentType, granted, Instant.now());
    }

    public void logDataAccess(String userId, String accessor, String dataType) {
        auditLog.info("DATA_ACCESS: userId={}, accessor={}, dataType={}, timestamp={}",
            userId, accessor, dataType, Instant.now());
    }
}
```

### 3.4 Log Aggregation with Fluent Bit

```yaml
# fluent-bit.conf
[SERVICE]
    Flush         5
    Daemon        Off
    Log_Level     info
    Parsers_File  parsers.conf

[INPUT]
    Name              tail
    Path              /var/log/app/*.log
    Parser            json
    Tag               app.logs
    Refresh_Interval  5
    Mem_Buf_Limit     50MB

[FILTER]
    Name    modify
    Match   app.logs
    Add     cluster ${CLUSTER_NAME}
    Add     namespace ${NAMESPACE}

[OUTPUT]
    Name            es
    Match           app.logs
    Host            elasticsearch
    Port            9200
    Index           notifications-logs
    Type            _doc
    Logstash_Format On
    Logstash_Prefix notifications
    Retry_Limit     5
```

---

## 4. Distributed Tracing

### 4.1 Trace Context Flow

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                              Trace: abc-123                                  │
│                                                                              │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │ Span 1: HTTP POST /api/v1/notifications                              │   │
│  │ Duration: 45ms                                                       │   │
│  │ Service: api-gateway                                                 │   │
│  └──────────────────────────────┬──────────────────────────────────────┘   │
│                                 │                                           │
│  ┌──────────────────────────────▼──────────────────────────────────────┐   │
│  │ Span 2: NotificationService.create()                                 │   │
│  │ Duration: 12ms                                                       │   │
│  │ Service: notification-service                                        │   │
│  └──────────────────────────────┬──────────────────────────────────────┘   │
│                                 │                                           │
│  ┌──────────────────────────────▼──────────────────────────────────────┐   │
│  │ Span 3: RabbitMQ Publish                                             │   │
│  │ Duration: 3ms                                                        │   │
│  │ Queue: email.send.queue                                              │   │
│  └──────────────────────────────┬──────────────────────────────────────┘   │
│                                 │                                           │
│                            (async)                                          │
│                                 │                                           │
│  ┌──────────────────────────────▼──────────────────────────────────────┐   │
│  │ Span 4: EmailSenderWorker.process()                                  │   │
│  │ Duration: 230ms                                                      │   │
│  │ Service: email-worker                                                │   │
│  │ ┌────────────────────────────────────────────────────────────────┐  │   │
│  │ │ Span 5: SendGrid API Call                                      │  │   │
│  │ │ Duration: 180ms                                                 │  │   │
│  │ │ Provider: sendgrid                                              │  │   │
│  │ └────────────────────────────────────────────────────────────────┘  │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 4.2 OpenTelemetry Implementation

```java
// application.yaml
/*
management:
  tracing:
    sampling:
      probability: 1.0  # 100% in dev, lower in production
    propagation:
      type: w3c

otel:
  exporter:
    otlp:
      endpoint: http://jaeger:4317
  service:
    name: ${spring.application.name}
  resource:
    attributes:
      deployment.environment: ${ENVIRONMENT:dev}
*/

// ==========================================
// TracingConfig.java
// ==========================================
@Configuration
public class TracingConfig {

    @Bean
    public ObservationRegistry observationRegistry() {
        return ObservationRegistry.create();
    }
}

// ==========================================
// Custom Span Annotations
// ==========================================
@Service
@Slf4j
public class NotificationService {

    private final Tracer tracer;

    @Observed(name = "notification.create",
              contextualName = "create-notification")
    public Notification createNotification(CreateNotificationRequest request) {
        // Automatic span created by @Observed
        return processNotification(request);
    }

    // Manual span creation for more control
    public void processWithCustomSpan(NotificationMessage message) {
        Span span = tracer.spanBuilder("process-notification")
            .setAttribute("notification.id", message.getNotificationId())
            .setAttribute("notification.channel", message.getChannel().name())
            .setAttribute("notification.priority", message.getPriority().name())
            .startSpan();

        try (Scope scope = span.makeCurrent()) {
            // Process notification
            sendToProvider(message);

            span.setAttribute("notification.status", "SENT");
            span.setStatus(StatusCode.OK);

        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, e.getMessage());
            throw e;

        } finally {
            span.end();
        }
    }
}

// ==========================================
// RabbitMQ Trace Propagation
// ==========================================
@Configuration
public class RabbitMQTracingConfig {

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         Tracer tracer) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);

        // Add trace context to message headers
        template.setBeforePublishPostProcessors(message -> {
            Span currentSpan = Span.current();
            if (currentSpan != null) {
                SpanContext context = currentSpan.getSpanContext();
                message.getMessageProperties().setHeader("traceparent",
                    String.format("00-%s-%s-01",
                        context.getTraceId(),
                        context.getSpanId()));
            }
            return message;
        });

        return template;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            Tracer tracer) {

        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);

        // Extract trace context from message headers
        factory.setAfterReceivePostProcessors(message -> {
            String traceparent = message.getMessageProperties()
                .getHeader("traceparent");
            if (traceparent != null) {
                // Parse and set context
                MDC.put("traceId", extractTraceId(traceparent));
            }
            return message;
        });

        return factory;
    }
}
```

---

## 5. Grafana Dashboards

### 5.1 Executive Dashboard (Overview)

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                    Notification Service - Executive View                     │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐    │
│  │  Total Sent  │  │   Success    │  │   Failed     │  │   In Queue   │    │
│  │    Today     │  │    Rate      │  │    Today     │  │    Now       │    │
│  │   125,432    │  │   99.2%      │  │    1,024     │  │    3,421     │    │
│  │   ▲ 12%      │  │   ▲ 0.3%     │  │   ▼ 5%       │  │   ▼ 15%      │    │
│  └──────────────┘  └──────────────┘  └──────────────┘  └──────────────┘    │
│                                                                              │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │                    Notifications Over Time (24h)                     │   │
│  │  ████                                                                │   │
│  │  ████ ████                              ████                         │   │
│  │  ████ ████ ████                    ████ ████                         │   │
│  │  ████ ████ ████ ████          ████ ████ ████ ████                   │   │
│  │  ──────────────────────────────────────────────────────────────────  │   │
│  │  00:00    04:00    08:00    12:00    16:00    20:00    24:00        │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                                                              │
│  ┌────────────────────────────┐  ┌────────────────────────────────────┐   │
│  │   Channel Distribution     │  │      Provider Status               │   │
│  │                            │  │                                    │   │
│  │   EMAIL  ████████░ 65%     │  │   SendGrid    ● Healthy  99.9%    │   │
│  │   SMS    ████░░░░░ 20%     │  │   Twilio      ● Healthy  99.7%    │   │
│  │   PUSH   ██░░░░░░░ 10%     │  │   FCM         ● Healthy  100%     │   │
│  │   INAPP  █░░░░░░░░  5%     │  │   APNS        ● Degraded 95.2%    │   │
│  └────────────────────────────┘  └────────────────────────────────────┘   │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 5.2 Operations Dashboard (Detailed)

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                   Notification Service - Operations View                     │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │                      Send Latency (p95, p99)                         │   │
│  │    ms                                                                │   │
│  │   500 ┤                                                              │   │
│  │   400 ┤          ╭─╮                                                 │   │
│  │   300 ┤    ╭─────╯ ╰──╮         ╭─────╮                             │   │
│  │   200 ┤────╯          ╰─────────╯     ╰────── p99                   │   │
│  │   100 ┤──────────────────────────────────────── p95                 │   │
│  │     0 └──────────────────────────────────────────────────────────   │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                                                              │
│  ┌──────────────────────────────┐  ┌──────────────────────────────────┐   │
│  │      Queue Depths            │  │     Error Rate by Type            │   │
│  │                              │  │                                   │   │
│  │  email.send     ████ 2,341   │  │  TIMEOUT      ████░░░░ 45%       │   │
│  │  email.retry    ██░░    234  │  │  RATE_LIMIT   ██░░░░░░ 25%       │   │
│  │  sms.send       █░░░░    89  │  │  INVALID      █░░░░░░░ 15%       │   │
│  │  push.send      ███░  1,205  │  │  AUTH_FAIL    █░░░░░░░ 10%       │   │
│  │  dead_letter    ░░░░     12  │  │  OTHER        ░░░░░░░░  5%       │   │
│  └──────────────────────────────┘  └──────────────────────────────────┘   │
│                                                                              │
│  ┌──────────────────────────────┐  ┌──────────────────────────────────┐   │
│  │    Throughput (msg/sec)      │  │     Active Workers               │   │
│  │                              │  │                                   │   │
│  │  Current:  1,245 msg/s       │  │  email-worker:    8 / 10        │   │
│  │  Peak:     3,421 msg/s       │  │  sms-worker:      3 / 5         │   │
│  │  Average:    856 msg/s       │  │  push-worker:     5 / 10        │   │
│  │                              │  │  inapp-worker:    2 / 5         │   │
│  │  ▓▓▓▓▓▓▓▓▓▓░░░░░░░░░░       │  │                                   │   │
│  │  0        2000       4000    │  │  Total: 18 / 30 workers          │   │
│  └──────────────────────────────┘  └──────────────────────────────────┘   │
│                                                                              │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │                     Recent Errors (Last 1h)                          │   │
│  │                                                                      │   │
│  │  10:45:23  ERROR  Provider timeout: SendGrid (notif-abc123)         │   │
│  │  10:44:12  WARN   Rate limit hit: Twilio (campaign-456)             │   │
│  │  10:43:55  ERROR  Invalid recipient: user@invalid                   │   │
│  │  10:42:01  ERROR  Provider timeout: SendGrid (notif-def456)         │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 5.3 Grafana Dashboard JSON (Prometheus Queries)

```json
{
  "dashboard": {
    "title": "Notification Service",
    "panels": [
      {
        "title": "Total Notifications Sent",
        "type": "stat",
        "targets": [
          {
            "expr": "sum(increase(notification_sent_total[24h]))",
            "legendFormat": "Total Sent"
          }
        ]
      },
      {
        "title": "Success Rate",
        "type": "gauge",
        "targets": [
          {
            "expr": "sum(rate(notification_sent_total[5m])) / (sum(rate(notification_sent_total[5m])) + sum(rate(notification_failed_total[5m]))) * 100",
            "legendFormat": "Success %"
          }
        ]
      },
      {
        "title": "Send Latency Percentiles",
        "type": "timeseries",
        "targets": [
          {
            "expr": "histogram_quantile(0.95, sum(rate(notification_send_duration_seconds_bucket[5m])) by (le, channel))",
            "legendFormat": "p95 - {{channel}}"
          },
          {
            "expr": "histogram_quantile(0.99, sum(rate(notification_send_duration_seconds_bucket[5m])) by (le, channel))",
            "legendFormat": "p99 - {{channel}}"
          }
        ]
      },
      {
        "title": "Notifications by Channel",
        "type": "piechart",
        "targets": [
          {
            "expr": "sum(increase(notification_sent_total[24h])) by (channel)",
            "legendFormat": "{{channel}}"
          }
        ]
      },
      {
        "title": "Queue Depth",
        "type": "timeseries",
        "targets": [
          {
            "expr": "rabbitmq_queue_messages{queue=~\".*send.*\"}",
            "legendFormat": "{{queue}}"
          }
        ]
      },
      {
        "title": "Error Rate by Type",
        "type": "timeseries",
        "targets": [
          {
            "expr": "sum(rate(notification_failed_total[5m])) by (error_type)",
            "legendFormat": "{{error_type}}"
          }
        ]
      },
      {
        "title": "Provider Response Time",
        "type": "timeseries",
        "targets": [
          {
            "expr": "histogram_quantile(0.95, sum(rate(provider_response_duration_seconds_bucket[5m])) by (le, provider))",
            "legendFormat": "{{provider}} p95"
          }
        ]
      },
      {
        "title": "Throughput",
        "type": "stat",
        "targets": [
          {
            "expr": "sum(rate(notification_sent_total[1m]))",
            "legendFormat": "msg/sec"
          }
        ]
      }
    ]
  }
}
```

---

## 6. Alerting Rules

### 6.1 Prometheus Alert Rules

```yaml
# prometheus-alerts.yaml
groups:
  - name: notification-service-alerts
    rules:
      # ==========================================
      # Critical Alerts
      # ==========================================
      - alert: NotificationServiceDown
        expr: up{job="notification-service"} == 0
        for: 1m
        labels:
          severity: critical
        annotations:
          summary: "Notification service is down"
          description: "Instance {{ $labels.instance }} has been down for more than 1 minute"

      - alert: HighFailureRate
        expr: |
          sum(rate(notification_failed_total[5m])) /
          (sum(rate(notification_sent_total[5m])) + sum(rate(notification_failed_total[5m]))) > 0.05
        for: 5m
        labels:
          severity: critical
        annotations:
          summary: "High notification failure rate"
          description: "Failure rate is {{ $value | humanizePercentage }} (threshold: 5%)"

      - alert: QueueBacklogCritical
        expr: rabbitmq_queue_messages{queue=~".*send.*"} > 10000
        for: 5m
        labels:
          severity: critical
        annotations:
          summary: "Critical queue backlog"
          description: "Queue {{ $labels.queue }} has {{ $value }} messages"

      # ==========================================
      # Warning Alerts
      # ==========================================
      - alert: HighLatency
        expr: |
          histogram_quantile(0.95, sum(rate(notification_send_duration_seconds_bucket[5m])) by (le, channel)) > 5
        for: 10m
        labels:
          severity: warning
        annotations:
          summary: "High notification latency"
          description: "P95 latency for {{ $labels.channel }} is {{ $value }}s"

      - alert: QueueBacklogWarning
        expr: rabbitmq_queue_messages{queue=~".*send.*"} > 5000
        for: 10m
        labels:
          severity: warning
        annotations:
          summary: "Queue backlog growing"
          description: "Queue {{ $labels.queue }} has {{ $value }} messages"

      - alert: ProviderDegraded
        expr: |
          sum(rate(provider_requests_total{status_code!="200"}[5m])) by (provider) /
          sum(rate(provider_requests_total[5m])) by (provider) > 0.1
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "Provider {{ $labels.provider }} degraded"
          description: "Error rate is {{ $value | humanizePercentage }}"

      - alert: DeadLetterQueueGrowing
        expr: increase(rabbitmq_queue_messages{queue="dead_letter"}[1h]) > 100
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "Dead letter queue growing"
          description: "{{ $value }} messages added to DLQ in last hour"

      - alert: HighRetryRate
        expr: |
          sum(rate(notification_retry_total[5m])) /
          sum(rate(notification_sent_total[5m])) > 0.1
        for: 10m
        labels:
          severity: warning
        annotations:
          summary: "High retry rate"
          description: "Retry rate is {{ $value | humanizePercentage }}"

      # ==========================================
      # Resource Alerts
      # ==========================================
      - alert: HighMemoryUsage
        expr: |
          jvm_memory_used_bytes{area="heap"} /
          jvm_memory_max_bytes{area="heap"} > 0.9
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "High JVM memory usage"
          description: "Heap usage is {{ $value | humanizePercentage }}"

      - alert: HighCPUUsage
        expr: process_cpu_usage > 0.8
        for: 10m
        labels:
          severity: warning
        annotations:
          summary: "High CPU usage"
          description: "CPU usage is {{ $value | humanizePercentage }}"

      - alert: DatabaseConnectionPoolExhausted
        expr: hikaricp_connections_active / hikaricp_connections_max > 0.9
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "Database connection pool nearly exhausted"
          description: "{{ $value | humanizePercentage }} of connections in use"
```

### 6.2 Alertmanager Configuration

```yaml
# alertmanager.yaml
global:
  resolve_timeout: 5m
  slack_api_url: 'https://hooks.slack.com/services/xxx/yyy/zzz'

route:
  group_by: ['alertname', 'severity']
  group_wait: 30s
  group_interval: 5m
  repeat_interval: 4h
  receiver: 'default-receiver'
  routes:
    - match:
        severity: critical
      receiver: 'critical-receiver'
      continue: true
    - match:
        severity: warning
      receiver: 'warning-receiver'

receivers:
  - name: 'default-receiver'
    slack_configs:
      - channel: '#alerts'
        send_resolved: true

  - name: 'critical-receiver'
    slack_configs:
      - channel: '#alerts-critical'
        send_resolved: true
    pagerduty_configs:
      - service_key: '<pagerduty-key>'
    email_configs:
      - to: 'oncall@company.com'
        send_resolved: true

  - name: 'warning-receiver'
    slack_configs:
      - channel: '#alerts-warning'
        send_resolved: true

templates:
  - '/etc/alertmanager/templates/*.tmpl'
```

---

## 7. Health Checks

### 7.1 Application Health Endpoints

```java
// ==========================================
// Custom Health Indicators
// ==========================================
@Component
public class RabbitMQHealthIndicator implements HealthIndicator {

    private final RabbitTemplate rabbitTemplate;

    @Override
    public Health health() {
        try {
            rabbitTemplate.execute(channel -> {
                channel.queueDeclarePassive("email.send");
                return null;
            });
            return Health.up()
                .withDetail("connection", "established")
                .build();
        } catch (Exception e) {
            return Health.down()
                .withDetail("error", e.getMessage())
                .build();
        }
    }
}

@Component
public class EmailProviderHealthIndicator implements HealthIndicator {

    private final EmailProviderFactory providerFactory;

    @Override
    public Health health() {
        Map<String, Object> details = new HashMap<>();
        boolean allHealthy = true;

        for (EmailProvider provider : providerFactory.getAllProviders()) {
            try {
                boolean healthy = provider.healthCheck();
                details.put(provider.getName(), healthy ? "UP" : "DOWN");
                if (!healthy) allHealthy = false;
            } catch (Exception e) {
                details.put(provider.getName(), "ERROR: " + e.getMessage());
                allHealthy = false;
            }
        }

        return allHealthy
            ? Health.up().withDetails(details).build()
            : Health.down().withDetails(details).build();
    }
}

// ==========================================
// Readiness & Liveness Probes
// ==========================================
@Component
public class ReadinessHealthIndicator implements HealthIndicator {

    private final DataSource dataSource;
    private final RabbitTemplate rabbitTemplate;

    @Override
    public Health health() {
        // Check if service can handle requests
        try {
            // DB connection
            try (Connection conn = dataSource.getConnection()) {
                conn.isValid(1);
            }

            // RabbitMQ connection
            rabbitTemplate.execute(channel -> null);

            return Health.up().build();
        } catch (Exception e) {
            return Health.down()
                .withException(e)
                .build();
        }
    }
}

// application.yaml
/*
management:
  endpoint:
    health:
      show-details: always
      probes:
        enabled: true
      group:
        liveness:
          include: livenessState
        readiness:
          include: readinessState, db, rabbit, emailProviders
  health:
    livenessstate:
      enabled: true
    readinessstate:
      enabled: true
*/
```

### 7.2 Kubernetes Probes

```yaml
# kubernetes deployment
spec:
  containers:
    - name: notification-service
      livenessProbe:
        httpGet:
          path: /actuator/health/liveness
          port: 8080
        initialDelaySeconds: 30
        periodSeconds: 10
        failureThreshold: 3

      readinessProbe:
        httpGet:
          path: /actuator/health/readiness
          port: 8080
        initialDelaySeconds: 10
        periodSeconds: 5
        failureThreshold: 3

      startupProbe:
        httpGet:
          path: /actuator/health
          port: 8080
        initialDelaySeconds: 10
        periodSeconds: 5
        failureThreshold: 30
```

---

## 8. Performance Testing & Benchmarking

### 8.1 Load Testing Script (k6)

```javascript
// load-test.js
import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';

const errorRate = new Rate('errors');
const sendLatency = new Trend('send_latency');

export const options = {
    stages: [
        { duration: '2m', target: 100 },  // Ramp up
        { duration: '5m', target: 100 },  // Stay at 100 users
        { duration: '2m', target: 200 },  // Ramp up more
        { duration: '5m', target: 200 },  // Stay at 200 users
        { duration: '2m', target: 0 },    // Ramp down
    ],
    thresholds: {
        'http_req_duration': ['p(95)<500'],  // 95% under 500ms
        'errors': ['rate<0.01'],              // Error rate under 1%
    },
};

export default function() {
    const payload = JSON.stringify({
        recipientEmail: `test-${__VU}-${__ITER}@example.com`,
        templateCode: 'WELCOME',
        templateData: {
            name: 'Test User',
            company: 'Test Company'
        },
        channels: ['EMAIL'],
        priority: 'MEDIUM'
    });

    const params = {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': 'Bearer ' + __ENV.AUTH_TOKEN
        },
    };

    const startTime = Date.now();
    const res = http.post(
        'http://localhost:8080/api/v1/notifications',
        payload,
        params
    );
    const duration = Date.now() - startTime;

    sendLatency.add(duration);

    const success = check(res, {
        'status is 202': (r) => r.status === 202,
        'has notification id': (r) => r.json('data.id') !== undefined,
    });

    errorRate.add(!success);

    sleep(1);
}

// Run: k6 run --env AUTH_TOKEN=xxx load-test.js
```

### 8.2 Benchmark Metrics to Track

```markdown
## Performance Benchmarks

### Throughput
- Target: 1,000 notifications/second
- Peak: 5,000 notifications/second
- Sustained: 500 notifications/second (24h)

### Latency
| Metric | Target | Maximum |
|--------|--------|---------|
| API Response (p50) | < 50ms | 100ms |
| API Response (p95) | < 200ms | 500ms |
| API Response (p99) | < 500ms | 1s |
| End-to-end Email (p50) | < 5s | 30s |
| End-to-end Email (p95) | < 15s | 60s |

### Availability
- Target SLA: 99.9% uptime
- Maximum downtime: 8.76 hours/year
- Recovery Time Objective (RTO): 15 minutes
- Recovery Point Objective (RPO): 1 minute

### Queue Performance
- Maximum queue depth: 100,000 messages
- Queue processing time: < 5 minutes (95%)
- Dead letter rate: < 0.1%
```

---

## 9. Implementation Roadmap

### Phase 1: Foundation (Week 1-2)
- [ ] Add Micrometer dependencies
- [ ] Implement basic metrics (counters, timers)
- [ ] Setup Prometheus endpoint
- [ ] Configure structured logging (JSON)
- [ ] Basic health checks

### Phase 2: Metrics & Dashboards (Week 3-4)
- [ ] Implement all business metrics
- [ ] Implement provider metrics
- [ ] Setup Prometheus server
- [ ] Create Grafana dashboards
- [ ] Import existing metrics

### Phase 3: Alerting (Week 5)
- [ ] Define alert rules
- [ ] Setup Alertmanager
- [ ] Configure Slack/PagerDuty integration
- [ ] Test alert routing
- [ ] Document runbooks

### Phase 4: Tracing & Logging (Week 6-7)
- [ ] Implement OpenTelemetry
- [ ] Setup Jaeger
- [ ] Add trace propagation to queues
- [ ] Setup ELK/Loki for logs
- [ ] Create log dashboards

### Phase 5: Performance Testing (Week 8)
- [ ] Create load test scripts
- [ ] Run baseline benchmarks
- [ ] Identify bottlenecks
- [ ] Optimize performance
- [ ] Document SLAs

---

## 10. Quick Start Commands

```bash
# Start monitoring stack with Docker Compose
docker-compose -f docker-compose.monitoring.yml up -d

# View Prometheus targets
open http://localhost:9090/targets

# View Grafana dashboards
open http://localhost:3000  # admin/admin

# View Jaeger traces
open http://localhost:16686

# View application metrics
curl http://localhost:8080/actuator/prometheus

# View application health
curl http://localhost:8080/actuator/health

# Run load test
k6 run --env AUTH_TOKEN=xxx load-test.js
```

---

## 11. Docker Compose for Monitoring Stack

```yaml
# docker-compose.monitoring.yml
version: '3.8'

services:
  prometheus:
    image: prom/prometheus:latest
    ports:
      - "9090:9090"
    volumes:
      - ./prometheus.yml:/etc/prometheus/prometheus.yml
      - ./prometheus-alerts.yaml:/etc/prometheus/alerts.yaml
      - prometheus_data:/prometheus
    command:
      - '--config.file=/etc/prometheus/prometheus.yml'
      - '--storage.tsdb.path=/prometheus'
      - '--web.enable-lifecycle'

  grafana:
    image: grafana/grafana:latest
    ports:
      - "3000:3000"
    volumes:
      - grafana_data:/var/lib/grafana
      - ./grafana/dashboards:/etc/grafana/provisioning/dashboards
      - ./grafana/datasources:/etc/grafana/provisioning/datasources
    environment:
      - GF_SECURITY_ADMIN_PASSWORD=admin
      - GF_USERS_ALLOW_SIGN_UP=false

  alertmanager:
    image: prom/alertmanager:latest
    ports:
      - "9093:9093"
    volumes:
      - ./alertmanager.yaml:/etc/alertmanager/alertmanager.yaml

  jaeger:
    image: jaegertracing/all-in-one:latest
    ports:
      - "16686:16686"  # UI
      - "4317:4317"    # OTLP gRPC
      - "4318:4318"    # OTLP HTTP

  elasticsearch:
    image: docker.elastic.co/elasticsearch/elasticsearch:8.11.0
    environment:
      - discovery.type=single-node
      - xpack.security.enabled=false
    ports:
      - "9200:9200"
    volumes:
      - es_data:/usr/share/elasticsearch/data

  kibana:
    image: docker.elastic.co/kibana/kibana:8.11.0
    ports:
      - "5601:5601"
    environment:
      - ELASTICSEARCH_HOSTS=http://elasticsearch:9200

volumes:
  prometheus_data:
  grafana_data:
  es_data:
```

---

## Summary

| Component | Tool | Purpose |
|-----------|------|---------|
| Metrics | Micrometer + Prometheus | Business & system metrics |
| Dashboards | Grafana | Visualization & alerting |
| Logs | Logback + ELK/Loki | Structured logging |
| Tracing | OpenTelemetry + Jaeger | Distributed tracing |
| Alerting | Alertmanager | Alert routing |
| Health | Spring Actuator | Health checks |
| Testing | k6 | Load testing |

Triển khai theo từng phase để đảm bảo hệ thống ổn định và có thể observe được toàn bộ luồng data.
