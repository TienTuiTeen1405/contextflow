# ContextFlow V6 — Thiết kế kỹ thuật A-11 (Complete Specification)

**Phiên bản:** 2.0 (A-11 Design Complete — Ready for Mốc 1 Implementation)  
**Ngày cập nhật:** 25/11/2026  
**Trạng thái thiết kế A-11:** Hoàn thiện đặc tả kỹ thuật cho toàn bộ các gói `CF-OPEN-030A/B/D/E/F/G` và `CF-OPEN-031A–031E` (`CF-OPEN-030C` đã `RESOLVED` bởi `CF-DEC-048`).  
**Trạng thái các cổng độc lập:**

- `CF-DEC-038 PoC Gate`: `PENDING` (đã xác minh thực nghiệm `google-genai 3.6.1`, `gemini-embedding-2` 1.536 chiều, replay `thought_signature`, structured output và stream cancel; chờ hoàn tất 1 lượt streaming sạch nhận `interaction.completed` + `usage` trên `gemini-3.8-flash` ở giờ thấp điểm và phép thử xoay khóa trước khi pin cứng version SDK/API).
- `CF-OPEN-033` (BYOK Terms & Public-Release Compliance Review): `OPEN` — cổng bắt buộc trước public release, không chặn phát triển nội bộ/Mốc 1.

**Căn cứ đồng bộ:** `CF-SRS-V6 Rev 1.2` (`ALIGNED`) và `Master Decision Notes V4.1.1` (`CF-DEC-000–051`, `CONFIRMED`).

------------------------------------------------------------------------

## 1. Kiến trúc triển khai và ranh giới thành phần

Thiết kế A-11 chốt dứt điểm vị trí triển khai vật lý cho các thành phần để mở từ `CF-DEC-038` Mục 11 mà vẫn bảo toàn tuyệt đối nguyên tắc Core Backend độc quyền truy cập PostgreSQL (`CF-DEC-042`).

| Thành phần | Công nghệ / Vị trí vật lý | Trách nhiệm cốt lõi |
|---|---|---|
| **Web Workspace & Admin Portal** | Next.js 15, React 19, TypeScript, Tailwind CSS, TanStack Query | Gửi request idempotent, nhận SSE qua `fetch` streaming (`Authorization: Bearer` + `Last-Event-ID`), hiển thị `effective_privacy_tier`, `retrieval.degraded`, `rollover_suggested` / `BRANCH_CONTEXT_LIMIT`, biên tập `user_content_blocks` (`TEXT`/`QUOTE_REF`). |
| **Core Backend** | Java Spring Boot 3, Spring Security | **Thành phần duy nhất truy cập PostgreSQL.** Sở hữu Identity/Auth, Project/Conversation/Branch Lifecycle, `Credential Manager` (envelope encryption), `Intent Resolver`, `Retrieval Orchestrator` (SQL pgvector/FTS/Exact + RRF + Final Ranker + Relevance Gate + Evidence Sufficiency), **`Context Compiler`** (chọn lịch sử, Main Lineage, ngân sách token, khử trùng lặp, lắp ráp Prompt Envelope logic), `Continuity Store`, `Outbox/Background Worker`, `Usage/Audit Writer` và `ADM-07 UsageCounter`. |
| **AI Service** | Python FastAPI, `google-genai` (ứng viên pin sau PoC: `3.6.1`) | **Stateless theo request, không truy cập PostgreSQL, không chạy retry loop nghiệp vụ.** Sở hữu **`Prompt Builder`** (đóng khung XML & ánh xạ kênh API A–E) và **`Provider Adapter`** (Client Factory theo request, tắt retry ngầm SDK `max_retries=0`, gọi Interactions API / Embeddings API / Verify Key, tích lũy native `steps` gồm `thought_signature`, chuẩn hóa internal events). Chỉ nhận 2 ID truy vết (`correlation_id`, `provider_call_id`) và API Key tạm qua header `X-Provider-Credential`. |
| **PostgreSQL 16** | PostgreSQL 16 + `pgvector >= 0.8` + `unaccent` | Lưu toàn bộ dữ liệu nghiệp vụ, `turns`, `turn_quote_references`, `continuity_epochs`, `continuity_turn_entries`, `ai_requests`, `ai_request_events`, `knowledge_items`, `knowledge_chunks` (`vector(1536)` + `tsvector` GIN), `index_generations`, `embedding_outbox`, `source_of_truth`, `tombstones`, `credentials`, `ai_usage_records`, `ai_execution_audits`, `user_usage_counters`. |
| **Redis 7 (Tùy chọn)** | Redis 7 | Chỉ dùng cho dữ liệu tạm hoặc rate-limit counter phân tán nếu mở rộng đa instance; **không** thay thế PostgreSQL Transactional Outbox (`CF-DEC-021`). |

------------------------------------------------------------------------

## 2. Luồng Request Chat, Precheck đồng bộ, Worker & SSE (`CF-DEC-050`, `030E`)

```mermaid
sequenceDiagram
    participant W as Web (Next.js)
    participant C as Core Backend (Spring Boot)
    participant D as PostgreSQL 16
    participant F as AI Service (FastAPI)
    participant G as Gemini API

    W->>C: POST /api/v1/ai/chat-requests (Idempotency-Key)
    C->>D: Đọc quyền, Credential ACTIVE, Disclosure, Quote/Reference nguồn
    C->>C: Xác thực SHA-256 Quote & pre-flight trần tham chiếu (không gọi Gemini)
    alt Đầu vào / quyền / trần tham chiếu không hợp lệ
        C-->>W: HTTP 4xx (không tiêu thụ Idempotency-Key)
    else Hợp lệ & tuyến đang trống slot
        C->>D: Tx ngắn: giữ slot tuyến + ghi ai_requests(ACCEPTED) + event request.accepted
        C-->>W: 202 Accepted (requestId, eventsUrl, statusUrl, cancelUrl)
        par Worker Core thực thi độc lập với GET SSE
            C->>D: Claim ACCEPTED -> IN_PROGRESS (FOR UPDATE SKIP LOCKED + lease)
            C->>F: POST /internal/v1/ai/embeddings (QUERY_EMBEDDING, Platform Key)
            F->>G: Gemini Embeddings API (1536d)
            G-->>F: Vector(1536)
            F-->>C: Vector + usage telemetry
            C->>D: Tx đọc ngắn: pgvector (relaxed_order) + FTS + Exact + SoT + Epoch
            C->>C: Context Compiler biên dịch Prompt Envelope (A–E + Continuity)
            C->>F: POST /internal/v1/ai/streams (User Key qua X-Provider-Credential)
            F->>G: Interactions API (store=false, stream=true, max_retries=0)
            F-->>C: provider.dispatched (Core ghi Usage Record idempotent)
            loop Streaming
                G-->>F: step.start / step.delta / step.stop
                F-->>C: assistant.delta (chỉ text hiển thị)
                C->>D: Coalesce delta (200ms hoặc 200 ký tự) -> INSERT ai_request_events
            end
            G-->>F: interaction.completed (steps + usage)
            F-->>C: provider.completed (assistant_text, native_output_steps, usage)
            C->>D: Tx ngắn: kiểm tra epoch/worker/state -> commit Turn + Continuity + assistant.completed + nhả slot
        and Web đăng ký nhận SSE
            W->>C: GET /api/v1/ai/requests/{id}/events (Last-Event-ID)
            C-->>W: Backlog đã commit + live events theo event_id tăng dần
        end
    end
```

### 2.1. Precheck đồng bộ tại `POST /api/v1/ai/chat-requests`

1. **Xác thực & chuẩn hóa fingerprint:** Kiểm tra JWT, quyền sở hữu Project/Conversation/tuyến; từ chối Project `DELETING`/`DELETED`, Stage/Branch đang khóa. Tạo `payload_hash` (SHA-256 32 bytes) từ payload đã canonicalize (tuyến đích, mảng `user_content_blocks` theo thứ tự, danh sách `@Main`/Quote kèm phiên bản).
2. **Idempotency Replay:** Nếu `(user_id, idempotency_key)` đã tồn tại và User vẫn còn quyền đọc tài nguyên:
   - Trùng `payload_hash` → trả ngay `202` (hoặc trạng thái hiện hành) trỏ về `requestId` cũ, không dispatch mới.
   - Khác `payload_hash` → trả `409 IDEMPOTENCY_KEY_REUSED`.
3. **Kiểm tra tiền điều kiện nghiệp vụ (trả `4xx` trước khi cấp slot/key):**
   - Phân giải `User Credential` phải ở trạng thái `ACTIVE`; phân giải `Platform Credential` dự kiến cho `QUERY_EMBEDDING`.
   - Tính `effective_privacy_tier` dự kiến (`CF-DEC-044`); nếu `FREE`/`UNKNOWN` mà chưa có acknowledgement đúng `disclosure_version`/`credential_version` → trả `422 DISCLOSURE_REQUIRED`.
   - Xác thực toàn vẹn từng `@Main` và `Quote Block` (`CF-DEC-033/034/050`): kiểm tra cùng `project_id` từ DB, nguồn chưa xóa/tombstone, khớp `locator` + `source_revision` + `content_hash`.
   - Ước lượng bảo thủ kích thước nhóm tham chiếu tường minh (`@Main` + tất cả Quote Blocks); nếu vượt trần Tầng 2 (`030A`) → trả `422 EXPLICIT_REFERENCE_BUDGET_EXCEEDED` kèm token ước lượng từng khối, không cắt ngầm.
4. **Giao dịch chấp nhận ngắn & cơ chế 1-slot/tuyến:**
   - Giữ slot tuyến bằng unique partial index `one_open_chat_per_main` / `one_open_chat_per_branch` (`status IN ('ACCEPTED', 'IN_PROGRESS')`). Các Sub-Branch hoặc Conversation khác vẫn chat song song bình thường.
   - Nếu 2 POST trùng key đua nhau và 1 POST đụng unique index slot trước khi đụng unique index key: giao dịch thua rollback và tra lại `(user_id, idempotency_key)` trong giao dịch mới để trả replay idempotent thay vì báo lỗi bận giả.
   - Chỉ trả `202 Accepted` sau khi commit xong `ai_requests (ACCEPTED)` và `ai_request_events (request.accepted)`.

| Tình huống từ chối trước `202` | HTTP / `error_code` |
|---|---|
| Chưa xác thực / sai quyền sở hữu | `401 UNAUTHENTICATED` / `403 FORBIDDEN` |
| Project đang xóa / tuyến đang khóa | `409 PROJECT_DELETING` / `409 CHAT_SCOPE_LOCKED` |
| Trùng key khác payload / tuyến đang có request chạy | `409 IDEMPOTENCY_KEY_REUSED` / `409 CHAT_REQUEST_IN_PROGRESS` |
| Thiếu hoặc sai User Credential | `422 USER_CREDENTIAL_UNAVAILABLE` |
| Thiếu xác nhận disclosure Free/Unknown | `422 DISCLOSURE_REQUIRED` |
| `@Main`/Quote lỗi toàn vẹn hoặc vượt trần ngân sách | `422 INVALID_EXPLICIT_REFERENCE` / `422 EXPLICIT_REFERENCE_BUDGET_EXCEEDED` |
| Vượt hạn mức tài khoản (`ADM-07`) | `429 APP_USAGE_LIMIT_EXCEEDED` |

### 2.2. Worker bất đồng bộ, Hủy hai tầng & Gộp delta SSE

- **Claim & tách giao dịch:** Worker claim bằng `FOR UPDATE SKIP LOCKED` kèm `worker_token` và `lease_expires_at` (mặc định 90 giây, gia hạn heartbeat mỗi 20 giây), nhả ngay DB transaction trước khi chạy HTTP sang FastAPI.
- **Tách hai tầng ngắt kết nối (`CF-DEC-050` & `CF-DEC-038` Mục 9):**
  - *Tầng Browser ↔ Core SSE:* Ngắt kết nối chỉ đóng subscriber; Worker tiếp tục chạy. Client dùng `fetch` streaming (`Authorization: Bearer`) và gửi `Last-Event-ID` để nối lại trong thời gian lưu sự kiện (TTL đề xuất **24 giờ** sau terminal; hết hạn trả `410 SSE_CURSOR_EXPIRED` để Web đọc lại từ `GET /api/v1/ai/requests/{id}` + Turn đã commit). Duy trì SSE heartbeat comment `: keep-alive` mỗi 15 giây.
  - *Tầng Core ↔ FastAPI:* Chỉ kích hoạt hủy khi User gọi `POST .../cancel`, Project chuyển `DELETING` hoặc User Credential chuyển `REMOVED`. Core cập nhật trạng thái request trước, sau đó đóng kết nối HTTP nội bộ sang FastAPI; FastAPI hủy coroutine cục bộ và đóng upstream stream tới Gemini (best-effort phía Provider).
- **Coalescing delta để bảo vệ PostgreSQL:** Core gộp các `assistant.delta` trong bộ nhớ và flush thành 1 dòng `ai_request_events` theo ngưỡng **200 ms hoặc 200 ký tự Unicode** (tùy điều kiện nào đến trước) và luôn flush hết trước khi ghi sự kiện kết thúc (`assistant.completed` | `request.failed` | `request.cancelled`).
- **Commit nguyên tử cuối cùng:** Khóa hàng `ai_requests` và `continuity_epochs`, xác minh lại `worker_token`, quyền, trạng thái Project/tuyến, epoch chưa `INVALIDATED` và Credential chưa `REMOVED`/`REVOKED` (`ROTATED` hợp lệ vẫn được phép commit theo `CF-DEC-045`). Ghi đồng thời `turns`, `turn_quote_references`, `continuity_turn_entries`, cập nhật `ai_requests` (`COMPLETED`, xóa `queued_input`/`worker_token`/`lease_expires_at`) và ghi `assistant.completed` trong cùng 1 transaction.

------------------------------------------------------------------------

## 3. Ngân sách Token, Phân bổ Đàn hồi & Task Model Registry (`CF-OPEN-030A`)

### 3.1. Hạn mức thực tế AI Studio Free Tier & cấu hình `Task Model Registry`

Ghi nhận từ Google AI Studio Dashboard và `T0_sdk_and_models` (ngày 24/11/2026):

| Model ID chính thức (`T0`) | Context Window (In / Out) | Hạn mức Free Tier (RPM / TPM / RPD) | Ánh xạ cấu hình đề xuất (`ADM-03` Free Tier) |
|---|---:|---|---|
| `gemini-3.8-flash` | 1.048.576 / 65.536 | **5 RPM / 250K TPM / 20 RPD** | Mặc định cho `CHAT_MAIN`, `CHAT_SUB_BRANCH` (User Key), `MAIN_STAGE_CONDENSATION`, `CONVERSATION_CONDENSATION` (Platform Key). |
| `gemini-3.5-flash-lite` | 1.048.576 / 65.536 | **15 RPM / 250K TPM / 500 RPD** | Khuyến nghị ánh xạ qua `ADM-03` cho `CHAPTER_TOPIC_DETECTION`, `CHAPTER_SUMMARY_GENERATION`, `SUB_BRANCH_CHERRY_PICK_CONDENSE`, `SUB_BRANCH_CONDENSE_ALL` (Platform Key) để tách khỏi trần `20 RPD` của `3.8 Flash`; có thể cấu hình làm **explicit fallback** khi dev/demo nếu `3.8 Flash` gặp 503 quá tải (`CF-DEC-037` Mục 5). |
| `gemini-embedding-2` | 8.192 / — | **100 RPM / 30K TPM / 1K RPD** | Cố định cho `KB_CHUNK_EMBEDDING` và `QUERY_EMBEDDING`, vector đầu ra 1.536 chiều (`CF-DEC-019`). |

### 3.2. Chính sách Ngân sách Token khởi điểm (`ADM-03` — hiệu chỉnh lại sau PoC Gate)

Với `5 RPM` và `250K TPM` của `gemini-3.8-flash`, tổng token an toàn trung bình là `<= 50K tokens/request` để chạy tải tối đa liên tiếp mà không chạm `429 TPM`.

- **`max_input_tokens_soft_cap`:** **32.000 tokens** (cấu hình được tại `ADM-03`; nâng lên 64K–128K khi lên Paid Tier).
- **`reserved_output_tokens`:** **4.096 tokens** cho Chat (tối đa **8.192 tokens** cho Condensation/Structured Output, đã tính biên cho `thought` tokens).
- **Phân bổ đầu vào 3 tầng đàn hồi (Elastic Allocation):**
  1. **Tầng 1 — Bất khả xâm phạm (`A` Policy + `B` Current User Request + `C` Intelligence + `E` Instructions + `SoT` hiện hành):** Cấp trước hoàn toàn. Cảnh báo cấu hình Project nếu riêng `A + C + E + SoT` vượt **25% (`8.000 tokens`)**.
  2. **Tầng 2 — Tham chiếu tường minh (`EXPLICIT_REFERENCE`: `@Main` + Quote Blocks):** Trần tối đa **30% tổng Soft Cap (`9.600 tokens`)**. Nếu vượt trần này tại bước precheck `POST` → chặn bằng `422 EXPLICIT_REFERENCE_BUDGET_EXCEEDED`, tuyệt đối không cắt ngầm (`CF-DEC-033/034/048`).
  3. **Tầng 3 — Phần dư đàn hồi (`Remaining = SoftCap - Tier1 - Tier2`):**
     - Tỷ lệ gốc: **55% cho `CONVERSATION_HISTORY`** và **45% cho `PROJECT_KB`**.
     - **Elastic Borrowing:** Nếu một nguồn dùng ít hơn hạn mức, phần token dư tự động nhường ngay cho nguồn còn lại trong Tầng 3.
- **Ước lượng cục bộ vs. Usage thực tế:** Core ước lượng token trước request bằng bộ đếm ký tự/từ hiệu chỉnh cho tiếng Việt + mã nguồn kèm **hệ số an toàn `1.15x`** (không gọi API `countTokens` ở mỗi lượt để tránh đốt RPM). Số ước lượng chỉ dùng điều phối nội bộ/UI trước gửi và tách biệt hoàn toàn với `usage` thực tế từ Provider (`CF-DEC-038/043`).

------------------------------------------------------------------------

## 4. Thuật toán chọn Ngữ cảnh, Main Lineage, Cắt giảm & Epoch (`CF-OPEN-030B`)

### 4.1. Trình tự thu thập 3 bước (không phụ thuộc vòng với `Intent Resolver`)

1. **Bước 1 — Active Window:**
   - *Ở Main Stage:* Lấy tối đa **8 Turn hoàn tất gần nhất** thuộc `ACTIVE` epoch của Main Stage hiện tại.
   - *Ở Sub-Branch:* Lấy **Turn neo** + tối đa **4 Turn liền trước Turn neo** còn thuộc Main cha tại điểm tách + tối đa **8 Turn gần nhất** của chính Sub-Branch đang hoạt động.
2. **Bước 2 — Intent Context (`CF-DEC-028`):** Đưa tối đa 3–4 Turn gần nhất dạng rút gọn nội bộ + văn bản B hiện tại vào `Intent Resolver` (logic thuần Backend, không gọi LLM) để xác định `primary_intent`, `time_scope` (`CURRENT` | `HISTORICAL_OR_COMPARE`), `resolved_entities` và cờ kích hoạt `Exact Lookup`.
3. **Bước 3 — Ancestor Main History (`CF-DEC-031`):**
   - `Main Lineage Resolver` truy ngược `parent_stage_id` trong cùng `conversation_id` để lập danh sách `ancestor_stage_ids` hợp lệ (bao gồm Main đã `LOCKED_READONLY` sau Rollover, loại bỏ chặng đã xóa/tombstone và loại tuyến Macro-Fork song song).
   - **Không tạo chỉ mục lịch sử riêng:** Truy vấn các Turn tổ tiên liên quan bằng cách tái sử dụng trực tiếp bảng `knowledge_chunks` của Project KB với điều kiện lọc cứng `project_id = :pid AND source_stage_id = ANY(:ancestor_stage_ids) AND source_type = 'MAIN_TURN' AND is_active = true` (tự động loại Turn đã tách và Sub-Branch khác chưa gộp), lấy tối đa **5 Turn tổ tiên liên quan nhất**.

### 4.2. Thứ tự khử trùng lặp 4 tầng

Khi cùng `turn_id` xuất hiện ở nhiều khối, giữ biểu diễn ở bậc ưu tiên cao nhất và bỏ bản lặp ở bậc thấp hơn (bảo toàn metadata nguồn):  
`1. EXPLICIT_REFERENCE (@Main / Quote hiện tại)` > `2. Active Continuity Chain` > `3. Ancestor History Turns` > `4. Project KB Chunks (nguồn Turn gốc)`.

- **Hai ngoại lệ bất khả xâm phạm:** (a) Không xóa một Turn thuộc `Active Continuity Chain` chỉ vì trùng một đoạn ngắn với Quote (`CF-DEC-034`); (b) Không loại mục KB độc lập (`CONDENSED_CONTEXT_NOTE`, `PROMOTED_QUOTE`, `SUB_BRANCH_SELECTION`) chỉ vì metadata nguồn trỏ cùng `turn_id`/`stage_id` (`CF-DEC-031`).

### 4.3. Thứ tự cắt giảm xác định & xử lý vượt ngân sách (`CF-DEC-048`)

- **Bất khả xâm phạm (không bao giờ tự cắt):** `A` (Policy), `B` (Current User Request), `C.mandatory_rules`, `E` (Instructions), `D.source_of_truth` (hiện hành liên quan) và `D.explicit_references`.
- **Thứ tự giảm tải khi tổng ước lượng vượt `SoftCap`:**
  1. Cắt bớt `D.project_kb` từ ứng viên điểm Final Ranker thấp nhất lên.
  2. Thay thế các Chapter thuộc `Main tổ tiên` ngoài Active Window bằng **`CHAPTER_SUMMARY`** đã lưu và **đã được User xem/duyệt hoặc tự sửa** (`USR-11`, `CF-DEC-048`); nếu chưa có summary đạt chuẩn thì cắt `D.ancestor_history_turns` từ điểm thấp nhất/cũ nhất lên.
  3. Cắt giảm phần `C.personal_profile`, `C.overridable_rules` (priority thấp trước), `C.active_skills` ít liên quan.
  4. **Trạng thái tới hạn của `Active Continuity Chain`:** Không cắt tùy tiện step ở giữa chuỗi native (`CF-DEC-038/041`).
     - Nếu đang ở **Main Stage**: gắn `rollover_suggested = true` ngay từ khi History chạm ngưỡng cảnh báo (80% hạn mức History hoặc `>= 25 Turn` trên cùng chặng); nếu bản thân chuỗi native đã tràn tổng `SoftCap`, trả lỗi `422 STAGE_CONTEXT_LIMIT` yêu cầu `Rollover` sang Main mới.
     - Nếu đang ở **Sub-Branch**: trả mã `422 BRANCH_CONTEXT_LIMIT` gợi ý mở Sub-Branch mới từ anchor trên Main (có thể chọn lọc/Condense phần cần giữ sang Project KB trước để nhánh mới truy xuất lại qua RAG).
- **Context Condensation tự động/on-demand:** `DEFERRED — Post-V6` (`CF-DEC-048`).

### 4.4. Quy tắc Epoch Invalidation, Re-seed và Purge (`CF-DEC-040/041`)

| Sự kiện | Hành vi với `continuity_epochs` & `continuity_turn_entries` |
|---|---|
| **Retroactive Branching (`USR-09`)** | Trong cùng transaction: tách Turn, xóa mềm KB gốc, đánh dấu epoch Main hiện hành `INVALIDATED`, khởi tạo **2 epoch mới độc lập** (Main còn lại gồm cả các Turn hợp lệ sau điểm tách; Sub-Branch mới gồm các Turn tách + cửa sổ neo). |
| **Xóa 1 Turn trong Sub-Branch (`USR-06`)** | Purge `continuity_turn_entries` của Turn đó, đánh dấu epoch hiện hành `INVALIDATED` và mở epoch mới từ các Turn chuẩn còn lại. |
| **Xóa Sub-Branch / Main Stage / Conversation / Project** | Xóa toàn bộ `continuity_epochs` + `continuity_turn_entries` + technical steps của AI Job cô đọng gắn với nguồn (`CF-DEC-041`). Không lưu vào tombstone. |
| **Đổi Provider / API Mode / Model không tương thích** | Đánh dấu epoch cũ `INVALIDATED`, mở epoch mới. |
| **Xoay Credential hợp lệ (`ROTATED`)** | **Giữ nguyên epoch hiện hành** trên cùng Provider/API/model (trừ khi phép thử `T2B` của PoC Gate chứng minh `thought_signature` gắn cứng với API Key). |
| **Gỡ / thu hồi Credential (`REMOVED` / `REVOKED`)** | Vô hiệu hóa chain phụ thuộc và chặn commit mọi kết quả đến muộn (`CF-DEC-045`). |

- **Cơ chế Bootstrap / Re-seed epoch mới:** Không bao giờ cắt giữa chuỗi rồi nối suffix `native_output_steps` cũ và không giả lập `thought`/`signatures` từ văn bản. Epoch mới được seed bằng tối đa 4–6 Turn chuẩn hợp lệ gần nhất nạp vào khối `knowledge_and_evidence.history` (dạng text có nhãn nguồn); từ lượt gọi thành công đầu tiên trên epoch mới, chain mới bắt đầu tích lũy `native_output_steps` do Provider sinh ra.

------------------------------------------------------------------------

## 5. Quote Persistence, Pre-Chunking Exclusion, Promote & Hybrid Retrieval (`CF-OPEN-031A–031E`)

### 5.1. Quote Persistence & Xác thực Toàn vẹn (`031A`, `031E`)

- **Nội dung Turn có thứ tự:** Cột `turns.user_content_blocks` (JSONB) lưu mảng block có thứ tự `TEXT` và `QUOTE_REF` (ví dụ `TEXT(0) → QUOTE_REF(q1) → TEXT(1) → QUOTE_REF(q2)`).
- **Dual-Anchor Locator & SHA-256:**
  - `locator` JSONB lưu `{"char_start": int, "char_end": int, "prefix_anchor": "<=32 chars", "suffix_anchor": "<=32 chars"}`.
  - `content_hash`: `SHA-256` (32 bytes) tính trên `snapshot_text` sau khi chuẩn hóa newline `\r\n → \n`.
  - Tại bước precheck `POST`, Core đọc nguồn chuẩn từ PostgreSQL, chuẩn hóa newline, trích đúng đoạn theo `char_start..char_end`, đối chiếu khớp `snapshot_text`, `content_hash` và `source_revision`. Nếu lệch bất kỳ 1 block nào → từ chối toàn bộ request (`422 INVALID_EXPLICIT_REFERENCE`).
- **Đóng dấu `exclude_from_auto_kb`:** Ngay khi commit Turn, Core đóng dấu `exclude_from_auto_kb = true` **duy nhất** cho các Quote Block có `source_kind = 'SUB_BRANCH_TURN'` mà nhánh nguồn đang ở trạng thái chưa gộp.

### 5.2. Pre-Chunking KB Exclusion & Luồng Promote Idempotent (`031B`, `031C`)

- **Pre-Chunking Exclusion:** Khi Turn hoàn tất trên Main, `MainTurnKbIngestionService` xây dựng `search_text`/`content` cho `KnowledgeItem` từ: toàn bộ block `TEXT` của User + các `QUOTE_REF` có `exclude_from_auto_kb = false` + toàn bộ `assistant_text`. Các Quote Block có `exclude_from_auto_kb = true` bị bỏ qua hoàn toàn **trước** khi chạy Chunking, tạo `tsvector` FTS và ghi `embedding_outbox`.
- **Promote Quote to Project KB:** Yêu cầu xác nhận riêng + `Idempotency-Key`. Core đọc trực tiếp `snapshot_text` từ `turn_quote_references` (không khôi phục nguồn đã xóa), tạo `knowledge_items` loại `PROMOTED_QUOTE` với ràng buộc `UNIQUE (project_id, promoted_from_quote_ref_id) WHERE is_active = true` để chống trùng lặp. Không đổi trạng thái Merge của Sub-Branch và không ghi SoT.
- **Phân biệt loại tri thức:** `PROMOTED_QUOTE` và `SUB_BRANCH_SELECTION` (Cherry-pick nguyên văn, không gọi AI) tách biệt rõ với `CONDENSED_CONTEXT_NOTE` (sinh bằng AI Condense qua Platform Key và được User duyệt).

### 5.3. Outbox Worker, Bộ điều tiết TPM & Hybrid Retrieval PostgreSQL (`031D`)

- **Thông số Chunking & Batch cho `gemini-embedding-2` (`input_token_limit = 8.192`, `30K TPM`, `1K RPD`):**
  - Chia Chunk theo cấu trúc/ý nghĩa (`CF-DEC-020`): kích thước mục tiêu **500–800 tokens**, giới hạn chia dự phòng tối đa **2.048 tokens**, overlap tối đa **10–15% (~80–120 tokens)** ưu tiên ranh giới câu/đoạn.
  - Spring Boot Background Worker dùng **Token-Bucket Limiter theo TPM** đặt trần an toàn **`20.000–24.000 TPM`** (chừa `6K–10K TPM` cho `QUERY_EMBEDDING` đồng bộ), gom lô nhỏ **8–10 chunks (`3.000–4.000 tokens/batch`)**, concurrency **1–2 luồng**.
  - Phân loại lỗi đầy đủ 7 nhóm (`CF-DEC-042`): `TRANSIENT_RETRYABLE` và `RATE_LIMIT_RETRYABLE` (retry có backoff/jitter, tối đa 5 lần), `HARD_QUOTA_BLOCKED` (RPD 1K/spend cap → tạm dừng chờ reset/Admin), `CONFIGURATION_BLOCKED` (chờ sửa khóa/quyền), `PERMANENT_INPUT_ERROR`, `SOURCE_INVALIDATED`, `UNKNOWN_REQUIRES_REVIEW`.
- **Vector Search (`pgvector >= 0.8` Iterative Scan + Exact Fallback):**
  - Mở transaction `READ ONLY`, đặt `SET LOCAL hnsw.iterative_scan = relaxed_order;` để giải quyết bài toán lọc `project_id` và `is_active = true` trên HNSW dùng chung, sau đó sắp xếp lại theo `distance` (`vector_cosine_ops`) trước khi đưa vào RRF (`k = 60`).
  - Nếu iterative scan trả thiếu ứng viên trên Project nhỏ trong ngân sách thời gian truy vấn, fallback sang exact ranking trên CTE đã lọc theo B-tree `(project_id, index_generation_id, is_active)`.
- **Full-Text Search tiếng Việt (`unaccent + simple` + Trigger `tsvector`):**
  - Tạo cấu hình `public.cf_vi` kết hợp `public.unaccent` và `pg_catalog.simple`.
  - Vì `unaccent()` có volatility `STABLE` (không dùng được trong generated column `IMMUTABLE`), sử dụng cột thường `search_document tsvector` điền bởi `BEFORE INSERT OR UPDATE OF search_text` trigger và lập chỉ mục GIN.
  - Lưu riêng mảng `technical_terms text[]` (lập chỉ mục GIN) phục vụ nhánh `Exact Lookup` tối đa 10 kết quả (`CF-DEC-022/024`).

------------------------------------------------------------------------

## 6. Serialization Prompt A–E, FastAPI Provider Adapter & Hợp đồng Nội bộ (`CF-OPEN-030E`)

### 6.1. Quy tắc bảo vệ bắt buộc từ thực nghiệm `google-genai 3.6.1`

1. **Tắt retry ngầm của SDK:** Client Factory tại FastAPI khởi tạo `genai.Client` với cấu hình **tắt internal retry (`max_retries=0`)** và đặt timeout chặt `httpx.Timeout(connect=10.0, read=45.0, write=15.0, pool=10.0)` để loại bỏ hiện tượng treo 122 giây trên HTTP 503 và giữ toàn quyền retry/`attempt_number` ở Core Backend (`CF-DEC-042/043`).
2. **Xử lý sự kiện `error` giữa stream:** Vòng lặp đọc stream `Interactions API` bắt tường minh `event_type == "error"` (ví dụ `{"code": "service_unavailable"}` phát ra sau khi đã nhận vài `step.delta`). Khi gặp `error`, phát ngay sự kiện nội bộ `provider.failed`, tuyệt đối không phát `provider.completed` và không commit bước dở dang.
3. **Khớp schema thực tế `google-genai 3.6.1`:**
   - Tích lũy đầy đủ `step` theo `index` từ `step.start`, `step.delta` (bảo toàn nguyên vẹn `thought` kèm `thought_signature`) và `step.stop`, ưu tiên mảng `steps` hoàn chỉnh trong `interaction.completed` nếu Provider trả về.
   - Chấp nhận `interaction.id == null` khi `store=False`; luôn định danh bản ghi bằng `provider_call_id` của Core.
   - Đọc trường usage thực tế: `total_input_tokens`, `total_output_tokens`, `total_thought_tokens`, `total_cached_tokens`, `total_tool_use_tokens`, `total_tokens`, `initial_input_tokens`, `input_tokens_by_modality`.

### 6.2. Ánh xạ Prompt A–E & Đóng khung XML chống Prompt Injection (`CF-DEC-036/040`)

- **Kênh `system_instruction` (ổn định theo tiền tố — tuyệt đối không chứa B hoặc D):**
  1. `<platform_policy>` (Khối A).
  2. `<project_rules_mandatory>` (tách từ `intelligence_context.instructions`, sắp xếp tất định theo `priority ASC, id ASC`).
  3. `<project_rules_overridable>` và `<active_skills>` (sắp xếp tất định theo `priority ASC, id ASC`).
  4. `<governance_and_conflict_rules>` (phần quy tắc cố định của Khối E về Source Authority, xử lý xung đột và 3 mức Evidence Sufficiency).
- **Kênh `input` (Native Multi-Turn Steps):**
  - *Các Turn trong `continuity[]` (chỉ thuộc allowlist `CF-DEC-040`):*
    - `role: "user"`: `<historical_user_turn>` chứa các block `TEXT` gốc + `<historical_turn_quotes>` tách biệt (nếu Turn có Quote snapshot).
    - `role: "model"`: phát lại nguyên văn mảng `native_output_steps` (`thought`/`thought_signature`/`model_output`).
  - *Turn hiện tại (`role: "user"` cuối cùng):*
    - `<intelligence_background>` (`project_information` & `personal_profile` tách từ `intelligence_context.background`).
    - `<turn_coordination>` (phần động của Khối E: `intent_context`, `evidence_sufficiency`, `retrieval_status`, danh sách component suy giảm nếu có).
    - `<knowledge_and_evidence>` (Khối D gồm 4 thẻ tách biệt `<source_of_truth>`, `<project_kb>`, `<ancestor_history>`, `<explicit_reference>` — mọi thẻ XML bên trong dữ liệu đều được escape).
    - `<current_user_request>` (Khối B nguyên văn, gắn vị trí tham chiếu `quote_ref_id` không trộn nội dung Quote vào text B).
- **Compatibility mode `GenerateContent`:** Chỉ kích hoạt bằng cấu hình nếu PoC Gate gặp blocker trên `Interactions API`; dựng lịch sử từ Turn chuẩn trên epoch mới, không tái sử dụng raw Interactions steps (`CF-DEC-038`).

### 6.3. Hợp đồng 4 Endpoint Nội bộ `Core Backend ↔ FastAPI`

Mọi request đều đi qua HTTPS nội bộ có xác thực danh tính dịch vụ (`Authorization: Bearer <service_token>` hoặc mTLS). API Key giải mã truyền riêng qua header **`X-Provider-Credential`** (middleware FastAPI redaction khỏi toàn bộ access log, exception và OpenTelemetry trace; không lưu ổ đĩa/cache). Chỉ 2 định danh truy vết đi qua ranh giới: `correlation_id` và `provider_call_id`.

#### Endpoint 1 — Chat Streaming (`POST /internal/v1/ai/streams`)

Request JSON (`application/json`):

```json
{
  "correlation_id": "64254ba2-ba13-4a15-af4b-8e262140d080",
  "provider_call_id": "3643b37c-759a-4528-a0ab-154fee948a68",
  "task_type": "CHAT_MAIN",
  "provider_options": {
    "model": "gemini-3.8-flash",
    "api_interface": "INTERACTIONS",
    "store": false,
    "stream": true,
    "timeout_seconds": 45
  },
  "prompt": {
    "platform_policy": "Chỉ trả lời dựa trên căn cứ được phép và giữ đúng thẩm quyền Source of Truth.",
    "current_user_request": {
      "content_blocks": [
        {"type": "TEXT", "text": "Giải thích "},
        {"type": "QUOTE_REF", "quote_ref_id": "q1"},
        {"type": "TEXT", "text": " bằng một câu."}
      ]
    },
    "intelligence_context": {
      "background": {
        "project_information": "ContextFlow V6 — AI Workspace.",
        "personal_profile": "Trả lời ngắn gọn, kỹ thuật."
      },
      "instructions": {
        "mandatory_rules": [
          {"id": "r-01", "priority": 1, "content": "Luôn tuân thủ kiến trúc PostgreSQL dùng chung."}
        ],
        "overridable_rules": [],
        "active_skills": []
      }
    },
    "knowledge_and_evidence": {
      "history": [],
      "knowledge_base": [],
      "source_of_truth": [],
      "explicit_references": [
        {"kind": "QUOTE", "id": "q1", "source_type": "SUB_BRANCH_TURN", "snapshot_text": "Nội dung trích dẫn minh họa."}
      ]
    },
    "response_instructions": {
      "intent_context": {"primary_intent": "EXPLAIN", "time_scope": "CURRENT"},
      "evidence_sufficiency": "SUFFICIENT",
      "retrieval_status": "COMPLETE",
      "degraded_components": []
    },
    "continuity": [
      {
        "turn_ref": "t-prev-01",
        "user_text_blocks": ["Ghi nhớ cấu trúc V6."],
        "historical_quotes": [],
        "native_output_steps": [
          {"type": "thought", "signature": "..."},
          {"type": "model_output", "text": "Đã ghi nhận."}
        ]
      }
    ]
  }
}
```

Response (`text/event-stream` nội bộ):

| Sự kiện nội bộ | Payload chính | Hành vi tại Core |
|---|---|---|
| `provider.dispatched` | `correlation_id`, `provider_call_id`, `occurred_at`, `provider_request_id` (nullable) | Tạo `ai_usage_records` idempotent theo `provider_call_id`. |
| `assistant.delta` | `correlation_id`, `provider_call_id`, `text` | Gộp theo lô 200ms/200 ký tự rồi ghi `ai_request_events`. |
| `provider.completed` | `correlation_id`, `provider_call_id`, `assistant_text`, `native_output_steps[]`, `finish_reason`, `service_tier`, `usage_status`, `usage{}` | Khóa request/epoch, xác minh điều kiện rồi commit nguyên tử. |
| `provider.failed` | `correlation_id`, `provider_call_id`, `dispatched` (bool), `error_category` (7 nhóm `CF-DEC-042`), `error_code`, `retryable`, `retry_after_seconds`, `usage_status`, `usage{}` | Cập nhật `ai_usage_records` nếu `dispatched=true`, hủy steps dở dang, phát `request.failed`. |

#### Endpoint 2 — Non-streaming & Structured Output (`POST /internal/v1/ai/generate`)

Phục vụ `MAIN_STAGE_CONDENSATION`, `CONVERSATION_CONDENSATION`, `SUB_BRANCH_CHERRY_PICK_CONDENSE`, `SUB_BRANCH_CONDENSE_ALL`, `CHAPTER_TOPIC_DETECTION`, `CHAPTER_SUMMARY_GENERATION` (dùng Platform Credential). Nhận `correlation_id`, `provider_call_id`, `task_type`, `provider_options` (`stream: false`), `prompt` và `response_schema` (JSON Schema tùy chọn). Trả JSON đồng bộ gồm `dispatched`, `occurred_at`, `completed_at`, `model`, `output_text`, `parsed_json`, `native_output_steps`, `usage_status`, `usage`, hoặc đối tượng lỗi chuẩn hóa.

#### Endpoint 3 — Embeddings (`POST /internal/v1/ai/embeddings`)

Phục vụ cả `QUERY_EMBEDDING` (đơn lẻ đồng bộ) và `KB_CHUNK_EMBEDDING` (hỗ trợ mảng `texts[]` tối đa 10 phần tử cho Outbox Worker). Dùng Platform Credential, `model: "gemini-embedding-2"`, `output_dimensionality: 1536`. FastAPI tự ánh xạ `task_type` nội bộ thành tiền tố đầu vào tương thích của Gemini Embedding 2 và kiểm tra đúng 1.536 số hữu hạn trước khi trả về Core.

#### Endpoint 4 — Xác thực Credential (`POST /internal/v1/ai/credentials/verify`)

Phục vụ luồng thêm/thay thế `User Credential` (`USR-15`) và `Platform Credential` (`ADM-02`) ngay từ Mốc 1. Nhận `correlation_id`, `provider_call_id` và API Key qua header `X-Provider-Credential`. FastAPI thực hiện lệnh kiểm tra nhẹ (`client.models.get(model="models/gemini-3.8-flash")` hoặc `models.list` giới hạn trang nhỏ — **không đốt quota RPD sinh văn bản**), trả về `{"valid": true|false, "checked_at": "...", "error_code": null|"INVALID_API_KEY"|"PERMISSION_DENIED"}`.

------------------------------------------------------------------------

## 7. Implicit Prefix Caching, Security, Usage & Execution Audit (`CF-OPEN-030F`, `030G`)

### 7.1. Prompt Caching & Tối ưu vận hành (`030F`)

- **Implicit Prefix Caching Ready:** Giữ tiền tố ổn định tuyệt đối trong `system_instruction` (sắp xếp tất định `priority ASC, id ASC`, không chèn `timestamp` hoặc `UUID` ngẫu nhiên) và đặt toàn bộ khối biến đổi theo lượt ở cuối `input`.
- **Hoãn Explicit Context Caching (`DEFERRED — Post-V6`):** Không triển khai tạo/gia hạn/xóa explicit cache resource trên Free Tier để tránh rủi ro đồng bộ vòng đời dữ liệu. Ghi nhận `total_cached_tokens` thực tế từ Provider vào `ai_usage_records.usage` để đánh giá khi lên Paid Tier.

### 7.2. Dispatch Acknowledgement, Execution Audit & Tách `ADM-07` (`030G`)

- **Xác nhận Dispatch (`NOT_DISPATCHED` vs. `DISPATCHED` vs. `DISPATCH_UNCERTAIN`):**
  - Lỗi xảy ra tại FastAPI trước lúc gọi HTTP tới Google (ví dụ validate DTO lỗi) trả `dispatched: false` → Core không tạo `ai_usage_records`.
  - Ngay khi FastAPI gửi request tới Google, phát `provider.dispatched` → Core tạo `ai_usage_records` với `execution_status = 'IN_PROGRESS'`, `usage_status = 'UNAVAILABLE'`.
  - Nếu kênh nội bộ Core ↔ FastAPI đứt trước khi nhận `provider.dispatched` hay kết quả terminal → Core ghi nhận trạng thái `DISPATCH_UNCERTAIN` (`usage_status = 'UNAVAILABLE'`) để không suy đoán rằng Provider chưa tiêu thụ tài nguyên (`CF-DEC-043` Mục 7).
- **Metadata-First Execution Audit (`ai_execution_audits`):**
  - Chỉ lưu metadata truy nguyên và **danh sách ID nguồn đã chọn** (`sot_decision_ids`, `kb_chunk_ids`, `ancestor_turn_ids`, `explicit_ref_ids`), `estimated_input_tokens`, `pruning_applied`, `effective_privacy_tier`, `retrieval_status`, `evidence_sufficiency`, `latency_ms`, `normalized_error_code`.
  - **Cấm lưu mặc định** raw Prompt, Response, `thought`, `native_output_steps` hay bất kỳ Credential secret nào trong bảng audit và log ứng dụng. Chế độ chụp debug raw envelope chỉ cho phép bật thủ công ở môi trường local qua `CF_DEBUG_CAPTURE_PROMPT=true` (mặc định `false`, vẫn redaction 100% bí mật).
- **Vòng đời & Tách bộ đếm `ADM-07`:**
  - Xóa Main Stage/Conversation **không** cascade delete `ai_usage_records` và `ai_execution_audits` (chỉ giữ tham chiếu mềm).
  - Xóa Project (`CF-DEC-017`) dọn vật lý toàn bộ `ai_usage_records` và `ai_execution_audits` theo `contextflow_project_id`.
  - Bộ đếm hạn mức cấp tài khoản (`user_usage_counters` cho `ADM-07`) nằm tách độc lập ở cấp `user_id` + chu kỳ ngày/tháng, không bị xóa hoặc reset khi User xóa Project.

------------------------------------------------------------------------

## 8. Migration PostgreSQL 16 Đầy đủ (Mốc 1 & Mở rộng A-11) (`CF-OPEN-030D`, `031A/D`)

Schema dưới đây chuẩn PostgreSQL 16 (`pgvector >= 0.8`, `unaccent`), chia làm 2 phần rõ ràng: **V001 (Mốc 1 — Chat Main, Credentials, Usage & Audit)** và **V002 (Mốc 2–3 — Project KB, pgvector HNSW, FTS Trigger `public.cf_vi`, Outbox & SoT)**.

### 8.1. `V001__chat_main_core.sql` (Triển khai ngay cho Mốc 1)

```sql
CREATE SCHEMA IF NOT EXISTS contextflow;
SET LOCAL search_path TO contextflow, public;

-- 1. Credentials (Core-owned Envelope Encryption — CF-DEC-045)
CREATE TABLE ai_credentials (
    id uuid PRIMARY KEY,
    owner_scope text NOT NULL CHECK (owner_scope IN ('PLATFORM', 'USER')),
    owner_user_id uuid,
    credential_version bigint NOT NULL CHECK (credential_version > 0),
    status text NOT NULL CHECK (status IN ('ACTIVE', 'ROTATED', 'REMOVED', 'REVOKED', 'BLOCKED')),
    masked_label text NOT NULL,
    encrypted_secret bytea NOT NULL,
    wrapped_dek bytea NOT NULL,
    kek_version text NOT NULL,
    declared_tier text NOT NULL CHECK (declared_tier IN ('FREE', 'PAID', 'UNKNOWN')),
    google_cloud_project_ref text,
    disclosure_version text,
    disclosure_acknowledged_at timestamptz,
    verified_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CHECK ((owner_scope = 'USER') = (owner_user_id IS NOT NULL))
);

CREATE UNIQUE INDEX one_active_platform_credential
    ON ai_credentials (owner_scope)
    WHERE owner_scope = 'PLATFORM' AND status = 'ACTIVE';

CREATE UNIQUE INDEX one_active_user_credential
    ON ai_credentials (owner_user_id)
    WHERE owner_scope = 'USER' AND status = 'ACTIVE';

-- 2. Project & Conversation Hierarchy
CREATE TABLE projects (
    id uuid PRIMARY KEY,
    owner_user_id uuid NOT NULL,
    name text NOT NULL CHECK (length(btrim(name)) > 0),
    description text,
    project_intelligence_enabled boolean NOT NULL DEFAULT true,
    status text NOT NULL CHECK (status IN ('ACTIVE', 'ARCHIVED', 'DELETING', 'DELETED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE conversations (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    title text NOT NULL,
    status text NOT NULL CHECK (status IN ('ACTIVE', 'ARCHIVED', 'LOCKED_READONLY', 'DELETING')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (project_id, id)
);

CREATE TABLE main_stages (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    parent_stage_id uuid,
    title text NOT NULL,
    status text NOT NULL CHECK (status IN ('ACTIVE', 'LOCKED_READONLY', 'DELETION_PREPARING', 'DELETING')),
    previous_status text CHECK (previous_status IS NULL OR previous_status IN ('ACTIVE', 'LOCKED_READONLY')),
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (project_id, conversation_id, id),
    FOREIGN KEY (project_id, conversation_id)
        REFERENCES conversations(project_id, id) ON DELETE CASCADE,
    FOREIGN KEY (project_id, conversation_id, parent_stage_id)
        REFERENCES main_stages(project_id, conversation_id, id)
        DEFERRABLE INITIALLY DEFERRED,
    CHECK (parent_stage_id IS DISTINCT FROM id)
);

CREATE TABLE sub_branches (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    main_stage_id uuid NOT NULL,
    anchor_turn_id uuid NOT NULL,
    title text NOT NULL,
    status text NOT NULL CHECK (status IN ('ACTIVE', 'ARCHIVED', 'LOCKED_READONLY', 'DELETING')),
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (project_id, conversation_id, main_stage_id, id),
    FOREIGN KEY (project_id, conversation_id, main_stage_id)
        REFERENCES main_stages(project_id, conversation_id, id) ON DELETE CASCADE
);

-- 3. Continuity Epochs (CF-DEC-040 / CF-DEC-041)
CREATE TABLE continuity_epochs (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    main_stage_id uuid NOT NULL,
    sub_branch_id uuid,
    epoch_no bigint NOT NULL CHECK (epoch_no > 0),
    status text NOT NULL CHECK (status IN ('ACTIVE', 'INVALIDATED')),
    invalidation_reason text,
    provider text NOT NULL,
    api_interface text NOT NULL,
    model text NOT NULL,
    compatibility_key bytea NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (project_id, conversation_id, id),
    UNIQUE (project_id, conversation_id, main_stage_id, id),
    UNIQUE NULLS NOT DISTINCT (main_stage_id, sub_branch_id, epoch_no),
    FOREIGN KEY (project_id, conversation_id, main_stage_id)
        REFERENCES main_stages(project_id, conversation_id, id) ON DELETE CASCADE,
    FOREIGN KEY (project_id, conversation_id, main_stage_id, sub_branch_id)
        REFERENCES sub_branches(project_id, conversation_id, main_stage_id, id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX one_active_epoch_per_main
    ON continuity_epochs (main_stage_id)
    WHERE sub_branch_id IS NULL AND status = 'ACTIVE';

CREATE UNIQUE INDEX one_active_epoch_per_branch
    ON continuity_epochs (sub_branch_id)
    WHERE sub_branch_id IS NOT NULL AND status = 'ACTIVE';

-- 4. Chat Requests & SSE Event Store (CF-DEC-050)
CREATE TABLE ai_requests (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    main_stage_id uuid NOT NULL,
    sub_branch_id uuid,
    epoch_id uuid,
    idempotency_key text NOT NULL CHECK (length(idempotency_key) BETWEEN 1 AND 255),
    payload_hash bytea NOT NULL CHECK (octet_length(payload_hash) = 32),
    correlation_id uuid NOT NULL UNIQUE,
    status text NOT NULL CHECK (status IN ('ACCEPTED', 'IN_PROGRESS', 'COMPLETED', 'FAILED', 'CANCELLED')),
    queued_input jsonb CHECK (queued_input IS NULL OR jsonb_typeof(queued_input) = 'object'),
    worker_token uuid,
    lease_expires_at timestamptz,
    last_event_id bigint NOT NULL DEFAULT 0 CHECK (last_event_id >= 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    finished_at timestamptz,
    error_code text,
    UNIQUE (user_id, idempotency_key),
    UNIQUE (project_id, conversation_id, main_stage_id, id),
    FOREIGN KEY (project_id, conversation_id, main_stage_id)
        REFERENCES main_stages(project_id, conversation_id, id) ON DELETE CASCADE,
    FOREIGN KEY (project_id, conversation_id, main_stage_id, sub_branch_id)
        REFERENCES sub_branches(project_id, conversation_id, main_stage_id, id) ON DELETE CASCADE,
    FOREIGN KEY (project_id, conversation_id, main_stage_id, epoch_id)
        REFERENCES continuity_epochs(project_id, conversation_id, main_stage_id, id)
        ON DELETE SET NULL (epoch_id)
        DEFERRABLE INITIALLY DEFERRED,
    CHECK (status NOT IN ('ACCEPTED', 'IN_PROGRESS') OR epoch_id IS NOT NULL),
    CHECK ((status = 'IN_PROGRESS') = (worker_token IS NOT NULL)),
    CHECK ((worker_token IS NULL) = (lease_expires_at IS NULL)),
    CHECK ((status IN ('ACCEPTED', 'IN_PROGRESS')) = (finished_at IS NULL)),
    CHECK ((status IN ('ACCEPTED', 'IN_PROGRESS')) = (queued_input IS NOT NULL))
);

CREATE UNIQUE INDEX one_open_chat_per_main
    ON ai_requests (main_stage_id)
    WHERE sub_branch_id IS NULL AND status IN ('ACCEPTED', 'IN_PROGRESS');

CREATE UNIQUE INDEX one_open_chat_per_branch
    ON ai_requests (sub_branch_id)
    WHERE sub_branch_id IS NOT NULL AND status IN ('ACCEPTED', 'IN_PROGRESS');

CREATE INDEX ai_requests_pending ON ai_requests (created_at, id) WHERE status = 'ACCEPTED';
CREATE INDEX ai_requests_active_lease ON ai_requests (lease_expires_at) WHERE status = 'IN_PROGRESS';

CREATE TABLE ai_request_events (
    request_id uuid NOT NULL REFERENCES ai_requests(id) ON DELETE CASCADE,
    event_id bigint NOT NULL CHECK (event_id > 0),
    event_type text NOT NULL CHECK (event_type IN (
        'request.accepted', 'assistant.started', 'assistant.delta', 'retrieval.degraded',
        'assistant.completed', 'request.failed', 'request.cancelled'
    )),
    payload jsonb NOT NULL CHECK (jsonb_typeof(payload) = 'object'),
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (request_id, event_id)
);

CREATE UNIQUE INDEX one_terminal_event_per_request
    ON ai_request_events (request_id)
    WHERE event_type IN ('assistant.completed', 'request.failed', 'request.cancelled');

-- 5. Turns, Quotes & Continuity Entries (CF-DEC-034/035/040)
CREATE TABLE turns (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    main_stage_id uuid NOT NULL,
    sub_branch_id uuid,
    request_id uuid NOT NULL UNIQUE,
    sequence_no bigint NOT NULL CHECK (sequence_no > 0),
    source_revision bigint NOT NULL DEFAULT 1 CHECK (source_revision > 0),
    user_content_blocks jsonb NOT NULL
        CHECK (jsonb_typeof(user_content_blocks) = 'array' AND jsonb_array_length(user_content_blocks) > 0),
    assistant_text text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (project_id, conversation_id, id),
    UNIQUE (project_id, conversation_id, main_stage_id, id),
    UNIQUE NULLS NOT DISTINCT (main_stage_id, sub_branch_id, sequence_no),
    FOREIGN KEY (project_id, conversation_id, main_stage_id)
        REFERENCES main_stages(project_id, conversation_id, id) ON DELETE CASCADE,
    FOREIGN KEY (project_id, conversation_id, main_stage_id, sub_branch_id)
        REFERENCES sub_branches(project_id, conversation_id, main_stage_id, id) ON DELETE CASCADE,
    FOREIGN KEY (project_id, conversation_id, main_stage_id, request_id)
        REFERENCES ai_requests(project_id, conversation_id, main_stage_id, id)
        DEFERRABLE INITIALLY DEFERRED
);

ALTER TABLE sub_branches
    ADD FOREIGN KEY (project_id, conversation_id, main_stage_id, anchor_turn_id)
    REFERENCES turns(project_id, conversation_id, main_stage_id, id)
    DEFERRABLE INITIALLY DEFERRED;

CREATE TABLE turn_quote_references (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    turn_id uuid NOT NULL,
    source_kind text NOT NULL CHECK (source_kind IN (
        'MAIN_TURN', 'SUB_BRANCH_TURN', 'KB_ITEM', 'SOT_RECORD', 'CHAPTER_SUMMARY'
    )),
    source_id uuid NOT NULL,
    source_revision text NOT NULL,
    locator jsonb NOT NULL CHECK (jsonb_typeof(locator) = 'object'),
    content_hash bytea NOT NULL CHECK (octet_length(content_hash) = 32),
    snapshot_text text NOT NULL,
    exclude_from_auto_kb boolean NOT NULL DEFAULT false,
    link_status text NOT NULL CHECK (link_status IN ('AVAILABLE', 'UNAVAILABLE')),
    created_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (project_id, conversation_id, turn_id)
        REFERENCES turns(project_id, conversation_id, id) ON DELETE CASCADE
);

CREATE INDEX turn_quotes_by_target ON turn_quote_references (turn_id);
CREATE INDEX turn_quotes_by_source ON turn_quote_references (project_id, source_kind, source_id);

CREATE TABLE continuity_turn_entries (
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    epoch_id uuid NOT NULL,
    ordinal bigint NOT NULL CHECK (ordinal > 0),
    turn_id uuid NOT NULL,
    native_output_steps json NOT NULL CHECK (json_typeof(native_output_steps) = 'array'),
    PRIMARY KEY (epoch_id, ordinal),
    UNIQUE (epoch_id, turn_id),
    FOREIGN KEY (project_id, conversation_id, epoch_id)
        REFERENCES continuity_epochs(project_id, conversation_id, id) ON DELETE CASCADE,
    FOREIGN KEY (project_id, conversation_id, turn_id)
        REFERENCES turns(project_id, conversation_id, id) ON DELETE CASCADE
);

-- 6. Usage Attribution, Execution Audit & ADM-07 Decoupled Counter (CF-DEC-043 / 030G)
CREATE TABLE ai_usage_records (
    provider_call_id uuid PRIMARY KEY,
    correlation_id uuid NOT NULL,
    contextflow_user_id uuid,
    contextflow_project_id uuid REFERENCES projects(id) ON DELETE CASCADE,
    source_conversation_id uuid,
    source_turn_id uuid,
    job_id uuid,
    source_knowledge_item_id uuid,
    source_chunk_id uuid,
    chunk_batch_id uuid,
    index_generation_id uuid,
    task_type text NOT NULL,
    provider text NOT NULL,
    api_interface text NOT NULL,
    model text NOT NULL,
    provider_request_id text,
    credential_id uuid NOT NULL,
    credential_version bigint NOT NULL CHECK (credential_version > 0),
    owner_scope text NOT NULL CHECK (owner_scope IN ('USER', 'PLATFORM')),
    credential_tier text NOT NULL CHECK (credential_tier IN ('FREE', 'PAID', 'UNKNOWN')),
    google_cloud_project_ref text,
    attempt_number integer NOT NULL CHECK (attempt_number > 0),
    occurred_at timestamptz NOT NULL,
    completed_at timestamptz,
    execution_status text NOT NULL CHECK (execution_status IN (
        'IN_PROGRESS', 'COMPLETED', 'FAILED', 'CANCELLED', 'DISPATCH_UNCERTAIN'
    )),
    error_code text,
    usage_status text NOT NULL CHECK (usage_status IN ('AVAILABLE', 'PARTIAL', 'UNAVAILABLE')),
    usage jsonb NOT NULL DEFAULT '{}'::jsonb CHECK (jsonb_typeof(usage) = 'object'),
    CHECK (completed_at IS NULL OR completed_at >= occurred_at)
);

CREATE INDEX ai_usage_by_project ON ai_usage_records (contextflow_project_id, occurred_at);
CREATE INDEX ai_usage_by_correlation ON ai_usage_records (correlation_id);

CREATE TABLE ai_execution_audits (
    id uuid PRIMARY KEY,
    correlation_id uuid NOT NULL,
    provider_call_id uuid,
    contextflow_user_id uuid,
    contextflow_project_id uuid REFERENCES projects(id) ON DELETE CASCADE,
    source_conversation_id uuid,
    source_turn_id uuid,
    job_id uuid,
    prompt_envelope_version text NOT NULL,
    adapter_version text NOT NULL,
    effective_privacy_tier text NOT NULL CHECK (effective_privacy_tier IN ('FREE', 'PAID', 'UNKNOWN', 'NOT_DISPATCHED')),
    intent_context jsonb,
    evidence_sufficiency text CHECK (evidence_sufficiency IS NULL OR evidence_sufficiency IN ('SUFFICIENT', 'PARTIAL', 'INSUFFICIENT')),
    retrieval_status text CHECK (retrieval_status IS NULL OR retrieval_status IN ('COMPLETE', 'PARTIAL', 'UNAVAILABLE')),
    estimated_input_tokens integer,
    pruning_applied boolean NOT NULL DEFAULT false,
    selected_source_ids jsonb NOT NULL DEFAULT '{}'::jsonb CHECK (jsonb_typeof(selected_source_ids) = 'object'),
    latency_ms integer,
    execution_status text NOT NULL,
    normalized_error_code text,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX ai_audits_by_project ON ai_execution_audits (contextflow_project_id, created_at DESC);

CREATE TABLE user_usage_counters (
    user_id uuid NOT NULL,
    period_key text NOT NULL, -- Ví dụ '2026-11' hoặc '2026-11-25'
    total_input_tokens bigint NOT NULL DEFAULT 0 CHECK (total_input_tokens >= 0),
    total_output_tokens bigint NOT NULL DEFAULT 0 CHECK (total_output_tokens >= 0),
    total_requests bigint NOT NULL DEFAULT 0 CHECK (total_requests >= 0),
    updated_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, period_key)
);
```

### 8.2. `V002__project_kb_outbox_fts_pgvector.sql` (Mốc 2–3 — Hybrid Retrieval & Outbox)

```sql
CREATE EXTENSION IF NOT EXISTS vector WITH SCHEMA public;
CREATE EXTENSION IF NOT EXISTS unaccent WITH SCHEMA public;

CREATE TEXT SEARCH CONFIGURATION public.cf_vi (COPY = pg_catalog.simple);
ALTER TEXT SEARCH CONFIGURATION public.cf_vi
    ALTER MAPPING FOR hword, hword_part, word
    WITH public.unaccent, pg_catalog.simple;

SET LOCAL search_path TO contextflow, public;

CREATE TABLE index_generations (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    embedding_model text NOT NULL,
    output_dimensionality integer NOT NULL CHECK (output_dimensionality = 1536),
    status text NOT NULL CHECK (status IN ('BUILDING', 'ACTIVE', 'SUPERSEDED', 'FAILED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    activated_at timestamptz,
    UNIQUE (project_id, id)
);

CREATE UNIQUE INDEX one_active_generation_per_project
    ON index_generations (project_id)
    WHERE status = 'ACTIVE';

CREATE TABLE knowledge_items (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    item_type text NOT NULL CHECK (item_type IN (
        'MAIN_TURN', 'SUB_BRANCH_SELECTION', 'CONDENSED_CONTEXT_NOTE', 'PROMOTED_QUOTE'
    )),
    source_conversation_id uuid,
    source_stage_id uuid,
    source_turn_id uuid,
    promoted_from_quote_ref_id uuid,
    source_revision bigint NOT NULL DEFAULT 1 CHECK (source_revision > 0),
    title text,
    content text NOT NULL,
    is_active boolean NOT NULL DEFAULT true,
    soft_deleted_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (project_id, id)
);

CREATE UNIQUE INDEX one_active_promoted_quote_per_ref
    ON knowledge_items (project_id, promoted_from_quote_ref_id)
    WHERE promoted_from_quote_ref_id IS NOT NULL AND is_active = true;

CREATE TABLE knowledge_chunks (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    knowledge_item_id uuid NOT NULL,
    index_generation_id uuid NOT NULL,
    source_stage_id uuid,
    source_type text NOT NULL,
    source_revision bigint NOT NULL CHECK (source_revision > 0),
    chunk_index integer NOT NULL CHECK (chunk_index >= 0),
    content text NOT NULL,
    search_text text NOT NULL,
    search_document tsvector,
    technical_terms text[] NOT NULL DEFAULT '{}'::text[],
    embedding public.vector(1536),
    is_active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (project_id, knowledge_item_id)
        REFERENCES knowledge_items(project_id, id) ON DELETE CASCADE,
    FOREIGN KEY (project_id, index_generation_id)
        REFERENCES index_generations(project_id, id) ON DELETE CASCADE
);

CREATE FUNCTION contextflow.fill_chunk_search_document()
RETURNS trigger
LANGUAGE plpgsql
AS $fn$
BEGIN
    NEW.search_document := to_tsvector('public.cf_vi'::regconfig, coalesce(NEW.search_text, ''));
    RETURN NEW;
END;
$fn$;

CREATE TRIGGER trg_fill_chunk_search_document
BEFORE INSERT OR UPDATE OF search_text ON contextflow.knowledge_chunks
FOR EACH ROW EXECUTE FUNCTION contextflow.fill_chunk_search_document();

CREATE INDEX knowledge_chunks_scope_idx
    ON knowledge_chunks (project_id, index_generation_id, is_active);
CREATE INDEX knowledge_chunks_ancestor_stage_idx
    ON knowledge_chunks (project_id, source_stage_id, is_active)
    WHERE source_type = 'MAIN_TURN';
CREATE INDEX knowledge_chunks_search_gin
    ON knowledge_chunks USING gin (search_document);
CREATE INDEX knowledge_chunks_terms_gin
    ON knowledge_chunks USING gin (technical_terms);
CREATE INDEX knowledge_chunks_embedding_hnsw
    ON knowledge_chunks USING hnsw (embedding public.vector_cosine_ops);

-- Transactional Outbox cho Spring Boot Background Worker (CF-DEC-021 / 042)
CREATE TABLE embedding_outbox (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    knowledge_item_id uuid,
    chunk_id uuid NOT NULL,
    index_generation_id uuid NOT NULL,
    source_revision bigint NOT NULL CHECK (source_revision > 0),
    idempotency_key text NOT NULL UNIQUE,
    status text NOT NULL CHECK (status IN (
        'PENDING', 'IN_PROGRESS', 'COMPLETED', 'CONFIGURATION_BLOCKED', 'HARD_QUOTA_BLOCKED', 'FAILED', 'CANCELLED'
    )),
    error_category text CHECK (error_category IS NULL OR error_category IN (
        'TRANSIENT_RETRYABLE', 'RATE_LIMIT_RETRYABLE', 'HARD_QUOTA_BLOCKED',
        'CONFIGURATION_BLOCKED', 'PERMANENT_INPUT_ERROR', 'SOURCE_INVALIDATED', 'UNKNOWN_REQUIRES_REVIEW'
    )),
    estimated_tokens integer NOT NULL DEFAULT 0 CHECK (estimated_tokens >= 0),
    attempt_count integer NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    next_retry_at timestamptz NOT NULL DEFAULT now(),
    worker_token uuid,
    lease_expires_at timestamptz,
    last_error_code text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX embedding_outbox_poll_idx
    ON embedding_outbox (next_retry_at, created_at)
    WHERE status = 'PENDING';
```

------------------------------------------------------------------------

## 9. Ma trận Đóng Gói A-11, Bằng chứng PoC & Checklist Mốc 1

### 9.1. Hiện trạng các gói A-11 sau bản v2.0

| Gói A-11 | Nội dung đã hoàn tất trong bản v2.0 | Điều kiện hiệu chỉnh cuối (sau PoC Gate) |
|---|---|---|
| **030A** | Chốt `SoftCap 32K input + 4K–8K output`, phân bổ 3 tầng đàn hồi (Tier 2 trần 30%), `1.15x` local estimator, ánh xạ `3.5-flash-lite` 500 RPD cho tác vụ nền (`ADM-03`). | Đối chiếu lại biên `thought` token thực tế của `gemini-3.8-flash` khi PoC đạt `PASS`. |
| **030B** | Chốt trình tự thu thập 3 bước không vòng lặp, tái sử dụng bảng `knowledge_chunks` cho Main tổ tiên, khử trùng lặp 4 tầng, cắt giảm 4 bậc, `CHAPTER_SUMMARY` (`CF-DEC-048`), `BRANCH_CONTEXT_LIMIT` và cơ chế bootstrap epoch mới. | Tinh chỉnh số Turn Active Window khi kiểm thử hội thoại thật. |
| **030C** | `RESOLVED` bởi `CF-DEC-048` (`Context Condensation DEFERRED — Post-V6`). | Đã đóng. |
| **030D** | Chốt ranh giới vật lý (`Context Compiler` ở Core, `Prompt Builder + Adapter` ở FastAPI) và DDL PostgreSQL 16 hoàn chỉnh (`V001` & `V002`). | Chuyển trực tiếp thành Flyway migration của repo. |
| **030E** | Chốt ánh xạ kênh XML A–E, 4 endpoint nội bộ (`/streams`, `/generate`, `/embeddings`, `/credentials/verify`), tách `intelligence_context`, tắt `max_retries=0`, bắt `error` giữa stream. | Pin version SDK (`3.6.1`) & API sau khi `gemini-3.8-flash` vượt qua `T1`–`T4` và `T2B` (xoay khóa). |
| **030F** | Chốt Implicit Prefix Caching (Stable Prefix Layout), hoãn Explicit Caching Post-V6, ghi `total_cached_tokens`. | Đo cache hit thực tế trên lượt hội thoại dài. |
| **030G** | Chốt `ai_execution_audits` (Metadata-First), `DISPATCH_UNCERTAIN`, `user_usage_counters` tách biệt `ADM-07`, redaction `X-Provider-Credential`, TTL SSE 24h. | Xác minh đầy đủ trường `usage` trong `interaction.completed` của stream. |
| **031A–E** | Chốt `user_content_blocks`, Dual-Anchor + SHA-256, `exclude_from_auto_kb`, Promote idempotent, TPM bucket `20K–24K` cho Outbox Worker, `pgvector >= 0.8` `relaxed_order`, FTS trigger `public.cf_vi`. | Profiling thực tế `EXPLAIN ANALYZE` trên Project nhỏ có nhiều bản ghi xóa mềm. |

### 9.2. Checklist kiểm chứng Mốc 1 (`Chat Main`) trước khi mở rộng Mốc 2

1. **Precheck & Idempotency:** Gửi `POST` thiếu User Key / Quote lệch hash / vượt trần 30% → trả `422` và không ghi `ai_requests`; gửi trùng `Idempotency-Key` cùng payload trả lại `requestId` cũ, khác payload trả `409`.
2. **Slot Lock:** Gửi 2 `POST` đồng thời trên cùng Main Stage → request 2 trả `409 CHAT_REQUEST_IN_PROGRESS`; gửi song song trên 2 Conversation/Sub-Branch khác nhau đều thành công.
3. **SSE Reconnect & Coalescing:** Ngắt kết nối trình duyệt giữa stream, nối lại bằng `Last-Event-ID` nhận đủ phần còn thiếu không trùng text; refresh trang đọc lại đúng `turns` và thứ tự `user_content_blocks`.
4. **Cancel & Late Result:** Gọi `POST .../cancel` hoặc gỡ User Key khi stream đang chạy → đóng kênh Core ↔ FastAPI, từ chối mọi kết quả đến muộn, không tạo Turn hay Continuity Entry.
5. **Tách Mock & Real Adapter:** Toàn bộ kiểm thử 1–4 chạy thông qua `MockProviderAdapter` ở FastAPI trước; sau khi `CF-DEC-038 PoC Gate` đạt `PASS`, chuyển cấu hình sang `GeminiInteractionsAdapter` (`max_retries=0`).