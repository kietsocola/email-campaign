# Email Campaign System - Kiến Trúc Hệ Thống

## Mục Lục
1. [Tổng Quan Hệ Thống](#1-tổng-quan-hệ-thống)
2. [Kiến Trúc Message Queue](#2-kiến-trúc-message-queue)
3. [Cơ Chế Fanout](#3-cơ-chế-fanout)
4. [Cơ Chế Gửi Email](#4-cơ-chế-gửi-email)
5. [Cơ Chế Retry & Error Handling](#5-cơ-chế-retry--error-handling)
6. [Rate Limiting](#6-rate-limiting)
7. [Cơ Chế Metrics](#7-cơ-chế-metrics)
8. [Cơ Chế Test](#8-cơ-chế-test)
9. [Các Vấn Đề Đã Giải Quyết](#9-các-vấn-đề-đã-giải-quyết)

---

## 1. Tổng Quan Hệ Thống

### 1.1 Kiến Trúc Tổng Thể

```
┌─────────────────┐     ┌─────────────────┐     ┌─────────────────┐
│   Frontend      │────▶│   Backend API   │────▶│   PostgreSQL    │
│   (Next.js)     │     │  (Spring Boot)  │     │   Database      │
└─────────────────┘     └────────┬────────┘     └─────────────────┘
                                 │
                                 ▼
                        ┌─────────────────┐
                        │    RabbitMQ     │
                        │  Message Broker │
                        └────────┬────────┘
                                 │
                    ┌────────────┼────────────┐
                    ▼            ▼            ▼
            ┌───────────┐ ┌───────────┐ ┌───────────┐
            │  Fanout   │ │   Email   │ │   Email   │
            │  Worker   │ │  Worker   │ │  Worker   │
            └───────────┘ │   (New)   │ │  (Retry)  │
                          └───────────┘ └───────────┘
                                 │
                                 ▼
                        ┌─────────────────┐
                        │  SMTP Provider  │
                        │ (Gmail/SendGrid)│
                        └─────────────────┘
```

### 1.2 Tech Stack

| Component | Technology | Lý do chọn |
|-----------|------------|------------|
| Frontend | Next.js 14 + TypeScript | Server-side rendering, type safety |
| Backend | Spring Boot 3.x | Enterprise-grade, robust ecosystem |
| Database | PostgreSQL | ACID compliance, reliable |
| Message Queue | RabbitMQ | Mature, reliable, supports DLQ |
| Metrics | Micrometer + Prometheus | Industry standard, Spring integration |

---

## 2. Kiến Trúc Message Queue

### 2.1 Topology

```
                              ┌─────────────────────────────────┐
                              │       email_exchange            │
                              │         (Topic)                 │
                              └──────────────┬──────────────────┘
                                             │
              ┌──────────────────────────────┼──────────────────────────────┐
              │                              │                              │
              ▼                              ▼                              ▼
    ┌─────────────────┐          ┌─────────────────┐          ┌─────────────────┐
    │ campaign.created│          │  email.send.new │          │ email.send.retry│
    │     Queue       │          │     Queue       │          │     Queue       │
    │  (concurrency   │          │  (concurrency   │          │  (concurrency   │
    │     2-5)        │          │     5-7)        │          │     2-3)        │
    └────────┬────────┘          └────────┬────────┘          └────────┬────────┘
             │                            │                            │
             ▼                            ▼                            ▼
    ┌─────────────────┐          ┌─────────────────┐          ┌─────────────────┐
    │  FanoutWorker   │          │EmailSenderWorker│          │EmailSenderWorker│
    └─────────────────┘          └─────────────────┘          └─────────────────┘
                                          │
                                          ▼ (on failure)
                              ┌─────────────────────────────┐
                              │     email.dead_letter       │
                              │          (DLQ)              │
                              └─────────────────────────────┘
```

### 2.2 Tại Sao Tách Riêng Queue New và Retry?

**Vấn đề với single queue:**
- Email mới và email retry cạnh tranh tài nguyên
- Retry storm có thể block email mới
- Không thể scale độc lập

**Giải pháp - Tách 2 queue:**

| Queue | Concurrency | Mục đích |
|-------|-------------|----------|
| `email.send.new` | 5-7 workers | Xử lý email mới, throughput cao |
| `email.send.retry` | 2-3 workers | Xử lý retry, tránh overwhelm system |

```java
// EmailSenderWorker.java
@RabbitListener(
    queues = "${rabbitmq.queues.email-send-new:email.send.new}",
    concurrency = "5-7"  // Nhiều worker cho email mới
)
public void sendNewEmail(EmailQueueMessage msg) { ... }

@RabbitListener(
    queues = "${rabbitmq.queues.email-send-retry:email.send.retry}",
    concurrency = "2-3"  // Ít worker cho retry
)
public void sendRetryEmail(EmailQueueMessage msg) { ... }
```

### 2.3 Dead Letter Queue (DLQ)

**Mục đích:** Lưu trữ email thất bại vĩnh viễn để phân tích sau

**Khi nào email vào DLQ:**
1. Lỗi PERMANENT (email không tồn tại, bị block)
2. Vượt quá max retries (mặc định 3 lần)

```java
// Gửi vào DLQ
rabbitTemplate.convertAndSend(emailExchange, "email.failed", msg);
```

---

## 3. Cơ Chế Fanout

### 3.1 Flow Diagram

```
┌─────────────┐     ┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│  Campaign   │────▶│  Database   │────▶│  RabbitMQ   │────▶│ email.send  │
│  Created    │     │ EmailLogs   │     │  campaign.  │     │    .new     │
│             │     │  (PENDING)  │     │  created    │     │   Queue     │
└─────────────┘     └─────────────┘     └─────────────┘     └─────────────┘
                                              │
                                              ▼
                                    ┌─────────────────┐
                                    │  FanoutWorker   │
                                    │  - Batch 100    │
                                    │  - Pacing       │
                                    │  - Mark QUEUED  │
                                    └─────────────────┘
```

### 3.2 Batch Processing với Pagination

**Vấn đề:** Campaign có thể có 500,000 email, không thể load tất cả vào memory

**Giải pháp:** Batch processing với page size = 100

```java
// FanoutWorker.java
@Value("${app.fanout.batch-size:100}")
private int batchSize;

public void handleCampaignCreated(CampaignMessage campaignMessage) {
    // QUAN TRỌNG: Luôn query page 0
    Pageable pageable = PageRequest.of(0, batchSize);

    do {
        Slice<EmailLogResponse> slice = emailLogService
            .getEmailLogsByCampaignSlice(campaignId, pageable);

        // Mark as QUEUED TRƯỚC khi gửi vào queue
        emailLogService.markAsQueued(
            slice.getContent().stream().map(EmailLogResponse::getId).toList()
        );

        // Gửi vào queue
        for (EmailLogResponse emailLog : slice.getContent()) {
            rabbitTemplate.convertAndSend(emailExchange, "email.send.new", msg);
        }

    } while (currentBatchSize == batchSize);
}
```

### 3.3 Tại Sao Luôn Query Page 0?

**Vấn đề ban đầu:**
```java
// SAI - Gây skip email
pageable = slice.nextPageable(); // page 0 → page 1 → page 2...
```

**Nguyên nhân:**
- Query page 0: emails 1-100 (PENDING)
- Mark as QUEUED: emails 1-100 → QUEUED
- Query page 1: NHƯNG emails 101-200 đã trở thành 1-100 (vì 1-100 đã không còn PENDING)
- **Kết quả: Skip emails 101-200!**

**Giải pháp:**
```java
// ĐÚNG - Luôn query page 0
Pageable pageable = PageRequest.of(0, batchSize); // Không thay đổi
```

### 3.4 Pacing - Kiểm Soát Tốc Độ Fanout

**Vấn đề:** Không có pacing
- 500k emails pushed vào queue trong vài giây
- Queue spike đột ngột
- Workers scale quá nhanh → SMTP overwhelmed

**Giải pháp:** FanoutPacingService

```java
// FanoutPacingService.java
@Service
public class FanoutPacingService {
    private final RateLimiter rateLimiter;

    public FanoutPacingService(
        @Value("${app.fanout.rate-per-second:1000}") int ratePerSecond
    ) {
        this.rateLimiter = RateLimiter.create(ratePerSecond);
    }

    public void acquireBatch(int batchSize) {
        if (pacingEnabled) {
            rateLimiter.acquire(batchSize); // Block until permits available
        }
    }
}
```

**Kết quả:**
- Controlled push rate: 1000 emails/second
- Smooth queue depth
- Gradual worker scaling
- Stable SMTP load

---

## 4. Cơ Chế Gửi Email

### 4.1 Email Status Flow

```
┌──────────┐     ┌──────────┐     ┌──────────┐     ┌──────────┐
│ PENDING  │────▶│  QUEUED  │────▶│  SENT    │     │  FAILED  │
└──────────┘     └──────────┘     └──────────┘     └──────────┘
                       │                                 ▲
                       │          ┌──────────┐           │
                       └─────────▶│ RETRYING │───────────┘
                                  └──────────┘
```

| Status | Mô tả |
|--------|-------|
| PENDING | Email mới tạo, chưa vào queue |
| QUEUED | Đã đưa vào RabbitMQ queue |
| RETRYING | Đang trong quá trình retry |
| SENT | Gửi thành công |
| FAILED | Thất bại vĩnh viễn |

### 4.2 EmailSenderWorker Flow

```java
private void processEmail(EmailQueueMessage msg, boolean isRetry) {
    // 1. Load EmailLog từ database
    EmailLog emailLog = emailLogRepository.findById(msg.getEmailLogId()).orElse(null);

    // 2. Validate status (chỉ xử lý PENDING, QUEUED, RETRYING)
    if (!isValidStatus(emailLog.getStatus())) return;

    // 3. Apply rate limiting
    globalRateLimiterService.acquire();      // Global limit
    rateLimiterService.acquire(campaignId);  // Per-campaign limit

    // 4. Build và gửi email
    EmailMessage emailMessage = EmailMessage.builder()
        .to(msg.getRecipientEmail())
        .from(fromAddress)
        .subject(msg.getSubject())
        .htmlBody(msg.getHtmlBody())
        .build();

    String messageId = emailProvider.send(emailMessage);

    // 5. Update status và metrics
    emailLog.markAsSent(messageId);
    campaignStatsService.incrementSentCount(campaignId);
}
```

### 4.3 Tại Sao Dùng CampaignStatsService Riêng?

**Vấn đề - Spring AOP Self-Invocation:**

```java
// SAI - @Transactional không hoạt động
@Service
public class EmailSenderWorker {
    @Transactional
    public void incrementSentCount(Long campaignId) {
        // Method này được gọi từ trong cùng class
        // Spring AOP proxy không intercept → @Transactional KHÔNG hoạt động!
    }

    public void processEmail() {
        // Gọi method trong cùng class
        incrementSentCount(campaignId); // Transaction KHÔNG được apply!
    }
}
```

**Giải pháp - Tách ra service riêng:**

```java
// ĐÚNG - Tạo service riêng
@Service
public class CampaignStatsService {
    @Transactional
    public void incrementSentCount(Long campaignId) {
        campaignRepository.incrementSentCount(campaignId);
        campaignRepository.markAsCompletedIfDone(campaignId);
    }
}

// EmailSenderWorker inject và gọi
private final CampaignStatsService campaignStatsService;

public void processEmail() {
    campaignStatsService.incrementSentCount(campaignId); // Transaction HOẠT ĐỘNG!
}
```

### 4.4 Atomic Database Updates

**Vấn đề:** Race condition khi nhiều workers cùng update

```java
// SAI - Race condition
Campaign c = campaignRepository.findById(id);
c.setSentCount(c.getSentCount() + 1);  // Read-modify-write
campaignRepository.save(c);
```

**Giải pháp:** Atomic increment query

```java
// CampaignRepository.java
@Modifying
@Query("UPDATE Campaign c SET c.sentCount = c.sentCount + 1, " +
       "c.pendingCount = CASE WHEN c.pendingCount > 0 THEN c.pendingCount - 1 ELSE 0 END " +
       "WHERE c.id = :campaignId")
void incrementSentCount(@Param("campaignId") Long campaignId);
```

---

## 5. Cơ Chế Retry & Error Handling

### 5.1 Error Classification

```java
public enum ErrorType {
    PERMANENT,      // Không retry (email không tồn tại, blocked)
    TRANSIENT,      // Retry với backoff (timeout, connection error)
    RATE_LIMITED,   // Retry với delay dài hơn
    UNKNOWN         // Xử lý như TRANSIENT
}
```

**EmailErrorClassifier:**

```java
@Component
public class EmailErrorClassifier {

    public ErrorType classify(Exception e) {
        String message = e.getMessage().toLowerCase();

        // PERMANENT - Không retry
        if (message.contains("user unknown") ||
            message.contains("mailbox not found") ||
            message.contains("invalid recipient") ||
            message.contains("blocked") ||
            message.contains("spam")) {
            return ErrorType.PERMANENT;
        }

        // RATE_LIMITED - Retry với delay dài
        if (message.contains("rate limit") ||
            message.contains("too many") ||
            message.contains("throttl")) {
            return ErrorType.RATE_LIMITED;
        }

        // TRANSIENT - Retry bình thường
        if (message.contains("timeout") ||
            message.contains("connection") ||
            message.contains("temporary")) {
            return ErrorType.TRANSIENT;
        }

        return ErrorType.UNKNOWN;
    }
}
```

### 5.2 Retry Strategy

| Error Type | Retry? | Delay Strategy |
|------------|--------|----------------|
| PERMANENT | Không | → DLQ ngay |
| TRANSIENT | Có | Exponential backoff + jitter |
| RATE_LIMITED | Có | 2x normal delay |

### 5.3 Exponential Backoff + Jitter

**Tại sao cần Jitter?**

Không có jitter:
```
Worker 1: retry at 60s, 120s, 240s
Worker 2: retry at 60s, 120s, 240s
Worker 3: retry at 60s, 120s, 240s
→ Tất cả retry cùng lúc → "Retry Storm"!
```

Có jitter (±30%):
```
Worker 1: retry at 52s, 108s, 195s
Worker 2: retry at 71s, 135s, 280s
Worker 3: retry at 63s, 128s, 260s
→ Retries phân tán đều
```

**Implementation:**

```java
@Component
public class RetryDelayCalculator {

    @Value("${app.email.retry.base-delay-ms:60000}")
    private long baseDelayMs;          // 1 phút

    @Value("${app.email.retry.multiplier:2.0}")
    private double multiplier;         // x2 mỗi lần

    @Value("${app.email.retry.jitter-factor:0.3}")
    private double jitterFactor;       // ±30%

    @Value("${app.email.retry.max-delay-ms:3600000}")
    private long maxDelayMs;           // Max 1 giờ

    public long calculateDelay(int retryCount) {
        // Exponential: base * multiplier^(retryCount-1)
        long delay = (long) (baseDelayMs * Math.pow(multiplier, retryCount - 1));
        delay = Math.min(delay, maxDelayMs);

        // Add jitter: delay * (1 ± jitterFactor)
        double jitter = 1 + (random.nextDouble() * 2 - 1) * jitterFactor;
        return (long) (delay * jitter);
    }

    public long calculateRateLimitDelay(int retryCount) {
        return calculateDelay(retryCount) * 2; // 2x delay cho rate limit
    }
}
```

**Ví dụ với config mặc định:**

| Retry # | Base Delay | With Jitter (±30%) |
|---------|------------|-------------------|
| 1 | 60s | 42s - 78s |
| 2 | 120s | 84s - 156s |
| 3 | 240s | 168s - 312s |

---

## 6. Rate Limiting

### 6.1 Hai Tầng Rate Limiting

```
                    ┌─────────────────────────┐
                    │  Global Rate Limiter    │
                    │  (6000 emails/minute)   │
                    │  Bảo vệ SMTP server     │
                    └───────────┬─────────────┘
                                │
              ┌─────────────────┼─────────────────┐
              ▼                 ▼                 ▼
    ┌─────────────────┐ ┌─────────────────┐ ┌─────────────────┐
    │ Campaign Rate   │ │ Campaign Rate   │ │ Campaign Rate   │
    │   Limiter #1    │ │   Limiter #2    │ │   Limiter #N    │
    │ (per-campaign)  │ │ (per-campaign)  │ │ (per-campaign)  │
    └─────────────────┘ └─────────────────┘ └─────────────────┘
```

### 6.2 Global Rate Limiter

**Mục đích:** Bảo vệ SMTP infrastructure khỏi bị overwhelmed

```java
@Service
public class GlobalRateLimiterService {

    private final RateLimiter rateLimiter;

    public GlobalRateLimiterService(
        @Value("${app.email.global-rate-limit-per-minute:6000}") int ratePerMinute,
        @Value("${app.email.global-rate-limit-enabled:true}") boolean enabled
    ) {
        // Convert to per-second rate
        double ratePerSecond = ratePerMinute / 60.0;
        this.rateLimiter = RateLimiter.create(ratePerSecond);
    }

    public void acquire() {
        if (enabled) {
            rateLimiter.acquire(); // Blocks until permit available
        }
    }
}
```

### 6.3 Per-Campaign Rate Limiter

**Mục đích:** Ngăn một campaign "chiếm hết" tài nguyên

```java
@Service
public class RateLimiterService {

    private final ConcurrentHashMap<Long, RateLimiter> limiters = new ConcurrentHashMap<>();

    public void acquire(Long campaignId) {
        RateLimiter limiter = limiters.computeIfAbsent(campaignId,
            id -> RateLimiter.create(defaultRatePerSecond));
        limiter.acquire();
    }
}
```

---

## 7. Cơ Chế Metrics

### 7.1 Metrics Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                     EmailCampaignMetrics                        │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐          │
│  │   Counters   │  │    Timers    │  │    Gauges    │          │
│  │ - sent       │  │ - smtp       │  │ - queueDepth │          │
│  │ - failed     │  │ - queueWait  │  │ - workers    │          │
│  │ - retried    │  │ - endToEnd   │  │              │          │
│  │ - fanout     │  │ - dbQuery    │  │              │          │
│  └──────────────┘  └──────────────┘  └──────────────┘          │
└────────────────────────────┬────────────────────────────────────┘
                             │
                             ▼
                    ┌─────────────────┐
                    │  MeterRegistry  │
                    │  (Micrometer)   │
                    └────────┬────────┘
                             │
              ┌──────────────┼──────────────┐
              ▼              ▼              ▼
    ┌─────────────────┐ ┌─────────────────┐ ┌─────────────────┐
    │   /actuator/    │ │   Prometheus    │ │ Performance API │
    │   metrics       │ │    Exporter     │ │ /api/v1/perf    │
    └─────────────────┘ └─────────────────┘ └─────────────────┘
```

### 7.2 Các Loại Metrics

#### 7.2.1 Counters (Đếm số lượng)

```java
// EmailCampaignMetrics.java
private final Counter sentCounter;
private final Counter failedCounter;
private final Counter retriedCounter;
private final Counter permanentFailedCounter;
private final Counter fanoutCounter;

public void recordSent() {
    sentCounter.increment();
}
```

#### 7.2.2 Timers (Đo thời gian)

```java
private final Timer smtpTimer;        // Thời gian gửi SMTP
private final Timer queueWaitTimer;   // Thời gian chờ trong queue
private final Timer endToEndTimer;    // Tổng thời gian từ queue → sent
private final Timer dbQueryTimer;     // Thời gian query database

public void recordSmtpSuccess(long durationMs) {
    smtpTimer.record(Duration.ofMillis(durationMs));
}
```

#### 7.2.3 Gauges (Giá trị hiện tại)

```java
private final AtomicInteger activeWorkers = new AtomicInteger(0);
private final AtomicLong currentQueueDepth = new AtomicLong(0);

// Tự động register với MeterRegistry
Gauge.builder("email.workers.active", activeWorkers, AtomicInteger::get)
    .register(meterRegistry);
```

### 7.3 Metrics Summary

```java
@Data
@Builder
public static class MetricsSummary {
    // Counts
    private long totalSent;
    private long totalFailed;
    private long totalRetried;
    private long totalPermanentFailed;
    private long totalFanout;

    // Current state
    private long currentQueueDepth;
    private int activeWorkers;

    // Latency
    private double avgSmtpLatencyMs;
    private double p95SmtpLatencyMs;
    private double p99SmtpLatencyMs;
    private double avgQueueWaitMs;
    private double p95QueueWaitMs;
    private double avgEndToEndMs;
    private double p95EndToEndMs;

    // Database
    private double avgDbQueryMs;
    private long totalDbQueries;

    // Calculated
    private double throughputPerSecond;
    private double successRate;
}
```

### 7.4 REST API Endpoints

| Endpoint | Mô tả |
|----------|-------|
| `GET /api/v1/performance/dashboard` | Tổng quan toàn bộ metrics |
| `GET /api/v1/performance/benchmark` | Báo cáo benchmark chi tiết |
| `GET /api/v1/performance/emails` | Metrics về email |
| `GET /api/v1/performance/throughput` | Throughput theo thời gian |
| `GET /api/v1/performance/latency` | Latency với percentiles |
| `GET /api/v1/performance/errors` | Phân bố lỗi |
| `GET /api/v1/performance/queue` | Queue metrics |
| `GET /api/v1/performance/database` | Database performance |

### 7.5 Benchmark Report

```json
{
  "reportGeneratedAt": "2024-01-30T10:00:00Z",
  "systemUptime": "PT2H30M",
  "throughput": {
    "emailsSentPerSecond": "85.50",
    "emailsSentPerMinute": "5130.00",
    "peakThroughput": "120.00"
  },
  "latency": {
    "smtp_avg_ms": "15.23",
    "smtp_p95_ms": "45.00",
    "smtp_p99_ms": "120.00",
    "queue_wait_avg_ms": "5.00",
    "end_to_end_avg_ms": "25.00"
  },
  "reliability": {
    "successRate": "94.50%",
    "totalSent": 10000,
    "totalFailed": 50,
    "totalRetried": 500
  },
  "assessment": {
    "overallStatus": "GOOD",
    "latencyStatus": "EXCELLENT",
    "throughputStatus": "HIGH"
  }
}
```

---

## 8. Cơ Chế Test

### 8.1 FakeSmtpEmailProvider

**Mục đích:** Test hệ thống mà không cần SMTP server thật

```java
@Component
@Slf4j
public class FakeSmtpEmailProvider implements EmailProvider {

    @Value("${app.email.fake.delay-ms:10}")
    private long delayMs;

    @Value("${app.email.fake.failure-rate:0.05}")
    private double failureRate;              // 5% transient failure

    @Value("${app.email.fake.rate-limit-failure-rate:0.02}")
    private double rateLimitFailureRate;     // 2% rate limit

    @Value("${app.email.fake.permanent-failure-rate:0.01}")
    private double permanentFailureRate;     // 1% permanent failure

    @Override
    public String send(EmailMessage email) {
        // Simulate delay
        Thread.sleep(delayMs);

        double random = Math.random();

        // Simulate failures
        if (random < permanentFailureRate) {
            throw new RuntimeException("Mailbox not found - permanent error");
        }
        if (random < permanentFailureRate + rateLimitFailureRate) {
            throw new RuntimeException("Rate limit exceeded");
        }
        if (random < permanentFailureRate + rateLimitFailureRate + failureRate) {
            throw new RuntimeException("Connection timeout - transient error");
        }

        // Success
        return "fake-" + UUID.randomUUID().toString();
    }
}
```

### 8.2 TestController

**Mục đích:** Quick testing endpoints

```java
@RestController
@RequestMapping("/api/v1/test")
public class TestController {

    // Tạo campaign test nhanh
    @PostMapping("/quick-campaign")
    public ResponseEntity<?> createQuickCampaign(
        @RequestParam(defaultValue = "100") int recipientCount
    ) {
        // Tạo campaign với N recipients
    }

    // Start campaign ngay lập tức
    @PostMapping("/start-campaign/{id}")
    public ResponseEntity<?> startCampaign(@PathVariable Long id) {
        // Start và đợi transaction commit trước khi gửi message
        TransactionSynchronizationManager.registerSynchronization(
            new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    rabbitTemplate.convertAndSend(...);
                }
            }
        );
    }
}
```

### 8.3 Test Configuration

```yaml
# application.yaml
app:
  email:
    fake:
      enabled: true              # Enable fake provider
      delay-ms: 10               # Simulated send delay
      failure-rate: 0.05         # 5% transient failure
      rate-limit-failure-rate: 0.02   # 2% rate limit
      permanent-failure-rate: 0.01    # 1% permanent failure
```

### 8.4 Test Scenarios

| Scenario | Config | Expected |
|----------|--------|----------|
| Happy path | failure-rate: 0 | 100% success |
| High failure | failure-rate: 0.20 | 80% success, retry active |
| Rate limit test | rate-limit-failure-rate: 0.10 | Longer retry delays |
| Stress test | 10000 emails | Measure throughput |

---

## 9. Các Vấn Đề Đã Giải Quyết

### 9.1 Duplicate Emails on Restart

**Vấn đề:**
- Queue có 5000 emails chưa gửi
- Restart app → `reprocessPendingEmails()` chạy
- Fetch emails PENDING → đưa vào queue AGAIN
- Queue giờ có 10000 emails (duplicate!)

**Nguyên nhân:**
1. Không mark QUEUED trước khi đưa vào queue
2. Legacy routing key `email.send` vẫn hoạt động

**Giải pháp:**
```java
// Mark QUEUED TRƯỚC khi gửi vào queue
emailLogService.markAsQueued(emailIds);
rabbitTemplate.convertAndSend(emailExchange, "email.send.new", msg);
```

### 9.2 Pagination Skip Bug

**Vấn đề:** 1000 emails tạo, FanoutWorker báo 0 emails processed

**Nguyên nhân:** `slice.nextPageable()` + `markAsQueued()` gây skip

**Giải pháp:** Luôn query page 0 (xem mục 3.3)

### 9.3 Transaction Timing với RabbitMQ

**Vấn đề:** FanoutWorker nhận message nhưng query ra 0 emails

**Nguyên nhân:**
```
Timeline:
1. Create EmailLogs (in transaction)
2. Send RabbitMQ message
3. Commit transaction     ← FanoutWorker đã query TRƯỚC khi commit!
```

**Giải pháp:**
```java
TransactionSynchronizationManager.registerSynchronization(
    new TransactionSynchronization() {
        @Override
        public void afterCommit() {
            // Gửi message SAU khi transaction commit
            rabbitTemplate.convertAndSend(...);
        }
    }
);
```

### 9.4 Spring AOP Self-Invocation

**Vấn đề:** 90%+ emails failed dù FakeSmtpEmailProvider chỉ fail 5%

**Nguyên nhân:** `@Transactional` method gọi từ trong cùng class không hoạt động

**Giải pháp:** Tách ra `CampaignStatsService` riêng (xem mục 4.3)

---

## Appendix: Configuration Reference

```yaml
# application.yaml

# RabbitMQ Queues
rabbitmq:
  queues:
    campaign-created: campaign.created
    email-send-new: email.send.new
    email-send-retry: email.send.retry
    email-dead-letter: email.dead_letter

# Email Configuration
app:
  email:
    worker:
      threads: 5
      batch-size: 50

    # Retry with exponential backoff
    retry:
      max-attempts: 3
      base-delay-ms: 60000       # 1 minute
      multiplier: 2.0
      jitter-factor: 0.3         # ±30%
      max-delay-ms: 3600000      # 1 hour max

    # Global rate limiting
    global-rate-limit-per-minute: 6000
    global-rate-limit-enabled: true

    # Fake SMTP for testing
    fake:
      enabled: true
      delay-ms: 10
      failure-rate: 0.05
      rate-limit-failure-rate: 0.02
      permanent-failure-rate: 0.01

  # Fanout pacing
  fanout:
    batch-size: 100
    rate-per-second: 1000
    pacing-enabled: true

# Actuator & Metrics
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
  metrics:
    export:
      prometheus:
        enabled: true
    distribution:
      percentiles:
        all: 0.5, 0.75, 0.95, 0.99
```

---

*Document được tạo: 2024-01-30*
*Version: 1.0*
