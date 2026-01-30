# Email Campaign System - Changelog Improvements

## Tổng quan

Document này tóm tắt các cải thiện đã thực hiện cho hệ thống Email Campaign để giải quyết các vấn đề được nêu trong `DANH_GIA.md`.

---

## Các vấn đề đã khắc phục

| # | Vấn đề | Giải pháp | File |
|---|--------|-----------|------|
| 1 | Retry delay cố định → Retry storm | Exponential backoff + Jitter | `RetryDelayCalculator.java` |
| 2 | Retry chỉ là parking lot | Error classification + Smart retry | `EmailErrorClassifier.java` |
| 3 | Retry và Send dùng chung queue | Tách queue riêng biệt | `RabbitMQConfig.java` |
| 4 | Không có Global rate limit | Global rate limiter | `GlobalRateLimiterService.java` |
| 5 | Fanout không có pacing | Fanout pacing service | `FanoutPacingService.java` |
| 6 | Thiếu observability | Metrics service + API | `EmailMetricsService.java`, `MetricsController.java` |

---

## Chi tiết thay đổi

### 1. Fake SMTP Provider (Test Mode)

**File:** `FakeSmtpEmailProvider.java`

Provider giả để test logic mà không cần SMTP thật:
- Simulate delay gửi email
- Configurable failure rates (transient, rate limit, permanent)
- Track số email đã gửi/fail
- Lưu trữ email đã gửi để verify trong test

**Cấu hình:**
```yaml
app:
  email:
    fake:
      enabled: true
      delay-ms: 50
      failure-rate: 0.0
      rate-limit-failure-rate: 0.0
      permanent-failure-rate: 0.0
```

---

### 2. Exponential Backoff + Jitter

**File:** `RetryDelayCalculator.java`

Tính delay với exponential backoff và jitter để tránh retry storm:

```
Retry 1: 60s * 2^1 = 120s ± 36s (84-156s)
Retry 2: 60s * 2^2 = 240s ± 72s (168-312s)
Retry 3: 60s * 2^3 = 480s ± 144s (336-624s)
```

**Lợi ích:**
- Không retry đồng loạt
- Downstream có thời gian recover
- Jitter ±30% spread out retries

---

### 3. Error Classification

**File:** `EmailErrorClassifier.java`

Phân loại lỗi để xử lý phù hợp:

| Error Type | Ví dụ | Xử lý |
|------------|-------|-------|
| PERMANENT | 550 User not found, blocked | DLQ ngay, không retry |
| RATE_LIMITED | 429 Too Many Requests | Retry với delay dài hơn (2x) |
| TRANSIENT | Connection timeout, 503 | Retry với backoff bình thường |
| UNKNOWN | Lỗi không xác định | Retry mặc định |

---

### 4. Tách Queue Send/Retry

**File:** `RabbitMQConfig.java`

Cấu trúc queue mới:

```
email.send.new     - Queue cho email mới (7 workers)
email.send.retry   - Queue cho retry (3 workers)
email.dead_letter  - DLQ cho email fail vĩnh viễn
```

**Lợi ích:**
- Email mới không bị block bởi retry storm
- Concurrency khác nhau cho new vs retry
- Priority control

---

### 5. Global Rate Limiter

**File:** `GlobalRateLimiterService.java`

Rate limit toàn cục bảo vệ SMTP:

```yaml
app:
  email:
    global-rate-limit-per-minute: 500
    global-rate-limit-enabled: true
```

**Lợi ích:**
- Bảo vệ SMTP quota
- Tránh bị blacklist
- Có thể adjust dynamically qua API

---

### 6. Fanout Pacing

**File:** `FanoutPacingService.java`

Kiểm soát tốc độ đẩy email vào queue:

```yaml
app:
  fanout:
    rate-per-second: 1000
    pacing-enabled: true
    batch-size: 100
```

**Lợi ích:**
- Không queue spike
- Workers scale dần dần
- System ổn định

---

### 7. Metrics & Observability

**Files:** `EmailMetricsService.java`, `MetricsController.java`

Tracking:
- Total sent/failed/retried
- Latency (min/max/avg)
- Error distribution
- Per-campaign statistics

**API Endpoints:**
```
GET  /api/v1/metrics/summary
GET  /api/v1/metrics/campaign/{id}
GET  /api/v1/metrics/config
POST /api/v1/metrics/reset
POST /api/v1/metrics/config/global-rate-limit?emailsPerMinute=500
POST /api/v1/metrics/config/fanout-rate?messagesPerSecond=1000
```

---

## Files đã thay đổi/tạo mới

### Files mới:
```
src/main/java/com/project/emailcampaign/
├── email/provider/
│   └── FakeSmtpEmailProvider.java          # Fake SMTP cho testing
├── messaging/worker/
│   ├── RetryDelayCalculator.java           # Exponential backoff + jitter
│   ├── EmailErrorClassifier.java           # Phân loại lỗi
│   ├── GlobalRateLimiterService.java       # Global rate limit
│   ├── FanoutPacingService.java            # Fanout pacing
│   └── EmailMetricsService.java            # Metrics tracking
└── controller/
    └── MetricsController.java              # Metrics API
```

### Files đã cập nhật:
```
src/main/java/com/project/emailcampaign/
├── config/
│   ├── RabbitMQConfig.java                 # Tách queue new/retry
│   └── SchedulerConfig.java                # Retry với backoff check
├── messaging/worker/
│   ├── EmailSenderWorker.java              # Tích hợp tất cả improvements
│   └── FanoutWorker.java                   # Thêm pacing
├── service/
│   ├── EmailLogService.java                # processRetryQueue return int
│   └── impl/EmailLogServiceImpl.java       # Retry queue processing
├── enums/
│   └── ProviderType.java                   # Thêm FAKE provider
└── resources/
    └── application.yaml                    # Cấu hình mới
```

---

## Cấu hình mới trong application.yaml

```yaml
# Queue mới
rabbitmq:
  queues:
    email-send-new: email.send.new
    email-send-retry: email.send.retry

# Retry với exponential backoff
app:
  email:
    retry:
      base-delay-ms: 60000
      multiplier: 2.0
      jitter-factor: 0.3
      max-delay-ms: 3600000

    # Global rate limit
    global-rate-limit-per-minute: 500
    global-rate-limit-enabled: true

    # Fake SMTP
    fake:
      enabled: true
      delay-ms: 50

  # Fanout pacing
  fanout:
    rate-per-second: 1000
    pacing-enabled: true
```

---

## Architecture sau cải thiện

```
Campaign Created
       │
       ▼
  FanoutWorker (có pacing 1000/s)
       │
       ▼
  email.send.new queue ◄─────────────────────┐
       │                                     │
       ▼                                     │
  EmailSenderWorker (5-7 workers)            │
       │                                     │
       ▼                                     │
  Global Rate Limit (500/min)                │
       │                                     │
       ▼                                     │
  Campaign Rate Limit                        │
       │                                     │
       ▼                                     │
  Email Provider (FAKE/SMTP)                 │
       │                                     │
       ├──────┬──────┐                       │
       ▼      ▼      ▼                       │
   SUCCESS  TRANS  PERM                      │
       │    IENT   ANENT                     │
       ▼      │      │                       │
    Done      │      ▼                       │
              │    DLQ                       │
              ▼                              │
     Exponential Backoff + Jitter            │
              │                              │
              ▼                              │
     email.send.retry queue                  │
              │                              │
              ▼                              │
     Scheduler check nextRetryAt ────────────┘
              │
              ▼
     EmailRetryWorker (2-3 workers)
```

---

## Kết quả

### Trước:
- ❌ Retry storm có thể xảy ra
- ❌ SMTP bị overwhelm
- ❌ Email mới bị starve
- ❌ Không biết hệ thống đang như thế nào

### Sau:
- ✅ Retry có backoff + jitter → không storm
- ✅ Global rate limit → bảo vệ SMTP
- ✅ Queue riêng → fairness new vs retry
- ✅ Error classification → không retry vô nghĩa
- ✅ Fanout pacing → không spike
- ✅ Metrics → biết mọi thứ đang xảy ra
- ✅ Fake SMTP → test logic không cần SMTP thật

---

## Cách sử dụng Fake SMTP

1. Đảm bảo `app.email.fake.enabled: true` trong application.yaml
2. Tạo email provider trong database với type = FAKE
3. Set làm default provider hoặc ưu tiên cao nhất
4. Chạy campaign như bình thường
5. Check logs để xem email được "gửi" (fake)

Để simulate lỗi cho testing:
```yaml
app:
  email:
    fake:
      failure-rate: 0.1          # 10% transient failures
      rate-limit-failure-rate: 0.05   # 5% rate limit errors
      permanent-failure-rate: 0.02    # 2% permanent failures
```

---

## Monitoring

### Xem metrics summary:
```bash
curl http://localhost:8080/api/v1/metrics/summary
```

### Xem metrics cho campaign cụ thể:
```bash
curl http://localhost:8080/api/v1/metrics/campaign/1
```

### Xem cấu hình hiện tại:
```bash
curl http://localhost:8080/api/v1/metrics/config
```

### Điều chỉnh global rate limit:
```bash
curl -X POST "http://localhost:8080/api/v1/metrics/config/global-rate-limit?emailsPerMinute=300"
```
