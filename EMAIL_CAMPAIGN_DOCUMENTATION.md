# Email Campaign Management System - Documentation

## 1. Tổng Quan Hệ Thống

Đây là hệ thống quản lý chiến dịch email marketing được xây dựng với Spring Boot. Hệ thống cho phép:
- Quản lý chiến dịch email (tạo, lên lịch, gửi, theo dõi)
- Quản lý template email với biến động
- Quản lý danh sách người nhận
- Hỗ trợ nhiều nhà cung cấp email (SMTP, Mailgun, SendGrid)
- Theo dõi trạng thái gửi email và retry tự động
- Dashboard thống kê tổng quan

---

## 2. Danh Sách Endpoints

### 2.1 Authentication (`/api/v1/auth`)

| Method | Endpoint | Mô tả | Request Body |
|--------|----------|-------|--------------|
| POST | `/register` | Đăng ký user mới | `CreateUserRequest` |

**TODO:** Login, Logout, Refresh Token

---

### 2.2 User Management (`/api/v1/users`)

| Method | Endpoint | Mô tả | Params/Body |
|--------|----------|-------|-------------|
| GET | `/` | Danh sách users | `page, size, sortBy, direction` |
| GET | `/{id}` | Chi tiết user | `id` |
| PUT | `/{id}` | Cập nhật user | `UpdateUserRequest` |
| DELETE | `/{id}` | Xóa user (soft) | `id` |

---

### 2.3 Campaign Management (`/api/v1/campaigns`)

| Method | Endpoint | Mô tả | Params/Body |
|--------|----------|-------|-------------|
| GET | `/` | Danh sách campaigns | `page, size, sortBy, direction` |
| GET | `/status/{status}` | Lọc theo trạng thái | `DRAFT, SCHEDULED, RUNNING, PAUSED, COMPLETED, FAILED, CANCELLED` |
| GET | `/search` | Tìm kiếm | `keyword, page, size` |
| GET | `/{id}` | Chi tiết campaign | `id` |
| POST | `/` | Tạo campaign | `CreateCampaignRequest` |
| PUT | `/{id}` | Cập nhật campaign | `UpdateCampaignRequest` |
| DELETE | `/{id}` | Xóa campaign | `id` |
| POST | `/{id}/schedule` | Lên lịch gửi | `scheduledAt` |
| POST | `/{id}/send` | Gửi ngay | - |
| POST | `/{id}/pause` | Tạm dừng | - |
| POST | `/{id}/resume` | Tiếp tục | - |
| POST | `/{id}/cancel` | Hủy campaign | - |

---

### 2.4 Email Template (`/api/v1/templates`)

| Method | Endpoint | Mô tả | Params/Body |
|--------|----------|-------|-------------|
| GET | `/` | Danh sách templates | `page, size, sortBy, direction` |
| GET | `/active` | Templates đang hoạt động | `page, size` |
| GET | `/search` | Tìm kiếm | `keyword, page, size` |
| GET | `/{id}` | Chi tiết template | `id` |
| POST | `/` | Tạo template | `CreateTemplateRequest` |
| PUT | `/{id}` | Cập nhật template | `UpdateTemplateRequest` |
| DELETE | `/{id}` | Xóa template | `id` |
| POST | `/{id}/clone` | Clone template | `newName` |
| POST | `/{id}/preview` | Xem trước | `Map<String, Object>` variables |

---

### 2.5 Recipient Management (`/api/v1/recipients`)

| Method | Endpoint | Mô tả | Params/Body |
|--------|----------|-------|-------------|
| GET | `/` | Danh sách recipients | `page, size, sortBy, direction` |
| GET | `/search` | Tìm kiếm | `keyword, page, size` |
| GET | `/{id}` | Chi tiết recipient | `id` |
| POST | `/` | Tạo recipient | `CreateRecipientRequest` |
| PUT | `/{id}` | Cập nhật recipient | `UpdateRecipientRequest` |
| DELETE | `/{id}` | Xóa recipient | `id` |
| POST | `/import` | Import CSV | `file, defaultTags` |
| GET | `/export` | Export CSV | `recipientIds` (optional) |

---

### 2.6 Email Provider (`/api/v1/providers`)

| Method | Endpoint | Mô tả | Params/Body |
|--------|----------|-------|-------------|
| GET | `/` | Danh sách providers | `page, size` |
| GET | `/active` | Providers đang hoạt động | `page, size` |
| GET | `/default` | Provider mặc định | - |
| GET | `/{id}` | Chi tiết provider | `id` |
| POST | `/` | Tạo provider | `CreateEmailProviderRequest` |
| POST | `/{id}/set-default` | Đặt làm mặc định | `id` |
| POST | `/{id}/test` | Test kết nối | `id` |
| DELETE | `/{id}` | Xóa provider | `id` |

---

### 2.7 Email Logs (`/api/v1/email-logs`)

| Method | Endpoint | Mô tả | Params/Body |
|--------|----------|-------|-------------|
| GET | `/campaign/{campaignId}` | Logs theo campaign | `page, size, sortBy, direction` |
| GET | `/status/{status}` | Logs theo trạng thái | `PENDING, QUEUED, SENT, FAILED, RETRYING, BOUNCED` |
| GET | `/campaign/{campaignId}/status/{status}` | Lọc cả hai | - |
| GET | `/{id}` | Chi tiết log | `id` |
| POST | `/{id}/retry` | Gửi lại | `id` |

---

### 2.8 Dashboard (`/api/v1/dashboard`)

| Method | Endpoint | Mô tả | Response |
|--------|----------|-------|----------|
| GET | `/stats` | Thống kê tổng quan | `DashboardStatsResponse` |

---

## 3. Entities & Relationships

```
┌─────────────┐       ┌──────────────────┐       ┌─────────────┐
│    User     │──────>│    Campaign      │<──────│  Template   │
└─────────────┘       └──────────────────┘       └─────────────┘
       │                      │ │                       │
       │                      │ │                       │
       v                      │ v                       v
┌─────────────┐       ┌──────────────────┐       (self-ref)
│  Recipient  │<──────│CampaignRecipient │
└─────────────┘       └──────────────────┘
       │                      │
       │                      v
       │              ┌──────────────────┐       ┌─────────────┐
       └─────────────>│    EmailLog      │<──────│  Provider   │
                      └──────────────────┘       └─────────────┘
```

---

## 4. Enums

### Campaign Status
| Value | Mô tả |
|-------|-------|
| `DRAFT` | Đang soạn thảo |
| `SCHEDULED` | Đã lên lịch |
| `RUNNING` | Đang gửi |
| `PAUSED` | Tạm dừng |
| `COMPLETED` | Hoàn thành |
| `FAILED` | Thất bại |
| `CANCELLED` | Đã hủy |

### Email Status
| Value | Mô tả |
|-------|-------|
| `PENDING` | Chờ xử lý |
| `QUEUED` | Trong hàng đợi |
| `SENT` | Đã gửi |
| `FAILED` | Thất bại |
| `RETRYING` | Đang thử lại |
| `BOUNCED` | Bị trả lại |

### User Role
| Value | Mô tả |
|-------|-------|
| `ADMIN` | Quản trị viên |
| `MANAGER` | Quản lý |
| `VIEWER` | Chỉ xem |

### Provider Type
| Value | Mô tả |
|-------|-------|
| `SMTP` | SMTP Server |
| `MAILGUN` | Mailgun API |
| `SENDGRID` | SendGrid API |

---

## 5. Các Màn Hình Giao Diện Cần Xây Dựng

### 5.1 Authentication Screens

#### 5.1.1 Login Page
- **Route:** `/login`
- **Components:** Form đăng nhập (email, password), "Quên mật khẩu" link
- **Chức năng:** Đăng nhập, validation, redirect sau khi login

#### 5.1.2 Register Page
- **Route:** `/register`
- **Components:** Form đăng ký (email, password, confirm password, full name)
- **Chức năng:** Đăng ký tài khoản mới

#### 5.1.3 Forgot Password Page
- **Route:** `/forgot-password`
- **Components:** Form nhập email để reset password

---

### 5.2 Dashboard

#### 5.2.1 Main Dashboard
- **Route:** `/dashboard` hoặc `/`
- **Components:**
  - Stat cards: Total Campaigns, Active Campaigns, Total Recipients, Emails Sent, Failed, Success Rate
  - Chart: Emails sent over time (line/bar chart)
  - Recent campaigns table
  - Quick actions (Create Campaign, Add Recipients)
- **API:** `GET /api/v1/dashboard/stats`

---

### 5.3 Campaign Management

#### 5.3.1 Campaign List
- **Route:** `/campaigns`
- **Components:**
  - Search bar và filters (by status)
  - Data table với pagination
  - Status badges (màu theo trạng thái)
  - Actions: View, Edit, Delete, Send, Pause, Resume, Cancel
  - Create button
- **API:** `GET /api/v1/campaigns`, `GET /api/v1/campaigns/status/{status}`, `GET /api/v1/campaigns/search`

#### 5.3.2 Campaign Detail
- **Route:** `/campaigns/{id}`
- **Components:**
  - Campaign info card (name, description, status, schedule)
  - Progress stats (sent, failed, pending, bounced, success rate)
  - Progress bar
  - Action buttons (Send, Pause, Resume, Cancel)
  - Email logs table với filter theo status
  - Template preview
- **API:** `GET /api/v1/campaigns/{id}`, `GET /api/v1/email-logs/campaign/{id}`

#### 5.3.3 Campaign Create/Edit
- **Route:** `/campaigns/create`, `/campaigns/{id}/edit`
- **Components:**
  - Form: Name, Description
  - Template selector (dropdown/modal)
  - Recipients selector (multi-select hoặc filter)
  - Advanced settings: Batch size, Rate limit, Max retries, Provider selection
  - Schedule datetime picker
  - Preview section
- **API:** `POST /api/v1/campaigns`, `PUT /api/v1/campaigns/{id}`

---

### 5.4 Email Template Management

#### 5.4.1 Template List
- **Route:** `/templates`
- **Components:**
  - Search bar và filters (by category, active status)
  - Grid/List view toggle
  - Template cards (name, subject, usage count, last used)
  - Actions: View, Edit, Clone, Delete
  - Create button
- **API:** `GET /api/v1/templates`, `GET /api/v1/templates/active`, `GET /api/v1/templates/search`

#### 5.4.2 Template Detail
- **Route:** `/templates/{id}`
- **Components:**
  - Template info (name, description, category, tags)
  - Subject và body preview
  - Variables list (tự động extract)
  - Usage stats
  - Clone và Edit buttons
- **API:** `GET /api/v1/templates/{id}`

#### 5.4.3 Template Create/Edit
- **Route:** `/templates/create`, `/templates/{id}/edit`
- **Components:**
  - Form: Name, Description, Category
  - Subject input với variable hints
  - **Rich Text Editor / HTML Editor** cho email body
  - Plain text version (optional)
  - Tags input
  - **Live Preview Panel** với test variables
  - Variables auto-detection display
- **API:** `POST /api/v1/templates`, `PUT /api/v1/templates/{id}`, `POST /api/v1/templates/{id}/preview`

---

### 5.5 Recipient Management

#### 5.5.1 Recipient List
- **Route:** `/recipients`
- **Components:**
  - Search bar (by email, name, company)
  - Filter by tags, subscription status
  - Data table với pagination
  - Bulk actions (Delete, Export selected)
  - Import/Export buttons
  - Create button
- **API:** `GET /api/v1/recipients`, `GET /api/v1/recipients/search`

#### 5.5.2 Recipient Detail
- **Route:** `/recipients/{id}`
- **Components:**
  - Contact info card (email, name, phone, company)
  - Tags display/edit
  - Metadata display (key-value pairs)
  - Subscription status toggle
  - Bounce count và warning
  - Email history (campaigns received)
- **API:** `GET /api/v1/recipients/{id}`

#### 5.5.3 Recipient Create/Edit
- **Route:** `/recipients/create`, `/recipients/{id}/edit`
- **Components:**
  - Form: Email, Full name, Phone, Company
  - Tags input (multi-select/chips)
  - Metadata editor (dynamic key-value pairs)
  - Active/Subscribed toggles
- **API:** `POST /api/v1/recipients`, `PUT /api/v1/recipients/{id}`

#### 5.5.4 Recipient Import Modal
- **Route:** Modal từ `/recipients`
- **Components:**
  - File upload dropzone (CSV)
  - Column mapping preview
  - Default tags input
  - Import progress
  - Result summary (success, duplicate, errors)
- **API:** `POST /api/v1/recipients/import`

---

### 5.6 Email Provider Management

#### 5.6.1 Provider List
- **Route:** `/providers` hoặc `/settings/providers`
- **Components:**
  - Provider cards/table
  - Type icon (SMTP, Mailgun, SendGrid)
  - Status indicator (Active, Default, Health status)
  - Rate limits display
  - Daily quota progress
  - Actions: Edit, Test, Set Default, Delete
  - Create button
- **API:** `GET /api/v1/providers`, `GET /api/v1/providers/active`

#### 5.6.2 Provider Create/Edit
- **Route:** `/providers/create`, `/providers/{id}/edit`
- **Components:**
  - Type selector (SMTP, Mailgun, SendGrid)
  - Dynamic config form based on type:
    - **SMTP:** Host, Port, Username, Password, Use TLS
    - **Mailgun:** API Key, Domain, Region
    - **SendGrid:** API Key
  - Rate limits: Per minute, Per hour, Per day
  - Daily quota
  - Priority setting
  - Test connection button
- **API:** `POST /api/v1/providers`, `POST /api/v1/providers/{id}/test`

---

### 5.7 Email Logs

#### 5.7.1 Email Logs Page
- **Route:** `/email-logs` hoặc accessible from Campaign Detail
- **Components:**
  - Filters: Campaign, Status
  - Data table với pagination
  - Status badges
  - Retry button cho failed emails
  - Detail modal/drawer
- **API:** `GET /api/v1/email-logs/campaign/{id}`, `GET /api/v1/email-logs/status/{status}`

#### 5.7.2 Email Log Detail Modal
- **Components:**
  - Recipient info
  - Email subject và body preview
  - Status timeline
  - Error details (if failed)
  - Provider info
  - Timestamps (queued, sent, failed)
  - Retry button
- **API:** `GET /api/v1/email-logs/{id}`, `POST /api/v1/email-logs/{id}/retry`

---

### 5.8 User Management (Admin)

#### 5.8.1 User List
- **Route:** `/users` hoặc `/settings/users`
- **Components:**
  - Data table với pagination
  - Role badges
  - Active status toggle
  - Actions: Edit, Delete
  - Create button
- **API:** `GET /api/v1/users`

#### 5.8.2 User Create/Edit
- **Route:** Modal hoặc `/users/{id}/edit`
- **Components:**
  - Form: Email, Full name, Role selector, Active toggle
- **API:** `PUT /api/v1/users/{id}`

---

### 5.9 Settings

#### 5.9.1 Profile Settings
- **Route:** `/settings/profile`
- **Components:**
  - Update profile form (name, email)
  - Change password form

#### 5.9.2 System Settings
- **Route:** `/settings/system`
- **Components:**
  - Default email settings
  - Notification preferences

---

## 6. UI/UX Design Requirements

### 6.1 Design Style

**Recommended Style: Modern SaaS Dashboard**
- Clean, minimal interface
- Card-based layouts
- Subtle shadows và rounded corners
- Consistent spacing và typography
- Data-driven visualizations
- Responsive design (Desktop-first, mobile-friendly)

**UI Framework Suggestions:**
- **Next.js + Tailwind CSS** (recommended - đã setup CORS cho localhost:3000)
- shadcn/ui components
- Headless UI cho accessible components

---

### 6.2 Color Palette

#### Primary Colors
```
Primary Blue:     #3B82F6 (bg-blue-500)     - Main actions, links
Primary Dark:     #1E40AF (bg-blue-800)     - Hover states, headers
```

#### Secondary Colors
```
Success Green:    #10B981 (bg-emerald-500)  - Success states, SENT status
Warning Yellow:   #F59E0B (bg-amber-500)    - Warning, PENDING, SCHEDULED
Error Red:        #EF4444 (bg-red-500)      - Errors, FAILED, BOUNCED
Info Cyan:        #06B6D4 (bg-cyan-500)     - Info messages, QUEUED
Purple:           #8B5CF6 (bg-violet-500)   - RUNNING status
```

#### Neutral Colors
```
Background:       #F9FAFB (bg-gray-50)      - Page background
Card Background:  #FFFFFF (bg-white)        - Cards, modals
Border:           #E5E7EB (border-gray-200) - Dividers, borders
Text Primary:     #111827 (text-gray-900)   - Main text
Text Secondary:   #6B7280 (text-gray-500)   - Secondary text
Text Muted:       #9CA3AF (text-gray-400)   - Placeholders
```

#### Status Badge Colors
```css
/* Campaign Status */
.status-draft      { background: #E5E7EB; color: #374151; }  /* Gray */
.status-scheduled  { background: #FEF3C7; color: #92400E; }  /* Amber */
.status-running    { background: #EDE9FE; color: #5B21B6; }  /* Violet */
.status-paused     { background: #FFEDD5; color: #C2410C; }  /* Orange */
.status-completed  { background: #D1FAE5; color: #065F46; }  /* Green */
.status-failed     { background: #FEE2E2; color: #991B1B; }  /* Red */
.status-cancelled  { background: #F3F4F6; color: #4B5563; }  /* Gray */

/* Email Status */
.email-pending     { background: #FEF3C7; color: #92400E; }  /* Amber */
.email-queued      { background: #CFFAFE; color: #0E7490; }  /* Cyan */
.email-sent        { background: #D1FAE5; color: #065F46; }  /* Green */
.email-failed      { background: #FEE2E2; color: #991B1B; }  /* Red */
.email-retrying    { background: #FFEDD5; color: #C2410C; }  /* Orange */
.email-bounced     { background: #FCE7F3; color: #9D174D; }  /* Pink */

/* User Role */
.role-admin        { background: #EDE9FE; color: #5B21B6; }  /* Violet */
.role-manager      { background: #DBEAFE; color: #1E40AF; }  /* Blue */
.role-viewer       { background: #E5E7EB; color: #374151; }  /* Gray */
```

---

### 6.3 Typography

```css
/* Font Family */
font-family: 'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif;

/* Headings */
h1: 2rem (32px), font-weight: 700, line-height: 1.2
h2: 1.5rem (24px), font-weight: 600, line-height: 1.3
h3: 1.25rem (20px), font-weight: 600, line-height: 1.4
h4: 1rem (16px), font-weight: 600, line-height: 1.5

/* Body */
body: 0.875rem (14px), font-weight: 400, line-height: 1.5
small: 0.75rem (12px), font-weight: 400, line-height: 1.5
```

---

### 6.4 Component Specifications

#### Buttons
```css
/* Primary Button */
.btn-primary {
  background: #3B82F6;
  color: white;
  padding: 0.5rem 1rem;
  border-radius: 0.375rem;
  font-weight: 500;
}
.btn-primary:hover { background: #2563EB; }

/* Secondary Button */
.btn-secondary {
  background: white;
  color: #374151;
  border: 1px solid #D1D5DB;
  padding: 0.5rem 1rem;
  border-radius: 0.375rem;
}

/* Danger Button */
.btn-danger {
  background: #EF4444;
  color: white;
}
```

#### Cards
```css
.card {
  background: white;
  border-radius: 0.5rem;
  box-shadow: 0 1px 3px rgba(0,0,0,0.1);
  padding: 1.5rem;
}
```

#### Form Inputs
```css
.input {
  border: 1px solid #D1D5DB;
  border-radius: 0.375rem;
  padding: 0.5rem 0.75rem;
  font-size: 0.875rem;
}
.input:focus {
  border-color: #3B82F6;
  box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.1);
}
```

#### Tables
```css
.table {
  width: 100%;
  border-collapse: collapse;
}
.table th {
  background: #F9FAFB;
  padding: 0.75rem 1rem;
  text-align: left;
  font-weight: 500;
  font-size: 0.75rem;
  text-transform: uppercase;
  color: #6B7280;
}
.table td {
  padding: 1rem;
  border-bottom: 1px solid #E5E7EB;
}
.table tr:hover { background: #F9FAFB; }
```

---

### 6.5 Layout Structure

```
┌─────────────────────────────────────────────────────────────┐
│  Topbar (Logo, Search, Notifications, User Avatar)          │
├──────────────┬──────────────────────────────────────────────┤
│              │                                               │
│   Sidebar    │              Main Content Area               │
│              │                                               │
│  - Dashboard │   ┌─────────────────────────────────────┐   │
│  - Campaigns │   │  Page Header (Title + Actions)      │   │
│  - Templates │   ├─────────────────────────────────────┤   │
│  - Recipients│   │                                     │   │
│  - Providers │   │  Content (Tables, Forms, Cards)     │   │
│  - Email Logs│   │                                     │   │
│  - Settings  │   │                                     │   │
│              │   └─────────────────────────────────────┘   │
│              │                                               │
└──────────────┴──────────────────────────────────────────────┘
```

**Sidebar Width:** 256px (collapsible to 64px icons only)
**Topbar Height:** 64px
**Content Padding:** 24px
**Max Content Width:** 1440px

---

### 6.6 Icons

Sử dụng icon library: **Lucide React** hoặc **Heroicons**

Common icons:
- Dashboard: `LayoutDashboard`
- Campaigns: `Send`, `Megaphone`
- Templates: `FileText`, `Layout`
- Recipients: `Users`, `UserPlus`
- Providers: `Server`, `Mail`
- Email Logs: `Activity`, `FileCheck`
- Settings: `Settings`, `Cog`
- Search: `Search`
- Add: `Plus`
- Edit: `Pencil`
- Delete: `Trash2`
- View: `Eye`
- Export: `Download`
- Import: `Upload`

---

### 6.7 Responsive Breakpoints

```css
/* Mobile first */
sm: 640px   /* Small devices */
md: 768px   /* Tablets */
lg: 1024px  /* Laptops */
xl: 1280px  /* Desktops */
2xl: 1536px /* Large screens */
```

---

## 7. Screen Inventory Summary

| # | Screen | Route | Priority |
|---|--------|-------|----------|
| 1 | Login | `/login` | High |
| 2 | Register | `/register` | High |
| 3 | Dashboard | `/dashboard` | High |
| 4 | Campaign List | `/campaigns` | High |
| 5 | Campaign Detail | `/campaigns/{id}` | High |
| 6 | Campaign Create | `/campaigns/create` | High |
| 7 | Campaign Edit | `/campaigns/{id}/edit` | High |
| 8 | Template List | `/templates` | High |
| 9 | Template Detail | `/templates/{id}` | Medium |
| 10 | Template Create | `/templates/create` | High |
| 11 | Template Edit | `/templates/{id}/edit` | High |
| 12 | Recipient List | `/recipients` | High |
| 13 | Recipient Detail | `/recipients/{id}` | Medium |
| 14 | Recipient Create | `/recipients/create` | Medium |
| 15 | Recipient Edit | `/recipients/{id}/edit` | Medium |
| 16 | Recipient Import | Modal | Medium |
| 17 | Provider List | `/providers` | Medium |
| 18 | Provider Create/Edit | `/providers/create` | Medium |
| 19 | Email Logs | `/email-logs` | Medium |
| 20 | User List | `/users` | Low |
| 21 | Profile Settings | `/settings/profile` | Low |

**Total: 21 màn hình chính**

---

## 8. Tech Stack Recommendations

### Frontend
- **Framework:** Next.js 14+ (App Router)
- **Styling:** Tailwind CSS
- **Component Library:** shadcn/ui
- **State Management:** Zustand hoặc React Query
- **Form:** React Hook Form + Zod validation
- **HTTP Client:** Axios hoặc native fetch
- **Charts:** Recharts hoặc Chart.js
- **Rich Text Editor:** TipTap hoặc Lexical
- **Date Picker:** react-day-picker
- **Table:** TanStack Table
- **Icons:** Lucide React

### Development
- **TypeScript** cho type safety
- **ESLint + Prettier** cho code formatting
- **Husky** cho pre-commit hooks

---

## 9. API Response Format

```typescript
// Success Response
{
  success: true,
  message: "Operation successful",
  data: T,
  timestamp: "2025-01-23T10:30:00"
}

// Error Response
{
  success: false,
  message: "Error description",
  data: null,
  timestamp: "2025-01-23T10:30:00"
}

// Paginated Response
{
  success: true,
  data: {
    content: T[],
    pageNumber: 0,
    pageSize: 10,
    totalElements: 100,
    totalPages: 10,
    isFirst: true,
    isLast: false
  }
}
```

---

## 10. Authentication Flow (TODO - Backend)

```
1. User Login → POST /api/v1/auth/login → Returns JWT Token
2. Store token in httpOnly cookie hoặc localStorage
3. Attach token to Authorization header: "Bearer {token}"
4. Token expires → Refresh token flow
5. Logout → Clear token
```

**Note:** Backend cần implement JWT authentication trước khi frontend có thể hoàn thiện auth flow.
