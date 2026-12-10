# ContextFlow v6

> **Nền tảng trò chuyện AI quản trị ngữ cảnh có cấu trúc (Structured AI Context Governance) dành cho các dự án kỹ thuật dài hơi.**

ContextFlow v6 tách bạch luồng trao đổi chính (**Main Stage**) khỏi không gian thử nghiệm nháp (**Sub-Branch**), tự động cô đọng quyết định thành **Source of Truth (SoT)** và **Knowledge Base (KB)** có bằng chứng truy vết, đồng thời kiểm soát chặt chẽ ngân sách token, quy tắc dự án và quyền riêng tư API key (**BYOK**).

---

## 1. Giới thiệu dự án

Các công cụ AI chat phổ biến hiện nay (ChatGPT, Claude, Gemini web) hoạt động rất tốt cho các câu hỏi rời rạc, nhưng khi dùng cho một dự án phần mềm kéo dài nhiều ngày với hàng chục lượt trao đổi, mô hình chat tuyến tính (phẳng) nhanh chóng bộc lộ giới hạn: quyết định mới và ý tưởng nháp bị trộn lẫn, ngữ cảnh bị loãng khi hội thoại dài lên, và người dùng không biết AI đang bám vào phiên bản quyết định nào.

**ContextFlow v6** giải quyết bài toán này bằng cách biến quá trình hội thoại thành **tri thức sống có cấu trúc**:
- Phân tách **Main Stage** (luồng chính thức tạo tri thức dự án) và **Sub-Branch** (nhánh thử nghiệm biệt lập).
- Dùng **System AI** chạy nền để tự cô đọng các quyết định đã chốt vào **SoT** (tự động thay thế quyết định cũ qua `SUPERSEDE`) và làm sạch nội dung vào **KB** kèm bằng chứng trỏ về đúng `Turn #N`.
- Áp dụng **Project Intelligence** (`MANDATORY` / `OVERRIDABLE` rules + skills) để AI luôn tuân thủ chuẩn kiến trúc mà không cần nhắc lại.

---

## 2. Vấn đề thực tế & Giải pháp của ContextFlow

| Vấn đề của AI Chat truyền thống | Giải pháp trong ContextFlow v6 |
|---|---|
| **Nhiễu ngữ cảnh do chat phẳng:** Câu hỏi thử nghiệm, debug nháp và quyết định chính thức nằm chung một luồng làm AI bị nhiễu và tốn token. | **Hội thoại 2 tầng (Main Stage & Sub-Branch):** Nhánh phụ neo vào một Turn cụ thể để thử nghiệm thoải mái; nội dung nhánh phụ chỉ vào KB/Main khi người dùng chủ động Cô đọng, Lưu vào KB hoặc Trích dẫn sang Main. |
| **Mâu thuẫn quyết định cũ – mới (Context Drift):** Đổi công nghệ nhiều lần (VD: MySQL → PostgreSQL → MongoDB → PostgreSQL) dễ khiến AI nhớ nhầm quyết định cũ. | **Source of Truth (SoT) & `SUPERSEDE` tự động:** System AI tự nhận diện quyết định mới, tạo hoặc thay thế (`SUPERSEDE`) bản ghi SoT cũ, gắn dấu thời gian và liên kết bằng chứng `Turn #N`. |
| **Quá tải token khi dự án kéo dài:** Hội thoại dài chạm giới hạn context window làm giảm chất lượng câu trả lời. | **Rollover & Macro-Fork:** Cho phép khóa Stage cũ sang `LOCKED_READONLY` để mở Main Stage mới gọn nhẹ (**Rollover**) hoặc tách hướng phát triển song song (**Macro-Fork**). |
| **Thiếu minh bạch & khó kiểm soát quyền riêng tư:** Không rõ AI đang dùng những nguồn nào hay dữ liệu gửi qua API key miễn phí/trả phí. | **Context Indicator Bar & Privacy Disclosure:** Đo token theo thời gian thực theo từng tầng ngữ cảnh; cảnh báo rõ tier (`FREE`/`PAID`) và hỗ trợ **BYOK** mã hóa nhiều lớp (KEK rotation). |
| **Khó điều hướng & trích dẫn lại đoạn chốt cũ:** Phải cuộn tìm thủ công trong cuộc trò chuyện dài hoặc copy-paste dễ sai lệch. | **Dual-Pane Quote + Timeline + Ghim:** Bôi đen trích dẫn chính xác (kiểm chứng Dual-Anchor + SHA-256), thanh chấm Timeline bên trái, bảng Ghim neo cạnh khung chat và tìm kiếm `Ctrl+K`. |

---

## 3. Tính năng chính

1. **Hội thoại 2 tầng & Quản lý vòng đời Stage**
   - **Main Stage** và **Sub-Branch** hiển thị dạng cây phân cấp trực quan trong Outline; hỗ trợ tạo nhánh phụ trực tiếp từ Turn hoặc từ Outline (bỏ trống tên để System AI tự đặt tên như ChatGPT).
   - **Retroactive Branch** (tách các lượt liên tiếp ở Main sang nhánh phụ), **Rollover**, **Macro-Fork**, và quản lý **Chương (Chapters)** kèm phát hiện chủ đề/tóm tắt tự động.
2. **Tự động cô đọng SoT, KB & Đặt tên thông minh (System AI)**
   - Sau mỗi lượt chat hoàn tất trên Main Stage, tiến trình nền tự trích xuất quyết định sạch vào **Source of Truth** (`CREATE` / `SUPERSEDE`), cô đọng tiêu đề/tóm tắt sạch cho **Knowledge Base**, và đặt tên ngắn gọn cho Main Stage/Sub-Branch đang dùng tên mặc định.
   - Người dùng có thể xem bằng chứng `Turn #N` hoặc thu hồi (**Thu hồi / Revoke**) quyết định SoT khi cần.
3. **Project Intelligence & Personal Intelligence**
   - Tách rõ **Project Rules** mức `MANDATORY` (bắt buộc tuân thủ) và `OVERRIDABLE` (gợi ý linh hoạt), **Project Skills**, thông tin nền dự án, cùng hồ sơ & kỹ năng cá nhân (**Personal Intelligence**).
   - Hỗ trợ mẫu cấu hình có sẵn (**Intelligence Templates**) và quản trị **Prompt Templates** động.
4. **Trích dẫn Dual-Pane & Điều hướng nhanh**
   - **Dual-Pane Viewer** cho phép bôi đen trích dẫn một phần hoặc toàn bộ từ Main Stage, Sub-Branch, KB hoặc SoT (có bảo vệ toàn vẹn vị trí ký tự & SHA-256).
   - **Turn Timeline Rail** (dải chấm dọc kèm preview khi rê chuột), **Pinned Turn Panel** (ghim 1 lượt chat quan trọng cố định bên trái khung chat) và **Command Palette (`Ctrl+K`)**.
5. **Bảo mật BYOK, Quản trị hệ thống & Xuất dữ liệu**
   - Hỗ trợ **BYOK** & Platform Credentials với xoay khóa mã hóa (**KEK Rotation**).
   - **Admin Console (`ADM-01..07`)**: Quản lý người dùng, Task Model Registry, Platform Settings, Templates, Prompt Templates, giám sát AI Jobs / Embedding Outbox và hạn mức sử dụng.
   - **Safe Deletion Sessions** (xóa có kiểm tra phụ thuộc) và **Data Export** (xuất dữ liệu Markdown/JSON theo snapshot nhất quán, tự động che API key).

---

## 4. Kiến trúc hệ thống & Công nghệ sử dụng

Hệ thống được thiết kế theo kiến trúc **3 thành phần tách biệt**, giao tiếp qua hợp đồng OpenAPI định nghĩa trước trong [`contracts/`](contracts/README.md):

```mermaid
flowchart LR
    User["Người dùng / Admin"] --> Web["web (Next.js 15 + TypeScript)"]
    Web -- "REST + SSE" --> Core["core-backend (Java 21 + Spring Boot 3)"]
    Core -- "JPA / JDBC + pgvector" --> DB[("PostgreSQL 16 + pgvector")]
    Core -- "Internal HTTP + SSE" --> AI["ai-service (Python FastAPI)"]
    AI -- "Gemini / Mock Adapter" --> LLM["LLM Provider (Gemini API / MOCK)"]
```

| Thành phần | Công nghệ chính | Vai trò |
|---|---|---|
| **`web/`** | Next.js 15 (App Router), React 19, TypeScript, TanStack Query, Zustand, Tailwind CSS, `react-markdown`, Vitest | Giao diện Workspace hội thoại 2 tầng, Dual-Pane, SoT/KB, Project Intelligence, Admin Console |
| **`core-backend/`** | Java 21, Spring Boot 3.5, Spring Data JPA, Flyway (43 bảng), PostgreSQL + `pgvector`, MapStruct, Spotless, Testcontainers | Gateway nghiệp vụ, quản lý Stage/Branch/Turn, Hybrid Retrieval, SoT/KB, BYOK, SSE Worker, Admin & Export |
| **`ai-service/`** | Python 3.13, FastAPI, Pydantic v2, `google-genai`, Ruff, Mypy, Pytest | Lắp ráp prompt đa tầng ngữ cảnh, streaming SSE, structured JSON generation (`MOCK` & `GEMINI`) |
| **`contracts/`** | OpenAPI 3 YAML (`public.yaml`, `internal.yaml`), `openapi-typescript` | Hợp đồng API dùng chung giữa `web`, `core-backend` và `ai-service` |
| **`infra/`** | Docker Compose (`compose.yaml`, `compose.ide.yaml`) | Hạ tầng cục bộ PostgreSQL (`pgvector`), `ai-service` và stack full Docker |

---

## 5. Cấu trúc thư mục Monorepo

```text
contextflow/
├── web/                  # Frontend Next.js (App Router, modules workspace/knowledge/project/admin)
├── core-backend/         # Backend Spring Boot (Java 21, Flyway migrations, REST/SSE APIs)
├── ai-service/           # Dịch vụ AI FastAPI (Prompt Builder, Gemini & Mock Adapters, SSE/JSON)
├── contracts/            # Đặc tả OpenAPI (public.yaml, internal.yaml) & schema dùng chung
├── infra/                # Docker Compose cho môi trường IDE và full-stack Docker
├── scripts/              # Công cụ tự động (setup-local, local-check, contracts, ownership)
└── docs/                 # Tài liệu setup, baseline BranOS và báo cáo nghiệm thu
```

---

## 6. Bảng phân công thành viên nhóm

| STT | Mã SV | Họ và tên | Lớp | Vai trò chính | Tỷ trọng | Phạm vi & hạng mục phụ trách |
|---:|---|---|---|---|---:|---|
| 1 | `060206007888` | **Phan Văn Tiến** | `012012213905` | AI Service (`ai-service`) | 20% | Thiết kế và phát triển toàn bộ dịch vụ **`ai-service`** (Python FastAPI + Pydantic v2): Prompt Builder đa tầng ngữ cảnh, Gemini Adapter, Mock Adapter phục vụ kiểm thử nội bộ, streaming SSE, structured JSON generation (cô đọng SoT/KB, tự động đặt tên, phát hiện chương), kiểm soát ngân sách token và bộ test `ruff` / `mypy` / `pytest`. |
| 2 | `060206002346` | **Nguyễn Thiện Nhân** | `012012213903` | Frontend (`web/`) & Admin Backend | 20% | Phát triển giao diện **`web/`** (Next.js App Router, TypeScript, TanStack Query, Zustand, Tailwind CSS): Workspace hội thoại 2 tầng, render Markdown, Outline phân cấp, thanh Timeline điều hướng, Ghim tin nhắn, Dual-Pane, giao diện SoT/KB, Admin Console (`ADM-01..07`); kết hợp triển khai phần API Admin Templates/Settings trên backend và bộ test FE (`Vitest`). |
| 3 | `054206000955` | **Đỗ Ngọc Duy** | `012012213905` | Backend Project & Conversations | 20% | Phát triển module **`project`** (CRUD dự án, Project Intelligence, Project Rules `MANDATORY`/`OVERRIDABLE`, Project Skills) và module **`conversation`** (Main Stage, Sub-Branch, Retroactive Branch, Rollover, Macro-Fork, quản lý Chương, Condense/Merge Selection, phân trang cursor & bộ test tích hợp cô lập dữ liệu dự án). |
| 4 | `079206029767` | **Phùng Thế Hoàng Vinh** | `012012213905` | Backend Identity, Security & Admin Core | 20% | Phát triển module **`identity`** (User Profile, Personal Intelligence, Personal Skills), module **`credential`** (BYOK, Platform Credentials, Privacy Tier Disclosure, xoay khóa mã hóa KEK Rotation) và **`admin` core** (quản lý người dùng, Task Model Registry, giám sát Jobs & Usage Quota). |
| 5 | `066206007587` | **Lê Minh Hậu** | `012012213905` | Backend Knowledge, Governance & Export | 20% | Phát triển luồng quản trị tri thức và xuất dữ liệu trên **`core-backend`**: Source of Truth (SoT), Knowledge Base & Hybrid Retrieval (`pgvector`), Context Box / Dual-Pane / Search, luồng xóa an toàn (Deletion Sessions) và module **`export`** (xuất Markdown/JSON theo snapshot nhất quán, che khóa API tự động, dọn dẹp file hết hạn & bộ test tích hợp). |

---

## 7. Hướng dẫn cài đặt & chạy cục bộ

### Yêu cầu môi trường
- **Docker Desktop** (đang chạy)
- **JDK 21**
- **Node.js 24** (`>=24 <25`) và **npm 11** (`>=11 <12`)
- **Python 3.13** (nếu chạy kiểm thử `ai-service` cục bộ)

### Cách 1: Phát triển với IDE (PostgreSQL + AI Service chạy Docker, Core & Web chạy trực tiếp)

```powershell
# 1. Khởi tạo file .env và cấu hình local
npm run setup:local

# 2. Bật PostgreSQL (pgvector) và ai-service qua Docker
npm run infra:up:ide
```

Khởi chạy `core-backend` trong IntelliJ bằng run configuration **ContextFlow Core (IDE)**, hoặc chạy Maven từ terminal:

```powershell
Set-Location core-backend
.\mvnw.cmd spring-boot:run
```

Chạy giao diện `web` ở một terminal khác từ thư mục gốc:

```powershell
npm run dev:web
```

- **Web App:** http://127.0.0.1:3000
- **Swagger UI (IDE):** http://localhost:18080/swagger-ui.html
- **Admin Profile cục bộ (nếu cần test Admin Console):** `npm run dev:core:admin`

### Cách 2: Chạy toàn bộ bằng Docker

```powershell
npm run setup:local -- --mode docker
npm run stack:up
npm run local:check
```

- **Swagger UI (Docker):** http://localhost:8080/swagger-ui.html
- Dừng stack nhưng giữ nguyên dữ liệu database: `npm run stack:down`

---

## 8. Kiểm thử & Kiểm tra chất lượng

```powershell
# Kiểm tra tổng thể dịch vụ cục bộ, hợp đồng OpenAPI & ownership
npm run local:check
npm run contracts:check
npm run contracts:check:web
npm run owners:check

# Frontend (ESLint --max-warnings 0, Next typegen + TypeScript, Vitest)
npm run check:web
npm run test:web

# Backend (Spotless formatting + Maven tests / Testcontainers)
Set-Location core-backend
.\mvnw.cmd spotless:apply test

# AI Service (Ruff, Mypy, Pytest)
Set-Location ai-service
.\.venv\Scripts\python.exe -m ruff check app tests
.\.venv\Scripts\python.exe -m mypy app
.\.venv\Scripts\python.exe -m pytest
```

---

## 9. Tài liệu tham khảo

- [Hướng dẫn setup và bắt đầu code](docs/SETUP-GUIDE.md)
- [Tài liệu baseline BranOS](docs/baseline.md)
- [Trạng thái module AI](docs/AI-MODULE-STATUS.md)
- [Đặc tả hợp đồng API (OpenAPI)](contracts/README.md)
