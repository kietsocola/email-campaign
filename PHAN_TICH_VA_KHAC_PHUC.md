# Phân Tích Hệ Thống Email Campaign & Hướng Khắc Phục

## Mục lục
1. [Tổng quan đánh giá](#1-tổng-quan-đánh-giá)
2. [Phân tích chi tiết từng vấn đề](#2-phân-tích-chi-tiết-từng-vấn-đề)
3. [Hướng khắc phục](#3-hướng-khắc-phục)
4. [Kế hoạch triển khai](#4-kế-hoạch-triển-khai)

---

## 1. Tổng quan đánh giá

### Trạng thái hiện tại của hệ thống

| Vấn đề | Có trong hệ thống? | Mức độ nghiêm trọng |
|--------|-------------------|---------------------|
| Retry delay cố định → retry storm | ✅ CÓ | 🔴 Cao |
| Retry chỉ là parking lot (không backoff thực sự) | ✅ CÓ | 🔴 Cao |
| Retry và send dùng chung queue | ✅ CÓ | 🟡 Trung bình |
| Không có Global rate limit | ✅ CÓ | 🔴 Cao |
| Fanout không có pacing | ✅ CÓ | 🟡 Trung bình |
| Thiếu observability | ✅ CÓ | 🟡 Trung bình |

---

## 2. Phân tích chi tiết từng vấn đề

### 🚨 Vấn đề 1: Retry delay cố định 1 phút → Retry Storm

#### Thực tế trong code:

**File:** `RabbitMQConfig.java`
```java
@Bean
public Queue emailRetryQueue() {
    return QueueBuilder.durable(emailRetryQueue)
        .withArgument("x-message-ttl", 60000)  // 1 phút CỐ ĐỊNH
        .withArgument("x-dead-letter-exchange", emailExchange)
        .withArgument("x-dead-letter-routing-key", "email.send")
        .build();
}
```

**File:** `EmailLog.java`
```java
public void markForRetry(String errorMessage) {
    this.status = EmailStatus.RETRYING;
    this.retryCount++;
    // Tính toán backoff nhưng CHỈ LƯU VÀO DB
    int delayMinutes = (int) Math.pow(2, this.retryCount);
    this.nextRetryAt = LocalDateTime.now().plusMinutes(delayMinutes);
}
```

#### Phân tích:
- **VẤN ĐỀ:** `nextRetryAt` được tính với exponential backoff (2^n phút) nhưng **KHÔNG ĐƯỢC SỬ DỤNG**
- Queue retry có TTL cố định 60 giây → message luôn quay lại sau 60s bất kể retry count
- Logic backoff trong `EmailLog` chỉ để ghi log, không ảnh hưởng đến queue behavior

#### Kịch bản thảm họa:
```
T+0:00  - 50k email fail do SMTP throttle
T+1:00  - 50k email quay lại SEND cùng lúc
T+1:01  - SMTP vẫn throttle → 50k fail lại
T+2:00  - 50k quay lại lần 2
T+3:00  - 50k quay lại lần 3 → DLQ
```

**Kết luận:** ✅ HỆ THỐNG CÓ VẤN ĐỀ NÀY

---

### 🚨 Vấn đề 2: Retry chỉ là "Parking Lot"

#### Thực tế trong code:

**Không có backoff thực sự:**
- TTL cố định 60s cho mọi retry
- Không có delay plugin hoặc per-message TTL

**Không có jitter:**
- Không thấy random delay nào trong code
- Tất cả message cùng batch sẽ retry cùng thời điểm

**Không phân loại lỗi:**

**File:** `EmailSenderWorker.java`
```java
catch (Exception e) {
    // Xử lý GIỐNG NHAU cho mọi loại lỗi
    if (emailQueueMessage.getRetryCount() < emailQueueMessage.getMaxRetries()) {
        rabbitTemplate.convertAndSend("email_exchange", "email.retry", emailQueueMessage);
    }
}
```

#### Các loại lỗi cần phân biệt:

| Loại lỗi | Ví dụ | Nên retry? |
|----------|-------|-----------|
| Transient | Connection timeout, 429 Too Many Requests | ✅ Có, với backoff |
| Permanent | Invalid email, 550 User not found | ❌ Không, đưa DLQ ngay |
| Rate limit | 421 Too many connections | ✅ Có, với delay dài hơn |
| Provider down | 503 Service unavailable | ✅ Có, với circuit breaker |

**Kết luận:** ✅ HỆ THỐNG CÓ VẤN ĐỀ NÀY

---

### 🚨 Vấn đề 3: Retry và Send dùng chung queue

#### Thực tế trong code:

**Flow hiện tại:**
```
email.retry (TTL 60s)
    → dead-letter
    → email.send (CÙNG QUEUE với email mới)
```

#### Hậu quả:
- Email retry và email mới cạnh tranh cùng queue
- Khi có spike retry → email mới bị delay
- Không có priority control

#### Kịch bản:
```
Queue email.send:
- 40k retry messages (từ batch fail trước)
- 10k new messages (từ campaign mới)

Worker xử lý FIFO → email mới phải chờ 40k retry xong
→ SLA email mới bị ảnh hưởng
```

**Kết luận:** ✅ HỆ THỐNG CÓ VẤN ĐỀ NÀY

---

### 🚨 Vấn đề 4: Không có Global Rate Limit

#### Thực tế trong code:

**File:** `RateLimiterService.java`
```java
// CHỈ CÓ per-campaign rate limit
public void acquire(Long campaignId) {
    RateLimiter rateLimiter = getRateLimiter(campaignId);
    rateLimiter.acquire();
}

private RateLimiter getRateLimiter(Long campaignId) {
    return rateLimiters.computeIfAbsent(campaignId, id -> {
        Campaign campaign = campaignRepository.findById(id).orElseThrow();
        double permitsPerSecond = campaign.getRateLimitPerMinute() / 60.0;
        return RateLimiter.create(permitsPerSecond);
    });
}
```

#### Vấn đề:
- Mỗi campaign có rate limit riêng (ví dụ: 100/phút)
- **KHÔNG CÓ** global rate limit cho toàn bộ SMTP
- 10 campaigns × 100/phút = 1000 emails/phút tổng cộng
- SMTP có thể chỉ cho phép 500/phút

#### Kịch bản:
```
Campaign A: 100/phút ✅ pass
Campaign B: 100/phút ✅ pass
Campaign C: 100/phút ✅ pass
...
Tổng: 500/phút → SMTP throttle TẤT CẢ
```

**Kết luận:** ✅ HỆ THỐNG CÓ VẤN ĐỀ NÀY

---

### 🚨 Vấn đề 5: Fanout không có Pacing

#### Thực tế trong code:

**File:** `FanoutWorker.java`
```java
Slice<EmailLogResponse> slice;
do {
    slice = emailLogService.getEmailLogsByCampaignSlice(campaignId, PageRequest.of(0, 100));

    // Đẩy NGAY LẬP TỨC không delay
    slice.getContent().forEach(emailLog -> {
        rabbitTemplate.convertAndSend("email_exchange", "email.send", msg);
    });
} while (slice.hasNext());
```

#### Vấn đề:
- Batch 100 email được đẩy liên tục không delay
- Campaign 500k email → queue spike trong vài giây
- Không có pacing mechanism

#### Hậu quả:
```
T+0s:   100 emails → queue
T+0.1s: 100 emails → queue
T+0.2s: 100 emails → queue
...
T+5s:   500k emails in queue
        → Worker scale spike
        → Redis/SMTP overwhelmed
```

**Kết luận:** ✅ HỆ THỐNG CÓ VẤN ĐỀ NÀY

---

### 🚨 Vấn đề 6: Thiếu Observability

#### Thực tế trong code:
- Không thấy metrics export (Prometheus/Micrometer)
- Không có distributed tracing
- Log có nhưng không structured
- Không có alerting config

**Kết luận:** ✅ HỆ THỐNG CÓ VẤN ĐỀ NÀY

---

## 3. Hướng khắc phục

### 3.1 Khắc phục Retry Storm với Exponential Backoff + Jitter

#### Tại sao cần làm?
- Tránh tất cả retry messages quay lại cùng lúc
- Cho phép downstream (SMTP) có thời gian recover
- Giảm tải đột ngột lên hệ thống

#### Giải pháp: Sử dụng RabbitMQ Delayed Message Plugin

**Bước 1:** Cài đặt plugin
```bash
rabbitmq-plugins enable rabbitmq_delayed_message_exchange
```

**Bước 2:** Cập nhật RabbitMQConfig.java
```java
@Bean
public CustomExchange delayedExchange() {
    Map<String, Object> args = new HashMap<>();
    args.put("x-delayed-type", "topic");
    return new CustomExchange("email_delayed_exchange", "x-delayed-message", true, false, args);
}

@Bean
public Queue emailRetryQueue() {
    return QueueBuilder.durable(emailRetryQueue).build();
    // Bỏ TTL cố định
}

@Bean
public Binding retryToDelayedBinding() {
    return BindingBuilder.bind(emailRetryQueue())
        .to(delayedExchange())
        .with("email.retry")
        .noargs();
}
```

**Bước 3:** Tạo RetryDelayCalculator.java
```java
@Component
public class RetryDelayCalculator {

    private static final long BASE_DELAY_MS = 60_000; // 1 phút
    private static final double JITTER_FACTOR = 0.3;  // ±30%
    private final Random random = new Random();

    public long calculateDelay(int retryCount) {
        // Exponential backoff: 1min, 2min, 4min, 8min
        long baseDelay = BASE_DELAY_MS * (long) Math.pow(2, retryCount);

        // Thêm jitter ±30%
        long jitter = (long) (baseDelay * JITTER_FACTOR * (random.nextDouble() * 2 - 1));

        return Math.max(baseDelay + jitter, BASE_DELAY_MS);
    }
}
```

**Bước 4:** Cập nhật EmailSenderWorker.java
```java
@Autowired
private RetryDelayCalculator retryDelayCalculator;

// Trong catch block:
long delayMs = retryDelayCalculator.calculateDelay(emailQueueMessage.getRetryCount());

rabbitTemplate.convertAndSend("email_delayed_exchange", "email.retry",
    emailQueueMessage, message -> {
        message.getMessageProperties().setHeader("x-delay", delayMs);
        return message;
    });
```

---

### 3.2 Khắc phục Retry và Send dùng chung queue

#### Tại sao cần làm?
- Đảm bảo email mới không bị chờ đợi bởi retry
- Có thể control priority riêng biệt
- Fairness giữa new và retry messages

#### Giải pháp: Tách riêng queue với Priority

**Bước 1:** Tạo 2 queue riêng biệt
```java
@Bean
public Queue emailSendNewQueue() {
    return QueueBuilder.durable("email.send.new")
        .withArgument("x-max-priority", 10)
        .build();
}

@Bean
public Queue emailSendRetryQueue() {
    return QueueBuilder.durable("email.send.retry")
        .withArgument("x-max-priority", 5)
        .build();
}
```

**Bước 2:** Tạo 2 Worker riêng với concurrency khác nhau
```java
// Worker cho email mới - priority cao hơn
@RabbitListener(queues = "email.send.new", concurrency = "7")
public void sendNewEmail(EmailQueueMessage msg) {
    processEmail(msg);
}

// Worker cho retry - concurrency thấp hơn
@RabbitListener(queues = "email.send.retry", concurrency = "3")
public void sendRetryEmail(EmailQueueMessage msg) {
    processEmail(msg);
}
```

**Bước 3:** Fanout đẩy vào queue new, Retry đẩy vào queue retry
```java
// FanoutWorker
rabbitTemplate.convertAndSend("email_exchange", "email.send.new", msg);

// EmailSenderWorker khi retry
rabbitTemplate.convertAndSend("email_delayed_exchange", "email.send.retry", msg);
```

---

### 3.3 Khắc phục Global Rate Limit

#### Tại sao cần làm?
- Bảo vệ SMTP khỏi bị overwhelm
- Đảm bảo quota SMTP không bị vượt quá
- Tránh bị blacklist do gửi quá nhanh

#### Giải pháp: Thêm Global Rate Limiter với Redis

**Bước 1:** Tạo GlobalRateLimiterService.java
```java
@Service
public class GlobalRateLimiterService {

    @Value("${app.email.global-rate-limit-per-minute:500}")
    private int globalRateLimitPerMinute;

    private final StringRedisTemplate redisTemplate;

    public boolean tryAcquire() {
        String key = "email:global:rate:" + getCurrentMinute();

        Long count = redisTemplate.opsForValue().increment(key);

        if (count == 1) {
            redisTemplate.expire(key, 2, TimeUnit.MINUTES);
        }

        return count <= globalRateLimitPerMinute;
    }

    public void waitForPermit() {
        while (!tryAcquire()) {
            try {
                Thread.sleep(100); // Wait 100ms và thử lại
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private String getCurrentMinute() {
        return String.valueOf(System.currentTimeMillis() / 60000);
    }
}
```

**Bước 2:** Áp dụng trong EmailSenderWorker
```java
@Autowired
private GlobalRateLimiterService globalRateLimiter;

@Autowired
private RateLimiterService campaignRateLimiter;

public void sendEmail(EmailQueueMessage msg) {
    // Global rate limit trước
    globalRateLimiter.waitForPermit();

    // Campaign rate limit sau
    campaignRateLimiter.acquire(msg.getCampaignId());

    // Gửi email
    emailProvider.send(emailMessage);
}
```

---

### 3.4 Khắc phục Fanout Pacing

#### Tại sao cần làm?
- Tránh queue spike đột ngột
- Cho phép worker scale dần dần
- Không gây áp lực lên Redis/RabbitMQ

#### Giải pháp: Thêm Pacing với Token Bucket

**Bước 1:** Tạo FanoutPacingService.java
```java
@Service
public class FanoutPacingService {

    @Value("${app.fanout.rate-per-second:1000}")
    private int ratePerSecond;

    private final RateLimiter rateLimiter;

    @PostConstruct
    public void init() {
        this.rateLimiter = RateLimiter.create(ratePerSecond);
    }

    public void acquire() {
        rateLimiter.acquire();
    }

    public void acquireBatch(int batchSize) {
        rateLimiter.acquire(batchSize);
    }
}
```

**Bước 2:** Cập nhật FanoutWorker.java
```java
@Autowired
private FanoutPacingService pacingService;

public void processCampaign(CampaignMessage campaignMessage) {
    Slice<EmailLogResponse> slice;
    do {
        slice = emailLogService.getEmailLogsByCampaignSlice(campaignId, PageRequest.of(0, 100));

        // Pacing trước khi đẩy batch
        pacingService.acquireBatch(slice.getContent().size());

        slice.getContent().forEach(emailLog -> {
            rabbitTemplate.convertAndSend("email_exchange", "email.send.new", msg);
        });

    } while (slice.hasNext());
}
```

---

### 3.5 Khắc phục Phân loại lỗi

#### Tại sao cần làm?
- Không retry những lỗi vĩnh viễn (permanent errors)
- Tiết kiệm resource và quota SMTP
- Cải thiện delivery rate

#### Giải pháp: Tạo Error Classifier

**Bước 1:** Tạo EmailErrorClassifier.java
```java
@Component
public class EmailErrorClassifier {

    public enum ErrorType {
        TRANSIENT,      // Nên retry với backoff
        RATE_LIMITED,   // Nên retry với delay dài hơn
        PERMANENT,      // Không retry, đưa DLQ ngay
        UNKNOWN         // Retry mặc định
    }

    public ErrorType classify(Exception e) {
        String message = e.getMessage().toLowerCase();

        // Permanent errors - không retry
        if (message.contains("550") ||
            message.contains("invalid email") ||
            message.contains("user not found") ||
            message.contains("mailbox not found") ||
            message.contains("spam") ||
            message.contains("blocked")) {
            return ErrorType.PERMANENT;
        }

        // Rate limit errors
        if (message.contains("429") ||
            message.contains("421") ||
            message.contains("too many") ||
            message.contains("rate limit")) {
            return ErrorType.RATE_LIMITED;
        }

        // Transient errors
        if (message.contains("timeout") ||
            message.contains("connection") ||
            message.contains("503") ||
            message.contains("temporarily")) {
            return ErrorType.TRANSIENT;
        }

        return ErrorType.UNKNOWN;
    }
}
```

**Bước 2:** Cập nhật EmailSenderWorker.java
```java
@Autowired
private EmailErrorClassifier errorClassifier;

catch (Exception e) {
    ErrorType errorType = errorClassifier.classify(e);

    switch (errorType) {
        case PERMANENT:
            // Đưa DLQ ngay, không retry
            emailLog.markAsFailed(e.getMessage(), "PERMANENT");
            rabbitTemplate.convertAndSend("email_exchange", "email.failed", msg);
            break;

        case RATE_LIMITED:
            // Retry với delay dài hơn (gấp đôi bình thường)
            if (msg.getRetryCount() < msg.getMaxRetries()) {
                long delay = retryDelayCalculator.calculateDelay(msg.getRetryCount()) * 2;
                sendToRetryWithDelay(msg, delay);
            }
            break;

        case TRANSIENT:
        case UNKNOWN:
            // Retry bình thường
            if (msg.getRetryCount() < msg.getMaxRetries()) {
                long delay = retryDelayCalculator.calculateDelay(msg.getRetryCount());
                sendToRetryWithDelay(msg, delay);
            }
            break;
    }
}
```

---

### 3.6 Khắc phục Observability

#### Tại sao cần làm?
- Giám sát sức khỏe hệ thống
- Phát hiện vấn đề sớm
- Debug và troubleshoot nhanh

#### Giải pháp: Thêm Micrometer Metrics

**Bước 1:** Thêm dependencies
```xml
<dependency>
    <groupId>io.micrometer</groupId>
    <artifactId>micrometer-registry-prometheus</artifactId>
</dependency>
```

**Bước 2:** Tạo EmailMetricsService.java
```java
@Service
public class EmailMetricsService {

    private final MeterRegistry meterRegistry;
    private final Counter emailsSentCounter;
    private final Counter emailsFailedCounter;
    private final Counter emailsRetriedCounter;
    private final Timer sendLatencyTimer;
    private final AtomicLong queueDepth;

    public EmailMetricsService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;

        this.emailsSentCounter = Counter.builder("emails.sent.total")
            .description("Total emails sent successfully")
            .register(meterRegistry);

        this.emailsFailedCounter = Counter.builder("emails.failed.total")
            .description("Total emails failed")
            .tag("type", "permanent")
            .register(meterRegistry);

        this.emailsRetriedCounter = Counter.builder("emails.retried.total")
            .description("Total emails retried")
            .register(meterRegistry);

        this.sendLatencyTimer = Timer.builder("emails.send.latency")
            .description("Email send latency")
            .register(meterRegistry);

        this.queueDepth = meterRegistry.gauge("emails.queue.depth", new AtomicLong(0));
    }

    public void recordSent(long latencyMs) {
        emailsSentCounter.increment();
        sendLatencyTimer.record(latencyMs, TimeUnit.MILLISECONDS);
    }

    public void recordFailed(String errorType) {
        Counter.builder("emails.failed.total")
            .tag("type", errorType)
            .register(meterRegistry)
            .increment();
    }

    public void recordRetried() {
        emailsRetriedCounter.increment();
    }

    public void updateQueueDepth(long depth) {
        queueDepth.set(depth);
    }
}
```

**Bước 3:** Cấu hình Prometheus endpoint
```yaml
# application.yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,prometheus,metrics
  metrics:
    export:
      prometheus:
        enabled: true
    tags:
      application: email-campaign
```

---

## 4. Kế hoạch triển khai

### Phase 1: Critical Fixes (Tuần 1-2)

| Task | Priority | Effort |
|------|----------|--------|
| Cài đặt Delayed Message Plugin | P0 | 2h |
| Implement Exponential Backoff + Jitter | P0 | 4h |
| Implement Error Classification | P0 | 4h |
| Add Global Rate Limiter | P0 | 4h |

### Phase 2: Stability Improvements (Tuần 3-4)

| Task | Priority | Effort |
|------|----------|--------|
| Tách queue Send New vs Retry | P1 | 6h |
| Implement Fanout Pacing | P1 | 4h |
| Add Circuit Breaker | P1 | 4h |

### Phase 3: Observability (Tuần 5)

| Task | Priority | Effort |
|------|----------|--------|
| Setup Micrometer + Prometheus | P2 | 4h |
| Create Grafana Dashboards | P2 | 4h |
| Setup Alerting Rules | P2 | 2h |

---

## Tổng kết

### Trước khi fix:
```
❌ Retry storm có thể xảy ra
❌ SMTP có thể bị overwhelm
❌ Email mới bị starve bởi retry
❌ Không biết hệ thống đang như thế nào
```

### Sau khi fix:
```
✅ Retry có backoff + jitter → không storm
✅ Global rate limit → bảo vệ SMTP
✅ Queue riêng → fairness giữa new và retry
✅ Error classification → không retry vô nghĩa
✅ Fanout pacing → không spike
✅ Observability → biết mọi thứ đang xảy ra
```

### Architecture sau khi cải thiện:

```
Campaign Created
       ↓
  FanoutWorker (có pacing 1000/s)
       ↓
  email.send.new queue ←──────────────────┐
       ↓                                  │
  EmailSenderWorker (7 workers)           │
       ↓                                  │
  Global Rate Limit (500/min)             │
       ↓                                  │
  Campaign Rate Limit                     │
       ↓                                  │
  SMTP Send                               │
       ↓                                  │
  ┌─────┴─────┐                          │
  ↓           ↓                          │
SUCCESS    ERROR                         │
  ↓           ↓                          │
 Done    Error Classifier                │
              ↓                          │
     ┌────────┴────────┐                 │
     ↓                 ↓                 │
 PERMANENT         TRANSIENT             │
     ↓                 ↓                 │
   DLQ            Backoff + Jitter       │
                       ↓                 │
              email.send.retry queue     │
                       ↓                 │
              EmailRetryWorker (3 workers)
                       ↓
                 (quay lại Send)
```
