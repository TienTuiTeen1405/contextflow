# Trạng thái mảng AI Service & AI Memory Engine (ContextFlow V6)

> **Dành cho thành viên & AI Agent:** Đọc file này trước khi quét `ai-service/`, `poc/`, hoặc `core-backend/.../{context,knowledge,retrieval}` để nắm nhanh các thành phần đã hoàn thành, interface/endpoint có thể gọi ngay, và các điểm chờ tích hợp.

**Cập nhật lần cuối:** 30/11/2026 (đối chiếu trên `origin/develop` @ `92c28ad`)

---

## 1. Tổng quan tiến độ 6 hạng mục mảng AI

|  #  | Module / Phạm vi                                                                                                 | Trạng thái | Ghi chú & Kiểm chứng                                                                                                                                               |
| :-: | :--------------------------------------------------------------------------------------------------------------- | :--------: | :----------------------------------------------------------------------------------------------------------------------------------------------------------------- |
|  1  | `ai-service/` — XML `PromptBuilder` (A–E), Mock Scenarios, Redaction                                             |  **DONE**  | Đã merge `develop` (PR #6) + sửa thứ tự ưu tiên `mandatory_rules > current_user_request` (`4c7fa90`).                                                              |
|  2  | `poc/` — PoC Gate `CF-DEC-038`                                                                                   |  **DONE**  | Đã merge `develop` (PR #7). LIVE 5/5 PASS trên `gemini-3.5-flash-lite` + `gemini-embedding-2` (1536d), T2B cross-key replay ACCEPTED (`poc/CF-DEC-038-REPORT.md`). |
|  3  | `ai-service/` — `GeminiInteractionsAdapter` + Error Mapper (7 nhóm) + Validators                                 |  **DONE**  | Đã merge `develop` (PR #10) + chặn trạng thái `failed`/`cancelled`/thiếu `status` (`6263041`). Đã verify LIVE 4/4 luồng + Docker `--no-dev` + 129 pytest PASS.     |
|  4  | `core-backend/.../context/` — Context Compiler 3 tầng, khử lặp 4 tầng, SoftCap 32K, API `context-indicator`      |  **DONE**  | Đã merge `develop` (PR #11). MapStruct, enum chuẩn `internal.openapi.yaml`, PG16 Testcontainers + Spotless PASS.                                                   |
|  5  | `core-backend/.../knowledge/` — Auto-KB Projection, Pre-Chunking Exclusion, Chunker, `EmbeddingOutboxWorker`     |  **DONE**  | Đã merge `develop`. Ghi nguyên tử, idempotent, 5 vector-write guards, 7 nhóm lỗi, `HttpEmbeddingClient` test qua HTTP thật + PG16 PASS.                            |
|  6  | `core-backend/.../retrieval/` — Hybrid RAG (`pgvector` HNSW `relaxed_order` + FTS `public.cf_vi` + Exact Lookup) |  **DONE**  | Đã merge `develop` (PR #12). Đã tự cắm vào `KnowledgeRetrievalPort`, RRF ($k=60$), `RelevanceGate`, `RetrievalDegraded`, PG16 PASS.                                |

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
     - `CompiledContextResult compile(ContextCompileRequest request)` — Biên dịch đủ 3 lớp ngữ cảnh (tôn trọng 2 công tắc Personal/Project độc lập), Active Window (8 lượt), khử lặp 4 tầng (đồng bộ alias `QUOTE_REF`), ngân sách SoftCap 32K (`1.15x`).
     - `CompiledContextResult compileForStageIndicator(UUID projectId, UUID conversationId, UUID stageId, UUID subBranchId)`
   - **REST API đã có:**
     - `GET /api/v1/projects/{projectId}/stages/{stageId}/context-indicator`
     - `GET /api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/context-indicator`
   - **Extension Ports:**
     - `KnowledgeRetrievalPort` — **Đã có implementation thật** là `HybridKnowledgeRetrievalService` (fallback trong `ContextPortsConfiguration` tự back-off).
     - `SourceOfTruthPort` — **Chưa có domain `sot`**, đang dùng fallback trả `degraded = true` (`SOT_NOT_CONFIGURED`).

2. **KB Ingestion & Embedding Outbox (`com.contextflow.knowledge`)**
   - **Interface:** `KnowledgeIngestionService.ingestCommittedMainTurn(TurnIngestionRequest request)` — Gọi sau khi commit Turn tuyến `MAIN` (tự loại Quote có `exclude_from_auto_kb = true`, chia đoạn 500–800 tokens + trích `technical_terms`, ghi nguyên tử `knowledge_items` + `knowledge_chunks` + `embedding_outbox`).
   - **Worker:** `EmbeddingOutboxWorker.processNextBatch()` — Claim lô tối đa 10 chunk (`FOR UPDATE SKIP LOCKED`), TPM-throttled, gọi `POST /internal/v1/ai/embeddings` qua `HttpEmbeddingClient`, kiểm tra đủ 5 điều kiện bảo vệ trước khi ghi vector 1536d.
   - **Credential Port:** `EmbeddingCredentialProvider` — Đang dùng fallback đọc `CF_PLATFORM_EMBEDDING_CREDENTIAL`; domain `credential` chỉ cần đăng ký bean implement interface này để thay thế tự động.

3. **Hybrid Retrieval (`com.contextflow.retrieval`)**
   - **Service:** `HybridKnowledgeRetrievalService` (implements `KnowledgeRetrievalPort`) — Tự động được `ContextCompilerServiceImpl` inject.
   - Chạy song song 3 nhánh cô lập theo `project_id` + `index_generation` `ACTIVE` + item còn sống: `VECTOR_SEARCH` (`SET LOCAL hnsw.iterative_scan = relaxed_order`), `KEYWORD_SEARCH` (`public.cf_vi`), `EXACT_LOOKUP` (`technical_terms` GIN). Tự suy giảm duyên dáng (`RetrievalStatus.PARTIAL` + `degradedComponents`) nếu `/embeddings` lỗi.

---

## 3. Điểm cần nối tiếp & Việc còn mở (để tránh hiểu nhầm / viết trùng)

- **Chờ nối vào luồng Chat E2E (Core Lead):**
  1. Chat Orchestrator gọi `ContextCompilerService.compile(...)` trước khi gửi `PromptEnvelope` sang `ai-service`.
  2. Sau khi commit Turn tuyến `MAIN`, gọi `KnowledgeIngestionService.ingestCommittedMainTurn(...)`.
  3. Gắn scheduler (`@Scheduled`) kích hoạt `EmbeddingOutboxWorker.processNextBatch()` và cấp `EmbeddingCredentialProvider` (hoặc cấu hình `CF_PLATFORM_EMBEDDING_CREDENTIAL`).
- **Chờ domain `sot`:** Implement bean `SourceOfTruthPort` để thay thế fallback `SOT_NOT_CONFIGURED`.
- **Các hạng mục hardening P2 đang lên kế hoạch fix riêng (chưa merge):**
  - `context/`: Bổ sung `t.main_stage_id` + `t.sub_branch_id` trong truy vấn Active Window của Sub-Branch; chặn `stageStatus`/`conversationStatus == DELETING`; tách DB transaction khỏi HTTP call retrieval; cộng XML overhead vào `LocalTokenEstimator`.
  - `knowledge/`: Cắt overlap chặt tối đa 80 tokens; hỗ trợ re-ingest khi tăng `sourceRevision`; conditional `UPDATE` nguyên tử cho 5 vector-write guards; thêm scheduler mặc định cho Outbox Worker.
  - `retrieval/`: Báo degraded khi `EXACT_LOOKUP` lỗi; truyền `IntentContextDto` đã phân loại ngược về `PromptEnvelope` và `SourceOfTruthRequest`.

---

## 4. Lệnh kiểm chứng nhanh

```bash
# Python ai-service
cd ai-service && uv run ruff check . && uv run mypy app tests && uv run pytest

# Java core-backend (cần Docker cho PostgreSQL 16 + pgvector Testcontainers)
cd core-backend && ./mvnw.cmd -B verify

# Kiểm tra hợp đồng Core <-> AI
npm run contracts:check
```
