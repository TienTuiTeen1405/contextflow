# Trạng thái mảng AI Service & AI Memory Engine (ContextFlow V6)

> **Dành cho thành viên & AI Agent:** Đọc file này trước khi quét `ai-service/`, `poc/`, hoặc `core-backend/.../{context,knowledge,retrieval}` để nắm nhanh các thành phần đã hoàn thành, interface/endpoint có thể gọi ngay, và các điểm chờ tích hợp.

**Cập nhật lần cuối:** 06/12/2026 — hoàn thành rà soát Mốc 2 (Sub-Branch, Quote, Chapters & Rollover)

---

## 1. Tổng quan tiến độ

### A0. Mốc 2 — Sub-Branch, Quote, Chapters & Rollover: **DONE**
Core backend đã có Sub-Branch CRUD/chat, phân trang Turn theo cursor, Condense với bước xác nhận người dùng, Rollover/Archive, Quote validation (SHA-256 + locator) và `@Main` reference, cùng Chapter CRUD, phát hiện chủ đề và sinh/tóm tắt Chapter qua AI Job. Condense sau xác nhận được đưa vào `knowledge_items` và `embedding_outbox` để xử lý embedding, sau đó truy vấn qua Hybrid Retrieval.

### A. 6 hạng mục mảng AI Service & AI Memory Engine

|  #  | Module / Phạm vi                                                                                                 | Trạng thái | Ghi chú & Kiểm chứng                                                                                                                                                                                                    |
| :-: | :--------------------------------------------------------------------------------------------------------------- | :--------: | :---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
|  1  | `ai-service/` — XML `PromptBuilder` (A–E), Mock Scenarios, Redaction                                             |  **DONE**  | Đã merge `develop` (PR #6) + sửa thứ tự ưu tiên `mandatory_rules > current_user_request` (`4c7fa90`).                                                                                                                   |
|  2  | `poc/` — PoC Gate `CF-DEC-038`                                                                                   |  **DONE**  | Đã merge `develop` (PR #7). LIVE 5/5 PASS trên `gemini-3.5-flash-lite` + `gemini-embedding-2` (1536d), T2B cross-key replay ACCEPTED (`poc/CF-DEC-038-REPORT.md`).                                                      |
|  3  | `ai-service/` — `GeminiInteractionsAdapter` + Error Mapper (7 nhóm) + Validators                                 |  **DONE**  | Đã merge `develop` (PR #10) + chặn trạng thái `failed`/`cancelled`/thiếu `status` (`6263041`). Đã verify LIVE 4/4 luồng + Docker `--no-dev` + 129 pytest PASS.                                                          |
|  4  | `core-backend/.../context/` — Context Compiler 3 tầng, khử lặp 4 tầng, SoftCap 32K, API `context-indicator`      |  **DONE**  | Đã merge `develop` (PR #11) + Nhóm 1–2 (PR #23, PR #25, PR #31) + Nhóm 3 (`#10` `LocalTokenEstimator` tính đầy đủ chi phí XML & `GOVERNANCE_INSTRUCTIONS`).                                                             |
|  5  | `core-backend/.../knowledge/` — Auto-KB Projection, Pre-Chunking Exclusion, Chunker, `EmbeddingOutboxWorker`     |  **DONE**  | Đã merge `develop` + Nhóm 1 (PR #28 `@EnableScheduling`) + Nhóm 3 (`#11` giới hạn overlap ≤ 80 & trần chunk ≤ 800 tokens; `#12` re-ingest `source_revision` & upsert nguyên tử; `#14` conditional UPDATE 5 guard ghi vector). |
|  6  | `core-backend/.../retrieval/` — Hybrid RAG (`pgvector` HNSW `relaxed_order` + FTS `public.cf_vi` + Exact Lookup) |  **DONE**  | Đã merge `develop` (PR #12) + Nhóm 2 (PR #32 báo suy giảm Exact Lookup đúng 4-enum OpenAPI, PR #33 nối `IntentResolver` qua `IntentResolutionPort` vào Compiler & SoT).                                                 |

### B. Các domain Core nền tảng & hạ tầng đã có trên `origin/develop`

| Domain / Phạm vi | Trạng thái | Thành phần đã merge |
| :--- | :---: | :--- |
| `identity/` (`PR-5A`, `PR-5B`) | **DONE** | `ProfileController` (`GET/PATCH /api/v1/me`) (`PR #18`), `PersonalIntelligenceController` (`GET/PUT /api/v1/me/personal-intelligence`, CRUD `/api/v1/me/personal-skills`) (`PR #20`), đã sửa serialization `isEnabled`, clear `description`, `PUT` bảo toàn text nền và bổ sung test PG16 + security test. |
| `credential/` (`PR-2A`) | **DONE** | `UserCredentialController` (`GET/PUT/DELETE /api/v1/me/credential`, `POST .../verify`, `POST /api/v1/me/privacy-acknowledgements`) + envelope encryption (`PR #24`). |
| `project/` (`PR-3A`, `PR-3B`) | **DONE** | `ProjectController` (`GET/POST/PATCH /api/v1/projects/...`) + `ProjectIntelligenceController` (`GET/PUT .../intelligence`, CRUD `rules`/`skills`), đã gọi `IndexGenerationBootstrap`. |
| `conversation/` (`PR-4A`, `PR-4B`) | **DONE** | `ConversationController` (`GET/POST/PATCH .../conversations`, `GET .../outline`, `GET .../stages/{stageId}/turns`), đã gọi `ContinuityEpochBootstrap`. |
| `contracts/` & `web/` types | **UPDATED** | Đã đồng bộ toàn bộ API Mốc 1 + Mốc 3 (SoT, KB Management & Promote Quote, Context Box, Search, `@Main` Candidates & Dual-Pane) vào `contracts/public.openapi.yaml` và sinh lại `web/src/lib/api/generated/public.ts`. |
| `sot/` (M3 Nhánh 1/3) | **DONE** | `SotDecisionController` (`GET/POST .../sot-decisions`, `POST .../supersede`, `POST .../revoke` với `Idempotency-Key`), `SotDecisionServiceImpl` (bảo vệ `one_successor_per_decision`, validate `userConfirmed` & evidence theo project, không sửa Turn Main), `SotRetrievalService` (implement `SourceOfTruthPort` thay thế fallback `SOT_NOT_CONFIGURED`, lọc `CURRENT`=`ACTIVE` và `HISTORICAL_OR_COMPARE`=`ACTIVE`+`SUPERSEDED`, loại `REVOKED`). |
| `knowledge/` & `retrieval/` (M3 Nhánh 2/3) | **DONE** | `KnowledgeItemController` (`GET /knowledge-items`, `GET /knowledge-items/{itemId}` kèm `embeddingSummary`, `DELETE /knowledge-items/{itemId}` xóa mềm loại RAG ngay + hủy outbox, `POST .../quotes/{quoteRefId}/promote` idempotent giữ `sourceLinkStatus` kể cả khi nguồn tombstone), `HybridRetrievalRepository` & `RrfFusionRanker` truyền `sourceLinkStatus` (`AVAILABLE`/`UNAVAILABLE`). |
| `context/` Navigation & Dual-Pane (M3 Nhánh 3/3) | **DONE** | `WorkspaceNavigationController` (`GET /context-box` ẩn preview nguồn `UNAVAILABLE`, `GET /search` loại soft-delete/tombstone/`REVOKED`/`DELETING`, `GET .../main-reference-candidates` gồm `ACTIVE`/`LOCKED_READONLY`/Macro-Fork và loại Sub-Branch chưa gộp, `GET .../sources/{sourceKind}/{sourceId}` hỗ trợ 5 loại `QuoteSourceKind` & trả `410 SOURCE_DELETED` kèm metadata tombstone tối thiểu). |
| `ai/` & `common/idempotency` (M1 Chat E2E) | **DONE** | Đã hoàn thành toàn bộ Mốc 1 Backend (Parts 1 & 2): `OperationReceiptService` (`operation_receipts`), `ContinuityEpochService` đọc `task_model_registry` + `provider-mode`, `CredentialDispatchService` (Mixed-Tier `CF-DEC-044`), `ChatPrecheckService`, `ChatOrchestratorService` (`POST /chat-requests`, `GET /requests/{id}`, `POST /cancel`), `ChatBackgroundWorker` + `DeltaCoalescer` + `ChatErrorMapper` + `KnowledgeIngestionService`, `ChatSseService` (`GET .../events`), `UsageTrackingService` (`ai_usage_records`, `user_usage_counters`, `ai_execution_audits` cho Chat & Embeddings), và `UsageSummaryController` (`GET /api/v1/me/usage-summary`). Xem `docs/M1-CHAT-MAIN-HANDOFF.md`. |
| CI (`.github/workflows/ci.yaml`) | **UPDATED** | Đã thêm `changes` (`dorny/paths-filter@v3`) lọc job `web`/`core`/`ai`/`compose` theo thư mục thay đổi và hủy run cũ trên PR. |

---

## 2. Entry Points & Interface đã sẵn sàng để tích hợp

### A. Python `ai-service/` (Stateless FastAPI — không kết nối DB)

- **Hợp đồng chuẩn:** `contracts/internal.openapi.yaml` (`snake_case`, không nhận `user_id`/`project_id`/`turn_id`).
- **Xác thực nội bộ:** Header `Authorization: Bearer <CF_INTERNAL_SERVICE_TOKEN>` + `X-Provider-Credential: <api_key>` (tự động redact khỏi log/exception).
- **4 endpoints nội bộ:**
  - `POST /internal/v1/ai/streams` — SSE nội bộ (`provider.dispatched`, `assistant.delta`, `provider.completed`, `provider.failed`), dừng khi TCP ngắt kết nối.
  - `POST /internal/v1/ai/generate` — Non-streaming + strict JSON Schema validation (`response_format`).
  - `POST /internal/v1/ai/embeddings` — Batch tối đa 10 text (`QUERY_EMBEDDING` / `KB_CHUNK_EMBEDDING`), vector đúng `1536` chiều hữu hạn.
  - `POST /internal/v1/ai/credentials/verify` — Kiểm tra khóa nhẹ, luôn trả `capability_status = "NOT_TESTED"`.
- **Chế độ chạy:** Biến `CF_PROVIDER_MODE=MOCK` (mặc định dev/CI, hỗ trợ trigger `INVALID_KEY`, `[MOCK_429]`, `[MOCK_ERROR_MID_STREAM]`, `[MOCK_SLOW_STREAM]`, `[MOCK_PARTIAL_USAGE]`) hoặc `CF_PROVIDER_MODE=GEMINI_INTERACTIONS` (gọi Gemini thật).

### B. Java `core-backend/` — Cụm AI Memory Engine

1. **Context Compiler (`com.contextflow.context`)**
   - **Interface:** `ContextCompilerService` (`service/ContextCompilerService.java`)
     - `CompiledContextResult compile(ContextCompileRequest request)` — Đọc snapshot DB ngắn qua `ContextReadSnapshotLoader` (`@Transactional(readOnly = true)`), giải phóng HikariCP connection trước khi gọi retrieval/SoT; biên dịch 3 lớp ngữ cảnh (tôn trọng 2 công tắc Personal/Project độc lập), Active Window (8 lượt, lọc chặt route cả Main và Sub-Branch), khử lặp 4 tầng (đồng bộ alias `QUOTE_REF`), ngân sách SoftCap 32K (`1.15x` qua `LocalTokenEstimator` tính đủ `GOVERNANCE_INSTRUCTIONS` + chi phí thẻ/thuộc tính XML khớp `PromptBuilder`).
     - `CompiledContextResult compileForStageIndicator(UUID projectId, UUID conversationId, UUID stageId, UUID subBranchId)`
     - Chặn `409 CHAT_SCOPE_LOCKED` nếu `conversation`, `main_stage` hoặc `sub_branch` đang `DELETING` / `DELETION_PREPARING`; giữ `200 OK` cho `LOCKED_READONLY` và `ARCHIVED`.
   - **REST API đã có:**
     - `GET /api/v1/projects/{projectId}/stages/{stageId}/context-indicator`
     - `GET /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/context-indicator`
   - **Extension Ports:**
     - `IntentResolutionPort` — **Đã có implementation thật** là `IntentResolver` (tự động phân loại `primary_intent`, `time_scope`, `exact_lookup`, `resolved_entities` và truyền sang cả KB retrieval, SoT và `PromptEnvelope`).
     - `KnowledgeRetrievalPort` — **Đã có implementation thật** là `HybridKnowledgeRetrievalService` (fallback trong `ContextPortsConfiguration` tự back-off).
     - `SourceOfTruthPort` — **Đã có implementation thật** là `SotRetrievalService` (`com.contextflow.sot`), thay thế fallback `SOT_NOT_CONFIGURED`.

2. **KB Ingestion & Embedding Outbox (`com.contextflow.knowledge`)**
   - **Interface:** `KnowledgeIngestionService.ingestCommittedMainTurn(TurnIngestionRequest request)` — Gọi sau khi commit Turn tuyến `MAIN` (tự loại Quote có `exclude_from_auto_kb = true`, chia đoạn trong trần cứng ≤ 800 tokens với overlap ≤ 80 tokens an toàn với fenced code blocks + trích `technical_terms`, upsert nguyên tử theo `source_revision` chống concurrent race, tự vô hiệu hóa chunk cũ và hủy outbox cũ khi `source_revision` tăng hoặc nội dung lọc bị rỗng).
   - **Worker & Scheduler:** `EmbeddingOutboxWorker.processNextBatch()` đã được kích hoạt định kỳ bởi `EmbeddingOutboxScheduler` (`@EnableScheduling` trên `ContextFlowApplication`, mặc định `contextflow.knowledge.outbox.scheduling-enabled=true`, `poll-interval-ms=2000`). Claim lô tối đa 10 chunk (`FOR UPDATE SKIP LOCKED`), TPM-throttled, gọi `POST /internal/v1/ai/embeddings` qua `HttpEmbeddingClient`, thực thi `UPDATE ... FROM ...` có điều kiện kiểm tra nguyên tử cả 5 vector-write guards (bảo vệ nguyên vẹn lease của worker khác nếu worker hiện tại bị mất lease).
   - **Credential Port:** `EmbeddingCredentialProvider` — Đang dùng fallback đọc `CF_PLATFORM_EMBEDDING_CREDENTIAL` (đã khai báo trong `application.yaml` và `core-backend/.env.example`); domain `admin`/`credential` chỉ cần đăng ký bean implement interface này để lấy Platform Key từ DB khi có Admin Portal.

3. **Hybrid Retrieval (`com.contextflow.retrieval`)**
   - **Service:** `HybridKnowledgeRetrievalService` (implements `KnowledgeRetrievalPort`) — Tự động được `ContextCompilerServiceImpl` inject.
   - Chạy song song 3 nhánh cô lập theo `project_id` + `index_generation` `ACTIVE` + item còn sống: `VECTOR_SEARCH` (`SET LOCAL hnsw.iterative_scan = relaxed_order`), `KEYWORD_SEARCH` (`public.cf_vi`), `EXACT_LOOKUP` (`technical_terms` GIN). Tự suy giảm duyên dáng đúng 4-enum `internal.openapi.yaml` & `public.openapi.yaml`: báo `VECTOR_SEARCH: UNAVAILABLE` nếu `/embeddings` lỗi; báo `KEYWORD_SEARCH: PARTIAL` (`EXACT_LOOKUP_UNAVAILABLE`) nếu Exact Lookup lỗi và gộp `UNAVAILABLE` (`KEYWORD_AND_EXACT_LOOKUP_UNAVAILABLE`) khi cả hai cùng lỗi.

   - **Hybrid Retrieval (`com.contextflow.retrieval`):** Gắn `EmbeddingUsageRecorder` + `EmbeddingUsageContext` để ghi nhận `ai_usage_records` (`QUERY_EMBEDDING`) gắn đúng `correlation_id` của Chat Request.
4. **Core Chat Orchestrator, SSE & Usage (`com.contextflow.ai` + `com.contextflow.common.idempotency`)**
   - `POST /api/v1/ai/chat-requests`, `GET /api/v1/ai/requests/{requestId}`, `POST /api/v1/ai/requests/{requestId}/cancel`, `GET /api/v1/ai/requests/{requestId}/events` (SSE backlog → live, `Last-Event-ID`, TTL 24h, heartbeat `15s`).
   - `GET /api/v1/me/usage-summary` (bảng tổng hợp usage, hạn mức `ADM-07`, `byProject`, `byTaskType`, `recentRecords` đối chiếu thực tế vs `estimatedInputTokens`). Chi tiết tích hợp xem `docs/M1-CHAT-MAIN-HANDOFF.md`.

---

## 3. Công việc cần hoàn thành tiếp theo

### A. Hoàn thiện Mốc 1 (`Chat Main` E2E)

1. **Web Mốc 1 (`web/`):** Xây dựng UI workspace cho Projects, Project/Personal Intelligence, Credential BYOK + Privacy Disclosure (kể cả Mixed-Tier), Chat Main SSE + `Last-Event-ID` + Cancel + banner `retrieval.degraded` + Context Indicator và trang Usage Summary trên nền backend & `web/src/lib/api/generated/public.ts` đã hoàn tất. (Toàn bộ Backend Mốc 1 Phần 1 & Phần 2 đã **DONE** — xem `docs/M1-CHAT-MAIN-HANDOFF.md`).

### B. Mốc 2–4 & Chuẩn bị Staging/Production

1. **Mốc 2 (Sub-Branch, Quote & Chapters):** **DONE** (Sub-Branch CRUD/Chat, validate Quote `SHA-256` + `locator` & `@Main`, Retroactive Branching, Chapters & Chapter Summaries qua AI Job, Rollover & Macro-Fork).
2. **Mốc 3 (SoT, KB Management & Search):** **DONE** toàn bộ Backend 3/3 nhánh (**Nhánh 1/3** `sot/` + `SourceOfTruthPort`; **Nhánh 2/3** `GET/DELETE knowledge-items`, `Promote Quote`, `linkStatus` trong Hybrid RAG; **Nhánh 3/3** `GET /context-box`, `GET /search`, `GET .../main-reference-candidates`, `GET .../sources/{sourceKind}/{sourceId}`) và tự động ghi `context_box_items` qua `ContextBoxRecorder` khi tạo/cập nhật Main Stage, Chapter, Chapter Summary, Sub-Branch và Merge Turn (`USR-12`). Sẵn sàng ghép Web Mốc 3 trên `web/src/lib/api/generated/public.ts`.
3. **Mốc 4 (Deletion, Export, Admin & Security Hardening):** **DONE** cho phần MVP Demo Backend: Deletion Lifecycle (`USR-02A/02B/02C`: `Main Stage`, `Conversation`, `Project` cleanup + `DeletionCondensationWorker` + `ProjectDeletionCleanupWorker`), Export (`USR-14`: `Markdown`/`JSON`), Admin User Management (`ADM-01`), và `PlatformEmbeddingCredentialProvider` nối `CredentialDispatchService` đọc DB ưu tiên trước env. Còn lại hậu MVP Demo: `ADM-02`–`ADM-07`, Auth thật (`USR-01`: JWT + Google OAuth), và siết chặt cơ chế chặn profile `local-demo` (`#04`) theo hướng fail-closed trước khi deploy staging/prod.

---

## 4. Lệnh kiểm chứng nhanh

> Lưu ý: CI (`.github/workflows/ci.yaml`) đã lọc job theo đường dẫn file thay đổi; PR chỉ sửa `docs/` sẽ bỏ qua các job build nặng (`web`, `core`, `ai`, `compose`).

```bash
# Python ai-service
cd ai-service && uv run ruff check . && uv run mypy app tests && uv run pytest

# Java core-backend (cần Docker cho PostgreSQL 16 + pgvector Testcontainers)
cd core-backend && ./mvnw.cmd -B verify

# Kiểm tra hợp đồng Core <-> AI
npm run contracts:check
```

### Live smoke

`CondenseLiveSmokeTest` gọi `POST /internal/v1/ai/generate` qua `GenerateAiClient` cho cả hai mode Condense. Testcontainers chạy image của `ai-service` ở mode MOCK trên cổng tạm. Test kiểm tra HTTP 200 và bản tóm tắt trả về sau khi FastAPI xác thực payload. Cần Docker và JDK 21.

Từ root repo, chạy bằng PowerShell:

```powershell
docker build -t contextflow-ai-service:live-smoke ./ai-service
cd core-backend
$env:AI_SERVICE_MOCK = "true"
.\mvnw.cmd -Dtest=CondenseLiveSmokeTest test
```

Khi chạy `verify`, Maven cũng chạy live smoke nếu `AI_SERVICE_MOCK=true`. Bỏ biến này để trở về chế độ mặc định.

Với cùng image và biến môi trường, chạy `.\mvnw.cmd -Dtest=ChapterTopicLiveSmokeTest test` từ `core-backend` để kiểm tra phát hiện chủ đề Chapter. Test gửi `POST .../stages/{stageId}/chapters/detect-topics`, nhận HTTP 202, chạy worker với PostgreSQL và ai-service MOCK, rồi đọc job để kiểm tra đề xuất Chapter khớp với số thứ tự của các Turn trên Main.

Lệnh trên cũng chạy kiểm thử sinh tóm tắt Chapter. Để chạy riêng test này, dùng `.\mvnw.cmd "-Dtest=ChapterTopicLiveSmokeTest#generatesAndPersistsDraftForSelectedChapter" test`. Test gửi `POST .../chapters/{chapterId}/summaries/generate`, kiểm tra job chỉ dùng Turn thuộc Chapter đã chọn và đối chiếu `summaryId`, nội dung cùng phiên bản nguồn với bản `DRAFT` trong PostgreSQL.

Ngoài ra, `MvpBackendLiveSmokeTest` (cùng tag `@Tag("live-smoke")` và `AI_SERVICE_MOCK=true`) kiểm chứng end-to-end toàn bộ 4 endpoint nội bộ thật giữa `core-backend` và `ai-service` (`credentials/verify`, `streams` SSE, `embeddings` + Hybrid Search, `generate` cho `MAIN_STAGE_CONDENSATION`), cùng auto-populate `context_box_items` (`AVAILABLE` → `UNAVAILABLE`) và Export.
