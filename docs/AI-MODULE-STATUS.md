# Trạng thái mảng AI Service & AI Memory Engine (ContextFlow V6)

> **Dành cho thành viên & AI Agent:** Đọc file này trước khi quét `ai-service/`, `poc/`, hoặc `core-backend/.../{context,knowledge,retrieval}` để nắm nhanh các thành phần đã hoàn thành, interface/endpoint có thể gọi ngay, và các điểm chờ tích hợp.

**Cập nhật lần cuối:** 02/12/2026 (đối chiếu trên `origin/develop` @ `f9ebc0d`)

---

## 1. Tổng quan tiến độ

### A. 6 hạng mục mảng AI Service & AI Memory Engine

|  #  | Module / Phạm vi                                                                                                 | Trạng thái | Ghi chú & Kiểm chứng                                                                                                                                                                     |
| :-: | :--------------------------------------------------------------------------------------------------------------- | :--------: | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
|  1  | `ai-service/` — XML `PromptBuilder` (A–E), Mock Scenarios, Redaction                                             |  **DONE**  | Đã merge `develop` (PR #6) + sửa thứ tự ưu tiên `mandatory_rules > current_user_request` (`4c7fa90`).                                                                                    |
|  2  | `poc/` — PoC Gate `CF-DEC-038`                                                                                   |  **DONE**  | Đã merge `develop` (PR #7). LIVE 5/5 PASS trên `gemini-3.5-flash-lite` + `gemini-embedding-2` (1536d), T2B cross-key replay ACCEPTED (`poc/CF-DEC-038-REPORT.md`).                       |
|  3  | `ai-service/` — `GeminiInteractionsAdapter` + Error Mapper (7 nhóm) + Validators                                 |  **DONE**  | Đã merge `develop` (PR #10) + chặn trạng thái `failed`/`cancelled`/thiếu `status` (`6263041`). Đã verify LIVE 4/4 luồng + Docker `--no-dev` + 129 pytest PASS.                           |
|  4  | `core-backend/.../context/` — Context Compiler 3 tầng, khử lặp 4 tầng, SoftCap 32K, API `context-indicator`      |  **DONE**  | Đã merge `develop` (PR #11) + hardening PR #23 (`#05` lọc route Sub-Branch), PR #25 (`#13` chặn scope `DELETING`/`DELETION_PREPARING`), PR #31 (`#08` tách DB TX sang snapshot loader). |
|  5  | `core-backend/.../knowledge/` — Auto-KB Projection, Pre-Chunking Exclusion, Chunker, `EmbeddingOutboxWorker`     |  **DONE**  | Đã merge `develop` + hardening PR #28 (`#03` bật `@EnableScheduling` + `EmbeddingOutboxScheduler` chạy định kỳ mặc định + khai báo `CF_PLATFORM_EMBEDDING_CREDENTIAL`).                 |
|  6  | `core-backend/.../retrieval/` — Hybrid RAG (`pgvector` HNSW `relaxed_order` + FTS `public.cf_vi` + Exact Lookup) |  **DONE**  | Đã merge `develop` (PR #12) + hardening PR #32 (`#02` báo suy giảm Exact Lookup đúng 4-enum OpenAPI), PR #33 (`#09` nối `IntentResolver` qua `IntentResolutionPort` vào Compiler & SoT). |

### B. Các domain Core nền tảng & hạ tầng đã có trên `origin/develop`

| Domain / Phạm vi | Trạng thái | Thành phần đã merge |
| :--- | :---: | :--- |
| `identity/` (`PR-5A`) | **DONE (Profile)** | `ProfileController` (`GET/PATCH /api/v1/me`) + `local-demo` identity/seeder (`PR #18`). Chưa có `PersonalIntelligenceController` (`PR-5B`). |
| `credential/` (`PR-2A`) | **DONE** | `UserCredentialController` (`GET/PUT/DELETE /api/v1/me/credential`, `POST .../verify`, `POST /api/v1/me/privacy-acknowledgements`) + envelope encryption (`PR #24`). |
| `project/` (`PR-3A`, `PR-3B`) | **DONE** | `ProjectController` (`GET/POST/PATCH /api/v1/projects/...`) + `ProjectIntelligenceController` (`GET/PUT .../intelligence`, CRUD `rules`/`skills`), đã gọi `IndexGenerationBootstrap`. |
| `conversation/` (`PR-4A`, `PR-4B`) | **DONE** | `ConversationController` (`GET/POST/PATCH .../conversations`, `GET .../outline`, `GET .../stages/{stageId}/turns`), đã gọi `ContinuityEpochBootstrap`. |
| `ai/` (Bootstrap & Hook) | **PARTIAL** | Đã có `ContinuityEpochBootstrap` và `ChatCredentialRemovalService`; **chưa có** Chat Orchestrator (`POST /api/v1/ai/chat-requests`, SSE streaming, cancel). |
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
     - `CompiledContextResult compile(ContextCompileRequest request)` — Đọc snapshot DB ngắn qua `ContextReadSnapshotLoader` (`@Transactional(readOnly = true)`), giải phóng HikariCP connection trước khi gọi retrieval/SoT; biên dịch 3 lớp ngữ cảnh (tôn trọng 2 công tắc Personal/Project độc lập), Active Window (8 lượt, lọc chặt route cả Main và Sub-Branch), khử lặp 4 tầng (đồng bộ alias `QUOTE_REF`), ngân sách SoftCap 32K (`1.15x`).
     - `CompiledContextResult compileForStageIndicator(UUID projectId, UUID conversationId, UUID stageId, UUID subBranchId)`
     - Chặn `409 CHAT_SCOPE_LOCKED` nếu `conversation`, `main_stage` hoặc `sub_branch` đang `DELETING` / `DELETION_PREPARING`; giữ `200 OK` cho `LOCKED_READONLY` và `ARCHIVED`.
   - **REST API đã có:**
     - `GET /api/v1/projects/{projectId}/stages/{stageId}/context-indicator`
     - `GET /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/context-indicator`
   - **Extension Ports:**
     - `IntentResolutionPort` — **Đã có implementation thật** là `IntentResolver` (tự động phân loại `primary_intent`, `time_scope`, `exact_lookup`, `resolved_entities` và truyền sang cả KB retrieval, SoT và `PromptEnvelope`).
     - `KnowledgeRetrievalPort` — **Đã có implementation thật** là `HybridKnowledgeRetrievalService` (fallback trong `ContextPortsConfiguration` tự back-off).
     - `SourceOfTruthPort` — **Chưa có domain `sot`**, đang dùng fallback trả `degraded = true` (`SOT_NOT_CONFIGURED`).

2. **KB Ingestion & Embedding Outbox (`com.contextflow.knowledge`)**
   - **Interface:** `KnowledgeIngestionService.ingestCommittedMainTurn(TurnIngestionRequest request)` — Gọi sau khi commit Turn tuyến `MAIN` (tự loại Quote có `exclude_from_auto_kb = true`, chia đoạn 500–800 tokens + trích `technical_terms`, ghi nguyên tử `knowledge_items` + `knowledge_chunks` + `embedding_outbox`).
   - **Worker & Scheduler:** `EmbeddingOutboxWorker.processNextBatch()` đã được kích hoạt định kỳ bởi `EmbeddingOutboxScheduler` (`@EnableScheduling` trên `ContextFlowApplication`, mặc định `contextflow.knowledge.outbox.scheduling-enabled=true`, `poll-interval-ms=2000`). Claim lô tối đa 10 chunk (`FOR UPDATE SKIP LOCKED`), TPM-throttled, gọi `POST /internal/v1/ai/embeddings` qua `HttpEmbeddingClient`, kiểm tra 5 điều kiện bảo vệ trước khi ghi vector 1536d.
   - **Credential Port:** `EmbeddingCredentialProvider` — Đang dùng fallback đọc `CF_PLATFORM_EMBEDDING_CREDENTIAL` (đã khai báo trong `application.yaml` và `core-backend/.env.example`); domain `admin`/`credential` chỉ cần đăng ký bean implement interface này để lấy Platform Key từ DB khi có Admin Portal.

3. **Hybrid Retrieval (`com.contextflow.retrieval`)**
   - **Service:** `HybridKnowledgeRetrievalService` (implements `KnowledgeRetrievalPort`) — Tự động được `ContextCompilerServiceImpl` inject.
   - Chạy song song 3 nhánh cô lập theo `project_id` + `index_generation` `ACTIVE` + item còn sống: `VECTOR_SEARCH` (`SET LOCAL hnsw.iterative_scan = relaxed_order`), `KEYWORD_SEARCH` (`public.cf_vi`), `EXACT_LOOKUP` (`technical_terms` GIN). Tự suy giảm duyên dáng đúng 4-enum `internal.openapi.yaml` & `public.openapi.yaml`: báo `VECTOR_SEARCH: UNAVAILABLE` nếu `/embeddings` lỗi; báo `KEYWORD_SEARCH: PARTIAL` (`EXACT_LOOKUP_UNAVAILABLE`) nếu Exact Lookup lỗi và gộp `UNAVAILABLE` (`KEYWORD_AND_EXACT_LOOKUP_UNAVAILABLE`) khi cả hai cùng lỗi.

---

## 3. Công việc cần hoàn thành tiếp theo

### A. Hardening Nhóm 3 còn lại cho AI Memory Engine (4 lỗi MEDIUM)

1. **`knowledge/` — `#11` Cắt overlap chặt ≤ 80 tokens & giữ trần 800 tokens:** `KnowledgeChunker.buildOverlapTail()` hiện có thể đẩy nguyên paragraph dài (> 80 tokens) vào đầu chunk kế tiếp và không kiểm tra lại `currentTokens + unitTokens > MAX_CHUNK_TOKENS` (kèm 2 dòng dead code ở nhánh unit > 800).
2. **`knowledge/` — `#12` Re-ingest khi tăng `sourceRevision` (1 → 2) & chống concurrent race:** `KnowledgeIngestionServiceImpl` đang skip ngay khi thấy `(projectId, turnId)` đã tồn tại và dùng check-then-insert; cần upsert theo `source_revision`, vô hiệu hóa chunk cũ và hủy outbox pending cũ.
3. **`knowledge/` — `#14` Atomic conditional `UPDATE ... FROM ...` cho 5 vector-write guards:** `KnowledgeIngestionRepository.verifyAndWriteChunkEmbedding()` hiện mới khóa `FOR UPDATE OF eo`, còn cửa sổ TOCTOU ở mức `READ COMMITTED`; cần chuyển sang conditional `UPDATE` nguyên tử kiểm tra đủ 5 điều kiện tại thời điểm ghi vector.
4. **`context/` — `#10` Cộng overhead XML & `GOVERNANCE_INSTRUCTIONS` vào `LocalTokenEstimator`:** hiện mới cộng raw text của các field, bỏ sót chi phí thẻ XML và `GOVERNANCE_INSTRUCTIONS` của `ai-service`.

### B. Hoàn thiện Mốc 1 (`Chat Main` E2E)

1. **Core Chat Orchestrator & SSE (`com.contextflow.ai`):** Triển khai `POST /api/v1/ai/chat-requests` (precheck đồng bộ, `Idempotency-Key`, giữ slot `one_open_chat_per_main`), Worker gọi `ContextCompilerService.compile(...)` → `ai-service /internal/v1/ai/streams` → commit nguyên tử `turns` + `continuity_turn_entries` → gọi `KnowledgeIngestionService.ingestCommittedMainTurn(...)`, và các endpoint `GET /api/v1/ai/requests/{id}/events` (SSE backlog + live + `Last-Event-ID`), `GET /api/v1/ai/requests/{id}`, `POST /api/v1/ai/requests/{id}/cancel`.
2. **Hoàn thiện `PR-5B` (`identity/`):** Bổ sung `PersonalIntelligenceController` (`GET/PUT /api/v1/me/personal-intelligence`, CRUD `/api/v1/me/personal-skills`).
3. **Web Mốc 1 (`web/`):** Xây dựng UI workspace cho Projects, Project/Personal Intelligence, Credential BYOK + Privacy Disclosure, Chat Main SSE + Context Indicator (hiện `web/` mới chỉ có khung `/projects`, `/api/health`, store và generated OpenAPI types).

### C. Mốc 2–4 & Chuẩn bị Staging/Production

1. **Mốc 2 (Sub-Branch, Quote & Chapters):** Sub-Branch CRUD/Chat, validate Quote (`SHA-256` + `locator`) & `@Main`, Retroactive Branching, Chapters & Chapter Summaries (`AI Job`), Rollover & Macro-Fork.
2. **Mốc 3 (SoT, KB Management & Search):** Triển khai domain `sot/` (implement `SourceOfTruthPort` thay thế fallback `SOT_NOT_CONFIGURED`), `GET/DELETE knowledge-items`, `Promote Quote`, Context Box, Command Palette (`Ctrl+K`) & Dual-Pane source endpoint.
3. **Mốc 4 (Deletion, Export, Admin & Security Hardening):** Deletion Sessions (`Main Stage`, `Conversation`, `Project` cleanup), Export (`Markdown`/`JSON`), Admin Portal (`ADM-01..07`, kết nối `EmbeddingCredentialProvider` đọc Platform Key từ DB), Auth thật (JWT + Google OAuth) và siết chặt cơ chế chặn profile `local-demo` (`#04`) theo hướng fail-closed trước khi deploy staging/prod.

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
