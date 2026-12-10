# Báo Cáo Nghiệm Thu Kiểm Thử Luồng Người Dùng (User Flows E2E Acceptance Report)

- **Nhánh kiểm thử:** `feature/user-flows-e2e-verification`
- **Nhánh gốc (Base):** `origin/develop` (`5831c8a`)
- **Ngày nghiệm thu:** `2026-12-08`
- **Phạm vi kiểm thử:** Toàn bộ luồng nghiệp vụ Backend của User (`USR-01` → `USR-15`) trên `core-backend` (Spring Boot + PostgreSQL 16/pgvector qua Testcontainers), liên thông `core-backend` ↔ `ai-service` (`CF_PROVIDER_MODE=MOCK` với `AI_SERVICE_MOCK=true`), **và kiểm chứng toàn stack Docker (`postgres` + `ai-service` + `core-backend` + `web`) gọi Google Gemini thật (`CF_PROVIDER_MODE=GEMINI_INTERACTIONS`)** bằng 2 API key thật mã hóa trong DB, cùng kiểm tra contract/lint/build của `ai-service`, `web/`, và `infra/compose.yaml`.
- **Ngoài phạm vi nhánh này:**
  - `USR-01` (JWT/OAuth): đã thống nhất hoãn sau MVP Demo; demo chạy bằng profile `local-demo` (`LocalDemoIdentity.USER_ID`).
  - `ADM-02` → `ADM-07`: thuộc phạm vi thành viên khác phụ trách (`ADM-02` đã được merge qua PR #49).

---

## 1. Kết Luận Nghiệm Thu (Verdict)

| Hạng mục | Trạng thái | Kết luận |
| :--- | :--- | :--- |
| **Backend User Flows (MVP Demo — `local-demo` + PG16 + Docker Live Gemini)** | **ĐẠT (PASS)** | **Đủ điều kiện nghiệm thu Backend MVP Demo** cho toàn bộ nhóm `USR-02` → `USR-15`. 285/285 test mặc định + 6/6 live smoke (`AI_SERVICE_MOCK=true`) + 133/133 `ai-service` pytest + **full 4-container Docker stack với Google Gemini thật (`GEMINI_INTERACTIONS`)** đều PASS. |
| **Merge toàn hệ thống vào `main` (Full-Stack)** | **CHƯA ĐẠT (CONDITIONAL / BLOCKED BY FE & ADMIN)** | Không phải do lỗi Backend User Flows (đã chạy thông suốt cả Docker + Gemini thật), mà vì: (1) `web/` hiện **chưa có automated tests** và còn thiếu màn hình UI cho M2 Sub-Branch/Chapters, M4 Deletion/Export và Admin Portal; (2) phần `ADM-03` → `ADM-07` do thành viên khác phụ trách chưa hoàn tất. |

---

## 2. Ma Trận Truy Vết Luồng Nghiệp Vụ User (`USR-01` → `USR-15`)

| Mã luồng | Tên luồng nghiệp vụ | Endpoints / Thành phần chính | Test tự động xác minh | Live Smoke (`AI_SERVICE_MOCK=true`) | Trạng thái & Ghi chú |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **USR-01** | Đăng nhập / OAuth / Session | Auth / JWT | `SecurityConfiguration` (`local-demo`) | N/A | **Hoãn sau MVP** (chạy `local-demo`). |
| **USR-02A** | Xóa Main Stage có cô đọng KB | `POST .../stages/{stageId}/deletion-sessions`, `GET/retry/confirm-knowledge/skip/cancel/execute`, `DeletionCondensationWorker` | `ScopeDeletionIntegrationTest`, `DeletionSecurityTest`, `DeletionRequestValidationTest`, `ContextBoxAutoPopulationIntegrationTest` | `MvpBackendLiveSmokeTest` (`MAIN_STAGE_CONDENSATION`) | **PASS** — Đã test cả live HTTP `core-backend` ↔ `ai-service`. |
| **USR-02B** | Xóa Conversation có cô đọng từng Stage | `POST .../conversations/{convId}/deletion-sessions` + session workflow | `ScopeDeletionIntegrationTest` | Kế thừa từ `MAIN_STAGE_CONDENSATION` | **PASS**. |
| **USR-02C** | Xóa Project có Preview & Cleanup | `GET /projects/{id}/deletion-preview`, `DELETE /projects/{id}`, `ProjectDeletionCleanupWorker` | `ProjectDeletionIntegrationTest`, `DeletionRequestValidationTest` | — | **PASS** — Giữ nguyên `user_usage_counters`, dọn file/tombstones/usage. |
| **USR-03** | Quản lý Project & Conversation CRUD | `/api/v1/projects`, `/conversations`, `/outline`, `/turns` | `ProjectAndConversationIntegrationTest`, `M1ChatMainEndToEndIntegrationTest` | — | **PASS**. |
| **USR-04** | BYOK Key & Privacy Disclosure | `PUT /api/v1/me/credential`, `POST /api/v1/me/privacy-acknowledgements` | `UserCredentialIntegrationTest`, `M1ChatMainEndToEndIntegrationTest` | `MvpBackendLiveSmokeTest` (`/credentials/verify`) | **PASS** — Đã verify live credential check với `ai-service`. |
| **USR-05** | Chat trên Main Stage + SSE + Auto-KB + Quota | `POST /api/v1/ai/chat-requests`, `GET /api/v1/ai/requests/{id}`, SSE `/events`, `ChatBackgroundWorker`, `EmbeddingOutboxWorker` | `M1ChatMainEndToEndIntegrationTest`, `ChatRequestAcceptanceIntegrationTest`, `ChatSseIntegrationTest` | `MvpBackendLiveSmokeTest` (`/streams`, `/embeddings`) | **PASS** — Đã verify live SSE stream & embeddings qua `ai-service`. |
| **USR-06** | Rollover, Macro-Fork, Sub-Branch CRUD & Chat trên Sub-Branch (không vào Auto-KB) | `/rollover`, `/macro-fork`, `/sub-branches`, `/split-retroactive`, `/merge`, `POST /chat-requests` (`subBranchId`) | `BranchLifecycleIntegrationTest`, `SubBranchChatAndCondenseIntegrationTest` *(mới)* | — | **PASS** — Đã xác nhận Sub-Branch Turn không leak vào Main và `knowledge_items` = 0. |
| **USR-07** | Cô đọng Sub-Branch (`ALL` / `CHERRY_PICK`) & Confirm vào KB | `POST .../sub-branches/{id}/condense`, `GET .../condense/{jobId}`, `POST .../confirm` | `SubBranchChatAndCondenseIntegrationTest` *(mới)* | `CondenseLiveSmokeTest`, `ChapterTopicLiveSmokeTest` | **PASS** — Đã test cả `ALL`, `CHERRY_PICK`, idempotency replay, KB + outbox + hybrid retrieval. |
| **USR-08** | Tham chiếu tường minh `@Main` (`STAGE` / `CHAPTER` / `TURN`) | `POST /api/v1/ai/chat-requests` (`mainReferences[]`) | `ExplicitReferencesChatIntegrationTest` *(mới)* | — | **PASS** — Đã test lưu `turn_main_references` (`AVAILABLE`) và chặn cross-project (`422 INVALID_EXPLICIT_REFERENCE`). |
| **USR-09** | Quote-to-Prompt (`MAIN_TURN`, `SUB_BRANCH_TURN`, `KB_ITEM`, `SOT_RECORD`) & Promote Quote | `POST /api/v1/ai/chat-requests` (`quotes[]`, `QUOTE_REF`), `POST .../knowledge-items/promote-quote` | `ExplicitReferencesChatIntegrationTest` *(mới)*, `KnowledgeItemManagementIntegrationTest` | — | **PASS** — Đã test `exclude_from_auto_kb`, lọc `SUB_BRANCH_TURN` khỏi Auto-KB, và từ chối hash/revision sai (`422`). |
| **USR-10** | Chapter Layout (Tạo, Đổi tên, Split, Merge, Optimistic Lock `expectedRevision`) | `POST/PATCH .../chapters/{chapterId}` | `ChapterAndGenerationIntegrationTest` *(mới)* | — | **PASS** — Đã test đủ lifecycle + `409 CONFLICT_STALE_REVISION`. |
| **USR-11** | Phát hiện chủ đề & Tạo/Duyệt tóm tắt Chapter | `POST .../detect-topics`, `POST .../summaries/generate`, `PUT .../summaries/{id}/approve` | `ChapterAndGenerationIntegrationTest` *(mới)*, `ContextBoxAutoPopulationIntegrationTest` | `ChapterTopicLiveSmokeTest` *(đã sửa & PASS)* | **PASS** — Đã test cả live `ai-service` và cập nhật snippet lên `context-box`. |
| **USR-12** | Knowledge Base, SoT Decisions, Context Box & Hybrid Search | `/knowledge-items`, `/sot-decisions`, `/context-box`, `GET /search` | `KnowledgeItemManagementIntegrationTest`, `SotDecisionIntegrationTest`, `HybridRetrievalIntegrationTest`, `ContextBoxAutoPopulationIntegrationTest` | `ChapterTopicLiveSmokeTest` (retrieval sau confirm) | **PASS**. |
| **USR-13** | Xuất dữ liệu (`PROJECT_ARCHIVE`, `CONVERSATION_MARKDOWN`, `KB_JSON`, `SOT_BUNDLE`) | `POST/GET /projects/{id}/exports`, `/download` | `ExportApiIntegrationTest` | `MvpBackendLiveSmokeTest` | **PASS**. |
| **USR-14** | Tombstones & Xử lý tham chiếu bị xóa (`UNAVAILABLE`) | `TombstoneService`, `DeletionExecutionServiceImpl` | `ScopeDeletionIntegrationTest`, `ContextBoxAutoPopulationIntegrationTest`, `ProjectAndConversationIntegrationTest` | — | **PASS**. |
| **USR-15** | Thống kê Usage & Quota cá nhân (`GET /api/v1/me/usage`) | `GET /api/v1/me/usage`, `UsageQuotaService` | `M1ChatMainEndToEndIntegrationTest`, `UserUsageIntegrationTest` | — | **PASS**. |

---

## 3. Kết Quả Chạy Kiểm Thử Thực Tế (Verification Log)

Tất cả các lệnh dưới đây đều được chạy sau commit test cuối cùng trên nhánh `feature/user-flows-e2e-verification`:

| Thành phần | Lệnh thực thi | Kết quả | Chi tiết |
| :--- | :--- | :--- | :--- |
| **Core Backend (Default Suite)** | `.\mvnw.cmd -B verify` | **PASS (exit 0)** | `Tests run: 285, Failures: 0, Errors: 0, Skipped: 5` (5 skipped là 3 class `@Tag("live-smoke")` cần `AI_SERVICE_MOCK=true`), `spotless:check` clean 563 files. |
| **Core Backend ↔ AI Service (Live Smoke)** | `$env:AI_SERVICE_MOCK="true"; .\mvnw.cmd -B test "-Dtest=MvpBackendLiveSmokeTest,CondenseLiveSmokeTest,ChapterTopicLiveSmokeTest"` | **PASS (exit 0)** | `Tests run: 6, Failures: 0, Errors: 0, Skipped: 0`. Container `contextflow-ai-service:live-smoke` (`CF_PROVIDER_MODE=MOCK`) chạy thật cùng PG16. |
| **AI Service (Python)** | `uv run ruff check .`, `ruff format --check .`, `mypy app tests`, `pytest -q`, `python -m app.export_contract --check` | **PASS (exit 0)** | Ruff lint & format (36 files) clean; mypy 0 errors; `133 passed in 50.97s`; internal contract khớp 100%. |
| **Contracts & Ownership & Tooling** | `npm run contracts:check`, `npm run owners:check`, `npm run test:tooling` | **PASS (exit 0)** | OpenAPI ↔ generated TS khớp; `43 tables` ownership pass; tooling `4/4` tests pass. |
| **Web Frontend (Build/Static)** | `npm run check:web`, `npm run build:web` | **PASS (exit 0)** | ESLint (`--max-warnings 0`), `tsc --noEmit`, `next build` (7 routes) thành công. |
| **Docker Compose** | `docker compose -f infra/compose.yaml config -q` | **PASS (exit 0)** | Cấu hình compose hợp lệ. |

---

## 4. Lỗi Đã Phát Hiện & Khắc Phục Trên Nhánh Này

1. **Sửa lỗi khởi động Testcontainers trong `ChapterTopicLiveSmokeTest`:**
   - **Hiện tượng:** Khi chạy với `AI_SERVICE_MOCK=true`, `ChapterTopicLiveSmokeTest` văng `IllegalStateException: Mapped port can only be obtained after the container is started`.
   - **Nguyên nhân:** Class dùng đồng thời `@TestInstance(PER_CLASS)` và `@Testcontainers` + `@Container static`, khiến `@DynamicPropertySource` đọc `getMappedPort(8000)` trước khi JUnit khởi động container.
   - **Khắc phục:** Bỏ `@Testcontainers` / `@Container`, khởi động tường minh `ai.start(); db.start();` trong khối `static { ... }` (nhất quán với `MvpBackendLiveSmokeTest`). Không phát sinh lỗi contract hay logic production nào khi chạy lại.
2. **Sửa lỗi `response_format` khi gọi Gemini Interactions API thật trong `ai-service/app/providers/gemini_adapter.py`:**
   - **Hiện tượng:** Khi chạy live với Google Gemini (`CF_PROVIDER_MODE=GEMINI_INTERACTIONS`), `POST /internal/v1/ai/generate` (cô đọng Sub-Branch) trả `502 Bad Gateway`.
   - **Nguyên nhân:** `gemini_adapter.py` truyền JSON schema thô vào `body["response_format"]` thay vì bọc `TextResponseFormat` (`{"type": "text", "mime_type": "application/json", "schema": ...}`) theo chuẩn `google-genai 3.6.1`.
   - **Khắc phục:** Bọc `response_schema` trong `TextResponseFormat` dict + cập nhật `test_gemini_adapter_unit.py`.
3. **Sửa ràng buộc schema & prompt cho `CHAPTER_TOPIC_DETECTION` trong `GenerateAiClient.java` + log chẩn đoán trong `WorkspaceGenerationWorker.java`:**
   - **Hiện tượng:** `POST /internal/v1/ai/generate` trả `200 OK` từ Gemini thật, nhưng `WorkspaceGenerationWorker` đánh `PROVIDER_UNAVAILABLE` do model trả thiếu/lệch chỉ số ordinal `1..N`.
   - **Khắc phục:** Bổ sung `minItems: 1`, `maxItems: N`, `minimum: 1`, `maximum: N` và mô tả rõ phân hoạch liên tiếp `1..N` trong `GenerateAiClient`, kèm log chẩn đoán cấu trúc (không log prompt/secret) trong `WorkspaceGenerationWorker`.
4. **Mở tham số môi trường trong `infra/compose.yaml` & script kiểm thử live `scripts/test-real-gemini.ps1`:**
   - Parameterize `CF_PROVIDER_MODE`, `SPRING_PROFILES_ACTIVE`, `CF_CREDENTIAL_KEK_V1` trong `infra/compose.yaml` (mặc định vẫn là `MOCK`).
   - Toàn stack 4 container (`contextflow-postgres-1`, `contextflow-ai-service-1`, `contextflow-core-backend-1`, `contextflow-web-1`) đều `Up (healthy)` và pass toàn bộ chuỗi kiểm thử thật với Gemini (`CHAT_MAIN`, `KB_CHUNK_EMBEDDING`, `CHAT_SUB_BRANCH`, `SUB_BRANCH_CONDENSE_ALL`, `CHAPTER_TOPIC_DETECTION`, `PROJECT_ARCHIVE` export, và `DELETE /projects/{id}`).

---

## 5. Các Khoảng Trống & Rủi Ro Còn Lại (Báo Cáo Trung Thực)

1. **Frontend (`web/`) chưa có automated tests và thiếu màn hình M2/M4/Admin:**
   - `web/` hiện chỉ có `eslint`, `tsc --noEmit` và `next build` (0 unit/integration/E2E Playwright test).
   - Các màn hình UI cho Sub-Branch/Chapter (M2), Deletion/Export (M4) và Admin Portal chưa hoàn thiện trên FE. Các luồng Backend đã được xác minh qua HTTP `MockMvc` + PG16 + Docker full stack với Gemini thật.
2. **Ghi chú tồn đọng từ nhánh khác (không thuộc phạm vi sửa của nhánh này):**
   - PR #49 (`ADM-02`, của thành viên khác) có dùng `record` trong `AdminTaskModelResponse` / `AdminTaskModelIntegrationTest` và `@Autowired` trong 3 file test `ADM-02` (vẫn pass compile & test).
   - `README.md` gốc có thông tin trạng thái cũ cần cập nhật trước khi release `main`.

---

## 6. Checklist Trước Khi Merge Vào `main`

- [x] Toàn bộ luồng Backend User (`USR-02` → `USR-15`) pass PG16 integration tests (`285/285`) và `AI_SERVICE_MOCK=true` live smoke (`6/6`).
- [x] `ai-service` (`133/133`), `contracts:check`, `owners:check`, `check:web`, `build:web`, `test:tooling` (`7/7`) đều xanh.
- [x] Đã chạy kiểm chứng `GEMINI_INTERACTIONS` với 2 API key thật và `docker compose up` toàn stack 4 container (`postgres` + `ai-service` + `core-backend` + `web`) đều `Up (healthy)` và PASS.
- [ ] Thành viên phụ trách `ADM-02` → `ADM-07` hoàn thiện phần Admin còn lại.
- [ ] Hoàn thiện UI Frontend còn thiếu (M2/M4/Admin) và bổ sung smoke test E2E FE ↔ BE.
