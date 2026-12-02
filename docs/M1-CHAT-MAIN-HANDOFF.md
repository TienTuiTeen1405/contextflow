# Mốc 1 — Tài liệu Handoff Backend Chat Main E2E (`com.contextflow.ai`)

> **Phạm vi hoàn thành:** Phần 1 (Core Chat Orchestrator, Idempotency & SSE) và Phần 2 (Usage Tracking & Basic Audit — `USR-13`, `CF-DEC-043`, `CF-DEC-044`, `CF-DEC-045`). Phần 3 (`Web UI Mốc 1` trong `web/`) là hạng mục kế tiếp, sử dụng trực tiếp OpenAPI & TypeScript types đã đồng bộ tại `contracts/public.openapi.yaml` và `web/src/lib/api/generated/public.ts`.

---

## 1. Luồng xử lý Chat Main E2E (Backend Architecture)

1. **Idempotency (`com.contextflow.common.idempotency`):**
   - `CanonicalJsonHasher` + `OperationReceiptService` chuẩn hóa JSON theo khóa ổn định (SHA-256 32 byte) và lưu biên lai `operation_receipts` (`TTL 24h`) theo `(user_id, scope, idempotency_key)`.
   - Gửi lại cùng khóa + cùng payload → trả lại response `202 Accepted` đã lưu (không tạo request/dispatch mới).
   - Gửi lại cùng khóa + khác payload → `409 IDEMPOTENCY_KEY_REUSED`.
   - Mọi lỗi precheck `4xx` không lưu receipt để user sửa lỗi và retry an toàn với cùng `Idempotency-Key`.

2. **Precheck đồng bộ & Nhận yêu cầu (`POST /api/v1/ai/chat-requests`):**
   - Kiểm tra quyền sở hữu Project, trạng thái `Project != DELETING`, `Conversation / MainStage / SubBranch = ACTIVE`.
   - Kiểm tra User Credential `ACTIVE` qua `CredentialDispatchService` (không fallback sang Platform Key) + `effectivePrivacyTierPlanned` & `privacy_disclosure_acknowledgements` theo `CF-DEC-044` (cảnh báo cả trường hợp Mixed-Tier: User `PAID` + Platform `FREE`/`UNKNOWN`).
   - Kiểm tra hạn mức tháng `ADM-07` (`usage_quota_limits` + `user_usage_counters`).
   - Validate Quote Dual-Anchor (`SHA-256` + `locator` + `sourceRevision`), `@Main` và trần Tầng 2 `30% SoftCap` (`EXPLICIT_REFERENCE_BUDGET_EXCEEDED`), và giới hạn chuỗi native (`STAGE_CONTEXT_LIMIT` / `BRANCH_CONTEXT_LIMIT`).
   - Bảo đảm Continuity Epoch hợp lệ dựa trên `task_model_registry` + `contextflow.ai.provider-mode` (`ContinuityEpochBootstrapImpl` & `ContinuityEpochService`).
   - Chiếm slot duy nhất qua unique partial index `one_open_chat_per_main` / `one_open_chat_per_branch` (`409 CHAT_REQUEST_IN_PROGRESS`), ghi `ai_requests` (`ACCEPTED`) + sự kiện đầu tiên `request.accepted` (`event_id = 1`), và phát `ChatRequestAcceptedEvent`.

3. **Background Chat Worker & Atomic Turn Commit (`ChatBackgroundWorker`, `ChatWorkerScheduler`, `ChatWorkerRepository`):**
   - Claim `ACCEPTED` bằng `FOR UPDATE SKIP LOCKED` kèm `worker_token` & lease `90s` (gia hạn mỗi `20s`; request quá hạn được sweeper thu hồi sang `FAILED / WORKER_LEASE_EXPIRED`).
   - Gắn tạm `(UserIdentity)` + `MDC(correlationId)` và `EmbeddingUsageContext`, gọi `ContextCompilerService.compile(...)` (lọc bỏ placeholder `SOT_NOT_CONFIGURED`; chỉ phát `retrieval.degraded` trước `assistant.started` khi có suy giảm thực sự như `VECTOR_SEARCH` / `KEYWORD_SEARCH`).
   - Giải mã User Key trong bộ nhớ ngay trước khi gọi `HttpAiStreamClient` (`/internal/v1/ai/streams`, `connect=10s`, `read=45s`, `max_retries=0`), gộp delta qua `DeltaCoalescer` (mỗi `200` Unicode chars hoặc `200ms`) thành `ai_request_events` và fan-out tới `SseEventBroadcaster`.
   - Commit nguyên tử `turns` (viết lại `quoteRefId` sang UUID của `turn_quote_references`) + `turn_quote_references` + `turn_main_references` + `continuity_turn_entries` + `assistant.completed`. Chặn commit muộn khi request đã `CANCELLED`, Project `DELETING`, Epoch `INVALIDATED`, hoặc Credential `REMOVED`/`REVOKED`; giữ commit hợp lệ khi Credential `ROTATED` nhưng còn sibling `ACTIVE` (`CF-DEC-045`).
   - Sau commit tuyến `MAIN`, gọi `KnowledgeIngestionService.ingestCommittedMainTurn(...)` an toàn (lỗi auto-KB chỉ ghi log, không rollback Turn đã commit).
   - Chuẩn hóa 7 nhóm lỗi `ProviderErrorCategory` + `dispatchUncertain` thành `request.failed` an toàn qua `ChatErrorMapper` (`CF-DEC-042`), tuyệt đối không lộ `thought`, `native_output_steps`, API key, hoặc raw error.

4. **Public SSE & Cancel (`GET /api/v1/ai/requests/{requestId}/events`, `GET /requests/{requestId}`, `POST /requests/{requestId}/cancel`):**
   - Subscribe `SseEventBroadcaster` **trước** khi đọc backlog DB và khử trùng theo `lastSentEventId` để nối backlog → live không sót, không lặp.
   - Ưu tiên header `Last-Event-ID` > query `?cursor=`; trả `400 INVALID_SSE_CURSOR` (âm, không phải số, hoặc `> lastEventId`) và `410 SSE_CURSOR_EXPIRED` sau 24h kể từ `finished_at`.
   - Heartbeat `: keep-alive` mặc định `15s` (`contextflow.ai.sse.heartbeat-seconds`), ngắt kết nối client không hủy Worker.
   - Hủy idempotent qua `POST .../cancel` (ngắt stream upstream tới FastAPI qua `ActiveStreamCancelRegistry` + phát `request.cancelled`; đồng bộ khi User xóa/thu hồi Credential qua `ChatCredentialRemovalServiceImpl`).

5. **Usage Tracking & Audit (`com.contextflow.ai.usage` + `GET /api/v1/me/usage-summary`):**
   - Ghi `ai_usage_records` theo `provider_call_id` (Chat stream, `QUERY_EMBEDDING`, `KB_CHUNK_EMBEDDING`, và `DISPATCH_UNCERTAIN`), bỏ qua khi chưa dispatch (`dispatched = false`), bảo toàn dữ liệu khi xóa Conversation/Main Stage.
   - Cập nhật `user_usage_counters` theo tháng UTC `YYYY-MM` không đếm trùng request khi chuyển `IN_PROGRESS` → terminal.
   - Ghi `ai_execution_audits` chỉ với metadata + `selected_source_ids` (không lưu raw prompt hay secret).
   - Mở `GET /api/v1/me/usage-summary` (hỗ trợ `?periodYm=YYYY-MM`) trả tổng hợp tài khoản, hạn mức `ADM-07`, phân rã `byProject` / `byTaskType` và `recentRecords` (tách bạch token thực tế + `usageStatus` với `estimatedInputTokens` từ audit).

---

## 2. Cấu hình & Biến môi trường

```yaml
contextflow:
  ai:
    base-url: ${CF_AI_BASE_URL:http://127.0.0.1:8000}
    provider-mode: ${CF_PROVIDER_MODE:MOCK}
    sse:
      heartbeat-seconds: 15
    worker:
      scheduling-enabled: ${CF_AI_WORKER_SCHEDULING_ENABLED:true}
      poll-delay-ms: ${CF_AI_WORKER_POLL_DELAY_MS:250}
      lease-seconds: ${CF_AI_WORKER_LEASE_SECONDS:90}
      lease-renew-seconds: ${CF_AI_WORKER_LEASE_RENEW_SECONDS:20}
      delta-max-chars: ${CF_AI_DELTA_MAX_CHARS:200}
      delta-max-delay-ms: ${CF_AI_DELTA_MAX_DELAY_MS:200}
      worker-threads: ${CF_AI_WORKER_THREADS:4}
```

Yêu cầu biến môi trường bắt buộc khi chạy Core Backend: `CF_CREDENTIAL_KEK_V1`, `CF_INTERNAL_SERVICE_TOKEN` (khớp `ai-service`), và `CF_PLATFORM_EMBEDDING_CREDENTIAL` (hoặc bản ghi `PLATFORM` `ACTIVE` trong DB).

---

## 3. Lưu ý cho Web UI Mốc 1 (`web/`)

- Dùng generated types từ `web/src/lib/api/generated/public.ts` (`createChatRequest`, `readChatEvents`, `getChatRequestStatus`, `cancelChatRequest`, `getUsageSummary`).
- Mọi lời gọi `POST /api/v1/ai/chat-requests` phải gửi header `Idempotency-Key` duy nhất cho mỗi lượt gửi (tái sử dụng nếu retry cùng nội dung do lỗi mạng, tạo khóa mới khi đổi nội dung).
- Đọc SSE bằng `fetch` streaming (`Authorization` / proxy cookie + header `Last-Event-ID` khi reconnect). Khi gặp `410 SSE_CURSOR_EXPIRED`, đồng bộ qua `GET /api/v1/ai/requests/{requestId}` và `GET .../turns` (không `POST /chat-requests` lại).
- Nếu nhận `422 DISCLOSURE_REQUIRED`, hiển thị Modal Privacy Disclosure (kể cả cảnh báo Mixed-Tier khi User `PAID` nhưng Platform `FREE`/`UNKNOWN`), gọi `POST /api/v1/me/privacy-acknowledgements` rồi mới cho phép gửi lại.
- Màn Usage Summary tách rõ badge `AVAILABLE` / `PARTIAL` / `UNAVAILABLE` cho token thực tế của provider và cột `estimatedInputTokens` (chỉ là ước lượng preflight từ `ai_execution_audits`).
