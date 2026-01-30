

# 1️⃣ Tóm tắt hệ thống hiện tại (để chắc là hiểu đúng)

```
Campaign created
   ↓
Fanout worker
   ↓
Fetch batch emails
   ↓
Queue SEND
   ↓
Send worker
   ↓
Success → done
Fail → Queue RETRY (delay 1 phút)
   ↓
Sau 1 phút → Queue SEND
   ↓
Retry tối đa 3 lần
   ↓
Fail → DLQ
```

---

# 2️⃣ Những điểm LÀM ĐÚNG (đánh giá cao)

### ✅ 1. Có tách SEND / RETRY / DLQ

👉 Đây là **best practice**.

* Không retry inline
* Không block worker
* Có DLQ để forensic

💯 **Điểm cộng lớn**

---

### ✅ 2. Retry có giới hạn (3 lần)

👉 Tránh retry vô hạn → tránh queue bị “bệnh mãn tính”

---

### ✅ 3. Retry có delay (1 phút)

👉 Không retry ngay lập tức
👉 Đã **tránh được retry storm level thấp**

---

### ✅ 4. Fanout tách khỏi send

👉 Campaign lớn không làm nghẽn send path
👉 Scale tốt

---

# 3️⃣ Các vấn đề NGUY HIỂM (đây là chỗ cần chỉnh)

## 🚨 1. Retry delay cố định 1 phút → retry đồng loạt

Đây là **vấn đề lớn nhất**.

### Điều gì xảy ra khi SMTP throttle?

* 50k email fail trong 1 phút
* 50k email → retry queue
* **Đúng 1 phút sau: 50k email quay lại SEND cùng lúc**

➡️ **Retry storm theo nhịp 1 phút**
➡️ Downstream chưa kịp recover đã bị dập tiếp

📌 Bạn đang có **“retry storm theo chu kỳ”**

---

## 🚨 2. Retry queue chỉ là “parking lot”, không phải control

Retry hiện tại:

* Không backoff
* Không jitter
* Không phân loại lỗi

👉 Retry của bạn **chỉ bị trễ**, không được **điều tiết**

---

## 🚨 3. Retry và send dùng chung queue SEND

Điều này rất nguy hiểm khi có sự cố.

### Kịch bản xấu:

* Retry 40k email
* Email mới 10k
* Retry quay lại SEND → **đè chết email mới**

➡️ Starvation
➡️ SLA email mới fail

---

## 🚨 4. Không thấy Global rate limit

Mình **chưa thấy**:

* Token bucket
* Global throttle theo SMTP quota

👉 Nếu scale worker:

* Retry × worker = load nhân lên

---

## 🚨 5. Fanout fetch batch → spike ngay từ đầu

Nếu campaign lớn:

* Fanout đẩy **ồ ạt** vào SEND
* Không có pacing

➡️ Gây spike **ngay cả khi không có retry**

---

# 4️⃣ Đánh giá theo NFR (thẳng thắn)

| NFR           | Đánh giá                      |
| ------------- | ----------------------------- |
| Throughput    | ⚠️ burst tốt, sustain kém     |
| Stability     | ❌ dễ retry storm              |
| Scalability   | ⚠️ scale worker = tăng rủi ro |
| Fairness      | ❌ retry ăn thịt email mới     |
| Observability | ❓ chưa thấy mention           |

---

1️⃣ Fanout có pacing là LÀM GÌ?
Fanout hiện tại của bạn đang làm:

Khi campaign created → fetch toàn bộ email → đẩy hết vào SEND queue

👉 Đây gọi là burst fanout.

Fanout có pacing là:

Không đẩy ồ ạt, mà chia nhỏ (chunk) và đẩy theo tốc độ có kiểm soát, phù hợp với khả năng gửi thực tế của hệ thống.

2️⃣ TẠI SAO phải làm fanout có pacing?
🚨 Vấn đề 1: Queue spike (ngay cả khi send khỏe)

Ví dụ:

Campaign: 500k email

Fanout đẩy 500k message trong vài giây

Hậu quả:

Queue depth spike

Worker scale lên đột ngột

Redis quota, SMTP, CPU đều bị “đánh úp”

👉 Sập không phải vì send chậm, mà vì fanout quá nhanh

🚨 Vấn đề 2: Retry + Fanout = nhân đôi thảm họa

Khi SMTP throttle:

Retry queue bắt đầu phình

Fanout vẫn tiếp tục bơm mail mới

➡️ Retry chưa xử lý xong
➡️ Mail mới tiếp tục chồng
➡️ Không thể recover

🚨 Vấn đề 3: Mất kiểm soát SLA & fairness

Campaign lớn chiếm hết SEND queue

Campaign nhỏ phía sau bị starvation

Không đảm bảo “send trong X phút”