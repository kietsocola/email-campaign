# Notification Service Architecture

## Overview

Tài liệu này mô tả kiến trúc để scale hệ thống Email Campaign hiện tại thành một **Unified Notification Service** hỗ trợ nhiều kênh giao tiếp: Email, SMS, Push Notification, In-App, Real-time (WebSocket).

---

## 1. High-Level Architecture

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                              API Gateway                                     │
└─────────────────────────────────────────────────────────────────────────────┘
                                    │
                    ┌───────────────┼───────────────┐
                    ▼               ▼               ▼
            ┌──────────────┐ ┌──────────────┐ ┌──────────────┐
            │  Campaign    │ │ Notification │ │    User      │
            │   Service    │ │   Service    │ │   Service    │
            └──────────────┘ └──────────────┘ └──────────────┘
                    │               │               │
                    └───────────────┼───────────────┘
                                    ▼
                    ┌───────────────────────────────┐
                    │       Message Broker          │
                    │   (RabbitMQ / Apache Kafka)   │
                    └───────────────────────────────┘
                                    │
        ┌───────────┬───────────┬───────────┬───────────┬───────────┐
        ▼           ▼           ▼           ▼           ▼           ▼
   ┌─────────┐ ┌─────────┐ ┌─────────┐ ┌─────────┐ ┌─────────┐ ┌─────────┐
   │  Email  │ │   SMS   │ │  Push   │ │ In-App  │ │WebSocket│ │ Webhook │
   │ Worker  │ │ Worker  │ │ Worker  │ │ Worker  │ │ Worker  │ │ Worker  │
   └─────────┘ └─────────┘ └─────────┘ └─────────┘ └─────────┘ └─────────┘
        │           │           │           │           │           │
        ▼           ▼           ▼           ▼           ▼           ▼
   ┌─────────┐ ┌─────────┐ ┌─────────┐ ┌─────────┐ ┌─────────┐ ┌─────────┐
   │ SMTP/   │ │ Twilio/ │ │  FCM/   │ │  Redis  │ │  Redis  │ │External │
   │SendGrid │ │ Vonage  │ │  APNS   │ │   DB    │ │  PubSub │ │  APIs   │
   └─────────┘ └─────────┘ └─────────┘ └─────────┘ └─────────┘ └─────────┘
```

---

## 2. Service Decomposition

### 2.1 Microservices Structure

```
notification-platform/
├── api-gateway/                 # Kong/Spring Cloud Gateway
├── services/
│   ├── campaign-service/        # Existing - quản lý campaigns
│   ├── notification-service/    # NEW - core notification logic
│   ├── user-service/            # User preferences & subscriptions
│   ├── template-service/        # Unified template management
│   └── analytics-service/       # Tracking & reporting
├── workers/
│   ├── email-worker/            # Existing - refactored
│   ├── sms-worker/              # NEW
│   ├── push-worker/             # NEW
│   ├── inapp-worker/            # NEW
│   └── websocket-worker/        # NEW
├── shared/
│   ├── common-lib/              # Shared DTOs, utils
│   └── event-schemas/           # Protobuf/Avro schemas
└── infrastructure/
    ├── docker-compose.yml
    └── kubernetes/
```

### 2.2 Service Responsibilities

| Service | Responsibility |
|---------|----------------|
| **Campaign Service** | Tạo & quản lý campaigns, scheduling, recipient management |
| **Notification Service** | Core logic: routing, channel selection, rate limiting, retry |
| **User Service** | User preferences, subscription status, opt-out management |
| **Template Service** | Unified templates cho tất cả channels |
| **Analytics Service** | Event tracking, reporting, dashboards |

---

## 3. Notification Service Design

### 3.1 Domain Model

```java
// Core Entities

@Entity
public class Notification {
    @Id
    private UUID id;

    private String externalId;           // Campaign ID, Order ID, etc.
    private NotificationType type;       // TRANSACTIONAL, MARKETING, SYSTEM
    private NotificationPriority priority; // HIGH, MEDIUM, LOW

    @ElementCollection
    private List<NotificationChannel> channels; // EMAIL, SMS, PUSH, INAPP, WEBSOCKET

    private Long recipientId;
    private String recipientIdentifier;  // email/phone/device token

    private String templateCode;
    private Map<String, Object> templateData;

    private NotificationStatus status;
    private LocalDateTime scheduledAt;
    private LocalDateTime sentAt;
    private LocalDateTime deliveredAt;
    private LocalDateTime readAt;

    private Integer retryCount;
    private String errorMessage;
}

public enum NotificationChannel {
    EMAIL,
    SMS,
    PUSH_ANDROID,
    PUSH_IOS,
    PUSH_WEB,
    IN_APP,
    WEBSOCKET,
    WEBHOOK
}

public enum NotificationStatus {
    PENDING,
    QUEUED,
    SENDING,
    SENT,
    DELIVERED,
    READ,
    FAILED,
    CANCELLED
}

@Entity
public class UserNotificationPreference {
    @Id
    private Long userId;

    private boolean emailEnabled;
    private boolean smsEnabled;
    private boolean pushEnabled;
    private boolean inAppEnabled;

    // Quiet hours
    private LocalTime quietHoursStart;
    private LocalTime quietHoursEnd;
    private String timezone;

    // Channel preferences per notification type
    @ElementCollection
    private Map<NotificationType, List<NotificationChannel>> channelPreferences;

    // Frequency caps
    private Integer maxEmailsPerDay;
    private Integer maxSmsPerDay;
    private Integer maxPushPerHour;
}
```

### 3.2 Notification Request Flow

```
┌──────────────────────────────────────────────────────────────────────────┐
│                         Notification Request                              │
└──────────────────────────────────────────────────────────────────────────┘
                                    │
                                    ▼
                    ┌───────────────────────────────┐
                    │     1. Validation Layer       │
                    │  - Validate payload           │
                    │  - Check recipient exists     │
                    │  - Validate template          │
                    └───────────────────────────────┘
                                    │
                                    ▼
                    ┌───────────────────────────────┐
                    │   2. Preference Resolution    │
                    │  - Get user preferences       │
                    │  - Check opt-out status       │
                    │  - Apply quiet hours          │
                    └───────────────────────────────┘
                                    │
                                    ▼
                    ┌───────────────────────────────┐
                    │    3. Channel Selection       │
                    │  - Determine best channels    │
                    │  - Fallback chain setup       │
                    │  - Priority-based routing     │
                    └───────────────────────────────┘
                                    │
                                    ▼
                    ┌───────────────────────────────┐
                    │     4. Rate Limiting          │
                    │  - Check frequency caps       │
                    │  - Apply throttling           │
                    │  - Queue if rate limited      │
                    └───────────────────────────────┘
                                    │
                                    ▼
                    ┌───────────────────────────────┐
                    │    5. Template Rendering      │
                    │  - Load template              │
                    │  - Render with data           │
                    │  - Channel-specific format    │
                    └───────────────────────────────┘
                                    │
                                    ▼
                    ┌───────────────────────────────┐
                    │      6. Queue Dispatch        │
                    │  - Route to channel queues    │
                    │  - Set retry policies         │
                    │  - Persist notification       │
                    └───────────────────────────────┘
```

---

## 4. Message Queue Design

### 4.1 Queue Topology (RabbitMQ)

```
Exchanges:
├── notification.direct (Direct Exchange)
│   ├── notification.email.send      → email.send.queue
│   ├── notification.sms.send        → sms.send.queue
│   ├── notification.push.send       → push.send.queue
│   ├── notification.inapp.send      → inapp.send.queue
│   └── notification.websocket.send  → websocket.send.queue
│
├── notification.retry (Topic Exchange)
│   ├── notification.*.retry         → retry.queue (TTL + DLX)
│   └── notification.*.failed        → dead_letter.queue
│
└── notification.events (Fanout Exchange)
    ├── notification.sent            → analytics.queue
    ├── notification.delivered       → analytics.queue
    ├── notification.failed          → analytics.queue
    └── notification.read            → analytics.queue
```

### 4.2 Message Schema (Protobuf)

```protobuf
syntax = "proto3";

package notification;

message NotificationMessage {
    string notification_id = 1;
    string correlation_id = 2;

    NotificationChannel channel = 3;
    NotificationPriority priority = 4;

    Recipient recipient = 5;
    Content content = 6;

    RetryPolicy retry_policy = 7;
    Metadata metadata = 8;

    int64 enqueued_at = 9;
    int64 scheduled_at = 10;
}

message Recipient {
    string user_id = 1;
    string email = 2;
    string phone = 3;
    string device_token = 4;
    map<string, string> attributes = 5;
}

message Content {
    string template_code = 1;
    map<string, string> template_data = 2;

    // Pre-rendered content (optional)
    string subject = 3;
    string body = 4;
    string html_body = 5;

    // Channel-specific
    PushContent push_content = 6;
    InAppContent inapp_content = 7;
}

message PushContent {
    string title = 1;
    string body = 2;
    string image_url = 3;
    string action_url = 4;
    map<string, string> data = 5;
}

message InAppContent {
    string type = 1;  // BANNER, MODAL, TOAST
    string title = 2;
    string message = 3;
    string action_text = 4;
    string action_url = 5;
    int32 duration_seconds = 6;
}

message RetryPolicy {
    int32 max_retries = 1;
    int32 retry_count = 2;
    int64 next_retry_at = 3;
    RetryStrategy strategy = 4;  // FIXED, EXPONENTIAL
    int32 base_delay_seconds = 5;
}

enum NotificationChannel {
    EMAIL = 0;
    SMS = 1;
    PUSH_ANDROID = 2;
    PUSH_IOS = 3;
    PUSH_WEB = 4;
    IN_APP = 5;
    WEBSOCKET = 6;
    WEBHOOK = 7;
}

enum NotificationPriority {
    LOW = 0;
    MEDIUM = 1;
    HIGH = 2;
    CRITICAL = 3;
}
```

### 4.3 Alternative: Apache Kafka (For High Scale)

```
Topics:
├── notifications.requests          # Incoming requests (partitioned by user_id)
├── notifications.email             # Email channel
├── notifications.sms               # SMS channel
├── notifications.push              # Push notifications
├── notifications.inapp             # In-app notifications
├── notifications.websocket         # Real-time WebSocket
├── notifications.events            # Delivery events (for analytics)
├── notifications.dlq               # Dead letter queue
└── notifications.retry             # Retry topic

Consumer Groups:
├── email-workers (3 instances)
├── sms-workers (2 instances)
├── push-workers (3 instances)
├── inapp-workers (2 instances)
├── websocket-workers (2 instances)
└── analytics-workers (2 instances)
```

---

## 5. Channel Workers Implementation

### 5.1 Email Worker (Existing - Refactored)

```java
@Component
@Slf4j
public class EmailWorker {

    private final EmailProviderFactory providerFactory;
    private final NotificationRepository notificationRepo;
    private final EventPublisher eventPublisher;

    @RabbitListener(queues = "email.send.queue", concurrency = "5-10")
    public void processEmail(NotificationMessage message) {
        log.info("Processing email notification: {}", message.getNotificationId());

        try {
            EmailProvider provider = providerFactory.getProviderWithFailover();

            EmailRequest request = EmailRequest.builder()
                .to(message.getRecipient().getEmail())
                .subject(message.getContent().getSubject())
                .htmlBody(message.getContent().getHtmlBody())
                .build();

            String messageId = provider.send(request);

            // Update status
            notificationRepo.updateStatus(
                message.getNotificationId(),
                NotificationStatus.SENT,
                messageId
            );

            // Publish event
            eventPublisher.publish(NotificationSentEvent.of(message, messageId));

        } catch (Exception e) {
            handleFailure(message, e);
        }
    }
}
```

### 5.2 SMS Worker (New)

```java
@Component
@Slf4j
public class SmsWorker {

    private final SmsProviderFactory providerFactory;
    private final NotificationRepository notificationRepo;
    private final EventPublisher eventPublisher;

    @RabbitListener(queues = "sms.send.queue", concurrency = "3-5")
    public void processSms(NotificationMessage message) {
        log.info("Processing SMS notification: {}", message.getNotificationId());

        try {
            SmsProvider provider = providerFactory.getProvider(); // Twilio, Vonage, etc.

            SmsRequest request = SmsRequest.builder()
                .to(message.getRecipient().getPhone())
                .body(message.getContent().getBody())
                .build();

            String messageId = provider.send(request);

            notificationRepo.updateStatus(
                message.getNotificationId(),
                NotificationStatus.SENT,
                messageId
            );

            eventPublisher.publish(NotificationSentEvent.of(message, messageId));

        } catch (Exception e) {
            handleFailure(message, e);
        }
    }
}

// SMS Provider Interface
public interface SmsProvider {
    String send(SmsRequest request);
    SmsStatus getStatus(String messageId);
}

// Twilio Implementation
@Component
@ConditionalOnProperty(prefix = "sms.provider", name = "type", havingValue = "twilio")
public class TwilioSmsProvider implements SmsProvider {

    private final Twilio twilioClient;

    @Override
    public String send(SmsRequest request) {
        Message message = Message.creator(
            new PhoneNumber(request.getTo()),
            new PhoneNumber(fromNumber),
            request.getBody()
        ).create();

        return message.getSid();
    }
}
```

### 5.3 Push Notification Worker (New)

```java
@Component
@Slf4j
public class PushWorker {

    private final FirebaseMessaging fcm;
    private final ApnsClient apnsClient;
    private final NotificationRepository notificationRepo;

    @RabbitListener(queues = "push.send.queue", concurrency = "5-10")
    public void processPush(NotificationMessage message) {
        log.info("Processing push notification: {}", message.getNotificationId());

        try {
            String messageId;

            switch (message.getChannel()) {
                case PUSH_ANDROID:
                case PUSH_WEB:
                    messageId = sendFcm(message);
                    break;
                case PUSH_IOS:
                    messageId = sendApns(message);
                    break;
                default:
                    throw new UnsupportedChannelException(message.getChannel());
            }

            notificationRepo.updateStatus(
                message.getNotificationId(),
                NotificationStatus.SENT,
                messageId
            );

        } catch (Exception e) {
            handleFailure(message, e);
        }
    }

    private String sendFcm(NotificationMessage message) {
        PushContent push = message.getContent().getPushContent();

        Message fcmMessage = Message.builder()
            .setToken(message.getRecipient().getDeviceToken())
            .setNotification(Notification.builder()
                .setTitle(push.getTitle())
                .setBody(push.getBody())
                .setImage(push.getImageUrl())
                .build())
            .putAllData(push.getData())
            .build();

        return fcm.send(fcmMessage);
    }

    private String sendApns(NotificationMessage message) {
        PushContent push = message.getContent().getPushContent();

        ApnsPayloadBuilder payloadBuilder = new SimpleApnsPayloadBuilder()
            .setAlertTitle(push.getTitle())
            .setAlertBody(push.getBody())
            .setSound("default");

        SimpleApnsPushNotification notification = new SimpleApnsPushNotification(
            message.getRecipient().getDeviceToken(),
            "com.yourapp.bundle",
            payloadBuilder.build()
        );

        PushNotificationResponse<SimpleApnsPushNotification> response =
            apnsClient.sendNotification(notification).get();

        return response.getApnsId().toString();
    }
}
```

### 5.4 In-App Notification Worker (New)

```java
@Component
@Slf4j
public class InAppWorker {

    private final InAppNotificationRepository inAppRepo;
    private final WebSocketNotifier webSocketNotifier;
    private final NotificationRepository notificationRepo;

    @RabbitListener(queues = "inapp.send.queue", concurrency = "3-5")
    public void processInApp(NotificationMessage message) {
        log.info("Processing in-app notification: {}", message.getNotificationId());

        try {
            InAppContent content = message.getContent().getInappContent();

            // Store in database
            InAppNotification inAppNotification = InAppNotification.builder()
                .userId(message.getRecipient().getUserId())
                .notificationId(message.getNotificationId())
                .type(InAppNotificationType.valueOf(content.getType()))
                .title(content.getTitle())
                .message(content.getMessage())
                .actionText(content.getActionText())
                .actionUrl(content.getActionUrl())
                .isRead(false)
                .expiresAt(LocalDateTime.now().plusDays(30))
                .build();

            inAppRepo.save(inAppNotification);

            // Also push via WebSocket if user is online
            webSocketNotifier.notifyUser(
                message.getRecipient().getUserId(),
                inAppNotification
            );

            notificationRepo.updateStatus(
                message.getNotificationId(),
                NotificationStatus.DELIVERED
            );

        } catch (Exception e) {
            handleFailure(message, e);
        }
    }
}

// In-App Notification Entity
@Entity
@Table(name = "inapp_notifications")
public class InAppNotification {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String userId;
    private String notificationId;

    @Enumerated(EnumType.STRING)
    private InAppNotificationType type;  // BANNER, MODAL, TOAST, CARD

    private String title;
    private String message;
    private String imageUrl;
    private String actionText;
    private String actionUrl;

    private boolean isRead;
    private LocalDateTime readAt;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
}
```

### 5.5 WebSocket Real-time Worker (New)

```java
@Component
@Slf4j
public class WebSocketWorker {

    private final SimpMessagingTemplate messagingTemplate;
    private final RedisTemplate<String, Object> redisTemplate;
    private final NotificationRepository notificationRepo;

    @RabbitListener(queues = "websocket.send.queue", concurrency = "3-5")
    public void processWebSocket(NotificationMessage message) {
        log.info("Processing WebSocket notification: {}", message.getNotificationId());

        try {
            String userId = message.getRecipient().getUserId();

            WebSocketMessage wsMessage = WebSocketMessage.builder()
                .type("NOTIFICATION")
                .notificationId(message.getNotificationId())
                .title(message.getContent().getSubject())
                .body(message.getContent().getBody())
                .timestamp(Instant.now())
                .build();

            // Check if user is connected to this instance
            if (isUserConnectedLocally(userId)) {
                messagingTemplate.convertAndSendToUser(
                    userId,
                    "/queue/notifications",
                    wsMessage
                );
            } else {
                // Publish to Redis for other instances
                redisTemplate.convertAndSend(
                    "websocket:notifications:" + userId,
                    wsMessage
                );
            }

            notificationRepo.updateStatus(
                message.getNotificationId(),
                NotificationStatus.DELIVERED
            );

        } catch (Exception e) {
            handleFailure(message, e);
        }
    }
}

// WebSocket Configuration
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic", "/queue");
        config.setApplicationDestinationPrefixes("/app");
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
            .setAllowedOrigins("*")
            .withSockJS();
    }
}

// WebSocket Controller
@Controller
public class NotificationWebSocketController {

    private final InAppNotificationRepository inAppRepo;

    @MessageMapping("/notifications/mark-read")
    public void markAsRead(@Payload MarkReadRequest request, Principal principal) {
        inAppRepo.markAsRead(principal.getName(), request.getNotificationId());
    }

    @SubscribeMapping("/queue/notifications")
    public List<InAppNotification> subscribeToNotifications(Principal principal) {
        // Return unread notifications on subscribe
        return inAppRepo.findUnreadByUserId(principal.getName());
    }
}
```

---

## 6. Database Schema

### 6.1 Notification Service Database

```sql
-- Core notifications table
CREATE TABLE notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    external_id VARCHAR(100),
    external_type VARCHAR(50),  -- CAMPAIGN, ORDER, SYSTEM

    notification_type VARCHAR(20) NOT NULL,  -- TRANSACTIONAL, MARKETING, SYSTEM
    priority VARCHAR(10) NOT NULL DEFAULT 'MEDIUM',

    recipient_id BIGINT,
    recipient_email VARCHAR(255),
    recipient_phone VARCHAR(20),
    recipient_device_token VARCHAR(500),

    template_code VARCHAR(100),
    template_data JSONB,

    channels VARCHAR(50)[] NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

    scheduled_at TIMESTAMP,
    sent_at TIMESTAMP,
    delivered_at TIMESTAMP,
    read_at TIMESTAMP,

    retry_count INT DEFAULT 0,
    max_retries INT DEFAULT 3,
    next_retry_at TIMESTAMP,
    error_message TEXT,

    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_recipient FOREIGN KEY (recipient_id) REFERENCES users(id)
);

-- Channel delivery logs
CREATE TABLE notification_deliveries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    notification_id UUID NOT NULL REFERENCES notifications(id),

    channel VARCHAR(20) NOT NULL,
    provider VARCHAR(50),
    provider_message_id VARCHAR(200),

    status VARCHAR(20) NOT NULL,
    sent_at TIMESTAMP,
    delivered_at TIMESTAMP,

    error_code VARCHAR(50),
    error_message TEXT,

    latency_ms INT,
    cost_units DECIMAL(10, 4),

    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- In-app notifications
CREATE TABLE inapp_notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    notification_id UUID REFERENCES notifications(id),
    user_id VARCHAR(50) NOT NULL,

    type VARCHAR(20) NOT NULL,  -- BANNER, MODAL, TOAST, CARD
    title VARCHAR(200),
    message TEXT,
    image_url VARCHAR(500),
    action_text VARCHAR(100),
    action_url VARCHAR(500),

    is_read BOOLEAN DEFAULT FALSE,
    read_at TIMESTAMP,
    expires_at TIMESTAMP,

    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- User notification preferences
CREATE TABLE user_notification_preferences (
    user_id BIGINT PRIMARY KEY REFERENCES users(id),

    email_enabled BOOLEAN DEFAULT TRUE,
    sms_enabled BOOLEAN DEFAULT TRUE,
    push_enabled BOOLEAN DEFAULT TRUE,
    inapp_enabled BOOLEAN DEFAULT TRUE,

    quiet_hours_start TIME,
    quiet_hours_end TIME,
    timezone VARCHAR(50) DEFAULT 'UTC',

    max_emails_per_day INT DEFAULT 10,
    max_sms_per_day INT DEFAULT 5,
    max_push_per_hour INT DEFAULT 10,

    channel_preferences JSONB,

    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Device tokens for push notifications
CREATE TABLE user_devices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id BIGINT NOT NULL REFERENCES users(id),

    device_token VARCHAR(500) NOT NULL,
    platform VARCHAR(20) NOT NULL,  -- ANDROID, IOS, WEB
    device_name VARCHAR(100),
    app_version VARCHAR(20),

    is_active BOOLEAN DEFAULT TRUE,
    last_used_at TIMESTAMP,

    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    UNIQUE(user_id, device_token)
);

-- Indexes
CREATE INDEX idx_notifications_recipient ON notifications(recipient_id);
CREATE INDEX idx_notifications_status ON notifications(status);
CREATE INDEX idx_notifications_scheduled ON notifications(scheduled_at) WHERE status = 'PENDING';
CREATE INDEX idx_notifications_external ON notifications(external_id, external_type);

CREATE INDEX idx_deliveries_notification ON notification_deliveries(notification_id);
CREATE INDEX idx_deliveries_status ON notification_deliveries(status);

CREATE INDEX idx_inapp_user ON inapp_notifications(user_id);
CREATE INDEX idx_inapp_unread ON inapp_notifications(user_id, is_read) WHERE is_read = FALSE;

CREATE INDEX idx_devices_user ON user_devices(user_id);
CREATE INDEX idx_devices_token ON user_devices(device_token);
```

---

## 7. API Design

### 7.1 Notification Service API

```yaml
openapi: 3.0.0
info:
  title: Notification Service API
  version: 1.0.0

paths:
  /api/v1/notifications:
    post:
      summary: Send notification
      requestBody:
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/SendNotificationRequest'
      responses:
        '202':
          description: Notification accepted

  /api/v1/notifications/batch:
    post:
      summary: Send batch notifications
      requestBody:
        content:
          application/json:
            schema:
              type: array
              items:
                $ref: '#/components/schemas/SendNotificationRequest'
      responses:
        '202':
          description: Notifications accepted

  /api/v1/notifications/{id}:
    get:
      summary: Get notification status
      responses:
        '200':
          description: Notification details

  /api/v1/notifications/{id}/cancel:
    post:
      summary: Cancel pending notification
      responses:
        '200':
          description: Notification cancelled

  /api/v1/users/{userId}/notifications:
    get:
      summary: Get user's in-app notifications
      parameters:
        - name: unreadOnly
          in: query
          schema:
            type: boolean
        - name: page
          in: query
          schema:
            type: integer
      responses:
        '200':
          description: List of notifications

  /api/v1/users/{userId}/notifications/mark-read:
    post:
      summary: Mark notifications as read
      requestBody:
        content:
          application/json:
            schema:
              type: object
              properties:
                notificationIds:
                  type: array
                  items:
                    type: string
      responses:
        '200':
          description: Marked as read

  /api/v1/users/{userId}/preferences:
    get:
      summary: Get user notification preferences
    put:
      summary: Update user notification preferences

  /api/v1/users/{userId}/devices:
    get:
      summary: Get user's registered devices
    post:
      summary: Register device for push notifications
    delete:
      summary: Unregister device

components:
  schemas:
    SendNotificationRequest:
      type: object
      required:
        - recipientId
        - templateCode
        - channels
      properties:
        recipientId:
          type: string
        recipientEmail:
          type: string
        recipientPhone:
          type: string
        channels:
          type: array
          items:
            type: string
            enum: [EMAIL, SMS, PUSH, IN_APP, WEBSOCKET]
        templateCode:
          type: string
        templateData:
          type: object
        priority:
          type: string
          enum: [LOW, MEDIUM, HIGH, CRITICAL]
        scheduledAt:
          type: string
          format: date-time
        externalId:
          type: string
        externalType:
          type: string
```

### 7.2 Integration Examples

```java
// Campaign Service Integration
@Service
public class CampaignNotificationService {

    private final NotificationClient notificationClient;

    public void sendCampaignNotifications(Campaign campaign, List<Recipient> recipients) {
        List<SendNotificationRequest> requests = recipients.stream()
            .map(recipient -> SendNotificationRequest.builder()
                .recipientId(recipient.getId().toString())
                .recipientEmail(recipient.getEmail())
                .recipientPhone(recipient.getPhone())
                .channels(campaign.getChannels())
                .templateCode(campaign.getTemplate().getCode())
                .templateData(buildTemplateData(campaign, recipient))
                .priority(campaign.getPriority())
                .externalId(campaign.getId().toString())
                .externalType("CAMPAIGN")
                .build())
            .toList();

        notificationClient.sendBatch(requests);
    }
}

// Order Service Integration (Transactional)
@Service
public class OrderNotificationService {

    private final NotificationClient notificationClient;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderCreated(OrderCreatedEvent event) {
        notificationClient.send(SendNotificationRequest.builder()
            .recipientId(event.getUserId())
            .channels(List.of("EMAIL", "PUSH", "IN_APP"))
            .templateCode("ORDER_CONFIRMATION")
            .templateData(Map.of(
                "orderId", event.getOrderId(),
                "orderTotal", event.getTotal(),
                "items", event.getItems()
            ))
            .priority("HIGH")
            .externalId(event.getOrderId())
            .externalType("ORDER")
            .build());
    }
}
```

---

## 8. Frontend Integration

### 8.1 In-App Notification Component (React)

```tsx
// hooks/useNotifications.ts
import { useEffect, useState, useCallback } from 'react';
import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';

interface Notification {
  id: string;
  type: 'BANNER' | 'MODAL' | 'TOAST' | 'CARD';
  title: string;
  message: string;
  actionText?: string;
  actionUrl?: string;
  isRead: boolean;
  createdAt: string;
}

export function useNotifications() {
  const [notifications, setNotifications] = useState<Notification[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [connected, setConnected] = useState(false);

  useEffect(() => {
    const client = new Client({
      webSocketFactory: () => new SockJS('/ws'),
      onConnect: () => {
        setConnected(true);

        // Subscribe to personal notifications
        client.subscribe('/user/queue/notifications', (message) => {
          const notification = JSON.parse(message.body);
          setNotifications(prev => [notification, ...prev]);
          setUnreadCount(prev => prev + 1);

          // Show toast for new notification
          showToast(notification);
        });
      },
      onDisconnect: () => setConnected(false),
    });

    client.activate();

    return () => {
      client.deactivate();
    };
  }, []);

  const markAsRead = useCallback(async (notificationIds: string[]) => {
    await fetch('/api/v1/users/me/notifications/mark-read', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ notificationIds }),
    });

    setNotifications(prev =>
      prev.map(n =>
        notificationIds.includes(n.id) ? { ...n, isRead: true } : n
      )
    );
    setUnreadCount(prev => Math.max(0, prev - notificationIds.length));
  }, []);

  return {
    notifications,
    unreadCount,
    connected,
    markAsRead,
  };
}

// components/NotificationBell.tsx
export function NotificationBell() {
  const { notifications, unreadCount, markAsRead } = useNotifications();
  const [isOpen, setIsOpen] = useState(false);

  return (
    <div className="relative">
      <button onClick={() => setIsOpen(!isOpen)} className="relative">
        <BellIcon className="h-6 w-6" />
        {unreadCount > 0 && (
          <span className="absolute -top-1 -right-1 bg-red-500 text-white text-xs rounded-full h-5 w-5 flex items-center justify-center">
            {unreadCount > 99 ? '99+' : unreadCount}
          </span>
        )}
      </button>

      {isOpen && (
        <div className="absolute right-0 mt-2 w-80 bg-white rounded-lg shadow-lg z-50">
          <div className="p-4 border-b flex justify-between items-center">
            <h3 className="font-semibold">Notifications</h3>
            <button
              onClick={() => markAsRead(notifications.filter(n => !n.isRead).map(n => n.id))}
              className="text-sm text-blue-600"
            >
              Mark all read
            </button>
          </div>

          <div className="max-h-96 overflow-y-auto">
            {notifications.length === 0 ? (
              <p className="p-4 text-gray-500 text-center">No notifications</p>
            ) : (
              notifications.map(notification => (
                <NotificationItem
                  key={notification.id}
                  notification={notification}
                  onRead={() => markAsRead([notification.id])}
                />
              ))
            )}
          </div>
        </div>
      )}
    </div>
  );
}
```

### 8.2 Push Notification Setup (Service Worker)

```javascript
// public/sw.js
self.addEventListener('push', function(event) {
  const data = event.data.json();

  const options = {
    body: data.body,
    icon: '/icon-192.png',
    badge: '/badge-72.png',
    image: data.imageUrl,
    data: {
      url: data.actionUrl,
      notificationId: data.notificationId,
    },
    actions: data.actionText ? [
      { action: 'open', title: data.actionText }
    ] : [],
  };

  event.waitUntil(
    self.registration.showNotification(data.title, options)
  );
});

self.addEventListener('notificationclick', function(event) {
  event.notification.close();

  if (event.action === 'open' || !event.action) {
    const url = event.notification.data.url || '/';
    event.waitUntil(clients.openWindow(url));
  }
});

// Register service worker and push subscription
async function subscribeToPush() {
  const registration = await navigator.serviceWorker.register('/sw.js');

  const subscription = await registration.pushManager.subscribe({
    userVisibleOnly: true,
    applicationServerKey: urlBase64ToUint8Array(VAPID_PUBLIC_KEY),
  });

  // Send subscription to server
  await fetch('/api/v1/users/me/devices', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      deviceToken: JSON.stringify(subscription),
      platform: 'WEB',
      deviceName: navigator.userAgent,
    }),
  });
}
```

---

## 9. Scaling & Performance

### 9.1 Horizontal Scaling

```yaml
# kubernetes/notification-worker-deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: email-worker
spec:
  replicas: 3
  selector:
    matchLabels:
      app: email-worker
  template:
    spec:
      containers:
        - name: email-worker
          image: notification/email-worker:latest
          resources:
            requests:
              memory: "512Mi"
              cpu: "250m"
            limits:
              memory: "1Gi"
              cpu: "500m"
          env:
            - name: RABBITMQ_CONCURRENCY
              value: "5-10"
---
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: email-worker-hpa
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: email-worker
  minReplicas: 2
  maxReplicas: 10
  metrics:
    - type: External
      external:
        metric:
          name: rabbitmq_queue_messages
          selector:
            matchLabels:
              queue: email.send.queue
        target:
          type: AverageValue
          averageValue: "100"
```

### 9.2 Rate Limiting Strategy

```java
@Service
public class NotificationRateLimiter {

    private final RedisTemplate<String, String> redis;

    // Per-user rate limiting
    public boolean checkUserLimit(String userId, NotificationChannel channel) {
        String key = String.format("ratelimit:user:%s:%s:%s",
            userId, channel, LocalDate.now());

        Long count = redis.opsForValue().increment(key);
        if (count == 1) {
            redis.expire(key, Duration.ofDays(1));
        }

        int limit = getLimitForChannel(channel);
        return count <= limit;
    }

    // Per-provider rate limiting
    public boolean checkProviderLimit(String provider) {
        String key = String.format("ratelimit:provider:%s:%d",
            provider, System.currentTimeMillis() / 60000); // per minute

        Long count = redis.opsForValue().increment(key);
        if (count == 1) {
            redis.expire(key, Duration.ofMinutes(2));
        }

        int limit = getProviderRateLimit(provider);
        return count <= limit;
    }
}
```

### 9.3 Caching Strategy

```java
@Configuration
public class CacheConfig {

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofMinutes(10))
            .serializeValuesWith(SerializationPair.fromSerializer(new GenericJackson2JsonRedisSerializer()));

        return RedisCacheManager.builder(connectionFactory)
            .cacheDefaults(config)
            .withCacheConfiguration("templates",
                config.entryTtl(Duration.ofHours(1)))
            .withCacheConfiguration("userPreferences",
                config.entryTtl(Duration.ofMinutes(5)))
            .build();
    }
}

@Service
public class TemplateService {

    @Cacheable(value = "templates", key = "#code")
    public NotificationTemplate getTemplate(String code) {
        return templateRepository.findByCode(code)
            .orElseThrow(() -> new TemplateNotFoundException(code));
    }
}
```

---

## 10. Monitoring & Observability

### 10.1 Metrics (Prometheus)

```java
@Component
public class NotificationMetrics {

    private final MeterRegistry registry;

    private final Counter notificationsSent;
    private final Counter notificationsFailed;
    private final Timer sendLatency;
    private final Gauge queueSize;

    public NotificationMetrics(MeterRegistry registry) {
        this.registry = registry;

        this.notificationsSent = Counter.builder("notifications.sent")
            .tag("channel", "")
            .register(registry);

        this.notificationsFailed = Counter.builder("notifications.failed")
            .tag("channel", "")
            .tag("error", "")
            .register(registry);

        this.sendLatency = Timer.builder("notifications.send.latency")
            .tag("channel", "")
            .register(registry);
    }

    public void recordSent(NotificationChannel channel) {
        notificationsSent.increment();
        registry.counter("notifications.sent", "channel", channel.name()).increment();
    }

    public void recordLatency(NotificationChannel channel, long latencyMs) {
        sendLatency.record(Duration.ofMillis(latencyMs));
    }
}
```

### 10.2 Distributed Tracing (OpenTelemetry)

```java
@Component
public class NotificationTracing {

    private final Tracer tracer;

    public void startNotificationSpan(NotificationMessage message) {
        Span span = tracer.spanBuilder("notification.process")
            .setAttribute("notification.id", message.getNotificationId())
            .setAttribute("notification.channel", message.getChannel().name())
            .setAttribute("notification.priority", message.getPriority().name())
            .startSpan();

        try (Scope scope = span.makeCurrent()) {
            // Process notification
        } finally {
            span.end();
        }
    }
}
```

---

## 11. Implementation Roadmap

### Phase 1: Foundation (2-3 weeks)
- [ ] Setup notification-service project structure
- [ ] Define domain models and database schema
- [ ] Implement basic notification API
- [ ] Migrate email sending to new service
- [ ] Setup message queue infrastructure

### Phase 2: Multi-Channel (3-4 weeks)
- [ ] Implement SMS worker (Twilio integration)
- [ ] Implement Push notification worker (FCM/APNS)
- [ ] Implement In-App notification worker
- [ ] User preference management
- [ ] Channel routing logic

### Phase 3: Real-time (2 weeks)
- [ ] WebSocket infrastructure setup
- [ ] Real-time notification delivery
- [ ] Frontend notification components
- [ ] Push notification service worker

### Phase 4: Advanced Features (2-3 weeks)
- [ ] Rate limiting implementation
- [ ] Retry and fallback mechanisms
- [ ] Template management service
- [ ] Batch notification support
- [ ] Scheduling and quiet hours

### Phase 5: Analytics & Monitoring (2 weeks)
- [ ] Event tracking system
- [ ] Analytics service
- [ ] Dashboards and reporting
- [ ] Alerting setup

### Phase 6: Scale & Optimize (Ongoing)
- [ ] Performance optimization
- [ ] Kubernetes deployment
- [ ] Auto-scaling configuration
- [ ] Cost optimization

---

## 12. Cost Estimation

| Channel | Provider | Pricing (approx) |
|---------|----------|------------------|
| Email | SendGrid | $0.00025/email (50k+ tier) |
| Email | AWS SES | $0.0001/email |
| SMS | Twilio | $0.0075/SMS (US) |
| SMS | Vonage | $0.0065/SMS (US) |
| Push | FCM | Free |
| Push | APNS | Free |
| In-App | Self-hosted | Infrastructure cost only |
| WebSocket | Self-hosted | Infrastructure cost only |

---

## 13. Security Considerations

1. **Data Protection**
   - Encrypt PII at rest and in transit
   - Mask sensitive data in logs
   - GDPR/CCPA compliance for user preferences

2. **Rate Limiting**
   - Per-user limits to prevent spam
   - Per-provider limits to stay within quotas
   - DDoS protection at API gateway

3. **Authentication**
   - Service-to-service authentication (mTLS)
   - API key rotation for external providers
   - Webhook signature verification

4. **Audit Trail**
   - Log all notification events
   - Track consent and opt-out changes
   - Maintain delivery receipts

---

## Conclusion

Kiến trúc này cho phép:
- **Scalability**: Horizontal scaling cho từng channel worker
- **Flexibility**: Dễ dàng thêm channel mới
- **Reliability**: Retry mechanisms và fallback chains
- **Observability**: Full tracing và metrics
- **User Control**: Granular notification preferences

Bắt đầu với Phase 1 và iterate based on actual usage patterns.
