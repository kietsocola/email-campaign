Backend - JWT Authentication (Đã hoàn thành)
Các file mới     tạo:                                                                                        email-campain-be/src/main/java/com/project/emailcampaign/                                              
  ├── security/                                                                                            │   ├── JwtService.java          # Token generation/validation
  │   ├── JwtAuthenticationFilter.java  # JWT filter
  │   ├── CustomUserDetails.java   # User details implementation
  │   └── CustomUserDetailsService.java
  ├── service/
  │   ├── AuthService.java         # Auth interface
  │   └── impl/AuthServiceImpl.java
  ├── dto/
  │   ├── request/LoginRequest.java
  │   └── response/AuthResponse.java

  Các file đã update:
  - AuthController.java - Thêm /login, /refresh-token, /me
  - SecurityConfig.java - Thêm JWT filter, authentication provider
  - GlobalExceptionHandler.java - Handle auth exceptions
  - application.yaml - JWT config

  ---
  Frontend - Next.js 16 (Đã hoàn thành)

  Cấu trúc dự án:

  email-campain-fe/
  ├── app/
  │   ├── (auth)/
  │   │   ├── layout.tsx
  │   │   ├── login/page.tsx
  │   │   └── register/page.tsx
  │   ├── (dashboard)/
  │   │   ├── layout.tsx
  │   │   ├── dashboard/page.tsx
  │   │   ├── campaigns/
  │   │   │   ├── page.tsx
  │   │   │   └── create/page.tsx
  │   │   ├── templates/
  │   │   │   ├── page.tsx
  │   │   │   └── create/page.tsx
  │   │   ├── recipients/
  │   │   │   ├── page.tsx
  │   │   │   └── create/page.tsx
  │   │   ├── providers/
  │   │   │   ├── page.tsx
  │   │   │   └── create/page.tsx
  │   │   ├── email-logs/page.tsx
  │   │   └── settings/page.tsx
  │   ├── layout.tsx
  │   ├── page.tsx
  │   └── globals.css
  ├── components/
  │   ├── ui/
  │   │   ├── button.tsx, input.tsx, card.tsx
  │   │   ├── badge.tsx, label.tsx, textarea.tsx
  │   │   ├── select.tsx, table.tsx, spinner.tsx
  │   ├── layout/
  │   │   ├── sidebar.tsx, header.tsx
  │   │   └── dashboard-layout.tsx
  │   └── common/
  │       ├── status-badge.tsx, pagination.tsx
  │       └── empty-state.tsx
  ├── lib/
  │   ├── api.ts          # Axios instance với interceptors
  │   └── utils.ts        # Utility functions
  ├── services/
  │   ├── auth-service.ts, campaign-service.ts
  │   ├── template-service.ts, recipient-service.ts
  │   ├── provider-service.ts, dashboard-service.ts
  │   └── email-log-service.ts
  ├── stores/
  │   └── auth-store.ts   # Zustand store
  ├── types/
  │   └── index.ts        # TypeScript types
  ├── .env.local          # API URL config
  └── package.json        # Dependencies updated

  ---
  Hướng dẫn chạy

  1. Backend (Spring Boot)

  cd email-campain-be
  # Set environment variables
  set DB_URL=jdbc:postgresql://localhost:5432/emailcampaign
  set DB_USERNAME=postgres
  set DB_PASSWORD=yourpassword

  # Run
  mvn spring-boot:run

  2. Frontend (Next.js)

  cd email-campain-fe
  npm install
  npm run dev

  Mở trình duyệt: http://localhost:3000

  ---
  API Endpoints Auth
  ┌────────┬────────────────────────────┬───────────────┐
  │ Method │          Endpoint          │  Description  │
  ├────────┼────────────────────────────┼───────────────┤
  │ POST   │ /api/v1/auth/login         │ Login         │
  ├────────┼────────────────────────────┼───────────────┤
  │ POST   │ /api/v1/auth/register      │ Register      │
  ├────────┼────────────────────────────┼───────────────┤
  │ POST   │ /api/v1/auth/refresh-token │ Refresh token │
  └────────┴────────────────────────────┴───────────────┘
  ---
  Màn hình đã triển khai

  1. Login /login - Đăng nhập
  2. Register /register - Đăng ký
  3. Dashboard /dashboard - Tổng quan
  4. Campaigns /campaigns - Danh sách chiến dịch
  5. Create Campaign /campaigns/create - Tạo chiến dịch
  6. Templates /templates - Quản lý template
  7. Create Template /templates/create - Tạo template
  8. Recipients /recipients - Quản lý người nhận
  9. Create Recipient /recipients/create - Thêm người nhận
  10. Providers /providers - Quản lý provider
  11. Create Provider /providers/create - Thêm provider
  12. Email Logs /email-logs - Xem logs
  13. Settings /settings - Cài đặt