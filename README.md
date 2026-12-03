# ⌚ Watch Store — Hệ Thống Thương Mại Điện Tử Đồng Hồ Chính Hãng Tích Hợp AI

- **Đơn vị đào tạo:** Khoa Công nghệ Thông tin (FIT) — Trường Đại học Công nghiệp TP. Hồ Chí Minh (IUH)
- **Ngành:** Kỹ thuật phần mềm
- **Môn học:** Lập trình WWW (Java)
- **Giảng viên hướng dẫn:** ThS. Đặng Thị Thu Hà

> Hệ thống thương mại điện tử chuyên phân phối đồng hồ chính hãng từ 15+ nhà chế tác Thụy Sĩ, Nhật Bản & Hoa Kỳ, xây dựng trên nền tảng **Spring Boot 4**, **Spring Security 7 + OAuth2**, **Spring Data JPA/Hibernate**, **Spring AI (Google Gemini + MariaDB Vector Store)**, **OpenAPI 3 / Swagger UI** và giao diện **Haute Horlogerie 3D**.

---

## 📑 Mục lục
1. [Giới thiệu dự án & Kiến trúc hệ thống](#1-giới-thiệu-dự-án--kiến-trúc-hệ-thống)
2. [Danh sách thành viên nhóm & Phân công công việc](#2-danh-sách-thành-viên-nhóm--phân-công-công-việc)
3. [Danh sách chức năng chính](#3-danh-sách-chức-năng-chính)
4. [Hướng dẫn cài đặt & Chạy dự án từ đầu (Local Setup)](#4-hướng-dẫn-cài-đặt--chạy-dự-án-từ-đầu-local-setup)
5. [Tài liệu API (Swagger), Postman Collection & Kiểm thử tự động](#5-tài-liệu-api-swagger-postman-collection--kiểm-thử-tự-động)
6. [Tài khoản Demo & Link Deploy thực tế](#6-tài-khoản-demo--link-deploy-thực-tế)

---

## 1. Giới thiệu dự án & Kiến trúc hệ thống

**Watch Store** được thiết kế theo mô hình **Monolithic N-Tier Layered Architecture** kết hợp **RESTful API (DTO + GlobalApiExceptionHandler)** và **Server-Side Rendering (Thymeleaf)**, phân tách rõ 2 phân hệ **Web Storefront** (Khách hàng) và **Admin Backoffice** (Quản trị viên).

### Kiến trúc tổng quan
```text
Browser / Postman / Swagger UI
        │
        ▼
┌──────────────────────────────────────────────────────────────────────┐
│  Spring Security 7 (RBAC: ADMIN / CUSTOMER, Form Login, Google OAuth2)│
└──────────────────────────────────────────────────────────────────────┘
        │
        ├──► Web Controllers (Thymeleaf SSR) ──► HTML5 / Bootstrap 5 / 3D UI
        └──► REST API Controllers (DTO)      ──► JSON + OpenAPI 3 / Swagger UI
                    │                            ▲ GlobalApiExceptionHandler
                    ▼                            │ (400 / 401 / 403 / 404 / 409)
┌──────────────────────────────────────────────────────────────────────┐
│  Service Layer (@Transactional)                                      │
│  ProductService • CartService (2-Tier) • OrderService (State Machine)│
│  VoucherService • NotificationService • ChatService • AI Curator     │
└──────────────────────────────────────────────────────────────────────┘
        │                                       │
        ▼                                       ▼
┌─────────────────────────────┐      ┌─────────────────────────────────┐
│ Spring Data JPA / Hibernate │      │ Spring AI + Google Gemini API   │
│ MariaDB 11.7+ (watch_store) │◄────►│ MariaDB Vector Store (768-dim)  │
└─────────────────────────────┘      └─────────────────────────────────┘
```

### Công nghệ & Thư viện cốt lõi

| Thành phần | Công nghệ / Phiên bản | Vai trò |
|---|---|---|
| **Ngôn ngữ & Runtime** | Java 17+ (LTS) | Nền tảng biên dịch & chạy ứng dụng |
| **Backend Framework** | Spring Boot `4.1.1` (Spring 7) | Web MVC, Data JPA, Validation, Actuator/Security |
| **Bảo mật & Xác thực** | Spring Security 7 + OAuth2 Client | Phân quyền `ROLE_ADMIN` / `ROLE_CUSTOMER`, BCrypt, CSRF, Đăng nhập Google |
| **AI & Semantic Search** | Spring AI `1.0.0-M6` + Google Gemini | Chatbot RAG + Function Calling, Hybrid CSKH, Vector Embeddings |
| **Cơ sở dữ liệu** | MariaDB `11.7+` (hỗ trợ `VECTOR(768)`) | Lưu trữ nghiệp vụ (14 bảng) + `vector_store` cho tìm kiếm ngữ nghĩa |
| **Tài liệu API** | `springdoc-openapi-starter-webmvc-ui` `3.2.1` | Tự động sinh OpenAPI 3 & giao diện tương tác Swagger UI |
| **Frontend UI** | Thymeleaf 3 + Bootstrap 5.3 + Vanilla JS | Full-Page Snap 6 Slide, Thẻ đồng hồ 3D, AJAX Filter/Cart/Compare |
| **Kiểm thử tự động** | JUnit 5 + Mockito + Spring MockMvc | Unit Test tầng Service & Integration Test tầng Controller/Security |
| **Đóng gói & Triển khai** | Maven Wrapper (`mvnw`), Docker Compose, Railway | Cài đặt 1 lệnh local & triển khai Production |

---

## 2. Danh sách thành viên nhóm & Phân công công việc

| STT | Họ và tên | MSSV | Vai trò | Tỷ lệ đóng góp | Phân công chi tiết |
|---|---|---|---|---|---|
| 1 | **Nguyễn Triệu Văn** | `22719741` | Nhóm trưởng / Fullstack & AI Architect | **55%** | Khởi tạo & cấu hình dự án, thiết kế kiến trúc hệ thống; Bảo mật & Xác thực (Spring Security 7, Đăng nhập/Đăng ký, Google OAuth2, Quản lý hồ sơ); Phân hệ Khách hàng (Trang chủ 3D, Danh mục/Thương hiệu, Giỏ hàng 2 lớp, Thanh toán VietQR BIDV, Webhook, Voucher, Thông báo In-App); Tiện ích mua sắm (So sánh đồng hồ, Đo size cổ tay, Đánh giá sản phẩm); Tích hợp AI Tracking & Gợi ý cá nhân hóa (MariaDB Vector Store); Triển khai Docker & Railway; phụ trách 35% tài liệu và hỗ trợ thiết kế sơ đồ. |
| 2 | **Nguyễn Thị Thái Hòa** | `22001255` | Business Analyst, Admin/Backend & QA Engineer | **45%** | Phân tích nghiệp vụ (BA), đặc tả yêu cầu và chủ trì thiết kế hệ thống sơ đồ (Use Case, Class Diagram, ERD); Phát triển phân hệ Quản trị viên (Admin Dashboard, Quản lý Sản phẩm, Danh mục, Thương hiệu, Đơn hàng, Voucher, Đánh giá, Người dùng, CSKH); Tích hợp Chatbot AI & luồng Hỗ trợ CSKH Hybrid; Kiểm thử hệ thống (Unit Test, Integration Test, Postman Collection, Swagger); chủ trì 65% tài liệu báo cáo đồ án. |

---

## 3. Danh sách chức năng chính

### A. Phân hệ Khách hàng (Web Storefront)
- **Trang chủ Full-Page Snap Presentation (6 Slide):** Sân khấu đồng hồ 3D tương tác nghiêng theo chuột + 3 Banner chủ đề, Dải logo 15+ nhà chế tác chạy ngang (Brand Marquee), Câu chuyện thương hiệu & 4 chỉ số tự đếm, 3 Cổng khám phá (Nam / Nữ / Thương hiệu), Hệ sinh thái AI & 4 Đặc quyền Boutique, Tuyệt tác tinh tuyển và Đánh giá khách hàng xác thực.
- **Trưng bày Sản phẩm chuyên biệt (`/products`):**
  - 3 bản sắc riêng: **Đối tác Thương hiệu** (`/products?tab=brands`, logo SVG từng hãng), **Đồng hồ Nam — Gentleman Atelier** (`/products?gender=Nam` + Style Chips), **Đồng hồ Nữ — L'Élégance Féminine** (`/products?gender=Nữ` + Style Chips).
  - Bộ lọc Accordion đa tiêu chí mượt không tải lại trang (AJAX), tìm kiếm lai kết hợp từ khóa & AI Semantic Search.
- **Chi tiết đồng hồ & Đánh giá xác thực (`/products/{id}`):** Bảng thông số horology chi tiết, sản phẩm liên quan bằng AI, hệ thống đánh giá 1–5 sao **chỉ cho phép khách hàng đã mua và hoàn tất đơn hàng**.
- **Giỏ hàng 2 lớp (`/cart`):** Lưu Session cho khách vãng lai, tự động đồng bộ xuống DB (`carts` / `cart_items`) và gộp giỏ (merge) khi đăng nhập; thêm/cập nhật/xóa tức thì qua AJAX kèm hiệu ứng bay vào giỏ.
- **So sánh đồng hồ (`/compare`) & Phòng đo size cổ tay (`/size-guide`):** So sánh trực quan thông số tối đa 3 mẫu; công cụ Size Calibrator gợi ý đường kính mặt 34–44mm theo chu vi cổ tay.
- **Thanh toán VietQR & Mã giảm giá (`/checkout`):** Hỗ trợ áp Voucher (`PERCENT` có trần giảm tối đa / `FIXED` giảm thẳng), địa chỉ 4 cấp, thanh toán **COD** hoặc **Chuyển khoản VietQR BIDV** kèm kiểm tra trạng thái thanh toán realtime & Webhook xác nhận.
- **Hồ sơ, Đơn hàng, Tra cứu & Thông báo In-App:** Quản lý hồ sơ cá nhân (`/profile`), theo dõi/hủy đơn khi `PENDING` (`/orders`), tra cứu đơn hàng công khai (`/tracking`) và chuông thông báo thời gian thực (`/api/notifications`).

### B. Phân hệ Quản trị viên (Admin Backoffice — `/admin/**`, yêu cầu `ROLE_ADMIN`)
- **Dashboard & Báo cáo Doanh thu (`/admin/dashboard`):** Thống kê doanh thu, đơn hàng, sản phẩm sắp hết hàng, biểu đồ doanh thu theo ngày & trạng thái đơn hàng, xuất báo cáo CSV.
- **Quản lý Sản phẩm, Danh mục, Thương hiệu (`/admin/products`, `/admin/categories`, `/admin/brands`):** CRUD đầy đủ, phân trang & lọc nâng cao, bảo vệ dữ liệu chống xóa mồ côi (tự chuyển Soft Delete khi sản phẩm đã có đơn hàng).
- **Quản lý Đơn hàng theo State Machine (`/admin/orders`):** Chuyển trạng thái hợp lệ (`PENDING → CONFIRMED → PROCESSING → SHIPPED → COMPLETED` hoặc `CANCELLED`), tự động hoàn tồn kho & hoàn tiền khi hủy, kiểm soát xung đột đồng thời bằng `@Version` (Optimistic Locking).
- **Quản lý Mã giảm giá (`/admin/vouchers`), Đánh giá (`/admin/reviews`), Người dùng (`/admin/users`) & CSKH (`/admin/support`):** Phản hồi trực tiếp ticket khách hàng và tự gửi thông báo In-App.
- **Đồng bộ AI Vector Store (`/admin/ai/reindex`):** Tái tạo vector embedding toàn bộ danh mục đồng hồ chỉ bằng 1 nút bấm.

### C. Phân hệ Tích hợp AI (Spring AI + Google Gemini + MariaDB Vector Store)
- **Trợ lý AI Concierge (`/api/chat`):** Tư vấn chọn đồng hồ theo ngân sách, phong cách, cổ tay và tra cứu dữ liệu kho hàng thực tế.
- **Gợi ý cá nhân hóa theo ngữ cảnh (`/api/recommendations`):** Phân tích hành vi xem/tìm kiếm/giỏ hàng (`user_tracking`) kết hợp ngữ cảnh trang (Nam, Nữ, Thương hiệu) để gợi ý top 4 mẫu phù hợp nhất.
- **Hỗ trợ CSKH Hybrid (`/api/support-tickets`):** AI tự động phân loại & giải đáp câu hỏi chính sách phổ biến ngay lập tức, đồng thời chuyển tiếp (`ESCALATE`) các yêu cầu phức tạp về đơn hàng/khiếu nại cho nhân viên CSKH.

---

## 4. Hướng dẫn cài đặt & Chạy dự án từ đầu (Local Setup)

### Yêu cầu môi trường
- **Java JDK 17** trở lên (khuyên dùng JDK 17 hoặc JDK 21).
- **Docker Desktop** *(Cách 1 — khuyên dùng)* **hoặc** **MariaDB 11.7+ / 10.6+** cài sẵn trên máy *(Cách 2)*.
- Maven đã tích hợp sẵn qua wrapper `mvnw` / `mvnw.cmd` (không cần cài Maven thủ công).

---

### Cách 1: Khởi chạy nhanh bằng Docker Compose (Khuyên dùng)

File [`docker-compose.yml`](docker-compose.yml) đã cấu hình sẵn **MariaDB 11.7** (hỗ trợ native `VECTOR(768)` cho Spring AI), đúng thông tin mặc định trong `application.properties` (`watch_store` / `root` / `sapassword`) và tự động nạp schema + dữ liệu khởi tạo từ [`database/watch_store_init.sql`](database/watch_store_init.sql).

```powershell
# 1. Clone dự án và di chuyển vào thư mục gốc
git clone https://github.com/nguyentrieuvan1912/watch-store.git
cd watch-store

# 2. Khởi tạo MariaDB 11.7 bằng Docker Compose
docker compose up -d

# (Tùy chọn) Kiểm tra container MariaDB đã healthy chưa
docker compose ps

# 3. Khởi chạy ứng dụng Spring Boot (Windows PowerShell)
.\mvnw spring-boot:run
# Trên macOS / Linux: ./mvnw spring-boot:run
```

---

### Cách 2: Chạy với MariaDB cài sẵn trên máy + Import SQL thủ công

1. Khởi động dịch vụ MariaDB trên cổng `3306`.
2. Import file khởi tạo [`database/watch_store_init.sql`](database/watch_store_init.sql):
   ```powershell
   mariadb -h localhost -P 3306 -u root -psapassword --default-character-set=utf8mb4 < database/watch_store_init.sql
   ```
   *(Nếu tài khoản/mật khẩu MariaDB trên máy bạn khác `root`/`sapassword`, hãy tạo file `.env` ở thư mục gốc để ghi đè `SPRING_DATASOURCE_USERNAME` và `SPRING_DATASOURCE_PASSWORD`.)*
3. Khởi chạy ứng dụng:
   ```powershell
   .\mvnw spring-boot:run
   ```

> [!NOTE]
> Khi ứng dụng khởi động thành công tại cổng **`8081`**, `DataInitializer` sẽ tự động kiểm tra và chỉ bổ sung (không ghi đè dữ liệu sẵn có) đủ 100+ mẫu đồng hồ chính hãng, 15 thương hiệu, 6 danh mục và 3 mã giảm giá mẫu.  
> Truy cập Website tại: **`http://localhost:8081`**

---

### Cấu hình Biến môi trường (`.env` / Production)

Ứng dụng tự động đọc file `.env` ở thư mục gốc (nếu có) nhờ `spring.config.import=optional:file:.env[.properties]`. Các biến không bắt buộc đều có giá trị fallback an toàn để chạy local ngay lập tức:

| Biến môi trường | Giá trị mặc định (Local) | Mô tả |
|---|---|---|
| `PORT` | `8081` | Cổng HTTP của ứng dụng |
| `SPRING_DATASOURCE_URL` | `jdbc:mariadb://localhost:3306/watch_store?createDatabaseIfNotExist=true` | JDBC URL kết nối MariaDB |
| `SPRING_DATASOURCE_USERNAME` | `root` | Tên đăng nhập Database |
| `SPRING_DATASOURCE_PASSWORD` | `sapassword` | Mật khẩu Database |
| `GEMINI_API_KEY` *(hoặc `GCP_API_KEY`)* | *(tùy chọn)* | API Key Google Gemini kích hoạt Chatbot AI & Vector Embeddings |
| `GEMINI_CHAT_MODEL` | `gemini-3.5-flash-lite` | Model Gemini sử dụng cho AI Concierge |
| `GOOGLE_OAUTH_CLIENT_ID` | *(tùy chọn)* | Client ID cho chức năng Đăng nhập bằng Google |
| `GOOGLE_OAUTH_CLIENT_SECRET` | *(tùy chọn)* | Client Secret cho chức năng Đăng nhập bằng Google |
| `PAYMENT_WEBHOOK_SECRET` | `watchstore-dev-webhook-secret-2026` | Secret header `X-Webhook-Secret` xác thực webhook thanh toán |

---

## 5. Tài liệu API (Swagger), Postman Collection & Kiểm thử tự động

### A. Tài liệu API tự động (Swagger UI / OpenAPI 3)
Sau khi khởi chạy ứng dụng, truy cập trực tiếp (không cần đăng nhập):
- **Swagger UI (giao diện thử nghiệm trực quan):** [`http://localhost:8081/swagger-ui.html`](http://localhost:8081/swagger-ui.html)
- **OpenAPI 3 JSON Specification:** [`http://localhost:8081/v3/api-docs`](http://localhost:8081/v3/api-docs)

Các nhóm REST API chính được tài liệu hóa đầy đủ với DTO chuẩn và xử lý lỗi tập trung qua `GlobalApiExceptionHandler` (`400 Bad Request`, `401 Unauthorized`, `403 Forbidden`, `404 Not Found`, `409 Conflict`):
- `GET /api/products`, `GET /api/products/{id}` — Tra cứu & lọc đồng hồ chính hãng (DTO)
- `POST /cart/api/add`, `/update`, `/remove`, `GET /cart/api/count` — Giỏ hàng AJAX
- `GET /compare/api/list`, `POST /compare/api/add/{id}`, `/remove/{id}`, `/clear` — So sánh đồng hồ
- `POST /checkout/api/apply-voucher`, `GET /checkout/api/payment-status/{orderId}`, `POST /checkout/api/mock-webhook/{orderId}` — Voucher & Thanh toán VietQR
- `GET|POST /api/recommendations`, `POST /api/chat`, `POST /api/tracking` — Hệ sinh thái AI
- `GET /api/notifications`, `POST /api/notifications/read-all`, `POST /api/support-tickets`, `GET /api/support-tickets/my` — Thông báo & CSKH Hybrid
- `POST /admin/ai/reindex` — Đồng bộ lại Vector Store AI (chỉ `ROLE_ADMIN`)

### B. Postman Collection (v2.1)
- Đường dẫn trong repository: **[`postman/WatchStore_API.postman_collection.json`](postman/WatchStore_API.postman_collection.json)**
- **Cách sử dụng:**
  1. Mở **Postman** → chọn **Import** → chọn file `postman/WatchStore_API.postman_collection.json`.
  2. Kiểm tra biến Collection `baseUrl` (mặc định `http://localhost:8081`, có thể đổi sang link Railway khi test production).
  3. Chạy lần lượt 5 nhóm request (gồm đầy đủ happy path và test case lỗi `400`, `401`, `403`, `404`):
     1. `1. Authentication & Profile`
     2. `2. Products & Search`
     3. `3. Cart, Checkout & Vouchers`
     4. `4. Reviews, Notifications & Support`
     5. `5. Admin Management (Requires ROLE_ADMIN)`

### C. Kiểm thử tự động (Unit Test & Integration Test)
Chạy toàn bộ bộ kiểm thử (JUnit 5 + Mockito + Spring MockMvc):
```powershell
# Chạy riêng bộ kiểm thử tự động
.\mvnw test

# Biên dịch sạch, chạy toàn bộ Test và đóng gói file JAR production
.\mvnw clean test package
```

**Danh sách bộ Test tự động (`src/test/java/iuh/fit/watchstore/`):**
- `service/ProductServiceTest` — Kiểm thử CRUD sản phẩm, soft-delete khi đã phát sinh đơn hàng, hard-delete khi chưa có đơn, ngoại lệ `ResourceNotFoundException`.
- `service/VoucherServiceTest` — Kiểm thử tính giảm giá `%` (có trần tối đa) & cố định, mã rỗng, mã không tồn tại, hết hạn, hết lượt dùng, chưa đạt đơn tối thiểu, tăng `usedCount`.
- `service/OrderServiceTest` — Kiểm thử tạo đơn trừ tồn kho & áp voucher, giỏ rỗng, vượt tồn kho (`OutOfStockException`), hủy đơn hoàn kho/hoàn tiền, kiểm tra State Machine chuyển trạng thái hợp lệ/không hợp lệ.
- `service/CartServiceTest` — Kiểm thử thêm/cập nhật/xóa giỏ hàng, số lượng `<= 0`, vượt tồn kho, sản phẩm không tồn tại.
- `controller/ProductApiControllerTest` — MockMvc kiểm thử API `/api/products`, lọc từ khóa, trả `400 Bad Request` khi `minPrice > maxPrice` hoặc sai kiểu tham số, trả `404 Not Found` khi ID không tồn tại.
- `controller/SecurityAndApiIntegrationTest` — MockMvc tích hợp đầy đủ Spring Security kiểm thử Swagger `/v3/api-docs` công khai (`200`), lỗi `400`/`404`, chặn `401 Unauthorized` với API cần đăng nhập, chặn `403 Forbidden` khi `CUSTOMER` gọi `/admin/**` và `/admin/ai/reindex`, cho phép `200 OK` với `ADMIN`.
- `WatchStoreApplicationTests` — Kiểm thử nạp toàn bộ Spring Boot Application Context.

---

## 6. Tài khoản Demo & Link Deploy thực tế

### Tài khoản kiểm thử mặc định
| Vai trò | Email đăng nhập | Mật khẩu | Trang mặc định |
|---|---|---|---|
| **Quản trị viên (`ADMIN`)** | `admin@watchstore.com` | `123456` | `/admin/dashboard` |
| **Khách hàng (`CUSTOMER`)** | `customer@gmail.com` | `123456` | `/` |

### Mã Voucher kiểm thử sẵn có
- `WELCOME10` — Giảm 10% tối đa 1.000.000đ (đơn từ 2.000.000đ)
- `LUXURY500K` — Giảm trực tiếp 500.000đ (đơn từ 5.000.000đ)
- `VIP20` — Giảm 20% tối đa 3.000.000đ (đơn từ 15.000.000đ)

### Link Source Code & Deploy Production (Railway)
- **GitHub Repository:** [https://github.com/nguyentrieuvan1912/watch-store](https://github.com/nguyentrieuvan1912/watch-store)
- **Live Website (Railway):** [https://watch-store-production-62fb3f2f.up.railway.app](https://watch-store-production-62fb3f2f.up.railway.app)
- **Live Swagger UI (Railway):** [https://watch-store-production-62fb3f2f.up.railway.app/swagger-ui.html](https://watch-store-production-62fb3f2f.up.railway.app/swagger-ui.html)
