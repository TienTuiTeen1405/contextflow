# ContextFlow V6 — Đặc tả Hợp đồng API & SSE (REST + Streaming)

**Phiên bản:** 1.0 (Full V6 API & Integration Contract — Ready for Implementation)  
**Ngày cập nhật:** 25/11/2026  
**Kiến trúc giao tiếp:** `Next.js 15 (Web)` ↔ `Spring Boot 3 (Core Backend — Public REST & SSE)` ↔ `FastAPI (AI Service — Internal HTTPS)` ↔ `Gemini API`  
**Căn cứ đồng bộ:** `Master Decision Notes V4.1.1` (`CF-DEC-000–051`), `CF-SRS-V6 Rev 1.2` (`ALIGNED`), `ContextFlow_A11_Thiet_ke_ky_thuat_v2.md` và `ContextFlow_V6_Database_Design_ERD.md`.

**Cổng kiểm soát độc lập:**

- `CF-DEC-038 PoC Gate`: `PENDING` (chờ xác minh lượt streaming sạch trên `gemini-3.8-flash` ở giờ thấp điểm và phép thử xoay khóa trước khi pin SDK/API; toàn bộ hợp đồng công khai `Web ↔ Core` có thể triển khai và kiểm thử ngay bằng `MockProviderAdapter`).
- `CF-OPEN-033`: `OPEN` (kiểm chứng điều khoản BYOK trước public release; không chặn phát triển nội bộ).

---

## 1. Quy ước chung, Xác thực, Idempotency & Error Envelope

### 1.1. Base URL, Versioning & Headers chuẩn

| Thành phần                               | Quy ước                                                                                                                                                                                                              |
| ---------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Public API Prefix**                    | `/api/v1` (mọi endpoint `Web ↔ Core Backend`).                                                                                                                                                                      |
| **Internal AI Service Prefix**           | `/internal/v1/ai` (chỉ `Core Backend ↔ FastAPI` qua HTTPS nội bộ có xác thực danh tính dịch vụ).                                                                                                                    |
| **Content-Type**                         | `application/json; charset=utf-8` (REST), `text/event-stream; charset=utf-8` (SSE), `text/markdown; charset=utf-8` (tải Export Markdown).                                                                            |
| **Authentication (Public)**              | `Authorization: Bearer <jwt_access_token>`. Mọi endpoint (trừ đăng ký/đăng nhập/OAuth) đều bắt buộc JWT hợp lệ và tài khoản `ACTIVE`.                                                                                |
| **Authorization & Scope (`CF-DEC-008`)** | Core Backend luôn xác định `user_id` từ JWT đã xác thực và tự kiểm tra chuỗi sở hữu `User → Project → Conversation → Main Stage → Turn/Branch` trên PostgreSQL; không bao giờ tin `projectId` do Client tự khai báo. |
| **Idempotency Header**                   | `Idempotency-Key: <uuid-or-client-key>` (1–255 ký tự) bắt buộc cho mọi thao tác tạo AI request, Promote Quote, xác nhận SoT, tạo Export và thao tác xóa cuối.                                                        |
| **Tracing Header**                       | Core tự sinh và trả `X-Correlation-Id` trong response header để đối chiếu sự cố; không tiết lộ stack trace hoặc raw Provider error.                                                                                  |

### 1.2. Cấu trúc Phân trang & Error Envelope thống nhất

Mọi lỗi REST `4xx` / `5xx` (trước khi mở SSE) đều trả cùng một JSON Error Envelope:

```json
{
  "error": {
    "code": "EXPLICIT_REFERENCE_BUDGET_EXCEEDED",
    "message": "Tổng nội dung @Main và Quote vượt trần ngân sách tham chiếu tường minh.",
    "retryable": false,
    "correlationId": "64254ba2-ba13-4a15-af4b-8e262140d080",
    "details": {
      "estimatedTokens": 11420,
      "maxAllowedTokens": 9600,
      "referenceBreakdown": [
        { "kind": "MAIN_REF", "id": "ref-1", "estimatedTokens": 8900 },
        { "kind": "QUOTE", "id": "q1", "estimatedTokens": 2520 }
      ]
    }
  }
}
```

Phân trang danh sách dùng query `page` (mặc định `0`), `size` (mặc định `20`, tối đa `100`) hoặc cursor `beforeSequence` / `afterSequence` đối với danh sách Turn hội thoại.

---

## 2. Hợp đồng Chat Request & SSE Streaming (`CF-DEC-050`, Mốc 1)

Đây là cụm API trung tâm của Mốc 1 (`Chat Main`) và mở rộng trực tiếp cho `Chat Sub-Branch`.

### 2.1. Danh sách Endpoint

| Method & Path                                 | Mô tả                                                                                             | Headers bắt buộc                                                         | Status thành công              |
| --------------------------------------------- | ------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------ | ------------------------------ |
| `POST /api/v1/ai/chat-requests`               | Precheck đồng bộ, giữ slot tuyến, tạo AI Request idempotent và đẩy Worker thực thi độc lập        | `Authorization`, `Idempotency-Key`                                       | `202 Accepted`                 |
| `GET /api/v1/ai/requests/{requestId}/events`  | Mở luồng SSE (`text/event-stream`), hỗ trợ nối lại theo `Last-Event-ID` hoặc query `cursor`       | `Authorization`, `Accept: text/event-stream`, `Last-Event-ID` (tùy chọn) | `200 OK` (`text/event-stream`) |
| `GET /api/v1/ai/requests/{requestId}`         | Tra trạng thái hiện tại, `turnId` đã commit (dùng khi cursor SSE hết hạn `410`) và mã lỗi an toàn | `Authorization`                                                          | `200 OK`                       |
| `POST /api/v1/ai/requests/{requestId}/cancel` | Hủy request ở cấp ứng dụng và đóng kênh nội bộ Core ↔ FastAPI                                    | `Authorization`                                                          | `200 OK`                       |

### 2.2. DTO `POST /api/v1/ai/chat-requests`

#### Request Body

```json
{
  "projectId": "11111111-1111-1111-1111-111111111111",
  "conversationId": "22222222-2222-2222-2222-222222222222",
  "mainStageId": "33333333-3333-3333-3333-333333333333",
  "subBranchId": null,
  "userContentBlocks": [
    { "type": "TEXT", "text": "Đối chiếu giúp mình đoạn trích sau " },
    { "type": "QUOTE_REF", "quoteRefId": "q1" },
    { "type": "TEXT", "text": " với quyết định hiện hành về lưu trữ." }
  ],
  "quotes": [
    {
      "quoteRefId": "q1",
      "sourceKind": "SUB_BRANCH_TURN",
      "sourceId": "44444444-4444-4444-4444-444444444444",
      "sourceRevision": "1",
      "locator": {
        "charStart": 12,
        "charEnd": 78,
        "prefixAnchor": "Đề xuất thử nghiệm: ",
        "suffixAnchor": " trong giai đoạn 2."
      },
      "contentHashSha256Hex": "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08",
      "snapshotText": "Dùng một PostgreSQL chung với pgvector HNSW và FTS unaccent+simple"
    }
  ],
  "mainReferences": [
    {
      "granularity": "CHAPTER",
      "targetStageId": "33333333-3333-3333-3333-333333333333",
      "targetChapterId": "55555555-5555-5555-5555-555555555555",
      "targetTurnId": null
    }
  ]
}
```

#### Response `202 Accepted`

```json
{
  "requestId": "77777777-7777-7777-7777-777777777777",
  "correlationId": "64254ba2-ba13-4a15-af4b-8e262140d080",
  "status": "ACCEPTED",
  "effectivePrivacyTierPlanned": "FREE",
  "eventsUrl": "/api/v1/ai/requests/77777777-7777-7777-7777-777777777777/events",
  "statusUrl": "/api/v1/ai/requests/77777777-7777-7777-7777-777777777777",
  "cancelUrl": "/api/v1/ai/requests/77777777-7777-7777-7777-777777777777/cancel",
  "createdAt": "2026-11-25T01:30:00Z"
}
```

**Bất biến xử lý tại `POST`:**

- Toàn bộ kiểm tra quyền, Project không `DELETING`, tuyến không khóa, User Credential `ACTIVE`, `privacy_disclosure_acknowledgements` đúng version/tier, tính toàn vẹn Quote (`SHA-256` + `locator` + `sourceRevision`), phạm vi `@Main` cùng Conversation và trần ngân sách Tầng 2 (`<= 30% SoftCap`) đều chạy **đồng bộ trước khi trả `202`**. Lỗi trả `4xx` và **không** ghi `Idempotency-Key`.
- Chỉ cho phép **1 request `ACCEPTED`/`IN_PROGRESS` tại một thời điểm trên cùng một Main Stage hoặc cùng một Sub-Branch** (`409 CHAT_REQUEST_IN_PROGRESS`).
- Replay cùng `(user_id, Idempotency-Key)` + cùng canonical payload trả lại `requestId` cũ; khác payload trả `409 IDEMPOTENCY_KEY_REUSED`.

### 2.3. Chuẩn Sự kiện SSE (`GET /api/v1/ai/requests/{requestId}/events`)

- **Kết nối từ Web:** Sử dụng `fetch` streaming (`@microsoft/fetch-event-source` hoặc `ReadableStream`) để gửi header `Authorization: Bearer <jwt>` và `Last-Event-ID: <last_id>` (vì `EventSource` mặc định không hỗ trợ Bearer header).
- **Chuyển tiếp mượt Backlog → Live:** Core đọc mọi bản ghi `ai_request_events` có `event_id > cursor` theo thứ tự tăng dần, đồng thời lắng nghe sự kiện mới đã commit (chống bỏ sót và chống lặp `event_id`).
- **Heartbeat & TTL:** Phát comment `: keep-alive\n\n` mỗi 15 giây. Sự kiện giữ trong DB tối thiểu **24 giờ** sau terminal; cursor đã hết hạn trả `410 SSE_CURSOR_EXPIRED`.
- **Tách 2 tầng ngắt kết nối:** Browser đóng SSE không hủy Worker; chỉ `POST .../cancel`, Project `DELETING` hoặc User Key `REMOVED` mới đóng kênh Core ↔ FastAPI.
- **Cấm rò rỉ nội bộ:** Tuyệt đối không phát `thought`, `thought_signature`, raw Provider steps, API Key, stack trace, Prompt Audit hay raw Gemini error qua SSE.

| Thứ tự / Loại sự kiện (`event:`)    | Ý nghĩa                                                                          | Cấu trúc `data:` (JSON)                                                                                                                                                                                                                                                                                         |
| ----------------------------------- | -------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `request.accepted`                  | Request đã commit và xếp hàng Worker                                             | `{"requestId":"...","status":"ACCEPTED","projectId":"...","mainStageId":"...","subBranchId":null}`                                                                                                                                                                                                              |
| `retrieval.degraded` _(tùy chọn)_   | Có nhánh truy xuất lỗi hoặc thiếu index do blocked/failed/rebuild (`CF-DEC-046`) | `{"requestId":"...","overallStatus":"PARTIAL","components":[{"component":"VECTOR_SEARCH","status":"UNAVAILABLE","reasonCode":"QUERY_EMBEDDING_UNAVAILABLE"}],"userMessage":"Tìm kiếm ngữ nghĩa tạm gián đoạn; kết quả dựa trên từ khóa và Source of Truth."}`                                                   |
| `assistant.started`                 | Đã biên dịch Prompt và bắt đầu sinh phản hồi                                     | `{"requestId":"...","effectivePrivacyTier":"FREE","mixedTierWarning":true,"platformTasksInUnpaidTier":["QUERY_EMBEDDING","KB_CHUNK_EMBEDDING"],"rolloverSuggested":false,"estimatedInputTokens":4210}`                                                                                                          |
| `assistant.delta` _(lặp nhiều lần)_ | Lô văn bản hiển thị đã gộp (200ms hoặc 200 ký tự)                                | `{"requestId":"...","text":"Đoạn văn bản tăng dần..."}`                                                                                                                                                                                                                                                         |
| `assistant.completed` _(terminal)_  | Đã commit nguyên tử `turns` + `continuity_turn_entries`                          | `{"requestId":"...","turnId":"...","sequenceNo":12,"sourceRevision":1,"finishReason":"STOP","modelUsed":"gemini-3.8-flash","effectivePrivacyTier":"FREE","usageStatus":"AVAILABLE","usage":{"totalInputTokens":4180,"totalOutputTokens":312,"totalThoughtTokens":45,"totalCachedTokens":0,"totalTokens":4537}}` |
| `request.failed` _(terminal)_       | Lỗi sau khi accepted (Provider 503/429, budget tới hạn, mất quyền)               | `{"requestId":"...","errorCode":"PROVIDER_UNAVAILABLE","message":"Dịch vụ Gemini đang quá tải tạm thời, vui lòng thử lại.","retryable":true,"retryAfterSeconds":15}`                                                                                                                                            |
| `request.cancelled` _(terminal)_    | Đã hủy theo yêu cầu User, Project `DELETING` hoặc gỡ User Key                    | `{"requestId":"...","reason":"USER_CANCELLED"}`                                                                                                                                                                                                                                                                 |

### 2.4. DTO `GET /api/v1/ai/requests/{requestId}` và `POST .../cancel`

- **`GET /api/v1/ai/requests/{requestId}` (`200 OK`):**
  ```json
  {
    "requestId": "77777777-7777-7777-7777-777777777777",
    "status": "COMPLETED",
    "turnId": "88888888-8888-8888-8888-888888888888",
    "lastEventId": 18,
    "errorCode": null,
    "createdAt": "2026-11-25T01:30:00Z",
    "finishedAt": "2026-11-25T01:30:06Z"
  }
  ```
- **`POST /api/v1/ai/requests/{requestId}/cancel` (`200 OK`):** Trả `{"requestId":"...","status":"CANCELLED","alreadyTerminal":false}` (idempotent nếu gọi lặp lại trên request đã `COMPLETED`/`FAILED`/`CANCELLED`).

---

## 3. API Tài khoản, Personal Intelligence & User Credential (`USR-01`, `USR-03`, `USR-15`)

### 3.1. Xác thực & Hồ sơ cá nhân (`USR-01`, `USR-03`)

| Method & Path                                 | Chức năng                                                                                       | Ghi chú nghiệp vụ                                            |
| --------------------------------------------- | ----------------------------------------------------------------------------------------------- | ------------------------------------------------------------ |
| `POST /api/v1/auth/register`                  | Đăng ký tài khoản email + mật khẩu                                                              | Băm mật khẩu có salt; mặc định `role=USER`, `status=ACTIVE`. |
| `POST /api/v1/auth/login`                     | Đăng nhập email/mật khẩu                                                                        | Trả JWT access/refresh token; chặn nếu tài khoản `DISABLED`. |
| `POST /api/v1/auth/oauth/google`              | Đăng nhập bằng Google OAuth 2.0                                                                 | Xác thực ID token Google và liên kết `user_oauth_accounts`.  |
| `POST /api/v1/auth/logout`                    | Đăng xuất / thu hồi phiên                                                                       | Vô hiệu hóa refresh token hiện hành.                         |
| `GET /api/v1/me`                              | Lấy hồ sơ, giao diện và trạng thái `personalIntelligenceEnabled`                                | —                                                            |
| `PATCH /api/v1/me`                            | Cập nhật `displayName`, `themePreference` (`LIGHT`/`DARK`/`SYSTEM`)                             | —                                                            |
| `PUT /api/v1/me/password`                     | Đổi mật khẩu (chỉ tài khoản có mật khẩu cục bộ)                                                 | —                                                            |
| `GET /api/v1/me/personal-intelligence`        | Đọc công tắc Lớp 1, `personalProfileText`, `personalInstructions` và danh sách `personalSkills` | Độc lập hoàn toàn với Project Intelligence (`CF-DEC-003`).   |
| `PUT /api/v1/me/personal-intelligence`        | Bật/tắt công tắc cá nhân, sửa hồ sơ/chỉ dẫn cá nhân                                             | Áp dụng từ yêu cầu mới; không sửa Turn đã lưu.               |
| `POST /api/v1/me/personal-skills`             | Tạo Personal Skill (hoặc sao chép từ `intelligence_templates`)                                  | Hỗ trợ `sourceTemplateId` tùy chọn.                          |
| `PATCH /api/v1/me/personal-skills/{skillId}`  | Sửa nội dung, priority hoặc bật/tắt kỹ năng cá nhân                                             | —                                                            |
| `DELETE /api/v1/me/personal-skills/{skillId}` | Xóa kỹ năng cá nhân                                                                             | —                                                            |

### 3.2. Quản lý User Credential & Privacy Disclosure (`USR-15`, `CF-DEC-044`, `CF-DEC-045`)

| Method & Path                              | Chức năng                                               | Ghi chú bảo mật & vòng đời                                                                                                                                                                                                                                                                            |
| ------------------------------------------ | ------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `GET /api/v1/me/credential`                | Lấy trạng thái User Credential hiện hành                | **Chỉ trả** `credentialId`, `credentialVersion`, `status`, `maskedLabel` (ví dụ `AIza...9xQp`), `declaredTier`, `googleCloudProjectRef`, `verifiedAt`, `disclosureRequired`. **Không bao giờ trả raw API Key.**                                                                                       |
| `POST /api/v1/me/credential/verify`        | Kiểm tra hợp lệ một khóa mới trước khi lưu/xoay         | Core gọi FastAPI `/internal/v1/ai/credentials/verify`; không lưu DB ở bước này.                                                                                                                                                                                                                       |
| `PUT /api/v1/me/credential`                | Thêm mới hoặc thay thế (`ROTATE`) User Credential       | Bắt buộc Core xác thực khóa mới thành công trước khi kích hoạt. Khóa cũ chuyển `ROTATED` (request đã dispatch trước đó vẫn có thể commit hợp lệ; giữ epoch theo `CF-DEC-041/045`). Nhận `apiKey`, `declaredTier` (`FREE`/`PAID`/`UNKNOWN`), `googleCloudProjectRef`, `disclosureVersionAcknowledged`. |
| `DELETE /api/v1/me/credential`             | Gỡ (`REMOVED`) User Credential                          | Chặn ngay Chat mới (không fallback sang Platform Key), hủy các Chat request đang mở của User và vô hiệu hóa chain phụ thuộc (`CF-DEC-045`). Nhắc Owner thu hồi khóa tại Google AI Studio.                                                                                                             |
| `POST /api/v1/me/privacy-acknowledgements` | Ghi nhận User đã đọc và đồng ý cảnh báo Unpaid Services | Lưu `disclosureVersion`, `credentialId`, `credentialVersion`, `scope` (`CREDENTIAL_SETUP`/`WORKSPACE_OPERATION`), `effectiveTier` (`FREE`/`UNKNOWN`). Bắt buộc cho cả trường hợp `User PAID + Platform FREE/UNKNOWN` (`CF-DEC-044`).                                                                  |

---

## 4. API Project, Project Intelligence & Vòng đời Xóa (`USR-02`, `02A/B/C`, `04`)

### 4.1. Quản lý Project & Project Intelligence Lớp 2 (`USR-02`, `USR-04`, `CF-DEC-032`)

| Method & Path                                          | Chức năng                                                                     | Quy tắc nghiệp vụ                                                                               |
| ------------------------------------------------------ | ----------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------- |
| `GET /api/v1/projects`                                 | Liệt kê Project của User (lọc `ACTIVE`/`ARCHIVED`, ẩn `DELETING`/`DELETED`)   | —                                                                                               |
| `POST /api/v1/projects`                                | Tạo Project mới (tùy chọn `ruleTemplateIds[]`, `skillTemplateIds[]`)          | Tự tạo `index_generations` `ACTIVE` đầu tiên (`gemini-embedding-2`, 1536d).                     |
| `GET /api/v1/projects/{projectId}`                     | Lấy thông tin Project và công tắc tổng `projectIntelligenceEnabled`           | Trả `409 PROJECT_DELETING` nếu đang xóa.                                                        |
| `PATCH /api/v1/projects/{projectId}`                   | Đổi tên, mô tả, lưu trữ/bỏ lưu trữ (`ACTIVE`/`ARCHIVED`)                      | —                                                                                               |
| `GET /api/v1/projects/{projectId}/intelligence`        | Lấy `projectIntelligenceEnabled`, `projectInformation`, `rules[]`, `skills[]` | —                                                                                               |
| `PUT /api/v1/projects/{projectId}/intelligence`        | Bật/tắt công tắc tổng Lớp 2 và cập nhật `projectInformation`                  | Tắt công tắc tổng giữ nguyên `isEnabled` của từng Rule/Skill và không tắt Lớp 3 (`CF-DEC-032`). |
| `POST /api/v1/projects/{projectId}/rules`              | Tạo Project Rule                                                              | Mặc định `enforcementLevel = "OVERRIDABLE"` trừ khi User chọn `"MANDATORY"`.                    |
| `PATCH /api/v1/projects/{projectId}/rules/{ruleId}`    | Sửa nội dung, `enforcementLevel`, `priority`, `isEnabled`                     | Chỉ thực hiện qua màn hình Settings có thẩm quyền; chat không gọi API này.                      |
| `DELETE /api/v1/projects/{projectId}/rules/{ruleId}`   | Xóa Project Rule                                                              | —                                                                                               |
| `POST /api/v1/projects/{projectId}/skills`             | Tạo Project Skill                                                             | Luôn là hướng dẫn có thể ngoại lệ cục bộ.                                                       |
| `PATCH /api/v1/projects/{projectId}/skills/{skillId}`  | Sửa nội dung, `priority`, `isEnabled`                                         | —                                                                                               |
| `DELETE /api/v1/projects/{projectId}/skills/{skillId}` | Xóa Project Skill                                                             | —                                                                                               |

### 4.2. Xóa Project không thể hoàn tác (`USR-02C`, `CF-DEC-017`)

| Method & Path                                       | Chức năng                                                                        | Hành vi bắt buộc                                                                                                                                                                                                                                                                                                       |
| --------------------------------------------------- | -------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `GET /api/v1/projects/{projectId}/deletion-preview` | Xem phạm vi dữ liệu bị ảnh hưởng (số Conversation, Stage, Turn, KB, SoT, Export) | Không thay đổi trạng thái.                                                                                                                                                                                                                                                                                             |
| `DELETE /api/v1/projects/{projectId}`               | Xác nhận xóa cuối cùng (yêu cầu `Idempotency-Key` và `confirmProjectName`)       | Chuyển ngay `projects.status = 'DELETING'`, chặn mọi API/chat/RAG/SoT/Export mới, hủy AI requests đang mở, tạo `PROJECT_DELETION_CLEANUP` job dọn bất đồng bộ (dọn cả file Export server, `tombstones`, `ai_usage_records` của Project; giữ nguyên `user_usage_counters`). Trả `202 Accepted` kèm `deletionSessionId`. |

### 4.3. Quy trình Xóa Main Stage độc lập (`USR-02A`, `CF-DEC-049`) & Xóa Conversation (`USR-02B`, `CF-DEC-016`)

| Method & Path                                                                                        | Chức năng                                                                 | Hành vi bắt buộc                                                                                                                                                                                                                                                                             |
| ---------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `POST /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/deletion-sessions`        | Khởi tạo phiên xóa Main Stage độc lập                                     | Lưu `previous_status` (`ACTIVE`/`LOCKED_READONLY`), khóa Stage (`DELETION_PREPARING`), kích hoạt AI Condensation bằng Platform Key (hoặc sẵn sàng cho `SKIP`).                                                                                                                               |
| `POST /api/v1/projects/{projectId}/conversations/{convId}/deletion-sessions`                         | Khởi tạo phiên xóa Conversation (nhiều Main Stage)                        | Hiển thị phạm vi, khóa Conversation và toàn bộ Stage; tạo `deletion_stage_items` độc lập theo từng Stage (`PENDING` → `PROCESSING`).                                                                                                                                                         |
| `GET /api/v1/projects/{projectId}/deletion-sessions/{sessionId}`                                     | Đọc trạng thái từng Stage và danh sách bản nháp đơn vị tri thức cần duyệt | Trả trạng thái `PENDING`/`PROCESSING`/`REVIEW_REQUIRED`/`SAVED`/`FAILED`/`SKIPPED` và danh sách draft units.                                                                                                                                                                                 |
| `POST /api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/retry`             | Thử lại AI Condensation cho Stage bị `FAILED`                             | Idempotent theo `(sessionId, stageId, sourceRevision)`.                                                                                                                                                                                                                                      |
| `POST /api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/confirm-knowledge` | User chỉnh sửa và xác nhận lưu các đơn vị tri thức độc lập vào Project KB | Lưu thành `knowledge_items` (`CONDENSED_CONTEXT_NOTE`), chuyển Stage sang `SAVED`. Chưa xóa mềm KB gốc.                                                                                                                                                                                      |
| `POST /api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/skip`              | User chủ động chọn `SKIP` kèm `skipWarningAcknowledged: true`             | Áp dụng cho cả xóa Conversation (`CF-DEC-016`) và xóa Main Stage độc lập (`CF-DEC-049`, kể cả khi Platform Key hết RPD).                                                                                                                                                                     |
| `POST /api/v1/projects/{projectId}/deletion-sessions/{sessionId}/cancel`                             | Hủy/Abort trước xác nhận cuối                                             | Mở khóa Conversation / khôi phục chính xác `previous_status` (`ACTIVE`/`LOCKED_READONLY`) của Main Stage; giữ nguyên nguồn gốc, chưa xóa mềm KB gốc, **giữ lại** các Knowledge Item độc lập đã `SAVED`.                                                                                      |
| `POST /api/v1/projects/{projectId}/deletion-sessions/{sessionId}/execute`                            | Xác nhận xóa cuối cùng (`Idempotency-Key`)                                | Chỉ cho phép khi mọi Stage thuộc phiên đã `SAVED` hoặc `SKIPPED`. Xóa mềm KB gốc (loại RAG ngay), xóa cây hội thoại, purge `continuity_*` + `ai_job_provider_steps`, tạo `tombstones` tối thiểu, đánh dấu `UNAVAILABLE` cho tham chiếu liên quan, giữ `sot_decisions` và `ai_usage_records`. |

---

## 5. API Hội thoại Hai tầng, Chapters, Rollover & Phân nhánh (`USR-05`–`USR-11`)

### 5.1. Conversation, Main Stage, Rollover, Macro-Fork & Turns (`USR-02`, `05`, `10`)

| Method & Path                                                                          | Chức năng                                                                                                     | Ghi chú nghiệp vụ                                                                                                                 |
| -------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------- |
| `GET /api/v1/projects/{projectId}/conversations`                                       | Danh sách Conversation thuộc Project                                                                          | —                                                                                                                                 |
| `POST /api/v1/projects/{projectId}/conversations`                                      | Tạo Conversation mới                                                                                          | Tự khởi tạo `Main 1` (`ACTIVE`) và `continuity_epochs` đầu tiên.                                                                  |
| `PATCH /api/v1/projects/{projectId}/conversations/{convId}`                            | Đổi tên hoặc lưu trữ Conversation                                                                             | —                                                                                                                                 |
| `GET /api/v1/projects/{projectId}/conversations/{convId}/outline`                      | Lấy cây Living Outline (`USR-11`): Main Stages, Chapters, Turns tóm tắt, Sub-Branches                         | —                                                                                                                                 |
| `POST /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/rollover`   | Thực hiện **Rollover** tạo Main Stage tiếp theo (`parent_stage_id = stageId`)                                 | Khóa `LOCKED_READONLY` chặng nguồn (tùy chọn cấu hình), mở Stage mới với epoch riêng. **Không tạo Genesis Block (`CF-DEC-014`).** |
| `POST /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/macro-fork` | Tạo tuyến Main song song (Macro-Fork) từ chặng nguồn                                                          | Mở Stage mới cùng `parent_stage_id` và epoch độc lập.                                                                             |
| `GET /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/turns`       | Đọc danh sách Turn của Main Stage (kèm `userContentBlocks`, `quotes[]`, `mainReferences[]`, `subBranchCount`) | Hỗ trợ phân trang cursor `afterSequence`/`limit`.                                                                                 |

### 5.2. Chapters & Chapter Summaries (`USR-11`, `CF-DEC-047`, `CF-DEC-048`)

| Method & Path                                                                                                                 | Chức năng                                                                         | Ghi chú nghiệp vụ                                                                                                          |
| ----------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------- |
| `POST /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/chapters`                                          | Tạo/chia ranh giới Chapter thủ công (`title`, `startSequenceNo`, `endSequenceNo`) | Các Turn trong Chapter phải liên tiếp.                                                                                     |
| `PATCH /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/chapters/{chapterId}`                             | Đổi tên, điều chỉnh ranh giới, tách hoặc gộp Chapter                              | —                                                                                                                          |
| `POST /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/chapters/detect-topics`                            | Chạy AI Job `CHAPTER_TOPIC_DETECTION` (Platform Key)                              | Trả `202 Accepted` kèm `jobId`; đề xuất ranh giới chương để User duyệt.                                                    |
| `POST /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/chapters/{chapterId}/summaries/generate`           | Chạy AI Job `CHAPTER_SUMMARY_GENERATION` (Platform Key)                           | Trả `202 Accepted` kèm `jobId`; sinh bản `DRAFT`.                                                                          |
| `PUT /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/chapters/{chapterId}/summaries/{summaryId}/approve` | User duyệt nguyên văn (`USER_APPROVED`) hoặc sửa rồi duyệt (`USER_EDITED`)        | Chỉ bản đã duyệt mới được Context Compiler dùng làm `CHAPTER_SUMMARY` cho Main tổ tiên ngoài Active Window (`CF-DEC-048`). |

### 5.3. Sub-Branch, Retroactive Branching & Chọn lọc/Cô đọng (`USR-06`, `07`, `09`)

| Method & Path                                                                                               | Chức năng                                                                                                                                    | Ghi chú nghiệp vụ                                                                                                                                                                                                                                |
| ----------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `POST /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/sub-branches`                    | Tạo Sub-Branch mới neo vào `anchorTurnId` trên Main                                                                                          | Không cho tạo nhánh cấp ba (`CF-DEC-009`).                                                                                                                                                                                                       |
| `GET /api/v1/projects/{projectId}/conversations/{convId}/sub-branches/{branchId}/turns`                     | Đọc lịch sử Turn trong Sub-Branch và metadata Turn neo                                                                                       | —                                                                                                                                                                                                                                                |
| `PATCH /api/v1/projects/{projectId}/conversations/{convId}/sub-branches/{branchId}`                         | Đổi tên hoặc lưu trữ chỉ đọc Sub-Branch                                                                                                      | —                                                                                                                                                                                                                                                |
| `DELETE /api/v1/projects/{projectId}/conversations/{convId}/sub-branches/{branchId}`                        | Xóa toàn bộ Sub-Branch (`USR-06`, `CF-DEC-041`)                                                                                              | Purge mọi `continuity_*` + `ai_job_provider_steps` của nhánh; tạo `tombstones`; giữ tri thức KB độc lập đã lưu trước đó.                                                                                                                         |
| `DELETE /api/v1/projects/{projectId}/conversations/{convId}/sub-branches/{branchId}/turns/{turnId}`         | Xóa 1 Turn trong Sub-Branch (`USR-06`, `CF-DEC-041`)                                                                                         | Purge step của Turn, invalidate epoch hiện hành và mở epoch mới từ các Turn chuẩn còn lại.                                                                                                                                                       |
| `POST /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/retroactive-branch/preview`      | Xem trước nhóm Turn liên tiếp sẽ tách khỏi Main (`USR-09`)                                                                                   | Kiểm tra không phá vỡ quan hệ neo của Sub-Branch khác.                                                                                                                                                                                           |
| `POST /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/retroactive-branch`              | Thực hiện **Retroactive Branching** (`Idempotency-Key`)                                                                                      | Trong cùng transaction: chuyển nhóm Turn sang Sub-Branch mới, xóa mềm KB gốc (loại RAG ngay), đánh dấu epoch Main `INVALIDATED`, khởi tạo **2 epoch mới độc lập** cho Main còn lại (gồm cả Turn sau điểm tách) và Sub-Branch mới (`CF-DEC-041`). |
| `POST /api/v1/projects/{projectId}/conversations/{convId}/sub-branches/{branchId}/merge-selection`          | Lưu phần chọn nguyên văn từ Sub-Branch vào Project KB (hoặc khôi phục Turn từng bị tách theo `USR-09`)                                       | **Không gọi AI.** Khôi phục chọn lọc đúng các Turn User chọn; Turn bỏ qua tiếp tục xóa mềm; không sửa hiển thị Main.                                                                                                                             |
| `POST /api/v1/projects/{projectId}/conversations/{convId}/sub-branches/{branchId}/condense`                 | Chạy AI Condense (`mode: "CHERRY_PICK"` với `turnIds[]` → `SUB_BRANCH_CHERRY_PICK_CONDENSE`, hoặc `mode: "ALL"` → `SUB_BRANCH_CONDENSE_ALL`) | Dùng Platform Key (`CF-DEC-047`). Trả `202 Accepted` kèm `jobId` sinh bản nháp `Condensed Context Note`.                                                                                                                                         |
| `POST /api/v1/projects/{projectId}/conversations/{convId}/sub-branches/{branchId}/condense/{jobId}/confirm` | User xem, chỉnh sửa và xác nhận lưu `Condensed Context Note`                                                                                 | Lưu thành `knowledge_items` độc lập trong Project KB để truy xuất chung qua Hybrid Retrieval. **Không dùng cơ chế `Context Mount` (`CF-DEC-047`).**                                                                                              |

---

## 6. API Project Knowledge Base, Source of Truth, Tra cứu & Quote Promote (`USR-08`, `12`)

### 6.1. Project Knowledge Base & Promote Quote (`CF-DEC-012`, `035`, `031C`)

| Method & Path                                                   | Chức năng                                                                                              | Quy tắc nghiệp vụ                                                                                                                                                                                                                             |
| --------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `GET /api/v1/projects/{projectId}/knowledge-items`              | Liệt kê / lọc Knowledge Items còn khả dụng (`itemType`, `query`)                                       | Chỉ trả `is_active = true`; hiển thị trạng thái nguồn gốc (`AVAILABLE`/`UNAVAILABLE` qua tombstone).                                                                                                                                          |
| `GET /api/v1/projects/{projectId}/knowledge-items/{itemId}`     | Chi tiết một Knowledge Item và trạng thái lập chỉ mục Embedding                                        | —                                                                                                                                                                                                                                             |
| `DELETE /api/v1/projects/{projectId}/knowledge-items/{itemId}`  | Xóa mềm thủ công một mục KB độc lập                                                                    | Loại khỏi RAG ngay lập tức (`is_active = false`); dọn vector bất đồng bộ.                                                                                                                                                                     |
| `POST /api/v1/projects/{projectId}/quotes/{quoteRefId}/promote` | **Promote Quote nguyên văn** từ snapshot đã lưu tại Turn đích thành mục KB độc lập (`Idempotency-Key`) | Đọc từ `turn_quote_references.snapshot_text` (hoạt động kể cả khi nguồn gốc đã xóa — giữ `link_status = UNAVAILABLE`); tạo `PROMOTED_QUOTE` idempotent, kích hoạt `embedding_outbox`, không Merge Sub-Branch và không sửa SoT (`CF-DEC-035`). |

### 6.2. Source of Truth (`USR-08`, `CF-DEC-005`, `012`, `026`)

| Method & Path                                                            | Chức năng                                                                              | Quy tắc nghiệp vụ                                                                                                                           |
| ------------------------------------------------------------------------ | -------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| `GET /api/v1/projects/{projectId}/sot-decisions`                         | Liệt kê quyết định SoT (mặc định lọc `status=ACTIVE`; hỗ trợ `includeHistorical=true`) | Kèm danh sách `evidences[]` và `evidenceStatus` (`AVAILABLE`/`UNAVAILABLE`).                                                                |
| `POST /api/v1/projects/{projectId}/sot-decisions`                        | User xác nhận chốt quyết định mới (`Idempotency-Key`)                                  | Bắt buộc có `title`, `scopeDescription`, `decisionContent`, `rationale`, `evidences[]`, `userConfirmed: true`. Không dùng Domain Enum đóng. |
| `POST /api/v1/projects/{projectId}/sot-decisions/{decisionId}/supersede` | User xác nhận **thay thế** một quyết định hiện hành (`Idempotency-Key`)                | Chuyển bản cũ sang `SUPERSEDED`, tạo bản mới `ACTIVE` có `supersedes_decision_id = decisionId`. Không sửa nội dung Turn Main đã lưu.        |
| `POST /api/v1/projects/{projectId}/sot-decisions/{decisionId}/revoke`    | User chủ động thu hồi một quyết định (`Idempotency-Key`)                               | Chuyển trạng thái sang `REVOKED`.                                                                                                           |

### 6.3. Context Box, Command Palette & Dual-Pane (`USR-12`, `CF-DEC-006`, `015`, `033`, `034`)

| Method & Path                                                                       | Chức năng                                                               | Quy tắc nghiệp vụ                                                                                                                                                                       |
| ----------------------------------------------------------------------------------- | ----------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `GET /api/v1/projects/{projectId}/context-box`                                      | Đọc danh sách mục điều hướng trong Context Box                          | Không tự nạp nội dung vào Prompt. Mục trỏ tới nguồn đã xóa trả `linkStatus: "UNAVAILABLE"` và không trả preview gốc.                                                                    |
| `GET /api/v1/projects/{projectId}/search`                                           | Command Palette (`Ctrl+K`) tìm từ khóa trong phạm vi Project theo quyền | Tham số `q`, `types` (`TURN`, `KB_ITEM`, `SOT_RECORD`, `CHAPTER`). Không trả nội dung đã xóa mềm hoặc tombstone.                                                                        |
| `GET /api/v1/projects/{projectId}/conversations/{convId}/main-reference-candidates` | Lấy danh sách Stage/Chapter/Turn hợp lệ cho bộ chọn `@Main`             | Chỉ cùng Conversation; bao gồm Main `LOCKED_READONLY` và Macro-Fork song song; loại Main đã xóa.                                                                                        |
| `GET /api/v1/projects/{projectId}/sources/{sourceKind}/{sourceId}`                  | Tải nội dung nguồn chuẩn cho khung **Dual-Pane** & tạo Quote            | Trả nguyên văn nguồn, `sourceRevision` và trạng thái khả dụng để Client tính Dual-Anchor `locator` + `SHA-256`. Nếu nguồn đã xóa trả `410 SOURCE_DELETED` kèm nhãn tombstone tối thiểu. |

---

## 7. API Xuất dữ liệu (`USR-14`, `CF-DEC-051`) & Chỉ báo Usage (`USR-13`, `CF-DEC-043`)

### 7.1. Export API (`CF-DEC-051`)

| Method & Path                             | Chức năng                                                                                       | Quy tắc nghiệp vụ                                                                                                                                                                                                       |
| ----------------------------------------- | ----------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `POST /api/v1/exports`                    | Tạo yêu cầu Export (`Idempotency-Key`)                                                          | Body: `exportScope` (`PROJECT_ARCHIVE` \| `CONVERSATION` \| `PERSONAL_INTELLIGENCE`), `exportFormat` (`MARKDOWN` \| `JSON`), `projectId`, `conversationId`. Chặn ngay bằng `409 PROJECT_DELETING` nếu Project đang xóa. |
| `GET /api/v1/exports/{exportId}`          | Kiểm tra trạng thái Export Job (`PENDING`/`PROCESSING`/`COMPLETED`/`FAILED`/`EXPIRED`/`PURGED`) | —                                                                                                                                                                                                                       |
| `GET /api/v1/exports/{exportId}/download` | Tải tệp Export đã hoàn tất                                                                      | Core kiểm tra lại quyền và Project không `DELETING` trước khi stream tệp.                                                                                                                                               |

**Cấu trúc JSON chuẩn cho `PROJECT_ARCHIVE` (`CF-DEC-051`):**

```json
{
  "exportVersion": "1.0",
  "exportedAt": "2026-11-25T01:45:00Z",
  "project": { "id": "...", "name": "...", "description": "..." },
  "project_knowledge_base": [
    {
      "id": "...",
      "itemType": "CONDENSED_CONTEXT_NOTE",
      "title": "...",
      "content": "...",
      "sourceLinkStatus": "UNAVAILABLE",
      "sourceTombstone": {
        "objectType": "MAIN_STAGE",
        "displayLabel": "Main 1",
        "deletedAt": "..."
      },
      "createdAt": "..."
    }
  ],
  "source_of_truth": [
    {
      "id": "...",
      "title": "...",
      "scopeDescription": "...",
      "decisionContent": "...",
      "status": "ACTIVE",
      "supersedesDecisionId": null,
      "confirmedAt": "...",
      "evidences": [
        {
          "evidenceKind": "MAIN_TURN",
          "displayLabel": "Turn #4",
          "evidenceStatus": "UNAVAILABLE"
        }
      ]
    }
  ]
}
```

_Tuyệt đối loại trừ khỏi mọi bản Export:_ dữ liệu xóa mềm, `Genesis Block`, embedding vector, HNSW/GIN index, Outbox, `continuity_turn_entries`, `thought`/signatures, raw API Key/DEK/KEK, `ai_execution_audits` và `ai_usage_records`.

### 7.2. Chỉ báo Ngữ cảnh & Thống kê Usage (`USR-13`)

| Method & Path                                                                                | Chức năng                                                                                                                                                            | Ghi chú                                                                            |
| -------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------- |
| `GET /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/context-indicator` | Lấy thông tin hiển thị cho thanh chỉ báo (Rule/Skill đang bật, số Turn, ước lượng trạng thái History, trạng thái `rolloverSuggested`, `effectivePrivacyTierPlanned`) | Hỗ trợ query `subBranchId` tùy chọn.                                               |
| `GET /api/v1/me/usage-summary`                                                               | Xem tổng mức tiêu thụ theo `user_usage_counters` (`ADM-07`) và lịch sử `ai_usage_records` theo Project/Task                                                          | Phân biệt rõ token thực tế (`AVAILABLE`/`PARTIAL`/`UNAVAILABLE`) với số ước lượng. |

---

## 8. API Quản trị Admin Portal (`ADM-01` – `ADM-07`)

Mọi endpoint `/api/v1/admin/**` yêu cầu JWT mang vai trò `ADMIN`. Admin **không** có endpoint đọc raw User Credential hoặc nội dung hội thoại riêng của Project người dùng khác (`ADM-01`, `CF-DEC-039/045`).

| Phân hệ SRS                     | Method & Path                                                          | Chức năng                                                                                                                                   |
| ------------------------------- | ---------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| **ADM-01 Tài khoản**            | `GET /api/v1/admin/users`                                              | Tìm kiếm và xem danh sách tài khoản (email, phương thức đăng nhập, vai trò, trạng thái).                                                    |
|                                 | `PATCH /api/v1/admin/users/{userId}`                                   | Kích hoạt/vô hiệu hóa (`ACTIVE`/`DISABLED`) hoặc đổi vai trò (`USER`/`ADMIN`).                                                              |
| **ADM-02 Platform Key & Model** | `GET /api/v1/admin/platform-credential`                                | Xem trạng thái và `maskedLabel` của Platform Credential (không trả raw key).                                                                |
|                                 | `POST /api/v1/admin/platform-credential/verify`                        | Kiểm tra khóa Platform mới qua FastAPI.                                                                                                     |
|                                 | `PUT /api/v1/admin/platform-credential`                                | Cài đặt hoặc xoay (`ROTATE`) Platform Credential, cập nhật `declaredTier` & `googleCloudProjectRef`.                                        |
|                                 | `DELETE /api/v1/admin/platform-credential`                             | Gỡ (`REMOVED`) Platform Credential.                                                                                                         |
|                                 | `POST /api/v1/admin/encryption/rotate-kek`                             | Kích hoạt tác vụ re-wrap toàn bộ `wrapped_dek` sang phiên bản KEK mới (`CF-DEC-045`).                                                       |
|                                 | `GET /api/v1/admin/task-models`                                        | Đọc bảng `task_model_registry` (tách rời Credential Resolver).                                                                              |
|                                 | `PUT /api/v1/admin/task-models/{taskType}`                             | Cấu hình `primaryModel` và `fallbackModel` tường minh (`CF-DEC-037`).                                                                       |
| **ADM-03 Context Config**       | `GET /api/v1/admin/settings` & `PUT /api/v1/admin/settings/{key}`      | Quản lý tham số nền tảng (`max_input_tokens_soft_cap`, `explicit_ref_cap_ratio`, `embedding_worker_tpm_limit`).                             |
| **ADM-04 Thư viện mẫu**         | `GET / POST / PATCH / DELETE /api/v1/admin/templates/{id}`             | Quản lý mẫu `PERSONA`, `PROJECT_RULE`, `PROJECT_SKILL` (sửa/xóa không ảnh hưởng bản sao User).                                              |
| **ADM-05 Mẫu Prompt**           | `GET / POST /api/v1/admin/prompt-templates` & `POST .../{id}/activate` | Quản lý phiên bản mẫu Prompt A–E cho các tác vụ sinh văn bản hợp lệ V6 (không có mẫu cho Intent/Retrieval nội bộ hay Context Condensation). |
| **ADM-06 Giám sát Tác vụ**      | `GET /api/v1/admin/jobs` & `GET /api/v1/admin/embedding-outbox`        | Tra cứu `ai_jobs` và `embedding_outbox` (lọc theo `status`, `errorCategory`, `projectId`).                                                  |
|                                 | `POST /api/v1/admin/embedding-outbox/resume`                           | Cho phép Admin mở khóa và chạy lại các job `CONFIGURATION_BLOCKED` / `HARD_QUOTA_BLOCKED` sau khi sửa khóa hoặc quota reset (`CF-DEC-042`). |
| **ADM-07 Hạn mức**              | `GET / PUT / DELETE /api/v1/admin/quota-limits`                        | Đặt/sửa/bỏ hạn mức token, số Rule/Skill, dung lượng theo `GLOBAL_DEFAULT`, `USER`, `PROJECT`.                                               |

---

## 9. Tóm tắt Hợp đồng Nội bộ `Core Backend ↔ FastAPI` (`030E`, `CF-DEC-042/043/045`)

Chi tiết JSON schema nằm tại Mục 6.3 của `ContextFlow_A11_Thiet_ke_ky_thuat_v2.md`. Bảng sau chốt 4 endpoint và các bất biến ranh giới bắt buộc:

| Endpoint nội bộ                           | Credential header                          | Timeout & Retry                              | Dữ liệu được phép đi qua ranh giới                                                                                                                                                                                                                                |
| ----------------------------------------- | ------------------------------------------ | -------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `POST /internal/v1/ai/streams`            | `X-Provider-Credential` (User Key)         | `connect=10s, read=45s`, **`max_retries=0`** | `correlation_id`, `provider_call_id`, `task_type`, `provider_options`, `prompt` (A–E + `intelligence_context.{background, instructions}` + `continuity[]`). Trả internal SSE (`provider.dispatched`, `assistant.delta`, `provider.completed`, `provider.failed`). |
| `POST /internal/v1/ai/generate`           | `X-Provider-Credential` (Platform Key)     | `connect=10s, read=60s`, **`max_retries=0`** | `correlation_id`, `provider_call_id`, `task_type`, `provider_options` (`stream=false`), `prompt`, `response_schema`. Trả JSON đồng bộ + `usage` + `native_output_steps`.                                                                                          |
| `POST /internal/v1/ai/embeddings`         | `X-Provider-Credential` (Platform Key)     | `connect=10s, read=30s`, **`max_retries=0`** | `correlation_id`, `provider_call_id`, `task_type` (`QUERY_EMBEDDING` \| `KB_CHUNK_EMBEDDING`), `model`, `output_dimensionality=1536`, `texts[]` (1–10 phần tử). Trả vector đúng 1.536 số hữu hạn.                                                                 |
| `POST /internal/v1/ai/credentials/verify` | `X-Provider-Credential` (Key cần kiểm tra) | `connect=10s, read=15s`, **`max_retries=0`** | `correlation_id`, `provider_call_id`. Gọi kiểm tra metadata nhẹ (không đốt RPD sinh văn bản), trả `{"valid": bool, "error_code": ...}`.                                                                                                                           |

**Bất biến ranh giới:** Không bao giờ truyền `contextflow_user_id`, `contextflow_project_id`, `source_conversation_id`, `source_turn_id`, `job_id` hoặc master encryption key (KEK) sang FastAPI (`CF-DEC-043/045`).

---

## 10. Danh mục Mã lỗi chuẩn (Standardized Error Catalog)

| `error.code`                         |      HTTP | `retryable` | Ý nghĩa & Hành động phía Web                                                                                                   |
| ------------------------------------ | --------: | :---------: | ------------------------------------------------------------------------------------------------------------------------------ |
| `UNAUTHENTICATED`                    |       401 |    false    | JWT thiếu, hết hạn hoặc không hợp lệ → chuyển luồng refresh/login.                                                             |
| `ACCOUNT_DISABLED`                   |       403 |    false    | Tài khoản đã bị Admin vô hiệu hóa (`USR-01`).                                                                                  |
| `FORBIDDEN`                          |       403 |    false    | Không có quyền sở hữu Project/Conversation/nguồn hoặc thiếu vai trò `ADMIN`.                                                   |
| `RESOURCE_NOT_FOUND`                 |       404 |    false    | Không tìm thấy tài nguyên trong phạm vi quyền.                                                                                 |
| `PROJECT_DELETING`                   |       409 |    false    | Project đang ở trạng thái `DELETING` (`CF-DEC-017`) → khóa toàn bộ thao tác và đóng workspace Project.                         |
| `CHAT_SCOPE_LOCKED`                  |       409 |    false    | Main Stage/Conversation đang `LOCKED_READONLY` hoặc `DELETION_PREPARING`.                                                      |
| `IDEMPOTENCY_KEY_REUSED`             |       409 |    false    | Cùng `Idempotency-Key` nhưng khác nội dung payload (`CF-DEC-050`).                                                             |
| `CHAT_REQUEST_IN_PROGRESS`           |       409 |    true     | Tuyến Main Stage/Sub-Branch hiện tại đang có một Chat Request khác chưa kết thúc.                                              |
| `SOURCE_DELETED`                     |       410 |    false    | Nguồn hội thoại đã bị xóa, chỉ còn tombstone (`CF-DEC-015`).                                                                   |
| `SSE_CURSOR_EXPIRED`                 |       410 |    false    | Cursor `Last-Event-ID` đã quá TTL 24h → Web gọi `GET /api/v1/ai/requests/{id}` để đồng bộ Turn chuẩn.                          |
| `USER_CREDENTIAL_UNAVAILABLE`        |       422 |    false    | Chưa cấu hình User Credential hoặc khóa đang `REMOVED`/`REVOKED` → mở modal cài đặt khóa (`USR-15`).                           |
| `PLATFORM_CREDENTIAL_UNAVAILABLE`    |       503 |    false    | Khóa nền tảng thiếu hoặc bị chặn → thông báo lỗi cho tác vụ phụ thuộc Platform Key (không fallback sang User Key).             |
| `DISCLOSURE_REQUIRED`                |       422 |    false    | Chưa xác nhận cảnh báo Unpaid Services cho `FREE`/`UNKNOWN` hoặc mixed-tier → mở modal xác nhận (`CF-DEC-044`).                |
| `INVALID_EXPLICIT_REFERENCE`         |       422 |    false    | `@Main` hoặc `Quote Block` không hợp lệ/lệch `SHA-256` hash/khác Project → yêu cầu tải lại nguồn hoặc gỡ block (`CF-DEC-034`). |
| `EXPLICIT_REFERENCE_BUDGET_EXCEEDED` |       422 |    false    | Tổng `@Main` + Quote vượt trần Tầng 2 (`30% SoftCap`) → yêu cầu thu hẹp phạm vi (`CF-DEC-048`).                                |
| `STAGE_CONTEXT_LIMIT`                |       422 |    false    | Bản thân chuỗi native trên Main Stage vượt `SoftCap` → đề xuất thực hiện `Rollover` (`USR-10`).                                |
| `BRANCH_CONTEXT_LIMIT`               |       422 |    false    | Chuỗi native trên Sub-Branch vượt `SoftCap` → gợi ý mở Sub-Branch mới từ anchor trên Main (`A-11`).                            |
| `APP_USAGE_LIMIT_EXCEEDED`           |       429 |    false    | Vượt hạn mức sử dụng nội bộ do Admin cấu hình (`ADM-07`).                                                                      |
| `PROVIDER_RATE_LIMITED`              | 429 / SSE |    true     | Gemini trả `429` có thể thử lại (RPM/TPM) → hiển thị đếm ngược `retryAfterSeconds`.                                            |
| `PROVIDER_QUOTA_EXHAUSTED`           | 429 / SSE |    false    | Hết hạn mức ngày (RPD) hoặc billing/spend cap → không tự retry vô ích (`CF-DEC-037/042`).                                      |
| `PROVIDER_UNAVAILABLE`               | 503 / SSE |    true     | Gemini trả `503 service_unavailable` hoặc sự kiện `error` giữa stream → cho phép User bấm gửi lại.                             |

---

## 11. Checklist Kiểm thử Tích hợp API theo 4 Mốc

1. **Mốc 1 (`Chat Main` E2E với Mock Adapter):**
   - `POST /me/credential/verify` + `PUT /me/credential` → lưu mã hóa envelope, `GET /me/credential` chỉ trả `maskedLabel`.
   - `POST /ai/chat-requests` trượt precheck (thiếu Key / thiếu disclosure / Quote sai hash) → trả `422` và không tiêu thụ `Idempotency-Key`.
   - `POST` hợp lệ trả `202` → `GET .../events` nhận đúng chuỗi `request.accepted` → `assistant.started` → `assistant.delta` (đã gộp) → `assistant.completed`; ngắt giữa chừng và nối lại bằng `Last-Event-ID` không mất và không trùng text; `POST .../cancel` dừng luồng và không tạo Turn.
2. **Mốc 2 (`Sub-Branch`, `Quote`, `Retroactive Branching`, `Chapters`):**
   - `POST .../retroactive-branch` tách Turn tạo 2 epoch mới độc lập và loại KB gốc khỏi RAG ngay lập tức.
   - `POST .../quotes/{id}/promote` tạo `PROMOTED_QUOTE` idempotent kể cả khi nguồn bị xóa sau khi gửi.
3. **Mốc 3 (`Project KB`, `Hybrid Retrieval`, `SoT`, `Degradation`):**
   - Tắt Platform Key khi gửi Chat → `retrieval.degraded` phát đúng `VECTOR_SEARCH: UNAVAILABLE` (`PARTIAL`), Chat vẫn tiếp tục bằng User Key và FTS/SoT.
   - Chốt và `supersede` SoT → câu hỏi hiện trạng chỉ lấy bản `ACTIVE`; câu hỏi lịch sử lấy kèm bản `SUPERSEDED`.
4. **Mốc 4 (`Deletion Sessions`, `Export`, `Admin Portal`):**
   - Xóa Main Stage độc lập: kiểm chứng cả nhánh `ABORT/UNLOCK` (khôi phục đúng `ACTIVE`/`LOCKED_READONLY`) lẫn nhánh `SKIP` có cảnh báo.
   - Xóa Project: ngay sau `DELETE /projects/{id}`, mọi lời gọi `GET/POST` và `POST /exports` đều trả `409 PROJECT_DELETING`, còn `user_usage_counters` (`ADM-07`) không bị reset.
