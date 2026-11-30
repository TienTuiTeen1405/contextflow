# ContextFlow V6 — Thiết kế kỹ thuật A-11

**Ngày:** 24/11/2026  
**Trạng thái:** Thiết kế cho mốc Chat Main, chờ kiểm chứng các tham số Provider. CF-OPEN-030A/B/D/E/F/G và CF-OPEN-031A–031E đang `OPEN`. PoC Gate CF-DEC-038 đang `PENDING`.  
**Căn cứ:** CF-SRS-V6 Rev 1.2 đã đồng bộ yêu cầu và Master Decision Notes V4.1.1.

Mốc triển khai đầu tiên là một request Chat trên Main chạy từ Web qua Core, FastAPI và Gemini. Web nhận phản hồi qua SSE, rồi đọc lại cùng Turn sau khi tải lại trang. Thiết kế bên dưới mở rộng từ mốc đó đến epoch, Quote và KB ingestion theo các quyết định đã xác nhận.

## 1. Ranh giới thành phần

| Thành phần                        | Trách nhiệm                                                                                                                                                                                                     |
| --------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Web                               | Gửi request idempotent, nhận SSE, nối lại theo cursor hoặc lấy trạng thái. Hiển thị tier, suy giảm retrieval và gợi ý Rollover.                                                                                 |
| Core Backend Spring Boot          | Xác thực User và nguồn, điều phối request/retrieval, giải Credential, quản lý dữ liệu hội thoại, epochs, Quote, Outbox, Index Generation và Usage Record. Core là thành phần duy nhất truy cập PostgreSQL.      |
| Context Compiler / Prompt Builder | Tạo Structured Context Package và Prompt A–E theo từng request. Đề xuất trong mốc Chat Main để Core điều phối khối logic này bằng một interface riêng. Vị trí vật lý và serialization cuối cùng còn thuộc A-11. |
| FastAPI Provider Adapter          | Thực hiện Provider Call qua HTTPS nội bộ có xác thực danh tính dịch vụ. Dùng Credential tạm theo request, chuẩn hóa stream/usage và đóng upstream khi Core hủy. FastAPI stateless và không truy cập PostgreSQL. |
| PostgreSQL                        | Dữ liệu nghiệp vụ, dự án, Turn/Quote, epoch, request/SSE, KB, FTS/pgvector, Outbox và usage nội bộ. Core thực thi ranh giới quyền theo `project_id`.                                                            |

## 2. Tạo, thực thi và theo dõi request Chat

```mermaid
sequenceDiagram
    participant W as Web
    participant C as Spring Boot Core
    participant D as PostgreSQL
    participant F as FastAPI
    participant G as Gemini
    W->>C: POST chat-requests cùng Idempotency-Key
    C->>D: Đọc quyền, Credential và nguồn tham chiếu
    C->>C: Kiểm tra disclosure, toàn vẹn Quote và trần tham chiếu
    alt Dữ liệu đầu vào không hợp lệ
        C-->>W: HTTP 4xx
    else Hợp lệ và tuyến còn chỗ
        C->>D: Commit request ACCEPTED và event đầu
        C-->>W: 202 Accepted
        par Worker Core claim request sau commit
            C->>D: Claim ACCEPTED và kiểm tra lại trạng thái
            C->>F: Query Embedding nếu cần
            F->>G: Gemini Embeddings
            G-->>F: Vector
            F-->>C: Vector đã xác minh kích thước
            C->>D: Core chạy retrieval và đọc epoch
            C->>F: Gọi Interactions sau khi dựng Prompt
            F->>G: Streaming store=false
            loop Khi nhận text delta
                G-->>F: Provider step event
                F-->>C: Internal event
                C->>D: Ghi lô delta đã gộp
            end
            F-->>C: Kết quả, native steps và usage
            C->>D: Commit Turn, continuity và assistant.completed
        and Web đăng ký nhận sự kiện
            W->>C: GET events kèm cursor
            C-->>W: Backlog và sự kiện mới theo thứ tự
        end
    end
```

### 2.1 Precheck đồng bộ và giao dịch chấp nhận

1. Xác thực User và kiểm tra quyền hiện hành đối với Project/Conversation/tuyến. Từ chối Project `DELETING` hoặc `DELETED`, Main Stage/Sub-Branch đang khóa và các đích mất quyền ghi. Kiểm tra cú pháp DTO và tạo fingerprint SHA-256 từ payload chuẩn hóa do Client gửi, gồm tuyến, nội dung theo thứ tự và định danh/phiên bản tham chiếu.
2. Với key đã tồn tại trong phạm vi User, sau kiểm tra quyền hiện hành, cùng fingerprint trả lại request cũ và URL theo dõi. Key trùng với payload khác trả `409 IDEMPOTENCY_KEY_REUSED`. Request đã được chấp nhận không chạy lại các bước tạo request hoặc Provider Call.
3. Với key mới, phân giải User Credential `ACTIVE` và Platform Credential cần dùng theo kế hoạch tác vụ. Tính tier dự kiến và kiểm tra disclosure acknowledgement đúng phiên bản/phạm vi trước dispatch. Kiểm tra từng @Main/Quote theo quyền, độ toàn vẹn locator/revision/hash, tuyến và trạng thái nguồn. Áp trần riêng cho tổng tham chiếu tường minh, gồm chi phí serialization và dự phòng cấu hình. Dùng bộ đếm/ước lượng bảo thủ ở Core, không gọi Gemini trong POST. Giá trị trần và sai số đo bằng 030A. Nếu vượt trần, trả 4xx yêu cầu giảm @Main hoặc gỡ Quote trước khi gửi lại.
4. Trong giao dịch ngắn, kiểm tra lại quyền/trạng thái và phiên bản đã dùng để precheck, giữ một slot của tuyến bằng unique index và ghi request `ACCEPTED` cùng event `request.accepted`. Dữ liệu không đạt lùi giao dịch, không cấp request ID, không ghi idempotency record và không gửi Provider Call. Một request khác có cùng key được xử lý theo bước 2. Nếu đã có request `ACCEPTED` hoặc `IN_PROGRESS` trên cùng tuyến, trả `409 CHAT_REQUEST_IN_PROGRESS`. Main Stage và từng Sub-Branch có slot riêng, nên các tuyến khác nhau vẫn chạy đồng thời.
5. Chỉ trả `202 Accepted` sau commit. Worker đọc hàng `ACCEPTED` đã commit và chuyển sang `IN_PROGRESS`, kể cả khi Client chưa mở GET hoặc mất response 202. Có thể đánh thức worker sau commit để giảm trễ. Polling hàng đã commit là đường phục hồi nếu notification mất. GET không claim, không enqueue và không dispatch.

Khi hai POST tranh cùng key hoặc slot, thao tác thua lùi giao dịch. Core tra lại `(user_id, idempotency_key)` trong giao dịch mới trước khi quyết định trả request cũ, lỗi key khác payload hoặc lỗi tuyến bận. Thứ tự này giữ replay idempotent nếu hai POST giống nhau gặp xung đột unique theo slot trước khi kiểm tra unique của key.

| Trường hợp trước khi chấp nhận                         | HTTP / mã đề xuất                                                           |
| ------------------------------------------------------ | --------------------------------------------------------------------------- |
| Chưa xác thực hoặc ngoài quyền                         | `401 UNAUTHENTICATED` / `403 FORBIDDEN` theo chính sách bảo vệ tài nguyên   |
| Project đang xóa hoặc tuyến khóa                       | `409 PROJECT_DELETING` / `409 CHAT_SCOPE_LOCKED`                            |
| User Credential không ACTIVE                           | `422 USER_CREDENTIAL_UNAVAILABLE`                                           |
| Thiếu acknowledgement phù hợp                          | `422 DISCLOSURE_REQUIRED`                                                   |
| @Main/Quote sai phạm vi, không toàn vẹn hoặc vượt trần | `422 INVALID_EXPLICIT_REFERENCE` / `422 EXPLICIT_REFERENCE_BUDGET_EXCEEDED` |
| Trùng key khác payload hoặc có request khác giữ slot   | `409 IDEMPOTENCY_KEY_REUSED` / `409 CHAT_REQUEST_IN_PROGRESS`               |

### 2.2 Worker, cancel và commit

- Worker claim atomically bằng `FOR UPDATE SKIP LOCKED` hoặc cập nhật có điều kiện `ACCEPTED → IN_PROGRESS` kèm worker token/lease. Trước Call đầu tiên, kiểm tra lại quyền, lifecycle, credential version, tier/disclosure và nguồn đã xác nhận. Nếu thay đổi sau POST làm điều kiện mất hiệu lực, kết thúc request qua `request.failed` hoặc `request.cancelled` theo lifecycle. Chỉ chạy retrieval, biên dịch Prompt và network I/O sau khi nhả giao dịch.
- Query Embedding, Hybrid Retrieval và biên dịch chạy sau accept. Core nạp native steps đúng epoch và dựng lại C, KB, SoT, @Main, E cho lượt hiện tại. Kiểm tra request vẫn còn hiệu lực ngay trước khi dispatch. Mỗi retry thực sự gọi Provider có `provider_call_id` mới. Sau khi lease mất và trạng thái request bị gián đoạn, Core ghi lỗi rồi nhả slot. Không tự gửi lại Call chưa biết kết quả cho cùng request. Idempotency tạo request không cam kết exactly-once vật lý qua mạng.
- Khi hoàn tất, khóa request/epoch trong giao dịch ngắn, kiểm tra scope, worker token, quyền, nguồn, Credential và vị trí append. Commit Turn, continuity, trạng thái `COMPLETED` và event `assistant.completed` trong cùng giao dịch. Nếu cancel/vô hiệu hóa thắng trước commit, bỏ output/native steps. Kết quả đã dispatch trước rotation hợp lệ vẫn tuân CF-DEC-045.
- Browser disconnect đóng subscriber, worker vẫn chạy. Cancel, Project `DELETING` hoặc User Credential `REMOVED` làm Core vô hiệu hóa request và đóng kênh Core ↔ FastAPI. FastAPI đóng upstream và dừng việc phát sự kiện. Core vẫn kiểm tra kết quả đến muộn. Đây là hủy cục bộ và best-effort trên Provider.

### 2.3 SSE và chi phí ghi PostgreSQL

Chọn **gộp delta tại Core trước khi ghi cursor** cho mốc đầu. Cấu hình thử ban đầu flush sau khoảng 200 ms hoặc 200 ký tự Unicode, tùy mốc nào đến trước, và luôn flush phần còn lại trước terminal event. Một lô chứa một chuỗi delta đã nối theo thứ tự. Core không ghi từng Provider delta thành một INSERT. Giữ event trạng thái theo từng lần chuyển và đo kích thước lô, độ trễ UI và lưu lượng ghi trước khi tinh chỉnh.

| Hành động  | Hợp đồng                                                                                                                                                                                                                                                                                                                                      |
| ---------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Tạo        | `POST /api/v1/ai/chat-requests` nhận `Idempotency-Key`. Trả `202` với `requestId`, `status`, `eventsUrl`, `statusUrl`, `cancelUrl`.                                                                                                                                                                                                           |
| Theo dõi   | `GET /api/v1/ai/requests/{requestId}/events` nhận `Last-Event-ID` hoặc cursor. Dùng fetch streaming với Authorization Bearer. Sau khi kiểm tra quyền, đọc event `event_id > cursor` theo thứ tự. Đọc lại theo cursor khi có tín hiệu hoặc polling để nhận event vừa commit giữa backlog và live. Cursor hết hạn trả `410 SSE_CURSOR_EXPIRED`. |
| Trạng thái | `GET /api/v1/ai/requests/{requestId}` trả trạng thái và tham chiếu Turn/Message nếu có. Web dùng endpoint này để đối chiếu trạng thái và tải Turn khi cursor SSE hết hạn.                                                                                                                                                                     |
| Hủy        | `POST /api/v1/ai/requests/{requestId}/cancel` khóa request, chuyển trạng thái nếu còn đang xử lý rồi đóng kênh ngoài giao dịch. Lặp cancel giữ kết quả hiện hành.                                                                                                                                                                             |

Core tăng event ID theo request và chỉ phát event đã được ghi. Bộ phát nối lại không gửi trùng batch vào nội dung UI. Phát `assistant.started` cùng `effective_privacy_tier` và `rollover_suggested`, `retrieval.degraded` nếu có và kết thúc bằng đúng một trong `assistant.completed`, `request.failed` hoặc `request.cancelled`. TTL của các event sau terminal cấu hình theo ngân sách vận hành. Raw Provider steps, thought/signatures, Prompt Audit và secret nằm ngoài SSE của Browser.

```text
id: 2
event: assistant.started
data: {"requestId":"req-demo-01","effective_privacy_tier":"FREE","rollover_suggested":false}
```

Căn cứ hợp đồng công khai trong Master Decision Notes V4.1.1 tại CF-DEC-038, CF-DEC-045 và CF-DEC-050.

## 3. Turn, Quote và continuity epoch

| Bản ghi               | Trường tối thiểu đề xuất                                                                                                                                                      | Ràng buộc                                                                                                                                                              |
| --------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Conversation Turn     | `id`, `project_id`, `conversation_id`, `main_stage_id`, `sub_branch_id` khi có, `sequence_no`, `request_id`, `source_revision`, `user_content_blocks` JSONB, `assistant_text` | Unique request và vị trí trong tuyến. TEXT/QUOTE_REF có thứ tự, giữ B nguyên văn và snapshot riêng. Turn và các đối tượng có liên quan phải cùng Project.              |
| Quote Block           | `id`, `turn_id`, `snapshot_text`, `source_type`, `source_ref`, `locator`, `source_revision`, `content_hash`, `link_status`                                                    | JSONB user_content_blocks giữ thứ tự hiển thị. Snapshot bất biến sau khi gửi. Xóa Turn đích thì xóa snapshot. Nguồn bị xóa chỉ chuyển link sang không khả dụng.        |
| Continuity Epoch      | `id`, `project_id`, tuyến Main/Sub-Branch, `epoch_no`, `status`, `provider`, `api_interface`, `model`, `compatibility_key`                                                    | Một epoch hiện hành cho mỗi tuyến. Bảo toàn thứ tự toàn chuỗi còn hiệu lực. Credential Version chỉ tham gia compatibility nếu PoC chứng minh signature phụ thuộc khóa. |
| Continuity Turn entry | `epoch_id`, `turn_id`, `ordinal`, tham chiếu B/Quote của Turn hoặc snapshot cần thiết, native output steps nguyên cấu trúc theo thứ tự                                        | Commit cùng Turn đã hoàn tất. Chỉ ba loại nội dung được replay. Giữ raw model-native output trong store chuyên biệt, không nhân bản trong audit.                       |
| AI Job source         | `job_id`, nguồn Turn/Sub-Branch/Main Stage/Conversation hoặc Project và tham chiếu step kỹ thuật nếu có                                                                       | Khi nguồn bị xóa thành công, purge technical steps phụ thuộc. Knowledge Item độc lập đã duyệt và Usage Record theo vòng đời riêng.                                     |

### Nội dung Turn có nhiều Quote Block

Chọn `user_content_blocks` JSONB theo thứ tự nhập. Block `TEXT` lưu chuỗi nguyên văn. Block `QUOTE_REF` lưu ID của snapshot đã xác thực trong `turn_quote_references`. Ví dụ `TEXT(1) → QUOTE_REF(q1) → TEXT(2) → QUOTE_REF(q2)` phải hiển thị đúng thứ tự sau reload. Mỗi Quote được tham chiếu từ đúng Turn. Core xác minh mỗi ID thuộc tập snapshot đã đồng ý ở POST, không có Block trỏ ra Turn khác và không có snapshot rời khỏi Turn đã commit. B lấy nguyên văn các block TEXT theo thứ tự. Quote được nạp như dữ liệu D của lượt hiện tại hoặc Quote lịch sử gắn đúng Turn, giữ vị trí qua tham chiếu mà không nhập nội dung Quote vào B.

### Tạo, tách và xóa epoch

1. Slot tuyến được giữ trong POST trước Provider Call đầu tiên. Core ghi `epoch_id`, tuyến, thứ tự và revision cần kiểm tra khi claim. Commit dùng khóa ngắn hoặc compare-and-set để kiểm tra lại, và nhả giao dịch trước mọi network I/O.
2. Khi commit đặt lại kiểm tra quyền, Project state, nguồn/Turn revision, request, Credential và epoch. Nếu nhiều request cạnh tranh, chỉ ghi kết quả còn đúng epoch và vị trí đã được claim. Replays phải đúng thứ tự.
3. Khi Retroactive Branching có hiệu lực, cùng giao dịch chuyển các Turn, xóa mềm mục KB gốc, invalidate epoch Main và tạo hai epoch độc lập. Re-seed Main còn lại từ chính Turn chuẩn của Main, gồm các Turn còn lại sau điểm tách. Re-seed Sub-Branch mới từ các Turn đã chuyển và phạm vi seed được phép của điểm neo. Native steps của epoch cũ không đi vào suffix của epoch mới.
4. Phương án bootstrap của A-11 là lấy các Turn seed hợp lệ dưới dạng Conversation History có gắn nguồn. Sau lần gọi thành công, epoch mới tích lũy native steps do chính lượt gọi mới sinh ra. Không giả lập thought/signatures từ transcript. PoC kiểm tra cách Provider tiếp nhận input mới và replay step sau khi tái cấu trúc tuyến.
5. Xóa một Turn trong Sub-Branch purge steps của Turn, invalidate epoch và re-seed từ Turn còn hợp lệ. Xóa cả Sub-Branch/Main Stage/Conversation purge chain tương ứng và steps của Job cô đọng theo nguồn. Project `DELETING` chặn đọc, phát lại và mọi commit ngay, purge chạy theo lifecycle xóa. Tombstone giữ metadata tối thiểu.
6. Xoay Credential hợp lệ giữ epoch khi Provider/API/model/cấu hình tương thích, trừ ngoại lệ signature qua PoC. `REMOVED`/`REVOKED` chặn ghi kết quả và invalidate chain phụ thuộc. Kết quả đã dispatch trước `ROTATED` có thể commit khi quyền, nguồn, request/epoch và Index Generation còn khớp.

### Quote-to-Prompt và dữ liệu động

- Core xác minh từng Quote tại thời điểm gửi bằng nguồn chuẩn, quyền, Project, locator và revision/hash. Hash hỗ trợ đối chiếu nội dung. Quyền và source state vẫn được xác thực riêng. Một Quote không hợp lệ yêu cầu chọn lại hoặc gỡ. Quote bị sửa trước khi gửi trở thành văn bản thường và gỡ metadata của Block đó.
- B là nguyên văn yêu cầu hiện tại. Quote hiện tại được đặt riêng trong D/`EXPLICIT_REFERENCE`. Khi replay, Quote lịch sử của đúng Turn mang nhãn lịch sử riêng, không nối vào B và không lấy làm tham chiếu hiện tại.
- Mỗi request đọc lại C, KB chunks, SoT, @Main và E theo quyền/trạng thái hiện hành. Điều kiện chọn Conversation History theo CF-DEC-031. Khi một Turn đã được biểu diễn bởi native chain, khử trùng ở phần lịch sử bổ sung mà vẫn giữ Active Window.
- Giữ nguyên ý nghĩa các phần A–E. B và dữ liệu D không vào `system_instruction` như chỉ dẫn nền tảng. A/C/E được ánh xạ theo kết quả 030E. PoC thử cắt phần ngữ cảnh động cũ khỏi replay mà vẫn bảo toàn các output step nguyên dạng của Provider.

### Ngân sách và Chapter

Đề xuất tính kích thước theo envelope thực tế, gồm Phần A, B, C, E, Explicit Reference, dữ liệu D và native replay. Dự phòng output trước khi phân bổ. Đo lượng token theo cấu hình hợp lệ trong PoC trước khi cố định tổng ngân sách hoặc ngưỡng cho từng nguồn.

1. Kiểm tra @Main/Quote đã xác thực còn vừa phần ngân sách khả dụng. Nếu chính các tham chiếu bắt buộc vượt ngưỡng, dừng gửi và yêu cầu giảm phạm vi. Giữ nguyên snapshot.
2. Chọn History theo Active Window và Main lineage; ưu tiên giữ các Turn đang hoạt động và nguồn có thẩm quyền theo CF-DEC-031/036. Cắt giảm xác định các ứng viên bổ sung theo relevance, nguồn và tie-break ổn định. Chỉ gắn `rollover_suggested` trên Main khi lịch sử dài gây cắt giảm.
3. Chỉ dùng `CHAPTER_SUMMARY` nếu Chapter thuộc Main tổ tiên ngoài Active Window, bản summary đã lưu và đã được User xem/duyệt hoặc tự sửa, và History thiếu chỗ cho nguyên văn Chapter. SoT, Active Window và tham chiếu tường minh giữ vai trò riêng. V6 hoãn Context Condensation giữa phiên.
4. Nếu native chain hiện hành vẫn vượt giới hạn sau cắt giảm xác định, giữ nguyên chain và kết thúc có tín hiệu vượt ngân sách. Main có thể nhận gợi ý Rollover. Sub-Branch dùng mã `BRANCH_CONTEXT_LIMIT` và gợi ý mở Sub-Branch mới từ anchor hợp lệ trên Main. User có thể gộp phần cần giữ vào KB hoặc xác nhận AI Condense rồi tham chiếu mục đã lưu từ nhánh mới. Việc lưu tri thức tự nó không làm ngắn chain cũ. Nhánh mới dùng epoch/seed riêng, không kéo native suffix của nhánh cũ. Thiết kế mốc đầu không tự rebase vì budget.

## 4. Ghi Project KB và xây dựng chỉ mục

```mermaid
flowchart TD
    turn["Turn Main đã commit"]
    include["Chọn nội dung đủ điều kiện"]
    promote["Promote Quote có xác nhận"]
    note["Condensed Context Note đã duyệt"]
    tx["Core lưu Knowledge Item / Chunk và Outbox"]
    worker["Spring Boot Worker claim Outbox"]
    adapter["FastAPI gọi Gemini Embeddings"]
    validate{"Nguồn và generation còn hợp lệ?"}
    write["Core lưu vector"]
    reject["Bỏ kết quả đến muộn"]

    turn --> include --> tx
    promote --> tx
    note --> tx
    tx --> worker --> adapter --> validate
    validate -->|Còn hợp lệ| write
    validate -->|Đã đổi hoặc mất hiệu lực| reject
```

| Nguồn                  | Nội dung được đưa vào KB                                                  | Điều kiện                                                                                                                          |
| ---------------------- | ------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------- |
| Turn Main              | Văn bản thường và câu trả lời AI, các Quote đủ điều kiện theo CF-DEC-035. | Loại riêng Quote Block từ Sub-Branch chưa gộp khỏi Knowledge Item/Chunk, FTS và embedding. Turn vẫn hiển thị đầy đủ.               |
| Cherry-pick nguyên văn | Đoạn sao chép/trích dẫn theo thao tác User.                               | Không gọi AI. Promote nguyên văn tạo Knowledge Item độc lập sau xác nhận riêng và không đổi trạng thái Merge của nhánh.            |
| AI Condense            | Bản `Condensed Context Note` đã được User xem/sửa/xác nhận.               | Platform Credential + Interactions API + Task Model Registry. Note đã lưu truy xuất chung qua Hybrid Retrieval.                    |
| Tách Turn và gộp lại   | Update khả dụng của mục tương ứng với Turn nguồn.                         | Tách làm xóa mềm và loại khỏi truy xuất ngay. Chỉ khôi phục mục thuộc tập User chọn theo USR-09. Giữ idempotency khi lặp thao tác. |

### Outbox và xử lý đồng thời

1. Core lưu Knowledge Item, phiên bản nguồn và tác vụ Outbox trong cùng giao dịch. Nếu chunk tính riêng sau commit, ghi lệnh xây chunks có idempotency trước rồi tạo event embedding gắn từng Chunk. Key đề xuất gồm loại tác vụ, Project, nguồn/revision, Chunk, model/cấu hình và Index Generation.
2. Worker claim bằng lease ngắn và ghi attempt, giải phóng giao dịch trước Provider Call. Chỉ Worker nắm lease/generation còn hiệu lực được hoàn tất nội dung Job. Phân biệt một event logic với từng `provider_call_id` thực sự dispatch.
3. `KB_CHUNK_EMBEDDING` và `QUERY_EMBEDDING` cùng đi qua Core → FastAPI nội bộ xác thực → Gemini Embeddings API với `google-genai` và Platform Credential. Hai tác vụ dùng `gemini-embedding-2`, 1.536 chiều cùng không gian vector. Query Embedding chạy đồng bộ trong retrieval, Core dùng vector nhận được để truy vấn pgvector.
4. Khi kết quả đến, Core kiểm tra Project/source/version và Index Generation, rồi mới ghi trong giao dịch ngắn. Job chuyển `CONFIGURATION_BLOCKED` chờ sửa khóa/quyền/cấu hình hoặc `HARD_QUOTA_BLOCKED` chờ quota reset/Admin. `RATE_LIMIT_RETRYABLE` và lỗi transient có retry giới hạn tại Core. Mỗi lần Core dispatch qua FastAPI tương ứng một Provider Call do Core theo dõi.
5. Dùng một generation hợp lệ đang active trong lúc build generation kế tiếp. Chuyển active khi mọi đơn vị bắt buộc đã hợp lệ. Nếu rebuild lỗi, giữ generation cũ còn hợp lệ. Tất cả nhánh tìm kiếm áp dụng lọc Project và trạng thái nguồn; xóa mềm có hiệu lực trước khi dọn vector.
6. Core gửi tín hiệu thiếu index vào Prompt E và UI khi có Job bị blocked/FAILED làm ảnh hưởng phạm vi hoặc full index rebuild. Độ trễ Outbox bình thường của Turn mới không tự tạo `PARTIAL`. Query-time failure tiếp tục theo trạng thái từng component, gồm Full-Text/Vector/Exact Lookup/SoT.

### Vector Search theo Project có lọc

Yêu cầu **pgvector 0.8 trở lên** để dùng iterative scan. HNSW lọc Project/trạng thái sau khi lấy ứng viên từ index dẫn xuất, nên một Project chiếm tỷ lệ nhỏ có thể trả thiếu ứng viên dù dữ liệu còn đủ. Thực hiện truy vấn ở cùng kết nối và cùng transaction đọc ngắn tại Core. Dùng `SET LOCAL` để thiết lập chỉ áp dụng cho transaction hiện tại. Khi dùng `relaxed_order`, sắp lại ứng viên bằng distance trước khi đưa vào RRF. [pgvector — Iterative Index Scans](https://github.com/pgvector/pgvector#iterative-index-scans)

```sql
BEGIN READ ONLY;
SET LOCAL hnsw.iterative_scan = relaxed_order;

WITH candidates AS MATERIALIZED (
    SELECT c.id, c.embedding <=> CAST(:query_vector AS vector) AS distance
    FROM knowledge_chunks AS c
    JOIN knowledge_items AS i
      ON i.project_id = c.project_id
     AND i.id = c.knowledge_item_id
     AND i.source_revision = c.source_revision
    WHERE c.project_id = :project_id
      AND c.index_generation_id = :active_generation_id
      AND c.is_active AND i.is_active
      AND c.embedding IS NOT NULL
    ORDER BY c.embedding <=> CAST(:query_vector AS vector)
    LIMIT :candidate_limit
)
SELECT id, distance FROM candidates ORDER BY distance, id;
COMMIT;
```

Ví dụ dùng cosine distance và HNSW `vector_cosine_ops` cho `vector(1536)`. Bảo toàn cùng metric giữa truy vấn xấp xỉ, fallback và ranking. PostgreSQL 17 trở đi có thể cần `ORDER BY distance + 0, id` cho mẫu materialized CTE của pgvector. Kiểm tra kế hoạch thực thi bằng `EXPLAIN` trên Project nhỏ và dữ liệu có nhiều mục xóa mềm. Lọc Project, generation và nguồn khả dụng được giữ ở cả hai đường.

Nếu thiếu ứng viên, fallback trong ngân sách Query sang exact ranking trên tập ứng viên **đã lọc** của Project và generation đang active. CTE exact materialize `id, embedding` của tập đã lọc trước phép `ORDER BY embedding <=> :query_vector`, để bước xếp hạng không quét HNSW toàn bảng. Dùng B-tree hỗ trợ lọc `(project_id, index_generation_id)`. Nếu fallback chạy thành công mà vẫn ít dữ liệu, đó là kết quả hợp lệ. Nếu fallback lỗi/hết thời gian, phát trạng thái suy giảm phù hợp theo CF-DEC-046 khi còn nhánh retrieval dùng được. Giữ tách bạch trường hợp không có candidate và lỗi truy xuất.

### FTS tiếng Việt có GIN

Chọn **cột `tsvector` thường được trigger điền** khi thêm Knowledge Chunk hoặc sửa văn bản phục vụ tìm kiếm. `unaccent()` dùng từ điển có thể thay đổi và có volatility `STABLE`. Generated column và expression index chỉ chấp nhận biểu thức `IMMUTABLE`, vì vậy GIN lập trên giá trị `tsvector` đã lưu. Để nghiệm chứng thuộc tính trên môi trường triển khai, đọc `pg_proc.provolatile` của hàm `unaccent`, với mã `s` cho STABLE. [PostgreSQL — unaccent](https://www.postgresql.org/docs/16/unaccent.html) · [PostgreSQL — generated columns](https://www.postgresql.org/docs/16/ddl-generated-columns.html)

```sql
-- Giả sử unaccent và bảng KB ở schema public cho ví dụ này.
CREATE EXTENSION IF NOT EXISTS unaccent WITH SCHEMA public;
CREATE TEXT SEARCH CONFIGURATION public.cf_vi (COPY = pg_catalog.simple);
ALTER TEXT SEARCH CONFIGURATION public.cf_vi
    ALTER MAPPING FOR hword, hword_part, word
    WITH public.unaccent, pg_catalog.simple;

ALTER TABLE public.knowledge_chunks
    ADD COLUMN search_document tsvector;

CREATE FUNCTION public.fill_chunk_search_document()
RETURNS trigger
LANGUAGE plpgsql
AS $fn$
BEGIN
    NEW.search_document := to_tsvector('public.cf_vi'::regconfig, coalesce(NEW.search_text, ''));
    RETURN NEW;
END;
$fn$;

CREATE TRIGGER fill_chunk_search_document
BEFORE INSERT OR UPDATE OF search_text ON public.knowledge_chunks
FOR EACH ROW EXECUTE FUNCTION public.fill_chunk_search_document();

UPDATE public.knowledge_chunks
SET search_document = to_tsvector('public.cf_vi'::regconfig, coalesce(search_text, ''));

CREATE INDEX knowledge_chunks_search_gin
    ON public.knowledge_chunks USING gin (search_document);
```

Dùng cùng `public.cf_vi` khi tạo `tsquery`. `search_text` lấy từ projection đủ điều kiện sau kiểm tra Quote exclusion. Gồm metadata hoặc trường mã kỹ thuật riêng cho Exact Lookup khi cần theo SRS. Thay cấu hình dictionary/rules phải tính lại `search_document` để GIN nhận giá trị mới. Đo và chạy backfill theo batch nếu bảng đã có nhiều dữ liệu. DDL cốt lõi mốc Chat Main ở mục 8, còn migration này áp dụng khi triển khai bảng KB.

## 5. Credential, Usage và Prompt Audit

| Điểm xử lý                   | Quy tắc thiết kế                                                                                                                                                                                                                                  |
| ---------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Trước Provider Call đầu tiên | Core phân giải User và Platform Credential theo Task Type, kiểm tra quyền và disclosure, tính tier dự kiến. Với Chat User Paid và tác vụ Platform Free/Unknown, giữ cảnh báo tương ứng.                                                           |
| Provider dispatch            | FastAPI chỉ nhận secret theo request, Provider payload và hai ID truy vết `correlation_id`, `provider_call_id`. Core giữ các ID nghiệp vụ và snapshot credential tier/version.                                                                    |
| Usage Record                 | Unique `provider_call_id`, ghi khi Call thực sự dispatch. Tách thời điểm dispatch, completion và attempt. Các tham chiếu nguồn hội thoại có thể rỗng đối với KB độc lập hoặc rebuild hợp lệ. Token Usage tách số Provider thực tế khỏi ước lượng. |
| Logging/Audit                | Ghi metadata thực thi và lỗi đã chuẩn hóa tại Core. Raw step chỉ lưu trong continuity store. Không nhân bản secret hoặc raw content vào log. Phạm vi retention, redaction và dispatch acknowledgement thuộc 030G.                                 |
| Vòng đời dữ liệu             | Xóa hội thoại không cascade Usage Record, xóa Project dọn Usage Record theo `contextflow_project_id`. Bộ đếm hạn mức tài khoản theo ADM-07 tách khỏi lịch sử Call.                                                                                |

## 6. Các gói A-11 và điều kiện chốt

| Gói    | Thiết kế đã có trong bản này                                        | Phần còn chờ                                                                       |
| ------ | ------------------------------------------------------------------- | ---------------------------------------------------------------------------------- |
| 030A   | Precheck trần @Main/Quote và kiểm kê token theo nguồn               | Số đo thực tế, phân bổ/ngưỡng cuối cùng sau PoC                                    |
| 030B   | Main lineage, thứ tự trim, re-seed và Rollover                      | Chi tiết lựa chọn/xếp hạng và budget theo PoC                                      |
| 030D   | Hợp đồng logic Turn/Quote/epoch, nguồn ngữ cảnh và attribution      | Migration mốc 1 và JSON nội bộ tại mục 8–9. Kiểm chứng khi tích hợp repo           |
| 030E   | Nội bộ FastAPI stream, điều kiện commit, A–E và allowlist replay    | SDK/API revision, native stream adapter, chữ ký khi rotate và cancellation qua PoC |
| 030F   | Phạm vi đánh giá caching theo model/tier/cấu hình                   | Đo trên cùng request/owner với Token Usage sau PoC                                 |
| 030G   | Ranh giới attribution/audit và vòng đời                             | Xác nhận cơ chế dispatch, trường usage thực tế và TTL/redaction                    |
| 031A/E | Quote snapshot, nguồn, validation từng Block và trạng thái liên kết | Kiểu locator/hash và migration cụ thể                                              |
| 031B/C | Auto-KB exclusion, Promote và Condensed Context Note                | Ingestion projection và UI xác nhận                                                |
| 031D   | Idempotency, lease, generation và hai đường gọi Embedding           | Schema vật lý, backoff và profiling                                                |

CF-OPEN-030C đã được giải quyết bằng CF-DEC-048. CF-OPEN-033 vẫn là cổng trước public release. PoC Gate đang chờ thực nghiệm bằng Free Tier trước khi khóa các phần phụ thuộc Provider. Tài liệu chính thức của Gemini mô tả native model steps, structured output và các sự kiện streaming làm đầu vào để thiết kế phép thử. [Gemini Interactions và stateless](https://ai.google.dev/gemini-api/docs/get-started) · [Gemini streaming](https://ai.google.dev/gemini-api/docs/streaming)

## 7. Mốc code Chat Main

| Bước                              | Kết quả thấy được                                                                                                                                                  |
| --------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| 1. Core và PostgreSQL             | Precheck trước 202, giữ một slot theo tuyến, tạo request và chạy worker độc lập với GET SSE. Dùng migration mục 8.                                                 |
| 2. FastAPI và Gemini              | Gọi Provider bằng User Credential theo request, xử lý stream, native steps hợp lệ sau PoC và prepare/commit tách giao dịch mạng.                                   |
| 3. Web và SSE                     | User gửi prompt, thấy text tăng dần, refresh trang và đọc lại đúng Turn. Disconnect/reconnect đọc lại theo cursor và cập nhật text theo batch.                     |
| 4. Kiểm tra lỗi trước khi mở rộng | POST lỗi 4xx không tiêu thụ key. Hai POST trên cùng tuyến giữ một slot. Nối lại không dispatch thêm. Cancel chặn kết quả đến muộn. Completion chỉ phát sau commit. |
| 5. Mở rộng                        | Bổ sung epoch khi tách/xóa, Quote, KB ingestion và Hybrid Retrieval theo mục 3–5.                                                                                  |

Mốc Chat chạy thật cần PoC đạt cho tổ hợp Provider tương ứng. Luồng test dùng Adapter thử nghiệm có thể chạy riêng để kiểm chứng Core, PostgreSQL và SSE trong khi chờ điều kiện Gemini.

## 8. Migration PostgreSQL cho mốc Chat Main

DDL bên dưới dùng với PostgreSQL 16 trong một transaction. Tên schema và loại ID có thể ánh xạ sang repo thật. `owner_user_id` và `user_id` tham chiếu ID tài khoản do module Identity xác thực. Thêm FK vật lý khi schema Identity của repo đã chốt. `sub_branches` cung cấp đích cho ràng buộc tuyến nhánh. `ai_request_events` lưu các sự kiện trạng thái và delta đã gộp của mục 2.3.

```sql
CREATE SCHEMA IF NOT EXISTS contextflow;
SET LOCAL search_path TO contextflow, public;

CREATE TABLE projects (
    id uuid PRIMARY KEY,
    owner_user_id uuid NOT NULL,
    name text NOT NULL CHECK (length(btrim(name)) > 0),
    status text NOT NULL CHECK (status IN ('ACTIVE', 'ARCHIVED', 'DELETING', 'DELETED')),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE conversations (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    title text NOT NULL,
    status text NOT NULL CHECK (status IN ('ACTIVE', 'ARCHIVED', 'LOCKED_READONLY', 'DELETING')),
    UNIQUE (project_id, id)
);

CREATE TABLE main_stages (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    parent_stage_id uuid,
    status text NOT NULL CHECK (status IN ('ACTIVE', 'LOCKED_READONLY', 'DELETING')),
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
    status text NOT NULL CHECK (status IN ('ACTIVE', 'LOCKED_READONLY', 'DELETING')),
    UNIQUE (project_id, conversation_id, main_stage_id, id),
    FOREIGN KEY (project_id, conversation_id, main_stage_id)
        REFERENCES main_stages(project_id, conversation_id, id) ON DELETE CASCADE
);

CREATE TABLE continuity_epochs (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    main_stage_id uuid NOT NULL,
    sub_branch_id uuid,
    epoch_no bigint NOT NULL CHECK (epoch_no > 0),
    status text NOT NULL CHECK (status IN ('ACTIVE', 'INVALIDATED')),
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

CREATE TABLE ai_requests (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    main_stage_id uuid NOT NULL,
    sub_branch_id uuid,
    epoch_id uuid NOT NULL,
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
        DEFERRABLE INITIALLY DEFERRED,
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

CREATE INDEX ai_requests_pending
    ON ai_requests (created_at, id)
    WHERE status = 'ACCEPTED';

CREATE INDEX ai_requests_active_lease
    ON ai_requests (lease_expires_at)
    WHERE status = 'IN_PROGRESS';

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
    source_kind text NOT NULL,
    source_id uuid NOT NULL,
    source_revision text NOT NULL,
    locator jsonb NOT NULL CHECK (jsonb_typeof(locator) = 'object'),
    content_hash bytea NOT NULL CHECK (octet_length(content_hash) = 32),
    snapshot_text text NOT NULL,
    link_status text NOT NULL CHECK (link_status IN ('AVAILABLE', 'UNAVAILABLE')),
    FOREIGN KEY (project_id, conversation_id, turn_id)
        REFERENCES turns(project_id, conversation_id, id) ON DELETE CASCADE
);

CREATE INDEX turn_quotes_by_target
    ON turn_quote_references (turn_id);

CREATE INDEX turn_quotes_by_source
    ON turn_quote_references (project_id, source_kind, source_id);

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
    execution_status text NOT NULL,
    error_code text,
    usage_status text NOT NULL CHECK (usage_status IN ('AVAILABLE', 'PARTIAL', 'UNAVAILABLE')),
    usage jsonb NOT NULL DEFAULT '{}'::jsonb CHECK (jsonb_typeof(usage) = 'object'),
    CHECK (completed_at IS NULL OR completed_at >= occurred_at)
);

CREATE INDEX ai_usage_by_project
    ON ai_usage_records (contextflow_project_id, occurred_at);
```

Core xác nhận bằng điều kiện `epoch.sub_branch_id IS NOT DISTINCT FROM request.sub_branch_id` và khóa hàng epoch lúc accept/append. Khi tạo Sub-Branch, kiểm tra anchor Turn thuộc Main trong giao dịch tạo nhánh. Nếu di chuyển Turn hoặc đổi sequence trong Retroactive Branching, gán lại thứ tự hợp lệ cho tuyến đích và retire epoch cũ trong giao dịch. `turns.request_id` giữ nguồn request ban đầu trong cùng Main Stage dù Turn đổi tuyến. Usage có tham chiếu mềm tới Conversation/Turn để bảo toàn khi xóa hội thoại.

`user_content_blocks` là nguồn thứ tự hiển thị. Core kiểm tra cấu trúc `TEXT`/`QUOTE_REF`, liên kết Quote trong Turn và lưu Turn cùng các snapshot trong một transaction. `queued_input` chỉ lưu đầu vào cần cho job và thông tin precheck đã xác thực. Core xóa trường này khi chuyển terminal. Raw model steps thuộc `continuity_turn_entries`, tách khỏi log và SSE. UI dùng bản Turn chuẩn khi reload và đọc cursor theo `ai_request_events`. Các TTL và chiến lược backfill production tiếp tục theo A-11.

### Claim và cấp event ID

```sql
WITH next_request AS (
    SELECT id
    FROM contextflow.ai_requests
    WHERE status = 'ACCEPTED'
    ORDER BY created_at, id
    FOR UPDATE SKIP LOCKED
    LIMIT 1
)
UPDATE contextflow.ai_requests AS r
SET status = 'IN_PROGRESS',
    worker_token = :worker_token,
    lease_expires_at = :lease_expires_at
FROM next_request AS n
WHERE r.id = n.id
RETURNING r.*;
```

Dùng named parameters của Spring. Cấp event ID và ghi event trong cùng transaction. Với một batch, tăng `last_event_id` đúng số event ghi, rồi gán thứ tự cho mỗi event. Chuyển terminal phải đặt `finished_at` và xóa `queued_input`, `worker_token`, `lease_expires_at` cùng lúc. Đội triển khai có thể dùng Provider Adapter giả để kiểm tra replay key, hai POST cùng tuyến, hai tuyến khác nhau, mất quyền và cancel cạnh tranh với commit.

## 9. Hợp đồng JSON nội bộ Core ↔ FastAPI

Core gọi API nội bộ qua HTTPS xác thực danh tính dịch vụ. API Key Provider chỉ được chuyển theo request qua header nội bộ `X-Provider-Credential` đã cấu hình redaction, tách khỏi `Authorization` dùng cho danh tính dịch vụ. Payload/headers nhạy cảm không được ghi vào exception, trace, access log hay error response. FastAPI giữ khóa trong request scope và không truy cập PostgreSQL. Hai ID truy vết đi qua ranh giới là `correlation_id` và `provider_call_id`.

### Chat streaming

`POST /internal/v1/ai/streams` nhận `application/json`, trả `text/event-stream` theo event nội bộ. `api_version` trong ví dụ là ứng viên của PoC. A-11 chốt cách Provider Adapter ánh xạ A/C/E và nội dung D sang wire format Gemini sau khi có bằng chứng.

```json
{
  "correlation_id": "64254ba2-ba13-4a15-af4b-8e262140d080",
  "provider_call_id": "3643b37c-759a-4528-a0ab-154fee948a68",
  "task_type": "CHAT_MAIN",
  "provider_options": {
    "model": "gemini-3.8-flash",
    "api_interface": "INTERACTIONS",
    "api_version": "v1beta",
    "store": false,
    "stream": true
  },
  "prompt": {
    "platform_policy": "Chỉ trả lời dựa trên thông tin được phép.",
    "current_user_request": {
      "content_blocks": [
        { "type": "TEXT", "text": "Giải thích " },
        { "type": "QUOTE_REF", "quote_ref_id": "q1" },
        { "type": "TEXT", "text": " bằng một câu." }
      ]
    },
    "intelligence_context": [],
    "knowledge_and_evidence": {
      "history": [],
      "knowledge_base": [],
      "source_of_truth": [],
      "explicit_references": [
        { "kind": "QUOTE", "id": "q1", "snapshot_text": "Nội dung minh họa." }
      ]
    },
    "response_instructions": {
      "intent_context": "EXPLAIN",
      "evidence_sufficiency": "SUFFICIENT",
      "retrieval_status": "COMPLETE"
    },
    "continuity": []
  }
}
```

`quote_ref_id` là ID cục bộ trong envelope, được map từ tham chiếu của Turn tại Core. Với `continuity[]`, mỗi phần tử chứa các text block nguyên văn theo thứ tự, `historical_quotes` của đúng Turn, và `native_output_steps` nguyên thứ tự. Core cấp định danh cục bộ cho các tham chiếu dùng trong envelope. Adapter bảo toàn ranh giới B/D khỏi `system_instruction` và giữ các Quote ở khối riêng.

| Nội bộ                | Trường bổ sung                                                                    | Xử lý tại Core                                                                                        |
| --------------------- | --------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------- |
| `provider.dispatched` | `occurred_at` và ID Provider nếu biết                                             | Tạo Usage Record idempotent khi có bằng chứng dispatch. Lỗi local trước khi gửi không phát event này. |
| `assistant.delta`     | `text`                                                                            | Gộp theo mục 2.3, sau đó ghi/phát event công khai.                                                    |
| `provider.completed`  | `assistant_text`, `native_output_steps`, `finish_reason`, `usage_status`, `usage` | Core kiểm tra worker/epoch/state trước commit. Terminal nội bộ xuất hiện tối đa một lần.              |
| `provider.failed`     | `error_code`, `retryable`, `usage_status` và `usage` nếu có                       | Ghi lỗi đã chuẩn hóa và usage thực tế nếu Call đã dispatch. Bỏ steps dở dang.                         |

Mọi event mang hai ID truy vết. `usage` chỉ chứa trường số thực tế do Provider trả. Mất kênh mà chưa có tín hiệu terminal là thất bại nội bộ, không được tổng hợp steps dở dang thành output hợp lệ. Nếu không xác minh được Dispatch, ghi bất định trong vận hành theo 030G. Data secret và raw Provider error không được phản ánh ra Browser.

### Query Embedding và KB Chunk Embedding

`POST /internal/v1/ai/embeddings` dùng cùng cơ chế xác thực. Core chọn Platform Credential, gửi `task_type` nội bộ và văn bản đã chuẩn bị. Với Gemini Embedding 2, `task_type` nội bộ chọn tiền tố đầu vào, không chuyển thành field `task_type` trong Gemini SDK. Dùng `output_dimensionality=1536` và cùng cấu hình/version cho hai phía query/chunk.

```json
{
  "correlation_id": "64254ba2-ba13-4a15-af4b-8e262140d080",
  "provider_call_id": "935185b3-77fe-489a-8df3-b948541f9f21",
  "task_type": "QUERY_EMBEDDING",
  "model": "gemini-embedding-2",
  "output_dimensionality": 1536,
  "text": "Cách gợi ý chuyển chặng?"
}
```

Response thành công `200` có cùng hai ID, `occurred_at`, `model`, `dimensions: 1536` và `vector` là mảng 1.536 số hữu hạn đúng thứ tự. Có thể kèm `usage_status` và `usage`. FastAPI kiểm tra kích thước trước khi trả. Core kiểm tra lại kích thước, quyền, nguồn và Index Generation trước khi ghi. Lỗi nội bộ trả mã ứng dụng, trạng thái dispatch, điều kiện có thể thử lại và metadata Provider đã chuẩn hóa. Core sở hữu retry và không fallback chéo Credential. [Gemini Embeddings](https://ai.google.dev/gemini-api/docs/embeddings)
