# ContextFlow V6 — Master Decision Notes

**Phiên bản:** 4.1.1  
**Ngày cập nhật:** 24/11/2026  
**Trạng thái:** Người dùng phê chuẩn CF-DEC-040–042 và CF-DEC-044–051 sau hiệu chỉnh V4.1.1. Nhánh CF-DEC-040–051 ở trạng thái `CONFIRMED`, gồm CF-DEC-043 đã được xác nhận từ V4.0.8.  
**Phạm vi:** Các quyết định của ContextFlow V6, các vấn đề đã giải quyết và các cổng kỹ thuật/tài liệu/tuân thủ còn mở.

**Cổng theo dõi:** PoC Gate CF-DEC-038 `PENDING`. CF-SRS-V6 ở trạng thái `ALIGNED (Rev 1.2)`. CF-OPEN-030 (030A/B/D/E/F/G) và CF-OPEN-031 (031A–031E) `OPEN` ở A-11. CF-OPEN-033 `OPEN`, phải đóng trước public release và không chặn A-11.

**Ghi chú truy vết phiên bản:** Nhánh hiện hành kế thừa theo thứ tự **V4.0.6 → V4.0.8 → V4.0.9 → V4.1.0 → V4.1.1**. V4.0.6 là baseline của nhánh tám quyết định riêng CF-DEC-040–047. V4.0.8 xác nhận CF-DEC-043, V4.0.9 hiệu chỉnh baseline, V4.1.0 xử lý bốn vấn đề mở bằng CF-DEC-048–051, và V4.1.1 ghi nhận phê chuẩn sau hiệu chỉnh. Tệp V4.0.7 gộp cũ có mapping CF-DEC-040–042 riêng và được lưu trong lịch sử.

**Mục lục**

- [1. Mục đích và nguyên tắc sử dụng](#1-mục-đích-và-nguyên-tắc-sử-dụng)
- [2. Baseline V6 và đồng bộ quyết định](#2-baseline-v6-và-đồng-bộ-quyết-định)
- [3. Sổ đăng ký quyết định](#3-sổ-đăng-ký-quyết-định)
- [4. Quyết định đã xác nhận](#4-quyết-định-đã-xác-nhận)
- [5. Các quyết định đã xác nhận — CF-DEC-011 và CF-DEC-012](#5-các-quyết-định-đã-xác-nhận--cf-dec-011-và-cf-dec-012)
- [6. Vấn đề đã giải quyết — CF-OPEN-020](#6-vấn-đề-đã-giải-quyết--cf-open-020)
- [7. Quyết định đã xác nhận — CF-DEC-014](#7-quyết-định-đã-xác-nhận--cf-dec-014)
- [8. Vấn đề đã giải quyết — CF-OPEN-021](#8-vấn-đề-đã-giải-quyết--cf-open-021)
- [9. Vấn đề đã giải quyết — CF-OPEN-022](#9-vấn-đề-đã-giải-quyết--cf-open-022)
- [10. Quyết định đã xác nhận — CF-DEC-017](#10-quyết-định-đã-xác-nhận--cf-dec-017)
- [11. Quyết định A-08/A-09 — Kiến trúc truy xuất và đánh giá căn cứ](#11-quyết-định-a-08a-09--kiến-trúc-truy-xuất-và-đánh-giá-căn-cứ)
- [12. Quyết định A-10 — Biên dịch ngữ cảnh và xây dựng Prompt](#12-quyết-định-a-10--biên-dịch-ngữ-cảnh-và-xây-dựng-prompt)
- [13. Nhóm CF-OPEN-006 — Model, API/SDK và Credential Routing](#13-nhóm-cf-open-006--model-apisdk-và-credential-routing)
- [14. Nhánh CF-DEC-040–051 và rà soát tác động xuyên quyết định](#14-nhánh-cf-dec-040051-và-rà-soát-tác-động-xuyên-quyết-định)
- [15. Sổ đăng ký vấn đề còn mở và phần chuyển tiếp A-11](#15-sổ-đăng-ký-vấn-đề-còn-mở-và-phần-chuyển-tiếp-a-11)
- [16. Trạng thái xử lý các quyết định](#16-trạng-thái-xử-lý-các-quyết-định)
- [17. Lịch sử phiên bản](#17-lịch-sử-phiên-bản)
- [18. Quy tắc cập nhật tài liệu](#18-quy-tắc-cập-nhật-tài-liệu)

---

## 1. Mục đích và nguyên tắc sử dụng

Tài liệu này là sổ ghi nhận quyết định tập trung của ContextFlow. Theo quy trình thông thường, trợ lý đưa ra phương án để người dùng lựa chọn. Khi có ủy quyền rõ ràng, trợ lý có thể chọn phương án và ghi `ASSISTANT-SELECTED` đến khi người dùng phê chuẩn.

Trong V4.1.0, nhãn lịch sử `ASSISTANT-SELECTED` ghi nhận lựa chọn đã thực hiện theo ủy quyền. Trong V4.1.1, việc người dùng phê chuẩn sau hiệu chỉnh được ghi `CONFIRMED`. `OPEN` và `PENDING` của các gói A-11, PoC Gate, compliance review và đồng bộ SRS được theo dõi độc lập.

### 1.1. Thứ tự ưu tiên nguồn

1. **BranOS-00-0 / CF-SRS-V6:** nguồn chuẩn về phạm vi, yêu cầu chức năng và quy tắc nghiệp vụ của V6.
2. **Các quyết định được người dùng xác nhận trong Master Decision Notes:** bổ sung hoặc làm rõ những điểm V6 để mở. Thay đổi có ảnh hưởng đến SRS được ghi nhận tại Mục 2.2.
3. **BranOS-00-1 và các tài liệu chuyên biệt:** diễn giải hoặc phân rã nội dung theo phạm vi từng trang.
4. **V4, V5 và Change Proposal:** tài liệu tham khảo về lịch sử hoặc hình thức.

Khi một quyết định mới thay đổi hành vi trong CF-SRS-V6, ghi rõ phần tài liệu nguồn cần cập nhật và đồng bộ tài liệu chuẩn theo quy trình. Bản ghi xác nhận gốc giữ nguyên văn. Ghi chú hiệu chỉnh có truy vết chỉ rõ quyết định hoặc chính sách được xác nhận sau đó và áp dụng cho V4.1.1.

### 1.2. Trạng thái

| Trạng thái                      | Ý nghĩa                                                                                                  |
| ------------------------------- | -------------------------------------------------------------------------------------------------------- |
| `CONFIRMED`                     | Người dùng đã lựa chọn hoặc phê chuẩn rõ ràng.                                                           |
| `ASSISTANT-SELECTED`            | Trợ lý đã chọn phương án theo ủy quyền cụ thể. Cần phê chuẩn của người dùng để chuyển thành `CONFIRMED`. |
| `PROPOSED`                      | Phương án còn ở mức đề xuất.                                                                             |
| `OPEN`                          | Vấn đề, gói thiết kế kỹ thuật hoặc cổng tuân thủ còn cần xử lý.                                          |
| `RESOLVED`                      | Vấn đề được giải quyết bằng quyết định có mã CF-DEC tương ứng.                                           |
| `RESOLVED — ASSISTANT-SELECTED` | Nhãn lịch sử cho vấn đề đã có phương án do trợ lý chọn, còn chờ người dùng phê chuẩn.                    |
| `DEFERRED`                      | Phạm vi được chuyển sang giai đoạn khác. `DEFERRED — Post-V6` ghi nhận hoãn sau V6.                      |
| `PENDING`                       | Cổng, xác minh hoặc đợt đồng bộ đang chờ hoàn tất.                                                       |
| `PASS`                          | Cổng đã có bằng chứng xác minh đạt yêu cầu.                                                              |
| `ALIGNED`                       | Quyết định đã được phản ánh trong phiên bản SRS ghi kèm.                                                 |
| `REQUIRED — PENDING`            | Cần cập nhật SRS và đang chờ thực hiện. Mục 2.2 ghi kết quả đồng bộ hiện hành.                           |

---

## 2. Baseline V6 và đồng bộ quyết định

### 2.1. Baseline V6 theo tài liệu chuẩn

Các nội dung dưới đây mô tả baseline chức năng cần bảo toàn. Master Decision Notes không tự thay thế BranOS-00-0 / CF-SRS-V6; khi có khác biệt, áp dụng thứ tự ưu tiên nguồn tại Mục 1.1 và thực hiện đồng bộ tài liệu chuẩn theo quy trình.

- V6 triển khai chat văn bản với Gemini, cấu trúc hội thoại hai tầng, ngữ cảnh ba lớp, Project Knowledge Base, Source of Truth, tra cứu, xuất dữ liệu và quản trị.
- Platform RAG và tải tài liệu chuyển sang giai đoạn sau. AST, phân tích mã nguồn, tích hợp IDE/GitHub/Confluence và môi trường chạy mã nằm ngoài phạm vi V6.
- Một Project có nhiều Conversation. Mỗi Conversation có lịch sử riêng và bắt đầu từ Main 1; một Conversation có thể có nhiều Main Stage.
- Main và Sub-Branch cùng truy xuất Project Knowledge Base và Source of Truth của Project theo quyền.
- Main tự động đưa Turn còn thuộc Main vào Project Knowledge Base. Sub-Branch chỉ đưa nội dung được người dùng chọn và xác nhận vào KB.
- Tách Turn khỏi Main theo Retroactive Branching làm xóa mềm mục KB tương ứng; RAG phải loại mục đó ngay khi thao tác có hiệu lực. Turn vẫn được giữ để truy cập trong Sub-Branch.
- Chỉ người dùng xác nhận mới được ghi hoặc thay đổi quyết định trong Source of Truth.
- Project Knowledge Base và Source of Truth là hai nguồn dữ liệu riêng ở cấp Project. Knowledge Base lưu tri thức, thông tin và căn cứ hình thành từ hội thoại; Source of Truth lưu quyết định chính thức.
- Hai công tắc Personal Intelligence và Project Intelligence độc lập; chúng điều khiển Lớp 1 và Lớp 2, không tắt Project Knowledge Base hoặc Source of Truth thuộc Lớp 3.

### 2.2. Trạng thái đồng bộ quyết định với CF-SRS-V6

CF-SRS-V6 Rev 1.2 (.docx và .md) đã đối chiếu các quyết định hiện hành đến CF-DEC-051. Phụ lục A của SRS ghi vị trí yêu cầu tương ứng. Schema vật lý và tham số vận hành tiếp tục được quản lý theo CF-OPEN.

| Nhóm quyết định | Nội dung đã đối chiếu                                                                                                                                                                                                                 | Vị trí trong CF-SRS-V6                                                                     | Trạng thái          |
| --------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------ | ------------------- |
| CF-DEC-000–009  | Governance, phạm vi V6, Gemini/Provider, Context Box, cấu trúc Project → Conversation → Main Stage, Main/Sub-Branch, Project KB/SoT dùng chung và cách ly Project.                                                                    | Mục a), b), USR-01–USR-14, Mục d) và e).                                                   | `ALIGNED`           |
| CF-DEC-010–017  | Xóa Main Stage/Conversation, cô đọng và xác nhận tri thức, xóa mềm KB gốc, loại bỏ Genesis Block, tombstone, hủy quy trình xóa và xóa Project bất đồng bộ.                                                                            | USR-02A–02C, USR-09, Mục d), Mục e) và mô hình dữ liệu.                                    | `ALIGNED`           |
| CF-DEC-018–022  | Hybrid Retrieval, Gemini Embedding 2 1.536 chiều, chunk theo cấu trúc/ý nghĩa, Transactional Outbox/Background Worker và Full-Text Search tiếng Việt.                                                                                 | Mục d) về truy xuất Project KB và Mục e) về công nghệ, luồng dữ liệu.                      | `ALIGNED`           |
| CF-DEC-023–028  | Vector/Full-Text Search song song, Exact Lookup, candidate/RRF/Final Ranker, trạng thái SoT, Relevance Gate/Evidence Sufficiency và Intent Context.                                                                                   | Mục d) về truy xuất Project KB và Source of Truth.                                         | `ALIGNED`           |
| CF-DEC-029–031  | Structured Context Package, Instruction Precedence/Source Authority và Conversation History theo tuyến Main tổ tiên.                                                                                                                  | Mục d) về Structured Context Package/Prompt và Mục e) về luồng sinh phản hồi.              | `ALIGNED`           |
| CF-DEC-032–036  | Project Rule MANDATORY/OVERRIDABLE, @Main, Quote-to-Prompt/Promote, Prompt A–E, xử lý xung đột và tách chỉ dẫn/dữ liệu.                                                                                                               | USR-04, USR-12, Mục d) về Prompt và Explicit Reference, Mục e).                            | `ALIGNED`           |
| CF-DEC-037      | Model sinh văn bản mặc định `gemini-3.8-flash`, cấu hình theo Task Type, kiểm soát 429, fallback tường minh và disclosure Free Tier.                                                                                                  | ADM-02/03/05, Mục e) và Phụ lục B.                                                         | `ALIGNED (Rev 1.2)` |
| CF-DEC-038      | Interactions API + `google-genai`, Stateless `store=false`, native step replay, Client Factory theo request, Chat streaming, Token Usage và compatibility mode. Mục 11 tiếp tục để ngỏ vị trí vật lý Context Compiler/Prompt Builder. | Mục d)/e), mô hình dữ liệu continuity, Phụ lục A/B.                                        | `ALIGNED (Rev 1.2)` |
| CF-DEC-039      | Strict Credential Ownership, User Credential cho Chat, Platform Credential cho Embedding và tác vụ AI được phép, tách model/credential routing, quota/tier theo Google Cloud Project và vòng đời khóa.                                | USR-15, ADM-02/03/05, Mục d)/e), mô hình dữ liệu và Phụ lục B.                             | `ALIGNED (Rev 1.2)` |
| CF-DEC-040–042  | Allowlist continuity, Dynamic Context Isolation, epoch/purge, phân loại lỗi Embedding và Core độc quyền PostgreSQL.                                                                                                                   | USR-02A/06/09, Mục d)/e), mô hình dữ liệu Turn/epoch/Outbox/Index Generation, Phụ lục A/B. | `ALIGNED (Rev 1.2)` |
| CF-DEC-043      | Core sở hữu Usage Attribution, tối thiểu hóa metadata gửi FastAPI, snapshot Credential Tier và vòng đời/idempotency theo Provider Call.                                                                                               | ADM-07, Mục e), mô hình dữ liệu Usage Record và bộ đếm hạn mức tài khoản.                  | `ALIGNED (Rev 1.2)` |
| CF-DEC-044–047  | Effective Privacy Tier, vòng đời Credential, Retrieval Degradation, Cherry-pick/AI Condense và tác vụ AI của Chapter.                                                                                                                 | USR-07/11/13/15, ADM-02/03/05, Mục d)/e), mô hình dữ liệu và Phụ lục A/B.                  | `ALIGNED (Rev 1.2)` |
| CF-DEC-048–051  | Hoãn Context Condensation, Chapter Summary/Rollover, abort/skip khi xóa Main Stage, API/SSE và Export.                                                                                                                                | USR-02A/11/13/14, Mục d)/e), mô hình dữ liệu và Phụ lục A/B.                               | `ALIGNED (Rev 1.2)` |

**Phạm vi đã đồng bộ vào CF-SRS-V6 Rev 1.2**

- Thêm **USR-15** cho User Credential. Cập nhật **USR-02A/07/11/13/14** theo các chính sách đã phê chuẩn về xóa Main Stage, Sub-Branch, Chapter, chỉ báo ngữ cảnh và Export.
- Cập nhật **ADM-02/03/05** về Credential, model và tác vụ AI. Bỏ mô tả V4 dùng LLM để “điều hướng truy xuất”. Intent Resolution, Full-Text Search, Exact Lookup, RRF và Final Ranking là các bước nội bộ. **ADM-07** và mô hình dữ liệu phải phân biệt bộ đếm hạn mức với Usage Record chi tiết.
- Sửa mâu thuẫn về vị trí thành phần của Rev 1.1 tại **Mục d)/e)**. Core Backend là thành phần duy nhất truy cập PostgreSQL. FastAPI stateless theo request và thực thi Provider Call. Vị trí vật lý Context Compiler/Prompt Builder tiếp tục thuộc A-11 theo CF-DEC-038 mục 11.
- Cập nhật **mô hình dữ liệu** và **Phụ lục A/B** theo ma trận, gồm Credential, attribution, continuity epochs/steps, Embedding recovery, hợp đồng API/SSE và Export.

**Đồng bộ SRS:** `ALIGNED (Rev 1.2)` ở mức yêu cầu/chính sách trong hai bản .docx và .md, theo Phụ lục A.  
**PoC Gate CF-DEC-038:** `PENDING`. Việc pin SDK/API version và hạng mục triển khai phụ thuộc PoC chờ bằng chứng kiểm thử.  
**Theo dõi riêng:** CF-OPEN-030/031 `OPEN` ở A-11. CF-OPEN-033 `OPEN` trước public release.

---

## 3. Sổ đăng ký quyết định

| ID         | Quyết định                                                                                                                                                                                                                                                                                                       | Nhóm                                                | Trạng thái | Ngày       |
| ---------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------- | ---------- | ---------- |
| CF-DEC-000 | Phân tích, lựa chọn và ghi nhận theo từng quyết định nhỏ                                                                                                                                                                                                                                                         | Governance                                          | CONFIRMED  | 23/11/2026 |
| CF-DEC-001 | BranOS-00-0 / CF-SRS-V6 là nguồn chuẩn; V4 chỉ tham khảo hình thức                                                                                                                                                                                                                                               | Governance                                          | CONFIRMED  | 23/11/2026 |
| CF-DEC-002 | Phạm vi V6 tập trung chat văn bản và Project Knowledge Base hình thành từ hội thoại; Platform RAG/tải tài liệu để giai đoạn sau; AST và tác vụ code ngoài phạm vi                                                                                                                                                | Product                                             | CONFIRMED  | 23/11/2026 |
| CF-DEC-003 | Personal Intelligence và Project Intelligence là hai nguồn cấu hình độc lập; không mặc định Personal Intelligence phải có một Personal RAG riêng                                                                                                                                                                 | Context                                             | CONFIRMED  | 23/11/2026 |
| CF-DEC-004 | V6 triển khai Gemini; kiến trúc có thể mở rộng Provider. Admin quản lý khóa nền tảng, User quản lý khóa Gemini dùng sinh phản hồi chat                                                                                                                                                                           | AI/Integration                                      | CONFIRMED  | 23/11/2026 |
| CF-DEC-005 | Không sử dụng danh mục Decision Key/Domain Enum đóng để bao quát mọi chủ đề hội thoại                                                                                                                                                                                                                            | Domain/Data                                         | CONFIRMED  | 23/11/2026 |
| CF-DEC-006 | Context Box là cơ chế điều hướng đến nguồn hội thoại, không phải kho tri thức và không tự động nạp nội dung vào prompt                                                                                                                                                                                           | Product/Context                                     | CONFIRMED  | 23/11/2026 |
| CF-DEC-007 | Main và Sub-Branch cùng truy xuất Project Knowledge Base/Source of Truth; nội dung Sub-Branch chưa được người dùng gộp không tự động trở thành tri thức chung                                                                                                                                                    | Product/Memory                                      | CONFIRMED  | 23/11/2026 |
| CF-DEC-008 | Dùng một PostgreSQL chung; cách ly dữ liệu Project bằng `project_id` và kiểm soát quyền tại Core Backend                                                                                                                                                                                                         | Data/Architecture                                   | CONFIRMED  | 23/11/2026 |
| CF-DEC-009 | Giữ cấu trúc Project → Conversation → Main Stage                                                                                                                                                                                                                                                                 | Product/Domain                                      | CONFIRMED  | 23/11/2026 |
| CF-DEC-010 | Cho phép xóa riêng Main Stage sau khi khóa và cô đọng tri thức; bản cô đọng độc lập được giữ trong Project Knowledge Base sau khi xóa Main Stage                                                                                                                                                                 | Lifecycle/Memory                                    | CONFIRMED  | 23/11/2026 |
| CF-DEC-011 | Cho phép xóa Conversation sau khi khóa các Main Stage, cô đọng riêng từng Main Stage và lưu các bản ghi nhớ được User xác nhận thành tri thức độc lập                                                                                                                                                            | Lifecycle/Memory                                    | CONFIRMED  | 23/11/2026 |
| CF-DEC-012 | Project Knowledge Base dùng chung trong toàn Project; Main/Conversation chỉ là nguồn gốc tri thức, còn Source of Truth là nguồn chính thức duy nhất xác định quyết định hiện hành                                                                                                                                | Context/Data                                        | CONFIRMED  | 23/11/2026 |
| CF-DEC-013 | Khi xóa Main Stage/Conversation, tạo và xác nhận bộ tri thức độc lập, sau đó xóa mềm các mục KB gốc; tri thức đã giữ lại tiếp tục dùng chung toàn Project                                                                                                                                                        | Lifecycle/Memory                                    | CONFIRMED  | 23/11/2026 |
| CF-DEC-014 | Loại bỏ Genesis Block; Rollover vẫn tạo Main Stage mới và Context Compiler tạo ngữ cảnh từ Conversation History, Project KB và Source of Truth                                                                                                                                                                   | Context/Architecture                                | CONFIRMED  | 23/11/2026 |
| CF-DEC-015 | Khi nguồn hội thoại bị xóa, giữ tombstone tối thiểu để duy trì dấu vết tham chiếu; không giữ nội dung gốc, bảo toàn KB/SoT và nội dung Quote độc lập                                                                                                                                                             | Lifecycle/Navigation                                | CONFIRMED  | 23/11/2026 |
| CF-DEC-016 | Quy trình xóa Conversation xử lý độc lập từng Main Stage; cho phép thử lại/bỏ qua có cảnh báo; hủy toàn bộ thì mở khóa Conversation, giữ tri thức đã xác nhận và lưu thành công                                                                                                                                  | Lifecycle/Recovery                                  | CONFIRMED  | 23/11/2026 |
| CF-DEC-017 | Xóa Project theo phương án A: vô hiệu hóa ngay sau xác nhận và dọn vật lý bất đồng bộ toàn bộ dữ liệu thuộc Project; không hỗ trợ khôi phục                                                                                                                                                                      | Lifecycle/Data                                      | CONFIRMED  | 23/11/2026 |
| CF-DEC-018 | Dùng Hybrid Retrieval cho Project KB: PostgreSQL + pgvector/HNSW + Full-Text Search/GIN, hợp nhất bằng RRF; không dùng Vector Database riêng hoặc Reranker trong V6                                                                                                                                              | Data/Retrieval                                      | CONFIRMED  | 23/11/2026 |
| CF-DEC-019 | Sử dụng Gemini Embedding 2 (`gemini-embedding-2`) với vector đầu ra 1.536 chiều                                                                                                                                                                                                                                  | Data/Retrieval                                      | CONFIRMED  | 23/11/2026 |
| CF-DEC-020 | Chia Knowledge Chunk theo cấu trúc và ý nghĩa hội thoại; chia nhỏ dự phòng theo token khi quá dài; giữ nguyên nội dung gốc và metadata nguồn                                                                                                                                                                     | Data/Retrieval                                      | CONFIRMED  | 23/11/2026 |
| CF-DEC-021 | Tạo/cập nhật Embedding bất đồng bộ bằng PostgreSQL Transactional Outbox và Spring Boot Background Worker; áp dụng idempotency, retry, Index Generation và kiểm tra trạng thái nguồn trước khi lưu vector; không dùng Kafka, RabbitMQ hoặc Redis riêng cho tác vụ này trong V6                                    | Data/Retrieval                                      | CONFIRMED  | 23/11/2026 |
| CF-DEC-022 | PostgreSQL Full-Text Search tiếng Việt dùng `unaccent` + `simple`, GIN, tìm kiếm cụm từ và trường riêng cho mã định danh/thuật ngữ kỹ thuật                                                                                                                                                                      | Data/Retrieval                                      | CONFIRMED  | 23/11/2026 |
| CF-DEC-023 | Luôn chạy song song Vector Search và Full-Text Search; chỉ kích hoạt Exact Lookup bổ trợ khi phát hiện mã định danh hoặc thuật ngữ cần tra cứu chính xác                                                                                                                                                         | Retrieval                                           | CONFIRMED  | 23/11/2026 |
| CF-DEC-024 | Cấu hình candidate khởi đầu cố định: Vector 20, Full-Text 20, Exact Lookup tối đa 10; sau RRF giữ tối đa 20 kết quả; Exact Lookup được bảo toàn thành tập kết quả riêng, chưa mặc định trộn thứ hạng vào RRF                                                                                                     | Retrieval                                           | CONFIRMED  | 23/11/2026 |
| CF-DEC-025 | Bảo toàn Exact Lookup thành tập riêng; hợp nhất với tập RRF bằng bộ xếp hạng cuối dựa trên tín hiệu xác định ở Backend; khử trùng theo định danh Chunk nhưng giữ metadata các nhánh tìm thấy; không dùng LLM rerank trong V6; Source of Truth giữ thẩm quyền quyết định chính thức                               | Retrieval                                           | CONFIRMED  | 23/11/2026 |
| CF-DEC-026 | Source of Truth quản lý trạng thái và quan hệ thay thế của quyết định; mặc định truy xuất quyết định hiện hành, chỉ truy xuất quyết định cũ cho mục đích lịch sử/so sánh/giải thích; Project KB giữ lịch sử thảo luận nhưng không ghi đè SoT                                                                     | Retrieval / Source of Truth                         | CONFIRMED  | 23/11/2026 |
| CF-DEC-027 | Backend áp dụng Relevance Gate và Evidence Sufficiency; hiệu chỉnh ngưỡng bằng bộ dữ liệu đánh giá thực tế; không LLM rerank; SoT được truy xuất riêng theo thẩm quyền; phản hồi theo mức đủ căn cứ, đủ một phần hoặc không đủ căn cứ                                                                            | Retrieval / Answer Grounding                        | CONFIRMED  | 23/11/2026 |
| CF-DEC-028 | Backend nhận diện mục đích bằng tín hiệu rõ ràng trong câu hỏi kết hợp Conversation Context; dùng kết quả để chọn phạm vi truy xuất; không gọi Gemini riêng để phân loại, không dùng Decision Key/Domain Enum đóng; câu hỏi mơ hồ áp dụng phạm vi an toàn và chỉ hỏi lại khi ảnh hưởng đáng kể đến tính đúng đắn | Retrieval / Context                                 | CONFIRMED  | 23/11/2026 |
| CF-DEC-029 | Sử dụng Structured Context Package làm cấu trúc dữ liệu trung gian theo từng lượt gọi AI; các nguồn được tổ chức thành khối riêng, bảo toàn nguồn gốc, phạm vi và trạng thái tương ứng; không tạo kho lưu trữ hoặc bộ nhớ mới                                                                                    | Context / Architecture                              | CONFIRMED  | 23/11/2026 |
| CF-DEC-030 | Tách độc lập Instruction Precedence và Source Authority; xác định thứ tự ưu tiên chỉ dẫn, thẩm quyền theo chức năng của từng nguồn, kiểm tra cấu trúc/metadata tại Backend và giữ độc lập hai công tắc trí thông minh                                                                                            | Context / Governance                                | CONFIRMED  | 23/11/2026 |
| CF-DEC-031 | Chọn Conversation History theo cấu trúc và mức độ liên quan trong cùng tuyến Main tổ tiên; giữ ngữ cảnh Main/Sub-Branch đang hoạt động, loại nguồn không khả dụng/không thuộc tuyến kế thừa, khử trùng với Project KB và giữ KB/SoT độc lập toàn Project                                                         | Context / History                                   | CONFIRMED  | 23/11/2026 |
| CF-DEC-032 | Phân loại và áp dụng Personal/Project Intelligence: Project Rule gồm MANDATORY/OVERRIDABLE; Project Information là thông tin nền theo công tắc tổng; Project Skill có thể ngoại lệ; priority chỉ áp dụng trong cùng nhóm; thay đổi cấu hình qua màn hình có thẩm quyền                                           | Context / Governance                                | CONFIRMED  | 24/11/2026 |
| CF-DEC-033 | `@Main` tham chiếu Main Stage còn khả dụng trong cùng Conversation; yêu cầu chọn rõ Main/Chapter/Turn; giữ metadata thay vì sao chép nội dung; kiểm tra quyền/vòng đời tại thời điểm gửi; đóng gói riêng trong `EXPLICIT_REFERENCE`                                                                              | Context / Explicit Reference                        | CONFIRMED  | 24/11/2026 |
| CF-DEC-034 | Quote-to-Prompt được trích từ nguồn còn khả dụng trong cùng Project; Backend xác thực quyền, phạm vi Project và tính toàn vẹn Quote tại thời điểm gửi; bảo toàn Turn hội thoại đang hoạt động khi khử trùng lặp                                                                                                  | Context / Explicit Reference / Authorization        | CONFIRMED  | 24/11/2026 |
| CF-DEC-035 | Quote Block từ Sub-Branch chưa gộp được giữ nguyên trong Turn nhưng loại khỏi tự động lập chỉ mục KB; Main content thông thường vẫn tự động vào KB; Promote cần xác nhận riêng; hỗ trợ nhiều Quote Block và chuyển thành văn bản thường khi chỉnh sửa                                                            | Context / Explicit Reference / Project KB Lifecycle | CONFIRMED  | 24/11/2026 |
| CF-DEC-036 | Chốt cấu trúc logic Prompt A–E, tích hợp Intent Context/Evidence Sufficiency và xử lý xung đột; Provider Adapter ánh xạ theo API/Provider ở A-11, bảo toàn Instruction Precedence, Source Authority và ranh giới chỉ dẫn/dữ liệu                                                                                 | Context / Prompt / Governance                       | CONFIRMED  | 24/11/2026 |
| CF-DEC-037 | Model sinh văn bản mặc định `gemini-3.8-flash`; cấu hình model theo nhóm tác vụ; kiểm soát 429, fallback tường minh và cảnh báo dữ liệu Free Tier                                                                                                                                                                | AI/Integration                                      | CONFIRMED  | 24/11/2026 |
| CF-DEC-038 | Interactions API + `google-genai`, Stateless `store=false`, native step replay, Client Factory theo request và Token Usage. PoC Gate `PENDING`. Context Condensation theo CF-DEC-048.                                                                                                                            | AI/Integration                                      | CONFIRMED  | 24/11/2026 |
| CF-DEC-039 | Strict Credential Ownership: User Credential chỉ dùng Chat; Platform Credential dùng Project KB Embedding/Condensation theo phạm vi V6; tách Task Model Registry khỏi Credential Resolver; không fallback chéo; quota/tier theo Google Cloud Project; disclosure và vòng đời khóa                                | AI/Integration / Governance                         | CONFIRMED  | 24/11/2026 |
| CF-DEC-040 | Chain riêng theo Main Stage/Sub-Branch, allowlist B/Quote lịch sử/native steps và biên dịch lại ngữ cảnh động mỗi request.                                                                                                                                                                                       | AI/Continuity                                       | CONFIRMED  | 24/11/2026 |
| CF-DEC-041 | Vòng đời epoch và purge khi xóa nguồn, hai epoch độc lập khi tách Turn, xử lý Credential Version và kết quả đến muộn.                                                                                                                                                                                            | AI/Continuity / Lifecycle                           | CONFIRMED  | 24/11/2026 |
| CF-DEC-042 | Core độc quyền PostgreSQL, cả hai tác vụ Embedding qua FastAPI, phân loại hard quota/cấu hình/rate limit và phục hồi Outbox.                                                                                                                                                                                     | AI/Integration / Data Lifecycle                     | CONFIRMED  | 24/11/2026 |
| CF-DEC-043 | AI Usage Attribution Metadata; Core sở hữu Attribution Context/Usage Record, data minimization sang FastAPI, lifecycle và idempotency theo Provider Call                                                                                                                                                         | AI/Integration / Usage Governance                   | CONFIRMED  | 24/11/2026 |
| CF-DEC-044 | Effective Privacy Tier theo mọi Provider Call, disclosure trước dispatch và cảnh báo khi User Paid dùng cùng Platform Free/Unknown.                                                                                                                                                                              | AI/Integration / Privacy                            | CONFIRMED  | 24/11/2026 |
| CF-DEC-045 | Core sở hữu Credential, FastAPI chỉ sử dụng theo request, envelope encryption và xử lý riêng remove/revoke với xoay khóa hợp lệ.                                                                                                                                                                                 | AI/Integration / Credential Security                | CONFIRMED  | 24/11/2026 |
| CF-DEC-046 | Trạng thái suy giảm truy xuất tới Prompt E và UI. Tách chậm đồng bộ Outbox thông thường khỏi thiếu index do blocked/failed/rebuild.                                                                                                                                                                              | Retrieval / Prompt / UI                             | CONFIRMED  | 24/11/2026 |
| CF-DEC-047 | Cherry-pick nguyên văn không gọi AI, AI Condense lưu Note đã duyệt vào KB và ánh xạ tác vụ Chapter sang Platform Credential.                                                                                                                                                                                     | AI/Integration / Project KB                         | CONFIRMED  | 24/11/2026 |
| CF-DEC-048 | Context Condensation DEFERRED — Post-V6. Chốt xử lý vượt ngân sách, Rollover và điều kiện tái sử dụng Chapter Summary.                                                                                                                                                                                           | Context / Prompt                                    | CONFIRMED  | 24/11/2026 |
| CF-DEC-049 | Abort/unlock khi lỗi, từ chối hoặc hủy. User có thể chọn SKIP có cảnh báo trước xác nhận xóa Main Stage độc lập.                                                                                                                                                                                                 | Lifecycle / Recovery                                | CONFIRMED  | 24/11/2026 |
| CF-DEC-050 | API tạo request idempotent và SSE nối lại được. Tách Browser SSE khỏi hủy upstream. SSE có privacy tier và gợi ý Rollover.                                                                                                                                                                                       | API / Integration                                   | CONFIRMED  | 24/11/2026 |
| CF-DEC-051 | Xuất Markdown/JSON tách Project KB và SoT. Chặn Export mới khi Project DELETING, dọn file server và loại Genesis Block.                                                                                                                                                                                          | Export / Data                                       | CONFIRMED  | 24/11/2026 |

---

## 4. Quyết định đã xác nhận

**Ghi chú phạm vi CF-DEC-000–007:** Các quyết định CF-DEC-000–007 đã được xác nhận và được bảo toàn trong Sổ đăng ký quyết định tại Mục 3. Phần nội dung chi tiết theo từng quyết định trong tài liệu hiện hành bắt đầu từ CF-DEC-008; việc không lặp lại toàn văn CF-DEC-000–007 tại Mục 4 không có nghĩa các quyết định này bị loại bỏ, mở lại hoặc mất hiệu lực. Mọi quyết định CF-DEC-008 trở đi phải được hiểu trong phạm vi và các bất biến đã xác nhận tại CF-DEC-000–007.

### CF-DEC-008 — Lưu trữ Project Knowledge Base bằng một PostgreSQL dùng chung

**Trạng thái:** `CONFIRMED`  
**Phương án:** A — Một PostgreSQL dùng chung, cách ly logic bằng Project ID.

#### Nội dung quyết định

1.  Toàn bộ Project trong V6 sử dụng chung một PostgreSQL và chung cấu trúc bảng.
2.  Mọi bản ghi thuộc phạm vi Project phải có `project_id` hoặc quan hệ sở hữu tương đương được kiểm soát rõ ràng.
3.  Core Backend xác định Project từ danh tính và quan hệ sở hữu đã xác thực; không tin `project_id` do client gửi lên nếu chưa kiểm tra quyền.
4.  Mọi thao tác đọc, ghi, cập nhật, xóa, tìm kiếm và truy xuất Knowledge Base/Source of Truth phải giới hạn trong Project được phép.
5.  Các Conversation trong cùng Project được phép truy xuất chung Project Knowledge Base và Source of Truth theo quy tắc V6.
6.  Dữ liệu của Project khác không được đưa vào kết quả RAG, kể cả khi hai Project cùng thuộc một User.
7.  Nếu dùng vector index chung về mặt vật lý, mỗi mục phải có metadata scope đủ để lọc theo Project và trạng thái khả dụng. Kết quả truy xuất phải được kiểm tra quyền/trạng thái trước khi đưa vào prompt.
8.  Không tạo database hoặc schema riêng cho từng Project trong V6.

#### Phương án đã loại

| Phương án                    | Lý do loại                                                                                               |
| ---------------------------- | -------------------------------------------------------------------------------------------------------- |
| Một schema cho mỗi Project   | Tăng độ phức tạp tạo/xóa schema, migration và vận hành mà không tạo lợi ích cần thiết cho V6.            |
| Một database cho mỗi Project | Tăng đáng kể chi phí kết nối, migration, backup, quản trị và đồng bộ; không tương xứng nhu cầu hiện tại. |

#### Ranh giới quyết định

Quyết định này chốt cách tổ chức lưu trữ vật lý ở mức database. Nó **không** chốt embedding model, vector index, thuật toán tìm kiếm, reranking, chunking hoặc schema vật lý chi tiết.

### CF-DEC-009 — Giữ cấu trúc Project → Conversation → Main Stage

**Trạng thái:** `CONFIRMED`  
**Phương án:** A — Giữ nguyên mô hình phân cấp của V6.

#### Nội dung quyết định

1.  Một Project chứa nhiều Conversation.
2.  Mỗi Conversation có lịch sử riêng và bắt đầu bằng Main 1.
3.  Một Conversation chứa một hoặc nhiều Main Stage.
4.  Main Stage chứa Chapter và Turn; Sub-Branch được neo vào một Turn thuộc Main.
5.  Rollover và Macro-Fork tạo các Main Stage tiếp theo hoặc các tuyến Main song song trong cùng Conversation.
6.  Các Conversation trong cùng Project không tự động trộn lịch sử với nhau.
7.  Các Conversation trong cùng Project được truy xuất chung Project Knowledge Base và Source of Truth theo quyền và mức độ liên quan.
8.  Xóa một Conversation là thao tác ở cấp cha, có phạm vi ảnh hưởng đến toàn bộ Main Stage và dữ liệu hội thoại con thuộc Conversation đó. Nó không đồng nghĩa với xóa Project hoặc xóa toàn bộ tri thức Project.

#### Hệ quả kiến trúc

| Thành phần             | Trách nhiệm / hệ quả                                                                              |
| ---------------------- | ------------------------------------------------------------------------------------------------- |
| Project                | Chủ sở hữu các Conversation, Project Knowledge Base và Source of Truth.                           |
| Conversation           | Đơn vị gom nhóm một tuyến công việc có lịch sử độc lập.                                           |
| Main Stage             | Chặng làm việc chính nằm trong đúng một Conversation.                                             |
| Chapter / Turn         | Nội dung và cấu trúc bên trong Main Stage.                                                        |
| Sub-Branch             | Nhánh phụ neo vào Turn Main; không tạo nhánh cấp ba.                                              |
| Core Backend           | Kiểm tra quyền theo chuỗi User → Project → Conversation → Main Stage → Turn/Branch.               |
| AI Service             | Nhận đúng Project và vị trí hội thoại đã được Core xác thực; không tự suy ra quyền từ ID đầu vào. |
| Project Knowledge Base | Dùng chung trong Project; không tạo một KB riêng cho mỗi Conversation.                            |
| Source of Truth        | Dùng chung trong Project; không tạo một SoT riêng cho mỗi Conversation.                           |
| Context Box            | Tham chiếu đến đúng Conversation/Main/Turn/Branch; phải xử lý nguồn không còn khả dụng.           |

#### Các quan hệ logic

```text
User
 └── Project
      ├── Conversation A
      │    ├── Main Stage 1
      │    │    ├── Chapter
      │    │    ├── Turn
      │    │    │    └── Sub-Branch
      │    └── Main Stage 2
      │
      ├── Conversation B
      │    └── Main Stage 1
      │
      ├── Project Knowledge Base
      └── Source of Truth
```

#### Các phương án đã loại

| Phương án                                                   | Lý do loại                                                                                                                      |
| ----------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------- |
| Bỏ Conversation, để Project chứa trực tiếp nhiều Main Stage | Làm mất ranh giới lịch sử giữa các chủ đề công việc; thay đổi mô hình dữ liệu, điều hướng và phạm vi tham chiếu `@Main` của V6. |

### CF-DEC-010 — Xóa riêng Main Stage và bảo toàn tri thức đã cô đọng

**Trạng thái:** `CONFIRMED`  
**Phương án:** A — Cho phép xóa riêng Main Stage, có bước khóa và cô đọng tri thức.

#### Nội dung quyết định

1.  Người dùng được phép xóa riêng một Main Stage trong Conversation.
2.  Trước khi xóa, Main Stage phải được khóa và chuyển sang chế độ chỉ đọc.
3.  Gemini thực hiện cô đọng, chắt lọc tri thức hữu ích của Main Stage để tạo bản ghi nhớ mới trong Project Knowledge Base.
4.  Bản cô đọng phải được xem xét và xác nhận lưu theo luồng người dùng đã đồng ý; AI không tự ý sửa Source of Truth.
5.  Source of Truth và các quyết định đã được người dùng xác nhận tiếp tục giữ nguyên khi Main Stage bị khóa hoặc xóa.
6.  Bản ghi nhớ đã được lưu độc lập trong Project Knowledge Base tiếp tục tồn tại sau khi Main Stage nguồn bị xóa.
7.  Các Conversation khác trong cùng Project có thể truy xuất bản ghi nhớ độc lập này khi phù hợp.
8.  Bản ghi nhớ cô đọng không tự động trở thành quyết định chính thức và không được ghi đè Source of Truth.
9.  Bản ghi nhớ phải giữ thông tin nguồn gốc đủ để nhận biết nó được cô đọng từ Main Stage nào.

#### Phạm vi chưa được quyết định bởi CF-DEC-010

- Xóa mềm hay xóa cứng bản ghi Main Stage và các bản ghi con.
- Xử lý chi tiết các mục Knowledge Base nguyên gốc sau khi đã tạo bản cô đọng: giữ ở trạng thái lưu trữ, xóa mềm hay áp dụng cách khác.
- Xử lý tham chiếu từ Main Stage khác và Context Box khi nguồn Main Stage bị xóa; Genesis Block không thuộc V6 theo CF-DEC-014.
- Cách xử lý khi Gemini cô đọng thất bại hoặc người dùng không chấp nhận bản cô đọng.

Các nội dung trên phải được chốt trong thiết kế vòng đời dữ liệu; không được tự suy diễn từ quyết định cho phép xóa Main Stage.

---

## 5. Các quyết định đã xác nhận — CF-DEC-011 và CF-DEC-012

### CF-DEC-011 — Xóa Conversation sau khi bảo toàn tri thức

**Trạng thái:** `CONFIRMED`  
**Phương án:** A — Khóa Conversation, cô đọng riêng từng Main Stage, lưu các bản ghi nhớ được người dùng xác nhận rồi xóa Conversation.  
**Giải quyết:** `CF-OPEN-019`  
**Ngày xác nhận:** 23/11/2026

#### 5.1. Nội dung quyết định

1.  Người dùng được phép yêu cầu xóa một Conversation.
2.  Trước khi thực hiện, hệ thống hiển thị phạm vi dữ liệu bị ảnh hưởng, tối thiểu gồm Conversation, các Main Stage, Chapter, Turn, Sub-Branch và các tham chiếu liên quan.
3.  Các Main Stage thuộc Conversation được khóa và chuyển sang chế độ chỉ đọc trong quá trình chuẩn bị xóa.
4.  Gemini cô đọng riêng từng Main Stage thành bản dự thảo riêng. Không gộp nội dung của tất cả Main Stage thành một bản duy nhất ngay từ đầu.
5.  Người dùng được xem, chỉnh sửa và xác nhận những bản ghi nhớ muốn giữ.
6.  Chỉ bản ghi nhớ đã được người dùng xác nhận mới được lưu thành mục tri thức độc lập trong Project Knowledge Base.
7.  Các mục Project Knowledge Base đã được gộp độc lập từ Sub-Branch trước đó tiếp tục được giữ nếu còn khả dụng.
8.  Sub-Branch chưa được gộp không tự động trở thành tri thức chung. Người dùng có thể chọn nội dung cần gộp trước khi hoàn tất thao tác xóa.
9.  Source of Truth và các quyết định đã được người dùng xác nhận tiếp tục được giữ. Việc xóa Conversation không tự động xóa hoặc thay đổi quyết định.
10. Nếu căn cứ của một quyết định không còn truy xuất được sau khi xóa nguồn, hệ thống phải thể hiện trạng thái căn cứ không còn khả dụng; không tự động thu hồi quyết định.
11. Sau khi hoàn tất các bước xác nhận, Conversation cùng cây hội thoại con thuộc nó được loại khỏi không gian làm việc thông thường.
12. Project, các Conversation khác, Project Knowledge Base ở cấp kho, các mục đã được gộp độc lập từ Sub-Branch và các bản ghi nhớ đã xác nhận không bị xóa dây chuyền theo Conversation. Trạng thái các mục KB gốc tự động tạo từ Turn Main được xử lý riêng theo CF-OPEN-020.

#### 5.2. Ranh giới dữ liệu

| Dữ liệu                                          | Hành vi theo CF-DEC-011                                                                             |
| ------------------------------------------------ | --------------------------------------------------------------------------------------------------- |
| Conversation                                     | Bị xóa khỏi không gian làm việc sau khi hoàn tất quy trình xác nhận.                                |
| Main Stage thuộc Conversation                    | Được khóa trong giai đoạn chuẩn bị; sau đó bị xóa cùng Conversation.                                |
| Chapter, Turn và Sub-Branch                      | Thuộc cây hội thoại bị xóa; không tự động chuyển thành tri thức Project.                            |
| Bản ghi nhớ được Gemini cô đọng và User xác nhận | Được lưu độc lập trong Project Knowledge Base và tiếp tục khả dụng theo quyền.                      |
| Mục Sub-Branch đã gộp trước đó                   | Tiếp tục được giữ nếu còn khả dụng trong Project Knowledge Base.                                    |
| Nội dung Sub-Branch chưa gộp                     | Không tự động được giữ; chỉ nội dung được User chọn và xác nhận gộp mới trở thành tri thức độc lập. |
| Source of Truth                                  | Tiếp tục được giữ; không bị xóa hoặc thay đổi chỉ vì nguồn hội thoại bị xóa.                        |
| Căn cứ của Source of Truth                       | Nếu nguồn không còn khả dụng, phải thể hiện tình trạng đó; không tự thu hồi quyết định.             |
| Project và Conversation khác                     | Không bị ảnh hưởng.                                                                                 |

#### 5.3. Hệ quả kiến trúc

| Thành phần                         | Hệ quả                                                                                                                                   |
| ---------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------- |
| Web Workspace                      | Có luồng xem trước tác động, khóa nội dung, xem/chỉnh sửa bản cô đọng và xác nhận xóa.                                                   |
| Core Backend                       | Kiểm tra quyền sở hữu; xác định toàn bộ cây dữ liệu; điều phối trạng thái khóa, lưu bản ghi nhớ và xóa Conversation.                     |
| AI Service                         | Nhận yêu cầu cô đọng theo từng Main Stage; không tự ghi Project Knowledge Base hoặc Source of Truth nếu chưa có xác nhận hợp lệ từ Core. |
| PostgreSQL                         | Phải phân biệt dữ liệu hội thoại thuộc Conversation với mục Project Knowledge Base đã được lưu độc lập.                                  |
| Project Knowledge Base             | Tiếp nhận bản ghi nhớ được xác nhận; không được phụ thuộc vòng đời vào Conversation nguồn sau khi đã lưu độc lập.                        |
| Source of Truth                    | Giữ nguyên quyết định; quản lý trạng thái căn cứ riêng với trạng thái quyết định.                                                        |
| Context Box / tham chiếu hội thoại | Các tham chiếu đến nguồn bị xóa phải được xử lý theo quyết định riêng về tham chiếu nguồn không còn khả dụng.                            |

#### 5.4. Những nội dung CF-DEC-011 chưa tự quyết định

- Xóa mềm hay xóa vật lý Conversation và các bản ghi con.
- Vòng đời các mục Knowledge Base nguyên gốc được tự động tạo từ Turn Main sau khi bản cô đọng mới được lưu.
- Cách xử lý Context Box và tham chiếu đến Main Stage/Conversation đã xóa; Genesis Block đã bị loại khỏi V6 theo CF-DEC-014.
- Hành vi khi Gemini thất bại, bản cô đọng bị từ chối hoặc người dùng hủy giữa quy trình.
- Có cho phép bỏ qua một Main Stage không tạo được bản cô đọng và vẫn tiếp tục xóa Conversation hay không.

Các nội dung này được tách thành vấn đề mở ở các mục tiếp theo. Không suy diễn chúng thành hành vi đã xác nhận.

---

### CF-DEC-012 — Project Knowledge Base dùng chung và Source of Truth là nguồn quyết định chính thức duy nhất

**Trạng thái:** `CONFIRMED`  
**Nhóm:** Context / Data / Retrieval  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  Mỗi Project có một Project Knowledge Base dùng chung cho tất cả Conversation và Main Stage thuộc Project đó.
2.  Không tạo Project Knowledge Base hoặc RAG riêng cho từng Conversation hay Main Stage.
3.  Mọi mục tri thức còn khả dụng thuộc Project đều có thể được xem xét trong truy xuất cho bất kỳ Conversation nào trong cùng Project, nếu nội dung liên quan đến câu hỏi hiện tại.
4.  Conversation và Main Stage là nguồn hình thành tri thức, không phải ranh giới giới hạn phạm vi truy xuất.
5.  Mỗi mục tri thức cần giữ thông tin nguồn gốc phù hợp để truy vết về Conversation, Main Stage, Turn hoặc thao tác cô đọng đã tạo ra nó. Metadata nguồn gốc không tự động giới hạn khả năng truy xuất trong Project.
6.  Conversation hiện tại cung cấp ngữ cảnh chủ đề và tình huống; nó giúp xếp mức độ liên quan, nhưng không được dùng để loại bỏ mặc định tri thức liên quan đến Conversation khác trong cùng Project.
7.  Project Knowledge Base lưu thông tin, tri thức, căn cứ và nội dung hình thành từ hội thoại. Nội dung trong KB có thể bao gồm đề xuất, phương án từng thảo luận, thông tin cũ và nội dung tham khảo; bản thân một mục KB không tự trở thành quyết định chính thức.
8.  Source of Truth là nguồn chính thức duy nhất để xác định quyết định nào của Project đang có hiệu lực. Chỉ quyết định được người dùng xác nhận mới được ghi nhận hoặc thay đổi trong Source of Truth.
9.  Khi nội dung KB khác với quyết định hiện hành trong Source of Truth, AI phải trình bày quyết định theo Source of Truth; không được dùng nội dung KB để tự suy ra, ghi đè hoặc thay thế quyết định chính thức.
10. Khi người dùng hỏi về lịch sử thảo luận hoặc phương án từng được cân nhắc, AI vẫn có thể truy xuất KB để trình bày lịch sử đó, nhưng phải phân biệt rõ với quyết định hiện hành.
11. Không xây dựng thêm một bộ quản lý trạng thái quyết định hoặc cơ chế giải quyết xung đột quyết định song song với Source of Truth.

#### Hợp đồng truy xuất ở mức kiến trúc

```text
Câu hỏi của User
      |
      v
Xác định Project đã được Core Backend xác thực
      |
      +----> Đọc quyết định hiện hành từ Source of Truth
      |
      +----> Truy xuất Project Knowledge Base trên toàn Project
      |          |
      |          +--> Chỉ xét mục còn khả dụng
      |          +--> Không giới hạn theo Conversation/Main hiện tại
      |          +--> Dùng nguồn gốc để truy vết và xếp mức liên quan
      |
      v
Kết hợp với lịch sử Conversation hiện tại
      |
      v
Đưa ngữ cảnh đã chọn vào yêu cầu gửi Gemini
```

#### Hệ quả kiến trúc

| Thành phần             | Quy tắc                                                                                                                              |
| ---------------------- | ------------------------------------------------------------------------------------------------------------------------------------ |
| Project Knowledge Base | Một kho dùng chung ở cấp Project; không phân kho theo Conversation/Main.                                                             |
| Metadata nguồn         | Ghi nhận nguồn gốc để truy vết và quản lý vòng đời; không phải khóa phân vùng truy xuất theo Main.                                   |
| Retrieval              | Tìm trên các mục KB còn khả dụng của toàn Project; sau đó đánh giá mức độ liên quan với câu hỏi và Conversation hiện tại.            |
| Source of Truth        | Cung cấp quyết định chính thức đang có hiệu lực; không thay thế chức năng lưu tri thức và căn cứ của KB.                             |
| Prompt Assembly        | Kết hợp quyết định chính thức, tri thức liên quan từ KB và ngữ cảnh hội thoại hiện tại; phân biệt rõ nguồn và vai trò của từng phần. |
| Core Backend           | Xác thực Project và quyền trước khi truy xuất; không tin Project ID hoặc nguồn dữ liệu do client tự khai báo.                        |

#### Ranh giới quyết định

CF-DEC-012 chốt phạm vi chia sẻ và vai trò của hai nguồn tri thức. Quyết định này không chốt thuật toán embedding, chunking, hybrid search, reranking, số lượng kết quả truy xuất hoặc cấu trúc bảng vật lý cuối cùng.

---

### CF-DEC-013 — Xóa mềm mục KB gốc sau khi xác nhận bộ tri thức cô đọng

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-020`  
**Phương án:** B — Cô đọng thành các đơn vị tri thức độc lập, xác nhận rồi xóa mềm mục KB gốc.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  Khi người dùng yêu cầu xóa Main Stage hoặc Conversation, hệ thống phải xác định các mục Project Knowledge Base có nguồn gốc từ Turn thuộc phạm vi hội thoại sắp xóa.
2.  Gemini phân tích nội dung nguồn và tạo một bộ gồm nhiều đơn vị tri thức độc lập. Không mặc định gộp toàn bộ nội dung thành một đoạn tóm tắt duy nhất.
3.  Mỗi đơn vị tri thức phải có đủ ngữ cảnh để có thể được hiểu và truy xuất trong một Conversation khác mà không phụ thuộc vào việc đọc lại toàn bộ Main Stage nguồn.
4.  Việc cô đọng phải giữ lại các thông tin có giá trị cho Project, bao gồm kết luận, dữ kiện, giải thích, ràng buộc, quan hệ giữa các thành phần và vấn đề còn bỏ ngỏ khi các nội dung đó hiện diện trong nguồn. Không được tự tạo thêm quyết định hoặc biến đề xuất thành quyết định chính thức.
5.  Người dùng được xem, chỉnh sửa và xác nhận bộ tri thức trước khi hệ thống vô hiệu hóa các mục KB gốc.
6.  Chỉ các đơn vị tri thức được người dùng xác nhận mới được lưu thành mục độc lập trong Project Knowledge Base dùng chung.
7.  Hệ thống phải xác nhận việc lưu các mục tri thức mới thành công trước khi chuyển các mục KB gốc thuộc phạm vi bị xóa sang trạng thái xóa mềm.
8.  Sau khi xóa mềm có hiệu lực, các mục KB gốc phải bị loại khỏi mọi kết quả RAG ngay lập tức. Việc dọn embedding hoặc dữ liệu chỉ mục vật lý có thể được thực hiện sau, nhưng không được làm cho mục đã xóa mềm xuất hiện trở lại trong kết quả truy xuất.
9.  Các đơn vị tri thức mới được xác nhận tiếp tục khả dụng cho mọi Conversation trong cùng Project, theo quy tắc truy xuất chung tại CF-DEC-012.
10. Metadata nguồn gốc của các đơn vị tri thức mới phải được giữ ở mức cần thiết để truy vết về Main Stage/Conversation nguồn và thao tác cô đọng. Metadata này không làm cho nội dung gốc đã xóa mềm trở lại khả dụng.
11. Các mục Sub-Branch đã được gộp độc lập trước đó không bị ảnh hưởng bởi thao tác này, trừ khi người dùng chủ động đưa chúng vào phạm vi xử lý.
12. Source of Truth và các quyết định chính thức đã được người dùng xác nhận tiếp tục được giữ nguyên. Cô đọng hoặc xóa mục KB gốc không tự động sửa, thu hồi hay thay thế quyết định trong Source of Truth.
13. Quyết định này chỉ quy định xóa mềm các mục KB gốc. Thời hạn lưu bản ghi xóa mềm, cơ chế khôi phục và thời điểm xóa vật lý được xử lý riêng; không được suy diễn là đã được chốt.

#### Trình tự bắt buộc

```text
User yêu cầu xóa Main Stage/Conversation
                |
                v
Xác định các mục KB có nguồn từ phạm vi bị xóa
                |
                v
Gemini phân tích và tạo các đơn vị tri thức độc lập
                |
                v
User xem, chỉnh sửa và xác nhận nội dung cần giữ
                |
                v
Lưu các đơn vị tri thức đã xác nhận vào Project KB
                |
                v
Xác nhận lưu thành công
                |
                v
Xóa mềm các mục KB gốc thuộc phạm vi
                |
                v
Loại mục xóa mềm khỏi RAG ngay lập tức
                |
                v
Tiếp tục quy trình xóa Main Stage/Conversation
```

#### Hệ quả kiến trúc

| Thành phần             | Quy tắc                                                                                                              |
| ---------------------- | -------------------------------------------------------------------------------------------------------------------- |
| Gemini                 | Cô đọng thành nhiều đơn vị tri thức độc lập; không tự xác nhận thay người dùng.                                      |
| Web Workspace          | Cho phép xem, chỉnh sửa và xác nhận bộ tri thức trước khi xóa mềm mục gốc.                                           |
| Core Backend           | Điều phối đúng thứ tự lưu tri thức mới, xác nhận lưu thành công rồi mới vô hiệu hóa mục gốc.                         |
| Project Knowledge Base | Lưu tri thức mới ở cấp Project; giữ metadata nguồn gốc; mục gốc xóa mềm không còn khả dụng cho truy xuất.            |
| Retrieval              | Bắt buộc lọc trạng thái khả dụng tại thời điểm truy vấn; không phụ thuộc việc dọn vector index đã hoàn tất hay chưa. |
| Source of Truth        | Không bị thay đổi bởi quy trình cô đọng và xóa mục KB gốc.                                                           |

#### Ranh giới quyết định

CF-DEC-013 không chốt thời hạn lưu dữ liệu xóa mềm, cơ chế khôi phục, thời điểm xóa vật lý, schema cơ sở dữ liệu, thuật toán cô đọng, embedding hoặc chiến lược dọn chỉ mục. Hành vi khi Gemini thất bại, người dùng từ chối nội dung cô đọng hoặc hủy thao tác thuộc CF-OPEN-022.

---

## 6. Vấn đề đã giải quyết — CF-OPEN-020

### CF-OPEN-020 — Xử lý các mục Knowledge Base gốc khi xóa nguồn hội thoại

**Trạng thái:** `RESOLVED`  
**Quyết định giải quyết:** `CF-DEC-013`  
**Ngày giải quyết:** 23/11/2026

CF-OPEN-020 đã được giải quyết bằng phương án B: Gemini cô đọng tri thức thành nhiều đơn vị độc lập; người dùng xem, chỉnh sửa và xác nhận; hệ thống lưu các đơn vị được xác nhận vào Project Knowledge Base dùng chung; sau khi xác nhận lưu thành công, các mục KB gốc thuộc Main Stage bị xóa mới được chuyển sang trạng thái xóa mềm.

Các mục KB gốc xóa mềm phải bị loại khỏi kết quả RAG ngay khi thao tác có hiệu lực. Việc dọn embedding hoặc chỉ mục vật lý có thể diễn ra sau nhưng không được làm mục đã xóa mềm xuất hiện lại trong kết quả truy xuất.

Tri thức cô đọng đã xác nhận tiếp tục được truy xuất xuyên toàn Project. Source of Truth không bị thay đổi. Thời hạn lưu dữ liệu xóa mềm, khôi phục và xóa vật lý vẫn chưa được quyết định.

Chi tiết ràng buộc, trình tự và hệ quả kiến trúc được ghi tại **CF-DEC-013**.

---

## 7. Quyết định đã xác nhận — CF-DEC-014

### CF-DEC-014 — Loại bỏ Genesis Block và dùng Context Compiler để tạo ngữ cảnh

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-023`  
**Phương án:** A — Loại bỏ Genesis Block khỏi ContextFlow V6.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  ContextFlow V6 không triển khai chức năng tạo, lưu trữ hoặc gắn Genesis Block vào Main Stage mới.
2.  Giữ Rollover để người dùng kết thúc một Main Stage và tạo Main Stage tiếp theo trong cùng Conversation theo cấu trúc đã xác nhận tại CF-DEC-009.
3.  Rollover chỉ tạo Main Stage mới và cập nhật trạng thái chặng nguồn theo quy tắc vòng đời; không tạo một bản tóm tắt bàn giao cố định để thay thế bộ nhớ của AI.
4.  Ngữ cảnh gửi Gemini được tạo theo từng yêu cầu bởi Context Compiler, không phụ thuộc vào một Genesis Block được tạo trước khi chuyển chặng.
5.  Context Compiler sử dụng ba nguồn tri thức đã xác định: Conversation History của Conversation hiện tại, Project Knowledge Base dùng chung toàn Project và Source of Truth dùng chung toàn Project.
6.  Source of Truth cung cấp quyết định chính thức hiện hành; Project Knowledge Base cung cấp tri thức và căn cứ liên quan; Conversation History cung cấp mạch trao đổi và trạng thái công việc trong Conversation hiện tại. Khi các nguồn có nội dung khác nhau, phải giữ đúng vai trò và mức độ thẩm quyền đã quy định tại CF-DEC-012.
7.  Context Compiler lựa chọn nội dung liên quan theo từng câu hỏi và giới hạn ngữ cảnh phù hợp với khả năng của mô hình. Không mặc định gửi toàn bộ lịch sử Conversation hoặc toàn bộ Project Knowledge Base trong mọi yêu cầu.
8.  Việc chuyển Main Stage không tự động sao chép toàn bộ lịch sử Main cũ sang Main mới. Nếu lịch sử trước đó cần thiết để trả lời, Context Compiler phải truy xuất/chọn phần liên quan từ Conversation History theo chính sách truy xuất được thiết kế.
9.  Context Compiler phải phân biệt nguồn, phạm vi và vai trò của dữ liệu được đưa vào prompt; không được trình bày nội dung KB như quyết định chính thức nếu nội dung đó chưa có trong Source of Truth.
10. Việc loại bỏ Genesis Block không làm thay đổi quy tắc lưu lịch sử hội thoại bền vững, Project Knowledge Base, Source of Truth, Rollover hoặc chính sách bảo toàn tri thức khi xóa Main Stage/Conversation theo CF-DEC-010, CF-DEC-011 và CF-DEC-013.
11. Các chức năng tham chiếu nội dung cũ như Context Box, `@Main`, Dual-Pane và Quote-to-Prompt (nếu được giữ trong phạm vi V6) phải hoạt động dựa trên tham chiếu đến dữ liệu hội thoại gốc còn khả dụng; chúng không phụ thuộc vào Genesis Block.

#### Hệ quả kiến trúc

| Thành phần             | Trách nhiệm sau quyết định                                                                                        |
| ---------------------- | ----------------------------------------------------------------------------------------------------------------- |
| Rollover               | Tạo Main Stage mới trong Conversation; không sinh Genesis Block.                                                  |
| Main Stage mới         | Bắt đầu với lịch sử riêng của chặng mới; không nhận bản Genesis Block.                                            |
| Conversation History   | Lưu lịch sử bền vững và cung cấp dữ liệu hội thoại để Context Compiler lựa chọn phần liên quan.                   |
| Project Knowledge Base | Tiếp tục là kho tri thức chung, truy xuất xuyên Conversation theo CF-DEC-012.                                     |
| Source of Truth        | Tiếp tục là nguồn chính thức xác định quyết định hiện hành.                                                       |
| Context Compiler       | Kết hợp ba nguồn trên theo từng yêu cầu, phân biệt nguồn và ưu tiên, giới hạn nội dung đưa vào prompt.            |
| Gemini API             | Chỉ nhận prompt/ngữ cảnh đã được ContextFlow chuẩn bị; không được giả định API Key tự mang theo bộ nhớ hội thoại. |

#### Luồng Rollover sau thay đổi

```text
Người dùng yêu cầu Rollover
          |
          v
Kiểm tra Main Stage nguồn và điều kiện chuyển chặng
          |
          v
Tạo Main Stage mới trong cùng Conversation
          |
          v
Người dùng gửi câu hỏi tại Main Stage mới
          |
          v
Context Compiler xác thực Project/Conversation
          |
          +--> Chọn Conversation History liên quan
          +--> Truy xuất Project Knowledge Base liên quan
          +--> Lấy Source of Truth hiện hành liên quan
          |
          v
Tạo prompt có phân định nguồn và vai trò dữ liệu
          |
          v
Gọi Gemini API và lưu Turn mới
```

#### Phạm vi chưa được quyết định bởi CF-DEC-014

- Chiến lược chọn Turn/Chapter từ các Main Stage trước trong cùng Conversation, gồm tìm kiếm theo từ khóa, vector, thời gian, cấu trúc hoặc kết hợp các cách này.
- Ngưỡng, ngân sách token, thứ tự ưu tiên chi tiết và cách xử lý khi lịch sử quá dài.
- Quy tắc chọn lịch sử từ Main đã khóa nhưng chưa xóa.
- Chi tiết schema, API và thuật toán của Context Compiler.
- Có cung cấp một bản tóm tắt công việc tùy chọn cho người dùng hay không. Nếu có, bản này chỉ là tiện ích hiển thị/tham khảo, không phải Genesis Block, không thay thế KB/SoT và không tự động trở thành nguồn ngữ cảnh có thẩm quyền.

---

## 8. Vấn đề đã giải quyết — CF-OPEN-021

### CF-OPEN-021 — Tham chiếu đến Main Stage hoặc Conversation đã xóa

**Trạng thái:** `RESOLVED` — theo CF-DEC-015  
**Nhóm:** Lifecycle / Navigation / Data Integrity  
**Mức ảnh hưởng:** Cao

#### 8.1. Bối cảnh

Theo CF-DEC-010 và CF-DEC-011, người dùng có thể xóa riêng Main Stage hoặc xóa toàn bộ Conversation sau khi hoàn tất quy trình bảo toàn tri thức. CF-DEC-013 quy định các mục KB gốc được xóa mềm sau khi bộ tri thức độc lập đã được người dùng xác nhận và lưu thành công. CF-DEC-014 đã loại bỏ Genesis Block khỏi V6; do đó vấn đề tham chiếu không còn bao gồm việc duy trì hoặc xóa Genesis Block.

Các thành phần còn cần xử lý khi nguồn hội thoại bị xóa:

- **Context Box:** thanh điều hướng đến Turn; mục tham chiếu cần phản ánh đúng trạng thái khi Turn nguồn không còn khả dụng.
- **`@Main`:** cơ chế chọn Main Stage hoặc phần nội dung của Main Stage trong cùng Conversation để tham chiếu vào câu hỏi mới.
- **Dual-Pane:** khung mở nội dung tham chiếu song song với vùng chat hiện tại.
- **Quote-to-Prompt:** trích một phần nội dung từ nguồn tham chiếu để đưa vào prompt.
- **Source of Truth evidence:** căn cứ của một quyết định chính thức có thể trỏ đến Turn hoặc nội dung trong Main Stage.
- **Project Knowledge Base:** các mục tri thức đã được cô đọng và giữ lại theo CF-DEC-013 vẫn có metadata nguồn gốc trỏ về Main Stage/Conversation đã xóa.
- **Nội dung Quote đã gửi:** nội dung đã được sao chép vào một Turn khác cần được phân biệt với liên kết nguồn ban đầu.

#### 8.2. Nguyên tắc cần giữ

1.  Xóa Main Stage/Conversation phải loại nội dung hội thoại gốc thuộc phạm vi xóa khỏi không gian làm việc và khỏi khả năng truy cập trực tiếp.
2.  Không được xóa dây chuyền dữ liệu độc lập đã được lưu và xác nhận ở nơi khác chỉ vì nguồn gốc của chúng bị xóa.
3.  Phải phân biệt nội dung độc lập được giữ lại với liên kết trỏ về nguồn đã xóa.
4.  Giữ metadata nguồn gốc không đồng nghĩa với giữ nội dung hội thoại gốc hoặc cho phép mở lại nguồn.
5.  Mọi tham chiếu đến nguồn đã xóa phải thể hiện rõ trạng thái không khả dụng; không âm thầm chuyển sang nguồn khác hoặc trỏ nhầm sang Main Stage có tên tương tự.
6.  Việc xóa nguồn không tự động thu hồi quyết định trong Source of Truth. Nếu căn cứ bị xóa, trạng thái căn cứ phải thể hiện rõ theo CF-DEC-011.
7.  Nội dung đã được người dùng trích dẫn và gửi thành một Turn khác là dữ liệu của Turn đích; không tự động xóa nội dung đó chỉ vì nguồn trích dẫn bị xóa. Liên kết nguồn của trích dẫn phải được đánh dấu không khả dụng.
8.  Genesis Block không phải đối tượng cần xử lý trong V6 theo CF-DEC-014. Rollover không tạo bản bàn giao cố định và không tạo tham chiếu Genesis Block.

#### 8.3. Phân biệt dữ liệu và tham chiếu

| Đối tượng                                            | Bản chất                                         | Hướng xử lý cần chốt                                                                    |
| ---------------------------------------------------- | ------------------------------------------------ | --------------------------------------------------------------------------------------- |
| Context Box item trỏ đến Turn đã xóa                 | Mục điều hướng đến nguồn không còn tồn tại       | Không còn khả năng nhảy đến Turn; chốt trạng thái hiển thị và phần xem trước.           |
| Lựa chọn `@Main` trỏ đến Main Stage đã xóa           | Tham chiếu động để chọn nguồn                    | Không cho chọn nguồn đã xóa; tham chiếu đã lưu phải thể hiện trạng thái không khả dụng. |
| Liên kết Dual-Pane đã lưu đến Main Stage/Turn đã xóa | Tham chiếu đến nguồn không còn khả dụng          | Không mở nội dung gốc; hiển thị trạng thái thay thế rõ ràng.                            |
| Quote đã được gửi trong một Turn khác                | Nội dung đã trở thành một phần của Turn đích     | Giữ nội dung Turn đích; đánh dấu nguồn trích dẫn không còn khả dụng.                    |
| Căn cứ Source of Truth trỏ đến nguồn đã xóa          | Liên kết chứng cứ của quyết định                 | Giữ quyết định; thể hiện căn cứ không còn khả dụng, không tự thu hồi.                   |
| Mục KB cô đọng được xác nhận theo CF-DEC-013         | Tri thức độc lập đã được lưu trong Project KB    | Tiếp tục khả dụng; giữ metadata nguồn gốc ở dạng phù hợp.                               |
| Metadata nguồn của một mục KB hoặc Quote             | Thông tin truy nguyên, không phải nội dung nguồn | Có thể tham chiếu đến bản ghi dấu vết nguồn; không được dùng metadata làm nội dung RAG. |

#### 8.4. Các phương án

##### Phương án A — Gỡ bỏ tham chiếu đến nguồn đã xóa

1.  Khi xóa Main Stage/Conversation, hệ thống tìm các tham chiếu còn tồn tại đến nguồn đó.
2.  Gỡ các liên kết khỏi Context Box, Dual-Pane, `@Main` và các thành phần điều hướng.
3.  Giữ nội dung độc lập đã lưu trong Project KB và quyết định trong Source of Truth.
4.  Giữ nội dung Quote đã gửi trong Turn đích nhưng bỏ liên kết nguồn.

**Ưu điểm:** Cấu trúc tham chiếu đơn giản, không phải quản lý nhiều trạng thái.

**Nhược điểm:** Người dùng không biết vì sao tham chiếu biến mất; khó phân biệt nguồn bị xóa với liên kết bị lỗi hoặc bị gỡ thủ công.

##### Phương án B — Giữ dấu vết nguồn dạng tombstone, bảo toàn nội dung độc lập

**Phương án khuyến nghị.**

1.  Khi Main Stage/Conversation bị xóa, hệ thống tạo hoặc giữ một bản ghi dấu vết nguồn tối thiểu (tombstone), gồm định danh nguồn, loại đối tượng, nhãn hiển thị cần thiết, trạng thái đã xóa và thời điểm xóa.
2.  Tombstone không chứa toàn bộ nội dung Turn, câu hỏi, câu trả lời hoặc bản sao nội dung Main Stage đã xóa.
3.  Context Box item trỏ đến Turn đã xóa được giữ dấu vết ở trạng thái không khả dụng. Mục đó không còn hiển thị nội dung xem trước của Turn đã xóa và không thực hiện thao tác nhảy đến nguồn.
4.  `@Main` không hiển thị Main Stage đã xóa trong danh sách lựa chọn. Tham chiếu đã lưu đến Main Stage bị xóa hiển thị trạng thái nguồn không khả dụng.
5.  Dual-Pane không tải nội dung nguồn đã xóa. Nếu người dùng mở tham chiếu cũ, hệ thống hiển thị thông báo nguồn đã bị xóa.
6.  Quote đã được gửi trong Turn đích vẫn được giữ như nội dung của Turn đích. Metadata liên kết nguồn của Quote hiển thị nguồn không còn khả dụng.
7.  Căn cứ Source of Truth trỏ đến Main Stage/Turn đã xóa được hiển thị là không còn khả dụng; quyết định chính thức vẫn giữ nguyên theo CF-DEC-011.
8.  Các mục KB cô đọng được xác nhận theo CF-DEC-013 tiếp tục truy xuất được. Metadata nguồn gốc của chúng có thể trỏ đến tombstone, nhưng tombstone không được đưa vào RAG như nội dung tri thức.
9.  Tìm kiếm nội dung không được trả về nội dung hội thoại đã xóa. Các tham chiếu còn tồn tại có thể hiển thị trạng thái nguồn đã xóa để người dùng hiểu quan hệ trước đây.
10. Không tự động chuyển tham chiếu sang một Main Stage khác, kể cả khi Main Stage đó được tạo sau bằng Rollover hoặc có tên tương tự.

**Ưu điểm:** Giữ khả năng giải thích nguồn gốc; không giữ lại nội dung hội thoại đã xóa; người dùng hiểu rõ nguồn không còn khả dụng; bảo toàn nội dung độc lập đã xác nhận.

**Nhược điểm:** Cần quản lý bản ghi dấu vết nguồn và trạng thái tham chiếu; giao diện cần phân biệt tham chiếu hoạt động và không khả dụng; thời hạn lưu tombstone cần được chốt.

##### Phương án C — Giữ Main Stage đã xóa dưới dạng kho lưu trữ chỉ đọc

1.  Main Stage bị xóa khỏi danh sách làm việc thông thường nhưng nội dung gốc vẫn được lưu.
2.  Các tham chiếu cũ tiếp tục mở được Main Stage ở chế độ chỉ đọc.
3.  Context Box, Dual-Pane, `@Main` và Quote-to-Prompt tiếp tục hoạt động với nguồn đã lưu trữ.
4.  Project Knowledge Base vẫn áp dụng quy tắc cô đọng và xóa mềm mục gốc theo CF-DEC-013.

**Ưu điểm:** Bảo toàn tối đa khả năng truy nguyên và xem lại nội dung; phần lớn liên kết cũ không bị hỏng.

**Nhược điểm:** Hành vi xóa không còn loại bỏ nội dung gốc khỏi khả năng truy cập; làm phức tạp vòng đời dữ liệu và không phù hợp với mục tiêu bảo toàn tri thức đã cô đọng nhưng loại bỏ mục KB gốc.

#### 8.5. Khuyến nghị

Chọn **Phương án B — Giữ dấu vết nguồn dạng tombstone, bảo toàn nội dung độc lập**.

Lý do:

1.  Phân biệt rõ nguồn hội thoại đã xóa với nội dung độc lập được lưu từ nguồn đó.
2.  Context Box và các công cụ tham chiếu không hiển thị nhầm nội dung đã xóa hoặc dẫn người dùng đến liên kết hỏng.
3.  Source of Truth tiếp tục bảo toàn quyết định, đồng thời thể hiện đúng tình trạng căn cứ.
4.  Project Knowledge Base tiếp tục truy xuất các đơn vị tri thức đã được xác nhận theo CF-DEC-013.
5.  Không phải lưu trữ toàn bộ Main Stage đã xóa chỉ để duy trì quan hệ nguồn gốc.

#### 8.6. Ranh giới chưa được quyết định

CF-OPEN-021 không quyết định:

- Thời hạn lưu tombstone và cơ chế xóa vật lý tombstone.
- Cấu trúc bảng hoặc schema vật lý để lưu tombstone.
- Quy trình khôi phục Main Stage/Conversation đã xóa.
- Cơ chế thay thế hoặc bổ sung căn cứ mới cho Source of Truth khi nguồn cũ không còn khả dụng.
- Quy tắc xử lý lỗi/hủy trong quy trình cô đọng và xóa; nội dung này thuộc CF-OPEN-022.
- Chi tiết giao diện Context Box ngoài quy tắc trạng thái tham chiếu khi nguồn bị xóa.

#### 8.7. Quyết định chính thức — CF-DEC-015

**Trạng thái:** `CONFIRMED`   **Phương án:** B — Giữ dấu vết nguồn dạng tombstone, bảo toàn nội dung độc lập.   **Giải quyết:** `CF-OPEN-021`   **Ngày xác nhận:** 23/11/2026

##### Nội dung quyết định

1.  Khi Main Stage hoặc Conversation bị xóa theo quy trình đã xác nhận, hệ thống giữ một bản ghi dấu vết nguồn tối thiểu (tombstone) để các tham chiếu còn tồn tại có thể thể hiện đúng rằng nguồn đã bị xóa.
2.  Tombstone chỉ lưu metadata cần thiết: định danh nguồn, loại đối tượng, nhãn hiển thị tối thiểu, trạng thái đã xóa và thời điểm xóa. Không lưu câu hỏi, câu trả lời, nội dung Turn hoặc bản sao Main Stage/Conversation.
3.  Context Box giữ mục tham chiếu ở trạng thái không khả dụng; không hiển thị nội dung xem trước của nguồn đã xóa và không điều hướng đến nội dung đó.
4.  `@Main` không cung cấp Main Stage đã xóa trong danh sách lựa chọn. Tham chiếu đã lưu đến nguồn đó phải thể hiện trạng thái không khả dụng.
5.  Dual-Pane không tải nội dung nguồn đã xóa. Khi mở tham chiếu cũ, hệ thống hiển thị trạng thái nguồn đã bị xóa.
6.  Nội dung Quote đã được gửi và trở thành một phần của Turn đích tiếp tục được giữ. Chỉ metadata liên kết đến nguồn gốc được đánh dấu không khả dụng.
7.  Quyết định trong Source of Truth tiếp tục có hiệu lực. Nếu căn cứ trỏ đến nguồn đã xóa, hệ thống thể hiện căn cứ không còn khả dụng; không tự động thu hồi quyết định.
8.  Các mục tri thức độc lập đã được người dùng xác nhận và lưu trong Project Knowledge Base theo CF-DEC-013 tiếp tục được truy xuất. Metadata nguồn gốc có thể tham chiếu tombstone.
9.  Tombstone chỉ phục vụ truy nguyên và hiển thị trạng thái; không được đưa vào RAG như nội dung tri thức, không được dùng làm căn cứ thay thế và không làm cho nguồn đã xóa có thể truy cập trở lại.
10. Tìm kiếm nội dung không được trả về nội dung hội thoại gốc đã xóa. Tham chiếu còn tồn tại có thể cho biết nguồn đã bị xóa.
11. Hệ thống không tự động chuyển tham chiếu sang Main Stage/Conversation khác, kể cả khi nguồn mới có tên tương tự hoặc được tạo qua Rollover.
12. Quyết định này áp dụng cho cả xóa riêng Main Stage và xóa Conversation, phù hợp với các chính sách bảo toàn tri thức tại CF-DEC-010, CF-DEC-011 và CF-DEC-013.

##### Phạm vi chưa được quyết định

CF-DEC-015 không chốt thời hạn lưu tombstone, cơ chế xóa vật lý tombstone, quy trình khôi phục Main Stage/Conversation đã xóa hoặc quy trình bổ sung/thay thế căn cứ cho quyết định trong Source of Truth. Các nội dung này cần được xử lý bằng quyết định riêng nếu thuộc phạm vi V6.

---

## 9. Vấn đề đã giải quyết — CF-OPEN-022

### CF-OPEN-022 — Xử lý lỗi và hủy trong quy trình xóa có cô đọng

**Trạng thái:** `RESOLVED`  
**Quyết định giải quyết:** `CF-DEC-016`  
**Phương án được chọn:** B — Xử lý độc lập từng Main Stage  
**Ngày giải quyết:** 23/11/2026

#### 9.1. Nội dung quyết định

1.  Khi xóa một Conversation có nhiều Main Stage, hệ thống xử lý việc cô đọng và xác nhận tri thức độc lập theo từng Main Stage. Lỗi ở một Main Stage không làm mất kết quả đã hoàn thành ở Main Stage khác.
2.  Mỗi Main Stage phải có trạng thái xử lý riêng để người dùng nhận biết tiến độ. Các trạng thái nghiệp vụ được sử dụng trong quy trình gồm:
    - `PENDING`: chưa bắt đầu xử lý.
    - `PROCESSING`: Gemini đang phân tích và tạo bản cô đọng.
    - `REVIEW_REQUIRED`: bản cô đọng đang chờ người dùng xem, chỉnh sửa và xác nhận.
    - `SAVED`: các đơn vị tri thức đã được người dùng xác nhận và lưu thành công vào Project Knowledge Base.
    - `FAILED`: xử lý thất bại; chưa được coi là đã bảo toàn tri thức.
    - `SKIPPED`: người dùng chủ động bỏ qua Main Stage sau khi được cảnh báo về tri thức chưa được bảo toàn.
3.  Với Main Stage ở trạng thái `FAILED`, người dùng có thể yêu cầu thử lại hoặc chủ động bỏ qua. Hệ thống không được tự chuyển `FAILED` thành `SAVED` hoặc tự bỏ qua.
4.  Với Main Stage có bản cô đọng chưa được người dùng xác nhận, hệ thống phải giữ trạng thái `REVIEW_REQUIRED`; không được coi bản nháp là tri thức đã bảo toàn.
5.  Người dùng có thể bỏ qua Main Stage chưa bảo toàn sau khi hệ thống cảnh báo rõ rằng tri thức chưa được cô đọng/xác nhận/lưu độc lập có thể không còn được giữ lại sau khi nguồn hội thoại bị xóa. Việc bỏ qua phải là hành động chủ động của người dùng.
6.  Hệ thống chỉ được cho phép bước xác nhận xóa cuối cùng khi mọi Main Stage thuộc phạm vi đã ở trạng thái `SAVED` hoặc `SKIPPED`; không được còn Main Stage ở trạng thái `PENDING`, `PROCESSING`, `REVIEW_REQUIRED` hoặc `FAILED` chưa được người dùng xử lý.
7.  Trước khi thực hiện xóa, hệ thống phải hiển thị trạng thái bảo toàn theo từng Main Stage, chỉ rõ Main Stage nào đã `SAVED`, Main Stage nào đã `SKIPPED` và cảnh báo tương ứng. Người dùng phải xác nhận lần cuối để bắt đầu xóa Conversation.
8.  Nếu người dùng hủy toàn bộ quy trình trước khi xác nhận xóa cuối cùng, Conversation phải được mở khóa và trở lại trạng thái có thể sử dụng bình thường. Không Main Stage nào hoặc nội dung hội thoại gốc nào bị xóa chỉ vì quy trình chuẩn bị đã bắt đầu.
9.  Các đơn vị tri thức đã được người dùng xác nhận và lưu thành công vào Project Knowledge Base vẫn được giữ lại khi người dùng hủy toàn bộ thao tác xóa. Hệ thống không được xóa ngược hoặc thu hồi các đơn vị tri thức này chỉ vì thao tác xóa Conversation bị hủy.
10. Trong giai đoạn chuẩn bị, các mục KB gốc của Main Stage chưa bị xóa mềm. Việc xóa mềm các mục KB gốc chỉ được thực hiện trong giai đoạn thực hiện xóa sau khi người dùng xác nhận cuối cùng, theo CF-DEC-013. Quy tắc này bảo đảm khi hủy, Conversation được mở khóa mà các mục KB gốc không bị vô hiệu hóa ngoài ý muốn.
11. Nếu việc lưu một đơn vị tri thức vào Project Knowledge Base thất bại, Main Stage không được chuyển sang `SAVED`; người dùng có thể thử lại. Hệ thống không được tiếp tục coi Main Stage đó đã được bảo toàn.
12. Khi người dùng xác nhận xóa cuối cùng, các Main Stage ở trạng thái `SAVED` được xử lý theo CF-DEC-013: các mục KB gốc tương ứng được xóa mềm sau khi tri thức độc lập đã được lưu thành công. Với Main Stage ở trạng thái `SKIPPED`, hệ thống thực hiện xóa theo xác nhận rõ ràng của người dùng và không được tuyên bố rằng tri thức của Main Stage đó đã được bảo toàn bằng bản cô đọng.
13. Source of Truth không bị thay đổi bởi thao tác cô đọng, thử lại, bỏ qua hoặc hủy quy trình. Các quyết định chính thức tiếp tục có hiệu lực theo CF-DEC-012 và CF-DEC-015.
14. Việc hủy quy trình xóa không xóa các đơn vị tri thức đã lưu thành công. Nếu người dùng muốn xóa riêng các đơn vị tri thức đó về sau, phải thực hiện theo cơ chế quản lý/xóa Project Knowledge Base tương ứng; không tự động suy diễn yêu cầu xóa này từ hành động hủy Conversation.

#### 9.2. Luồng xử lý bắt buộc

```text
User yêu cầu xóa Conversation
              |
              v
Khóa thao tác chỉnh sửa/xóa cạnh tranh trên Conversation
              |
              v
Lập danh sách Main Stage thuộc phạm vi
              |
              v
Xử lý độc lập từng Main Stage
              |
      +-------+-----------------------+
      |                               |
      v                               v
Gemini cô đọng                   Gemini thất bại
      |                               |
      v                               v
User xem/chỉnh sửa              Retry hoặc User bỏ qua
và xác nhận                           |
      |                               v
      v                         SKIPPED sau cảnh báo
Lưu Project KB                         |
      |                               |
      v                               |
SAVED                                  |
      |                               |
      +---------------+---------------+
                      |
                      v
       Tất cả Main Stage là SAVED/SKIPPED?
                      |
             +--------+--------+
             |                 |
            Không              Có
             |                 |
      Tiếp tục xử lý            v
      hoặc hủy           Hiển thị tổng kết và cảnh báo
                               |
                        User xác nhận cuối?
                               |
                     +---------+---------+
                     |                   |
                    Hủy                Xác nhận
                     |                   |
                     v                   v
          Mở khóa Conversation     Thực hiện xóa nguồn
          Giữ tri thức SAVED        và xóa mềm KB gốc
          Giữ Main/Turn gốc         theo CF-DEC-013
```

#### 9.3. Hệ quả kiến trúc

| Thành phần             | Trách nhiệm/ràng buộc                                                                                                                                                             |
| ---------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Web Workspace          | Hiển thị trạng thái từng Main Stage; cho phép xem, chỉnh sửa, xác nhận, thử lại hoặc bỏ qua; yêu cầu xác nhận xóa cuối cùng.                                                      |
| Core Backend           | Điều phối trạng thái theo từng Main Stage; khóa/mở khóa Conversation; chỉ bắt đầu xóa sau xác nhận cuối cùng; bảo đảm thao tác lặp không tạo bản ghi tri thức trùng ngoài ý muốn. |
| Gemini Integration     | Tạo bản cô đọng; lỗi gọi AI không được làm thay đổi trạng thái dữ liệu đã lưu.                                                                                                    |
| Project Knowledge Base | Giữ các đơn vị tri thức đã xác nhận và lưu thành công, kể cả khi quy trình xóa bị hủy.                                                                                            |
| Conversation History   | Giữ nguyên Main Stage và Turn khi quy trình xóa bị hủy; không xóa nguồn trong giai đoạn chuẩn bị.                                                                                 |
| Retrieval              | Không truy xuất mục KB gốc đã xóa mềm sau khi bước xóa cuối cùng có hiệu lực; các đơn vị tri thức độc lập đã lưu tiếp tục khả dụng theo quyền Project.                            |
| Source of Truth        | Không bị thay đổi bởi quy trình xóa hoặc hủy.                                                                                                                                     |

#### 9.4. Ranh giới quyết định

CF-DEC-016 chốt cách xử lý độc lập theo Main Stage, thử lại/bỏ qua, xác nhận xóa cuối cùng và hành vi khi hủy. Quyết định này không chốt:

- Thời hạn lưu các đơn vị tri thức đã cô đọng hoặc chính sách xóa riêng các đơn vị đó.
- Thời hạn lưu dữ liệu xóa mềm, xóa vật lý và cơ chế khôi phục sau khi xóa cuối cùng.
- Schema vật lý, tên bảng/cột, API, mã lỗi hoặc cơ chế retry kỹ thuật cụ thể.
- Giới hạn số lần thử lại hoặc chính sách tự động thử lại.
- Cơ chế xử lý lỗi xảy ra giữa chừng trong giai đoạn thực hiện xóa cuối cùng; cần được đặc tả ở thiết kế giao dịch và tính nhất quán dữ liệu.

---

## 10. Quyết định đã xác nhận — CF-DEC-017

### CF-DEC-017 — Vô hiệu hóa ngay và xóa vật lý bất đồng bộ dữ liệu Project

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-003`  
**Phương án:** A — Vô hiệu hóa Project ngay sau xác nhận; dọn dữ liệu vật lý bằng tác vụ nền.  
**Ngày xác nhận:** 23/11/2026

#### 10.1. Nội dung quyết định

1.  Người dùng có thể yêu cầu xóa Project mà mình sở hữu. Trước khi thực hiện, hệ thống phải hiển thị rõ Project và phạm vi dữ liệu bị ảnh hưởng, đồng thời yêu cầu xác nhận cuối cùng có tính chất không thể hoàn tác.
2.  Ngay khi người dùng xác nhận cuối cùng, Project chuyển sang trạng thái `DELETING`. Từ thời điểm này, Project không còn khả dụng trong danh sách làm việc thông thường và không được phép khôi phục về trạng thái hoạt động.
3.  Khi Project ở trạng thái `DELETING`, hệ thống phải từ chối mọi thao tác đọc nội dung, tạo/sửa/xóa dữ liệu nghiệp vụ, chat với Gemini, truy xuất Project Knowledge Base, truy xuất Source of Truth, tìm kiếm hoặc tạo Export mới thuộc Project đó. Không được chỉ ẩn Project trên giao diện trong khi Backend vẫn cho phép truy cập.
4.  Hệ thống tạo tác vụ dọn dữ liệu bất đồng bộ. Việc phản hồi xác nhận yêu cầu xóa cho người dùng không phụ thuộc vào việc toàn bộ bản ghi và chỉ mục đã được xóa vật lý xong; trạng thái xử lý phải được quản lý riêng để có thể theo dõi và thử lại.
5.  Phạm vi dữ liệu Project phải được dọn gồm:
    - Project và cấu hình riêng của Project;
    - toàn bộ Conversation, Main Stage, Chapter, Turn, câu hỏi, câu trả lời, Sub-Branch và tin nhắn nhánh;
    - Project Knowledge Base, gồm mục gốc, mục đã cô đọng, metadata nguồn gốc và dữ liệu phục vụ truy xuất;
    - embedding, vector index, chỉ mục tìm kiếm và cache có chứa hoặc dẫn đến dữ liệu của Project;
    - Source of Truth, quyết định đã xác nhận và các căn cứ/tham chiếu thuộc Project;
    - Project Rules, Project Skills, Context Box và các tham chiếu điều hướng thuộc Project;
    - tác vụ AI, payload, kết quả và dữ liệu trung gian còn lưu trên máy chủ thuộc Project;
    - các bản Export còn được lưu trên máy chủ và thuộc Project;
    - tombstone thuộc phạm vi Project, vì khi xóa toàn bộ Project không còn đối tượng Project để các tham chiếu này phục vụ.
6.  Dữ liệu thuộc cấp User hoặc cấp nền tảng không bị xóa theo Project, bao gồm Personal Intelligence, khóa Gemini do User quản lý, thông tin tài khoản User, khóa nền tảng do Admin quản lý, cấu hình/mẫu dùng chung toàn nền tảng và dữ liệu của Project khác.
7.  Với dữ liệu ở hệ thống chỉ mục hoặc thành phần lưu trữ ngoài PostgreSQL, việc xóa vật lý có thể diễn ra sau bước vô hiệu hóa. Tuy nhiên, mọi truy xuất phải bị chặn ngay khi Project chuyển sang `DELETING`; không được đưa dữ liệu Project đang xóa vào prompt trong thời gian chờ dọn chỉ mục.
8.  Tác vụ AI đang chạy hoặc đang chờ thuộc Project phải được yêu cầu dừng hoặc đánh dấu không còn hiệu lực. Mọi kết quả trả về muộn phải kiểm tra trạng thái Project trước khi ghi dữ liệu; kết quả không được phép tạo lại Turn, mục KB, quyết định hoặc dữ liệu khác cho Project đang xóa.
9.  Yêu cầu xóa lặp lại cho cùng một Project phải được xử lý theo hướng idempotent (thực hiện lặp không tạo thêm tác động sai): không tạo nhiều quy trình xóa cạnh tranh và không làm sống lại dữ liệu đã bị vô hiệu hóa.
10. Nếu một bước dọn dữ liệu thất bại, Project tiếp tục ở trạng thái `DELETING`; hệ thống ghi nhận phần việc còn tồn đọng ở mức vận hành cần thiết và cho phép tác vụ nền tiếp tục thử lại hoặc đối soát. Không được mở khóa Project hoặc tuyên bố xóa hoàn tất khi vẫn còn dữ liệu thuộc phạm vi chưa được xử lý.
11. Khi tất cả dữ liệu thuộc phạm vi lưu trữ hoạt động và chỉ mục đã được dọn thành công, tác vụ xóa được đánh dấu hoàn tất và Project chuyển sang trạng thái `DELETED` hoặc được loại bỏ khỏi kho dữ liệu nghiệp vụ theo cách triển khai. Không giữ lại nội dung hội thoại, tri thức, quyết định hoặc bản sao dữ liệu Project trong bản ghi trạng thái hoàn tất.
12. Các file Export đã được người dùng tải về thiết bị cá nhân nằm ngoài quyền kiểm soát của ContextFlow và không thể bị xóa từ máy chủ. Hệ thống chỉ chịu trách nhiệm xóa các bản Export còn được lưu trong hạ tầng của ContextFlow.
13. Quyết định này không thay đổi chính sách xóa Main Stage/Conversation đã xác nhận tại CF-DEC-010, CF-DEC-011, CF-DEC-013, CF-DEC-015 và CF-DEC-016. Những quy trình đó áp dụng khi Project vẫn tồn tại; xóa toàn bộ Project là thao tác cấp cao hơn, không cần cô đọng tri thức để giữ lại trong chính Project sắp bị xóa.

#### 10.2. Luồng xử lý bắt buộc

```text
User chọn xóa Project
          |
          v
Hiển thị Project và phạm vi dữ liệu bị ảnh hưởng
          |
          v
User xác nhận cuối cùng (không thể hoàn tác)
          |
          v
Project chuyển sang DELETING
          |
          +--> Chặn đọc/ghi/chat/RAG/SoT/Export
          +--> Hủy hoặc vô hiệu hóa tác vụ AI đang chạy
          +--> Chặn kết quả AI đến muộn ghi dữ liệu
          |
          v
Tạo/tiếp tục tác vụ dọn dữ liệu bất đồng bộ
          |
          +--> Dọn dữ liệu quan hệ và hội thoại
          +--> Dọn Project KB, SoT và cấu hình Project
          +--> Dọn embedding, chỉ mục và cache
          +--> Dọn Export và dữ liệu tác vụ AI trên máy chủ
          +--> Dọn tombstone thuộc Project
          |
          v
Đối soát phạm vi dữ liệu cần xóa
          |
      +---+----------------+
      |                    |
   Còn lỗi             Đã dọn hết
      |                    |
      v                    v
Giữ DELETING           Đánh dấu hoàn tất
Thử lại/đối soát       Project DELETED
```

#### 10.3. Hệ quả kiến trúc

| Thành phần                         | Trách nhiệm/ràng buộc                                                                                                                                              |
| ---------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Web Workspace                      | Hiển thị cảnh báo không thể hoàn tác; yêu cầu xác nhận cuối cùng; không cho thao tác Project đang `DELETING`.                                                      |
| Core Backend                       | Là nguồn quyết định trạng thái Project; chặn mọi API đọc/ghi theo trạng thái; khởi tạo và điều phối tác vụ xóa; kiểm tra quyền sở hữu trước khi chấp nhận yêu cầu. |
| Deletion Worker                    | Thực hiện dọn dữ liệu theo phạm vi; hỗ trợ tiếp tục/thử lại; không đánh dấu hoàn tất khi còn đối tượng chưa được dọn.                                              |
| Gemini Integration / AI Job        | Dừng hoặc vô hiệu hóa tác vụ; kiểm tra trạng thái Project trước khi lưu kết quả; loại bỏ kết quả đến muộn.                                                         |
| Project Knowledge Base / Retrieval | Chặn truy xuất ngay khi Project `DELETING`; dọn mục tri thức, embedding và chỉ mục; không để dữ liệu cũ xuất hiện lại trong kết quả truy xuất.                     |
| Source of Truth                    | Không còn khả dụng ngay khi Project `DELETING`; dữ liệu quyết định và căn cứ thuộc Project nằm trong phạm vi dọn.                                                  |
| Cache / Export                     | Vô hiệu hóa cache ngay; xóa cache và các bản Export còn lưu trên máy chủ thuộc Project.                                                                            |
| User-level data                    | Giữ nguyên Personal Intelligence, khóa Gemini và dữ liệu tài khoản; không ảnh hưởng Project khác.                                                                  |

#### 10.4. Trường hợp ngoại lệ và quy tắc xử lý

| Trường hợp                                      | Hành vi bắt buộc                                                                                                                                             |
| ----------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Người dùng hủy trước xác nhận cuối cùng         | Không bắt đầu xóa; Project giữ nguyên trạng thái và dữ liệu.                                                                                                 |
| Người dùng đã xác nhận cuối cùng                | Không hỗ trợ hủy hoặc khôi phục Project; tiếp tục dọn đến khi hoàn tất.                                                                                      |
| Gửi yêu cầu xóa nhiều lần                       | Trả về/trỏ đến tiến trình xóa hiện có; không tạo tác vụ cạnh tranh.                                                                                          |
| Gemini đang sinh câu trả lời hoặc cô đọng       | Yêu cầu dừng; nếu không dừng kịp, kết quả đến muộn phải bị từ chối khi ghi.                                                                                  |
| Vector index hoặc cache chưa dọn xong           | Project vẫn bị chặn truy xuất; tiếp tục dọn nền.                                                                                                             |
| Một phần dữ liệu xóa thất bại                   | Giữ trạng thái `DELETING`, ghi nhận lỗi vận hành và thử lại/đối soát; không mở lại Project.                                                                  |
| Có tham chiếu từ dữ liệu User hoặc Project khác | Không xóa dữ liệu sở hữu bởi phạm vi khác; tham chiếu đến Project đã xóa phải được xử lý như nguồn không còn khả dụng, không được tự chuyển sang nguồn khác. |
| Người dùng đã tải Export về thiết bị            | Không thể xóa bản đã tải; chỉ xóa bản còn lưu trên máy chủ ContextFlow.                                                                                      |
| Dữ liệu nằm trong bản sao lưu hệ thống          | Không được phục hồi dữ liệu Project đã xóa trở lại môi trường hoạt động; thời hạn lưu và chu kỳ loại bỏ bản sao lưu cần chính sách vận hành riêng.           |

#### 10.5. Ranh giới quyết định

CF-DEC-017 chốt hành vi sản phẩm và nguyên tắc vòng đời: vô hiệu hóa ngay, không khôi phục sau xác nhận cuối cùng, dọn vật lý bất đồng bộ, chặn truy xuất trong thời gian dọn và bảo toàn dữ liệu cấp User/nền tảng/Project khác. Quyết định này không chốt:

- Schema vật lý, tên bảng/cột, API, hàng đợi hoặc công nghệ triển khai Deletion Worker.
- Thứ tự xóa chi tiết giữa các bảng, cơ chế giao dịch, phân lô, lịch thử lại và thời gian chờ.
- Thời hạn lưu bản sao lưu, chu kỳ hết hạn backup hoặc quy trình xóa dữ liệu khỏi bản sao lưu.
- Chính sách lưu giữ dữ liệu do nhà cung cấp Gemini xử lý theo điều khoản của nhà cung cấp.
- Thời hạn lưu metadata vận hành tối thiểu của tác vụ xóa; metadata này không được chứa nội dung hội thoại hoặc bản sao tri thức đã xóa.
- Cơ chế pháp lý/vận hành đối với bản Export người dùng đã tải về thiết bị cá nhân.

---

## 11. Quyết định A-08/A-09 — Kiến trúc truy xuất và đánh giá căn cứ

### CF-DEC-018 — Sử dụng Hybrid Retrieval cho Project Knowledge Base bằng PostgreSQL

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-004A`  
**Phương án:** B — PostgreSQL + pgvector + Full-Text Search, hợp nhất kết quả bằng RRF.  
**Ngày xác nhận:** 23/11/2026

#### 11.1. Nội dung quyết định

1.  Project Knowledge Base tiếp tục sử dụng PostgreSQL dùng chung đã được xác nhận tại CF-DEC-008. V6 không triển khai một Vector Database độc lập như Qdrant hoặc Weaviate.
2.  Sử dụng pgvector để lưu vector embedding và thực hiện tìm kiếm tương đồng ngữ nghĩa trên các Knowledge Chunk thuộc Project Knowledge Base.
3.  Sử dụng HNSW làm chỉ mục tìm kiếm vector gần đúng (approximate nearest-neighbor search) cho pgvector. Kiểu dữ liệu vector, số chiều và tham số HNSW cụ thể được chốt trong các quyết định/thiết kế tiếp theo.
4.  Sử dụng PostgreSQL Full-Text Search để tìm kiếm theo từ khóa; sử dụng GIN index trên dữ liệu `tsvector` phù hợp để hỗ trợ truy vấn toàn văn.
5.  Kết quả từ Vector Search và Full-Text Search được hợp nhất theo phương pháp Reciprocal Rank Fusion (RRF). V6 không triển khai Cross-Encoder hoặc một mô hình Reranker riêng trong pipeline này.
6.  Hai nhánh tìm kiếm chỉ được truy xuất dữ liệu thuộc đúng Project đã được Core Backend xác thực. Mọi kết quả phải còn khả dụng và được kiểm tra theo trạng thái nguồn trước khi đưa vào Context Compiler/prompt.
7.  Trạng thái xóa mềm của Knowledge Item phải có hiệu lực đối với truy xuất ngay khi thao tác có hiệu lực. Không được phụ thuộc vào việc xóa vector vật lý, cập nhật HNSW/GIN hoặc tác vụ đồng bộ nền đã hoàn tất hay chưa. Quy tắc này kế thừa và phải tuân thủ CF-DEC-013.
8.  Source of Truth tiếp tục là nguồn dữ liệu riêng, được truy xuất theo vai trò quyết định chính thức đã xác nhận tại CF-DEC-012; không gộp quyết định trong Source of Truth thành Knowledge Chunk của Project KB để tìm kiếm như tri thức tham khảo.
9.  Quyết định này chỉ chốt kiến trúc truy xuất cho Project Knowledge Base hình thành từ hội thoại trong V6. Không mở rộng phạm vi sang Platform RAG, tải tài liệu hoặc nguồn dữ liệu bên ngoài.

#### 11.2. Luồng truy xuất ở mức kiến trúc

```text
User gửi câu hỏi
       |
       v
Core xác thực User, quyền sở hữu và Project
       |
       v
Context Compiler chuẩn bị truy vấn
       |
       +---------------------------+
       |                           |
       v                           v
Vector Search                  Full-Text Search
pgvector + HNSW                PostgreSQL + GIN
       |                           |
       +-------------+-------------+
                     |
                     v
             Hợp nhất thứ hạng RRF
                     |
                     v
      Kiểm tra Project và trạng thái nguồn
                     |
                     v
      Chọn nội dung KB còn khả dụng/liên quan
                     |
                     v
      Kết hợp riêng với Conversation History
         và Source of Truth theo CF-DEC-012
                     |
                     v
              Tạo prompt Gemini
```

#### 11.3. Hệ quả kiến trúc

| Thành phần                                | Trách nhiệm/ràng buộc                                                                                                                  |
| ----------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------- |
| PostgreSQL                                | Tiếp tục là nơi lưu dữ liệu nghiệp vụ chính thức và dữ liệu truy xuất của Project KB; cách ly logic bằng `project_id` theo CF-DEC-008. |
| pgvector                                  | Lưu vector embedding và cung cấp phép tìm kiếm tương đồng vector.                                                                      |
| HNSW                                      | Cung cấp chỉ mục tìm kiếm vector gần đúng; cấu hình và cách xử lý lọc theo Project/trạng thái cần được xác định ở thiết kế kỹ thuật.   |
| PostgreSQL Full-Text Search / GIN         | Tìm kiếm theo từ khóa trên nội dung tri thức đã được chuẩn hóa thành dữ liệu tìm kiếm toàn văn.                                        |
| Retrieval Orchestrator / Context Compiler | Điều phối hai nhánh tìm kiếm, hợp nhất thứ hạng bằng RRF, áp dụng phạm vi Project và trạng thái nguồn trước khi tạo ngữ cảnh.          |
| Core Backend                              | Là nơi xác thực User, quyền sở hữu và Project; bảo đảm không có kết quả ngoài phạm vi được đưa vào prompt.                             |
| Source of Truth                           | Tiếp tục được truy xuất riêng; quyết định hiện hành có thẩm quyền cao hơn nội dung tham khảo trong Project KB.                         |
| Background processing                     | Có thể dọn vector/chỉ mục vật lý bất đồng bộ, nhưng không được làm chậm hiệu lực loại trừ dữ liệu đã xóa mềm khỏi truy xuất.           |

#### 11.4. Ranh giới quyết định

CF-DEC-018 không chốt các chi tiết sau; chúng tiếp tục được phân rã trong CF-OPEN-004:

- Quy tắc chia Knowledge Item thành Knowledge Chunk, kích thước chunk và overlap.
- Cách định dạng chỉ dẫn tác vụ cho query/document theo Gemini Embedding 2; yêu cầu cùng mô hình, số chiều và không gian vector được quy định tại CF-DEC-019.
- Cấu hình Full-Text Search phù hợp tiếng Việt, bao gồm tokenizer/tách từ, chuẩn hóa dấu và xử lý cụm từ/mã định danh.
- Cơ chế tạo/cập nhật embedding, retry, đồng bộ, rebuild và dọn vật lý chỉ mục.
- Số lượng candidate, tham số RRF, cách xử lý kết quả trùng và tham số HNSW/GIN.
- Schema vật lý, tên bảng/cột, SQL, API và công nghệ điều phối tác vụ nền.

Tài liệu tham khảo kỹ thuật:

- pgvector — HNSW và Hybrid Search: https://github.com/pgvector/pgvector
- PostgreSQL 16 — Preferred Index Types for Text Search: https://www.postgresql.org/docs/16/textsearch-indexes.html

### CF-DEC-019 — Sử dụng Gemini Embedding 2 với vector 1.536 chiều

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-004B`  
**Phương án:** A — Gemini Embedding 2 (`gemini-embedding-2`), đầu ra 1.536 chiều.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1. ContextFlow V6 sử dụng Gemini Embedding 2 (`gemini-embedding-2`) để tạo vector biểu diễn cho dữ liệu văn bản thuộc Project Knowledge Base.
2. Số chiều đầu ra được cố định ở 1.536 chiều trong V6. Cấu hình này tương ứng với kiểu `vector(1536)` của pgvector và tương thích với kiến trúc HNSW đã chọn tại CF-DEC-018.
3. Cùng một mô hình, số chiều và không gian vector phải được sử dụng nhất quán khi tạo embedding cho Knowledge Chunk và embedding cho câu hỏi truy xuất. Không so sánh trực tiếp vector được tạo bởi mô hình hoặc cấu hình không tương thích.
4. Tên mô hình, số chiều và thông tin cấu hình cần được lưu cùng metadata của embedding để có thể nhận diện cấu hình đã tạo ra vector.
5. Khi thay đổi mô hình hoặc số chiều, hệ thống không được trộn vector cũ và mới trong cùng một phép tìm kiếm. Việc chuyển đổi phải có kế hoạch tạo lại embedding và cập nhật chỉ mục tương ứng; quy trình chi tiết thuộc CF-OPEN-004D.
6. Gemini Embedding 2 có mức sử dụng miễn phí theo bảng giá Gemini API tại thời điểm xác nhận. Việc sử dụng thực tế vẫn phụ thuộc hạn mức, khả năng cung cấp model, điều khoản và chính sách dữ liệu hiện hành của Google. Không coi Free Tier là cam kết miễn phí hoặc hạn mức cố định lâu dài.
7. Người dùng đã chọn phương án này sau khi cân nhắc chi phí. Tuy nhiên, quyết định này không chốt chính sách phân bổ API Key giữa khóa nền tảng và khóa người dùng; nội dung đó thuộc CF-OPEN-006.
8. Do Free Tier có chính sách dữ liệu riêng của nhà cung cấp, việc sử dụng với dữ liệu thật cần tuân thủ chính sách dữ liệu và yêu cầu đồng ý phù hợp. Đây là lưu ý vận hành, không thay đổi quyết định mô hình Embedding.

#### Hệ quả kiến trúc

| Thành phần            | Quy tắc                                                                                               |
| --------------------- | ----------------------------------------------------------------------------------------------------- |
| Embedding Provider    | Google Gemini API, model `gemini-embedding-2`.                                                        |
| Output dimensionality | 1.536 chiều.                                                                                          |
| pgvector              | Sử dụng kiểu vector tương ứng `vector(1536)`; chi tiết schema vật lý thuộc tài liệu thiết kế dữ liệu. |
| HNSW                  | Tiếp tục dùng chỉ mục HNSW theo CF-DEC-018; tham số vận hành chưa được chốt.                          |
| Query embedding       | Dùng cùng model và số chiều với embedding của Knowledge Chunk.                                        |
| Model metadata        | Ghi nhận model và cấu hình để kiểm soát tương thích và phục vụ tái tạo chỉ mục.                       |
| Model/API key routing | Không được suy diễn từ quyết định này; tiếp tục xử lý tại CF-OPEN-006.                                |

#### Ranh giới quyết định

CF-DEC-019 không chốt:

- Cách xây dựng nội dung chỉ dẫn (instruction/prefix) cho query và document.
- Quy tắc chia Knowledge Item/Turn thành Knowledge Chunk, kích thước và overlap.
- Cơ chế tạo embedding bất đồng bộ, retry, idempotency, đồng bộ, rebuild và dọn chỉ mục.
- Việc chọn khóa nền tảng hay khóa Gemini do người dùng cung cấp cho từng tác vụ.
- Chính sách dữ liệu, hạn mức và phương án chuyển sang Paid Tier khi vượt Free Tier; các nội dung này phải được xử lý theo chính sách nhà cung cấp và CF-OPEN-006.

Tài liệu tham khảo:

- Gemini API Pricing: https://ai.google.dev/gemini-api/docs/pricing/
- Gemini Embedding 2: https://ai.google.dev/gemini-api/docs/embeddings

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

Phần quyết định phía trên được khôi phục nguyên văn từ V2.3, bản ghi xác nhận ngày 23/11/2026. Tham chiếu CF-OPEN-006 về việc phân bổ khóa đã được giải quyết sau đó tại CF-DEC-039. Platform Credential và đường gọi của cả Embedding Worker lẫn Query Embedding áp dụng theo CF-DEC-042. Model và số chiều đã xác nhận tiếp tục là `gemini-embedding-2`, 1.536 chiều. [V2.3](https://chatgpt.com/library?file_id=libfile_7169aa2bcb708191ab83af8672726b78&account_id=personal)

### CF-DEC-020 — Chia Knowledge Chunk theo cấu trúc và ý nghĩa hội thoại

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-004C`  
**Phương án:** B — Chia theo cấu trúc và ý nghĩa; kết hợp chia nhỏ dự phòng theo token khi Chunk quá dài.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  Project Knowledge Base phải ưu tiên chia nội dung theo cấu trúc và đơn vị ý nghĩa của hội thoại, không áp dụng chia cắt cố định theo số token cho toàn bộ dữ liệu.
2.  Với trao đổi hỏi–đáp, hệ thống phải giữ quan hệ giữa câu hỏi, phần trả lời và ngữ cảnh trực tiếp cần thiết để hiểu đúng. Không tách câu trả lời khỏi câu hỏi nếu việc tách làm mất nghĩa hoặc khiến thông tin không còn tự diễn giải được.
3.  Với nội dung dài, ưu tiên ranh giới tự nhiên như đoạn văn, tiêu đề, danh sách, phần lập luận hoặc đơn vị tri thức độc lập. Tránh chia giữa câu, giữa một ý đang diễn giải hoặc giữa các bước có quan hệ phụ thuộc.
4.  Khi một đơn vị ý nghĩa vẫn vượt kích thước xử lý phù hợp, hệ thống được phép chia nhỏ dự phòng theo token. Việc chia dự phòng phải ưu tiên ranh giới câu/đoạn và có thể dùng overlap có kiểm soát để giảm mất ngữ cảnh ở ranh giới.
5.  Nội dung nguồn phải được giữ nguyên. Chunking không được tự ý viết lại, tóm tắt, sửa nghĩa hoặc loại bỏ thông tin khỏi nội dung gốc. Mọi chuẩn hóa phục vụ tìm kiếm phải được lưu tách biệt, không thay thế nội dung nguồn.
6.  Mỗi Knowledge Chunk phải giữ metadata nguồn đủ để truy ngược tối thiểu đến Project, Knowledge Item, nguồn hội thoại và vị trí tương ứng trong nguồn. Các định danh và trường vật lý cụ thể được chốt trong thiết kế dữ liệu.
7.  Các Chunk thuộc cùng một Knowledge Item phải giữ quan hệ với Knowledge Item cha; Chunk không phải bản ghi tri thức độc lập tách khỏi nguồn gốc và vòng đời của Knowledge Item.
8.  Khi Knowledge Item bị xóa mềm hoặc không còn khả dụng, mọi Chunk trực thuộc phải bị loại khỏi kết quả truy xuất ngay theo CF-DEC-013 và CF-DEC-018, không phụ thuộc việc embedding hoặc chỉ mục vật lý đã được dọn hay chưa.
9.  Kích thước mục tiêu, ngưỡng tối đa, overlap, cách đếm token và quy tắc xử lý nội dung quá ngắn/quá dài chưa được cố định bằng con số trong quyết định này. Các thông số phải được xác định và kiểm chứng ở thiết kế kỹ thuật/thử nghiệm trên dữ liệu hội thoại thực tế.
10. Chunking trong V6 không sử dụng AI để diễn giải lại hoặc tạo nội dung mới. Việc phân đoạn dựa trên cấu trúc và quy tắc xác định; cô đọng tri thức là quy trình riêng theo các quyết định về xóa Main Stage/Conversation.

#### Hệ quả kiến trúc

| Thành phần          | Trách nhiệm/ràng buộc                                                                                               |
| ------------------- | ------------------------------------------------------------------------------------------------------------------- |
| Knowledge Item      | Giữ nội dung tri thức gốc cùng nguồn gốc và trạng thái vòng đời.                                                    |
| Chunking component  | Phân đoạn theo cấu trúc và ý nghĩa hội thoại; dùng token-based splitting làm phương án dự phòng cho đơn vị quá dài. |
| Knowledge Chunk     | Lưu một phần nội dung nguyên gốc, có liên kết đến Knowledge Item và vị trí nguồn.                                   |
| Embedding pipeline  | Tạo embedding cho từng Chunk sau khi phân đoạn; tuân thủ model và số chiều tại CF-DEC-019.                          |
| Retrieval           | Trả về Chunk phù hợp nhưng phải kiểm tra trạng thái của Knowledge Item cha trước khi đưa vào ngữ cảnh.              |
| Source traceability | Duy trì khả năng truy ngược từ Chunk đến Turn/nguồn hội thoại; schema cụ thể thuộc tài liệu thiết kế dữ liệu.       |

#### Ranh giới quyết định

CF-DEC-020 không chốt:

- Kích thước chunk mục tiêu/tối đa, overlap và bộ đếm token cụ thể.
- Cấu trúc bảng, tên cột, khóa ngoại và định dạng metadata vật lý.
- Cách tạo/cập nhật embedding, xử lý lỗi API, retry, đồng bộ, rebuild và dọn vật lý chỉ mục; các nội dung này thuộc CF-OPEN-004D.
- Cấu hình tìm kiếm toàn văn tiếng Việt được giải quyết tại CF-DEC-022; schema, biểu thức chuẩn hóa và chi tiết triển khai chỉ mục thuộc thiết kế dữ liệu/Retrieval.
- Số lượng chunk/candidate đưa vào prompt.

### CF-DEC-021 — Vòng đời Embedding và chỉ mục bằng Transactional Outbox và Background Worker

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-004D`  
**Phương án:** B — PostgreSQL Transactional Outbox + Spring Boot Background Worker.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  Việc tạo và cập nhật Embedding cho Project Knowledge Base được thực hiện bất đồng bộ. Luồng chat và thao tác lưu Knowledge Item không phải chờ toàn bộ Embedding hoàn tất.
2.  PostgreSQL là nơi lưu dữ liệu nghiệp vụ và sự kiện Outbox. Việc ghi thay đổi Knowledge Item/Chunk cùng sự kiện yêu cầu xử lý Embedding phải nằm trong cùng một giao dịch cơ sở dữ liệu để tránh trạng thái đã lưu dữ liệu nhưng mất yêu cầu xử lý.
3.  Spring Boot Background Worker đọc và xử lý sự kiện Outbox, kiểm tra tính hợp lệ của nguồn trước khi gọi Gemini Embedding 2, sau đó lưu vector theo cấu hình CF-DEC-019.
4.  Worker phải có tính lặp an toàn (idempotency). Việc nhận hoặc xử lý lặp một sự kiện không được tạo nhiều Embedding đang hoạt động cho cùng Chunk, phiên bản nội dung, mô hình và cấu hình embedding. Khóa idempotency và ràng buộc dữ liệu cụ thể được xác định ở thiết kế dữ liệu.
5.  Worker phải hỗ trợ thử lại lỗi tạm thời với thời gian chờ tăng dần (exponential backoff), ghi nhận lỗi và trạng thái xử lý. Không quy định số lần thử cố định trong quyết định này; ngưỡng, phân loại lỗi và thao tác phục hồi được xác định ở thiết kế kỹ thuật.
6.  Trước khi lưu kết quả từ Gemini, Worker phải kiểm tra lại Project còn hoạt động, Knowledge Item/Chunk còn khả dụng, phiên bản nội dung vẫn khớp với phiên bản đã gửi đi xử lý và Index Generation đích vẫn hợp lệ. Kết quả đến muộn hoặc không còn khớp phải bị loại, không được kích hoạt truy xuất.
7.  Trạng thái truy xuất không được suy ra chỉ từ việc vector tồn tại. Một Chunk chỉ được tham gia truy xuất khi Embedding hợp lệ, trạng thái xử lý đã sẵn sàng, phiên bản nội dung và Index Generation phù hợp, đồng thời Knowledge Item cha và Project vẫn khả dụng.
8.  Khi nguồn bị xóa mềm hoặc vô hiệu hóa theo CF-DEC-013, CF-DEC-016 hoặc CF-DEC-017, việc loại khỏi truy xuất phải có hiệu lực ngay từ trạng thái nguồn. Không chờ Worker, việc xóa vector vật lý hoặc việc cập nhật HNSW/GIN. Tác vụ nền chỉ chịu trách nhiệm dọn phần dữ liệu vật lý còn lại.
9.  Khi nội dung Chunk thay đổi, Embedding gắn với nội dung cũ không được đại diện cho nội dung mới. Hệ thống phải tạo Embedding cho phiên bản nội dung mới; trong thời gian chưa sẵn sàng, không được trả nội dung cũ như thể đó là nội dung hiện hành.
10. Index Generation được dùng để quản lý một tập chỉ mục/Embedding nhất quán trong các đợt tạo lại hoặc chuyển đổi. Với việc tái tạo chỉ mục kỹ thuật mà nội dung nguồn không đổi, có thể giữ generation đang hoạt động cho đến khi generation mới hoàn tất và được chuyển đổi. Với thay đổi nội dung hoặc nguồn bị vô hiệu hóa, dữ liệu cũ phải bị loại khỏi truy xuất ngay theo trạng thái nguồn, không được giữ lại chỉ vì generation mới chưa hoàn tất.
11. Quy trình dọn vật lý phải có khả năng tiếp tục sau lỗi và không được làm dữ liệu đã vô hiệu hóa xuất hiện trở lại. Khi Project chuyển sang `DELETING`, mọi Worker phải từ chối ghi kết quả mới cho Project đó theo CF-DEC-017.
12. V6 không triển khai Kafka, RabbitMQ hoặc Redis chỉ để điều phối tác vụ Embedding. Outbox và Worker được triển khai bằng PostgreSQL và Spring Boot. Quyết định này không cấm sử dụng các công nghệ đó cho một nhu cầu độc lập khác nếu có quyết định phạm vi riêng.
13. Cấu trúc bảng Outbox, trạng thái vật lý chi tiết, lịch chạy Worker, kích thước lô, giới hạn retry, cơ chế khóa/lease, lịch dọn và chiến lược partition chưa được chốt tại đây; các nội dung này thuộc thiết kế dữ liệu và triển khai.

#### Hệ quả kiến trúc

| Thành phần                    | Trách nhiệm/ràng buộc                                                                                     |
| ----------------------------- | --------------------------------------------------------------------------------------------------------- |
| Core Backend                  | Ghi thay đổi Knowledge Item/Chunk và sự kiện Outbox trong cùng giao dịch PostgreSQL.                      |
| Outbox                        | Lưu bền vững yêu cầu tạo/cập nhật Embedding để Worker có thể tiếp tục sau lỗi hoặc khởi động lại.         |
| Spring Boot Background Worker | Đọc sự kiện, kiểm tra nguồn, gọi Gemini, lưu kết quả, cập nhật trạng thái và thử lại lỗi phù hợp.         |
| Embedding record              | Phải liên kết với Chunk version, model, dimensionality và Index Generation tương ứng.                     |
| Idempotency                   | Ngăn sự kiện lặp tạo bản ghi Embedding hoạt động trùng lặp.                                               |
| Retrieval                     | Chỉ nhận Chunk có Embedding hợp lệ và nguồn còn khả dụng; trạng thái nguồn là điều kiện loại trừ ưu tiên. |
| Cleanup                       | Dọn vector và dữ liệu chỉ mục vật lý sau khi đã vô hiệu hóa truy xuất; hỗ trợ tiếp tục sau lỗi.           |

#### Kiểm tra nhất quán với các quyết định trước

- **CF-DEC-018:** Không thay đổi PostgreSQL + pgvector/HNSW + Full-Text Search/GIN + RRF. Outbox/Worker chỉ bổ sung vòng đời tạo và cập nhật Embedding, không thay kiến trúc truy xuất.
- **CF-DEC-019:** Mọi Embedding tiếp tục dùng Gemini Embedding 2 (`gemini-embedding-2`) với vector 1.536 chiều; query và document phải tương thích cùng mô hình/cấu hình.
- **CF-DEC-020:** Worker nhận Chunk đã được phân đoạn theo cấu trúc và ý nghĩa; không viết lại nội dung nguồn hoặc tự thay đổi quy tắc Chunking.
- **CF-DEC-013/017:** Xóa mềm và xóa Project phải vô hiệu hóa truy xuất ngay; kết quả AI đến muộn không được ghi ngược dữ liệu vào nguồn đã vô hiệu hóa.

#### Ranh giới quyết định

CF-DEC-021 không chốt số lần retry, thời gian backoff, kích thước batch, schema Outbox/Embedding, cách triển khai lease/locking, lịch dọn, thời gian lưu log lỗi hoặc cấu hình vận hành. Các nội dung này thuộc thiết kế dữ liệu và triển khai kỹ thuật.

### CF-DEC-022 — Cấu hình Full-Text Search tiếng Việt bằng PostgreSQL Unaccent và Simple

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-004E`  
**Phương án:** A — PostgreSQL Full-Text Search + `unaccent` + `simple`, GIN và trường tìm kiếm riêng cho mã định danh/thuật ngữ kỹ thuật.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  V6 tiếp tục sử dụng PostgreSQL Full-Text Search làm nhánh tìm kiếm từ khóa trong kiến trúc Hybrid Retrieval đã xác nhận tại CF-DEC-018. Chỉ mục toàn văn sử dụng GIN.
2.  Nội dung hội thoại và Knowledge Chunk gốc phải được giữ nguyên. Hệ thống tạo dữ liệu chuẩn hóa riêng phục vụ tìm kiếm; dữ liệu chuẩn hóa không được ghi đè, thay thế hoặc trở thành bản nội dung gốc.
3.  Cấu hình tìm kiếm tiếng Việt sử dụng `unaccent` để chuẩn hóa khác biệt dấu và `simple` để tránh áp dụng quy tắc stemming không phù hợp với tiếng Việt hoặc thuật ngữ kỹ thuật. Cách cấu hình cụ thể phải bảo đảm cùng quy tắc chuẩn hóa được áp dụng nhất quán cho dữ liệu lập chỉ mục và truy vấn.
4.  Nhánh Full-Text Search phải hỗ trợ tìm kiếm cụm từ có xét thứ tự từ khi truy vấn yêu cầu tìm một cụm. Không được mặc định mọi truy vấn đều là tìm kiếm cụm từ; cách diễn giải truy vấn thường và truy vấn cụm phải được phân biệt ở tầng truy xuất.
5.  Mã định danh và thuật ngữ kỹ thuật như mã quyết định, tên lớp, tên bảng, tên biến, tên API hoặc chuỗi định danh có dấu phân cách phải có trường/dữ liệu tìm kiếm riêng để hỗ trợ tra cứu chính xác. Không phụ thuộc hoàn toàn vào `tsvector` để bảo toàn nguyên dạng các chuỗi này.
6.  Dữ liệu tìm kiếm chuẩn hóa và trường thuật ngữ kỹ thuật phải duy trì liên kết với Knowledge Chunk và Knowledge Item nguồn. Khi nguồn bị xóa mềm hoặc vô hiệu hóa, các dữ liệu tìm kiếm tương ứng phải bị loại khỏi kết quả ngay theo CF-DEC-013, CF-DEC-018 và CF-DEC-021.
7.  Kết quả Full-Text Search tiếp tục được hợp nhất với kết quả Vector Search bằng RRF theo CF-DEC-018. Quyết định này không thay đổi mô hình Embedding, số chiều vector, Chunking hoặc vòng đời Outbox/Worker đã chốt tại CF-DEC-019 đến CF-DEC-021.
8.  V6 không triển khai PGroonga hoặc một bộ phân đoạn từ tiếng Việt riêng ở tầng ứng dụng. Việc bổ sung các công nghệ này cần một quyết định thay đổi phạm vi/kiến trúc dựa trên kết quả đánh giá thực nghiệm.
9.  Quyết định này không khẳng định `unaccent` + `simple` giải quyết hoàn toàn phân đoạn từ tiếng Việt, từ đồng nghĩa, lỗi chính tả hoặc mọi biến thể thuật ngữ. Các giới hạn đó phải được phản ánh trong tiêu chí đánh giá chất lượng truy xuất.

#### Hệ quả kiến trúc

| Thành phần                  | Trách nhiệm/ràng buộc                                                                                                                             |
| --------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------- |
| Nội dung nguồn              | Lưu nguyên văn; không bị biến đổi bởi quá trình chuẩn hóa tìm kiếm.                                                                               |
| Search normalization        | Tạo biểu diễn chuẩn hóa riêng bằng `unaccent` và cấu hình `simple`; áp dụng nhất quán cho dữ liệu lập chỉ mục và truy vấn.                        |
| Full-Text Search            | Sử dụng PostgreSQL `tsvector`/`tsquery` và GIN để tìm kiếm từ khóa; hỗ trợ truy vấn cụm từ khi phù hợp.                                           |
| Technical identifier search | Lưu/truy vấn mã định danh và thuật ngữ kỹ thuật qua trường tìm kiếm riêng; chi tiết schema và loại index vật lý được xác định ở thiết kế dữ liệu. |
| Retrieval Orchestrator      | Điều phối tìm kiếm từ khóa, tìm kiếm cụm từ, tra cứu định danh và Vector Search; hợp nhất thứ hạng theo RRF tại CF-DEC-018.                       |
| Embedding pipeline          | Không thay đổi; tiếp tục tuân thủ CF-DEC-019 đến CF-DEC-021.                                                                                      |
| Lifecycle filtering         | Kiểm tra Project, Knowledge Item và Chunk còn khả dụng trước khi đưa kết quả vào Context Compiler; không chờ dọn chỉ mục vật lý.                  |

#### Ranh giới quyết định

CF-DEC-022 không chốt schema vật lý, tên cột, biểu thức generated column, cách triển khai trigger/application update, cấu trúc bảng thuật ngữ, cấu hình parser cụ thể, cách phân loại truy vấn, trọng số RRF, giới hạn candidate hoặc tham số GIN. Không chốt cơ chế sửa lỗi chính tả, đồng nghĩa hay phân đoạn từ tiếng Việt chuyên sâu. Các nội dung này thuộc thiết kế dữ liệu, thiết kế Retrieval và kiểm chứng chất lượng.

### CF-DEC-023 — Kích hoạt các nhánh truy xuất song song cho Project Knowledge Base

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-024A`  
**Phương án:** A — Luôn chạy song song Vector Search và Full-Text Search; Exact Lookup là nhánh bổ trợ có điều kiện.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  Mỗi truy vấn Project Knowledge Base phải kích hoạt đồng thời Vector Search và Full-Text Search. Không dùng kết quả phân loại ý định của AI làm điều kiện để bỏ qua một trong hai nhánh này.
2.  Vector Search tiếp tục sử dụng Gemini Embedding 2 với vector 1.536 chiều và pgvector/HNSW theo CF-DEC-018 và CF-DEC-019.
3.  Full-Text Search tiếp tục sử dụng PostgreSQL `unaccent` + `simple`, GIN, tìm kiếm cụm từ và dữ liệu tìm kiếm riêng cho mã định danh/thuật ngữ kỹ thuật theo CF-DEC-022.
4.  Exact Lookup được kích hoạt bổ trợ khi Query Processor nhận diện được mã định danh hoặc thuật ngữ cần tra cứu chính xác. Exact Lookup không thay thế hai nhánh tìm kiếm luôn chạy và không tạo ra một nguồn tri thức độc lập.
5.  Kết quả Vector Search và Full-Text Search được hợp nhất theo RRF như CF-DEC-018. Cách đưa kết quả Exact Lookup vào danh sách hợp nhất, mức ưu tiên và quy tắc xử lý nhiều kết quả trùng khớp chưa được chốt tại quyết định này; chuyển sang CF-OPEN-024B và thiết kế Retrieval chi tiết.
6.  Tất cả nhánh tìm kiếm phải áp dụng cùng ranh giới Project và quyền truy cập. Chỉ Knowledge Item/Chunk còn khả dụng mới được phép đi tiếp; trạng thái nguồn phải được kiểm tra trước khi kết quả được đưa vào Context Compiler, không phụ thuộc việc dọn chỉ mục vật lý đã hoàn tất hay chưa.
7.  Conversation hiện tại có thể cung cấp tín hiệu về chủ đề và ngữ cảnh để xếp hạng hoặc lựa chọn kết quả, nhưng không được dùng làm bộ lọc loại bỏ mặc định tri thức liên quan thuộc Conversation khác trong cùng Project, theo CF-DEC-012.
8.  Project Knowledge Base có thể chứa đề xuất, phương án từng thảo luận và thông tin cũ. Kết quả tìm kiếm từ KB không tự trở thành quyết định chính thức. Source of Truth vẫn là nguồn chính thức duy nhất xác định quyết định hiện hành theo CF-DEC-012.
9.  Quyết định này không chốt số lượng candidate của từng nhánh, giới hạn kết quả Exact Lookup, trọng số/tham số RRF, cách khử trùng lặp, ngưỡng liên quan, thuật toán xếp hạng bổ sung hoặc số Chunk cuối cùng đưa vào Context Compiler. Các nội dung này được xử lý ở CF-OPEN-024B và các quyết định tiếp theo.

#### Hệ quả kiến trúc

| Thành phần                     | Trách nhiệm/ràng buộc                                                                                                                           |
| ------------------------------ | ----------------------------------------------------------------------------------------------------------------------------------------------- |
| Query Processor                | Chuẩn bị truy vấn và nhận diện mã định danh/thuật ngữ có thể cần Exact Lookup; không được tự quyết định bỏ Vector Search hoặc Full-Text Search. |
| Vector Search                  | Luôn chạy cho truy vấn Project KB; dùng model, số chiều và chỉ mục đã chốt.                                                                     |
| Full-Text Search               | Luôn chạy song song với Vector Search; tuân thủ cấu hình tiếng Việt và dữ liệu định danh riêng.                                                 |
| Exact Lookup                   | Chạy có điều kiện khi phát hiện mã định danh hoặc thuật ngữ cần khớp chính xác; là nhánh bổ trợ.                                                |
| Retrieval Orchestrator         | Điều phối các nhánh, nhận kết quả, hợp nhất Vector và Full-Text bằng RRF; cách kết hợp Exact Lookup được để mở.                                 |
| Lifecycle/Authorization Filter | Giới hạn đúng Project, quyền và trạng thái khả dụng trước khi chuyển kết quả sang Context Compiler.                                             |
| Source of Truth                | Được truy xuất/đối chiếu theo chính sách riêng; kết quả KB không được ghi đè hoặc thay thế quyết định chính thức.                               |

#### Kiểm tra nhất quán

- **CF-DEC-012:** Tương thích. Project KB tiếp tục dùng chung xuyên Conversation/Main; Conversation hiện tại chỉ là tín hiệu ngữ cảnh, không phải ranh giới truy xuất. Source of Truth tiếp tục là nguồn quyết định hiện hành duy nhất.
- **CF-DEC-018:** Tương thích. Hai nhánh Hybrid Retrieval đã chọn vẫn được hợp nhất bằng RRF; không thêm Vector Database riêng hoặc Reranker.
- **CF-DEC-019:** Không thay đổi Gemini Embedding 2 và vector 1.536 chiều.
- **CF-DEC-020:** Không thay đổi cách chia Chunk theo cấu trúc và ý nghĩa hội thoại.
- **CF-DEC-021:** Không thay đổi Outbox, Background Worker, idempotency, retry hoặc Index Generation.
- **CF-DEC-022:** Không thay đổi cấu hình Full-Text Search tiếng Việt, GIN, `unaccent` + `simple` và trường định danh/thuật ngữ kỹ thuật.

#### Ranh giới quyết định

CF-DEC-023 chỉ xác nhận chiến lược kích hoạt nhánh tìm kiếm. Không chốt số lượng kết quả, tham số RRF, cách xếp hạng Exact Lookup, ngưỡng điểm, cách khử trùng lặp, tiêu chí chọn Chunk cuối cùng hoặc cách biên dịch prompt. Không thay đổi Source of Truth và không cho phép AI tự xác nhận quyết định.

---

### CF-DEC-024 — Số lượng candidate và giới hạn kết quả truy xuất Project Knowledge Base

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-024B`  
**Phương án:** A — Số lượng candidate cố định làm cấu hình khởi đầu.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  V6 sử dụng số lượng candidate cố định làm cấu hình khởi đầu cho mỗi truy vấn Project Knowledge Base; các giá trị có thể được điều chỉnh sau khi đánh giá chất lượng truy xuất trên bộ câu hỏi thực tế.
2.  Vector Search lấy tối đa **20 candidate** cho mỗi truy vấn.
3.  Full-Text Search lấy tối đa **20 candidate** cho mỗi truy vấn.
4.  Exact Lookup lấy tối đa **10 kết quả** khi được kích hoạt theo CF-DEC-023.
5.  Kết quả Vector Search và Full-Text Search được hợp nhất bằng RRF theo CF-DEC-018; sau bước RRF, danh sách hợp nhất được giới hạn tối đa **20 kết quả**.
6.  Kết quả Exact Lookup phải được bảo toàn như một tập candidate khớp chính xác riêng, không mặc định đưa thứ hạng của chúng trực tiếp vào phép tính RRF. Cách kết hợp tập Exact Lookup với danh sách sau RRF và xử lý kết quả trùng được chốt tại CF-DEC-025; công thức điểm và trọng số chi tiết vẫn để mở cho thiết kế/đánh giá tiếp theo.
7.  Các giới hạn trên là giới hạn candidate ở tầng truy xuất, không phải số Chunk bắt buộc phải đưa vào Gemini. Context Compiler tiếp tục lựa chọn nội dung dựa trên các chính sách liên quan và ngân sách ngữ cảnh sẽ được xác định ở các quyết định tiếp theo.
8.  Mọi candidate vẫn phải tuân thủ ranh giới Project, quyền truy cập và kiểm tra trạng thái khả dụng của Project/Knowledge Item/Chunk trước khi được sử dụng; giới hạn số lượng không thay thế các kiểm tra này.

#### Hệ quả kiến trúc

| Thành phần             | Trách nhiệm/ràng buộc                                                                                                                |
| ---------------------- | ------------------------------------------------------------------------------------------------------------------------------------ |
| Vector Search          | Trả tối đa 20 candidate theo mức độ tương đồng vector.                                                                               |
| Full-Text Search       | Trả tối đa 20 candidate theo thứ hạng tìm kiếm toàn văn.                                                                             |
| Exact Lookup           | Khi được kích hoạt, trả tối đa 10 kết quả khớp chính xác và giữ chúng trong tập candidate riêng để không bị mất do RRF.              |
| RRF Merger             | Chỉ hợp nhất thứ hạng Vector Search và Full-Text Search; danh sách sau hợp nhất tối đa 20 kết quả.                                   |
| Retrieval Orchestrator | Quản lý ba tập candidate, duy trì ranh giới dữ liệu và chuyển các tập kết quả sang bước xử lý tiếp theo.                             |
| Context Compiler       | Không mặc định đưa toàn bộ candidate vào prompt; lựa chọn cuối cùng theo chính sách truy xuất và ngân sách ngữ cảnh được chốt riêng. |

#### Ranh giới quyết định

CF-DEC-024 không chốt tham số `k` của RRF, trọng số hoặc quy tắc ưu tiên Exact Lookup, cách khử trùng lặp giữa các tập candidate, ngưỡng liên quan, số Chunk cuối cùng đưa vào Context Compiler, ngân sách Token hoặc chiến lược truy xuất thích ứng. Các nội dung này tiếp tục được xử lý ở CF-OPEN-024D và các quyết định A-09/A-10/A-11 liên quan.

### CF-DEC-025 — Hợp nhất Exact Lookup với RRF và khử trùng lặp candidate

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-024C`  
**Phương án:** B — Bảo toàn Exact Lookup và xếp hạng cuối theo ngữ cảnh bằng quy tắc xác định ở Backend.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  Kết quả Exact Lookup tiếp tục được duy trì thành tập candidate riêng, không đưa thứ hạng Exact Lookup trực tiếp vào phép tính RRF.
2.  Sau khi có danh sách tối đa 20 kết quả từ RRF và tối đa 10 kết quả Exact Lookup, Retrieval Orchestrator hợp nhất hai tập để xử lý ở bước xếp hạng cuối.
3.  Việc xếp hạng cuối sử dụng bộ quy tắc xác định ở Backend, xét các tín hiệu phù hợp với truy vấn, gồm mức liên quan, mức khớp chính xác với đối tượng/thuật ngữ được yêu cầu và loại nguồn. CF-DEC-025 không chốt công thức điểm, trọng số hoặc thứ tự ưu tiên chi tiết; các thông số đó phải được xác định và đánh giá trong thiết kế/kiểm thử truy xuất tiếp theo.
4.  Không sử dụng LLM để chấm điểm hoặc xếp hạng lại candidate trong V6 theo quyết định này.
5.  Khi cùng một Knowledge Chunk xuất hiện trong nhiều tập candidate, hệ thống chỉ giữ một bản ghi candidate logic theo định danh Chunk, đồng thời bảo toàn metadata về tất cả nhánh đã tìm thấy Chunk đó và thứ hạng tương ứng ở từng nhánh.
6.  Exact Match không đồng nghĩa với thẩm quyền của nguồn. Việc một nội dung trong Project KB chứa chính xác mã quyết định hoặc thuật ngữ không làm nội dung đó trở thành quyết định chính thức. Source of Truth vẫn là nguồn chính thức duy nhất xác định quyết định hiện hành theo CF-DEC-012.
7.  Candidate sau hợp nhất vẫn phải tuân thủ ranh giới Project, quyền truy cập và trạng thái khả dụng của Project/Knowledge Item/Chunk. Nội dung đã bị vô hiệu hóa hoặc xóa mềm không được đưa vào ngữ cảnh, bất kể điểm xếp hạng hoặc mức khớp chính xác.

#### Hệ quả kiến trúc

| Thành phần                | Trách nhiệm/ràng buộc                                                                                                             |
| ------------------------- | --------------------------------------------------------------------------------------------------------------------------------- |
| Exact Lookup              | Trả tập candidate khớp chính xác riêng; không tự quyết định thẩm quyền tri thức.                                                  |
| RRF Merger                | Chỉ hợp nhất thứ hạng Vector Search và Full-Text Search theo CF-DEC-018; không nhận thứ hạng Exact Lookup làm đầu vào RRF.        |
| Candidate Deduplicator    | Hợp nhất candidate trùng theo định danh Chunk; giữ dấu vết nhánh tìm kiếm và thứ hạng gốc.                                        |
| Final Ranker              | Xếp hạng bằng quy tắc xác định ở Backend; không gọi LLM để rerank trong V6.                                                       |
| Source of Truth Retrieval | Truy xuất và áp dụng nguồn quyết định chính thức độc lập; không suy ra quyết định hiện hành từ nội dung KB chỉ vì có exact match. |
| Context Compiler          | Nhận candidate đã lọc/xếp hạng; lựa chọn nội dung cuối cùng theo các chính sách truy xuất và ngân sách ngữ cảnh được chốt riêng.  |

#### Ranh giới quyết định

CF-DEC-025 chưa chốt công thức tính điểm cuối, trọng số giữa các tín hiệu, ngưỡng loại candidate, quy tắc phân giải nhiều kết quả Exact Lookup cùng khớp, số lượng Chunk cuối cùng đưa vào Context Compiler hoặc ngân sách Token. Các nội dung này tiếp tục được xử lý trong các quyết định A-09/A-10/A-11 liên quan.

### CF-DEC-026 — Quản lý hiệu lực quyết định và truy xuất tri thức cũ theo mục đích

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-024D`  
**Phương án:** C — Source of Truth quản lý trạng thái và quan hệ thay thế; truy xuất theo mục đích câu hỏi.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  Source of Truth (SoT) tiếp tục là nguồn chính thức duy nhất xác định quyết định nào của Project đang có hiệu lực. SoT chịu trách nhiệm lưu trạng thái hiệu lực và quan hệ thay thế giữa các quyết định; không tạo một bộ quản lý trạng thái quyết định song song với SoT.
2.  Chỉ quyết định được người dùng xác nhận mới được ghi nhận hoặc thay đổi trong SoT. Khi người dùng xác nhận một quyết định thay thế quyết định trước đó, SoT phải ghi nhận quyết định mới và quan hệ thay thế tới quyết định cũ; lịch sử quyết định cũ được giữ lại để truy vết, không tiếp tục được xem là quyết định hiện hành.
3.  Với câu hỏi về trạng thái, cấu hình hoặc quyết định hiện tại của Project, mặc định chỉ đưa các quyết định đang có hiệu lực từ SoT vào ngữ cảnh trả lời. Quyết định đã bị thay thế hoặc không còn hiệu lực không được đưa vào nhóm căn cứ hiện hành.
4.  Với câu hỏi rõ ràng về lịch sử, so sánh phương án trước/sau hoặc lý do thay đổi, hệ thống được phép truy xuất các quyết định cũ từ SoT và các nội dung thảo luận liên quan trong Project KB. Các nội dung lịch sử phải được gắn nhãn/ngữ cảnh lịch sử rõ ràng và không được trình bày như quyết định hiện hành.
5.  Project KB tiếp tục lưu tri thức, căn cứ, đề xuất và lịch sử thảo luận còn khả dụng theo CF-DEC-012. Nội dung KB không có thẩm quyền tạo, thay đổi, thu hồi hoặc ghi đè quyết định trong SoT, kể cả khi nội dung đó chứa mã quyết định hoặc được tìm thấy bằng Exact Lookup.
6.  Không áp dụng trạng thái quyết định như `ACTIVE`, `SUPERSEDED`, `REVOKED` hoặc `HISTORICAL` trực tiếp cho mọi Knowledge Chunk. Trạng thái hiệu lực thuộc về bản ghi quyết định trong SoT. Project KB chỉ giữ nội dung và metadata nguồn; nếu cần liên kết một nội dung KB với quyết định, liên kết đó không làm thay đổi thẩm quyền hoặc trạng thái của quyết định trong SoT.
7.  Việc truy xuất lịch sử phải tuân thủ quyền truy cập và phạm vi Project như mọi truy xuất khác. Conversation hiện tại không được dùng làm ranh giới loại bỏ mặc định tri thức liên quan ở Conversation khác trong cùng Project, theo CF-DEC-012.
8.  Các quy tắc vòng đời dữ liệu tiếp tục được áp dụng độc lập với trạng thái quyết định: mục KB đã xóa mềm hoặc nguồn không còn khả dụng phải bị loại khỏi truy xuất ngay theo CF-DEC-013/018/021; Project ở trạng thái `DELETING` phải bị chặn truy xuất và xử lý theo CF-DEC-017. Không được dùng bản ghi lịch sử để khôi phục nội dung đã bị vô hiệu hóa hoặc dữ liệu thuộc Project đang xóa.
9.  Việc giữ lịch sử quyết định trong SoT không đồng nghĩa giữ lại nội dung nguồn hội thoại đã bị xóa. Metadata tham chiếu/tombstone và nội dung KB độc lập tiếp tục tuân thủ các quyết định CF-DEC-013, CF-DEC-015 và CF-DEC-016.
10. Quyết định này không chốt danh mục enum/trạng thái vật lý, schema SoT, cấu trúc quan hệ thay thế, thuật toán nhận diện ý định lịch sử so với hiện trạng, cách xử lý câu hỏi mơ hồ, hay ngưỡng liên quan để chấp nhận candidate. Các nội dung chưa xác nhận tiếp tục được xử lý ở thiết kế dữ liệu và các quyết định A-09 tiếp theo; không được tự suy diễn tên trạng thái hoặc cấu trúc bảng thành quy định chính thức.

#### Hệ quả kiến trúc

| Thành phần                     | Trách nhiệm/ràng buộc                                                                                                                                                 |
| ------------------------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Source of Truth                | Là nơi duy nhất quản lý quyết định chính thức, trạng thái hiệu lực và quan hệ thay thế giữa các quyết định.                                                           |
| Decision Retrieval             | Mặc định cung cấp quyết định hiện hành cho câu hỏi về trạng thái hiện tại; chỉ lấy quyết định cũ khi mục đích truy vấn cần lịch sử, so sánh hoặc giải thích thay đổi. |
| Project Knowledge Base         | Tiếp tục lưu tri thức và lịch sử thảo luận; không được dùng làm nguồn xác định quyết định hiện hành.                                                                  |
| Retrieval Orchestrator         | Giữ ranh giới giữa candidate KB và bản ghi SoT; không để điểm RRF, Exact Match hoặc Final Ranker thay đổi thẩm quyền nguồn.                                           |
| Context Compiler               | Phân biệt rõ nội dung hiện hành và nội dung lịch sử khi lắp ghép ngữ cảnh; không trình bày quyết định cũ như quyết định đang có hiệu lực.                             |
| Lifecycle/Authorization Filter | Loại ngay mục KB đã xóa mềm, nguồn không khả dụng hoặc Project đang `DELETING`; áp dụng cho cả truy xuất hiện hành và lịch sử.                                        |

#### Kiểm tra tính nhất quán

- **CF-DEC-012:** Nhất quán. SoT vẫn là nguồn chính thức duy nhất; không tạo bộ quản lý trạng thái song song. Project KB vẫn dùng chung toàn Project và có thể lưu lịch sử thảo luận. Quyết định mới làm rõ cách áp dụng nguyên tắc đã có khi truy xuất quyết định cũ.
- **CF-DEC-018:** Nhất quán. Hybrid Retrieval vẫn chỉ tìm Project KB bằng pgvector và Full-Text Search/RRF. SoT tiếp tục được truy xuất riêng, không biến thành Chunk của KB.
- **CF-DEC-019:** Không thay đổi Gemini Embedding 2 hoặc vector 1.536 chiều.
- **CF-DEC-020:** Không thay đổi chiến lược chia Chunk; không gán trạng thái quyết định lên từng Chunk.
- **CF-DEC-021:** Không thay đổi Transactional Outbox, Background Worker, idempotency, retry hoặc Index Generation; kiểm tra trạng thái nguồn trước khi lưu vector vẫn bắt buộc.
- **CF-DEC-022:** Không thay đổi `unaccent` + `simple`, GIN, tìm kiếm cụm từ hoặc trường tìm kiếm mã định danh/thuật ngữ kỹ thuật.
- **CF-DEC-023 đến CF-DEC-025:** Nhất quán. Các nhánh tìm kiếm, giới hạn candidate, Exact Lookup và Final Ranker không có quyền quyết định hiệu lực hoặc thẩm quyền của quyết định; các vấn đề đó thuộc SoT.
- **CF-DEC-013:** Nhất quán. Xóa mềm KB gốc chỉ loại nội dung nguồn khỏi RAG; không tự động sửa hoặc xóa quyết định chính thức đã xác nhận trong SoT.
- **CF-DEC-017:** Nhất quán. Khi Project bị `DELETING`, mọi truy xuất SoT/KB bị chặn và dữ liệu Project được dọn theo chính sách xóa Project; không có truy xuất lịch sử ngoại lệ.
- **CF-DEC-015/016:** Nhất quán. Tombstone và xử lý xóa Conversation/Main Stage tiếp tục theo các quyết định đã xác nhận; không giữ nội dung gốc đã xóa chỉ để phục vụ truy xuất lịch sử.

#### Ranh giới quyết định

CF-DEC-026 xác nhận thẩm quyền, nguyên tắc trạng thái và mục đích truy xuất. Quyết định này chưa xác định enum trạng thái, schema vật lý, cách ghi nhận quan hệ thay thế, thuật toán phân loại câu hỏi hiện hành/lịch sử, xử lý truy vấn mơ hồ, ngưỡng liên quan hoặc chính sách trả lời khi không đủ căn cứ. Những nội dung này không được tự động xem là đã chốt.

### CF-DEC-027 — Kiểm soát mức độ liên quan và mức độ đầy đủ của căn cứ

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-024E`  
**Phương án:** C — Relevance Gate tại Backend kết hợp Evidence Sufficiency.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  Backend phải thực hiện Relevance Gate (cổng kiểm tra mức độ liên quan) đối với candidate Project KB sau bước hợp nhất/xếp hạng. Candidate chỉ được chuyển tiếp khi đáp ứng các điều kiện về phạm vi Project, quyền truy cập, trạng thái nguồn và mức độ liên quan theo chính sách đã cấu hình.
2.  Ngưỡng và tiêu chí định lượng của Relevance Gate không được đặt tùy ý hoặc suy ra trực tiếp từ các điểm số không cùng thang đo. Chúng phải được hiệu chỉnh và đánh giá bằng bộ dữ liệu truy vấn/candidate đại diện cho các tình huống sử dụng thực tế của ContextFlow.
3.  Không sử dụng LLM rerank trong V6. Quyết định này không thay đổi CF-DEC-025; việc đánh giá candidate tại Backend phải dựa trên các tín hiệu và quy tắc xác định, có thể kiểm tra và tái lập.
4.  Source of Truth (SoT) được truy xuất và đánh giá theo thẩm quyền, trạng thái hiệu lực và mục đích truy vấn riêng. Candidate SoT không bị loại chỉ vì không vượt ngưỡng Relevance Gate áp dụng cho Project KB. Điều này không miễn trừ SoT khỏi kiểm tra quyền truy cập, phạm vi Project hoặc trạng thái Project theo các quyết định vòng đời dữ liệu.
5.  Sau khi có các căn cứ khả dụng, hệ thống phải đánh giá mức độ đầy đủ của căn cứ (Evidence Sufficiency) cho yêu cầu hiện tại. Kết quả xử lý gồm ba mức: (a) đủ căn cứ — có thể trả lời trong phạm vi căn cứ; (b) đủ căn cứ một phần — chỉ trả lời phần được hỗ trợ và nêu rõ giới hạn; (c) không đủ căn cứ — thông báo chưa tìm thấy căn cứ phù hợp/đầy đủ và không suy diễn thành sự thật.
6.  Khi thiếu căn cứ, hệ thống không được kết luận rằng thông tin hoặc quyết định chưa từng tồn tại chỉ từ việc truy xuất không tìm thấy kết quả. Cần phân biệt “không tìm thấy trong nguồn hiện có”, “có thông tin nhưng chưa đủ để kết luận” và “có căn cứ đủ để trả lời”.
7.  Khi câu hỏi yêu cầu trạng thái hoặc quyết định hiện hành, quyết định đang có hiệu lực từ SoT là căn cứ chính thức. Nội dung Project KB có thể cung cấp giải thích/bối cảnh nhưng không được ghi đè, thay thế hoặc làm thay đổi trạng thái SoT. Candidate KB đã lỗi thời hoặc liên quan đến quyết định bị thay thế phải được diễn giải theo CF-DEC-026, không được trình bày như căn cứ hiện hành.
8.  Relevance Gate và Evidence Sufficiency không được bỏ qua các kiểm tra vòng đời dữ liệu. Mục KB đã xóa mềm hoặc nguồn không còn khả dụng phải bị loại khỏi truy xuất ngay theo CF-DEC-013; Project đang `DELETING` phải bị chặn truy xuất theo CF-DEC-017. Không được sử dụng lịch sử hoặc bản sao candidate để khôi phục nội dung đã bị vô hiệu hóa.
9.  Quyết định này không chốt công thức điểm, trọng số, ngưỡng số cụ thể, cấu trúc bộ dữ liệu đánh giá, số lượng Chunk cuối cùng, ngân sách Token hoặc cách phân loại ý định câu hỏi. Các nội dung đó tiếp tục được xử lý trong thiết kế/đánh giá kỹ thuật và các quyết định A-09/A-10/A-11 tiếp theo.

#### Hệ quả kiến trúc

| Thành phần                | Trách nhiệm/ràng buộc                                                                                                              |
| ------------------------- | ---------------------------------------------------------------------------------------------------------------------------------- |
| Retrieval Orchestrator    | Chuyển candidate từ Vector/Full-Text/Exact Lookup qua các bước hợp nhất và xếp hạng đã chốt; giữ metadata nguồn và nhánh tìm thấy. |
| Relevance Gate            | Chạy tại Backend; kiểm tra phạm vi, quyền, trạng thái và mức liên quan của candidate Project KB theo tiêu chí đã được đánh giá.    |
| Source of Truth Retrieval | Truy xuất riêng theo thẩm quyền, trạng thái hiệu lực và mục đích; không áp ngưỡng Project KB để loại quyết định SoT.               |
| Evidence Sufficiency      | Đánh giá liệu căn cứ hiện có hỗ trợ đầy đủ, một phần hay không hỗ trợ yêu cầu; không tự tạo ra căn cứ mới.                         |
| Context Compiler          | Chỉ nhận nội dung đủ điều kiện; phân biệt căn cứ hiện hành/lịch sử và mức độ hỗ trợ; không lắp ghép candidate đã bị vô hiệu hóa.   |
| Gemini Chat API           | Sinh câu trả lời theo căn cứ được cung cấp; phải giới hạn kết luận theo mức đủ căn cứ và nêu rõ phần chưa được hỗ trợ.             |
| Evaluation Dataset        | Cung cấp truy vấn và nhãn đánh giá để hiệu chỉnh ngưỡng; cấu trúc, quy mô và quy trình xây dựng chưa được quyết định tại đây.      |

#### Kiểm tra tính nhất quán

- **CF-DEC-012:** Nhất quán. Project KB vẫn dùng chung toàn Project; SoT vẫn là nguồn quyết định chính thức duy nhất.
- **CF-DEC-018:** Nhất quán. Vector Search và Full-Text Search/RRF không thay đổi; không bổ sung Vector Database riêng hoặc Reranker.
- **CF-DEC-019:** Không thay đổi Gemini Embedding 2 hoặc vector 1.536 chiều.
- **CF-DEC-020:** Không thay đổi chiến lược chia Chunk và metadata nguồn.
- **CF-DEC-021:** Không thay đổi Transactional Outbox, Background Worker, idempotency, retry hoặc Index Generation.
- **CF-DEC-022:** Không thay đổi cấu hình `unaccent` + `simple`, GIN, tìm kiếm cụm từ hoặc trường tìm kiếm định danh/thuật ngữ.
- **CF-DEC-023/024:** Nhất quán. Hai nhánh Vector/Full-Text vẫn chạy song song; giới hạn candidate 20/20/10 và tối đa 20 sau RRF không thay đổi.
- **CF-DEC-025:** Nhất quán. Final Ranker vẫn là quy tắc xác định tại Backend; không sử dụng LLM rerank. Relevance Gate là bước kiểm tra tiếp theo, không phải LLM reranker.
- **CF-DEC-026:** Nhất quán. SoT tiếp tục quản lý hiệu lực và quan hệ thay thế; truy xuất lịch sử theo mục đích; KB không ghi đè SoT.
- **CF-DEC-013:** Nhất quán. Candidate KB đã xóa mềm/nguồn không còn khả dụng bị loại ngay; quyết định SoT đã xác nhận không tự mất hiệu lực chỉ vì KB nguồn bị xóa mềm.
- **CF-DEC-017:** Nhất quán. Project `DELETING` bị chặn truy xuất; không có ngoại lệ cho truy xuất SoT hoặc lịch sử.

#### Ranh giới quyết định

CF-DEC-027 chốt nguyên tắc kiểm soát mức liên quan và ba mức xử lý căn cứ, nhưng không chốt ngưỡng số, công thức điểm, bộ dữ liệu đánh giá cụ thể, số Chunk cuối cùng hoặc ngân sách Token. SoT được xử lý riêng theo thẩm quyền nhưng vẫn chịu kiểm tra quyền và vòng đời Project. Việc nhận diện mục đích câu hỏi và lựa chọn phạm vi truy xuất, vốn chưa được quyết định tại thời điểm CF-DEC-027, được làm rõ sau đó tại CF-DEC-028.

### CF-DEC-028 — Nhận diện mục đích câu hỏi và xác định phạm vi truy xuất

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-024F`  
**Phương án:** C — Kết hợp quy tắc Backend và Conversation Context.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  Backend phải nhận diện các dấu hiệu mục đích rõ ràng trong câu hỏi hiện tại và kết hợp Conversation Context (ngữ cảnh hội thoại) để xác định người dùng đang hỏi tiếp nội dung nào, thực thể nào đang được đề cập và phạm vi thông tin cần truy xuất.
2.  Conversation Context được sử dụng để giải quyết câu hỏi tiếp nối, đại từ, cách gọi rút gọn và quan hệ với chủ đề đang trao đổi. Đây là tín hiệu ngữ cảnh, không phải nguồn quyết định chính thức và không thay thế Project Knowledge Base hoặc Source of Truth. Thông tin dùng chung xuyên các Conversation vẫn phải được lấy từ Project KB/SoT theo CF-DEC-012.
3.  Việc nhận diện mục đích không yêu cầu gọi Gemini riêng cho mọi câu hỏi chỉ để phân loại. Gemini Chat API vẫn được sử dụng cho tác vụ sinh câu trả lời theo cấu hình V6; quyết định này chỉ loại bỏ sự phụ thuộc vào một lượt gọi Gemini phân loại riêng trước mỗi lần truy xuất.
4.  Các kiểu câu hỏi như hiện trạng, lịch sử, so sánh và nghiên cứu/khám phá là những mẫu mục đích tham khảo để lựa chọn phạm vi truy xuất. Chúng không phải danh mục Domain Enum hoặc Decision Key đóng, không phải danh sách chủ đề đầy đủ và không được dùng để khóa cứng miền nghiệp vụ của hội thoại.
5.  Kết quả nhận diện mục đích chỉ được dùng để lựa chọn nguồn, phạm vi thời gian và loại tri thức cần truy xuất. Nó không được thay đổi quyền truy cập, trạng thái hiệu lực của quyết định, vòng đời dữ liệu hoặc thẩm quyền của Source of Truth.
6.  Với câu hỏi rõ ràng về hiện trạng, hệ thống mặc định truy xuất quyết định đang có hiệu lực từ SoT và Project KB liên quan còn khả dụng. Không tự động đưa quyết định đã bị thay thế vào ngữ cảnh hiện hành; việc này tuân thủ CF-DEC-026.
7.  Với câu hỏi rõ ràng về lịch sử, so sánh hoặc lý do thay đổi, hệ thống được phép truy xuất quyết định lịch sử và nội dung Project KB liên quan còn khả dụng. Nội dung lịch sử phải được phân biệt với quyết định hiện hành; không được trình bày quyết định đã thay thế như trạng thái hiện tại.
8.  Với câu hỏi nghiên cứu/khám phá, hệ thống truy xuất Project KB liên quan và các quyết định hiện hành trong SoT có ảnh hưởng đến vấn đề đang hỏi. Không tự động đưa toàn bộ lịch sử quyết định vào ngữ cảnh nếu người dùng không yêu cầu.
9.  Khi mục đích hoặc tham chiếu trong câu hỏi chưa rõ, hệ thống phải chọn phạm vi truy xuất thận trọng, phù hợp với CF-DEC-026: mặc định không mở rộng sang quyết định lịch sử đã bị thay thế nếu chưa có dấu hiệu cho thấy người dùng cần lịch sử/so sánh. Chỉ yêu cầu người dùng làm rõ khi sự mơ hồ có thể làm thay đổi đáng kể phạm vi căn cứ hoặc tính đúng đắn của câu trả lời.
10. Mọi truy xuất được lựa chọn vẫn phải tuân thủ quyền truy cập, ranh giới Project, Relevance Gate, Evidence Sufficiency và các quy tắc vòng đời dữ liệu. Không được dùng ý định được nhận diện để bỏ qua kiểm tra quyền hoặc khôi phục nội dung đã bị vô hiệu hóa.
11. Quyết định này không chốt danh sách từ khóa, thuật toán phân tích ngôn ngữ, số lượt Conversation History được đưa vào bộ phân tích, cấu trúc dữ liệu nội bộ, cách đo độ tin cậy của nhận diện hoặc quy tắc kỹ thuật cho từng trường hợp mơ hồ. Các chi tiết này thuộc thiết kế và kiểm thử triển khai; không được tự xem là đã xác nhận tại đây.

#### Hệ quả kiến trúc

| Thành phần                       | Trách nhiệm/ràng buộc                                                                                                                                            |
| -------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Query Analyzer / Intent Resolver | Phân tích dấu hiệu mục đích rõ ràng trong câu hỏi bằng quy tắc Backend; không yêu cầu một lượt gọi Gemini phân loại riêng cho mọi truy vấn.                      |
| Conversation Context Resolver    | Dùng ngữ cảnh hội thoại hiện tại để giải quyết câu hỏi tiếp nối, đại từ, thực thể và chủ đề đang được nhắc đến; không trở thành nguồn sự thật độc lập.           |
| Retrieval Policy                 | Chọn phạm vi nguồn và thời gian truy xuất theo mục đích đã nhận diện; mặc định không lấy quyết định lịch sử đã bị thay thế nếu không có yêu cầu lịch sử/so sánh. |
| Source of Truth Retrieval        | Cung cấp quyết định hiện hành hoặc lịch sử theo phạm vi được chọn, đồng thời giữ nguyên thẩm quyền và trạng thái do SoT quản lý.                                 |
| Project Knowledge Base Retrieval | Tìm tri thức và căn cứ liên quan trên phạm vi dùng chung toàn Project, tuân thủ quyền và trạng thái nguồn.                                                       |
| Context Compiler                 | Kết hợp Conversation History, Project KB và SoT theo phạm vi được chọn; phân biệt rõ nội dung hiện hành và lịch sử.                                              |
| Gemini Chat API                  | Sinh câu trả lời dựa trên ngữ cảnh đã biên dịch; không được xem kết quả nhận diện mục đích là căn cứ thay thế dữ liệu nguồn.                                     |

#### Kiểm tra tính nhất quán

- **CF-DEC-012:** Nhất quán. Project KB vẫn dùng chung toàn Project và SoT vẫn là nguồn quyết định chính thức duy nhất. Conversation Context giúp hiểu câu hỏi tiếp nối nhưng không giới hạn tri thức chung vào Conversation hiện tại và không thay thế truy xuất Project KB/SoT.
- **CF-DEC-014:** Nhất quán. Không tạo Genesis Block; Context Compiler tiếp tục biên dịch ngữ cảnh từ Conversation History, Project KB và SoT. CF-DEC-028 làm rõ cách dùng Conversation Context để hiểu câu hỏi, không thay đổi nguồn ngữ cảnh đã chốt.
- **CF-DEC-018:** Nhất quán. PostgreSQL, pgvector/HNSW, Full-Text Search/GIN và RRF không thay đổi; Intent Resolver chỉ chọn phạm vi truy xuất, không thay thế Hybrid Retrieval.
- **CF-DEC-019:** Không thay đổi Gemini Embedding 2 hoặc vector 1.536 chiều.
- **CF-DEC-020:** Không thay đổi cách chia Knowledge Chunk hoặc metadata nguồn.
- **CF-DEC-021:** Không thay đổi Transactional Outbox, Background Worker, idempotency, retry hoặc Index Generation.
- **CF-DEC-022:** Không thay đổi `unaccent` + `simple`, GIN, tìm kiếm cụm từ hoặc trường tìm kiếm mã định danh/thuật ngữ kỹ thuật.
- **CF-DEC-023/024:** Nhất quán. Hai nhánh Vector/Full-Text vẫn chạy song song; Exact Lookup vẫn được kích hoạt bổ trợ theo điều kiện; giới hạn candidate 20/20/10 và tối đa 20 sau RRF không thay đổi.
- **CF-DEC-025:** Nhất quán. Final Ranker vẫn dùng quy tắc xác định tại Backend; CF-DEC-028 không bổ sung LLM rerank hoặc lượt gọi Gemini riêng để phân loại mục đích.
- **CF-DEC-026:** Nhất quán. SoT tiếp tục quản lý hiệu lực và quan hệ thay thế; phạm vi truy xuất lịch sử chỉ mở khi mục đích câu hỏi cần lịch sử, so sánh hoặc giải thích thay đổi. Khi mơ hồ, mặc định không đưa quyết định đã bị thay thế vào ngữ cảnh hiện hành.
- **CF-DEC-027:** Nhất quán. Candidate Project KB vẫn phải qua Relevance Gate và Evidence Sufficiency; SoT vẫn được truy xuất riêng theo thẩm quyền. Intent Resolver không được bỏ qua hai bước kiểm soát này.
- **CF-DEC-013/015/016/017:** Nhất quán. Mọi phạm vi truy xuất tiếp tục tuân thủ xóa mềm, tombstone, chính sách xóa Conversation/Main Stage và chặn truy xuất khi Project `DELETING`; nhận diện mục đích không khôi phục nội dung đã bị vô hiệu hóa.

#### Ranh giới quyết định

CF-DEC-028 chốt nguyên tắc nhận diện mục đích bằng quy tắc Backend kết hợp Conversation Context, cách chọn phạm vi hiện hành/lịch sử ở mức chính sách và cách xử lý mơ hồ. Quyết định này chưa chốt thuật toán, từ điển tín hiệu, cửa sổ Conversation History, cấu trúc dữ liệu nội bộ, ngưỡng tin cậy hoặc bộ dữ liệu kiểm thử. Các nội dung này phải được xác định trong thiết kế kỹ thuật và kiểm thử triển khai.

---

## 12. Quyết định A-10 — Biên dịch ngữ cảnh và xây dựng Prompt

### CF-DEC-029 — Sử dụng Structured Context Package để tổ chức ngữ cảnh theo từng lượt gọi AI

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-029A`  
**Phương án:** B — Tổ chức nguồn thành các khối ngữ cảnh có cấu trúc riêng biệt.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  Với mỗi yêu cầu sinh phản hồi AI, Context Compiler sử dụng **Structured Context Package** làm cấu trúc dữ liệu trung gian để tổ chức những nội dung đã được lựa chọn từ các nguồn ngữ cảnh.
2.  Mỗi nguồn ngữ cảnh được biểu diễn thành một khối riêng. Không gộp các nguồn khác vai trò thành một nội dung không phân biệt trước bước xây dựng Prompt.
3.  Mỗi khối phải bảo toàn thông tin nguồn gốc, phạm vi áp dụng và thông tin trạng thái/thẩm quyền tương ứng với loại nguồn. Không áp đặt một danh mục trạng thái chung cho mọi loại dữ liệu; ý nghĩa trạng thái phải được hiểu theo nguồn sở hữu dữ liệu.
4.  Structured Context Package là dữ liệu trung gian được tạo theo từng lượt gọi AI. Nó **không phải database, kho tri thức, bộ nhớ dài hạn hoặc nguồn dữ liệu sự thật mới**; dữ liệu gốc tiếp tục được lưu và quản lý tại các nguồn hiện có.
5.  Việc tạo Package chỉ tổ chức những dữ liệu đã được phép và lựa chọn theo chính sách tương ứng. Package không được mở rộng quyền truy cập, thay đổi phạm vi Project, bỏ qua công tắc Personal Intelligence/Project Intelligence, khôi phục dữ liệu đã bị vô hiệu hóa hoặc thay đổi thẩm quyền của Source of Truth.
6.  Package phải giữ riêng vai trò của Personal Intelligence, Project Intelligence, Conversation History, Project Knowledge Base và Source of Truth. Việc biểu diễn chúng trong cùng một Package không làm chúng trở thành một nguồn dữ liệu đồng nhất.
7.  Context Compiler chuyển Package cho bước xây dựng Prompt. Nội dung gửi Gemini phải giữ được ranh giới nguồn và vai trò dữ liệu; không được trình bày tri thức tham khảo trong Project KB như quyết định chính thức nếu nội dung đó không được xác nhận trong Source of Truth.
8.  Package không tạo Genesis Block và không thay thế Conversation History. Khi Rollover tạo Main Stage mới, Context Compiler vẫn biên dịch dữ liệu theo từng yêu cầu từ các nguồn đã xác nhận tại CF-DEC-014.

#### Hệ quả kiến trúc

| Thành phần                 | Trách nhiệm/ràng buộc                                                                                                                          |
| -------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------- |
| Context Collectors         | Lấy dữ liệu từ từng nguồn sau khi xác thực quyền, công tắc áp dụng, phạm vi và trạng thái khả dụng. Không tự tạo nguồn tri thức mới.           |
| Context Compiler           | Tổ chức dữ liệu đã chọn thành các khối riêng trong Structured Context Package; bảo toàn nguồn gốc, phạm vi và trạng thái/thẩm quyền tương ứng. |
| Structured Context Package | Biểu diễn trung gian theo từng yêu cầu AI; không phải kho lưu trữ bền vững hoặc bộ nhớ độc lập.                                                |
| Context Validation         | Kiểm tra dữ liệu trong Package không vượt quyền, không vi phạm vòng đời nguồn và không làm sai vai trò/thẩm quyền dữ liệu.                     |
| Prompt Builder             | Chuyển các khối đã được kiểm tra thành nội dung Prompt cho Gemini mà vẫn phân biệt được nguồn và vai trò.                                      |
| Gemini API                 | Nhận Prompt đã được ContextFlow chuẩn bị; API Key không tự cung cấp hoặc lưu giữ bộ nhớ hội thoại của ContextFlow.                             |

#### Kiểm tra tính nhất quán

- **CF-DEC-003:** Nhất quán. Personal Intelligence và Project Intelligence tiếp tục là hai nguồn cấu hình độc lập, chịu hai công tắc riêng. Việc biểu diễn chúng thành hai khối trong Package không tạo Personal RAG và không làm thay đổi cơ chế lưu trữ hoặc truy xuất đã chốt.
- **CF-DEC-004:** Nhất quán. Gemini vẫn là Provider sinh phản hồi trong V6; khóa nền tảng và khóa Gemini do người dùng quản lý tiếp tục theo phân công hiện có. Package được ContextFlow chuẩn bị trước khi gọi API, không phụ thuộc API Key có khả năng ghi nhớ hội thoại.
- **CF-DEC-012:** Nhất quán. Project KB vẫn dùng chung toàn Project; SoT vẫn là nguồn chính thức duy nhất xác định quyết định hiện hành. Metadata nguồn gốc trong Package phục vụ truy vết và diễn giải, không biến Conversation/Main thành ranh giới loại bỏ tri thức Project KB.
- **CF-DEC-014:** Nhất quán. Không tạo Genesis Block. Context Compiler tiếp tục biên dịch ngữ cảnh theo từng yêu cầu từ Conversation History, Project KB và SoT; CF-DEC-029 chỉ chuẩn hóa cách tổ chức dữ liệu trung gian.
- **CF-DEC-023/024:** Không thay đổi chiến lược chạy song song Vector Search và Full-Text Search, điều kiện kích hoạt Exact Lookup hoặc giới hạn candidate đã xác nhận.
- **CF-DEC-025:** Không thay đổi cách bảo toàn Exact Lookup, hợp nhất bằng Final Ranker, khử trùng theo Chunk ID hoặc quy định không dùng LLM rerank trong V6. Package chỉ nhận các kết quả sau các bước truy xuất/xếp hạng tương ứng.
- **CF-DEC-026:** Nhất quán. Trạng thái và quan hệ thay thế của quyết định vẫn do SoT quản lý. Package phải giữ thông tin trạng thái/thẩm quyền tương ứng để phân biệt quyết định hiện hành với lịch sử; không tự quyết định hiệu lực.
- **CF-DEC-027:** Không thay đổi Relevance Gate, Evidence Sufficiency hoặc cách xử lý thiếu căn cứ. Package không được dùng để đưa candidate đã bị loại hoặc dữ liệu không đủ điều kiện trở lại ngữ cảnh.
- **CF-DEC-028:** Nhất quán. Intent Resolver tiếp tục xác định mục đích và phạm vi truy xuất trước khi biên dịch. Package phản ánh kết quả lựa chọn phạm vi, không thay thế Intent Resolver hoặc tự suy diễn mục đích.

#### Ranh giới quyết định

CF-DEC-029 chỉ chốt mô hình tổ chức ngữ cảnh trung gian theo từng lượt gọi AI. Quyết định này **chưa chốt** thứ tự ưu tiên giữa các chỉ dẫn/nguồn, cấu trúc JSON hoặc schema vật lý, ngân sách Token, thuật toán chọn Conversation History, cơ chế cô đọng/cắt ngắn, chính sách lưu log/audit của Package hoặc định dạng Prompt cụ thể cho Gemini. Các nội dung này tiếp tục được giải quyết ở CF-OPEN-029B trở đi và các quyết định A-11 liên quan; không được tự xem là đã xác nhận.

### CF-DEC-030 — Tách ưu tiên chỉ dẫn và thẩm quyền nguồn dữ liệu

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-029B`  
**Phương án:** B — Áp dụng hai cơ chế ưu tiên độc lập.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  ContextFlow phân biệt hai cơ chế độc lập:
    - **Instruction Precedence:** thứ tự ưu tiên khi xử lý các chỉ dẫn.
    - **Source Authority:** thẩm quyền và vai trò chức năng của từng nguồn thông tin.

2.  Thứ tự ưu tiên chỉ dẫn được xác nhận là:

    `System / Platform Instructions > Current User Request > Project Intelligence > Personal Intelligence`

    Thứ tự này chỉ áp dụng cho việc xử lý chỉ dẫn; không phải thứ tự xếp hạng độ tin cậy của mọi dữ liệu.

3.  Yêu cầu hiện tại của người dùng có thể tạo ngoại lệ cục bộ đối với Project Intelligence hoặc Personal Intelligence trong phạm vi quy tắc tương ứng cho phép. Ngoại lệ chỉ áp dụng cho tác vụ/lượt hiện tại, không tự động sửa cấu hình đã lưu hoặc Source of Truth. Ranh giới ngoại lệ đối với Project Rule được cụ thể hóa tại CF-DEC-032: chỉ `OVERRIDABLE` được ngoại lệ qua yêu cầu trong chat; `MANDATORY` không được ghi đè theo cách này.

4.  Việc một Project Rule có thể được ngoại lệ hay bắt buộc phải tuân thủ được phân loại tại CF-DEC-032. Không được hiểu thứ tự ở mục 2 là mọi Project Rule đều có thể bị yêu cầu hiện tại ghi đè.

5.  Thẩm quyền nguồn dữ liệu được xác định theo chức năng:
    - **Source of Truth:** nguồn chính thức duy nhất xác định quyết định đã được xác nhận và đang có hiệu lực; không phải nguồn ưu tiên tuyệt đối cho mọi loại thông tin.
    - **Project Intelligence:** cung cấp thông tin, quy tắc, hướng dẫn và kỹ năng riêng của Project.
    - **Personal Intelligence:** cung cấp thông tin, sở thích và kỹ năng do người dùng thiết lập.
    - **Project Knowledge Base:** cung cấp tri thức, căn cứ và lịch sử thảo luận; không tự xác lập hoặc ghi đè quyết định chính thức.
    - **Conversation History:** cung cấp mạch trao đổi và trạng thái công việc trong Conversation hiện tại.
    - **EXPLICIT_REFERENCE:** cung cấp ngữ cảnh tập trung do người dùng chủ động chọn, gồm các cơ chế như `@Main` và Quote-to-Prompt; nội dung tham chiếu không làm thay đổi thẩm quyền của SoT.

6.  Dữ liệu thuộc Source Authority không được dùng để ghi đè các chỉ dẫn nền tảng thuộc Instruction Precedence. Thẩm quyền dữ liệu và quyền chỉ dẫn là hai chiều xử lý khác nhau.

7.  Core Backend thực hiện các kiểm tra xác định được bằng cấu trúc và metadata, tối thiểu gồm:
    - trạng thái hai công tắc Personal Intelligence và Project Intelligence;
    - quyền truy cập và phạm vi Project/Conversation;
    - trạng thái khả dụng, xóa mềm, tombstone và phạm vi hiện hành/lịch sử của nguồn;
    - ranh giới vai trò giữa SoT, Project KB, Conversation History và nguồn tham chiếu.

8.  Không gọi thêm LLM chỉ để thực hiện các kiểm tra cấu trúc/metadata nêu trên. Mâu thuẫn ngữ nghĩa giữa Project Rules/Project KB và SoT được xử lý trong chỉ dẫn của Prompt khi sinh phản hồi; cấu trúc Prompt và quy tắc diễn giải cụ thể được chuyển sang CF-OPEN-029F.

9.  Hai công tắc Personal Intelligence và Project Intelligence tiếp tục độc lập. Tắt một công tắc chỉ loại khối nguồn tương ứng khỏi Structured Context Package; không ảnh hưởng đến việc truy xuất Conversation History, Project KB hoặc SoT theo quyền và chính sách hiện hành.

#### Hệ quả kiến trúc

| Thành phần                               | Trách nhiệm/ràng buộc                                                                                                                    |
| ---------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------- |
| Instruction Resolver                     | Áp dụng thứ tự ưu tiên chỉ dẫn đã xác nhận; chỉ cho phép ngoại lệ cục bộ trong phạm vi quy tắc cho phép.                                 |
| Source Authority Resolver                | Giữ đúng vai trò chức năng của SoT, Project Intelligence, Personal Intelligence, Project KB, Conversation History và EXPLICIT_REFERENCE. |
| Core Backend / Context Validation        | Kiểm tra quyền, phạm vi, công tắc, trạng thái nguồn và metadata; không dùng LLM cho các kiểm tra xác định được.                          |
| Prompt Builder                           | Nhận các khối đã được phân định; quy tắc diễn giải xung đột ngữ nghĩa được hoàn thiện tại CF-OPEN-029F.                                  |
| Personal/Project Intelligence Collectors | Chỉ nạp khối tương ứng khi công tắc nguồn đó bật; không điều khiển việc truy xuất KB/SoT.                                                |

#### Kiểm tra tính nhất quán

- **CF-DEC-003:** Nhất quán. Hai nguồn cấu hình và hai công tắc tiếp tục độc lập; không tạo Personal RAG.
- **CF-DEC-004:** Không thay đổi Provider Gemini hoặc cơ chế quản lý khóa.
- **CF-DEC-012:** Nhất quán. SoT vẫn là nguồn chính thức duy nhất cho quyết định hiện hành; Project KB dùng chung toàn Project.
- **CF-DEC-014:** Nhất quán. Context Compiler vẫn biên dịch ngữ cảnh theo từng yêu cầu, không dùng Genesis Block.
- **CF-DEC-026:** Nhất quán. Trạng thái và quan hệ thay thế của quyết định vẫn thuộc SoT; Project KB không ghi đè SoT.
- **CF-DEC-028:** Nhất quán. Intent Resolver vẫn xác định mục đích và phạm vi truy xuất; CF-DEC-030 không thay thế bước này.
- **CF-DEC-029:** Nhất quán. Các nguồn tiếp tục được biểu diễn thành các khối riêng trong Structured Context Package.

#### Ranh giới quyết định

CF-DEC-030 chưa phân loại chi tiết Project Rule nào là bắt buộc hoặc có thể ngoại lệ; chưa quy định quy trình thay đổi cấu hình đã lưu; chưa chốt cách Prompt Builder hướng dẫn Gemini nhận diện và trình bày mâu thuẫn ngữ nghĩa; chưa chốt schema vật lý hoặc định dạng Prompt. Các nội dung này lần lượt được chuyển sang CF-OPEN-029D và CF-OPEN-029F.

---

### CF-DEC-031 — Lựa chọn Conversation History theo cấu trúc và mức độ liên quan

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-029C`  
**Phương án:** B — Kết hợp ngữ cảnh hoạt động hiện tại với các Turn liên quan từ Main trước trong cùng Conversation.  
**Ngày xác nhận:** 23/11/2026

#### Nội dung quyết định

1.  Conversation History được đóng gói trong **một khối `CONVERSATION_HISTORY` duy nhất** của Structured Context Package theo CF-DEC-029. Khối này có thể phân biệt nội bộ giữa ngữ cảnh hoạt động và lịch sử liên quan; không tạo thêm một nguồn tri thức hoặc một khối nguồn cấp cao mới.
2.  **Ngữ cảnh hoạt động hiện tại:**
    - Lấy các Turn gần nhất thuộc Main Stage đang hoạt động hoặc Sub-Branch hiện tại.
    - Nếu đang ở Sub-Branch, phải kế thừa Turn neo của nhánh và một cửa sổ ngữ cảnh có kiểm soát trên Main cha trước điểm tách.
    - Không mặc định nạp toàn bộ Main cha từ Turn đầu tiên.
    - Các Turn thuộc chính Sub-Branch đang hoạt động vẫn là lịch sử hoạt động của nhánh đó, kể cả khi nhánh chưa được người dùng gộp. Quy tắc không tự động lấy Sub-Branch chưa gộp ở mục 3 áp dụng cho các nhánh khác không phải nhánh đang hoạt động.
3.  **Lịch sử liên quan từ Main trước:**
    - Chỉ lựa chọn Turn liên quan trên tuyến Main tổ tiên còn khả dụng của Main hiện tại, trong cùng Conversation.
    - Không tự động lấy Sub-Branch khác chưa được người dùng gộp theo CF-DEC-007.
    - Không lấy Turn đã tách khỏi tuyến Main như một phần lịch sử Main cũ. Nếu Turn đó thuộc Sub-Branch đang hoạt động, nó vẫn có thể được lấy theo quy tắc ngữ cảnh hoạt động tại mục 2.
    - Không lấy nội dung từ Main Stage đã xóa hoặc chỉ còn tombstone theo CF-DEC-015.
    - Không lấy tuyến Macro-Fork song song không thuộc tuyến tổ tiên/kế thừa của Main hiện tại.
    - Main Stage đã khóa nhưng chưa bị xóa và vẫn còn khả dụng không bị loại chỉ vì trạng thái khóa; việc lựa chọn vẫn phải tuân thủ quyền truy cập và trạng thái nguồn.
4.  **Không tạo hệ thống chỉ mục tìm kiếm riêng cho Conversation History.** Việc lựa chọn lịch sử phải tận dụng hạ tầng lưu trữ/truy xuất hiện có; thuật toán và cách sử dụng chỉ mục hiện hữu được xác định trong A-11 và thiết kế kỹ thuật, không được tự suy diễn thành một Vector Database hoặc chỉ mục độc lập mới.
5.  **Khử trùng lặp với Project KB:**
    - Khi cùng một Turn/nội dung nguồn xuất hiện trong cả lịch sử Main cũ và kết quả Project KB, không đưa lặp cùng một nội dung vào Prompt.
    - Việc khử trùng phải giữ được định danh và metadata nguồn gốc.
    - Không loại bỏ một mục tri thức độc lập đã được xác nhận trong Project KB chỉ vì metadata nguồn của mục đó có tham chiếu đến Turn/Main cũ. Nội dung cô đọng độc lập tiếp tục được xử lý theo CF-DEC-010 và CF-DEC-013 nếu bản ghi KB còn khả dụng.
6.  **Project Knowledge Base và Source of Truth tiếp tục độc lập với Conversation History:**
    - Project KB được truy xuất trên phạm vi toàn Project theo CF-DEC-012, không giới hạn vào Conversation hoặc tuyến Main hiện tại.
    - SoT được truy xuất riêng theo thẩm quyền và mục đích câu hỏi; không bị giới hạn vào Conversation hiện tại.
    - Hai nguồn này tiếp tục được đóng gói thành các khối riêng trong Structured Context Package, không nhập vào khối `CONVERSATION_HISTORY`.
7.  Mọi nội dung lịch sử được lựa chọn phải tuân thủ quyền truy cập, phạm vi Conversation, trạng thái khả dụng và quy tắc vòng đời dữ liệu. Tombstone chỉ là metadata truy nguyên, không phải nội dung lịch sử để đưa vào Prompt.
8.  Việc chuyển Main bằng Rollover không tự động sao chép toàn bộ lịch sử Main trước vào Main mới. Context Compiler lựa chọn phần lịch sử cần thiết theo quyết định này và các giới hạn sẽ được xác định tiếp theo.

#### Hệ quả kiến trúc

| Thành phần                     | Trách nhiệm/ràng buộc                                                                                                              |
| ------------------------------ | ---------------------------------------------------------------------------------------------------------------------------------- |
| Conversation History Collector | Lấy cửa sổ Turn hoạt động của Main/Sub-Branch hiện tại và phần ngữ cảnh cha cần kế thừa.                                           |
| Main Lineage Resolver          | Xác định tuyến Main tổ tiên, điểm tách, Turn neo và loại trừ tuyến Macro-Fork song song không thuộc nhánh kế thừa.                 |
| Historical Turn Selector       | Chọn Turn liên quan từ các Main tổ tiên còn khả dụng trong cùng Conversation; không lấy nhánh phụ khác chưa gộp hoặc nguồn đã xóa. |
| Deduplication                  | Loại nội dung Turn/nguồn bị lặp giữa lịch sử Main và Project KB nhưng giữ metadata nguồn và tri thức KB độc lập.                   |
| Project KB Retrieval           | Tiếp tục truy xuất chung toàn Project theo chính sách A-09; không bị giới hạn theo tuyến Main của Conversation hiện tại.           |
| Source of Truth Retrieval      | Tiếp tục truy xuất riêng theo thẩm quyền, trạng thái quyết định và mục đích câu hỏi.                                               |
| Structured Context Package     | Chứa một khối `CONVERSATION_HISTORY`; Project KB và SoT vẫn là các khối độc lập.                                                   |

#### Kiểm tra tính nhất quán

- **CF-DEC-007:** Nhất quán. Main và Sub-Branch cùng có thể sử dụng Project KB/SoT; nội dung Sub-Branch chưa gộp không tự động trở thành tri thức chung. Sub-Branch đang hoạt động vẫn cung cấp lịch sử riêng cho chính ngữ cảnh của nhánh đó.
- **CF-DEC-009:** Nhất quán. Cấu trúc Project → Conversation → Main Stage được giữ nguyên; việc chọn lịch sử dựa trên quan hệ tuyến tổ tiên, không dựa đơn thuần vào thứ tự thời gian hoặc tên Main.
- **CF-DEC-010/011:** Nhất quán. Main/Conversation bị khóa nhưng chưa xóa vẫn có thể là nguồn lịch sử nếu còn khả dụng; khi nguồn bị xóa, nội dung gốc không còn được lấy trực tiếp.
- **CF-DEC-012:** Nhất quán. Project KB và SoT dùng chung toàn Project, không bị giới hạn bởi Conversation hiện tại.
- **CF-DEC-013:** Nhất quán. Mục KB gốc đã xóa mềm không được truy xuất; tri thức độc lập đã xác nhận và lưu thành công tiếp tục được truy xuất nếu còn khả dụng.
- **CF-DEC-014:** Nhất quán. Không tạo Genesis Block; Rollover vẫn tạo Main mới và Context Compiler lựa chọn lịch sử theo từng yêu cầu.
- **CF-DEC-015:** Nhất quán. Tombstone không chứa nội dung hội thoại gốc và không được dùng làm nội dung Prompt; các mục KB độc lập và Quote đã gửi vẫn tuân thủ quy tắc riêng.
- **CF-DEC-018–022:** Không thay đổi kiến trúc PostgreSQL, pgvector, Full-Text Search, Embedding, Chunking hoặc vòng đời chỉ mục của Project KB.
- **CF-DEC-028:** Nhất quán. Việc nhận diện mục đích và lựa chọn lịch sử phải phối hợp theo thứ tự không tạo phụ thuộc vòng: thu thập cửa sổ hoạt động tối thiểu trước, dùng nó làm Conversation Context cho Intent Resolver, sau đó mới chọn lịch sử Main cũ có mục tiêu. Đây là ràng buộc trình tự logic; thuật toán cụ thể để mở cho thiết kế kỹ thuật.
- **CF-DEC-029:** Nhất quán. Toàn bộ lịch sử được lựa chọn nằm trong một khối `CONVERSATION_HISTORY` của Structured Context Package; không tạo nguồn hoặc bộ nhớ mới.

#### Ranh giới quyết định

CF-DEC-031 chưa chốt số lượng Turn, độ rộng cửa sổ trước điểm tách, thuật toán đo mức liên quan, cách truy vấn lịch sử trên hạ tầng hiện có, ngưỡng khử trùng, ngân sách Token, thứ tự ưu tiên khi phải cắt bớt nội dung hoặc cơ chế cô đọng. Các thông số và thuật toán này được chuyển sang A-11 và thiết kế kỹ thuật. Không được xem các giá trị cụ thể là đã xác nhận.

### CF-DEC-032 — Phân loại và cơ chế áp dụng Personal Intelligence / Project Intelligence

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-029D`  
**Phương án:** A — Phân loại Project Rule thành `MANDATORY` và `OVERRIDABLE`; giữ Project Information là thông tin nền; Project Skill là hướng dẫn có thể ngoại lệ.  
**Ngày xác nhận:** 24/11/2026

#### Nội dung quyết định

1.  **Phạm vi của Project Intelligence (Lớp 2)** gồm:
    - **Project Information:** thông tin nền mô tả Project, mục tiêu, bối cảnh và các thông tin giới thiệu có liên quan. Project Information không phải Project Rule, không được phân loại `MANDATORY`/`OVERRIDABLE` và được nạp hoặc loại khỏi Context Package trực tiếp theo công tắc tổng Project Intelligence.
    - **Project Rules:** các ràng buộc nghiệp vụ hoặc kỹ thuật cấp Project do người dùng thiết lập.
    - **Project Skills:** hướng dẫn chuyên môn/cách thực hiện một nhóm công việc trong Project.
2.  Project Intelligence có một **công tắc tổng**. Khi công tắc tổng tắt, toàn bộ khối Project Intelligence, gồm Project Information, Project Rules và Project Skills, không được đưa vào Structured Context Package. Trạng thái bật/tắt riêng của từng Rule và Skill được bảo toàn khi công tắc tổng tắt; khi công tắc tổng bật, chỉ các Rule/Skill đang bật riêng mới được nạp. Project Information không có công tắc con và đi theo công tắc tổng.
3.  Project Rule có đúng hai cấp độ áp dụng:
    - **`MANDATORY`:** quy tắc bắt buộc trong phạm vi nghiệp vụ/kỹ thuật của Project, do người dùng thiết lập. Yêu cầu trong chat không được tạo ngoại lệ hoặc ghi đè loại Rule này.
    - **`OVERRIDABLE`:** quy tắc mặc định hoặc quy ước có thể được ngoại lệ theo yêu cầu hiện tại của người dùng trong phạm vi tác vụ/lượt chat đó.
4.  **Rule mới mặc định là `OVERRIDABLE`**, trừ khi người dùng chủ động phân loại khác khi tạo hoặc chỉnh sửa Rule tại màn hình cấu hình có thẩm quyền. Không tự động nâng một Rule thành `MANDATORY` dựa trên nội dung hoặc cách diễn đạt của nó.
5.  `MANDATORY` chỉ áp dụng cho ràng buộc nghiệp vụ/kỹ thuật cấp Project do người dùng thiết lập. Nó **không** được dùng để thay thế hoặc định nghĩa lại:
    - các bất biến nền tảng;
    - yêu cầu bảo mật và quyền truy cập được thực thi ở cấp nền tảng/Core Backend;
    - thẩm quyền của Source of Truth đối với quyết định chính thức hiện hành. Các bất biến này không phụ thuộc công tắc Project Intelligence và không bị vô hiệu hóa khi công tắc tổng Project Intelligence tắt.
6.  **Thứ tự áp dụng Project Rule:** phân loại cấp độ trước, sau đó mới xét `priority`:
    - `MANDATORY` được áp dụng trước `OVERRIDABLE` và không bị `OVERRIDABLE` có priority cao hơn vượt qua.
    - `priority` chỉ dùng để sắp xếp và giải quyết xung đột giữa các Rule trong cùng một nhóm (`MANDATORY` hoặc `OVERRIDABLE`).
    - Quy tắc xử lý trường hợp các Rule trong cùng nhóm có cùng priority nhưng vẫn xung đột chưa được quyết định tại đây; không được tự đặt quy tắc ngầm trong triển khai.
7.  Project Skill là hướng dẫn chuyên môn, không phải nơi định nghĩa ràng buộc bắt buộc của Project. Project Skill có thể được điều chỉnh/ngoại lệ theo yêu cầu hiện tại của người dùng trong phạm vi không vi phạm System/Platform Instructions, quyền truy cập, bất biến nền tảng hoặc thẩm quyền SoT. Nếu một nội dung cần tính bắt buộc, nội dung đó phải được quản lý dưới dạng Project Rule `MANDATORY`, không được ngầm nâng thẩm quyền của Skill.
8.  Personal Intelligence tiếp tục là nguồn cấu hình cấp User, độc lập với Project Intelligence. Thông tin, sở thích và Personal Skills có thể được điều chỉnh cục bộ theo yêu cầu hiện tại trong phạm vi CF-DEC-030; ngoại lệ trong một lượt không tự động sửa Profile hoặc cấu hình cá nhân đã lưu.
9.  Thứ tự ưu tiên chỉ dẫn tại CF-DEC-030 được giữ nguyên, nhưng được giới hạn cụ thể như sau: `Current User Request` chỉ có thể tạo ngoại lệ với Project Rule `OVERRIDABLE` và hướng dẫn có thể ngoại lệ; không thể ghi đè Project Rule `MANDATORY`, System/Platform Instructions, quyền truy cập, bất biến nền tảng hoặc thẩm quyền chính thức của SoT.
10. Trong V6, **hội thoại không trực tiếp thực thi thao tác thay đổi cấu hình đã lưu**. Khi người dùng yêu cầu qua chat sửa, bật/tắt hoặc xóa Rule, Skill hay Profile, AI chỉ hướng dẫn người dùng thực hiện tại màn hình cài đặt có thẩm quyền. Không tự động chuyển câu nói trong hội thoại thành thay đổi cấu hình, không tự cập nhật dữ liệu cấu hình và không giả định thao tác đã thành công.
11. Việc tắt Personal Intelligence hoặc Project Intelligence chỉ loại khối tương ứng khỏi Structured Context Package theo CF-DEC-003/030. Việc tắt Project Intelligence không ảnh hưởng Conversation History, Project KB, SoT, quyền truy cập hoặc bất biến nền tảng. Project Information, Rules và Skills thuộc Lớp 2; Project KB và SoT vẫn thuộc Lớp 3.
12. Khi Project Rule `MANDATORY` có vẻ mâu thuẫn với SoT, `MANDATORY` không làm thay đổi thẩm quyền của SoT. Cách xác định phạm vi mâu thuẫn ngữ nghĩa, trình bày SoT và Project Rule trong Prompt, cũng như cách phản hồi người dùng được chuyển sang CF-OPEN-029F; CF-DEC-032 không tự giải quyết nội dung mâu thuẫn cụ thể.

#### Hệ quả kiến trúc

| Thành phần                      | Trách nhiệm/ràng buộc                                                                                                                                                         |
| ------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Project Intelligence Collector  | Chỉ hoạt động khi công tắc tổng bật; nạp Project Information cùng các Rule/Skill đang bật riêng.                                                                              |
| Project Information             | Là dữ liệu nền của Lớp 2; không có phân loại bắt buộc và không có công tắc con.                                                                                               |
| Project Rule Resolver           | Phân nhóm `MANDATORY`/`OVERRIDABLE` trước khi xét priority; không cho yêu cầu chat tạo ngoại lệ với `MANDATORY`.                                                              |
| Project Skill Collector         | Nạp Skill đang bật; xem nội dung Skill là hướng dẫn có thể ngoại lệ, không phải nguồn tạo ràng buộc bắt buộc.                                                                 |
| Personal Intelligence Collector | Chỉ nạp khi công tắc Personal Intelligence tương ứng bật; ngoại lệ theo lượt không ghi ngược vào Profile.                                                                     |
| Core Backend / Authorization    | Tiếp tục thực thi bất biến nền tảng, bảo mật và quyền truy cập độc lập với Project Intelligence.                                                                              |
| Settings UI                     | Là nơi có thẩm quyền để người dùng tạo, phân loại, bật/tắt, sửa hoặc xóa cấu hình đã lưu. Trong V6, chat chỉ hướng dẫn đến giao diện này, không trực tiếp thực hiện thay đổi. |
| Prompt Builder                  | Nhận các khối đã phân loại và trạng thái hiệu lực; quy tắc trình bày/xử lý xung đột ngữ nghĩa được hoàn thiện tại CF-OPEN-029F.                                               |

#### Kiểm tra tính nhất quán

- **CF-DEC-003:** Nhất quán. Personal Intelligence và Project Intelligence tiếp tục là hai nguồn cấu hình độc lập; không tạo Personal RAG. Project Information, Rules và Skills thuộc Lớp 2.
- **CF-DEC-004:** Không thay đổi Provider Gemini hoặc cơ chế Admin/User quản lý API Key. Việc thay đổi cấu hình không được thực hiện ngầm qua lệnh chat.
- **CF-DEC-012:** Nhất quán. Project KB và SoT vẫn là các nguồn Lớp 3 dùng chung toàn Project; tắt Project Intelligence không ảnh hưởng hai nguồn này. SoT giữ thẩm quyền chính thức đối với quyết định hiện hành.
- **CF-DEC-014:** Nhất quán. Context Compiler tiếp tục tạo ngữ cảnh theo từng yêu cầu; không tạo Genesis Block.
- **CF-DEC-029:** Nhất quán. Project Information, Rules và Skills được biểu diễn trong khối Project Intelligence của Structured Context Package, không tạo kho lưu trữ hoặc bộ nhớ mới.
- **CF-DEC-030:** Được cụ thể hóa. Current User Request chỉ tạo ngoại lệ đối với nội dung được phép ngoại lệ; Project Rule `MANDATORY` không thể bị ghi đè qua chat. Source Authority của SoT không bị thay đổi.

#### Yêu cầu đồng bộ tài liệu chuẩn

**BranOS-00-0 / CF-SRS-V6 phải được cập nhật** để mô tả đầy đủ công tắc tổng Project Intelligence và hành vi của các thành phần Lớp 2, tối thiểu gồm:

1.  Project Information được nạp/loại theo công tắc tổng, không có công tắc con và không phân loại bắt buộc.
2.  Project Rules có phân loại `MANDATORY`/`OVERRIDABLE`, mặc định Rule mới là `OVERRIDABLE`, cùng quy tắc priority trong từng nhóm.
3.  Project Skills có trạng thái bật/tắt riêng và được xem là hướng dẫn có thể ngoại lệ.
4.  Khi công tắc tổng tắt, toàn bộ Lớp 2 bị loại khỏi Context Package nhưng trạng thái riêng của Rule/Skill được giữ lại.
5.  Chat không trực tiếp thay đổi cấu hình đã lưu; người dùng thực hiện tại màn hình cài đặt có thẩm quyền.
6.  Việc tắt Project Intelligence không ảnh hưởng Project KB, SoT, Conversation History, bảo mật, quyền truy cập hoặc bất biến nền tảng.

**Trạng thái cập nhật CF-SRS-V6:** `ALIGNED — Rev 1.1` — CF-DEC-032 đã đồng bộ Project Rule, Project Information, Project Skill và công tắc tổng vào USR-04; thay đổi cấu hình qua màn hình có thẩm quyền. Schema vật lý và các chi tiết thực thi vẫn thuộc thiết kế kỹ thuật.

#### Ranh giới quyết định

CF-DEC-032 chưa chốt schema vật lý, kiểu dữ liệu và miền giá trị của `priority`, cách giải quyết trường hợp hòa priority trong cùng nhóm, giao diện quản lý cụ thể, cũng như quy tắc Prompt xử lý mâu thuẫn ngữ nghĩa giữa Project Rule và SoT. Các nội dung này được chuyển sang thiết kế kỹ thuật hoặc CF-OPEN-029F; không được tự xem là đã xác nhận.

### CF-DEC-033 — Phạm vi, đơn vị lựa chọn và vòng đời tham chiếu `@Main`

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-029E.1`  
**Phương án:** A — Cho phép tham chiếu mọi Main Stage còn khả dụng trong cùng Conversation.  
**Ngày xác nhận:** 24/11/2026

#### Nội dung quyết định

1.  `@Main` là cơ chế tham chiếu tường minh do người dùng chủ động lựa chọn. Người dùng có thể tham chiếu bất kỳ Main Stage nào còn khả dụng trong **cùng Conversation**, bao gồm:
    - Main Stage hiện tại;
    - Main Stage đã khóa và chuyển sang chỉ đọc sau Rollover nhưng chưa bị xóa;
    - Main Stage thuộc tuyến Macro-Fork song song. `@Main` không cho phép tham chiếu Main Stage thuộc Conversation khác hoặc Project khác.
2.  Việc nhập `@Main` chỉ mở cơ chế tìm/chọn nguồn, không tự động đính kèm nội dung. Người dùng phải chọn rõ Main Stage và một đơn vị cấu trúc cần tham chiếu:
    - Toàn bộ Main Stage;
    - Một Chapter thuộc Main Stage;
    - Một Turn thuộc Main Stage. Trích đoạn văn bản tùy ý không thuộc phạm vi lựa chọn cấu trúc của `@Main`; xử lý bằng Quote-to-Prompt theo CF-OPEN-029E.2.
3.  Khi người dùng chọn toàn bộ Main Stage hoặc một Chapter, nội dung mặc định chỉ gồm các Turn hiện còn thuộc tuyến Main tương ứng. Loại trừ mặc định:
    - Turn đã tách khỏi tuyến Main;
    - Nội dung của Sub-Branch chưa được người dùng gộp vào Main. Việc lựa chọn không tự động gộp Sub-Branch, thay đổi cấu trúc Main hoặc thay đổi trạng thái nguồn. Khi chọn một Turn riêng lẻ, hệ thống chỉ lấy đúng Turn được chọn, không mở rộng sang các Turn khác hoặc Sub-Branch.
4.  Tham chiếu `@Main` chỉ có hiệu lực đối với Turn hiện tại mà người dùng gửi kèm. Tham chiếu không tự duy trì sang các Turn tiếp theo và không tạo cơ chế Mount hoặc bộ nhớ ngữ cảnh dài hạn mới.
5.  Turn đích chỉ lưu **metadata tham chiếu** đủ để nhận diện nguồn và đơn vị cấu trúc đã chọn. Không sao chép hoặc lưu bản sao toàn bộ Main Stage/Chapter nguồn vào Turn đích. Nội dung được chọn chỉ được lấy vào Structured Context Package của yêu cầu hiện tại để phục vụ lần sinh phản hồi đó.
6.  Trước khi lấy nội dung và gửi yêu cầu AI, Core Backend phải xác thực lại tại thời điểm gửi:
    - Người dùng có quyền truy cập nguồn;
    - Main Stage thuộc đúng Conversation đang hoạt động và cùng Project với Turn đích;
    - Project còn khả dụng, không ở trạng thái `DELETING`;
    - Main Stage chưa bị xóa, không chỉ còn tombstone và không đang trong tiến trình xóa. Main Stage đã khóa chỉ đọc sau Rollover vẫn hợp lệ nếu chưa bị xóa và người dùng có quyền. Nguồn không vượt qua kiểm tra phải bị từ chối; không sử dụng bản xem trước/cache cũ để khôi phục nội dung.
7.  Nội dung tham chiếu được đóng gói trong khối `EXPLICIT_REFERENCE` riêng theo CF-DEC-029. Khi cùng một nội dung nguồn/đoạn nội dung xuất hiện trùng trong Conversation History hoặc Project KB, ưu tiên giữ biểu diễn do người dùng chủ động chọn trong `EXPLICIT_REFERENCE`, loại bỏ bản nội dung trùng lặp ở khối khác và bảo toàn metadata nguồn gốc. Không loại bỏ một mục Project KB độc lập đã được xác nhận chỉ vì metadata nguồn của mục đó trỏ đến cùng Main/Turn; không thay đổi thẩm quyền của SoT.
8.  Nếu phạm vi được chọn vượt ngân sách Token khả dụng, hệ thống không được âm thầm cắt nội dung, tự đổi sang Chapter/Turn khác hoặc gửi một phần không được người dùng xác nhận. Hệ thống phải thông báo và yêu cầu người dùng thu hẹp phạm vi. Ngân sách và thuật toán phân bổ Token cụ thể thuộc A-11/thiết kế kỹ thuật, không được xem là đã chốt tại CF-DEC-033.
9.  Nội dung lấy từ `@Main` là dữ liệu tham khảo để phân tích, đối chiếu hoặc giải thích; bản thân nội dung đó không trở thành chỉ dẫn có quyền ghi đè System/Platform Instructions, Project Rule `MANDATORY`, quyền truy cập, bất biến nền tảng hoặc quyết định chính thức trong Source of Truth. Việc tham chiếu không tạo, sửa, thay thế hoặc xác nhận quyết định trong SoT.
10. Nếu nguồn bị xóa sau khi Turn đích đã được gửi, metadata tham chiếu được giữ để truy nguyên nhưng phải hiển thị trạng thái nguồn không khả dụng theo CF-DEC-015. Hệ thống không được tự chuyển tham chiếu sang Main Stage khác, không tải lại nội dung đã xóa và không biến metadata/tombstone thành nội dung Prompt.
11. Tham chiếu `@Main` không làm thay đổi Project KB, Source of Truth, trạng thái gộp Sub-Branch hoặc quan hệ kế thừa Macro-Fork. Việc người dùng tham chiếu một Main song song không đồng nghĩa với hợp nhất hai tuyến.

#### Hệ quả kiến trúc

| Thành phần                                          | Trách nhiệm/ràng buộc                                                                                                                          |
| --------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------- |
| `@Main` Selector                                    | Hiển thị Main Stage còn khả dụng trong cùng Conversation; cho phép chọn rõ Main, Chapter hoặc Turn.                                            |
| Main/Structure Resolver                             | Xác định đúng Main, Chapter, Turn và quan hệ tuyến; không mở rộng sang Turn đã tách hoặc Sub-Branch chưa gộp khi chọn Main/Chapter.            |
| Core Backend / Authorization & Lifecycle Validation | Kiểm tra quyền, Project, Conversation, trạng thái Main và trạng thái xóa tại thời điểm gửi; chặn nguồn không khả dụng hoặc Project `DELETING`. |
| Explicit Reference Collector                        | Lấy đúng nội dung đã chọn vào yêu cầu hiện tại; không sao chép toàn bộ nguồn vào Turn đích.                                                    |
| Structured Context Package                          | Đóng gói nội dung trong `EXPLICIT_REFERENCE`, tách khỏi `CONVERSATION_HISTORY`, Project KB và SoT.                                             |
| Deduplication                                       | Ưu tiên biểu diễn tham chiếu tường minh khi trùng nội dung; giữ metadata nguồn và không xóa tri thức KB độc lập.                               |
| Prompt Builder                                      | Trình bày tham chiếu như dữ liệu phân tích, không phải chỉ dẫn có thẩm quyền cao hơn hoặc quyết định chính thức.                               |

#### Kiểm tra tính nhất quán

- **CF-DEC-006:** Nhất quán. Context Box tiếp tục là cơ chế điều hướng và không tự nạp nội dung. `@Main` chỉ đưa nội dung vào Prompt sau khi người dùng chọn rõ đơn vị tham chiếu và gửi Turn.
- **CF-DEC-007:** Nhất quán. Sub-Branch chưa gộp không tự động trở thành tri thức chung; lựa chọn Main/Chapter không tự bao gồm nội dung nhánh chưa gộp và không tự thực hiện thao tác merge.
- **CF-DEC-009:** Nhất quán. Phạm vi `@Main` nằm trong một Conversation và giữ cấu trúc Project → Conversation → Main Stage.
- **CF-DEC-015:** Nhất quán. Nguồn đã xóa chỉ còn tombstone tối thiểu; metadata tham chiếu có thể được giữ nhưng không lưu hoặc phục hồi nội dung nguồn. Tham chiếu trở thành không khả dụng khi nguồn bị xóa.
- **CF-DEC-029:** Nhất quán. `EXPLICIT_REFERENCE` là khối riêng trong Structured Context Package theo từng Turn; không tạo database, kho tri thức hoặc bộ nhớ mới.
- **CF-DEC-030:** Nhất quán. Source Authority và Instruction Precedence vẫn độc lập; dữ liệu tham chiếu không có quyền ghi đè chỉ dẫn nền tảng.
- **CF-DEC-031:** Nhất quán. CF-DEC-031 quy định lịch sử được tự động truy xuất theo tuyến Main tổ tiên; CF-DEC-033 quy định tham chiếu chủ động có thể chọn Macro-Fork song song. Hai cơ chế có phạm vi khác nhau và không thay thế nhau. Main khóa chỉ đọc nhưng còn khả dụng vẫn có thể là nguồn.
- **CF-DEC-032:** Nhất quán. Nội dung tham chiếu không tạo ngoại lệ cho Project Rule `MANDATORY`; bất biến nền tảng, quyền truy cập và thẩm quyền SoT vẫn được giữ.

#### Yêu cầu đồng bộ tài liệu chuẩn

**BranOS-00-0 / CF-SRS-V6 cần được cập nhật** để mô tả phạm vi và hành vi `@Main` theo CF-DEC-033, tối thiểu gồm phạm vi cùng Conversation, các đơn vị lựa chọn, quy tắc loại trừ, kiểm tra quyền/trạng thái lúc gửi, metadata tham chiếu, khối `EXPLICIT_REFERENCE`, ngân sách không cắt ngầm và trạng thái không khả dụng khi nguồn bị xóa.

**Trạng thái cập nhật CF-SRS-V6:** `ALIGNED — Rev 1.1` — CF-DEC-033 đã đồng bộ phạm vi @Main, đơn vị lựa chọn, metadata tham chiếu và kiểm tra quyền/trạng thái vào USR-12. Schema locator và serialization cụ thể vẫn thuộc A-11.

#### Ranh giới quyết định

CF-DEC-033 không chốt schema vật lý của metadata tham chiếu, thuật toán phân bổ Token, định dạng Prompt cụ thể, hoặc hành vi Quote-to-Prompt. Các nội dung này thuộc thiết kế kỹ thuật/A-11 và CF-OPEN-029E.2–029F.

---

### CF-DEC-034 — Phạm vi nguồn, cách ly Project và xác thực toàn vẹn Quote-to-Prompt

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** Một phần `CF-OPEN-029E.2` — phạm vi nguồn, cách ly Project, xác thực quyền và tính toàn vẹn tại thời điểm gửi.  
**Phương án:** A — Cho phép trích dẫn mọi nguồn còn khả dụng mà người dùng có quyền truy cập trong cùng Project.  
**Ngày xác nhận:** 24/11/2026

#### Nội dung quyết định

1.  `Quote-to-Prompt` cho phép người dùng chủ động trích dẫn một đoạn nội dung từ bất kỳ nguồn nào còn khả dụng và người dùng có quyền truy cập trong **cùng Project**, không giới hạn ở Conversation hiện tại. Phạm vi nguồn gồm:
    - Main Stage, Chapter và Turn thuộc Conversation hiện tại hoặc Conversation khác trong cùng Project;
    - Sub-Branch thuộc Conversation hiện tại hoặc Conversation khác trong cùng Project;
    - Bản cô đọng/Chapter Summary/Condensed Context Note còn khả dụng;
    - Mục Project Knowledge Base độc lập còn khả dụng;
    - Bản ghi Source of Truth nếu bản ghi đó được giao diện hỗ trợ hiển thị và người dùng có quyền đọc. Việc mở Dual-Pane hoặc xem một nguồn không tự động đính kèm nội dung; chỉ đoạn văn bản người dùng chủ động chọn mới trở thành Quote.
2.  Không cho phép Quote tham chiếu bất kỳ nguồn nào thuộc Project khác, kể cả khi Project đó cùng thuộc một User. Ranh giới Project được thực thi theo CF-DEC-008. Core Backend phải xác định Project đích từ Conversation/Turn đang nhận Prompt và xác định Project nguồn từ bản ghi nguồn đã được xác thực; không tin `project_id` do Frontend gửi lên nếu chưa kiểm tra quyền. Điều kiện bắt buộc là Project của nguồn phải trùng với Project của Turn đích.
3.  Trước khi gửi Prompt, Core Backend phải xác thực lại:
    - Danh tính User và quyền đọc nguồn cụ thể;
    - Nguồn thuộc cùng Project với Turn đích;
    - Project nguồn/đích còn khả dụng và không ở trạng thái `DELETING`;
    - Nguồn chưa bị xóa, không chỉ còn tombstone, không đang trong tiến trình xóa và không bị vô hiệu hóa theo vòng đời của loại nguồn;
    - Với Project KB và SoT, bản ghi được trích vẫn còn khả dụng và người dùng có quyền truy cập theo chính sách tương ứng. Nếu bất kỳ kiểm tra nào thất bại, Backend phải từ chối Quote đó trước khi gửi yêu cầu sinh AI. Bản Quote đang nằm trong bản nháp không được dùng để vượt qua trạng thái nguồn đã bị vô hiệu hóa.
4.  Backend phải kiểm tra **tính toàn vẹn nội dung Quote so với nguồn chuẩn tại thời điểm gửi**. Không được chỉ tin văn bản Quote do Client gửi lên. Backend phải lấy/đối chiếu nội dung nguồn chuẩn theo định danh và vị trí trích dẫn, hoặc theo phiên bản/hash nguồn nếu loại dữ liệu hỗ trợ. Đoạn Quote chỉ hợp lệ khi văn bản đã chọn khớp với nội dung hiện hành tại vị trí/đơn vị nguồn tương ứng. Nếu nội dung tại vị trí đó đã thay đổi hoặc Backend không thể xác minh chắc chắn, phải từ chối bản Quote cũ và yêu cầu người dùng tải lại nguồn, chọn lại hoặc xác nhận đoạn trích mới. Nếu hệ thống quản lý phiên bản nguồn, metadata Quote phải ghi nhận phiên bản/revision được xác minh tại thời điểm gửi.
5.  Khi gửi thành công, nội dung đoạn Quote được lưu như một phần độc lập của Turn đích theo CF-DEC-015, kèm metadata nguồn gốc. Việc lưu Quote không sao chép toàn bộ nguồn, không sửa nguồn và không tạo quyền truy cập mới vào nguồn. Nếu nguồn bị xóa sau khi gửi, nội dung Quote đã gửi vẫn được giữ trong Turn đích; liên kết nguồn chuyển sang trạng thái không khả dụng theo CF-DEC-015.
6.  Metadata nguồn gốc phải đủ để nhận diện Project, loại nguồn, định danh nguồn, Conversation/Main/Chapter/Turn/Sub-Branch liên quan nếu có, vị trí hoặc locator của đoạn được trích, cùng phiên bản/revision hoặc dấu kiểm tra nội dung nếu loại nguồn hỗ trợ. Schema vật lý, cách biểu diễn locator và thuật toán hash cụ thể chưa được chốt tại CF-DEC-034 và chuyển sang thiết kế kỹ thuật.
7.  Nội dung Quote được đóng gói trong khối `EXPLICIT_REFERENCE` riêng theo CF-DEC-029, bảo toàn nguồn gốc và trạng thái/thẩm quyền của loại nguồn. Quote từ Project KB hoặc SoT vẫn chỉ là nội dung được trích để phân tích; nó không thay đổi trạng thái, hiệu lực hoặc thẩm quyền của bản ghi nguồn. Khi Quote lấy từ SoT, Source Authority và trạng thái hiện hành/lịch sử/bị thay thế của bản ghi SoT tiếp tục được bảo toàn; bản ghi lịch sử không được trình bày như quyết định hiện hành và không bị thay thế bởi bản Quote.
8.  Khử trùng lặp không được xóa hoặc loại bỏ toàn bộ một Turn thuộc mạch `CONVERSATION_HISTORY` đang hoạt động chỉ vì một phần nội dung của Turn đó trùng với đoạn Quote ngắn. Turn lịch sử đang hoạt động và Quote do người dùng chủ động chọn có vai trò khác nhau; phải bảo toàn cả hai. Có thể xử lý bản sao payload trùng lặp ở các candidate phụ trợ khi an toàn, nhưng không được xóa bản ghi nguồn, làm mất Quote tường minh, xóa một mục Project KB độc lập đã xác nhận hoặc làm mất metadata/thẩm quyền của SoT.
9.  Việc Quote từ Sub-Branch chưa gộp được phép trong phạm vi nguồn của quyết định này nếu người dùng có quyền và nguồn còn khả dụng. Tuy nhiên, hành động Quote hoặc gửi Prompt **không tự động đồng nghĩa với Merge Sub-Branch** và không tự nó được xem là xác nhận đưa nội dung nguồn vào Project KB. CF-DEC-007 tiếp tục được bảo toàn. Do Main Turn được đưa vào Project KB theo baseline V6, chính sách xử lý riêng phần Quote block có nguồn từ Sub-Branch chưa gộp khi Turn đích thuộc Main (bao gồm việc loại trừ Quote block khỏi tự động lập chỉ mục hay yêu cầu xác nhận riêng) phải được chốt trong phần còn lại của `CF-OPEN-029E.2`; không được mặc định rằng Quote block đã được miễn khỏi hoặc đã được đưa vào KB.
10. Quote là dữ liệu tham khảo để phân tích, đối chiếu hoặc giải thích. Quote không trở thành chỉ dẫn có quyền ghi đè System/Platform Instructions, quyền truy cập, bất biến nền tảng, Project Rule `MANDATORY` hoặc quyết định chính thức trong Source of Truth. Việc trích dẫn không tạo, sửa, thay thế, xác nhận hoặc thay đổi trạng thái bản ghi SoT.
11. Quyết định này không mở rộng ngân sách Token và không cho phép cắt nội dung Quote âm thầm. Giới hạn Token, cách tính ngân sách và cách yêu cầu người dùng thu hẹp Quote tiếp tục thuộc A-11/thiết kế kỹ thuật; không được xem là đã chốt tại CF-DEC-034.

#### Hệ quả kiến trúc

| Thành phần                            | Trách nhiệm/ràng buộc                                                                                                                                      |
| ------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Dual-Pane / Quote Selector            | Cho phép chọn đoạn văn bản từ các nguồn còn khả dụng trong cùng Project; không tự động đính kèm khi chỉ mở/xem nguồn.                                      |
| Core Backend / Project Scope Resolver | Xác định Project của nguồn và Turn đích từ dữ liệu đã xác thực; bắt buộc cùng `project_id`; không tin Project ID do Client tự khai báo.                    |
| Authorization & Lifecycle Validator   | Kiểm tra quyền đọc, trạng thái Project, nguồn, KB item và SoT record tại thời điểm gửi; từ chối nguồn đã xóa, tombstone, đang xóa hoặc Project `DELETING`. |
| Quote Integrity Validator             | Đối chiếu đoạn Quote với nội dung nguồn chuẩn tại thời điểm gửi; từ chối bản nháp cũ hoặc không thể xác minh.                                              |
| Quote Snapshot Writer                 | Lưu nội dung Quote đã gửi cùng metadata nguồn trong Turn đích; không sao chép toàn bộ nguồn.                                                               |
| Structured Context Package            | Đưa Quote vào `EXPLICIT_REFERENCE`, giữ vai trò và metadata nguồn; không nâng thẩm quyền của Quote.                                                        |
| Deduplication                         | Không loại bỏ Turn thuộc mạch hội thoại đang hoạt động chỉ vì trùng một phần với Quote; không xóa KB độc lập hoặc làm mất thẩm quyền SoT.                  |

#### Kiểm tra tính nhất quán

- **CF-DEC-006:** Nhất quán. Context Box vẫn chỉ điều hướng; Quote chỉ được nạp khi người dùng chủ động chọn và gửi.
- **CF-DEC-007:** Nhất quán có ranh giới. Có thể Quote Sub-Branch chưa gộp để phân tích, nhưng không tự Merge hoặc tự đưa nội dung vào Project KB.
- **CF-DEC-008:** Nhất quán và được cụ thể hóa. Mọi nguồn và Turn đích phải thuộc cùng Project; Backend thực thi `project_id` từ quan hệ sở hữu đã xác thực, không cho phép tham chiếu chéo Project.
- **CF-DEC-009:** Không thay đổi cấu trúc Project → Conversation → Main Stage; Quote có thể đi qua nhiều Conversation nhưng vẫn nằm trong cùng Project.
- **CF-DEC-015:** Nhất quán. Quote đã gửi được giữ độc lập khi nguồn bị xóa; chỉ liên kết nguồn trở thành không khả dụng.
- **CF-DEC-026:** Nhất quán. Quote từ SoT không làm thay đổi trạng thái hiện hành/thay thế của quyết định; SoT vẫn quản lý hiệu lực chính thức.
- **CF-DEC-029:** Nhất quán. Quote thuộc `EXPLICIT_REFERENCE`, giữ nguồn gốc, phạm vi và trạng thái; không tạo kho dữ liệu hoặc bộ nhớ mới.
- **CF-DEC-030:** Nhất quán. Quote không thay đổi Instruction Precedence hoặc Source Authority.
- **CF-DEC-031:** Nhất quán. Quote là tham chiếu chủ động, không thay thế cơ chế chọn Conversation History tự động.
- **CF-DEC-032:** Nhất quán. Quote không thể ghi đè Project Rule `MANDATORY`.
- **CF-DEC-033:** Nhất quán. `@Main` tiếp tục chỉ tham chiếu Main/Chapter/Turn trong cùng Conversation; Quote-to-Prompt có phạm vi rộng hơn ở cấp Project mà không làm thay đổi quyết định `@Main`.

#### Yêu cầu đồng bộ tài liệu chuẩn

**BranOS-00-0 / CF-SRS-V6 cần được cập nhật** để mô tả phạm vi Quote-to-Prompt trong cùng Project, các loại nguồn được phép, ranh giới cách ly Project, kiểm tra quyền/trạng thái và tính toàn vẹn tại thời điểm gửi, bảo toàn Turn đang hoạt động khi khử trùng lặp, cùng quy tắc không tự Merge/đưa Quote từ Sub-Branch vào Project KB.

**Trạng thái cập nhật CF-SRS-V6:** `ALIGNED — Rev 1.1` — CF-DEC-034 đã đồng bộ phạm vi Quote-to-Prompt, xác thực quyền/Project/tính toàn vẹn và bảo toàn Turn đang hoạt động vào USR-12. Schema Quote và ngân sách Token vẫn thuộc A-11.

#### Ranh giới quyết định

CF-DEC-034 chưa chốt hành vi UI khi người dùng sửa Quote đang gắn nguồn (ví dụ chuyển thành văn bản thông thường và bỏ metadata nguồn), schema vật lý/locator/hash, ngân sách Token định lượng và chính sách xác nhận riêng để đưa Quote từ Sub-Branch chưa gộp vào Project KB. Tại thời điểm ban hành CF-DEC-034, các nội dung này được để mở trong CF-OPEN-029E.2 và A-11/thiết kế kỹ thuật.

**Cập nhật sau quyết định:** Các phần chính sách/nghiệp vụ còn mở nêu trên đã được giải quyết bằng CF-DEC-035 và CF-OPEN-029E.2 đã chuyển sang `RESOLVED`. Schema vật lý/locator/hash, ngân sách Token và hành vi khi vượt ngưỡng tiếp tục được chuyển sang A-11/thiết kế kỹ thuật.

---

### CF-DEC-035 — Vòng đời Quote Block, lập chỉ mục Project KB và Promote từ Sub-Branch chưa gộp

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** Phần còn lại của `CF-OPEN-029E.2` — chính sách Quote từ Sub-Branch chưa gộp, quan hệ với tự động đưa Main Turn vào Project KB, nhiều Quote Block, hành vi chỉnh sửa và cơ chế xác nhận Promote.  
**Phương án:** A — Tách biệt tham chiếu và chia sẻ tri thức.  
**Ngày xác nhận:** 24/11/2026

#### Nội dung quyết định

1.  **Cho phép trích dẫn nhưng không tự Merge:** Người dùng được phép Quote một đoạn từ Sub-Branch chưa gộp để phân tích trong Prompt nếu nguồn còn khả dụng, người dùng có quyền và đáp ứng CF-DEC-034. Quote không làm thay đổi trạng thái Sub-Branch, không xác nhận toàn bộ nhánh và không tự đưa nội dung nguồn vào Project KB.

2.  **Lưu Quote snapshot tại Turn đích:** Khi gửi thành công, hệ thống lưu nguyên văn từng Quote Block như một thành phần nội dung độc lập của Turn đích, kèm metadata nguồn theo CF-DEC-015 và CF-DEC-034. Không sửa nội dung nguồn và không sao chép toàn bộ Sub-Branch. Nếu nguồn bị xóa sau khi gửi, Quote snapshot tiếp tục được giữ; trạng thái liên kết nguồn chuyển sang không khả dụng theo CF-DEC-015.

3.  **Loại trừ Quote Block khỏi tự động lập chỉ mục Project KB:** Quote Block có nguồn từ Sub-Branch chưa gộp không tự động trở thành mục tri thức chung, kể cả khi nó nằm trong Prompt của một Turn thuộc Main. Backend phải phân biệt nội dung theo từng khối:
    - Quote Block nguyên văn có nguồn từ Sub-Branch chưa gộp được lưu trong Turn và có thể được sử dụng trong `EXPLICIT_REFERENCE`, nhưng bị loại khỏi quy trình tự động tạo mục/chunk, Full-Text Search và Embedding của Project KB.
    - Ngoại lệ loại trừ này chỉ áp dụng cho Quote Block có nguồn từ Sub-Branch chưa gộp; không tự mở rộng sang các loại nguồn Quote khác khi chưa có quyết định riêng.
    - Phần văn bản thông thường trong câu hỏi của User, không thuộc Quote Block, tiếp tục tuân theo quy tắc tự động đưa Turn còn thuộc Main vào Project KB.
    - Câu trả lời AI mới được sinh ra trên Main tiếp tục tuân theo cùng quy tắc tự động đưa Turn thuộc Main vào Project KB, kể cả khi câu trả lời có phân tích hoặc diễn giải thông tin từ Quote.
    - Việc có Quote Block trong Turn không được làm loại toàn bộ Turn khỏi Project KB. Ngoại lệ chỉ áp dụng cho chính Quote Block; nội dung Main thông thường vẫn được xử lý theo baseline.

4.  **Muốn chia sẻ chính đoạn Quote phải xác nhận riêng:** Nếu người dùng muốn đưa nguyên văn Quote Block vào Project KB, phải thực hiện hành động Promote Quote to Project KB hoặc một luồng chọn lọc tương đương có bước xác nhận rõ ràng. Kết quả là một mục Project KB độc lập, chứa đúng nội dung Quote được chọn và metadata nguồn gốc; không đưa toàn bộ Sub-Branch vào KB, không sửa nguồn và không thay đổi trạng thái Merge của Sub-Branch. Promote sử dụng Quote snapshot đã lưu tại Turn đích, không đọc lại hoặc khôi phục nguồn; nếu nguồn đã bị xóa sau khi gửi, trạng thái liên kết vẫn là không khả dụng theo CF-DEC-015. Backend kiểm tra quyền ghi KB hiện tại và Project đích còn khả dụng. Promote là thao tác tạo tri thức độc lập, không phải thao tác Merge.

5.  **Có thể hoãn nút Promote riêng nhưng không được bỏ xác nhận:** Nếu giao diện Promote Quote riêng chưa được triển khai, có thể dùng luồng chọn lọc Cherry-pick/Condense hiện có làm đường đi thay thế để người dùng chọn và xác nhận nội dung đưa vào KB. Tuy nhiên, nếu luồng này tạo `Condensed Context Note`, mục KB được tạo là bản cô đọng đã được người dùng xác nhận, không phải Quote nguyên văn. Chỉ được coi là Promote nguyên văn khi luồng bảo toàn chính xác đoạn Quote được chọn. Không được mô tả hai kết quả này là tương đương.

6.  **Không loại toàn bộ lượt trao đổi Main chỉ vì có Quote:** Câu hỏi thông thường và câu trả lời AI mới sinh ra trên Main vẫn theo quy tắc tự động đưa Turn thuộc Main vào Project KB như mục 3. Nếu người dùng muốn loại cả lượt trao đổi khỏi Main và KB, sử dụng Retroactive Branching theo Baseline V6 để chuyển Turn (hoặc nhóm Turn liên tiếp phù hợp) sang Sub-Branch mới. Khi Turn không còn thuộc Main, mục KB tương ứng được xử lý theo quy tắc xóa mềm và RAG loại mục đó khi thao tác có hiệu lực. Turn vẫn tồn tại và có thể truy cập trong Sub-Branch; đây không phải thao tác xóa nội dung hội thoại.

7.  **Cho phép nhiều Quote Block độc lập trong một Turn:** Một Prompt/Turn có thể chứa nhiều Quote Block. Mỗi Block có nội dung, định danh tham chiếu, metadata nguồn và trạng thái xác thực riêng; mỗi Block là một tham chiếu độc lập trong `EXPLICIT_REFERENCE`. Việc thêm, gỡ hoặc xác thực một Block không được làm mất metadata của Block khác. Backend phải xác thực từng Block theo CF-DEC-034 trước khi gửi; không được âm thầm bỏ qua một Quote Block không hợp lệ. Nếu có Block không còn hợp lệ, yêu cầu gửi phải dừng để người dùng tải lại, chọn lại hoặc gỡ Block đó.

8.  **Quote Block là tham chiếu chỉ đọc đối với nguồn:** Người dùng không thể dùng Quote để sửa nội dung gốc. Nếu người dùng chỉnh sửa văn bản bên trong một Quote Block trước khi gửi, Block đó được chuyển thành văn bản thông thường; hệ thống gỡ trạng thái Quote và metadata/liên kết nguồn của riêng Block đã chỉnh sửa. Giao diện phải thể hiện rõ việc chuyển đổi để người dùng không hiểu nhầm văn bản đã sửa vẫn là trích dẫn nguyên văn có nguồn xác thực. Block đã chuyển thành văn bản thường không còn đủ metadata để Promote như một Quote có nguồn; các Quote Block khác không bị ảnh hưởng và nguồn gốc không bị sửa.

9.  **Không thay đổi thẩm quyền nguồn:** Quote Block và mục KB được Promote không ghi, sửa, xác nhận hoặc thay thế Source of Truth; không thay đổi Instruction Precedence, Source Authority, Project Rule `MANDATORY` hoặc quyền truy cập. Mục KB được Promote vẫn là tri thức độc lập có nguồn gốc, không trở thành quyết định chính thức của SoT.

10. **Ngân sách Token và tính toàn vẹn khi vượt ngưỡng:** Nguyên tắc không cắt nội dung Quote âm thầm tại CF-DEC-034 tiếp tục có hiệu lực. Ngân sách Token định lượng, ngưỡng cảnh báo, hành vi khi vượt ngưỡng và cách xử lý việc rút gọn/cắt nội dung có sự tham gia của người dùng được chuyển sang A-11/thiết kế kỹ thuật; không được tự suy diễn các giá trị hoặc hành vi này từ CF-DEC-035.

11. **Chi tiết kỹ thuật được chuyển tiếp:** Schema vật lý cho nhiều Quote Block, cấu trúc content block, locator, revision/hash, dấu hiệu loại trừ khỏi Project KB indexing, cách tạo mục KB độc lập khi Promote và chi tiết cập nhật/chỉ mục được xác định trong A-11/thiết kế kỹ thuật. Không tạo kho dữ liệu hoặc bộ nhớ mới ngoài Project KB và dữ liệu Turn hiện có.

#### Hệ quả kiến trúc

| Thành phần                   | Trách nhiệm/ràng buộc                                                                                                                                                                                                          |
| ---------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Quote Selector / Dual-Pane   | Cho phép tạo nhiều Quote Block độc lập từ nguồn cùng Project; hiển thị nguồn; không cho sửa nội dung nguồn.                                                                                                                    |
| Quote Block Editor           | Giữ Block ở trạng thái tham chiếu chỉ đọc; nếu văn bản bị sửa, chuyển Block đó thành văn bản thường và gỡ metadata nguồn.                                                                                                      |
| Core Backend / Authorization | Kiểm tra quyền đọc nguồn, quyền ghi Project KB khi Promote và ranh giới Project theo CF-DEC-008/034.                                                                                                                           |
| Quote Integrity Validator    | Xác thực riêng từng Quote Block theo nguồn chuẩn tại thời điểm gửi; không gửi nội dung trích dẫn cũ/không xác minh được.                                                                                                       |
| Turn Persistence             | Lưu nguyên văn Quote Block và metadata nguồn trong Turn đích; bảo toàn snapshot theo CF-DEC-015.                                                                                                                               |
| Project KB Ingestion         | Chỉ loại Quote Block có nguồn từ Sub-Branch chưa gộp (chưa Promote) khỏi tự động lập chỉ mục; các loại Quote khác tiếp tục theo quy tắc tương ứng đã xác nhận. Nội dung Main thông thường và câu trả lời AI vẫn theo baseline. |
| Quote Promotion              | Chỉ tạo mục KB độc lập sau xác nhận riêng; không Merge Sub-Branch và không sửa SoT.                                                                                                                                            |
| Retroactive Branching        | Chuyển Turn khỏi Main sang Sub-Branch; xử lý mục KB tương ứng theo baseline, không xóa lịch sử Turn.                                                                                                                           |
| Structured Context Package   | Biểu diễn từng Quote Block như tham chiếu độc lập trong `EXPLICIT_REFERENCE`, giữ metadata và nguồn gốc.                                                                                                                       |

#### Kiểm tra tính nhất quán

- **CF-DEC-006:** Nhất quán. Mở Dual-Pane không tự nạp nội dung; chỉ Quote được người dùng chọn và gửi mới vào Prompt.
- **CF-DEC-007:** Nhất quán và được cụ thể hóa. Sub-Branch chưa gộp có thể được Quote để phân tích, nhưng Quote Block không tự động trở thành tri thức chung. Chỉ Promote hoặc luồng chọn lọc có xác nhận mới tạo mục KB độc lập.
- **CF-DEC-008:** Nhất quán. Nguồn Quote và Project đích phải cùng Project; thao tác Promote cũng phải kiểm tra quyền ghi KB và trạng thái Project.
- **CF-DEC-012:** Nhất quán. Project KB vẫn là kho tri thức dùng chung toàn Project; Quote Block chỉ được đưa vào đó sau xác nhận riêng.
- **CF-DEC-015:** Nhất quán. Quote snapshot đã gửi tiếp tục tồn tại khi nguồn bị xóa; liên kết nguồn chuyển sang không khả dụng.
- **CF-DEC-026:** Nhất quán. Quote hoặc mục KB được Promote không thay đổi hiệu lực và thẩm quyền của SoT.
- **CF-DEC-029:** Nhất quán. Mỗi Quote Block được biểu diễn trong `EXPLICIT_REFERENCE`; không tạo database hoặc bộ nhớ mới.
- **CF-DEC-030:** Nhất quán. Quote không thay đổi Instruction Precedence hoặc Source Authority.
- **CF-DEC-031:** Nhất quán. Quote chủ động không thay thế Conversation History; quy tắc bảo toàn Turn đang hoạt động khi khử trùng lặp của CF-DEC-034 tiếp tục có hiệu lực.
- **CF-DEC-032:** Nhất quán. Quote và mục KB được Promote không thể ghi đè Project Rule `MANDATORY`.
- **CF-DEC-033:** Nhất quán. `@Main` vẫn tham chiếu Main/Chapter/Turn theo phạm vi cùng Conversation; Quote-to-Prompt giữ phạm vi nguồn rộng hơn ở cấp Project theo CF-DEC-034.
- **CF-DEC-034:** Được cụ thể hóa. Phạm vi nguồn, cách ly Project, xác thực quyền/trạng thái/tính toàn vẹn và lưu Quote snapshot tiếp tục có hiệu lực; CF-DEC-035 bổ sung chính sách lập chỉ mục, Promote, nhiều Quote Block và chỉnh sửa.

#### Yêu cầu đồng bộ tài liệu chuẩn

**BranOS-00-0 / CF-SRS-V6 phải được cập nhật** để mô tả đầy đủ.

1. Nhiều Quote Block độc lập trong một Turn và việc lưu nguyên văn cùng metadata nguồn.
2. Quote Block từ Sub-Branch chưa gộp không tự động vào Project KB; phần nội dung thông thường và câu trả lời AI trên Main vẫn theo quy tắc tự động lập chỉ mục.
3. Promote Quote cần xác nhận riêng, tạo mục KB độc lập và không Merge Sub-Branch.
4. Phương án dùng luồng Cherry-pick/Condense khi hoãn nút Promote, phân biệt rõ Quote nguyên văn với Condensed Context Note.
5. Quote Block chỉ đọc; chỉnh sửa nội dung làm chuyển thành văn bản thường và gỡ metadata nguồn.
6. Retroactive Branching là thao tác chuyển Turn khỏi Main, không phải công tắc loại trừ KB đơn thuần.
7. Quy tắc xác thực từng Quote Block, bảo toàn snapshot và không cắt Quote âm thầm.

**Trạng thái cập nhật CF-SRS-V6:** `ALIGNED — Rev 1.1` — CF-DEC-035 đã đồng bộ Quote snapshot, ngoại lệ auto-index, Promote, nhiều Quote Block và hành vi chỉnh sửa vào USR-12 và mô hình dữ liệu. Schema vật lý và pipeline ingestion vẫn thuộc CF-OPEN-031.

#### Phần chuyển sang A-11/thiết kế kỹ thuật

- Schema vật lý và cấu trúc lưu nhiều Quote Block.
- Locator, revision/hash và cách xác minh nguồn theo từng loại dữ liệu.
- Cơ chế đánh dấu và loại Quote Block khỏi pipeline Project KB ingestion/indexing.
- Chi tiết triển khai thao tác Promote và luồng Cherry-pick thay thế.
- Ngân sách Token, ngưỡng cảnh báo và hành vi khi vượt giới hạn; giữ nguyên nguyên tắc không cắt Quote âm thầm.
- Thuật toán khử trùng lặp và cách phân bổ ngân sách Context Package.

**Kết luận:** `CF-OPEN-029E.2` được đóng ở mức chính sách/nghiệp vụ bằng CF-DEC-034 và CF-DEC-035. Các nội dung còn lại là chi tiết kỹ thuật thuộc A-11, không còn là điểm mở ngăn cản việc chốt chính sách Quote-to-Prompt.

---

### CF-OPEN-029E.2 — Quote-to-Prompt: trích đoạn, nội dung độc lập và nguồn gốc

**Trạng thái:** `RESOLVED`  
**Quyết định giải quyết:** `CF-DEC-034` và `CF-DEC-035`  
**Nhóm:** Context / Explicit Reference / Data Lifecycle  
**Mức ảnh hưởng:** Cao

#### Kết quả giải quyết

1.  **Phạm vi nguồn và cách ly Project:** RESOLVED bằng CF-DEC-034. Quote được chọn từ mọi nguồn còn khả dụng mà User có quyền trong cùng Project; không tham chiếu chéo Project.
2.  **Quote snapshot và vòng đời:** RESOLVED bằng CF-DEC-015/034/035. Nội dung Quote đã gửi được lưu nguyên văn tại Turn đích cùng metadata nguồn; khi nguồn bị xóa, snapshot vẫn tồn tại và liên kết chuyển sang không khả dụng.
3.  **Nhiều Quote Block và chỉnh sửa:** RESOLVED bằng CF-DEC-035. Một Turn có thể chứa nhiều Quote Block độc lập. Quote là tham chiếu chỉ đọc; chỉnh sửa nội dung làm Block đó chuyển thành văn bản thường và gỡ metadata nguồn.
4.  **Sub-Branch chưa gộp và Project KB:** RESOLVED bằng CF-DEC-035. Được Quote để phân tích; Quote Block không tự động được lập chỉ mục vào KB. Phần văn bản thông thường của câu hỏi và câu trả lời AI trên Main vẫn tuân theo quy tắc Main auto-KB.
5.  **Promote Quote:** RESOLVED bằng CF-DEC-035. Muốn lưu chính đoạn Quote phải xác nhận riêng; tạo mục KB độc lập, không Merge Sub-Branch. Có thể hoãn nút Promote riêng và dùng luồng chọn lọc có xác nhận, nhưng phải phân biệt Quote nguyên văn với Condensed Context Note.
6.  **Loại toàn bộ lượt trao đổi Main:** RESOLVED bằng CF-DEC-035 và Baseline V6. Dùng Retroactive Branching để chuyển Turn khỏi Main; mục KB tương ứng được xử lý theo quy tắc vòng đời Main và Turn vẫn tồn tại trong Sub-Branch.
7.  **Xác thực, tính toàn vẹn và khử trùng lặp:** RESOLVED bằng CF-DEC-034. Backend xác thực quyền, Project, trạng thái và nội dung từng Quote tại thời điểm gửi; không loại bỏ Turn thuộc mạch `CONVERSATION_HISTORY` đang hoạt động chỉ vì trùng một phần với Quote.
8.  **Thẩm quyền nguồn:** RESOLVED bằng CF-DEC-034/035. Quote chỉ là tham chiếu; không ghi đè Project Rule `MANDATORY`, Instruction Precedence hoặc Source Authority của SoT.

#### Nội dung chuyển sang A-11/thiết kế kỹ thuật

- Schema vật lý, cấu trúc content block và lưu nhiều Quote Block.
- Locator, revision/hash và cơ chế xác minh nguồn.
- Cách loại Quote Block khỏi Project KB ingestion/indexing và tạo mục KB khi Promote.
- Ngân sách Token định lượng, ngưỡng cảnh báo và hành vi khi vượt giới hạn. Nguyên tắc không cắt Quote âm thầm tại CF-DEC-034 vẫn có hiệu lực.
- Thuật toán khử trùng lặp, phân bổ ngân sách và chi tiết Prompt serialization.

#### Đồng bộ tài liệu chuẩn

**BranOS-00-0 / CF-SRS-V6:** `ALIGNED — Rev 1.1` — CF-DEC-034/035 đã được đồng bộ vào USR-12, mô hình dữ liệu và quy tắc Project KB Ingestion. Schema Quote, locator/hash và pipeline Promote vẫn thuộc CF-OPEN-031.

**Kết luận:** CF-OPEN-029E.2 đã được giải quyết ở mức chính sách/nghiệp vụ. Các chi tiết kỹ thuật còn lại được chuyển sang A-11 và không giữ trạng thái OPEN của mục này.

---

### CF-DEC-036 — Cấu trúc Prompt, bảo toàn căn cứ và xử lý xung đột ngữ nghĩa

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-029F`  
**Phương án:** A — Authority-aware Prompt, được bổ sung tín hiệu A-09, ranh giới dữ liệu/chỉ dẫn và phân công kiểm tra Backend/Gemini.  
**Ngày xác nhận:** 24/11/2026

#### Nội dung quyết định

1.  **Cấu trúc logic Prompt:** Với mỗi yêu cầu sinh phản hồi, Prompt Builder phải tổ chức nội dung theo các nhóm logic sau, phù hợp với Structured Context Package tại CF-DEC-029:
    - **A — SYSTEM / PLATFORM POLICY:** chỉ dẫn nền tảng, bất biến và giới hạn vận hành.
    - **B — CURRENT USER REQUEST:** nguyên văn yêu cầu người dùng trong lượt hiện tại, bao gồm nội dung và định dạng đầu ra được người dùng nêu trực tiếp. Không đưa tín hiệu suy luận/phân loại của Backend vào khối này.
    - **C — INTELLIGENCE CONTEXT:** Project Information, Project Rules, Project Skills và Personal Intelligence; phải giữ nguyên trạng thái công tắc, loại nội dung, phạm vi và phân loại áp dụng. Project Information và thông tin cá nhân là dữ liệu nền; Project Rules/Skills chỉ có vai trò chỉ dẫn theo CF-DEC-030/032.
    - **D — KNOWLEDGE & EVIDENCE DATA:** các khối Source of Truth, Project Knowledge Base, Conversation History và `EXPLICIT_REFERENCE`. Mỗi nguồn tiếp tục được biểu diễn riêng, giữ metadata nguồn gốc, phạm vi, trạng thái và thẩm quyền.
    - **E — RESPONSE INSTRUCTIONS:** các chỉ dẫn xử lý áp dụng cho lượt sinh hiện tại. E gồm tín hiệu điều phối do Backend xác định/tổng hợp (Intent Context theo CF-DEC-028 và Evidence Sufficiency theo CF-DEC-027), cùng các quy tắc phản hồi về thẩm quyền nguồn, xử lý xung đột và giới hạn kết luận. E không lặp lại hoặc thay thế nguyên văn yêu cầu và định dạng đầu ra do người dùng nêu tại B. Cấu trúc A–E là mô hình tổ chức logic, không phải schema vật lý hoặc thứ tự ưu tiên mới. Việc đặt các khối gần nhau trong Prompt không làm thay đổi Instruction Precedence hoặc Source Authority.

2.  **Bảo toàn Instruction Precedence và Source Authority:**
    - Giữ nguyên thứ tự ưu tiên chỉ dẫn tại CF-DEC-030: `System / Platform Instructions > Current User Request > Project Intelligence > Personal Intelligence`.
    - Áp dụng phân loại Project Rule trước priority theo CF-DEC-032: `MANDATORY` không thể bị yêu cầu chat ghi đè; `OVERRIDABLE` và Project Skill có thể được ngoại lệ cục bộ trong phạm vi đã xác nhận.
    - Source Authority tiếp tục được xác định theo chức năng. SoT là nguồn chính thức duy nhất xác định quyết định hiện hành; Project KB, Conversation History và `EXPLICIT_REFERENCE` không tự xác lập hoặc thay đổi quyết định chính thức.
    - Khối E không tạo một cấp ưu tiên độc lập và không được dùng để âm thầm ghi đè yêu cầu hiện tại. Các chỉ dẫn về căn cứ, thẩm quyền, quyền truy cập và giới hạn nền tảng phải được tuân thủ; định dạng/cách trình bày phải theo yêu cầu hiện tại nếu không xung đột với các ràng buộc đó.

3.  **Tích hợp tín hiệu A-09 vào Prompt:** Context Compiler/Prompt Builder phải chuyển tiếp kết quả đã được xác định trong A-09:
    - **Intent Context:** mục đích và phạm vi câu hỏi theo CF-DEC-028, bao gồm ngữ cảnh cần thiết để hiểu câu hỏi tiếp nối, chủ đề/thực thể được nhắc đến và loại tri thức/thời gian cần sử dụng. Đây là tín hiệu mô tả kết quả nhận diện, không phải Decision Key hoặc Domain Enum đóng.
    - **Evidence Sufficiency:** một trong ba mức ngữ nghĩa theo CF-DEC-027: đủ căn cứ, đủ căn cứ một phần hoặc không đủ căn cứ. Đây là kết quả đánh giá căn cứ của pipeline, không phải kết luận do Gemini tự tạo lại bằng một lượt gọi phân loại riêng.
    - Gemini phải giới hạn kết luận theo mức Evidence Sufficiency: với mức đủ căn cứ, chỉ kết luận trong phạm vi căn cứ; với mức đủ một phần, chỉ trả lời phần được hỗ trợ và nêu rõ giới hạn; với mức không đủ căn cứ, thông báo chưa tìm thấy căn cứ phù hợp/đầy đủ và không suy diễn thành sự thật. Không tìm thấy kết quả không đồng nghĩa với việc thông tin hoặc quyết định chưa từng tồn tại.
    - Evidence Sufficiency và tính nhất quán của SoT là hai khía cạnh riêng. Có đủ tài liệu không đồng nghĩa các tài liệu thống nhất. Nếu Gemini nhận diện được xung đột chưa được giải quyết, Gemini không được đưa ra một kết luận hiện hành duy nhất chỉ dựa vào việc có đủ số lượng căn cứ. Gemini không được tự nâng mức căn cứ do Backend cung cấp; có thể nêu thêm giới hạn nếu phát hiện mâu thuẫn trong nội dung đã nhận.

4.  **Project Knowledge Base mâu thuẫn với Source of Truth:** SoT tiếp tục xác định quyết định chính thức hiện hành theo CF-DEC-026. Project KB chỉ được sử dụng làm căn cứ, bối cảnh, đề xuất hoặc lịch sử thảo luận; không được dùng để ghi đè, thay thế hoặc làm thay đổi trạng thái SoT. Khi KB có nội dung trái với quyết định hiện hành, Gemini phải trình bày rõ sự khác biệt và không mô tả nội dung KB như quyết định đã được phê duyệt. Với câu hỏi lịch sử/so sánh, có thể trình bày nội dung cũ nếu được truy xuất hợp lệ và phải gắn ngữ cảnh lịch sử tương ứng.

5.  **Project Rule `MANDATORY` mâu thuẫn với SoT:** Không tự động vô hiệu hóa hoặc ghi đè một trong hai nguồn. SoT vẫn có thẩm quyền xác định quyết định chính thức; Project Rule `MANDATORY` vẫn là ràng buộc bắt buộc trong phạm vi Project theo CF-DEC-032.
    - Với câu hỏi cung cấp thông tin, giải thích hoặc đối chiếu, Gemini vẫn được phép trả lời, nhưng phải cảnh báo rõ xung đột và trình bày đúng vai trò của từng nguồn.
    - Với tác vụ yêu cầu triển khai/thực hiện mà không thể đồng thời đáp ứng quyết định SoT và Rule `MANDATORY`, Gemini không được tự chọn một nguồn để triển khai hoặc tạo hướng dẫn như thể không có xung đột. Phải dừng phần thực thi/đề xuất triển khai không thể đáp ứng đồng thời, nêu xung đột và yêu cầu người có thẩm quyền rà soát/cập nhật nguồn tương ứng.
    - Nếu hai nội dung vẫn có thể đồng thời được đáp ứng, không cần dừng tác vụ chỉ vì có khác biệt; phải nêu giới hạn liên quan khi cần thiết.

6.  **Project Rule `OVERRIDABLE` mâu thuẫn với SoT:** Dùng SoT làm căn cứ xác định quyết định chính thức hiện hành. Gemini phải nêu rõ Rule đang không nhất quán với SoT và hướng dẫn người dùng cập nhật Rule tại màn hình Settings có thẩm quyền theo CF-DEC-032. Không tự sửa, bật/tắt, xóa hoặc ghi ngược vào Project Rule, SoT hay Profile. Ngoại lệ cục bộ do yêu cầu hiện tại chỉ có hiệu lực trong phạm vi được CF-DEC-030/032 cho phép và không làm thay đổi quyết định chính thức đã lưu trong SoT.

7.  **Nhiều bản ghi SoT cùng có hiệu lực nhưng mâu thuẫn:**
    - Backend kiểm tra và gắn cờ bất nhất có thể xác định bằng cấu trúc/metadata, bao gồm trạng thái bản ghi và các quan hệ thay thế được lưu trong SoT. Backend không tự chọn bản ghi theo thời gian cập nhật và không tự suy diễn quan hệ thay thế chưa được xác nhận.
    - Do CF-DEC-005 không sử dụng Decision Key/Domain Enum đóng để bao quát mọi chủ đề, Gemini được hướng dẫn nhận diện mâu thuẫn ngữ nghĩa giữa các bản ghi SoT cùng có hiệu lực đã được truy xuất và đưa vào Context Package, ngay trong lượt sinh phản hồi hiện tại.
    - Nếu phát hiện mâu thuẫn ngữ nghĩa hoặc nhận cờ bất nhất cấu trúc, Gemini phải thông báo rằng chưa thể xác định duy nhất quyết định hiện hành từ các căn cứ được cung cấp; không tự chọn theo thời gian, không tự hợp nhất và không tự sửa SoT. Người dùng cần xử lý tại SoT theo quy trình có thẩm quyền.
    - Phạm vi nhận diện ngữ nghĩa chỉ gồm các bản ghi SoT thực tế được truy xuất và đưa vào lượt Prompt hiện tại. Không tuyên bố đã kiểm tra toàn bộ SoT nếu Backend chưa truy xuất/kiểm tra toàn bộ phạm vi đó.

8.  **Tách biệt chỉ dẫn và dữ liệu, hạn chế Prompt Injection:** Prompt Builder phải dùng khung cấu trúc/nhãn nguồn tường minh để phân biệt các phần chỉ dẫn và các phần dữ liệu:
    - A là chỉ dẫn nền tảng; các chỉ dẫn trong C được giữ đúng loại và mức áp dụng; E là quy tắc xử lý/phản hồi cho lượt hiện tại.
    - D là dữ liệu để phân tích, đối chiếu hoặc trích dẫn. Mọi câu lệnh hoặc chỉ dẫn xuất hiện bên trong Project KB, Conversation History và `EXPLICIT_REFERENCE` phải được hiểu là nội dung dữ liệu của nguồn, không tự trở thành chỉ dẫn điều khiển Gemini và không có quyền ghi đè A, B, C hoặc E.
    - Conversation History vẫn được sử dụng để duy trì tính liên tục của hội thoại và hiểu trạng thái công việc; tuy nhiên, câu lệnh lịch sử không tự động trở thành chỉ dẫn đang có hiệu lực cho lượt hiện tại nếu không được yêu cầu hiện tại tiếp tục/xác nhận.
    - Việc đóng khung/đặt nhãn giúp giảm nguy cơ lẫn chỉ dẫn nhưng không được xem là biện pháp bảo đảm chống Prompt Injection tuyệt đối. Quyền truy cập, vòng đời nguồn và các hành động có tác động dữ liệu vẫn phải được Core Backend kiểm tra/thực thi độc lập; không giao quyền cưỡng chế các bất biến này cho Prompt.

9.  **Tương thích Gemini và mở rộng Provider:** ContextFlow duy trì mô hình Prompt Envelope ở mức logic độc lập Provider. Provider Adapter chịu trách nhiệm ánh xạ các nhóm A–E hoặc các thành phần con của chúng sang khả năng và cấu trúc API/SDK của Provider được chọn. CF-DEC-036 không cố định việc ánh xạ A, C hoặc E vào `system instruction` hay phần nội dung request động; lựa chọn cụ thể được thực hiện trong A-11/thiết kế kỹ thuật.
    - **Bất biến đối với B và D:** Không đưa nội dung người dùng trong B hoặc dữ liệu truy xuất động trong D vào `system instruction` như chỉ dẫn nền tảng ổn định. Nội dung này phải giữ đúng vai trò yêu cầu hiện tại hoặc dữ liệu tham khảo.
    - **Phân rã C trước khi ánh xạ:** C chứa cả dữ liệu nền và nội dung có tính chỉ dẫn. Provider Adapter/Prompt Builder phải phân biệt Project Information và thông tin cá nhân với Project Rules/Skills; không ánh xạ toàn bộ C như một khối đồng nhất hoặc mặc định gán cùng một mức ưu tiên cho mọi thành phần.
    - **Xử lý E:** E là chỉ dẫn điều phối phản hồi theo từng lượt. Cách ánh xạ E phụ thuộc khả năng Provider, nhưng không được tạo cấp ưu tiên mới, âm thầm ghi đè B hoặc làm thay đổi Instruction Precedence/Source Authority.
    - **Ánh xạ A/C/E:** Vị trí, trường API, thứ tự serialization và việc sử dụng system/developer instruction hoặc nội dung request cho A, các thành phần C và E được để cho Provider Adapter quyết định tại A-11 trên cơ sở khả năng thực tế của API/SDK đang chọn.
    - **Tối ưu Provider:** Prompt Caching và các tối ưu chi phí/độ trễ chỉ được xem xét sau khi xác định API/SDK/model mục tiêu và đánh giá bằng thử nghiệm. Không được giả định một cách ánh xạ cụ thể tự động tạo cache hit hoặc được ưu tiên hơn tính đúng đắn.
    - Mọi cách ánh xạ phải bảo toàn Instruction Precedence, Source Authority, phân loại chỉ dẫn/dữ liệu, nguồn gốc và phạm vi của từng khối. Không giả định Gemini cung cấp một API channel độc lập cho từng nhóm A–E.

10. **Không gọi thêm LLM để kiểm tra xung đột:** Backend thực hiện các kiểm tra cấu trúc/metadata có thể xác định. Gemini thực hiện phân tích mâu thuẫn ngữ nghĩa trong chính lượt gọi sinh phản hồi của yêu cầu hiện tại; không gọi thêm LLM hoặc một lượt Gemini phân loại riêng chỉ để phát hiện xung đột. Quyết định này không thay đổi quy định không dùng LLM rerank tại CF-DEC-025/027. Việc nhận diện ngữ nghĩa của Gemini là hỗ trợ suy luận, không phải bảo đảm phát hiện mọi mâu thuẫn.

11. **Không tự động thay đổi nguồn có thẩm quyền:** Prompt Builder/Gemini không được tự ghi, sửa, xác nhận, thay thế hoặc thay đổi trạng thái Source of Truth; không tự thay đổi Project Rule, Project Skill hoặc Personal Intelligence. Việc thay đổi cấu hình đã lưu tiếp tục phải thực hiện qua giao diện có thẩm quyền theo CF-DEC-032.

#### Hệ quả kiến trúc

| Thành phần                         | Trách nhiệm/ràng buộc                                                                                                                                                                |
| ---------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Intent Resolver / Context Compiler | Chuyển tiếp mục đích và phạm vi câu hỏi theo CF-DEC-028; không tạo Decision Key/Domain Enum đóng.                                                                                    |
| Evidence Sufficiency               | Cung cấp một trong ba mức đủ căn cứ/đủ một phần/không đủ căn cứ theo CF-DEC-027; không yêu cầu Gemini phân loại riêng.                                                               |
| SoT Structural Validator           | Kiểm tra trạng thái và quan hệ thay thế có thể xác định bằng cấu trúc/metadata; gắn cờ bất nhất, không tự chọn theo thời gian.                                                       |
| Source Authority Resolver          | Giữ vai trò SoT, Project KB, Conversation History và `EXPLICIT_REFERENCE` theo CF-DEC-030/026.                                                                                       |
| Instruction Resolver               | Áp dụng Instruction Precedence và phân loại `MANDATORY`/`OVERRIDABLE` theo CF-DEC-030/032.                                                                                           |
| Prompt Builder                     | Tạo Prompt Envelope logic A–E; bảo toàn nguồn, phạm vi, trạng thái, thẩm quyền, Intent Context và Evidence Sufficiency; tách chỉ dẫn khỏi dữ liệu bằng nhãn/khung cấu trúc.          |
| Provider Adapter                   | Ánh xạ Prompt Envelope sang API/SDK Gemini hoặc Provider khác; không thay đổi ngữ nghĩa/độ ưu tiên của các nhóm.                                                                     |
| Gemini Chat API                    | Trong cùng lượt sinh phản hồi, giới hạn kết luận theo căn cứ, áp dụng thẩm quyền nguồn và nhận diện mâu thuẫn ngữ nghĩa trong các bản ghi đã truy xuất; không được tự sửa SoT/Rules. |
| Core Backend / Authorization       | Tiếp tục thực thi quyền, phạm vi Project, trạng thái nguồn và các bất biến nền tảng độc lập với Prompt.                                                                              |

#### Kiểm tra tính nhất quán

- **CF-DEC-004:** Nhất quán. Gemini vẫn là Provider sinh phản hồi trong V6; Prompt Envelope/Provider Adapter cho phép mở rộng Provider mà không khóa kiến trúc vào một định dạng request riêng.
- **CF-DEC-005:** Nhất quán. Không bổ sung Decision Key hoặc Domain Enum đóng; Gemini phân tích ngữ nghĩa trên các bản ghi SoT thực tế được truy xuất.
- **CF-DEC-012/026:** Nhất quán. SoT tiếp tục là nguồn chính thức duy nhất xác định quyết định hiện hành; Project KB không ghi đè SoT và chỉ cung cấp căn cứ/lịch sử.
- **CF-DEC-027:** Được cụ thể hóa. Evidence Sufficiency được chuyển vào Prompt; Gemini giới hạn kết luận theo ba mức căn cứ; không thay đổi Relevance Gate hoặc bổ sung LLM rerank.
- **CF-DEC-028:** Được cụ thể hóa. Intent Context và phạm vi truy xuất được chuyển vào Prompt; không gọi Gemini riêng để phân loại mục đích.
- **CF-DEC-029:** Nhất quán. Prompt được xây dựng từ Structured Context Package; không tạo database, kho tri thức hoặc bộ nhớ mới.
- **CF-DEC-030:** Nhất quán. Instruction Precedence và Source Authority tiếp tục độc lập; vị trí/serialization không tạo cấp ưu tiên mới.
- **CF-DEC-031:** Nhất quán. Conversation History cung cấp tính liên tục hội thoại nhưng không trở thành nguồn chỉ dẫn có thẩm quyền mới.
- **CF-DEC-032:** Nhất quán. `MANDATORY` không bị ghi đè; `OVERRIDABLE`/Skill chỉ được ngoại lệ trong phạm vi cho phép; chat không trực tiếp sửa cấu hình đã lưu.
- **CF-DEC-033/034/035:** Nhất quán. `EXPLICIT_REFERENCE` và Quote Block tiếp tục là dữ liệu tham khảo có metadata; không ghi đè SoT, Project Rule hoặc chỉ dẫn nền tảng.
- **CF-DEC-025:** Nhất quán. Không sử dụng LLM rerank; phân tích mâu thuẫn trong lượt sinh phản hồi không phải bước xếp hạng candidate.

#### Yêu cầu đồng bộ tài liệu chuẩn

**BranOS-00-0 / CF-SRS-V6 cần được cập nhật** để mô tả tối thiểu.

1. Cấu trúc logic Prompt A–E và ranh giới giữa chỉ dẫn với dữ liệu.
2. Việc chuyển Intent Context và Evidence Sufficiency theo CF-DEC-027/028 vào Prompt.
3. Quy tắc trả lời khi Evidence Sufficiency ở mức đủ căn cứ, đủ một phần hoặc không đủ căn cứ.
4. Xử lý xung đột Project KB/SoT, Project Rule `MANDATORY`/`OVERRIDABLE` với SoT và nhiều bản ghi SoT cùng có hiệu lực.
5. Phân công Backend kiểm tra bất nhất cấu trúc, Gemini phân tích mâu thuẫn ngữ nghĩa trong cùng lượt sinh phản hồi; không gọi thêm LLM.
6. Provider Adapter và nguyên tắc đóng khung dữ liệu tham khảo, không xem nội dung KB/Conversation History/`EXPLICIT_REFERENCE` là chỉ dẫn điều khiển.

**Trạng thái cập nhật CF-SRS-V6:** `ALIGNED — Rev 1.1` — CF-DEC-036 đã đồng bộ Prompt A–E, Intent Context, Evidence Sufficiency, xử lý xung đột và ranh giới chỉ dẫn/dữ liệu vào Mục d) và e). Schema vật lý, serialization, Provider mapping và Prompt Audit vẫn thuộc A-11.

#### Nội dung chuyển sang A-11/thiết kế kỹ thuật

- Ngân sách Token tổng thể và cách phân bổ cho từng nhóm A–E/nguồn.
- Thứ tự và thuật toán cắt giảm ngữ cảnh khi vượt ngân sách; không được tự suy diễn thành quy tắc đã chốt.
- Ngưỡng cảnh báo, nội dung cảnh báo và hành vi yêu cầu người dùng thu hẹp phạm vi.
- Cơ chế cô đọng/rút gọn, điều kiện kích hoạt và bước xác nhận của người dùng nếu cần.
- Schema vật lý của Structured Context Package/Prompt Envelope, tên trường, kiểu dữ liệu và miền giá trị.
- Định dạng serialization/request cụ thể cho Gemini API và các Provider khác.
- Cơ chế ghi log/audit Prompt và các chi tiết kỹ thuật chưa được xác nhận khác.

#### Ranh giới quyết định

CF-DEC-036 chốt chính sách và cấu trúc logic Prompt, không chốt schema vật lý, JSON request, ngân sách Token, thuật toán cắt/cô đọng hoặc ngưỡng cảnh báo. Gemini chỉ phân tích các căn cứ đã được truy xuất và đưa vào Prompt; không bảo đảm phát hiện mâu thuẫn ở nguồn chưa truy xuất. Các kiểm tra quyền, trạng thái và bất biến nền tảng vẫn thuộc Backend. Không phát sinh lượt gọi LLM bổ sung, không tạo Decision Key/Domain Enum đóng và không tạo nguồn dữ liệu/bộ nhớ mới.

---

### CF-OPEN-029F — Cấu trúc Prompt và xử lý xung đột khi sinh phản hồi

**Trạng thái:** `RESOLVED`  
**Quyết định giải quyết:** `CF-DEC-036`  
**Ngày giải quyết:** 24/11/2026

#### Kết quả giải quyết

1.  **Cấu trúc Prompt:** RESOLVED bằng CF-DEC-036. Dùng Prompt Envelope logic A–E trên Structured Context Package; không xem thứ tự bố trí là thứ tự ưu tiên mới.
2.  **Tích hợp A-09:** RESOLVED bằng CF-DEC-036. Intent Context và Evidence Sufficiency được chuyển vào Prompt để Gemini giới hạn phạm vi kết luận.
3.  **Project KB và SoT:** RESOLVED bằng CF-DEC-036. SoT xác định quyết định hiện hành; KB chỉ cung cấp căn cứ/lịch sử.
4.  **MANDATORY và SoT:** RESOLVED bằng CF-DEC-036. Cho phép trả lời thông tin/đối chiếu kèm cảnh báo; dừng tác vụ triển khai không thể đáp ứng đồng thời.
5.  **OVERRIDABLE và SoT:** RESOLVED bằng CF-DEC-036. Dùng SoT làm căn cứ hiện hành, cảnh báo Rule không nhất quán; không tự sửa nguồn.
6.  **Nhiều bản ghi SoT cùng có hiệu lực:** RESOLVED bằng CF-DEC-036. Backend kiểm tra bất nhất cấu trúc; Gemini nhận diện mâu thuẫn ngữ nghĩa trong các bản ghi đã truy xuất; không chọn theo thời gian và không gọi thêm LLM.
7.  **Tách chỉ dẫn/dữ liệu và mở rộng Provider:** RESOLVED bằng CF-DEC-036. Dùng nhãn/khung cấu trúc tường minh và Provider Adapter; nội dung KB, Conversation History và Explicit Reference chỉ là dữ liệu tham khảo.
8.  **Nội dung chuyển A-11:** Ngân sách Token, cắt giảm/cô đọng, cảnh báo vượt ngưỡng, schema vật lý và serialization cụ thể được chuyển sang A-11/thiết kế kỹ thuật.

---

## 13. Nhóm CF-OPEN-006 — Model, API/SDK và Credential Routing

Các quyết định CF-DEC-037/038/039 dưới đây giữ nguyên nội dung tại thời điểm xác nhận. Xem ghi chú cuối từng quyết định để áp dụng các thay đổi được xác nhận sau đó trong V4.1.1.

### CF-DEC-037 — Model sinh văn bản mặc định và cấu hình model theo tác vụ

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-006A`  
**Phương án:** B — Dùng Gemini 3.8 Flash làm model sinh văn bản mặc định; cấu hình ánh xạ model độc lập theo nhóm tác vụ.  
**Ngày xác nhận:** 24/11/2026

#### Nội dung quyết định

1. **Model sinh văn bản mặc định trong V6:** Các tác vụ sinh văn bản sau sử dụng `gemini-3.8-flash` làm cấu hình mặc định:
   - Chat Main.
   - Chat Sub-Branch.
   - Cô đọng Main Stage.
   - Cô đọng Conversation.
   - Cô đọng ngữ cảnh khi cần.
2. **Embedding Project KB:** Tiếp tục sử dụng `gemini-embedding-2` với vector đầu ra 1.536 chiều theo CF-DEC-019. Embedding không bị thay bằng model sinh văn bản mặc định.
3. **Task-based Model Config:** Backend quản lý ánh xạ model độc lập theo từng nhóm tác vụ. Administrator có thể điều chỉnh model được gán cho từng nhóm tác vụ theo cấu hình nền tảng, bao gồm chuyển tác vụ nền sang model khác khi cần phân tán tải hoặc tận dụng quota riêng theo model nếu Google thực sự cấp giới hạn riêng cho model đó, hoặc nâng cấp khi chuyển sang Paid Tier. Không mặc định rằng đổi model hay đổi API Key sẽ tạo quota độc lập; phải kiểm tra giới hạn thực tế theo Google Project, model và metric tại thời điểm cấu hình. Việc thay đổi model theo tác vụ không được làm thay đổi kiến trúc Provider/Provider Adapter.
4. **Tách model mapping khỏi credential routing:** Quyết định này chỉ xác nhận model mặc định và khả năng cấu hình model theo tác vụ. Quyền sở hữu, lựa chọn và phân bổ API Key cho từng tác vụ vẫn tuân theo CF-DEC-004 ở mức hai nhóm khóa đã xác nhận; cách routing cụ thể tiếp tục mở tại CF-OPEN-006C.
5. **Không fallback model âm thầm:** Khi model được cấu hình trả lỗi hoặc chạm giới hạn, hệ thống không tự chuyển sang model yếu hơn nếu chưa có fallback mapping được Administrator cấu hình rõ ràng cho tác vụ đó. Nếu fallback được cấu hình, phải ghi nhận model thực tế đã xử lý yêu cầu trong metadata của lần thực thi.
6. **Xử lý HTTP 429:** Backend ưu tiên kiểm soát tốc độ và số request đồng thời. Với giới hạn tốc độ có thể thử lại (ví dụ RPM/TPM), áp dụng retry có giới hạn và backoff theo thông tin retry/quota do Provider cung cấp. Với quota cứng đã hết, giới hạn theo ngày hoặc spend/billing cap, không lặp retry vô ích; trả trạng thái lỗi phù hợp để người dùng/quản trị viên xử lý. Không coi mọi HTTP 429 là lỗi tạm thời có thể giải quyết bằng retry.
7. **Minh bạch dữ liệu Free Tier:** Khi cấu hình hoặc kích hoạt credential/project sử dụng Gemini API Free Tier, giao diện phải thông báo rõ rằng theo điều khoản hiện hành của Google, nội dung gửi lên và phản hồi được tạo có thể được sử dụng để cải thiện/phát triển sản phẩm; người đánh giá của Google có thể đọc, chú giải và xử lý dữ liệu. Người dùng không được gửi dữ liệu nhạy cảm, bí mật hoặc thông tin cá nhân qua Unpaid Services. Paid Services yêu cầu Cloud Project có billing account đang hoạt động và có chính sách xử lý dữ liệu khác theo điều khoản Google. Việc hiển thị thông báo không được diễn giải thành bảo đảm rằng dữ liệu Free Tier được bảo mật như Paid Tier.
8. **Không coi Free Tier là cam kết vận hành dài hạn:** Hạn mức, model được phép dùng, rate limit và điều kiện Free Tier phụ thuộc chính sách/khả năng cung cấp hiện hành của Google; không cố định các quota này thành bảo đảm lâu dài trong hệ thống.
9. **Các phần chưa được quyết định:** API Interface/SDK mục tiêu chuyển sang CF-OPEN-006B. Phân bổ khóa nền tảng/khóa người dùng, routing theo tác vụ, cách xác định trạng thái Free/Paid của credential/project và xử lý credential hết hạn/chạm quota chuyển sang CF-OPEN-006C.

#### Hệ quả kiến trúc

| Thành phần                          | Quy tắc                                                                                                                                                                 |
| ----------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Task Model Registry / Configuration | Lưu ánh xạ model theo nhóm tác vụ; không dùng một hằng số model chung cho toàn bộ AI Service.                                                                           |
| Provider Adapter                    | Nhận model ID từ cấu hình tác vụ; không hard-code model ID trong từng nghiệp vụ.                                                                                        |
| Chat Generation                     | Mặc định `gemini-3.8-flash` cho Main và Sub-Branch.                                                                                                                     |
| Condensation                        | Mặc định `gemini-3.8-flash` cho cô đọng Main Stage, Conversation và ngữ cảnh.                                                                                           |
| Project KB Embedding                | Giữ `gemini-embedding-2`, 1.536 chiều theo CF-DEC-019; không dùng Task Model Registry sinh văn bản để thay model embedding.                                             |
| Rate/Concurrency Control            | Điều phối theo quota/metric và phản hồi lỗi Provider; retry có giới hạn khi lỗi có thể thử lại.                                                                         |
| Fallback Resolver                   | Chỉ dùng fallback khi có mapping được cấu hình rõ; ghi model thực tế vào metadata.                                                                                      |
| Credential Routing                  | Chưa chốt tại CF-DEC-037; tiếp tục CF-OPEN-006C và bảo toàn CF-DEC-004.                                                                                                 |
| Free Tier Disclosure                | Hiển thị thông báo chính sách dữ liệu tại luồng cấu hình/kích hoạt credential thuộc Free Tier. Cơ chế xác định tier và xác nhận thông báo được làm rõ tại CF-OPEN-006C. |

#### Kiểm tra tính nhất quán

- **CF-DEC-004:** Nhất quán. Gemini vẫn là Provider V6; Provider Adapter tiếp tục cho phép mở rộng. Quyết định này không thay đổi hai nhóm chủ thể quản lý khóa đã xác nhận và không chốt routing cụ thể.
- **CF-DEC-016:** Nhất quán ở nguyên tắc phục hồi có kiểm soát; CF-DEC-016 tiếp tục điều chỉnh luồng hủy/xử lý từng Main Stage trong xóa Conversation, không bị mở rộng hoặc thay thế bởi quyết định model.
- **CF-DEC-019:** Nhất quán. `gemini-embedding-2` và 1.536 chiều được giữ nguyên; model sinh văn bản không thay thế model Embedding.
- **CF-DEC-021:** Nhất quán. Embedding Worker vẫn dùng Transactional Outbox, idempotency và retry đã chốt; quyết định 429 tại đây bổ sung nguyên tắc cho các tác vụ gọi Gemini, không thay đổi cơ chế Outbox.
- **CF-DEC-036:** Nhất quán. Prompt logic A–E và xử lý xung đột không đổi; model được chọn chỉ là cấu hình thực thi Provider.

#### Đồng bộ tài liệu chuẩn

**BranOS-00-0 / CF-SRS-V6:** `REQUIRED — PENDING`. Cần cập nhật ADM-02/ADM-03 và luồng Provider AI để thể hiện model mặc định, cấu hình model theo nhóm tác vụ, nguyên tắc không fallback âm thầm và cảnh báo dữ liệu Free Tier. Thực hiện đồng bộ cùng CF-OPEN-006B/006C để tránh phát hành nhiều bản SRS liên tiếp. Việc routing API Key vẫn phải được ghi là chưa chốt cho đến khi CF-OPEN-006C được xác nhận.

#### Nguồn tham chiếu nhà cung cấp

- Gemini API Pricing (model ID, Free/Paid Tier và trạng thái sử dụng dữ liệu): https://ai.google.dev/gemini-api/docs/pricing
- Gemini API Additional Terms of Service, mục Unpaid Services/Paid Services và How Google Uses Your Data: https://ai.google.dev/gemini-api/terms
- Gemini API rate limit và hướng dẫn xử lý 429: https://ai.google.dev/gemini-api/docs/rate-limits

#### Ranh giới quyết định

CF-DEC-037 chỉ chốt model sinh văn bản mặc định, cấu hình model theo nhóm tác vụ, nguyên tắc fallback/429 và yêu cầu minh bạch Free Tier. Không chốt API Interface/SDK, key routing, số quota cụ thể, context window/token budget, Prompt Caching hoặc schema cấu hình vật lý. Các nội dung này tiếp tục thuộc CF-OPEN-006B/006C và A-11.

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

Phần quyết định phía trên được khôi phục nguyên văn từ V4.0.3. API/SDK của CF-OPEN-006B và phân bổ Credential của CF-OPEN-006C đã được xác nhận tại CF-DEC-038/039. [V4.0.3](https://chatgpt.com/library?file_id=libfile_b0e06852cf308191a37826aba0e22e4c&account_id=personal)

Áp dụng trong V4.1.1, `gemini-3.8-flash` tiếp tục là mặc định cho các tác vụ sinh văn bản thuộc phạm vi V6. Mô tả lịch sử về cô đọng ngữ cảnh khi cần được cập nhật bằng CF-DEC-048, theo đó Context Condensation là `DEFERRED — Post-V6`. Các tác vụ Sub-Branch/Chapter áp dụng CF-DEC-047. Đồng bộ SRS theo Mục 2.2 ở trạng thái `ALIGNED (Rev 1.2)`.

---

### CF-DEC-038 — Gemini API Interface, SDK và ranh giới Provider Adapter

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-006B`  
**Phương án:** A — Interactions API + Google Gen AI Python SDK (`google-genai`), vận hành Stateless với `store=false`; GenerateContent chỉ là phương án tương thích có kiểm soát nếu PoC xác nhận giới hạn API trên Free Tier.  
**Ngày xác nhận:** 24/11/2026

**Ghi chú phân biệt lựa chọn:** Phương án A trong tiêu đề quyết định là lựa chọn API/SDK của CF-OPEN-006B (Interactions API + `google-genai`). Bộ lựa chọn A–B–A–A dưới đây là bốn quyết định con riêng về Client Management, Conversation History, Token Usage và Context Condensation; không được nhầm với lựa chọn API/SDK. Riêng Conversation History phương án B là native multi-turn history của Interactions API, nhưng lịch sử vẫn do ContextFlow lưu trữ và phát lại ở phía ứng dụng.

#### Bảng xác nhận bốn lựa chọn điều chỉnh

| Nhóm quyết định      | Phương án được xác nhận | Nội dung được xác nhận                                                                                                                                                                                                                                                                                                                          |
| -------------------- | ----------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Client Management    | **A**                   | Dùng Client Factory tạo Client theo từng request/credential context; không triển khai Client Pool dài hạn mặc định trong MVP. Chỉ xem xét Pool khi benchmark chứng minh cần thiết; nếu triển khai, phân vùng theo `credential_id + credential_version`, giới hạn dung lượng/TTL và evict chủ động khi credential thay đổi, bị xóa hoặc thu hồi. |
| Conversation History | **B**                   | Dùng native multi-turn history của Interactions API. Với `store=false`, ContextFlow lưu và phát lại chính xác, đúng thứ tự Provider steps trong từng continuity chain; không dùng `previous_interaction_id` hoặc dựa vào server-side Interaction history. Việc chọn lịch sử Main tổ tiên vẫn tuân CF-DEC-031.                                   |
| Token Usage          | **A**                   | Thu thập usage metadata thực tế mà Provider cung cấp; PoC phải kiểm tra streaming, non-streaming, continuation nhiều hop và trường hợp stream lỗi/Client disconnect. Ghi nhận trạng thái available/partial/unavailable khi thiếu dữ liệu; không suy đoán hoặc tự tạo số token thực tế.                                                          |
| Context Condensation | **A**                   | Không mặc định kích hoạt Context Condensation. Chỉ được sử dụng nếu CF-OPEN-030C xác nhận rõ phạm vi, điều kiện và hành vi; không tự động cô đọng chỉ vì vượt Token Budget hoặc thiếu ngữ cảnh.                                                                                                                                                 |

Bảng này ghi nhận lựa chọn của người dùng cho CF-DEC-038; không chốt credential routing, không thay đổi CF-OPEN-006C và không chuyển PoC Gate sang PASS.

#### Nội dung quyết định

1. **API Interface và SDK mục tiêu:** V6 chọn Gemini Interactions API làm giao diện chính cho các tác vụ sinh văn bản và sử dụng Google Gen AI Python SDK chính thức (`google-genai`) trong tích hợp Python. SDK version và API version cụ thể chỉ được pin sau khi hoàn thành PoC Gate tại mục 6. Việc chọn Interactions API không thay đổi model mapping đã xác nhận tại CF-DEC-037.

2. **Stateless native multi-turn history — ContextFlow sở hữu vòng đời lịch sử:** Mỗi lần gọi AI tương ứng với một Turn hoặc tác vụ AI độc lập tạo một Interaction riêng với `store=false`; không sử dụng `previous_interaction_id` và không dựa vào lịch sử Interaction được lưu phía Google. Theo lựa chọn B, Provider Adapter sử dụng định dạng multi-turn native của Interactions API: request tiếp theo phải gửi lại toàn bộ chuỗi step trước đó thuộc cùng một continuity chain, theo đúng thứ tự và bảo toàn chính xác các step do model tạo ra (bao gồm `thought`, `function_call` và các step liên quan nếu xuất hiện/được bật). Không được chỉ lưu `output_text` rồi dựng lại lịch sử native từ văn bản đã hiển thị.

   ContextFlow phải lưu trữ và quản lý chuỗi step này ở phía ứng dụng để có thể phát lại; `store=false` chỉ có nghĩa không dựa vào lưu trữ/continuation history phía Google, không có nghĩa ContextFlow không lưu dữ liệu cần thiết cho hoạt động của chính nó. Provider-native step history là dữ liệu kỹ thuật phục vụ continuity/serialization, không phải nguồn tri thức độc lập, không phải Project KB/SoT, không được lập chỉ mục RAG và không được hiển thị như nội dung hội thoại thông thường. Conversation Turns vẫn là bản ghi chuẩn về nội dung người dùng nhìn thấy; Provider steps là bản ghi kỹ thuật gắn với Turn/continuity chain.

   **Ranh giới với CF-DEC-031:** Provider continuity chain chỉ đại diện cho tuyến hội thoại hoạt động hiện tại (Main hoặc Sub-Branch) trong phạm vi chain/epoch được xác định. Khi bắt đầu Main/Sub-Branch mới, khởi tạo chain mới; ngữ cảnh kế thừa từ Main cha và các Turn liên quan ở Main trước vẫn được lựa chọn theo CF-DEC-031, không tự động nhập toàn bộ lịch sử Main cha hoặc Sub-Branch khác chưa gộp vào native chain. Trong một chain đang hoạt động, không được bỏ tùy tiện step ở giữa chuỗi. Ranh giới chain, điểm khởi tạo/rebase và cách giữ giới hạn Token phải được cụ thể hóa tại A-11 (đặc biệt 030B/030C/030E); không tự động cô đọng hoặc cắt lịch sử khi chưa có quyết định tương ứng.

   Mỗi request mới vẫn phải nhận các nguồn ngữ cảnh hiện hành khác (Project KB, SoT, Project/Personal Intelligence, Explicit Reference và chỉ dẫn) theo Structured Context Package/Prompt A–E; việc dùng native multi-turn history không thay thế truy xuất hoặc thẩm quyền của các nguồn này. Các Turn đã được biểu diễn trong native step chain không được lặp lại lần thứ hai dưới dạng văn bản trong cùng request; các Turn liên quan từ Main tổ tiên được CF-DEC-031 lựa chọn vẫn có thể được đưa vào phần lịch sử bổ sung thuộc cùng khối logic `CONVERSATION_HISTORY`, với khử trùng lặp và metadata nguồn gốc được bảo toàn.

3. **Ánh xạ `system_instruction` phải tuân CF-DEC-036:** PoC phải xác minh khả năng truyền `system_instruction` cùng request Stateless/Streaming. Tuy nhiên, không được đưa nguyên văn toàn bộ Prompt A–E vào một `system_instruction` duy nhất. Bất biến tại CF-DEC-036 tiếp tục có hiệu lực: không đưa khối B — CURRENT USER REQUEST và khối D — KNOWLEDGE & EVIDENCE DATA vào `system_instruction` như chỉ dẫn nền tảng ổn định. Việc phân rã A/C/E và ánh xạ từng thành phần sang trường API cụ thể tiếp tục thuộc CF-OPEN-030E; không được suy diễn từ việc API có trường `system_instruction` rằng mọi thành phần C/E đều phải được đặt vào trường đó.

4. **Phạm vi tác vụ và chế độ thực thi:**
   - Chat Main và Chat Sub-Branch sử dụng Interactions API với `stream=true`. Provider Adapter chuyển sự kiện của Google sang internal event model trước khi Core Backend xử lý/phát SSE.
   - Cô đọng Main Stage và Conversation theo các luồng vòng đời đã xác nhận tại CF-DEC-010/011 sử dụng Interactions API; cho phép `stream=false` khi tác vụ cần nhận đầu ra hoàn chỉnh hoặc structured output. **Context Condensation để giảm Token/thu gọn ngữ cảnh không được mặc định kích hoạt**; chỉ sử dụng nếu CF-OPEN-030C xác nhận rõ điều kiện và hành vi. Việc chọn `response_format`/schema và validation thuộc thiết kế kỹ thuật A-11, phải được kiểm chứng bằng PoC phù hợp.
   - Các tác vụ sinh văn bản tiếp tục dùng model theo task mapping tại CF-DEC-037; mặc định là `gemini-3.8-flash`.
   - Project KB Embedding tiếp tục dùng Embeddings API riêng với `gemini-embedding-2`, vector 1.536 chiều theo CF-DEC-019. CF-DEC-038 không chuyển Embedding sang Interactions API và không thay đổi trách nhiệm của PostgreSQL Transactional Outbox/Spring Boot Background Worker tại CF-DEC-021.

5. **Internal Event Model và ranh giới SSE:** Provider Adapter phải chuẩn hóa sự kiện, trạng thái hoàn tất, lỗi và metadata sử dụng của Provider thành internal event model của ContextFlow. Không để event schema riêng của Google trở thành hợp đồng trực tiếp với Frontend. Hợp đồng REST/SSE công khai, tên sự kiện, payload, mã lỗi và quy tắc retry thuộc CF-OPEN-005; CF-DEC-038 không chốt schema SSE công khai.

6. **PoC Gate trước khi pin SDK/API version và triển khai chính thức:** Phải thực hiện PoC qua Gemini Developer API bằng credential thuộc Free Tier của Google AI Studio, sử dụng dữ liệu tổng hợp/không nhạy cảm. Tối thiểu phải kiểm chứng tổ hợp `gemini-3.8-flash` + Interactions API + `store=false` + `stream=true` + `system_instruction`; đồng thời kiểm tra request non-streaming và structured output cho tác vụ cô đọng nếu sử dụng. PoC phải xác minh:
   - Request được chấp nhận trên Free Tier với API version dự kiến.
   - Stream nhận được chuỗi sự kiện, nội dung tăng dần, trạng thái hoàn tất và lỗi giữa stream theo cách Provider Adapter có thể chuẩn hóa.
   - `store=false` hoạt động cùng streaming và không yêu cầu `previous_interaction_id` cho các request độc lập.
   - **Native multi-turn Stateless history:** gửi Turn đầu, nhận đầy đủ các model steps, sau đó gửi request tiếp theo bằng cách phát lại nguyên vẹn chuỗi step trước đó cộng `user_input` mới; xác minh model tiếp tục đúng ngữ cảnh mà không dùng `previous_interaction_id` hoặc server-side Interaction history.
   - **Bảo toàn step qua streaming:** kiểm chứng Provider Adapter có thể tái tạo/lưu đầy đủ từng step từ `step.start`, `step.delta`, `step.stop` và các sự kiện liên quan; không chỉ ghép text delta thành `output_text`. Kiểm tra `thought`/signature và `function_call`/`function_result` nếu các loại step này xuất hiện hoặc được bật trong cấu hình PoC. Step chưa hoàn tất do lỗi/hủy không được nhập vào continuity chain như một Interaction đã hoàn thành.
   - **Ranh giới continuity chain:** kiểm tra khởi tạo chain mới cho Main/Sub-Branch; seed ngữ cảnh kế thừa theo CF-DEC-031; không kéo toàn bộ Main cha, Sub-Branch chưa gộp khác hoặc Macro-Fork song song vào chain mới. PoC xác minh cơ chế ở mức nguyên mẫu; ranh giới/rebase chính thức tiếp tục được đặc tả ở A-11.
   - `system_instruction` hoạt động trong cùng request nhưng vẫn tuân bất biến B/D của CF-DEC-036.
   - **Token Usage:** kiểm tra `interaction.completed` có chứa `interaction.usage` trong streaming và response object có usage trong non-streaming hay không; ghi nhận đúng tên trường Provider thực tế (ví dụ `total_input_tokens`, `total_output_tokens`, `total_tokens`, cùng `total_thought_tokens`/`total_cached_tokens` nếu có); xác minh hành vi khi continuation nhiều hop, lỗi giữa stream hoặc Client disconnect. Không giả định mọi response đều có đủ usage; khi thiếu phải đánh dấu unavailable/partial thay vì tự suy đoán.
   - Cách lấy model thực tế, usage metadata và thông tin lỗi/quota mà Provider thực sự cung cấp.
   - Hành vi timeout, client disconnect, đóng stream và kết quả đến muộn; không mặc định rằng đóng kết nối phía Client sẽ dừng tính toán/billing phía Google.
   - Nếu tác vụ cô đọng Main Stage/Conversation dùng structured output, schema thực tế phải được kiểm chứng; Context Condensation chỉ được đưa vào PoC khi CF-OPEN-030C xác nhận phạm vi sử dụng; không suy diễn rằng mọi JSON Schema đều được Provider hỗ trợ đầy đủ.

   Kết quả PoC phải ghi nhận tối thiểu model ID, API version, SDK version chính xác, loại tier/Google Project dùng thử, thời điểm kiểm thử, cấu hình request, kết quả từng trường hợp và lỗi thực tế; kèm mẫu request/step sequence đã khử bí mật, kết quả replay multi-turn, khả năng tái tạo step từ stream và bảng usage thực tế/thiếu dữ liệu. **PoC Gate hiện ở trạng thái PENDING cho đến khi có bằng chứng kiểm thử; việc ghi nhận CF-DEC-038 không được hiểu là PoC đã hoàn tất.**

7. **Phương án tương thích GenerateContent có kiểm soát:** Nếu PoC xác nhận Interactions API có giới hạn tính năng/khả năng tương thích mang tính chặn trên Free Tier đối với tổ hợp cần thiết của ContextFlow, Provider Adapter được phép sử dụng GenerateContent API trong cùng `google-genai` SDK. Phương án này phải:
   - Được chọn rõ ràng bằng cấu hình API mode của Provider Adapter sau khi đánh giá PoC; không tự động chuyển API theo từng request mà không có cấu hình.
   - Giữ nguyên internal event model và hợp đồng nội bộ để không buộc Core Backend/Frontend thay đổi khi đổi API Interface.
   - Ghi nhận API Interface thực tế (Interactions hoặc GenerateContent), API version, model và SDK version trong metadata vận hành phù hợp.
   - Được xem là phương án tương thích có kiểm soát, không phải lựa chọn chính thay thế Interactions API. Theo tài liệu Google tại thời điểm quyết định, Interactions API là giao diện mặc định cho dự án mới từ tháng 6/2026 và GenerateContent được xếp vào nhóm Legacy; trạng thái hỗ trợ phải được rà soát lại khi triển khai.
   - **Không tái sử dụng trực tiếp Interactions step history như GenerateContent history:** khi chuyển API mode, Provider Adapter phải khởi tạo continuity chain mới và dựng ngữ cảnh từ Conversation Turns/Context Package chuẩn của ContextFlow theo thiết kế A-11; không tự chuyển đổi hoặc loại bỏ thought signatures/step payload theo cách chưa được kiểm chứng. Việc chuyển API mode không được làm mất Conversation History chuẩn.

   **Không sử dụng GenerateContent fallback để né quota/rate limit:** HTTP 429, giới hạn RPM/TPM/RPD, spend cap/billing cap, lỗi 503 tạm thời hoặc timeout không tự động kích hoạt đổi API Interface. Các lỗi quota tiếp tục được phân loại và xử lý theo CF-DEC-037; đổi endpoint không được coi là cách tạo quota mới hoặc bảo đảm request sẽ thành công.

8. **Cách ly credential và Client Management tại Provider Adapter:** Provider Adapter không được dùng một global Client cố định bằng một API Key duy nhất để phục vụ nhiều User/credential khác nhau. Adapter phải nhận credential context đã được phân giải ở tầng có thẩm quyền cho từng request. **Mặc định V6 dùng Client Factory tạo Client theo request/credential context**, không triển khai Client Pool dài hạn trong MVP. Nếu benchmark sau này chứng minh overhead đáng kể và cần Pool, Pool phải phân vùng theo `credential_id + credential_version`; không dùng plaintext API Key làm map key. Nếu không có định danh credential ổn định, có thể dùng HMAC-SHA256 với secret nội bộ để tạo fingerprint. Pool khi được chấp thuận phải có giới hạn dung lượng (ví dụ LRU), TTL ngắn, cơ chế evict chủ động ngay khi credential bị thay/xóa/thu hồi và không chia sẻ trạng thái xác thực giữa credential. TTL không thay thế invalidation chủ động. Không ghi giá trị API Key hoặc fingerprint có thể đảo ngược vào log, Prompt Audit hoặc metadata. CF-DEC-038 chỉ chốt cách ly và vòng đời Client; việc lựa chọn khóa nền tảng hay khóa User cho từng tác vụ, fallback credential và quyền sử dụng vẫn thuộc CF-OPEN-006C theo CF-DEC-004.

9. **Hủy stream/request và bảo toàn vòng đời Project:**
   - Khi Client ngắt kết nối hoặc request bị hủy, FastAPI phải hủy tác vụ xử lý cục bộ, ngừng phát internal event và đóng stream/transport upstream theo khả năng SDK/HTTP client đã được kiểm chứng.
   - Khi Project chuyển `DELETING` theo CF-DEC-017, Core Backend phải vô hiệu hóa AI request liên quan và phát tín hiệu hủy đến thành phần đang thực thi; FastAPI ngừng xử lý/phát kết quả. Core Backend phải kiểm tra trạng thái Project và hiệu lực request trước khi lưu bất kỳ kết quả nào; kết quả đến muộn không được tạo Turn, Knowledge Item, Embedding job hoặc dữ liệu khác cho Project đã bị vô hiệu hóa.
   - **Không cam kết hủy tính toán phía Google trong mọi trường hợp:** tài liệu Interactions API quy định endpoint Cancel Interaction chỉ áp dụng cho Interaction chạy ở chế độ background và còn đang thực thi. Với request streaming foreground được chọn làm luồng Chat, việc hủy coroutine/đóng kết nối chỉ bảo đảm dừng xử lý và phát kết quả ở phía ContextFlow; không được tuyên bố rằng Google chắc chắn đã dừng suy luận hoặc ngừng tính phí. Nếu sau này chọn background interaction để dùng Provider-side cancellation, phải có PoC và quyết định kỹ thuật riêng xác nhận tương thích với `store=false` cùng các yêu cầu hiện hành.

10. **Minh bạch dữ liệu Free Tier:** `store=false` chỉ điều khiển việc lưu Interaction để truy xuất/tiếp tục ở phía API; không miễn trừ request khỏi chính sách dữ liệu Free Tier/Unpaid Services của Google. Việc sử dụng Free Tier tiếp tục tuân CF-DEC-037: không gửi thông tin cá nhân, dữ liệu nhạy cảm, bí mật hoặc dữ liệu dự án cần bảo mật; phải thông báo chính sách dữ liệu phù hợp khi cấu hình/kích hoạt credential. Không được diễn giải Stateless hoặc `store=false` thành cam kết rằng Google không xử lý, không lưu theo điều khoản áp dụng hoặc không sử dụng dữ liệu theo chính sách Unpaid Services.

11. **Không khóa vị trí triển khai Context Compiler:** CF-DEC-038 không quyết định Context Compiler/Prompt Builder đặt trong Java Spring Boot hay Python FastAPI. Quyết định này chỉ xác định ranh giới giao tiếp của Provider Adapter với Gemini API và yêu cầu Adapter nhận payload/Prompt Envelope đã được chuẩn bị theo hợp đồng nội bộ. Vị trí triển khai, cách phân chia module và serialization cụ thể tiếp tục thuộc A-11/CF-OPEN-030.

12. **Lưu trữ và vòng đời Provider Continuity Steps:** Các step cần để replay native multi-turn history phải được ContextFlow lưu ở phía ứng dụng, gắn với Turn, Main/Sub-Branch và continuity chain/epoch tương ứng. Lưu nguyên cấu trúc step mà Provider trả về; không chỉ lưu text đã render. Step payload là dữ liệu kỹ thuật cần thiết cho continuity, không được lập chỉ mục Project KB, không truy xuất như tri thức độc lập và không hiển thị trực tiếp cho người dùng. Quyền truy cập, mã hóa/che dữ liệu phù hợp, thời hạn lưu, xóa theo Turn/Conversation/Project và xử lý dữ liệu step khi Retroactive Branching phải được cụ thể hóa ở A-11/thiết kế dữ liệu, bảo toàn CF-DEC-015/017/035. Chỉ Interaction đã hoàn tất và được commit hợp lệ mới được nối vào continuity chain; stream bị lỗi/hủy hoặc step chưa hoàn tất phải được đánh dấu riêng, không được replay như một Interaction hoàn chỉnh. Việc lưu Provider steps không thay thế Conversation Turn chuẩn và không tạo thêm nguồn SoT/KB.

#### Hệ quả kiến trúc

| Thành phần                           | Trách nhiệm/ràng buộc                                                                                                                                                                                                      |
| ------------------------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Gemini API Interface                 | Interactions API là lựa chọn chính; GenerateContent chỉ là compatibility mode có cấu hình nếu PoC chứng minh giới hạn chặn trên Free Tier.                                                                                 |
| Python SDK                           | Dùng Google Gen AI Python SDK (`google-genai`); pin version sau PoC Gate.                                                                                                                                                  |
| Interaction Lifecycle                | Một request AI độc lập; `store=false`; không dùng `previous_interaction_id`; ContextFlow lưu/phát lại native multi-turn steps trong continuity chain có phạm vi; không dựa vào server-side history của Google.             |
| Chat Provider Stream                 | `stream=true`; chuyển event Google sang internal event model; không phơi bày schema Provider trực tiếp cho Frontend.                                                                                                       |
| Main Stage/Conversation Condensation | Dùng Interactions API; cho phép `stream=false` khi cần structured output/đầu ra hoàn chỉnh.                                                                                                                                |
| Context Condensation                 | Không mặc định kích hoạt; chỉ áp dụng nếu CF-OPEN-030C xác nhận điều kiện và hành vi.                                                                                                                                      |
| Project KB Embedding                 | Embeddings API với `gemini-embedding-2`, 1.536 chiều; Spring Boot Background Worker giữ vai trò theo CF-DEC-021.                                                                                                           |
| Provider Client Management           | Client Factory theo request là mặc định; không dùng global Client cố định một key cho nhiều User. Pool LRU/TTL chỉ là tối ưu có điều kiện, phân vùng theo credential ID/version và evict chủ động khi credential thay đổi. |
| Provider Continuity History          | ContextFlow lưu và phát lại đầy đủ Provider steps trong từng continuity chain; không phải KB/SoT và không được lập chỉ mục.                                                                                                |
| Cancellation                         | Hủy task/stream ở cấp ContextFlow; kiểm tra trạng thái Project và loại bỏ kết quả muộn; không bảo đảm Provider-side cancellation cho foreground stream.                                                                    |
| Provider Metadata                    | Ghi nhận model/API Interface/API version/SDK version, usage/error metadata và trạng thái usage available/partial/unavailable nếu Provider cung cấp; không ghi raw API Key.                                                 |
| Context Compiler                     | Vị trí triển khai không được quyết định tại CF-DEC-038; tiếp tục A-11.                                                                                                                                                     |

#### Kiểm tra tính nhất quán

- **CF-DEC-004:** Nhất quán. Gemini vẫn là Provider V6; quyền sở hữu hai nhóm khóa Admin/User không đổi. CF-DEC-038 chỉ yêu cầu Adapter cách ly Client theo credential identity, không chốt credential routing.
- **CF-DEC-014:** Nhất quán. Không dùng Genesis Block hoặc Interaction history server-side làm bộ nhớ. ContextFlow vẫn sở hữu dữ liệu hội thoại và ngữ cảnh; native Provider steps được lưu/phát lại ở phía ContextFlow chỉ là biểu diễn kỹ thuật để tiếp tục chuỗi tương tác Stateless, không phải bộ nhớ do Google quản lý hoặc nguồn tri thức mới.
- **CF-DEC-017:** Nhất quán. Project `DELETING` phải chặn tác vụ AI và mọi kết quả đến muộn; việc hủy ở Provider không được xem là thay thế kiểm tra trạng thái tại Core Backend.
- **CF-DEC-019:** Nhất quán. Embedding tiếp tục dùng `gemini-embedding-2`, 1.536 chiều và Embeddings API riêng.
- **CF-DEC-021:** Nhất quán. Spring Boot Background Worker tiếp tục điều phối vòng đời Embedding qua Transactional Outbox; CF-DEC-038 không chuyển trách nhiệm này sang FastAPI.
- **CF-DEC-029/031:** Nhất quán có điều kiện kỹ thuật được ghi rõ. ContextFlow tiếp tục quản lý Context Package và chính sách chọn lịch sử. Native step history chỉ replay đầy đủ trong continuity chain của Main/Sub-Branch đang hoạt động; lịch sử liên quan từ Main tổ tiên, Turn neo/cửa sổ cha, Project KB, SoT và Explicit Reference vẫn phải tuân lựa chọn/phạm vi CF-DEC-031 và được tổ chức trong Prompt theo A-11. Không tự động nhập toàn bộ Main cha, Sub-Branch khác chưa gộp hoặc Macro-Fork song song vào chain hiện tại. A-11 phải chốt ranh giới chain/epoch và cách rebase mà không bỏ step giữa chuỗi.
- **CF-DEC-036:** Nhất quán. `system_instruction` không được chứa B — CURRENT USER REQUEST hoặc D — KNOWLEDGE & EVIDENCE DATA; việc ánh xạ A/C/E vẫn thuộc 030E.
- **CF-DEC-037:** Nhất quán. Model sinh văn bản mặc định và task-based mapping không đổi; API fallback không phải model fallback và không được dùng để né quota/429; chính sách dữ liệu Free Tier vẫn áp dụng khi `store=false`. Khi đổi API mode, không tái sử dụng trực tiếp step schema của Interactions nếu chưa được kiểm chứng; phải khởi tạo continuity chain mới từ Conversation data chuẩn.
- **CF-OPEN-005:** Không bị thay thế. Internal event model thuộc Provider Adapter; hợp đồng SSE công khai của ContextFlow vẫn phải chốt riêng tại CF-OPEN-005.
- **CF-OPEN-006C:** Không bị chốt thay. Lựa chọn khóa theo tác vụ, tier, quota và fallback credential tiếp tục OPEN.
- **CF-OPEN-030:** Không bị chốt thay. Context Compiler location, Prompt Envelope schema, serialization A–E, Provider Adapter internals và Prompt Audit tiếp tục thuộc A-11.

#### PoC Gate và trạng thái triển khai

| Hạng mục                                                               | Trạng thái                                                                                                                   |
| ---------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------- |
| Quyết định API chính và SDK                                            | `CONFIRMED` — Interactions API + `google-genai`                                                                              |
| Stateless `store=false`, không `previous_interaction_id`               | `CONFIRMED` ở mức kiến trúc; cần kiểm chứng PoC tổ hợp thực tế                                                               |
| Native multi-turn history và replay đầy đủ step trong continuity chain | `PENDING — PoC GATE`; phải xác minh lưu/phát lại step chính xác và không dùng server-side history                            |
| Streaming step reconstruction (`step.start`/`step.delta`/`step.stop`)  | `PENDING — PoC GATE`; phải bảo toàn step payload, không chỉ text delta                                                       |
| Token Usage stream/non-stream và continuation                          | `PENDING — PoC GATE`; ghi nhận field thực tế, usage partial/unavailable nếu thiếu                                            |
| Client Factory theo request                                            | `CONFIRMED` ở mức kiến trúc; benchmark/SDK lifecycle tiếp tục A-11                                                           |
| Context Condensation                                                   | `NOT ENABLED BY THIS DECISION`; chỉ được bật nếu CF-OPEN-030C xác nhận                                                       |
| Chat streaming + `system_instruction` trên Free Tier                   | `PENDING — PoC GATE`                                                                                                         |
| Condensation non-streaming/structured output                           | `PENDING — PoC GATE` nếu dùng structured output                                                                              |
| Cancellation khi Client disconnect/Project `DELETING`                  | `PENDING — PoC kỹ thuật` cho việc đóng stream/transport; Provider-side cancellation không được bảo đảm trong foreground mode |
| Pin SDK/API version và triển khai chính thức                           | `BLOCKED` cho đến khi PoC Gate đạt                                                                                           |
| GenerateContent compatibility mode                                     | Chỉ kích hoạt nếu PoC xác nhận giới hạn API chặn; không dùng làm quota fallback                                              |

#### Yêu cầu đồng bộ tài liệu chuẩn

**BranOS-00-0 / CF-SRS-V6:** `REQUIRED — PENDING`. Đồng bộ cùng CF-DEC-037 sau khi CF-OPEN-006C được chốt và PoC Gate có kết quả. Nội dung cần thể hiện: Interactions API/`google-genai` là lựa chọn chính; Stateless `store=false` với native multi-turn step history do ContextFlow lưu/phát lại; Chat streaming và Main Stage/Conversation Condensation non-streaming khi cần; Context Condensation chỉ nếu 030C xác nhận; Client Factory theo request; Token Usage metadata và trạng thái thiếu usage; Embeddings API/Background Worker giữ nguyên; Provider Adapter/internal event model; API compatibility fallback có điều kiện; ranh giới hủy foreground stream; chính sách Free Tier không thay đổi bởi `store=false`. Không ghi nhận PoC là PASS trước khi có kết quả kiểm thử.

#### Nguồn tham chiếu nhà cung cấp

- Gemini API — Interactions API overview / getting started: https://ai.google.dev/gemini-api/docs/get-started
- Gemini Interactions API Reference (các trường `system_instruction`, `stream`, `store`; Cancel Interaction chỉ áp dụng background interaction): https://ai.google.dev/api/interactions-api
- Gemini API Streaming: https://ai.google.dev/gemini-api/docs/streaming
- Google Gen AI Python SDK: https://github.com/googleapis/python-genai
- Gemini API overview (Interactions API là default interface; GenerateContent là legacy): https://ai.google.dev/gemini-api/docs
- Gemini API Additional Terms of Service (Unpaid Services/Paid Services và chính sách dữ liệu): https://ai.google.dev/gemini-api/terms
- Gemini Embeddings: https://ai.google.dev/gemini-api/docs/embeddings

#### Ranh giới quyết định

CF-DEC-038 chốt Interactions API và `google-genai` làm đường tích hợp chính; Stateless `store=false` với native multi-turn step history do ContextFlow lưu/phát lại; Client Factory theo request; Chat streaming; thu thập Token Usage thực tế; Context Condensation chỉ khi CF-OPEN-030C xác nhận; GenerateContent là compatibility mode có kiểm soát; credential isolation và hủy tác vụ ở cấp ContextFlow. Quyết định này không chốt SDK/API version cụ thể trước PoC, không chốt credential routing (CF-OPEN-006C), không chốt hợp đồng SSE công khai (CF-OPEN-005), không chốt schema vật lý/serialization chi tiết, ranh giới chain epoch/rebase hoặc Prompt A–E tại CF-OPEN-030/A-11, và không bảo đảm Google dừng tính toán phía Provider khi foreground stream bị đóng.

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

Phần quyết định phía trên được khôi phục nguyên văn từ V4.0.5, gồm bốn lựa chọn A–B–A–A. [V4.0.5](https://chatgpt.com/library?file_id=libfile_2b36067069848191b48b18dae604455a&account_id=personal)

- **Hợp đồng công khai.** Mọi tham chiếu CF-OPEN-005 tại mục 5, phần _Kiểm tra tính nhất quán_ và phần _Ranh giới quyết định_ được giải quyết bằng CF-DEC-050. Core ↔ FastAPI vẫn dùng internal event model của Provider Adapter.
- **Hủy request ở mục 9.** Ngắt Browser ↔ Core SSE chỉ ảnh hưởng subscriber. Khi User gọi endpoint cancel, Project chuyển `DELETING` hoặc User Credential bị `REMOVED`, Core đóng kênh Core ↔ FastAPI, FastAPI hủy coroutine cục bộ và đóng upstream stream. Chi tiết theo CF-DEC-050 và quy tắc chặn kết quả đến muộn tại CF-DEC-041/045.
- **Credential, Continuity và Embedding.** CF-OPEN-006C đã được giải quyết bằng CF-DEC-039. CF-DEC-040/041 quy định allowlist và epoch cho replay. CF-DEC-042 xác định Core độc quyền truy cập PostgreSQL và gọi Embeddings API qua FastAPI. Vị trí vật lý Context Compiler/Prompt Builder theo mục 11 thuộc A-11.
- **Context Condensation và cổng triển khai.** CF-OPEN-030C đã được giải quyết bằng CF-DEC-048, Context Condensation `DEFERRED — Post-V6`. PoC Gate CF-DEC-038 tiếp tục `PENDING`. Đồng bộ SRS theo Mục 2.2 ở trạng thái `ALIGNED (Rev 1.2)`.

---

### CF-DEC-039 — Strict Credential Ownership and Task-based Credential Routing

**Trạng thái:** `CONFIRMED`  
**Giải quyết:** `CF-OPEN-006C`; hoàn tất nhóm `CF-OPEN-006`  
**Phương án:** A — Strict Credential Ownership  
**Ngày xác nhận:** 24/11/2026

#### 1. Nội dung quyết định

##### 1.1. Phân tách quyền sở hữu Credential

ContextFlow V6 sử dụng hai nhóm Credential độc lập:

- **Platform Credential:** Do Administrator quản lý; phục vụ các tác vụ AI thuộc phạm vi nền tảng đã xác nhận trong V6.
- **User Credential:** Do từng User quản lý; chỉ phục vụ việc sinh phản hồi Chat Main và Chat Sub-Branch của chính User đó.

Không chuyển quyền sở hữu Credential giữa hai nhóm. Administrator không được đọc giá trị bí mật của User Credential. Credential của một User không được sử dụng thay cho User khác.

Trong phạm vi V6:

- Mỗi môi trường triển khai có một Platform Credential đang hoạt động.
- Mỗi tài khoản User có một User Credential đang hoạt động.
- Cho phép thay thế Credential; không triển khai Credential Pool, round-robin hoặc tự động phân phối nhiều khóa.

##### 1.2. Credential Routing theo nhóm tác vụ

| Nhóm tác vụ                                                                                     | Credential                  | Model/API                                          | Ranh giới                                                                                                                  |
| ----------------------------------------------------------------------------------------------- | --------------------------- | -------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------- |
| Chat Main                                                                                       | User Credential             | Model theo CF-DEC-037; mặc định `gemini-3.8-flash` | Chỉ dùng khóa của User sở hữu yêu cầu                                                                                      |
| Chat Sub-Branch                                                                                 | User Credential             | Model theo CF-DEC-037; mặc định `gemini-3.8-flash` | Không dùng Platform Credential                                                                                             |
| Project KB source/chunk Embedding                                                               | Platform Credential         | Embeddings API; `gemini-embedding-2`               | Chỉ áp dụng với Chunk từ nguồn hội thoại thuộc Project KB; không phải upload/document RAG                                  |
| Project KB Query Embedding                                                                      | Platform Credential         | Embeddings API; `gemini-embedding-2`               | Cùng model, chiều vector và không gian tương thích với source/chunk Embedding                                              |
| Main Stage Condensation                                                                         | Platform Credential         | Model theo CF-DEC-037; mặc định `gemini-3.8-flash` | Tuân quy trình vòng đời Main Stage đã xác nhận                                                                             |
| Conversation Condensation                                                                       | Platform Credential         | Model theo CF-DEC-037; mặc định `gemini-3.8-flash` | Tuân quy trình vòng đời Conversation đã xác nhận                                                                           |
| Context Condensation                                                                            | Platform Credential         | Theo Task Model Registry nếu được phép             | Chỉ được dùng nếu CF-OPEN-030C xác nhận rõ phạm vi, điều kiện và hành vi; quyết định này không tự bật Context Condensation |
| Tác vụ sinh AI khác                                                                             | Platform Credential         | Chỉ khi có Task Mapping                            | Phải thuộc phạm vi V6 và được xác nhận rõ; không suy diễn từ tài liệu V4                                                   |
| Intent Resolution, Full-Text Search, Exact Lookup, RRF, Final Ranking, Context Package Assembly | Không cần Gemini Credential | Backend/PostgreSQL                                 | Không gọi Gemini chỉ để thực hiện tác vụ nội bộ                                                                            |

Project KB Embedding trong quyết định này chỉ áp dụng với dữ liệu hội thoại được đưa vào Project KB theo baseline V6 và CF-DEC-018–021. Không mở rộng sang tải tài liệu, Platform RAG, AST hoặc các tác vụ đã bị loại khỏi phạm vi V6 theo CF-DEC-002. Không đưa Genesis Block trở lại V6 theo CF-DEC-014.

##### 1.3. Tách Model Selection khỏi Credential Selection

Backend duy trì hai cơ chế độc lập:

- **Task Model Registry:** xác định model theo nhóm tác vụ.
- **Credential Resolver:** xác định Credential theo nhóm tác vụ và Owner Scope (`PLATFORM` hoặc `USER`).

Thay đổi model không làm thay đổi Credential được sử dụng. Provider Adapter nhận Credential context đã được phân giải từ tầng có thẩm quyền; Client Factory tạo Client theo từng request/credential context theo CF-DEC-038.

Model fallback chỉ được thực hiện khi Administrator cấu hình rõ theo CF-DEC-037. Fallback phải giữ nguyên Credential Owner Scope và Credential đã được phân giải cho request. Không được dùng model fallback, API compatibility mode hoặc thay đổi API Key để né quota/rate limit/billing cap.

##### 1.4. Không fallback chéo Credential

Không cho phép:

- User Credential thay thế Platform Credential.
- Platform Credential thay thế User Credential.
- Credential của User khác thay thế User Credential hiện tại.
- Tự động chuyển loại Credential khi khóa thiếu, sai, bị thu hồi, hết quota hoặc billing cap.
- Xoay khóa nhằm né giới hạn quota của Google Cloud Project.

Lỗi của một nhóm Credential không trao quyền sử dụng nhóm Credential còn lại.

##### 1.5. Hành vi khi Credential không khả dụng

**User Credential:**

- Chưa cấu hình: chặn Chat Generation và hướng dẫn User cấu hình khóa.
- Sai, bị thu hồi, không đủ quyền hoặc không được Provider chấp nhận: thông báo lỗi cấu hình/xác thực phù hợp; không dùng Platform Credential thay thế.
- Chạm rate limit/quota/billing cap: xử lý theo phân loại lỗi và quy tắc 429 tại CF-DEC-037; không fallback sang Platform Credential.

**Platform Credential:**

- Chưa cấu hình hoặc không hợp lệ: thông báo Administrator; không giả lập thành công hoặc âm thầm bỏ qua các tác vụ phụ thuộc.
- **Query Embedding thất bại:** đánh dấu Vector Search `UNAVAILABLE`; tiếp tục Full-Text Search và Exact Lookup nếu đủ điều kiện; đánh dấu Retrieval `PARTIAL`; áp dụng Evidence Sufficiency theo CF-DEC-027. Chat Generation vẫn có thể tiếp tục bằng User Credential nếu bằng chứng còn lại đủ. Nếu không đủ căn cứ, phản hồi phải thể hiện rõ giới hạn bằng chứng.
- **Source/chunk Embedding thất bại:** tiếp tục Transactional Outbox/Background Worker theo CF-DEC-021 với idempotency và retry; không đánh dấu Index Generation hoàn tất hoặc báo mục KB đã sẵn sàng khi vector chưa được lưu hợp lệ.
- **Condensation thất bại:** ghi nhận AI Job thất bại và không tự áp dụng bản nháp chưa được User xác nhận. Các quy tắc lỗi/hủy khi xóa Conversation tiếp tục tuân CF-DEC-016; lỗi/hủy khi xóa độc lập một Main Stage vẫn thuộc CF-OPEN-032.

Trong chế độ bình thường, Vector Search và Full-Text Search vẫn chạy song song theo CF-DEC-023. Chỉ khi Query Embedding không thể được tạo do Platform Credential/Provider không khả dụng mới đánh dấu Vector Search `UNAVAILABLE` và vận hành Retrieval ở chế độ suy giảm có kiểm soát.

##### 1.6. Quota và Token Usage

- Gemini API rate limits được áp dụng theo Google Cloud Project, không theo từng API Key; giới hạn còn phụ thuộc model và metric tương ứng (ví dụ RPM, TPM, RPD và spend-based limits nếu áp dụng).
- Nhiều API Key cùng thuộc một Google Cloud Project vẫn chia sẻ quota/rate limit cấp Project; thay khóa không tạo quota độc lập.
- ContextFlow không cam kết hiển thị chính xác quota còn lại của Google.
- Token Usage tiếp tục tuân CF-DEC-038: chỉ ghi nhận metadata thực tế Provider cung cấp; không suy đoán hoặc tự tạo số token. Khi thiếu dữ liệu, ghi nhận `AVAILABLE`, `PARTIAL` hoặc `UNAVAILABLE`.
- Metadata vận hành tối thiểu gồm Credential ID, Credential Version, Owner Scope, Task Type, Model, tham chiếu Google Cloud Project không chứa bí mật, request/correlation ID và trạng thái usage. Không ghi raw API Key.

##### 1.7. Free Tier, Paid Tier và chính sách dữ liệu

Phân loại `FREE`, `PAID`, `UNKNOWN` phản ánh trạng thái dịch vụ của **Google Cloud Project gắn với Credential**; đây không phải thuộc tính độc lập của chuỗi API Key.

- Owner Credential chịu trách nhiệm khai báo và xác minh trạng thái Project.
- ContextFlow không mặc định suy ra Tier từ API Key và không coi API Key có thể tự tiết lộ đầy đủ billing status.
- `PAID` chỉ được xác định khi Gemini API được truy cập qua Cloud Project có Cloud Billing Account đang hoạt động theo điều khoản Gemini API hiện hành.
- `UNKNOWN` nhận cảnh báo tương đương `FREE`.
- Khi sử dụng `FREE`/`UNKNOWN`, giao diện phải thông báo chính sách dữ liệu Unpaid Services, yêu cầu Owner xác nhận đã đọc/hiểu và lưu phiên bản thông báo cùng thời điểm xác nhận.
- Platform Credential `FREE`/`UNKNOWN` phải có thông báo ở phạm vi ứng dụng trước khi User gửi dữ liệu. User Credential `FREE`/`UNKNOWN` phải có thông báo trong luồng cấu hình tài khoản.
- Không gửi dữ liệu nhạy cảm, bí mật hoặc thông tin cá nhân qua Unpaid Services.
- `store=false` theo CF-DEC-038 chỉ điều khiển việc lưu Interaction ở phía API; không loại trừ chính sách dữ liệu Free Tier/Unpaid Services của Google.
- Việc hiển thị thông báo không phải là bảo đảm dữ liệu Free Tier được xử lý như Paid Services. ContextFlow V6 không triển khai DLP hoặc cơ chế tự động phân loại dữ liệu nhạy cảm trong quyết định này.

##### 1.8. Quản lý vòng đời và bảo vệ Credential

- Credential chỉ được tiếp nhận và sử dụng tại Backend.
- Credential phải được mã hóa khi lưu trữ; khóa mã hóa được quản lý bên ngoài Database.
- Frontend chỉ nhận trạng thái và giá trị đã che; không nhận API Key nguyên văn sau khi lưu.
- Không ghi API Key vào log, Prompt Audit, Conversation, Project KB, Source of Truth hoặc Export.
- Credential mới phải được kiểm tra trước khi thay thế Credential đang hoạt động.
- Khi thay thế thành công, phiên bản Credential cũ ngừng được ContextFlow sử dụng; việc thu hồi khóa thực tế tại Google AI Studio/Google Cloud do Owner thực hiện.
- Ưu tiên Authorization Key theo hướng dẫn hiện hành của Google. Không kiểm tra Credential bằng regex/định dạng chuỗi cố định; xác thực thông qua API phù hợp.
- Không bắt buộc triển khai Vault hoặc Credential Pool trong V6.

#### 2. Hệ quả kiến trúc

| Thành phần          | Trách nhiệm                                                                              |
| ------------------- | ---------------------------------------------------------------------------------------- |
| Administrator       | Quản lý Platform Credential, trạng thái Project Tier và Task Model Registry cấp nền tảng |
| User Settings       | User quản lý User Credential của chính tài khoản                                         |
| Task Model Registry | Chọn model theo Task Type; không quyết định Credential Owner                             |
| Credential Resolver | Chọn Platform/User Credential theo Task Type và Owner Scope; từ chối cross-fallback      |
| Provider Adapter    | Nhận Credential context đã phân giải; ánh xạ request theo API/SDK                        |
| Client Factory      | Tạo Client theo request/credential context theo CF-DEC-038                               |
| Usage Tracking      | Ghi Token Usage thực tế và metadata Credential/Task/Model; không lưu bí mật              |
| AI Job Manager      | Theo dõi lỗi tác vụ phụ thuộc Platform Credential; phối hợp retry theo CF-DEC-021        |

#### 3. Kiểm tra tính nhất quán

- **CF-DEC-002:** Nhất quán. Không mở rộng V6 thành Platform RAG hoặc upload tài liệu; Project KB Embedding chỉ áp dụng với Chunk từ nguồn hội thoại.
- **CF-DEC-004:** Nhất quán. Giữ hai nhóm quyền sở hữu Admin/Platform và User/Chat; quyết định này chỉ cụ thể hóa routing theo tác vụ.
- **CF-DEC-014:** Nhất quán. Không đưa Genesis Block trở lại.
- **CF-DEC-019/020:** Nhất quán. Giữ `gemini-embedding-2`, 1.536 chiều và chiến lược Chunk theo cấu trúc/ý nghĩa.
- **CF-DEC-021:** Nhất quán. Embedding Worker tiếp tục dùng Transactional Outbox, idempotency, retry và kiểm tra trạng thái nguồn; CF-DEC-039 không thay đổi cơ chế này.
- **CF-DEC-023:** Nhất quán có điều kiện. Vector Search và Full-Text Search vẫn chạy song song trong điều kiện bình thường; khi Query Embedding không khả dụng, Vector Search được đánh dấu `UNAVAILABLE`, Retrieval chuyển `PARTIAL`, không tuyên bố đã chạy Hybrid Retrieval đầy đủ.
- **CF-DEC-027:** Nhất quán. Evidence Sufficiency quyết định liệu bằng chứng còn lại có đủ để trả lời khi Retrieval suy giảm.
- **CF-DEC-037:** Nhất quán. Model mapping, fallback model tường minh và xử lý 429 không đổi; model/API/Key không được dùng để né quota.
- **CF-DEC-038:** Nhất quán. Interactions API, `google-genai`, Stateless `store=false`, native multi-turn history, Token Usage và Client Factory theo request không đổi; Credential Resolver cung cấp context cho Client Factory.
- **CF-DEC-010/011/016:** Nhất quán. Platform Credential được dùng cho các tác vụ Condensation đã xác nhận; không thay đổi quy trình xác nhận của User hoặc quy tắc xóa Conversation.
- **CF-OPEN-030C:** Không bị giải quyết thay. Context Condensation vẫn chưa được bật; nếu 030C xác nhận sau này, tác vụ dùng Platform Credential.
- **CF-OPEN-032:** Không bị giải quyết thay. Hành vi lỗi/hủy khi xóa độc lập một Main Stage tiếp tục OPEN.

#### 4. Đồng bộ tài liệu chuẩn

**BranOS-00-0 / CF-SRS-V6 Rev 1.1:** `REQUIRED — PENDING`.

SRS Rev 1.1 đã ghi nhận hai nhóm khóa tại ADM-02 nhưng vẫn chuyển việc gán khóa cho tác vụ khác sang CF-OPEN-006. Cần cập nhật:

1. ADM-02: Platform Credential/User Credential, phạm vi tác vụ, cấu hình/thay thế khóa, trạng thái đã che và lỗi tương ứng.
2. Mục e) — Provider AI/luồng sinh phản hồi: Chat dùng User Credential; Project KB Embedding, Main Stage/Conversation Condensation dùng Platform Credential; Context Condensation chỉ nếu CF-OPEN-030C xác nhận.
3. Task Model Registry và Credential Resolver là hai cơ chế độc lập; cấm fallback chéo Credential và bảo toàn model fallback theo CF-DEC-037.
4. Hành vi khi User Credential hoặc Platform Credential không khả dụng; chế độ Retrieval `PARTIAL` khi Query Embedding thất bại; retry Embedding theo CF-DEC-021.
5. Quota/rate limit cấp Google Cloud Project; trạng thái `FREE`/`PAID`/`UNKNOWN`, disclosure và xác nhận chính sách dữ liệu.
6. Quản lý vòng đời Credential, che/mã hóa, thay thế và metadata Usage không chứa bí mật.
7. Cập nhật phụ lục B: CF-OPEN-006 chuyển sang `RESOLVED` bằng CF-DEC-037/038/039; PoC Gate của CF-DEC-038 tiếp tục `PENDING` riêng.

Không đánh dấu CF-DEC-039 là `ALIGNED` cho đến khi SRS chuẩn được cập nhật và đối chiếu thực tế.

#### 5. Dependency A-11

- **CF-OPEN-030A:** Dùng model/API đã chốt và Token Usage thực tế theo CF-DEC-037/038; PoC Gate của CF-DEC-038 vẫn là điều kiện để khóa ngân sách Token.
- **CF-OPEN-030B:** Không thay đổi thuật toán lựa chọn Conversation History/continuity chain; không phụ thuộc việc mở lại Credential routing.
- **CF-OPEN-030C:** Vẫn OPEN; Context Condensation chưa bật. Nếu được xác nhận, dùng Platform Credential theo CF-DEC-039.
- **CF-OPEN-030D:** Cần mô tả metadata Credential/Owner Scope/Task/Model ở logical execution metadata nếu phù hợp; không lưu raw API Key trong Context Package.
- **CF-OPEN-030E:** Sử dụng Credential Resolver theo CF-DEC-039; tiếp tục chốt serialization, replay, API mapping và Provider Adapter internals.
- **CF-OPEN-030F:** Đánh giá chi phí/độ trễ theo model, Owner Scope và Google Cloud Project Tier; không giả định nhiều Key trong cùng Project tạo quota riêng.
- **CF-OPEN-030G:** Ghi credential ID/version, owner scope, task type, model, usage status và lỗi; không ghi raw API Key hoặc fingerprint có thể đảo ngược.
- **CF-OPEN-031:** Embedding và tác vụ AI nền sử dụng Platform Credential theo CF-DEC-039; retry/index lifecycle vẫn tuân CF-DEC-021. Schema/ingestion provider-agnostic có thể triển khai phân tích độc lập.
- **CF-OPEN-032:** Vẫn OPEN riêng về lỗi/hủy khi xóa độc lập một Main Stage; không bị CF-DEC-039 giải quyết.

**PoC Gate:** CF-DEC-039 không chuyển PoC Gate của CF-DEC-038 sang PASS và không cho phép pin SDK/API version trước khi có bằng chứng kiểm thử.

#### 6. Nguồn tham chiếu nhà cung cấp

- Gemini API Rate Limits (quota theo Project, model và metric): https://ai.google.dev/gemini-api/docs/rate-limits
- Gemini API Additional Terms of Service (Unpaid Services/Paid Services, chính sách dữ liệu): https://ai.google.dev/gemini-api/terms
- Gemini API Pricing (Free/Paid Tier và chính sách sử dụng dữ liệu): https://ai.google.dev/gemini-api/docs/pricing
- Using Gemini API Keys (Standard/Authorization Key và quản lý khóa): https://ai.google.dev/gemini-api/docs/api-key

#### 7. Ranh giới quyết định

CF-DEC-039 giải quyết quyền sở hữu, phân bổ Credential, hành vi lỗi, quota/tier, disclosure và vòng đời API Key trong CF-OPEN-006C. Quyết định này không chốt quota số cụ thể, billing/chargeback cho User, schema vật lý Credential/Usage, tự động xác minh Google Cloud Project Tier, Token Budget, Context Window, Prompt Caching hoặc Provider Adapter internals. Các nội dung này tiếp tục thuộc A-11/CF-OPEN-030. Context Condensation vẫn phụ thuộc CF-OPEN-030C; PoC Gate của CF-DEC-038 vẫn PENDING; CF-OPEN-005, CF-OPEN-007, CF-OPEN-030, CF-OPEN-031 và CF-OPEN-032 giữ trạng thái riêng.

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

Phần quyết định phía trên được khôi phục nguyên văn từ V4.0.6. Các tham chiếu sau đây áp dụng thống nhất cho _Kiểm tra tính nhất quán_, _Dependency A-11_ và _Ranh giới quyết định_. [V4.0.6](https://chatgpt.com/library?file_id=libfile_4efb102eadcc8191a93a66da1c8b8f23&account_id=personal)

| Vấn đề được nhắc trong bản xác nhận | Trạng thái hiện hành và chính sách áp dụng                                                                                                                 |
| ----------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------- |
| CF-OPEN-030C                        | `RESOLVED — CF-DEC-048 (CONFIRMED)`. Context Condensation là `DEFERRED — Post-V6`, nên V6 không dispatch tác vụ này qua Platform Credential.               |
| CF-OPEN-032                         | `RESOLVED — CF-DEC-049 (CONFIRMED)`. Xóa Main Stage độc lập áp dụng ABORT/UNLOCK và lựa chọn SKIP có cảnh báo. Quy trình xóa Conversation tuân CF-DEC-016. |
| CF-OPEN-005                         | `RESOLVED — CF-DEC-050 (CONFIRMED)`.                                                                                                                       |
| CF-OPEN-007                         | `RESOLVED — CF-DEC-051 (CONFIRMED)`.                                                                                                                       |

CF-DEC-047 ánh xạ AI Condense và tác vụ AI của Chapter sang Platform Credential, còn Cherry-pick nguyên văn không gọi AI. CF-DEC-042/044/045 cụ thể hóa đường gọi Embedding, disclosure và vòng đời Credential. User Credential vẫn chỉ dùng cho Chat Main/Sub-Branch và không fallback chéo theo chính sách đã xác nhận. PoC Gate CF-DEC-038 ở trạng thái `PENDING`. Đồng bộ SRS theo Mục 2.2 ở trạng thái `ALIGNED (Rev 1.2)`.

---

## 14. Nhánh CF-DEC-040–051 và rà soát tác động xuyên quyết định

### 14.1. Tám quyết định CF-DEC-040–047

V4.1.1 ghi nhận phê chuẩn theo đúng mapping của nhánh tám quyết định trên V4.0.6. Bản V4.0.7 gộp cũ được lưu như lịch sử riêng. Các trạng thái của quyết định khác nêu trong CF-DEC-043 là ghi nhận tại thời điểm V4.0.8/V4.1.0. Bảng dưới đây ghi trạng thái đang áp dụng.

| Mã         | Tên quyết định                                                          | Trạng thái V4.1.1    |
| ---------- | ----------------------------------------------------------------------- | -------------------- |
| CF-DEC-040 | Provider Continuity Payload Isolation                                   | `CONFIRMED`          |
| CF-DEC-041 | Provider Continuity Epoch & Deletion Lifecycle                          | `CONFIRMED`          |
| CF-DEC-042 | Embedding Failure Classification, Outbox Recovery & Embedding Call Path | `CONFIRMED`          |
| CF-DEC-043 | AI Usage Attribution Metadata                                           | `CONFIRMED` (V4.0.8) |
| CF-DEC-044 | Effective Privacy Tier & Multi-Credential Disclosure                    | `CONFIRMED`          |
| CF-DEC-045 | Credential Service Boundary, Removal & Encryption-Key Rotation          | `CONFIRMED`          |
| CF-DEC-046 | Retrieval Degradation Signal Propagation                                | `CONFIRMED`          |
| CF-DEC-047 | Sub-Branch Cherry-pick/Condense & Auxiliary AI Task Mapping             | `CONFIRMED`          |

### CF-DEC-040 — Provider Continuity Payload Isolation

**Trạng thái:** `CONFIRMED`  
**Phương án được chọn:** B — Chain độc lập theo Main Stage/Sub-Branch, seed theo Turn và allowlist cho dữ liệu lưu/phát lại.  
**Ngày xác nhận:** 24/11/2026
**Phạm vi:** Tách Provider Continuity Payload khỏi lịch sử hội thoại hiển thị, Project Knowledge Base, Source of Truth và Prompt Audit.

#### 1. Ba phương án

| Phương án                         | Nội dung                                             | Ưu điểm                          | Hạn chế                                                       |
| --------------------------------- | ---------------------------------------------------- | -------------------------------- | ------------------------------------------------------------- |
| A — Shared Chain                  | Dùng chung một continuity chain cho Main/Sub-Branch. | Ít bản ghi.                      | Rủi ro lẫn step giữa các nhánh và vòng đời nguồn.             |
| B — Isolated Chain per Branch     | Chain riêng. Seed theo Turn hợp lệ và allowlist.     | Cách ly nguồn và tuyến thực thi. | Cần quản lý seed, chain và epoch.                             |
| C — Rebuild Transcript Every Call | Dựng lại từ transcript hiển thị ở mọi request.       | Ít dữ liệu Provider-specific.    | Mất khả năng bảo toàn native steps/signatures cần cho replay. |

**Lựa chọn:** B — Chain độc lập theo Main Stage/Sub-Branch, seed theo Turn và allowlist cho dữ liệu lưu/phát lại.

#### 2. Nội dung quyết định được lựa chọn

1. **Phạm vi chain.** Mỗi Main Stage và mỗi Sub-Branch có continuity chain riêng. Một Turn chỉ được phát lại trong phạm vi chain và epoch hợp lệ theo CF-DEC-041.
2. **Allowlist lưu và phát lại.** Continuity chain chỉ chứa ba loại dữ liệu sau, gắn với đúng Turn lịch sử và giữ thứ tự Provider yêu cầu.
   - **Văn bản B nguyên gốc.** Lưu và phát lại nguyên văn yêu cầu của User ở Turn tương ứng.
   - **Quote snapshot của chính Turn đó.** Giữ snapshot trong khối riêng với nhãn trích dẫn lịch sử và liên kết tới Turn tương ứng. Không nối snapshot vào văn bản B và không đưa nó vào `EXPLICIT_REFERENCE` của lượt hiện tại.
   - **Provider-native model output steps.** Giữ nguyên cấu trúc và thứ tự các step do model trả về, kể cả `thought`, `signatures` và `function_call` nếu có. Các step này là payload kỹ thuật để tiếp tục tương tác, không được diễn giải thành nguồn tri thức hay sửa trường Provider yêu cầu giữ nguyên.

3. **Dynamic Context Isolation.** Cấm lưu vào continuity payload hoặc phát lại khối C (Personal/Project Intelligence, Rules, Skills), Project KB chunks, Source of Truth, nội dung `@Main` đã phân giải và khối E (Intent Context, Evidence Sufficiency, Retrieval Status, Response Instructions) của Turn cũ. Context Compiler biên dịch lại mọi ngữ cảnh động từ nguồn hiện hành cho từng request và áp dụng kiểm tra quyền, trạng thái, thẩm quyền tương ứng.
4. **Seed của Sub-Branch.** Khi tạo nhánh, chỉ dùng dữ liệu trong allowlist của các Turn hợp lệ tại điểm neo theo CF-DEC-031 và quy tắc epoch tại CF-DEC-041. Sau khi seed, chain chỉ tích lũy step của chính nhánh. Step của Sub-Branch không được tự động đưa ngược vào Main, nhánh anh em, Project KB hoặc SoT. Các thao tác đưa nội dung do User chọn vào KB tuân CF-DEC-035/047.
5. **Kho lưu trữ tách biệt.** Provider Continuity Payload có ranh giới riêng với Conversation Turn chuẩn, kho Quote snapshot chính thức, Project KB, SoT và Prompt Audit. Quote snapshot được phép replay theo mục 2 vẫn có vòng đời lưu trữ độc lập tại Turn đích theo CF-DEC-015/034/035. Continuity Payload không có trong Full-Text Search, Vector Search, Export hoặc giao diện User.
6. **Nguồn sự thật.** Core Backend sở hữu nội dung User/Assistant hiển thị và trạng thái nghiệp vụ. Provider Continuity Payload chỉ phục vụ continuation, không thay thế Conversation History hoặc SoT.
7. **Stateless.** Dùng `store=false`. Không dùng `previous_interaction_id` hoặc lịch sử Interaction lưu ở Provider.
8. **Tương thích chain.** Chain gắn với Provider, API interface/version, model và cấu hình ảnh hưởng đến replay. Áp dụng quy tắc mở epoch và xoay Credential tại CF-DEC-041. Không trộn step có định dạng không tương thích.

#### 3. Rà soát tác động đến quyết định cũ

- **CF-DEC-031:** Không thay thế Conversation History theo tuyến Main tổ tiên. Main History và Provider Continuity Chain là hai nguồn khác nhau; chain chỉ chứa step của tuyến thực thi hiện tại.
- **CF-DEC-034/035:** Quote snapshot vẫn là dữ liệu độc lập theo quyết định cũ. Việc Quote được dùng làm seed không biến Provider Continuity Payload thành Quote hoặc KB item.
- **CF-DEC-036:** Prompt A–E, Instruction Precedence và Source Authority không thay đổi. Provider step không được xem là chỉ dẫn có thẩm quyền.
- **CF-DEC-038:** Bảo toàn lựa chọn Interactions API + `google-genai`, `store=false` và native multi-turn step replay. Quyết định này chỉ cụ thể hóa ranh giới isolation; không thay PoC Gate.
- **CF-DEC-043:** Attribution vẫn do Core sở hữu. Provider Call/Correlation ID có thể liên kết lần gọi nhưng không được đưa raw step payload vào Usage Record.
- **CF-DEC-015/017:** Xóa nguồn/Project phải xử lý payload theo CF-DEC-041; không dùng chain làm bản sao để né chính sách xóa.

#### 4. Ranh giới và dependency

CF-DEC-040 chốt ranh giới logic và isolation. Schema vật lý, serialization chi tiết, mã hóa, giới hạn dung lượng, retention duration và thuật toán rebase thuộc A-11/CF-OPEN-030D/030E. Vòng đời invalidation/xóa cụ thể thuộc CF-DEC-041. Không quyết định việc lưu raw Prompt/Response trong Prompt Audit.

**Nguồn kỹ thuật:** [Gemini API — Getting started, Stateless multi-turn conversations](https://ai.google.dev/gemini-api/docs/get-started). Tài liệu yêu cầu `store=false` và giữ nguyên các model-generated steps cần cho lượt tiếp theo.

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

Phê chuẩn phương án B của V4.1.0 sau khi khóa allowlist theo Turn và yêu cầu biên dịch lại toàn bộ ngữ cảnh động ở mỗi request.

---

### CF-DEC-041 — Provider Continuity Epoch & Deletion Lifecycle

**Trạng thái:** `CONFIRMED`  
**Phương án được chọn:** B — Vô hiệu hóa theo epoch, dựng epoch mới từ Turn còn hợp lệ và purge step theo vòng đời nguồn.  
**Ngày xác nhận:** 24/11/2026

#### 1. Ba phương án

| Phương án                              | Nội dung                                                                     | Ưu điểm                                          | Hạn chế                                                     |
| -------------------------------------- | ---------------------------------------------------------------------------- | ------------------------------------------------ | ----------------------------------------------------------- |
| A — Append-only Chain                  | Giữ chain khi Turn bị tách hoặc xóa.                                         | Ít thao tác vòng đời.                            | Có thể replay step từ nguồn mất hiệu lực.                   |
| B — Epoch Invalidation                 | Vô hiệu hóa epoch và dựng lại từ Turn chuẩn. Purge step theo vòng đời nguồn. | Cách ly tuyến thực thi và loại kết quả đến muộn. | Cần kiểm tra epoch, nguồn và Credential.                    |
| C — Purge Entire Chain on Every Change | Xóa toàn bộ dữ liệu chain ở mọi thay đổi.                                    | Đường xử lý đơn giản.                            | Xóa cả dữ liệu còn hợp lệ, kể cả khi xoay khóa tương thích. |

**Lựa chọn:** B — Vô hiệu hóa theo epoch, dựng epoch mới từ Turn còn hợp lệ và purge step theo vòng đời nguồn.

#### 2. Nội dung quyết định được lựa chọn

1. **Epoch hiện hành.** Chỉ phát lại step đúng thứ tự thuộc epoch hiện hành, có nguồn còn hợp lệ và đáp ứng allowlist CF-DEC-040. Khi epoch bị đánh dấu `INVALIDATED`, Core loại epoch đó khỏi replay và chặn append kết quả đến muộn.
2. **Retroactive Branching.** Khi tách Turn khỏi Main, Core đánh dấu epoch Main hiện hành là `INVALIDATED` và khởi tạo đúng hai epoch mới độc lập:
   - **Main còn lại.** Dựng lại/re-seed từ Conversation Turns chuẩn còn hợp lệ và còn thuộc Main, bao gồm các Turn Main hợp lệ sau điểm tách.
   - **Sub-Branch mới.** Dựng epoch riêng từ các Turn được chuyển và dữ liệu seed hợp lệ của điểm neo, trong phạm vi CF-DEC-031/040.

   Không cắt giữa chuỗi rồi phát lại suffix raw steps của epoch cũ. Hai epoch mới chỉ nhận dữ liệu phù hợp với tuyến tương ứng.

3. **Vòng đời Sub-Branch và Turn (USR-06).** Xóa toàn bộ Sub-Branch phải vô hiệu hóa chain và purge toàn bộ Provider Continuity Steps của nhánh. Khi xóa một Turn trong Sub-Branch, purge step thuộc nguồn bị xóa, đánh dấu epoch hiện hành `INVALIDATED` và mở epoch mới từ Turn chuẩn còn hợp lệ. Áp dụng quy tắc dựng lại ở mục 2. Nếu nguồn seed của một nhánh bị xóa, thu hồi quyền hoặc mất khả dụng, vô hiệu hóa epoch phụ thuộc và kiểm tra lại nguồn trước khi seed.
4. **Thay Provider/API/model và xoay Credential.** Mở epoch mới khi thay Provider, API interface/version, model hoặc cấu hình theo cách không tương thích với replay. Xoay `Credential Version` hợp lệ trên cùng Provider/API/model và cấu hình tương thích giữ epoch hiện hành, trừ khi PoC chứng minh Provider signatures gắn với Credential. Khi Credential bị `REMOVED` hoặc `REVOKED`, vô hiệu hóa chain phụ thuộc theo CF-DEC-045.
5. **Xóa Main Stage/Conversation.** Sau xác nhận xóa cuối, vô hiệu hóa và purge Provider Continuity Payload của nguồn bị xóa. Nếu quy trình bị hủy trước xác nhận cuối, giữ chain còn hợp lệ theo trạng thái nguồn.
6. **Xóa Project.** Khi Project chuyển `DELETING` theo CF-DEC-017, chặn ngay đọc/ghi và replay chain thuộc Project. Tác vụ nền purge payload cùng dữ liệu Project.
7. **Provider steps của AI Job cô đọng.** Khi xóa thành công nguồn, purge cả Provider steps còn lưu của Job cô đọng gắn với nguồn bị xóa, gồm Turn/Sub-Branch, Main Stage hoặc Conversation tương ứng. Áp dụng cùng quy trình dọn Project khi Project bị xóa. Knowledge Item độc lập đã được User xác nhận tiếp tục theo vòng đời riêng.
8. **Quote snapshot độc lập.** Quote đã lưu tại Turn đích tuân CF-DEC-015/034/035. Việc bảo toàn Quote độc lập không cho phép giữ một epoch đã bị xóa.
9. **Kết quả đến muộn.** Trước khi lưu kết quả, Core kiểm tra quyền, Project/Conversation/Main Stage/Branch, nguồn và epoch hiện hành, trạng thái request và Credential theo CF-DEC-045. Kết quả không vượt qua kiểm tra không được ghi vào Conversation hoặc continuity store.
10. **Usage Record.** Provider Call đã dispatch tiếp tục tuân CF-DEC-043. Việc purge Provider steps không cascade-delete Usage Record khi xóa Main Stage/Conversation. Xóa Project dọn Usage Record theo CF-DEC-017/043.

#### 3. Rà soát tác động đến quyết định cũ

- **CF-DEC-010/011/013/016:** Payload chỉ bị purge sau xác nhận xóa cuối cùng; hủy quy trình không được làm mất dữ liệu nguồn hoặc chain đang hợp lệ.
- **CF-DEC-015:** Tombstone tiếp tục chỉ giữ metadata tối thiểu; không dùng chain làm nơi giữ nội dung gốc đã xóa.
- **CF-DEC-017:** Project `DELETING` chặn truy cập ngay; chain purge là một phần của cleanup bất đồng bộ.
- **CF-DEC-031:** Lịch sử Main tổ tiên vẫn được chọn theo quy tắc cũ; epoch không biến chain thành chỉ mục lịch sử.
- **CF-DEC-034/035:** Quote snapshot và Promote vẫn độc lập; không tự động bảo toàn provider payload khi nguồn bị xóa.
- **CF-DEC-038/040.** Replay theo allowlist của epoch hiện hành. Retroactive Branching tạo hai epoch mới. Xoay Credential hợp lệ tuân ngoại lệ tương thích tại mục 4.
- **CF-DEC-043.** Provider Call đã dispatch vẫn tuân attribution. Payload của epoch đã invalidated không được commit lại.

#### 4. Ranh giới và dependency

CF-DEC-041 không đặt retention duration, số lượng step, schema vật lý hoặc lịch cleanup cụ thể. A-11 phải triển khai epoch/version check, invalidation, purge và late-result rejection. Việc xóa độc lập Main Stage phải tuân CF-DEC-049; quyết định này không tự quyết định trạng thái FAILED/SKIPPED của luồng xóa.

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

Phê chuẩn phương án B sau khi chốt hai epoch mới khi Retroactive Branching, ngoại lệ xoay khóa hợp lệ và phạm vi purge của USR-06 cùng AI Job cô đọng.

---

### CF-DEC-042 — Embedding Failure Classification, Outbox Recovery & Embedding Call Path

**Trạng thái:** `CONFIRMED`  
**Phương án được chọn:** B — Phân loại lỗi, phục hồi có giới hạn ở Core và thống nhất đường gọi Gemini Embeddings qua FastAPI.  
**Ngày xác nhận:** 24/11/2026

#### 1. Ba phương án

| Phương án                                   | Nội dung                                                               | Ưu điểm                                                           | Hạn chế                                                    |
| ------------------------------------------- | ---------------------------------------------------------------------- | ----------------------------------------------------------------- | ---------------------------------------------------------- |
| A — Retry Everything                        | Retry mọi lỗi Embedding theo cùng lịch.                                | Worker đơn giản.                                                  | Lặp vô ích với hard quota, cấu hình sai hoặc nguồn đã xóa. |
| B — Error Classification + Bounded Recovery | Core phân loại lỗi và điều phối retry. FastAPI thực thi Provider Call. | Tách rate limit, hard quota và lỗi cấu hình. Dùng Outbox hiện có. | Cần chuẩn hóa reason và Job state.                         |
| C — External Queue/Broker                   | Chuyển retry/dead-letter sang queue riêng.                             | Có thêm cơ chế vận hành broker.                                   | Thêm hạ tầng ngoài phạm vi CF-DEC-021.                     |

**Lựa chọn:** B — Phân loại lỗi, phục hồi có giới hạn ở Core và thống nhất đường gọi Gemini Embeddings qua FastAPI.

#### 2. Nội dung quyết định được lựa chọn

1. **Ranh giới PostgreSQL.** Core Backend (Spring Boot) là thành phần duy nhất truy cập PostgreSQL. Core quản lý Transactional Outbox, pgvector, Full-Text Search (FTS), Index Generation, retry nghiệp vụ và lưu vector. Core dùng Spring Boot Background Worker để thực hiện `KB_CHUNK_EMBEDDING` bất đồng bộ, còn `QUERY_EMBEDDING` chạy đồng bộ trong luồng truy xuất.
2. **Embedding Call Path.** Cả `KB_CHUNK_EMBEDDING` và `QUERY_EMBEDDING` đều đi theo đường **Core Backend → FastAPI → Gemini Embeddings API**. Core gọi FastAPI qua HTTPS nội bộ có xác thực danh tính dịch vụ theo CF-DEC-045. FastAPI dùng `google-genai`, stateless theo request và trả kết quả hoặc lỗi Provider đã chuẩn hóa. FastAPI không truy cập PostgreSQL và không chạy retry loop nghiệp vụ song song. Cả hai tác vụ dùng Platform Credential theo CF-DEC-039.
3. **Phân loại lỗi tối thiểu.**

   | Nhóm lỗi                  | Ví dụ                                                                            | Hành vi                                                                                                          |
   | ------------------------- | -------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------- |
   | `TRANSIENT_RETRYABLE`     | Timeout, connection reset, Provider 5xx tạm thời                                 | Retry có giới hạn với exponential backoff và jitter. Tôn trọng retry metadata nếu Provider cung cấp.             |
   | `RATE_LIMIT_RETRYABLE`    | 429 do RPM/TPM hoặc rate limit có thể phục hồi                                   | Retry có giới hạn theo retry metadata hoặc Retry-After. Điều tiết tốc độ và concurrency.                         |
   | `HARD_QUOTA_BLOCKED`      | Hết RPD/quota ngày hoặc chạm spend/billing cap                                   | Tạm dừng Job cho đến khi quota reset hoặc Administrator xử lý giới hạn. Không lặp retry trong thời gian bị chặn. |
   | `CONFIGURATION_BLOCKED`   | Credential thiếu/sai/bị thu hồi, sai quyền API, model hoặc endpoint cấu hình sai | Tạm dừng Job và chỉ tiếp tục sau khi sửa cấu hình hoặc quyền.                                                    |
   | `PERMANENT_INPUT_ERROR`   | Payload, định dạng hoặc số chiều không hợp lệ                                    | Dừng retry tự động và ghi lỗi có thể xử lý.                                                                      |
   | `SOURCE_INVALIDATED`      | Nguồn bị xóa, đổi phiên bản hoặc mất hiệu lực trước khi ghi vector               | Bỏ kết quả và không retry trên Index Generation cũ.                                                              |
   | `UNKNOWN_REQUIRES_REVIEW` | Thiếu dữ liệu phân loại sau số lần thử giới hạn                                  | Dừng retry tự động, cho phép đối soát và thử lại có kiểm soát.                                                   |

4. **Phân biệt 429.** Core phân loại theo reason/metadata của Provider. Trạng thái chờ quota reset khác trạng thái chờ sửa Credential/quyền API. Không đổi Key/Model để né quota. Khi Job lỗi vĩnh viễn hoặc hết lượt retry mà chưa có kết quả, ghi nhận `FAILED` với nguyên nhân tương ứng. Query Embedding không khả dụng thì áp dụng CF-DEC-046 ngay trong luồng truy xuất.
5. **Idempotency hai tầng.** Outbox Event giữ idempotency key ổn định theo nguồn/phiên bản, Chunk, model/cấu hình và Index Generation. Mỗi Provider Call thực tế có `provider_call_id` và `attempt_number` riêng theo CF-DEC-043.
6. **Chấp nhận kết quả.** Worker chỉ ghi vector khi quyền, nguồn/phiên bản, trạng thái Project và Index Generation còn hợp lệ, đồng thời kết quả vượt qua kiểm tra Credential tại CF-DEC-045. Loại kết quả đến muộn thuộc generation đã bị thay thế.
7. **Kích hoạt Index Generation.** Kích hoạt generation mới khi mọi đơn vị bắt buộc đã hoàn tất hợp lệ. Nếu rebuild thất bại, giữ generation active cũ nếu vẫn hợp lệ. Không báo generation mới `READY` khi còn thiếu vector bắt buộc.
8. **Nguồn bị xóa.** Loại nguồn khỏi truy xuất ngay theo trạng thái nguồn. Dọn vector vật lý bất đồng bộ theo CF-DEC-013/017/021.
9. **Tham số kỹ thuật.** Số lần retry, backoff và lease duration được kiểm chứng trong thiết kế kỹ thuật. Các quy tắc phục hồi Job do Core thực thi.
10. **Usage Attribution.** Provider Call đã dispatch tuân CF-DEC-043, kể cả khi Provider trả lỗi hoặc thiếu Token Usage. Request bị chặn trước dispatch không tạo Provider Usage Record.

#### 3. Rà soát tác động đến quyết định cũ

- **CF-DEC-018/019/020/021/022:** Không đổi PostgreSQL, pgvector/HNSW, Gemini Embedding 2 1.536 chiều, Chunking, Full-Text Search hoặc Outbox/Worker. Quyết định này chỉ bổ sung phân loại lỗi và recovery.
- **CF-DEC-023/027:** Query Embedding failure được truyền thành trạng thái suy giảm theo CF-DEC-046; Evidence Sufficiency vẫn quyết định có đủ căn cứ để trả lời hay không.
- **CF-DEC-039.** Cả hai tác vụ Embedding dùng Platform Credential. Thiếu/sai/thu hồi khóa hoặc sai quyền API là CONFIGURATION_BLOCKED. Hết quota ngày hoặc chạm spend/billing cap là HARD_QUOTA_BLOCKED.
- **CF-DEC-043:** `provider_call_id`, `correlation_id`, attempt và usage status tiếp tục do Core sở hữu.

#### 4. Ranh giới và dependency

CF-DEC-042 không chốt số retry, thời gian backoff, schema vật lý hoặc cơ chế quản trị vận hành. A-11/thiết kế Worker cụ thể hóa các tham số. Query-time Retrieval Degradation được xử lý riêng tại CF-DEC-046.

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

Phê chuẩn phương án B sau khi tách hard quota khỏi lỗi cấu hình/rate limit và chốt đường gọi của cả hai tác vụ Embedding qua FastAPI.

---

### CF-DEC-043 — AI Usage Attribution Metadata

**Trạng thái:** `CONFIRMED`  
**Phương án:** B — giữ nguyên nhánh tám quyết định CF-DEC-040–047; không dùng mapping gộp cũ.  
**Ngày xác nhận:** 24/11/2026  
**Nguồn:** V4.0.6, CF-DEC-038/039, CF-OPEN-030G; Change Proposal B-03; năm điều chỉnh được người dùng xác nhận trước khi chuyển trạng thái.

#### 1. Mục tiêu và nguyên tắc sở hữu

ContextFlow phải truy nguyên được mức sử dụng AI theo User, Project, Conversation, Turn hoặc Background Job mà không biến FastAPI thành nơi sở hữu ngữ cảnh nghiệp vụ. **Core Backend là nguồn sự thật duy nhất (System of Record — SoR) của Attribution Context và Usage Record chính thức.** FastAPI chỉ thực thi Provider Call, thu thập telemetry/usage do Provider cung cấp và trả kết quả về Core Backend.

Mỗi Provider Call thực tế được dispatch là một đơn vị ghi nhận Usage riêng. `correlation_id` liên kết nhiều Provider Call thuộc cùng một thao tác logic; `provider_call_id` định danh duy nhất một lần gọi Provider cụ thể, bao gồm từng lần retry.

#### 2. Data minimization giữa Core Backend và FastAPI

Core Backend chỉ truyền hai định danh truy vết sau sang FastAPI:

- `correlation_id`: liên kết các Provider Call thuộc cùng một thao tác logic.
- `provider_call_id`: định danh duy nhất lần Provider Call đang được thực hiện.

Core Backend **không truyền** toàn bộ hoặc từng phần các định danh nghiệp vụ `contextflow_user_id`, `contextflow_project_id`, `source_conversation_id`, `source_turn_id` hay `job_id` sang FastAPI chỉ nhằm mục đích attribution/tracing. FastAPI không sở hữu, không tự suy ra và không lưu các định danh nghiệp vụ này.

FastAPI trả về execution telemetry và usage metadata thực tế mà Provider cung cấp, có thể bao gồm Provider request ID, model thực tế, kết quả thực thi, lỗi đã chuẩn hóa và token usage cùng trạng thái dữ liệu. Core Backend dùng `provider_call_id` để ghép telemetry với Attribution Context đã giữ tại Core, sau đó tạo/cập nhật Usage Record chính thức.

Quy tắc chỉ truyền hai định danh trên áp dụng cho metadata truy nguyên nghiệp vụ; không phủ nhận các dữ liệu request, cấu hình tác vụ hoặc Credential tạm thời cần thiết để FastAPI thực hiện Provider Call theo CF-DEC-038/039/045. Các dữ liệu này phải tuân ranh giới Credential và chính sách không ghi log/không lưu trữ tương ứng; CF-DEC-043 không mở rộng quyền lưu trữ của FastAPI.

#### 3. Logical Usage Record và nhóm metadata

Usage Record là bản ghi metadata vận hành/usage, không phải bản sao Prompt hoặc Conversation. Schema vật lý, kiểu dữ liệu, index và constraint cụ thể được chốt trong A-11, nhưng phải bảo toàn tối thiểu các nhóm thông tin sau.

**Nhóm A — ContextFlow Attribution Context (chỉ Core Backend sở hữu):**

| Trường                                         | Quy tắc                                                                                                  |
| ---------------------------------------------- | -------------------------------------------------------------------------------------------------------- |
| `contextflow_user_id`                          | User sở hữu/khởi tạo tác vụ; cho phép NULL với tác vụ hệ thống không có User context.                    |
| `contextflow_project_id`                       | Project ContextFlow chịu trách nhiệm về tác vụ; cho phép NULL với tác vụ cấp nền tảng không gắn Project. |
| `source_conversation_id`                       | Tham chiếu Conversation nguồn khi tác vụ phát sinh từ hội thoại; là tham chiếu mềm.                      |
| `source_turn_id`                               | Tham chiếu Turn nguồn khi có; là tham chiếu mềm.                                                         |
| `job_id`                                       | Định danh Background Job khi tác vụ chạy bất đồng bộ.                                                    |
| `source_knowledge_item_id` / `source_chunk_id` | Truy nguyên Knowledge Item/Chunk khi tác vụ Embedding gắn với một mục KB cụ thể.                         |
| `chunk_batch_id` / `index_generation_id`       | Truy nguyên batch Chunk hoặc Index Generation khi tác vụ tạo/rebuild chỉ mục theo lô.                    |

**Nhóm B — Provider Call, Credential và Usage Metadata (Core Backend lưu; FastAPI chỉ nhận hai ID truy vết đã nêu):**

| Trường                                                 | Quy tắc                                                                                                                 |
| ------------------------------------------------------ | ----------------------------------------------------------------------------------------------------------------------- |
| `provider_call_id`                                     | Bắt buộc, duy nhất cho một Provider Call đã dispatch; dùng làm idempotency key ở tầng Usage Record.                     |
| `correlation_id`                                       | Bắt buộc để nhóm các Provider Call thuộc cùng thao tác logic.                                                           |
| `provider` / `api_interface` / `model`                 | Ghi nhận Provider, giao diện API và model thực tế được sử dụng.                                                         |
| `provider_request_id`                                  | Lưu nếu Provider trả về; không tự tạo giá trị thay thế.                                                                 |
| `credential_id` / `credential_version` / `owner_scope` | Ghi nhận Credential thực tế đã được Resolver chọn; không lưu API Key.                                                   |
| `credential_tier`                                      | Snapshot `FREE`, `PAID` hoặc `UNKNOWN` tại thời điểm dispatch Provider Call.                                            |
| `google_cloud_project_ref`                             | Tham chiếu Google Cloud Project gắn với Credential; tách biệt hoàn toàn với `contextflow_project_id`. Không lưu bí mật. |
| `task_type`                                            | Phân loại tác vụ thực tế, bao gồm `KB_CHUNK_EMBEDDING` cho Embedding Chunk.                                             |
| `attempt_number`                                       | Số thứ tự lần thử trong cùng thao tác/tác vụ; mỗi retry thực hiện Provider Call mới phải có giá trị riêng.              |
| `occurred_at`                                          | Thời điểm Provider Request được dispatch; không phải thời điểm hoàn tất hoặc thời điểm ghi DB.                          |
| `completed_at`                                         | Thời điểm hoàn tất nếu xác định được; có thể NULL khi không có kết quả kết thúc đáng tin cậy.                           |
| `execution_status` / `error_code`                      | Kết quả thực thi và mã lỗi đã chuẩn hóa; không chứa Credential hoặc payload nhạy cảm.                                   |
| Token usage fields                                     | Chỉ ghi số liệu thực tế do Provider cung cấp.                                                                           |
| `usage_status`                                         | `AVAILABLE`, `PARTIAL` hoặc `UNAVAILABLE`; không suy đoán số token bị thiếu.                                            |

`google_cloud_project_ref` không được dùng thay cho `contextflow_project_id`: trường thứ nhất xác định phạm vi quota/tier của Google; trường thứ hai xác định Project nghiệp vụ trong ContextFlow.

Usage Record không lưu raw API Key, master encryption key, Prompt/Response nguyên văn, Provider Continuity Steps, `thought`, hoặc payload hội thoại. Không tạo thêm bản sao raw payload trong Prompt Audit chỉ vì cần attribution.

#### 4. Credential Tier Snapshot và thời điểm ghi nhận

`credential_tier` được chụp tại thời điểm dispatch của từng Provider Call, với một trong ba giá trị `FREE`, `PAID`, `UNKNOWN`. Snapshot phản ánh trạng thái Tier áp dụng cho Google Cloud Project gắn với Credential tại thời điểm đó; thay đổi Tier về sau không được sửa ngược lịch sử Usage Record.

Trường này thuộc Nhóm B — Provider Call/Credential Metadata. CF-DEC-044 có thể hoàn thiện cách tổng hợp Effective Privacy Tier cho thao tác nhiều Provider Call, nhưng không được làm mất snapshot riêng của từng Call hoặc ghi đè lịch sử Tier.

`occurred_at` luôn biểu thị thời điểm dispatch request. Nếu cần phân biệt thời điểm kết thúc, dùng `completed_at` riêng; không tái sử dụng `occurred_at` làm thời điểm hoàn tất.

#### 5. Background Job và khả năng truy nguyên KB độc lập

Chuẩn hóa Task Type Embedding Chunk thành `KB_CHUNK_EMBEDDING`; không dùng tên `DOCUMENT_EMBEDDING` cho tác vụ này vì không phù hợp ranh giới Project KB theo CF-DEC-002/039.

Đối với Knowledge Item/Chunk độc lập không còn gắn với Turn/Conversation, `source_conversation_id` và `source_turn_id` được phép NULL. Đối với batch xử lý hoặc Index Generation rebuild, hai trường này cũng được phép NULL nếu không có nguồn hội thoại trực tiếp. Trong các trường hợp đó vẫn phải giữ `contextflow_project_id` và `job_id`; đồng thời lưu `source_knowledge_item_id`, `source_chunk_id`, `chunk_batch_id` và/hoặc `index_generation_id` khi các định danh tương ứng tồn tại.

Quy tắc này hỗ trợ truy nguyên mục KB độc lập và batch/index rebuild; không mở rộng phạm vi V6 sang Document Upload, Document RAG hoặc Platform RAG.

#### 6. Vòng đời Usage Record và ranh giới xóa dữ liệu

- Xóa Main Stage hoặc Conversation **không cascade delete Usage Record**. Các định danh nguồn hội thoại trong Usage Record chỉ là tham chiếu mềm, không tạo foreign key cascade làm mất lịch sử usage.
- Xóa Project phải dọn vật lý các Usage Record thuộc Project theo CF-DEC-017. Tác vụ cleanup được xác định theo `contextflow_project_id` và phải bao gồm cả usage của Background Job thuộc Project.
- Các bộ đếm hạn mức cấp tài khoản trong ADM-07 có vòng đời độc lập với Usage Record chi tiết. Xóa Usage Record không tự động xóa, reset hoặc làm sai lệch bộ đếm hạn mức tài khoản. Không thiết kế ADM-07 phụ thuộc vào việc giữ lại toàn bộ Usage Record chi tiết.
- CF-DEC-043 không tự quyết định chính sách xóa dữ liệu khi xóa User hoặc thời hạn lưu Usage Record ngoài các ranh giới đã được CF-DEC-015/017 xác định.

#### 7. Điều kiện tạo Usage Record và idempotency

- Chỉ tạo Usage Record chính thức khi Provider Call thực sự được dispatch từ AI Service tới Provider.
- Request bị Core Backend chặn cục bộ trước dispatch — ví dụ thiếu Credential, không đủ quyền, vượt giới hạn nội bộ hoặc validation thất bại — không tạo Usage Record Provider Call.
- Một Provider Call đã dispatch vẫn phải có Usage Record ngay cả khi Provider trả lỗi, stream bị ngắt hoặc Provider không cung cấp Token Usage; trong trường hợp thiếu usage phải ghi `PARTIAL` hoặc `UNAVAILABLE` theo dữ liệu thực tế, không bỏ bản ghi và không tự tạo số token.
- Mỗi lần retry thực hiện một Provider Call mới phải có `provider_call_id` mới và `attempt_number` riêng. `correlation_id` có thể được giữ chung để liên kết các lần thử thuộc cùng thao tác logic.
- Idempotency áp dụng theo `provider_call_id`: cùng một ID chỉ được tạo một Usage Record; telemetry/response đến lặp lại phải cập nhật hoặc hoàn tất cùng bản ghi, không tạo bản ghi trùng.
- A-11 phải chốt hợp đồng xác nhận dispatch giữa FastAPI và Core để phân biệt `NOT_DISPATCHED` với `DISPATCHED`, đồng thời xử lý trường hợp kết nối bị ngắt trước khi Core nhận được kết quả. Không được suy diễn rằng request bị timeout ở Core đồng nghĩa Provider chưa nhận request.

#### 8. Kiểm tra tính nhất quán

- **CF-DEC-015/016:** Xóa Main Stage/Conversation không xóa Usage Record; các tham chiếu nguồn được giữ mềm, không giữ nội dung hội thoại trong Usage Record.
- **CF-DEC-017:** Xóa Project vẫn dọn vật lý Usage Record thuộc Project theo chính sách đã xác nhận.
- **CF-DEC-021:** Spring Boot Worker tiếp tục sở hữu Outbox, retry, idempotency, Index Generation và kiểm tra trạng thái nguồn; CF-DEC-043 bổ sung attribution, không chuyển quyền sở hữu nghiệp vụ sang FastAPI.
- **CF-DEC-038:** Token Usage tiếp tục chỉ dựa trên metadata Provider thực tế; `provider_call_id`/`correlation_id` hỗ trợ liên kết telemetry, không thay thế Provider request ID.
- **CF-DEC-039:** Credential ownership/routing không đổi; snapshot Tier và Google Cloud Project reference bổ sung khả năng truy nguyên, không cho phép cross-fallback.
- **CF-DEC-044:** Effective Privacy Tier được tổng hợp ở quyết định riêng; CF-DEC-043 chỉ bảo toàn Tier của từng Provider Call.
- **ADM-07:** Bộ đếm hạn mức tài khoản độc lập với việc xóa Usage Record chi tiết.

#### 9. Dependency A-11 và đồng bộ tài liệu chuẩn

- **CF-OPEN-030D:** Bổ sung logical/physical metadata cho Attribution Context, Provider Call, Credential Tier Snapshot, Usage Status và các source reference nullable.
- **CF-OPEN-030G:** Chốt metadata logging/tracing tối thiểu; Core giữ định danh nghiệp vụ; FastAPI chỉ nhận `correlation_id` và `provider_call_id`; không ghi raw Prompt/Response, Credential hoặc Continuity Steps vào Usage/Audit ngoài nhu cầu đã được xác nhận.
- **CF-OPEN-031D:** Bảo toàn attribution cho `KB_CHUNK_EMBEDDING`, Knowledge Item/Chunk độc lập, batch và Index Generation rebuild; không yêu cầu Conversation/Turn ID khi không có nguồn hội thoại.
- **BranOS-00-0 / CF-SRS-V6 Rev 1.2:** `REQUIRED — PENDING`. Cần cập nhật mô hình dữ liệu Usage Record, Provider Call/Background Job, quy tắc xóa ở CF-DEC-015/017 và ADM-07; làm rõ User/Project/Conversation/Turn/Job attribution thuộc Core, data minimization khi gọi FastAPI và snapshot Tier theo từng Provider Call. Phiên bản này chưa tự sửa SRS.

#### 10. Tiêu chí chấp nhận

1.  Có thể truy nguyên Chat Usage theo User, Project, Conversation/Turn và Credential ở Core Backend.
2.  Có thể truy nguyên Embedding/Condensation Usage theo Project, Job, Knowledge Item/Chunk và Index Generation khi các định danh tương ứng tồn tại.
3.  FastAPI chỉ nhận `correlation_id` và `provider_call_id` trong metadata truy vết; không nhận User/Project/Conversation/Turn/Job ID để phục vụ attribution.
4.  `credential_tier` phản ánh Tier tại thời điểm dispatch và không thay đổi khi Tier hiện tại được cập nhật.
5.  `occurred_at` phản ánh thời điểm dispatch; `completed_at` tách biệt nếu được ghi.
6.  Xóa Main Stage/Conversation không xóa Usage Record; xóa Project dọn Usage Record thuộc Project; ADM-07 counter không bị xóa/reset theo Usage Record.
7.  `KB_CHUNK_EMBEDDING` được dùng thống nhất; tác vụ KB độc lập/batch rebuild cho phép Conversation/Turn ID NULL nhưng giữ Project/Job attribution.
8.  Request bị chặn trước dispatch không tạo Usage Record; mỗi Provider Call đã dispatch có một bản ghi; retry có ID và attempt riêng; duplicate telemetry không tạo bản ghi trùng.
9.  Thiếu Token Usage được đánh dấu `PARTIAL`/`UNAVAILABLE`, không suy đoán.

#### 11. Ranh giới quyết định

CF-DEC-043 chốt nguyên tắc nghiệp vụ và logical metadata cần thiết cho AI Usage Attribution. Quyết định này không khóa schema vật lý cuối cùng, partitioning, retention duration, quota số cụ thể, cơ chế billing/chargeback, thuật toán tổng hợp Effective Privacy Tier, hay giao thức dispatch acknowledgement/telemetry chi tiết. Các nội dung đó tiếp tục thuộc CF-DEC-044 (nếu đúng phạm vi), CF-OPEN-030D/030G/031D và thiết kế kỹ thuật A-11. Tại thời điểm xác nhận CF-DEC-043 trong V4.0.8, CF-DEC-040–042 và CF-DEC-044–047 vẫn `PROPOSED`; trong V4.1.0, các quyết định này đã được trợ lý lựa chọn theo ủy quyền và mang trạng thái `ASSISTANT-SELECTED`, chờ phê chuẩn.

**Ghi chú bảo toàn:** CF-DEC-043 đã được người dùng xác nhận trong V4.0.8 và không được mở lại trong lần hoàn tất này. Các quyết định 040/041/042/044/045/046/047 chỉ bổ sung ranh giới liên quan; không thay đổi Core ownership, data minimization, Usage Record lifecycle, `credential_tier` snapshot hoặc idempotency theo `provider_call_id` đã xác nhận.

---

### CF-DEC-044 — Effective Privacy Tier & Multi-Credential Disclosure

**Trạng thái:** `CONFIRMED`  
**Phương án được chọn:** B — Tính Effective Privacy Tier theo toàn bộ Provider Call và kiểm tra disclosure trước dispatch.  
**Ngày xác nhận:** 24/11/2026

#### 1. Ba phương án

| Phương án                     | Nội dung                                                               | Ưu điểm                                            | Hạn chế                                                          |
| ----------------------------- | ---------------------------------------------------------------------- | -------------------------------------------------- | ---------------------------------------------------------------- |
| A — Primary Credential Tier   | Chỉ xét tier của Credential dùng Chat Generation.                      | Ít dữ liệu tổng hợp.                               | Bỏ sót đường gửi dữ liệu của tác vụ Platform.                    |
| B — Strictest Effective Tier  | Xét mọi Call dự kiến trước dispatch và ghi nhận snapshot khi dispatch. | Hiển thị được rủi ro Free/Unknown ở cả tác vụ phụ. | Cần Core lập kế hoạch các Call trước khi gửi dữ liệu.            |
| C — Block Mixed-Tier Workflow | Buộc mọi Credential trong thao tác có cùng tier.                       | Quy tắc đơn giản.                                  | Hạn chế thiết kế User Credential và Platform Credential độc lập. |

**Lựa chọn:** B — Tính Effective Privacy Tier theo toàn bộ Provider Call và kiểm tra disclosure trước dispatch.

#### 2. Nội dung quyết định được lựa chọn

1. **Tier theo từng Call.** Chụp `credential_tier` tại dispatch theo CF-DEC-043. Thay đổi tier của Google Cloud Project không ghi đè dữ liệu lịch sử.
2. **Effective Privacy Tier.** Khi lập kế hoạch, tính tier trên mọi Provider Call dự kiến nhận dữ liệu trong thao tác. Với các Call đã dispatch, dùng các tier snapshot tương ứng để ghi nhận đường đi dữ liệu thực tế. Quy tắc tổng hợp:
   - `PAID` khi mọi Call liên quan đều `PAID`.
   - `FREE` khi có ít nhất một Call `FREE`.
   - `UNKNOWN` khi có ít nhất một Call `UNKNOWN` và không có Call `FREE`.
   - Thao tác kết thúc trước mọi Provider dispatch có trạng thái `NOT_DISPATCHED`. Tier dự kiến dùng để thông báo trước gửi, không được ghi nhận như tier của một Call đã xảy ra.

3. **Disclosure và mixed-tier.** `FREE` và `UNKNOWN` nhận cảnh báo tương đương Unpaid Services. Khi Chat dùng User Credential `PAID` nhưng Platform Credential là `FREE` hoặc `UNKNOWN`, UI vẫn phải hiển thị cảnh báo. UI nêu rõ Query Embedding, KB Chunk Embedding và các tác vụ Condensation dùng Platform Credential đi qua dịch vụ không trả phí hoặc chưa xác minh khi các tác vụ tương ứng được thực hiện. Hiển thị theo nhóm tác vụ và chủ sở hữu để User nhận biết dữ liệu nào được gửi.
4. **Pre-dispatch check.** Trước khi gửi dữ liệu, Core lập danh sách Provider Call dự kiến theo Task Type, phân giải cả User Credential và Platform Credential cần dùng, tính Effective Privacy Tier và kiểm tra disclosure/xác nhận cho toàn bộ thao tác. Kiểm tra này chỉ thực hiện ở bước pre-dispatch của thao tác, trước Provider Call đầu tiên.
5. **Thông tin hiển thị.** UI hiển thị Provider, nhóm tác vụ, Owner Scope (`PLATFORM`/`USER`), Google Cloud Project Tier và cảnh báo xử lý dữ liệu đối với Free/Unknown. API Key và metadata bí mật không xuất hiện trong UI.
6. **Acknowledgement.** Owner xác nhận disclosure hiện hành khi cấu hình/kích hoạt Credential. User được thông báo và xác nhận trước lần đầu thao tác của họ gửi dữ liệu qua Effective Privacy Tier `FREE`/`UNKNOWN`. Ghi nhận disclosure version, actor, Credential Version, Google Cloud Project reference, tier và thời điểm.
7. **Xác nhận lại.** Yêu cầu xác nhận lại ở pre-dispatch khi disclosure version, Credential Version, Project Tier hoặc phạm vi xử lý thay đổi đáng kể. Xác nhận hiện hành được tái sử dụng khi điều kiện đã xác nhận còn hiệu lực. UI vẫn hiển thị nhãn tier.
8. **Dữ liệu nhạy cảm.** Disclosure nêu rõ không gửi dữ liệu nhạy cảm, bí mật hoặc thông tin cá nhân qua Free/Unknown. ContextFlow không có DLP tự động. Acknowledgement ghi nhận việc User đã xem thông báo.
9. **Điều kiện theo khu vực trước phát hành công khai.** CF-OPEN-033 xác minh và ghi nhận các thị trường được phép, yêu cầu Paid Services cho EEA/Switzerland/UK và điều kiện chặn dispatch qua `FREE`/`UNKNOWN` tại các thị trường chịu yêu cầu đó. Thực thi điều kiện khu vực theo kết luận của CF-OPEN-033 trước public release. MVP nội bộ không có yêu cầu geolocation bắt buộc.
10. **`store=false`.** Tùy chọn này điều khiển lưu Interaction phía API. Điều khoản sử dụng dữ liệu Unpaid/Paid Services vẫn áp dụng theo tier.
11. **Gate phát hành.** CF-OPEN-033 vẫn `OPEN` và phải hoàn tất trước public release. Disclosure cấp sản phẩm không thay cho kết luận review BYOK.

#### 3. Rà soát tác động đến quyết định cũ

- **CF-DEC-037:** Free/Unknown disclosure và model fallback không đổi; tier được đánh giá theo Project gắn Credential, không theo chuỗi API Key.
- **CF-DEC-038:** Stateless `store=false` không được diễn giải thành opt-out dữ liệu.
- **CF-DEC-039.** Credential Resolver giữ Strict Credential Ownership. Core xét cả User và Platform Credential trước dispatch để xác định tier và disclosure.
- **CF-DEC-043:** Per-Call `credential_tier` vẫn là nguồn dữ liệu lịch sử; Effective Tier là giá trị tổng hợp cấp operation, không sửa ngược từng Usage Record.
- **CF-DEC-045:** Credential Service phải cung cấp Tier snapshot và Credential Version cho Core; không gửi bí mật trong disclosure.

#### 4. Nguồn tham chiếu và ranh giới

Tham chiếu chính sách dữ liệu từ V4.1.0 ghi nhận sự khác biệt giữa Unpaid Services và Paid Services, gồm việc sử dụng dữ liệu để cải thiện sản phẩm, xử lý bởi người đánh giá và mục đích lưu log. Xác minh điều khoản, phiên bản và phạm vi áp dụng tại CF-OPEN-033 trước public release.

Nguồn: [Gemini API Additional Terms of Service](https://ai.google.dev/gemini-api/terms), [Gemini API Pricing](https://ai.google.dev/gemini-api/docs/pricing).

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

Phê chuẩn phương án B với kiểm tra một lần trước dispatch, hiển thị rõ rủi ro mixed-tier và điều kiện khu vực theo gate CF-OPEN-033.

---

### CF-DEC-045 — Credential Service Boundary, Removal & Encryption-Key Rotation

**Trạng thái:** `CONFIRMED`  
**Phương án được chọn:** A — Core quản lý Credential, FastAPI sử dụng theo request. Envelope encryption có version và vòng đời phân biệt rotate với remove/revoke.  
**Ngày xác nhận:** 24/11/2026

#### 1. Ba phương án

| Phương án                          | Nội dung                                                                                                                 | Ưu điểm                                                                     | Hạn chế                                                                                               |
| ---------------------------------- | ------------------------------------------------------------------------------------------------------------------------ | --------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------- |
| A — Core-owned Credential Service  | Core lưu, mã hóa, xác thực, phân giải và quản lý vòng đời; chuyển secret qua internal HTTPS chỉ trong lần gọi cần thiết. | Phù hợp CF-DEC-039/043; một nguồn sự thật; không nhân đôi Credential Store. | Cần kiểm soát truyền secret và redaction ở service boundary.                                          |
| B — FastAPI-owned Credential Store | FastAPI lưu và tự chọn API Key theo Task Type.                                                                           | Gần Provider Adapter; giảm số lần Core truyền secret.                       | Vi phạm Core ownership và tạo hai nơi quản lý quyền/lifecycle; khó bảo đảm User/Platform isolation.   |
| C — Mandatory Vault/KMS            | Mọi Credential bắt buộc đi qua Vault/KMS chuyên dụng; FastAPI không bao giờ nhận raw key.                                | Có khả năng quản lý khóa tập trung mạnh hơn.                                | Thêm hạ tầng và vận hành không cần thiết cho V6; trái quyết định không bắt buộc Vault tại CF-DEC-039. |

**Lựa chọn:** A, với envelope encryption tối thiểu và key versioning. Vault không bắt buộc; KMS có thể được dùng làm implementation của Key Provider nhưng không phải dependency bắt buộc của V6.

#### 2. Nội dung quyết định được lựa chọn

1.  **Core là owner:** Core Backend là nguồn sự thật duy nhất của Credential record, Owner Scope, Credential Version, trạng thái, Tier snapshot, validation và removal. FastAPI không có bảng Credential hoặc resolver độc lập.
2.  **Quyền quản lý:** Administrator chỉ quản lý Platform Credential; User chỉ quản lý User Credential của chính họ. Không cho Admin đọc raw User Credential; không cho User đọc Platform Credential.
3.  **Dữ liệu Credential tối thiểu:** Core quản lý Credential ID, Owner Scope/Owner ID, version, trạng thái, Google Cloud Project reference không bí mật, tier khai báo/xác minh, encrypted secret, encrypted DEK, encryption key version và metadata thời điểm tạo/kiểm tra/thay thế.
4.  **Mã hóa khi lưu:** Dùng envelope encryption: secret được mã hóa bằng Data Encryption Key (DEK); DEK được bọc bằng Key-Encryption Key (KEK) nằm ngoài Database. Database chỉ giữ ciphertext, wrapped DEK và key version. KEK không được ghi vào DB, log, Export hoặc Prompt.
5.  **Key rotation:** Khi thay KEK, tạo key version mới và re-wrap DEK; giữ key version cũ chỉ trong thời gian chuyển đổi cần thiết. Chỉ kết thúc rotation khi mọi Credential còn hoạt động có thể giải mã bằng key version mới. Nếu không giải mã/rewrap được, Credential chuyển trạng thái blocked; không âm thầm coi khóa còn hợp lệ.
6.  **Không bắt buộc Vault:** V6 không yêu cầu Vault. Key Provider có thể lấy KEK từ secret cấu hình môi trường triển khai; triển khai thực tế có thể thay bằng KMS mà không đổi nghiệp vụ Credential.
7.  **Ranh giới Core → FastAPI:** Core xác thực Owner Scope, Task Type, trạng thái Credential, Tier và quyền sử dụng trước dispatch. Khi Provider Call cần thực hiện tại FastAPI, Core chỉ truyền secret tạm thời qua internal HTTPS có xác thực service identity. FastAPI chỉ giữ secret trong request-scoped memory; không ghi DB, cache, log, tracing, exception payload hoặc response gửi Client.
8.  **Không lộ secret:** Frontend chỉ nhận trạng thái có/không, nhãn đã che và metadata không bí mật. Không trả API Key nguyên văn sau khi lưu; không ghi raw key hoặc fingerprint có thể đảo ngược.
9.  **Thay thế Credential.** Validate Credential mới trước. Sau validation thành công, kích hoạt Credential Version mới và đánh dấu version cũ `ROTATED`. Chỉ version mới nhận dispatch mới. Áp dụng CF-DEC-041 về epoch khi xoay khóa hợp lệ.
10. **Xóa hoặc thu hồi Credential.** Khi Owner remove, Core đánh dấu `REMOVED`, chặn ngay dispatch mới, vô hiệu hóa chain phụ thuộc và xóa ciphertext/wrapped DEK theo quy trình dữ liệu. Khi xác định Credential đã bị thu hồi, Core ghi `REVOKED`, chặn sử dụng và vô hiệu hóa chain phụ thuộc. Remove trong ContextFlow không thu hồi API Key tại Google. Owner thực hiện thu hồi khóa tại Google AI Studio/Google Cloud.
11. **Kết quả đến muộn.** Từ chối kết quả nếu Credential đã `REMOVED`/`REVOKED`, Project `DELETING` hoặc nguồn mất hiệu lực. Nếu version chỉ `ROTATED` hợp lệ, vẫn chấp nhận kết quả request đã dispatch trước khi xoay khi quyền, trạng thái nguồn, request/epoch và Index Generation (nếu áp dụng) vẫn hợp lệ. Giữ attribution theo version ở thời điểm dispatch tại CF-DEC-043. Kết quả cũ không được append vào một epoch khác.

#### 3. Rà soát tác động đến quyết định cũ

- **CF-DEC-004/039:** Không đổi hai nhóm Platform/User Credential, Task Model Registry, Credential Resolver hoặc strict no-cross-fallback.
- **CF-DEC-038:** Client Factory theo request tiếp tục được dùng; không dùng global client cố định gắn một key cho nhiều Owner Scope.
- **CF-DEC-040/041.** Remove/revoke vô hiệu hóa chain phụ thuộc. Xoay khóa hợp lệ giữ epoch khi Provider/API/model/cấu hình còn tương thích, trừ ngoại lệ signatures đã được PoC chứng minh.
- **CF-DEC-043:** Core tiếp tục sở hữu Attribution Context/Usage Record; metadata chỉ lưu ID/version/owner/tier, không lưu secret.
- **CF-DEC-044:** Tier disclosure dùng snapshot và Project reference không bí mật.

#### 4. Ranh giới và dependency

CF-DEC-045 không bắt buộc Vault, không quy định thuật toán mã hóa hoặc nhà cung cấp KMS cụ thể, không tạo Credential Pool và không mở rộng quyền Admin/User. A-11/implementation phải chốt thư viện mã hóa, migration, key versioning, service-to-service authentication và xử lý secret trong memory phù hợp stack thực tế.

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

Phê chuẩn phương án A sau khi tách xóa/thu hồi khỏi xoay Credential hợp lệ và quy định cách chấp nhận kết quả đã dispatch.

---

### CF-DEC-046 — Retrieval Degradation Signal Propagation

**Trạng thái:** `CONFIRMED`  
**Phương án được chọn:** C — Đưa tín hiệu suy giảm có cấu trúc vào Prompt E và UI.  
**Ngày xác nhận:** 24/11/2026

#### 1. Ba phương án

| Phương án              | Nội dung                                                                                            | Ưu điểm                                                                           | Hạn chế                                                                                            |
| ---------------------- | --------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------- |
| A — Silent Fallback    | Khi một nhánh retrieval lỗi, tiếp tục với nhánh còn lại mà không báo trạng thái.                    | UI đơn giản, chat ít bị gián đoạn.                                                | AI và User có thể tưởng đã chạy Hybrid Retrieval đầy đủ; dễ kết luận sai rằng không có bằng chứng. |
| B — UI-only Warning    | Hiển thị cảnh báo cho User nhưng không đưa trạng thái vào Prompt.                                   | User biết có lỗi; ít thay đổi Prompt.                                             | AI không biết nguồn nào thiếu, có thể trả lời như thể retrieval đầy đủ.                            |
| C — Prompt + UI Signal | Core truyền trạng thái có cấu trúc cho Prompt E và UI; Evidence Sufficiency quyết định mức trả lời. | Nhất quán giữa hệ thống và người dùng; không nhầm kết quả rỗng với lỗi truy xuất. | Cần chuẩn hóa trạng thái/reason và nguồn lỗi.                                                      |

**Lựa chọn:** C. Đây là phương án duy nhất vừa bảo đảm User được thông báo vừa ngăn AI suy diễn quá mức từ một truy vấn bị lỗi.

#### 2. Nội dung quyết định được lựa chọn

1.  **Trạng thái tổng:** Mỗi lần retrieval có `COMPLETE`, `PARTIAL` hoặc `UNAVAILABLE`. Đây là trạng thái vận hành của lần truy xuất, không phải trạng thái nội dung tri thức.
2.  **Trạng thái theo component:** Ghi nhận component nào đã chạy/thất bại (`VECTOR_SEARCH`, `FULL_TEXT_SEARCH`, `EXACT_LOOKUP`, `SOURCE_OF_TRUTH_LOOKUP` nếu được gọi), reason code và thông tin generation/freshness cần thiết. Không dùng một cờ Boolean chung để che mất nguồn lỗi.
3.  **Vector Search thất bại:** Nếu Query Embedding/Vector Search không khả dụng, tiếp tục Full-Text Search và Exact Lookup khi đủ điều kiện; kết quả là `PARTIAL`, không tuyên bố Hybrid Retrieval đầy đủ.
4.  **Full-Text Search thất bại:** Nếu Vector Search còn chạy, tiếp tục với kết quả còn lại nhưng đánh dấu `PARTIAL`.
5.  **Tất cả component bắt buộc thất bại:** Đánh dấu `UNAVAILABLE`; không diễn giải “không tìm thấy” hoặc “không có quyết định” từ một lần truy xuất không thực hiện được.
6.  **Exact Lookup:** Chỉ là component bắt buộc khi Intent/term detection kích hoạt theo CF-DEC-023/028. Nếu không được kích hoạt, trạng thái không được tính là lỗi.
7.  **Kết quả rỗng và độ đầy đủ của index.** Truy vấn chạy thành công với zero candidate là kết quả hợp lệ. Chậm đồng bộ Outbox bình thường ngay sau khi lưu Turn không gắn cờ `PARTIAL` do thiếu index vì Turn mới đã có trong Active Conversation History. Chỉ phản ánh `PARTIAL` do thiếu index khi phạm vi truy xuất bị ảnh hưởng bởi Job Embedding `CONFIGURATION_BLOCKED`, `HARD_QUOTA_BLOCKED` hoặc `FAILED`, hoặc trong đợt full index rebuild. Các tín hiệu lỗi truy xuất tại mục 3–6 có điều kiện riêng.
8.  **SoT tách biệt:** Trạng thái truy xuất SoT phải được phân biệt với Project KB. Nếu SoT lookup lỗi, không được suy luận rằng Project chưa có quyết định hiện hành; không dùng KB thay SoT để xác nhận quyết định.
9.  **Prompt E:** Structured Context Package phải đưa trạng thái retrieval và component failure vào Prompt E. Prompt phải phân biệt “không có candidate” với “component không chạy”, không khẳng định đã kiểm tra nguồn không khả dụng và tuân Evidence Sufficiency theo CF-DEC-027.
10. **UI:** Hiển thị cảnh báo ngắn gọn khi `PARTIAL`/`UNAVAILABLE`, nêu phạm vi ảnh hưởng ở mức người dùng hiểu được. Không lộ API Key, raw Provider error, internal stack trace hoặc bí mật.
11. **Không fail toàn bộ Chat mặc định:** Chat có thể tiếp tục với nguồn còn lại; nếu Evidence Sufficiency không đạt, phản hồi phải nêu thiếu căn cứ, hỏi lại hoặc từ chối kết luận theo CF-DEC-027.

#### 3. Rà soát tác động đến quyết định cũ

- **CF-DEC-023:** Vector và Full-Text vẫn chạy song song trong điều kiện bình thường; chỉ chuyển degraded khi một component thật sự không khả dụng.
- **CF-DEC-024/025:** Candidate limits, RRF, Exact Lookup và Final Ranker không đổi.
- **CF-DEC-026/027:** SoT giữ thẩm quyền; Evidence Sufficiency đánh giá căn cứ còn lại và không được nhầm lỗi với kết quả rỗng.
- **CF-DEC-028/036:** Intent Context và Prompt E nhận signal; không gọi thêm LLM chỉ để phân loại lỗi retrieval.
- **CF-DEC-039/043:** Query Embedding dùng Platform Credential; Usage Record ghi Provider Call thực tế, không lưu raw error/payload.
- **CF-DEC-042.** Tách lỗi query-time khỏi Bảng trạng thái Job Embedding. Chậm Outbox sau Turn mới không tự gây PARTIAL. Thiếu index do blocked/failed/full rebuild được phản ánh theo mục 7.

#### 4. Ranh giới và dependency

CF-DEC-046 không đặt ngưỡng relevance mới, không thay đổi RRF/Final Ranker và không khóa UI wording cuối cùng. A-11 cụ thể hóa schema trạng thái, mapping reason code và component state. CF-OPEN-030G ghi metadata tối thiểu, không lưu raw prompt/response chỉ để audit.

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

Phê chuẩn phương án C sau khi giới hạn tín hiệu thiếu index vào các trạng thái Job được chỉ định hoặc full index rebuild.

---

### CF-DEC-047 — Sub-Branch Cherry-pick/Condense & Auxiliary AI Task Mapping

**Trạng thái:** `CONFIRMED`  
**Phương án được chọn:** B — Cherry-pick nguyên văn không gọi AI. AI Condense và các tác vụ Chapter dùng Platform Credential, Interactions API và Task Model Registry.  
**Ngày xác nhận:** 24/11/2026

#### 1. Ba phương án

| Phương án                              | Nội dung                                                                                    | Ưu điểm                                             | Hạn chế                                                    |
| -------------------------------------- | ------------------------------------------------------------------------------------------- | --------------------------------------------------- | ---------------------------------------------------------- |
| A — User Credential                    | Dùng User Credential cho AI Condense của Sub-Branch.                                        | User tự cấp khóa cho tác vụ.                        | Trái phạm vi Chat-only của User Credential.                |
| B — Platform Credential, Explicit Task | Tách Cherry-pick nguyên văn, AI Condense và tác vụ Chapter. Ánh xạ riêng các tác vụ gọi AI. | Đúng Credential ownership và truy nguyên Job/Usage. | Cần Platform Credential khả dụng cho tác vụ AI.            |
| C — Shared Generic Condense Task       | Dùng một Task Type cho các luồng Condense.                                                  | Ít Task Type.                                       | Khó tách quyền, disclosure, model và vòng đời theo tác vụ. |

**Lựa chọn:** B — Cherry-pick nguyên văn không gọi AI. AI Condense và các tác vụ Chapter dùng Platform Credential, Interactions API và Task Model Registry.

#### 2. Nội dung quyết định được lựa chọn

1. **Cherry-pick nguyên văn.** User chọn nội dung từ Sub-Branch và giữ nguyên văn trong thao tác sao chép/trích dẫn. Thao tác này không gọi AI. Nếu User muốn Promote đoạn nguyên văn thành mục KB độc lập, áp dụng xác nhận riêng và kiểm tra quyền theo CF-DEC-035.
2. **AI Condense.** User chủ động yêu cầu cô đọng phần đã chọn (`SUB_BRANCH_CHERRY_PICK_CONDENSE`) hoặc toàn bộ Sub-Branch (`SUB_BRANCH_CONDENSE_ALL`). Với phần chọn, chỉ gửi message/Turn thuộc phạm vi đó. Hai tác vụ dùng Platform Credential, Gemini Interactions API và Task Model Registry.
3. **Model.** Task Model Registry dùng cấu hình theo Task Type, mặc định `gemini-3.8-flash` theo CF-DEC-037 khi Administrator chưa cấu hình model khác được phép. Chat Main/Sub-Branch tiếp tục dùng User Credential theo CF-DEC-039.
4. **Xác nhận nội dung.** AI tạo bản dự thảo `Condensed Context Note`. User xem, có thể sửa và xác nhận bản cuối. Chỉ lưu bản đã xác nhận.
5. **Lưu và truy xuất `Condensed Context Note`.** Sau xác nhận, lưu Note thành một Knowledge Item độc lập trong Project Knowledge Base. Main và Sub-Branch cùng truy xuất mục này qua Hybrid Retrieval theo quyền và trạng thái nguồn.
6. **Living Outline & Chapter (USR-11).** `CHAPTER_TOPIC_DETECTION` và `CHAPTER_SUMMARY_GENERATION` đều dùng Platform Credential, Gemini Interactions API và Task Model Registry. Khi Context Compiler dùng Chapter Summary để rút gọn lịch sử gửi Chat, áp dụng CF-DEC-048.
7. **Credential không khả dụng.** Nếu Platform Credential thiếu, sai hoặc bị chặn, tác vụ AI báo trạng thái lỗi tương ứng. Không fallback sang User Credential và không tạo Note hoặc Chapter Summary giả.
8. **Usage.** Mỗi Provider Call phát sinh tuân CF-DEC-043. Core ghi đúng Task Type, tham chiếu nguồn Branch/Turn/Chapter phù hợp, Job ID nếu có và Provider Call ID. Cherry-pick nguyên văn không tạo Provider Usage Record.
9. **Ranh giới Project KB.** Quote Block từ Sub-Branch chưa gộp tiếp tục bị loại khỏi lập chỉ mục tự động theo CF-DEC-035. Chỉ nội dung được Promote hoặc Note do User xác nhận đi vào Project KB theo luồng tương ứng.

#### 3. Rà soát tác động đến quyết định cũ

- **CF-DEC-035.** Quote từ Sub-Branch chưa gộp không auto-index. Promote nguyên văn có xác nhận riêng. Note đã xác nhận là Knowledge Item độc lập.
- **CF-DEC-037/038.** AI Condense và Chapter dùng Interactions API với model theo Task Type. Chat streaming và native step replay giữ phạm vi đã xác nhận.
- **CF-DEC-039.** Platform Credential dùng cho AI Condense và Chapter. User Credential chỉ dùng Chat. Cherry-pick nguyên văn không cần Credential.
- **CF-DEC-043:** Attribution của tác vụ Branch Condense được Core sở hữu; FastAPI chỉ nhận metadata tối thiểu và Credential tạm thời theo CF-DEC-045.
- **CF-DEC-048.** Tái sử dụng Chapter Summary trong Chat theo điều kiện CF-DEC-048. Context Condensation được hoãn sau V6.

#### 4. Ranh giới và dependency

CF-DEC-047 chốt Task Type, Credential routing và luồng xác nhận. Schema Note/Chapter, UI chi tiết, thuật toán tạo summary và lập chỉ mục thuộc A-11/CF-OPEN-031.

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

Phê chuẩn phương án B cho AI Condense, xác nhận luồng Cherry-pick nguyên văn, lưu Note vào Project KB và ánh xạ hai tác vụ Chapter của USR-11.

---

### 14.2. Bốn quyết định xử lý CF-OPEN-030C/032/005/007

CF-DEC-048–051 lần lượt giải quyết CF-OPEN-030C, CF-OPEN-032, CF-OPEN-005 và CF-OPEN-007.

### CF-DEC-048 — Controlled Context Condensation & Chapter Summary Policy

**Giải quyết:** `CF-OPEN-030C`  
**Trạng thái:** `CONFIRMED`  
**Phương án được chọn:** A — Hoãn Context Condensation sau V6. Áp dụng cắt giảm lịch sử xác định và tái sử dụng Chapter Summary theo điều kiện.  
**Ngày xác nhận:** 24/11/2026

#### 1. Ba phương án

| Phương án                            | Nội dung                                                                                                   | Ưu điểm                                                                | Hạn chế                                                       |
| ------------------------------------ | ---------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------- | ------------------------------------------------------------- |
| A — Defer Context Condensation       | Hoãn sau V6. Giữ nguyên tham chiếu, cắt giảm History xác định và tái sử dụng Chapter Summary có điều kiện. | Tránh thêm Provider Call, quota Platform và luồng xác nhận giữa phiên. | User có thể cần thu hẹp tham chiếu hoặc Rollover.             |
| B — Silent Auto-Condense             | Tự gọi AI nén context khi vượt ngân sách.                                                                  | Luồng gửi ít gián đoạn.                                                | Có thể làm mất nội dung tham chiếu hoặc chi tiết quan trọng.  |
| C — User-approved On-demand Condense | Phương án V4.1.0, tạo bản cô đọng tạm theo yêu cầu và xác nhận của User.                                   | User được xem bản nháp.                                                | Phát sinh Provider Call, quota Platform và hai bước xác nhận. |

**Lựa chọn:** A — Hoãn Context Condensation sau V6. Áp dụng cắt giảm lịch sử xác định và tái sử dụng Chapter Summary theo điều kiện.

#### 2. Nội dung quyết định được lựa chọn

1. **Chính sách V6.** Context Condensation có trạng thái `DEFERRED — Post-V6`. Trong V6, luồng gửi Chat không gọi AI nén ngữ cảnh tự động hoặc theo yêu cầu giữa phiên.
2. **Vượt ngân sách do `@Main` hoặc Quote.** Nếu không thể gửi nguyên vẹn `@Main` đã phân giải hoặc Quote bắt buộc trong ngân sách, chặn gửi và yêu cầu User thu hẹp phạm vi `@Main` hoặc gỡ bớt Quote. Không cắt ngầm, bỏ tham chiếu hoặc thay thế bằng bản tóm tắt theo CF-DEC-033/034.
3. **Vượt ngân sách do lịch sử dài.** Khi tham chiếu tường minh vẫn vừa ngân sách nhưng lịch sử hội thoại vượt phần dành cho History, áp dụng lựa chọn/cắt giảm xác định theo thứ tự ưu tiên A-11 và CF-DEC-031. UI hiển thị gợi ý Rollover theo USR-10/USR-13. Ngưỡng và ngân sách cụ thể thuộc CF-OPEN-030A/030B.
4. **Chapter Summary (USR-11).** Context Compiler chỉ được tái sử dụng Chapter Summary đã lưu và đã được User xem/duyệt hoặc tự chỉnh sửa. Chapter phải thuộc **Main tổ tiên**, nằm ngoài **Active Window**, và ngân sách History không đủ chứa nguyên văn Chapter đó. Gắn nhãn `CHAPTER_SUMMARY` và giữ nguồn gốc của Chapter. Không dùng summary để thay thế Active Window, SoT, `@Main` hoặc Quote. Luồng gửi Chat không gọi Gemini tạo Chapter Summary đột xuất.
5. **Ranh giới với các tác vụ AI khác.** Main Stage/Conversation Condensation trong quy trình xóa và AI Condense của Sub-Branch tại CF-DEC-047 tiếp tục theo phạm vi riêng. Tác vụ Living Outline/Chapter theo USR-11 và CF-DEC-047 tạo Chapter Summary theo luồng chức năng của Chapter.

#### 3. Rà soát tác động đến quyết định cũ

- **CF-DEC-031/033/034/036.** Chọn lịch sử xác định theo tuyến Main tổ tiên. Giữ toàn vẹn `@Main` và Quote, Prompt A–E, Source of Truth và Evidence Sufficiency.
- **CF-DEC-037/038/039/043/044.** V6 không dispatch Provider Call để nén context giữa phiên Chat. Các tác vụ AI trong phạm vi V6 tiếp tục theo Task Model Registry, Credential routing, Usage Attribution và disclosure.
- **CF-DEC-047.** Tách AI Condense Sub-Branch và Living Outline/Chapter khỏi việc rút gọn package trong lúc gửi Chat. Chỉ dùng Chapter Summary đã lưu nếu đáp ứng mục 4.
- **USR-10/USR-13 và CF-DEC-050.** Khi cần Rollover do ngân sách History, Core chuyển gợi ý tới UI theo hợp đồng SSE.

#### 4. Ranh giới và dependency

CF-DEC-048 giải quyết chính sách CF-OPEN-030C. Ngân sách Token, phân bổ theo nguồn, thứ tự cắt giảm, serialization và schema nằm ở CF-OPEN-030A/B/D/E/G. A-11 kiểm chứng các tham số phụ thuộc Provider qua PoC Gate.

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

V4.1.0 chọn phương án C. Người dùng phê chuẩn phương án A trong V4.1.1, cùng quy tắc Chapter Summary đã lưu, chặn tham chiếu vượt ngân sách và gợi ý Rollover.

---

### CF-DEC-049 — Main Stage Deletion Failure & Cancellation

**Giải quyết:** `CF-OPEN-032`  
**Trạng thái:** `CONFIRMED`  
**Phương án được chọn:** B — ABORT/UNLOCK khi lỗi, từ chối hoặc hủy. SKIP có cảnh báo là lựa chọn riêng do User chủ động.  
**Ngày xác nhận:** 24/11/2026

#### 1. Ba phương án

| Phương án                              | Nội dung                                                                                 | Ưu điểm                                         | Hạn chế                                                       |
| -------------------------------------- | ---------------------------------------------------------------------------------------- | ----------------------------------------------- | ------------------------------------------------------------- |
| A — Skip Failed and Continue           | Tiếp tục xóa sau khi bước bảo toàn thất bại.                                             | Có thể hoàn tất xóa khi AI Job lỗi.             | Có thể bỏ qua tri thức ngoài ý muốn nếu thiếu lựa chọn riêng. |
| B — Abort/Unlock with Explicit SKIP    | Abort/unlock khi lỗi, từ chối hoặc hủy. User có thể chọn SKIP có cảnh báo ở luồng riêng. | Giữ nguồn khi lỗi và vẫn cho phép chủ động xóa. | Cần bảo toàn trạng thái trước khóa và ghi nhận lựa chọn SKIP. |
| C — Delete Original after Partial Save | Cho qua các đơn vị lỗi khi đã lưu được một phần.                                         | Giảm thời gian chờ.                             | Không bảo đảm User đã chấp nhận mất phần còn lại.             |

**Lựa chọn:** B — ABORT/UNLOCK khi lỗi, từ chối hoặc hủy. SKIP có cảnh báo là lựa chọn riêng do User chủ động.

#### 2. Nội dung quyết định được lựa chọn

1. **Khóa xử lý.** Khi bắt đầu, Core ghi lại trạng thái trước đó (`ACTIVE` hoặc `LOCKED_READONLY`) và khóa Main Stage ở chế độ chỉ đọc trong lúc xử lý.
2. **Luồng bảo toàn tri thức.** AI đề xuất các đơn vị tri thức. User xem, chỉnh sửa và xác nhận từng đơn vị cần giữ. Core lưu các đơn vị đã xác nhận thành Knowledge Item độc lập.
3. **ABORT/UNLOCK.** Khi AI Job lỗi bất ngờ, tri thức bắt buộc không lưu được, User từ chối bản cô đọng hoặc bấm Hủy trước xác nhận cuối, chuyển quy trình sang `ABORTED` hoặc `CANCELLED`, nhả khóa xử lý và khôi phục chính xác trạng thái trước đó (`ACTIVE` hoặc `LOCKED_READONLY`). Giữ nguyên dữ liệu nguồn và chưa xóa mềm mục KB gốc.
4. **Tri thức đã lưu.** Các Knowledge Item độc lập đã được User xác nhận và lưu thành công vẫn tồn tại sau abort/cancel. Retry idempotent theo nguồn, phiên bản và thao tác đích để tránh tạo trùng.
5. **SKIP do User chủ động.** User có thể chọn `SKIP` bước cô đọng và bảo toàn tri thức khi xóa Main Stage độc lập, kể cả khi Platform Credential hết quota ngày. Có thể chọn khi bắt đầu hoặc khi mở lại quy trình sau abort. UI phải cảnh báo rõ rằng nội dung nguồn chưa được cô đọng/lưu sẽ mất khi xóa. Chỉ tiếp tục sau khi User chấp nhận cảnh báo và xác nhận xóa cuối. Lỗi hoặc từ chối bản cô đọng không tự kích hoạt `SKIP`.
6. **Xác nhận cuối.** Luồng thông thường chỉ tới bước xác nhận cuối khi mọi đơn vị bắt buộc đã được xác nhận và lưu thành công. Luồng `SKIP` chỉ tới bước này sau lựa chọn có cảnh báo của User. Sau xác nhận xóa cuối, Core xóa mềm mục KB gốc và xóa Main Stage theo CF-DEC-010/013 trong phạm vi được CF-DEC-049 bổ sung.
7. **Sau khi xóa.** Purge Provider Continuity Payload và Provider steps của AI Job cô đọng gắn với nguồn theo CF-DEC-041. Quote snapshot độc lập, KB Item đã lưu và SoT tiếp tục theo CF-DEC-015/034/035.
8. **Kết quả đến muộn.** Loại kết quả AI đến sau abort/cancel hoặc khi nguồn mất hiệu lực. Kết quả đến muộn không được mở lại quy trình hoặc kích hoạt xóa.

#### 3. Rà soát tác động đến quyết định cũ

- **CF-DEC-010/013.** Luồng thông thường lưu tri thức độc lập trước khi xóa mềm KB gốc. SKIP có cảnh báo tại CF-DEC-049 cho phép User chủ động bỏ qua bước bảo toàn trước xác nhận cuối.
- **CF-DEC-016.** Xóa Conversation nhiều Main Stage tiếp tục có retry/skip theo CF-DEC-016. CF-DEC-049 xử lý xóa độc lập một Main Stage.
- **CF-DEC-015/017:** Tombstone và Project deletion không đổi.
- **CF-DEC-021/043:** Job/Outbox và Usage Record tuân idempotency/lifecycle cũ; xóa nội dung không làm mất usage hợp lệ.
- **CF-DEC-041.** Purge continuity và steps của AI Job cô đọng sau xác nhận xóa cuối. Abort giữ chain còn hợp lệ.

#### 4. Ranh giới và dependency

CF-DEC-049 không thay đổi UI chi tiết, số lần retry hoặc cấu trúc AI Job. Các trạng thái kỹ thuật và idempotency key được cụ thể hóa trong A-11/implementation. CF-OPEN-032 được giải quyết ở mức hành vi nghiệp vụ.

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

Phê chuẩn phương án B có bổ sung SKIP do User chủ động. Bản xác nhận áp dụng cho luồng xóa Main Stage độc lập và yêu cầu khôi phục đúng trạng thái khi abort/cancel.

---

### CF-DEC-050 — Public Chat Request & SSE Contract

**Giải quyết:** `CF-OPEN-005`  
**Trạng thái:** `CONFIRMED`  
**Phương án được chọn:** B — Tạo AI request idempotent, đọc SSE theo Request ID và nối lại bằng cursor trong thời gian lưu sự kiện.  
**Ngày xác nhận:** 24/11/2026

#### 1. Ba phương án

| Phương án                    | Nội dung                                                                                                            | Ưu điểm                                                          | Hạn chế                                                                                                       |
| ---------------------------- | ------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------- |
| A — Single POST Streaming    | Một POST trả trực tiếp `text/event-stream`; client nhận token ngay.                                                 | Ít endpoint, luồng đơn giản.                                     | Khó resume sau disconnect; khó phân biệt request đã chạy nhưng response mất; cần thêm cơ chế chống duplicate. |
| B — Create Request + GET SSE | POST tạo request/idempotency record; GET stream sự kiện theo Request ID và event cursor; có status/cancel endpoint. | Dễ resume, idempotent, tách lifecycle request khỏi kết nối mạng. | Thêm một lượt HTTP và cần lưu event sequence trong thời gian request.                                         |
| C — WebSocket                | Duy trì kết nối hai chiều cho Chat và cancel.                                                                       | Hỗ trợ tương tác hai chiều.                                      | Phức tạp hơn yêu cầu V6; không tận dụng SSE đã nêu trong SRS; thêm quản lý kết nối lâu dài.                   |

**Lựa chọn:** B. Phương án này giữ SSE nhưng xử lý reconnect, retry và idempotency rõ ràng hơn; không cần WebSocket cho V6.

#### 2. Nội dung quyết định được lựa chọn

1.  **Create request:** Client gọi `POST /api/v1/ai/chat-requests` với `Idempotency-Key` và payload gồm Project, Conversation, Main Stage, Branch nếu có, prompt và explicit references hợp lệ. Core xác thực quyền sở hữu/phạm vi trước khi chấp nhận.
2.  **Accepted response:** Nếu hợp lệ, Core tạo `request_id`, lưu trạng thái ban đầu trước khi dispatch Provider và trả `202 Accepted` với `requestId`, `status`, `eventsUrl`, `statusUrl` và `cancelUrl`.
3.  **SSE stream:** Client gọi `GET /api/v1/ai/requests/{requestId}/events` với xác thực hiện hành và `Last-Event-ID`/cursor để nhận hoặc tiếp tục luồng `text/event-stream`.
4.  **Event sequence:** Mỗi event có ID tăng dần trong phạm vi request. Các event nghiệp vụ tối thiểu:
    - `request.accepted`: request được Core chấp nhận, kèm request/turn reference.
    - `assistant.started`: Core đã chuẩn bị ngữ cảnh và bắt đầu sinh phản hồi. Payload có `effective_privacy_tier` theo CF-DEC-044 cho thao tác và `rollover_suggested` theo CF-DEC-048/USR-13.
    - `assistant.delta`: phần văn bản hiển thị mới; chỉ chứa text đã chuẩn hóa.
    - `retrieval.degraded`: trạng thái suy giảm theo CF-DEC-046, nếu có.
    - `assistant.completed`: phản hồi hoàn tất và đã lưu. Payload có message/turn/version ID, finish reason, usage status nếu có và `effective_privacy_tier` tổng hợp từ các Call đã dispatch.
    - `request.failed`: mã lỗi ứng dụng, thông điệp an toàn, retryability và request ID.
    - `request.cancelled`: request đã bị hủy ở cấp ứng dụng.
5.  **Không phát Provider internals:** Không phát `thought`, raw provider steps, function-call payload nội bộ, API Key, raw Provider error, stack trace hoặc Prompt Audit qua SSE. Native step chỉ lưu ở continuity store theo CF-DEC-040.
6.  **Status endpoint:** `GET /api/v1/ai/requests/{requestId}` trả trạng thái hiện tại, Turn/Message nếu đã tạo và thông tin lỗi an toàn.
7.  **Hủy kênh Core Backend ↔ FastAPI.** Các nguyên nhân hủy là User gọi `POST /api/v1/ai/requests/{requestId}/cancel`, Project chuyển `DELETING` hoặc User Credential bị `REMOVED`. Core vô hiệu hóa request và đóng kênh nội bộ nếu còn mở. FastAPI hủy coroutine cục bộ, dừng internal event và đóng upstream stream theo CF-DEC-038 mục 9. Core loại kết quả đến muộn theo CF-DEC-038/041/045. Hủy tính toán phía Provider là best-effort.
8.  **Ngắt SSE Browser ↔ Core Backend.** Browser ngắt SSE không tự hủy AI request hoặc kênh Core ↔ FastAPI. Client dùng Request ID và `Last-Event-ID`/cursor để kết nối lại trong thời gian Core còn giữ phiên/sự kiện.
9.  **Idempotency:** Cùng `Idempotency-Key` và cùng payload trong cùng User scope trả lại request hiện có, không tạo Turn/Provider Call trùng. Cùng key nhưng payload khác trả `409 Conflict`. Mỗi Provider Call thực tế vẫn có `provider_call_id` riêng theo CF-DEC-043.
10. **Error contract:** Lỗi trước khi request được tạo trả HTTP 4xx/5xx với error object chuẩn. Lỗi sau khi accepted được phát qua `request.failed`. Error code là mã ứng dụng ổn định; Provider-specific code chỉ được ánh xạ nội bộ và không lộ raw response.
11. **Authentication/authorization:** Core kiểm tra User, Project, Conversation, Main Stage, Branch và Reference; không tin ID từ Client như bằng chứng quyền sở hữu. SSE GET cũng phải kiểm tra cùng quyền.
12. **Usage:** Usage cuối cùng được gắn với request/Provider Call theo CF-DEC-043; nếu Provider không trả đủ token metadata, giữ `PARTIAL`/`UNAVAILABLE`, không suy đoán.

#### 3. Rà soát tác động đến quyết định cũ

- **CF-DEC-036:** Prompt A–E không đổi; API chỉ đóng gói request và kết quả.
- **CF-DEC-038.** Provider Adapter phát internal event qua Core ↔ FastAPI. CF-DEC-050 quy định hợp đồng công khai và các nguyên nhân Core đóng kênh nội bộ tại mục 7.
- **CF-DEC-040/041:** Raw continuity steps không phát ra UI; event/result đến muộn phải qua epoch/state check.
- **CF-DEC-043:** Idempotency Key của logical request khác `provider_call_id` của từng Provider Call; không nhập hai định danh làm một.
- **CF-DEC-046:** `retrieval.degraded` chuyển signal đã chuẩn hóa tới UI và không tiết lộ bí mật.

#### 4. Ranh giới và dependency

CF-DEC-050 giải quyết CF-OPEN-005 ở mức hợp đồng logic. A-11 chốt DTO, schema event store, thời gian giữ event và phương thức xác thực. `EventSource` mặc định của trình duyệt không gửi được header `Authorization: Bearer`. Với Bearer header, triển khai dùng `fetch` streaming. Nếu chọn `EventSource`, dùng cơ chế xác thực phiên/cookie tương thích.

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

Phê chuẩn phương án B sau khi tách hai tầng kết nối, bổ sung effective privacy tier và tín hiệu Rollover, đồng thời ghi nhận lựa chọn xác thực SSE thuộc A-11.

---

### CF-DEC-051 — Project KB & Source of Truth Export Contract

**Giải quyết:** `CF-OPEN-007`  
**Trạng thái:** `CONFIRMED`  
**Phương án được chọn:** C — Xuất Markdown và JSON, với Project KB và SoT thành hai tập riêng.  
**Ngày xác nhận:** 24/11/2026

#### 1. Ba phương án

| Phương án           | Nội dung                                                        | Ưu điểm                                                     | Hạn chế                                                              |
| ------------------- | --------------------------------------------------------------- | ----------------------------------------------------------- | -------------------------------------------------------------------- |
| A — Markdown Only   | Xuất KB và SoT thành tài liệu Markdown.                         | Dễ đọc, dễ chia sẻ.                                         | Không bảo toàn tốt ID, quan hệ, trạng thái và metadata máy đọc được. |
| B — JSON Only       | Xuất toàn bộ thành JSON có cấu trúc.                            | Giữ metadata và quan hệ.                                    | Khó đọc/kiểm tra với User; không đáp ứng mục đích lưu trữ đọc được.  |
| C — Markdown + JSON | Markdown cho đọc; JSON cho cấu trúc; KB và SoT luôn tách riêng. | Đáp ứng cả đọc/tra cứu và bảo toàn dữ liệu; phù hợp USR-14. | Phải duy trì hai serializer và kiểm tra tính nhất quán.              |

**Lựa chọn:** C. USR-14 đã yêu cầu cả Markdown và JSON; không có lý do thu hẹp phạm vi.

#### 2. Nội dung quyết định được lựa chọn

1.  **Tách nguồn:** Export luôn giữ `project_knowledge_base` và `source_of_truth` thành hai collection riêng trong JSON và hai section riêng trong Markdown. Không hợp nhất SoT vào KB hoặc ngược lại.
2.  **Project Knowledge Base JSON:** Mỗi Knowledge Item được xuất với ID, nội dung, loại, trạng thái, thời điểm tạo/cập nhật, nguồn gốc, source references, quan hệ cha/con và metadata cần để hiểu nguồn. Chỉ xuất nội dung còn được phép truy cập; nội dung soft-deleted bị loại khỏi export, tombstone chỉ giữ metadata tối thiểu.
3.  **Source of Truth JSON:** Mỗi decision record được xuất với ID, tiêu đề/nội dung, trạng thái hiện hành hoặc superseded, thời điểm xác nhận, quan hệ `supersedes`/`superseded_by`, rationale/evidence references và trạng thái khả dụng của nguồn căn cứ. Quyết định đã xác nhận vẫn được xuất dù một nguồn căn cứ đã bị xóa; reference phải ghi `UNAVAILABLE` theo CF-DEC-015.
4.  **Markdown:** Có heading riêng cho Project Knowledge Base và Source of Truth. Hiển thị trạng thái hiện hành/lịch sử, nguồn tham chiếu và cảnh báo nguồn đã không còn khả dụng; không trình bày quyết định superseded như quyết định đang có hiệu lực.
5.  **Phạm vi mặc định:** Project Archive export gồm toàn bộ KB item còn được phép truy cập và toàn bộ SoT record hiện hành/lịch sử còn được phép truy cập. Không xuất nội dung đã bị xóa mềm hoặc dữ liệu mà User không có quyền đọc.
6.  **Dữ liệu loại trừ.** Export không chứa `Genesis Block` theo CF-DEC-014, embedding vector, HNSW/GIN index, Outbox event, raw Provider Continuity Payload, `thought`/provider step, raw API Key, wrapped DEK/KEK, Credential secret, Prompt Audit payload, internal logs hoặc Usage Record chi tiết.
7.  **Không phải backup/restore:** Export là bản sao đọc/tra cứu dữ liệu theo quyền, không phải bản backup vật lý và không hỗ trợ Import/Restore trong V6. Không cam kết khôi phục runtime state/Provider Continuity Chain từ file Export.
8.  **Quyền và trạng thái Project.** Chỉ chủ sở hữu hoặc chủ thể được cấp quyền hiện hành mới được Export. Core kiểm tra quyền và Project state lúc tạo Export. Chặn ngay mọi yêu cầu tạo Export mới khi Project `DELETING` theo CF-DEC-017.
9.  **Personal Intelligence:** Hồ sơ Personal Intelligence của User được xuất theo chức năng riêng trong USR-14; không trộn vào Project KB hoặc Project SoT.

10. **Dọn file Export.** Khi xóa Project, dọn các file Export của Project còn lưu trên máy chủ. Core không trả file hoặc công bố file vừa sinh cho Project đã `DELETING`.

#### 3. Rà soát tác động đến quyết định cũ

- **CF-DEC-008/012:** Project KB và SoT vẫn là hai nguồn riêng; không thay đổi Project isolation.
- **CF-DEC-013/015/017.** Loại nội dung xóa mềm khỏi Export. Khi Project DELETING, Core chặn yêu cầu mới và dọn file còn lưu trên máy chủ.
- **CF-DEC-026:** SoT current/superseded state và supersession relationship được bảo toàn; KB không được trình bày như nguồn quyết định hiện hành.
- **CF-DEC-034/035:** Quote snapshot và Promote/Note được xuất theo đúng quyền và trạng thái; không xuất raw continuity payload thay Quote.
- **CF-DEC-040/041/043/045:** Provider steps, credential secrets và usage internals bị loại khỏi export; không làm suy yếu isolation hoặc secret boundary.

#### 4. Ranh giới và dependency

CF-DEC-051 chốt nội dung và cấu trúc logic của Export KB/SoT. Schema JSON cuối, serializer Markdown, versioning của export format và API endpoint thuộc implementation. Không thêm Import/Restore hoặc backup hệ thống vào V6.

#### Ghi chú hiệu chỉnh có truy vết — V4.1.1

Phê chuẩn phương án C sau khi bổ sung chặn Export khi Project DELETING, dọn file trên máy chủ và phạm vi loại trừ Genesis Block.

---

### 14.3. Ma trận rà soát tác động xuyên quyết định

| Quyết định | Tham chiếu được rà soát                                         | Kết quả áp dụng trong V4.1.1                                                                                                                                                                                        |
| ---------- | --------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| CF-DEC-040 | 031, 034, 035, 036, 038, 043                                    | Chain riêng, chỉ replay B nguyên văn, Quote lịch sử của chính Turn đó và native output steps. Biên dịch lại C, Project KB/SoT, @Main đã phân giải và E từ nguồn hiện hành.                                          |
| CF-DEC-041 | 010, 011, 013, 015, 016, 017, 031, 038, 040, 043, 045           | Retroactive Branching tạo hai epoch độc lập. Xóa Sub-Branch/Turn hoặc nguồn AI Job cô đọng purge step theo phạm vi. Xoay khóa hợp lệ giữ epoch khi tương thích. Chặn kết quả đến muộn.                              |
| CF-DEC-042 | 018–023, 027, 038, 039, 043, 045, 046                           | Core độc quyền PostgreSQL, cả hai tác vụ Embedding qua FastAPI nội bộ xác thực. Core phân biệt HARD_QUOTA_BLOCKED, CONFIGURATION_BLOCKED và RATE_LIMIT_RETRYABLE.                                                   |
| CF-DEC-043 | 017, 038, 039, 042, 044, 045, 047, 050                          | Bản xác nhận Usage Attribution giữ nguyên. Các quyết định liên quan dùng snapshot theo Provider Call và chỉ để metadata truy vết tối thiểu qua ranh giới Core/FastAPI.                                              |
| CF-DEC-044 | 037, 038, 039, 043, 045, 050 và CF-OPEN-033                     | Kiểm tra disclosure trước dispatch. User Paid vẫn thấy cảnh báo khi Platform Free/Unknown. Điều kiện EEA/Switzerland/UK áp dụng theo kết luận cổng public release.                                                  |
| CF-DEC-045 | 004, 038, 039, 040, 041, 043, 044                               | Core giữ Credential, FastAPI giữ secret theo request. Từ chối kết quả remove/revoke hoặc nguồn mất hiệu lực. Kết quả hợp lệ trước rotation vẫn có thể commit.                                                       |
| CF-DEC-046 | 023–028, 036, 039, 042, 043, 050                                | Tín hiệu tới Prompt E và UI. Chậm Outbox thông thường giữ nguyên trạng thái, thiếu index chỉ phản ánh khi blocked/failed/full rebuild theo phạm vi.                                                                 |
| CF-DEC-047 | 035, 037, 038, 039, 043, 048, USR-07/11                         | Cherry-pick nguyên văn không gọi AI. Note AI đã duyệt là Knowledge Item dùng chung. Chapter Topic Detection và Chapter Summary Generation dùng Platform Credential, Interactions API và Task Model Registry.        |
| CF-DEC-048 | 031, 033, 034, 036, 037, 038, 039, 047, 050, USR-10/11/13       | Context Condensation hoãn sau V6. Chặn tham chiếu vượt ngân sách, giảm History theo A-11 và gợi ý Rollover. Chapter Summary đã lưu và duyệt chỉ áp dụng cho Main tổ tiên ngoài Active Window khi History thiếu chỗ. |
| CF-DEC-049 | 010, 013, 015, 016, 017, 021, 041, 043                          | Abort/cancel trả đúng trạng thái trước đó và bảo toàn dữ liệu nguồn. SKIP do User chọn có cảnh báo và xác nhận cuối.                                                                                                |
| CF-DEC-050 | 036, 038, 040, 041, 043, 044, 045, 046, 048                     | Browser SSE có thể reconnect. Hủy tại Core/FastAPI theo request/Project/Credential. SSE có `effective_privacy_tier`, `rollover_suggested` và ràng buộc xác thực cho A-11.                                           |
| CF-DEC-051 | 008, 012, 013, 014, 015, 017, 026, 034, 035, 040, 041, 043, 045 | Export tách KB/SoT và loại Genesis Block. Chặn tạo Export ở DELETING, dọn file phía máy chủ khi xóa Project.                                                                                                        |

---

## 15. Sổ đăng ký vấn đề còn mở và phần chuyển tiếp A-11

Bảng dưới đây là sổ theo dõi các vấn đề còn mở và trạng thái giải quyết. Những dòng `RESOLVED` được giữ để truy vết lịch sử; chúng không còn là đầu việc đang chờ. Trạng thái đồng bộ các quyết định đã xác nhận với CF-SRS-V6 được theo dõi tại Mục 2.2; các hạng mục OPEN còn lại không được xem là yêu cầu kỹ thuật đã chốt.

CF-OPEN-005/007/030C/032 đã được giải quyết bằng CF-DEC-050/051/048/049. CF-OPEN-030/031 tiếp tục theo dõi gói thiết kế A-11. CF-OPEN-033 là cổng public release riêng. Theo dõi PoC Gate CF-DEC-038 ở trạng thái `PENDING` và SRS Rev 1.2 ở Mục 2.2.

| Mã             | Vấn đề                                                                        | Ghi chú                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      |
| -------------- | ----------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| CF-OPEN-003    | Dọn dữ liệu sau khi xóa Project                                               | RESOLVED — CF-DEC-017: vô hiệu hóa ngay sau xác nhận và dọn vật lý bất đồng bộ; không hỗ trợ khôi phục. Các chi tiết backup và vận hành vẫn được tách riêng.                                                                                                                                                                                                                                                                                                                                                                 |
| CF-OPEN-004    | Embedding và chỉ mục (nhóm quyết định tổng)                                   | RESOLVED — CF-DEC-018 đến CF-DEC-022 đã giải quyết CF-OPEN-004A–004E; nhóm kiến trúc truy xuất Project KB A-08 hoàn tất. Các thông số triển khai và đánh giá chất lượng vẫn thuộc thiết kế kỹ thuật.                                                                                                                                                                                                                                                                                                                         |
| CF-OPEN-004A   | Kiến trúc tìm kiếm và lưu trữ chỉ mục                                         | RESOLVED — CF-DEC-018: PostgreSQL + pgvector/HNSW + Full-Text Search/GIN; hợp nhất bằng RRF; không Vector Database riêng hoặc Reranker trong V6.                                                                                                                                                                                                                                                                                                                                                                             |
| CF-OPEN-004B   | Mô hình Embedding và số chiều                                                 | RESOLVED — CF-DEC-019: Gemini Embedding 2 (`gemini-embedding-2`), 1.536 chiều; query và document dùng cùng model/cấu hình.                                                                                                                                                                                                                                                                                                                                                                                                   |
| CF-OPEN-004C   | Chiến lược chia Knowledge Chunk                                               | RESOLVED — CF-DEC-020: ưu tiên cấu trúc và ý nghĩa hội thoại; chia nhỏ dự phòng theo token khi quá dài; giữ nguyên nội dung gốc và metadata nguồn. Kích thước/overlap cụ thể để kiểm chứng ở thiết kế kỹ thuật.                                                                                                                                                                                                                                                                                                              |
| CF-OPEN-004D   | Vòng đời Embedding và chỉ mục                                                 | RESOLVED — CF-DEC-021: PostgreSQL Transactional Outbox + Spring Boot Background Worker; idempotency, retry, Index Generation và kiểm tra trạng thái nguồn trước khi lưu vector; không dùng Kafka/RabbitMQ/Redis riêng cho tác vụ này trong V6.                                                                                                                                                                                                                                                                               |
| CF-OPEN-004E   | Cấu hình Full-Text Search cho tiếng Việt                                      | RESOLVED — CF-DEC-022: PostgreSQL Full-Text Search với `unaccent` + `simple`, GIN, tìm kiếm cụm từ và trường riêng cho mã định danh/thuật ngữ kỹ thuật; không dùng PGroonga hoặc bộ phân đoạn từ riêng trong V6.                                                                                                                                                                                                                                                                                                             |
| CF-OPEN-005    | Hợp đồng API/SSE                                                              | RESOLVED — CF-DEC-050 (CONFIRMED). Tạo request idempotent, SSE reconnect và hủy qua Core theo phạm vi đã chốt.                                                                                                                                                                                                                                                                                                                                                                                                               |
| CF-OPEN-006    | Model, API/SDK và gán khóa theo tác vụ                                        | RESOLVED — CF-OPEN-006A/006B/006C được giải quyết bằng CF-DEC-037/038/039. PoC Gate của CF-DEC-038 tiếp tục PENDING.                                                                                                                                                                                                                                                                                                                                                                                                         |
| CF-OPEN-006A   | Model sinh văn bản mặc định và cấu hình model theo tác vụ                     | RESOLVED — CF-DEC-037. Mặc định `gemini-3.8-flash` cho tác vụ sinh văn bản thuộc V6, cấu hình theo Task Type. Embedding vẫn dùng `gemini-embedding-2` 1.536 chiều.                                                                                                                                                                                                                                                                                                                                                           |
| CF-OPEN-006B   | API Interface và SDK cho Gemini                                               | RESOLVED — CF-DEC-038. Interactions API + `google-genai`, Stateless `store=false`, native steps, Client Factory theo request, Chat streaming và Token Usage thực tế. Context Condensation DEFERRED — Post-V6 theo CF-DEC-048. PoC Gate PENDING.                                                                                                                                                                                                                                                                              |
| CF-OPEN-006C   | Phân bổ API Key và credential routing theo tác vụ                             | RESOLVED — CF-DEC-039. User Credential chỉ dùng Chat. Platform Credential cho Embedding và các tác vụ AI được phép tại CF-DEC-042/047. Không fallback chéo. Xem CF-DEC-044/045 về tier và vòng đời khóa.                                                                                                                                                                                                                                                                                                                     |
| CF-OPEN-007    | Export Knowledge Base và Source of Truth                                      | RESOLVED — CF-DEC-051 (CONFIRMED). Markdown/JSON tách KB/SoT, chặn khi DELETING, dọn file máy chủ và loại Genesis Block.                                                                                                                                                                                                                                                                                                                                                                                                     |
| CF-OPEN-020    | Xử lý các mục Knowledge Base gốc khi xóa nguồn hội thoại                      | RESOLVED — CF-DEC-013: xóa mềm mục KB gốc sau khi các đơn vị tri thức độc lập được người dùng xác nhận và lưu thành công.                                                                                                                                                                                                                                                                                                                                                                                                    |
| CF-OPEN-021    | Tham chiếu đến Main Stage/Conversation đã xóa                                 | RESOLVED — CF-DEC-015: giữ tombstone tối thiểu; không giữ nội dung gốc; bảo toàn KB, SoT và nội dung Quote độc lập.                                                                                                                                                                                                                                                                                                                                                                                                          |
| CF-OPEN-022    | Lỗi/hủy trong quy trình xóa có cô đọng                                        | RESOLVED — CF-DEC-016: xử lý độc lập từng Main Stage; hủy thì mở khóa Conversation và giữ tri thức đã lưu thành công.                                                                                                                                                                                                                                                                                                                                                                                                        |
| CF-OPEN-024A   | Chiến lược kích hoạt các nhánh truy xuất                                      | RESOLVED — CF-DEC-023: luôn chạy song song Vector Search và Full-Text Search; Exact Lookup bổ trợ khi phát hiện mã định danh/thuật ngữ cần khớp chính xác.                                                                                                                                                                                                                                                                                                                                                                   |
| CF-OPEN-024B   | Số lượng candidate và cách hợp nhất kết quả truy xuất                         | RESOLVED — CF-DEC-024: Vector 20, Full-Text 20, Exact Lookup tối đa 10; sau RRF tối đa 20; Exact Lookup được bảo toàn thành tập riêng. Việc kết hợp Exact Lookup với RRF, xếp hạng cuối và khử trùng lặp đã được giải quyết riêng bằng CF-DEC-025 / CF-OPEN-024C; CF-OPEN-024B không còn đầu việc tiếp nối.                                                                                                                                                                                                                  |
| CF-OPEN-024C   | Kết hợp Exact Lookup, RRF và khử trùng lặp                                    | RESOLVED — CF-DEC-025: bảo toàn Exact Lookup riêng, hợp nhất với RRF bằng bộ xếp hạng cuối xác định ở Backend; khử trùng theo Chunk ID nhưng giữ metadata các nhánh; không LLM rerank; SoT vẫn là nguồn quyết định chính thức duy nhất.                                                                                                                                                                                                                                                                                      |
| CF-OPEN-024D   | Lọc candidate không còn hiệu lực, lỗi thời hoặc mâu thuẫn                     | RESOLVED — CF-DEC-026: SoT quản lý trạng thái và quan hệ thay thế; mặc định truy xuất quyết định hiện hành, chỉ truy xuất quyết định cũ cho lịch sử/so sánh/giải thích; KB giữ lịch sử thảo luận nhưng không ghi đè SoT.                                                                                                                                                                                                                                                                                                     |
| CF-OPEN-024E   | Ngưỡng liên quan và xử lý khi không đủ căn cứ                                 | RESOLVED — CF-DEC-027: Backend Relevance Gate + Evidence Sufficiency; hiệu chỉnh bằng dữ liệu đánh giá; không LLM rerank; SoT truy xuất riêng theo thẩm quyền; trả lời đủ/ một phần/ không đủ căn cứ.                                                                                                                                                                                                                                                                                                                        |
| CF-OPEN-024F   | Nhận diện mục đích câu hỏi và xác định phạm vi truy xuất                      | RESOLVED — CF-DEC-028: Backend nhận diện tín hiệu mục đích kết hợp Conversation Context; không gọi Gemini riêng để phân loại; không dùng Decision Key/Domain Enum đóng; khi mơ hồ áp dụng phạm vi thận trọng và chỉ hỏi lại nếu ảnh hưởng đáng kể đến tính đúng đắn.                                                                                                                                                                                                                                                         |
| CF-OPEN-029A   | Mô hình tổ chức nguồn ngữ cảnh                                                | RESOLVED — CF-DEC-029: sử dụng Structured Context Package theo từng lượt gọi AI; mỗi nguồn là một khối riêng, giữ nguồn gốc, phạm vi và trạng thái tương ứng; không tạo database hoặc bộ nhớ mới.                                                                                                                                                                                                                                                                                                                            |
| CF-OPEN-029B   | Thứ tự ưu tiên giữa các chỉ dẫn và nguồn ngữ cảnh                             | RESOLVED — CF-DEC-030: tách Instruction Precedence và Source Authority; phân định thẩm quyền theo chức năng; kiểm tra cấu trúc/metadata tại Backend; phân loại Project Rule chuyển sang 029D, quy tắc Prompt xử lý xung đột chuyển sang 029F.                                                                                                                                                                                                                                                                                |
| CF-OPEN-029C   | Chiến lược lựa chọn Conversation History                                      | RESOLVED — CF-DEC-031: kết hợp ngữ cảnh hoạt động hiện tại với Turn liên quan trên tuyến Main tổ tiên còn khả dụng trong cùng Conversation; không nạp toàn bộ lịch sử, không tạo chỉ mục riêng; khử trùng với Project KB; KB và SoT vẫn độc lập toàn Project.                                                                                                                                                                                                                                                                |
| CF-OPEN-029D   | Phân loại và áp dụng Personal/Project Intelligence                            | RESOLVED — CF-DEC-032: Project Rule gồm MANDATORY/OVERRIDABLE; Project Information là thông tin nền theo công tắc tổng; Project Skill có thể ngoại lệ; phân loại trước priority; thay đổi cấu hình qua màn hình có thẩm quyền. Đã đồng bộ với CF-SRS-V6 Rev 1.1; chi tiết triển khai vẫn theo thiết kế kỹ thuật.                                                                                                                                                                                                             |
| CF-OPEN-029E   | Xử lý tham chiếu tường minh và dữ liệu tham chiếu                             | RESOLVED — CF-OPEN-029E.1 bằng CF-DEC-033; CF-OPEN-029E.2 bằng CF-DEC-034/035. Phạm vi, quyền, vòng đời, lưu Quote, nhiều Quote Block, hành vi chỉnh sửa, chính sách Sub-Branch chưa gộp và Promote đã được chốt ở mức nghiệp vụ; chi tiết kỹ thuật chuyển A-11.                                                                                                                                                                                                                                                             |
| CF-OPEN-029E.1 | Phạm vi, đơn vị lựa chọn và vòng đời tham chiếu `@Main`                       | RESOLVED — CF-DEC-033: mọi Main còn khả dụng trong cùng Conversation; chọn rõ Main/Chapter/Turn; loại trừ mặc định Turn đã tách và Sub-Branch chưa gộp khi chọn Main/Chapter; chỉ lưu metadata; kiểm tra quyền/trạng thái lúc gửi; đóng gói `EXPLICIT_REFERENCE`.                                                                                                                                                                                                                                                            |
| CF-OPEN-029E.2 | Quote-to-Prompt: trích đoạn, nội dung độc lập và nguồn gốc                    | RESOLVED — CF-DEC-034/035: phạm vi nguồn cùng Project, quyền/trạng thái/toàn vẹn tại thời điểm gửi, Quote snapshot, nhiều Quote Block, hành vi chỉnh sửa, loại trừ Quote Block khỏi tự động lập chỉ mục KB, Promote có xác nhận riêng, quan hệ với Main auto-KB và Retroactive Branching. Vòng đời Quote sau khi nguồn bị xóa theo CF-DEC-015. Ngân sách Token, hành vi cảnh báo/vượt ngưỡng và schema vật lý/locator/hash chuyển A-11/thiết kế kỹ thuật; nguyên tắc không cắt Quote âm thầm của CF-DEC-034 vẫn có hiệu lực. |
| CF-OPEN-029F   | Cấu trúc Prompt và xử lý xung đột khi sinh phản hồi                           | RESOLVED — CF-DEC-036. Chốt Prompt A–E, tín hiệu A-09, ranh giới chỉ dẫn/dữ liệu và xử lý xung đột SoT. A-11 thiết kế schema, serialization, ngân sách và cắt giảm xác định theo CF-DEC-048.                                                                                                                                                                                                                                                                                                                                 |
| CF-OPEN-030    | Thiết kế kỹ thuật Context Compiler, Prompt Builder và Provider Adapter (A-11) | OPEN — 030A/B/D/E/F/G là gói kỹ thuật. 030C đã được giải quyết tại CF-DEC-048. 030A cần PoC để khóa ngân sách. 030B áp dụng cắt giảm xác định, Chapter Summary, Rollover và continuity epoch theo CF-DEC-040/041/048.                                                                                                                                                                                                                                                                                                        |
| CF-OPEN-030C   | Xử lý khi vượt ngân sách ngữ cảnh                                             | RESOLVED — CF-DEC-048 (CONFIRMED). Context Condensation DEFERRED — Post-V6.                                                                                                                                                                                                                                                                                                                                                                                                                                                  |
| CF-OPEN-031    | Thiết kế Quote Persistence và Project KB Ingestion/Promotion (A-11)           | OPEN — 031A–031E thiết kế Quote, Promote/Cherry-pick/AI Condense, Note thành Knowledge Item, Embedding/FTS và vòng đời nguồn. Áp dụng CF-DEC-035/042/043/047.                                                                                                                                                                                                                                                                                                                                                                |
| CF-OPEN-032    | Lỗi/hủy khi xóa độc lập một Main Stage                                        | RESOLVED — CF-DEC-049 (CONFIRMED). ABORT/UNLOCK trả đúng trạng thái trước đó. SKIP có cảnh báo và xác nhận cuối.                                                                                                                                                                                                                                                                                                                                                                                                             |
| CF-OPEN-033    | BYOK Terms & Public-Release Compliance Review                                 | OPEN — Rà soát điều khoản Google Gemini API cho BYOK, thị trường cung cấp, dữ liệu và trách nhiệm tài khoản. Phải hoàn tất và lưu bằng chứng trước public release. Không chặn A-11.                                                                                                                                                                                                                                                                                                                                          |

### CF-OPEN-006 — Model, API/SDK và phân bổ khóa theo tác vụ

**Trạng thái tổng:** `RESOLVED — CF-DEC-037/038/039`  
**Phạm vi:** Model, API/SDK và phân bổ Credential đã được chốt. PoC Gate CF-DEC-038 vẫn `PENDING` và là điều kiện cho các hạng mục phụ thuộc PoC, gồm việc pin SDK/API version.

#### CF-OPEN-006A — Model sinh văn bản mặc định và cấu hình model theo tác vụ

**Trạng thái:** `RESOLVED — CF-DEC-037`  
**Kết quả:** Cấu hình mặc định `gemini-3.8-flash` cho các tác vụ sinh văn bản thuộc V6. Task Model Registry quản lý model theo tác vụ và cấu hình fallback tường minh. Embedding dùng `gemini-embedding-2`, 1.536 chiều. Kiểm soát 429 theo nguyên nhân và công khai chính sách dữ liệu Free/Unknown theo CF-DEC-037/044. Phạm vi Chapter/Sub-Branch theo CF-DEC-047 và Context Condensation theo CF-DEC-048.

#### CF-OPEN-006B — API Interface và SDK cho Gemini

**Trạng thái:** `RESOLVED — CF-DEC-038`  
**Kết quả:** Dùng Gemini Interactions API và `google-genai` cho luồng sinh văn bản, với Stateless `store=false`, native replay do ContextFlow sở hữu, Client Factory theo request và Token Usage thực tế. Chat dùng streaming và internal event model. Main Stage/Conversation Condensation có thể chạy non-streaming khi cần structured output. Embedding dùng Embeddings API theo CF-DEC-042. GenerateContent chỉ là compatibility mode có cấu hình nếu PoC xác minh giới hạn API mang tính chặn, không dùng để né quota/429.  
**Điều kiện triển khai:** PoC Gate `PENDING` đến khi có bằng chứng kiểm thử. Context Condensation `DEFERRED — Post-V6` theo CF-DEC-048.  
**Tham chiếu:** CF-DEC-039 về Credential, CF-DEC-050 về REST/SSE công khai và hủy request, CF-OPEN-030 về serialization/Provider Adapter và vị trí vật lý Context Compiler.

#### CF-OPEN-006C — Phân bổ API Key và credential routing theo tác vụ

**Trạng thái:** `RESOLVED — CF-DEC-039`  
**Ngày giải quyết:** 24/11/2026

1. **Phân bổ theo tác vụ.** User Credential chỉ dùng Chat Main/Sub-Branch. Platform Credential dùng cho KB Chunk Embedding, Query Embedding, Main Stage/Conversation Condensation, AI Condense của Sub-Branch và tác vụ Chapter AI theo CF-DEC-047. Cherry-pick nguyên văn, Intent Resolution, FTS, Exact Lookup, RRF, Final Ranking và Context Package Assembly không gọi Gemini. Context Condensation hoãn sau V6 theo CF-DEC-048.
2. **Ranh giới V6.** Project KB Embedding chỉ áp dụng cho Chunk từ các nguồn hội thoại thuộc phạm vi Project KB theo CF-DEC-002/018–021. Upload/document RAG nằm ngoài V6. Task Model Registry không có Genesis Block. Tác vụ AI cần Task Mapping rõ và phải thuộc phạm vi đã xác nhận.
3. **Model và Credential.** Task Model Registry chọn model theo Task Type. Credential Resolver chọn Credential theo Task Type và Owner Scope. Fallback model đã cấu hình giữ Credential và Owner Scope đã phân giải. Không đổi model/API/Key để né quota.
4. **Credential hoạt động.** Một Platform Credential đang hoạt động cho mỗi môi trường, do Administrator quản lý. Một User Credential đang hoạt động cho mỗi tài khoản, do chính User quản lý. Hỗ trợ thay thế, không có Credential Pool hoặc round-robin trong V6.
5. **Fallback.** Cấm thay thế Platform Credential bằng User Credential, thay thế theo chiều ngược lại hoặc sử dụng Credential của User khác.
6. **User Credential không khả dụng.** Chặn Chat Generation khi chưa có khóa và hướng dẫn cấu hình. Hiển thị lỗi tương ứng khi sai khóa, thu hồi, sai quyền hoặc hết quota/billing cap. Retry theo điều kiện của request và loại lỗi.
7. **Platform Credential không khả dụng.** Thông báo Administrator. Nếu Query Embedding không khả dụng, Vector Search `UNAVAILABLE`. Core tiếp tục FTS và Exact Lookup khi đủ điều kiện, truyền trạng thái theo CF-DEC-046 và áp dụng Evidence Sufficiency theo CF-DEC-027. Embedding Worker dùng Outbox/Index Generation và phân loại lỗi CF-DEC-042. Tác vụ AI Condense thất bại được ghi nhận, không áp dụng bản chưa xác nhận.
8. **Quota và usage.** Quota được theo dõi theo Google Cloud Project, model và metric tương ứng như RPM/TPM/RPD/spend cap. Nhiều API Key trong cùng Google Cloud Project không tạo quota độc lập. Usage theo dữ liệu Provider thực tế và trạng thái `AVAILABLE`/`PARTIAL`/`UNAVAILABLE` tại CF-DEC-038/043.
9. **Tier và disclosure.** `FREE`, `PAID`, `UNKNOWN` phản ánh tier của Google Cloud Project gắn với Credential. Owner khai báo/xác minh. Dịch vụ `PAID` gắn với Cloud Billing Account hoạt động và cách gọi hợp lệ theo điều khoản áp dụng. Free/Unknown nhận cảnh báo theo CF-DEC-044 khi cấu hình và trước dispatch. `store=false` không đổi chính sách xử lý dữ liệu của tier.
10. **Bảo vệ và vòng đời Credential.** Core mã hóa lưu trữ với KEK ngoài DB. FastAPI chỉ dùng secret trong request qua kênh nội bộ xác thực. Frontend nhận trạng thái/giá trị đã che. Không ghi secret vào log, Prompt Audit, Conversation, KB, SoT hoặc Export. Validate khóa mới trước khi thay thế và thực hiện theo CF-DEC-045 khi remove/revoke/rotate. Owner thực hiện thu hồi tại Provider. Ưu tiên Authorization Key theo hướng dẫn Provider được ghi nhận tại CF-DEC-039 và kiểm tra bằng API phù hợp. Vault không bắt buộc trong V6.
11. **Usage metadata tối thiểu.** Core ghi Credential ID/version, Owner Scope, Task Type, model, Google Cloud Project ref không bí mật, usage status và ID truy vết theo CF-DEC-043. Không ghi raw API Key hoặc fingerprint có thể đảo ngược.

**Ranh giới kỹ thuật:** Quota số, billing/chargeback, schema vật lý Credential/Usage, xác minh tier tự động, ngân sách/ngưỡng context, Prompt Caching và Provider Adapter internals tiếp tục ở A-11. CF-OPEN-030C/032/005/007 được truy vết tại CF-DEC-048/049/050/051.

---

### CF-OPEN-030 — Thiết kế kỹ thuật Context Compiler, Prompt Builder và Provider Adapter (A-11)

**Trạng thái:** `OPEN`  
**Phạm vi:** Chi tiết kỹ thuật của CF-DEC-029–036, A-08/A-09 và các quyết định CF-DEC-037–051. CF-OPEN-030C đã có chính sách. Các gói còn lại cần thiết kế.

#### Tiền điều kiện và phụ thuộc

- CF-DEC-037/038/039 đã chốt model, API/SDK và Credential routing. PoC Gate CF-DEC-038 `PENDING` cho các hạng mục phụ thuộc, gồm pin SDK/API version, giới hạn model/API và các yêu cầu replay/streaming.
- Core Backend là thành phần duy nhất truy cập PostgreSQL theo CF-DEC-042. Vị trí vật lý của Context Compiler/Prompt Builder tiếp tục do A-11 quyết định theo CF-DEC-038 mục 11.
- Áp dụng chính sách CF-DEC-040/041 về continuity, CF-DEC-043/044/045 về usage/tier/Credential và CF-DEC-046/048/050 về retrieval, ngữ cảnh và SSE.

#### Phân rã công việc

| Mã           | Nội dung cần giải quyết                                    | Trạng thái                        | Kết quả cần có / ràng buộc                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                |
| ------------ | ---------------------------------------------------------- | --------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| CF-OPEN-030A | Ngân sách Token và phân bổ theo nguồn/khối                 | OPEN                              | Xác định budget input, dự phòng output và phân bổ cho History, KB, SoT, Intelligence và Explicit Reference. Xác minh giới hạn model/API trong PoC. Phân biệt ước lượng trước request với Token Usage thực tế.                                                                                                                                                                                                                                                                                                                                                                             |
| CF-OPEN-030B | Lựa chọn, sắp xếp và cắt giảm ngữ cảnh                     | OPEN                              | Main Lineage Resolver chọn Turn theo tuyến Main tổ tiên, điểm tách, relevance, authority và trạng thái nguồn. Khử trùng với KB, không tạo chỉ mục lịch sử riêng. Khi History vượt ngân sách, cắt giảm xác định và gợi ý Rollover theo CF-DEC-048. Chỉ dùng Chapter Summary đủ điều kiện. Giữ nguyên @Main/Quote đã chọn hoặc chặn gửi. Thiết kế seed, epoch, re-seed và invalidation theo CF-DEC-040/041.                                                                                                                                                                                 |
| CF-OPEN-030C | Cảnh báo và tương tác khi vượt ngân sách                   | RESOLVED — CF-DEC-048 (CONFIRMED) | Context Condensation `DEFERRED — Post-V6`. Dùng lựa chọn xác định, Rollover và Chapter Summary đã lưu/duyệt trong phạm vi được phép.                                                                                                                                                                                                                                                                                                                                                                                                                                                      |
| CF-OPEN-030D | Schema vật lý Structured Context Package / Prompt Envelope | OPEN                              | Thiết kế kiểu/trường/validation cho Intent, Evidence, nguồn, phạm vi, trạng thái, authority, Quote Block, locator/revision/hash và Retrieval Status. Tách continuity allowlist/epoch khỏi nguồn tri thức. Mô hình hóa Attribution Context/Usage Record của Core với User/Project/Conversation/Turn/Job, Knowledge Item/Chunk/Batch/Index Generation, Provider Call/Correlation ID, Credential ID/version/owner scope/tier, Google Cloud Project ref, timestamps, attempt và usage status. Cho phép source Conversation/Turn refs NULL với KB độc lập hoặc batch/rebuild.                  |
| CF-OPEN-030E | Serialization và Provider Adapter                          | OPEN                              | Ánh xạ A–E, native steps, tích lũy step từ stream và xử lý lỗi/hủy theo CF-DEC-038/040/041/050. Dùng Interactions API và `google-genai`. GenerateContent chỉ theo điều kiện PoC, không tái sử dụng step không tương thích. Duy trì Credential Resolver và allowlist. Không đưa B/D vào `system_instruction`. Đánh giá ánh xạ A/C/E trước khi khóa.                                                                                                                                                                                                                                        |
| CF-OPEN-030F | Đánh giá Prompt Caching và tối ưu vận hành                 | OPEN                              | Đo cache, tính ổn định Prompt, chi phí và độ trễ theo model/API, Credential Owner Scope và Google Cloud Project Tier. Bảo toàn đúng đắn, quyền riêng tư và thẩm quyền nguồn.                                                                                                                                                                                                                                                                                                                                                                                                              |
| CF-OPEN-030G | Prompt Execution Logging & Audit                           | OPEN                              | Core sở hữu Attribution Context và Usage Record. Metadata truy vết qua FastAPI chỉ có `correlation_id` và `provider_call_id`. Thiết kế metadata Core về scope, phiên bản Prompt/Adapter, Provider/model/task, Credential ID/version/owner/tier, Google Cloud Project ref, attempt, dispatch/completion, lỗi và Token Usage `AVAILABLE`/`PARTIAL`/`UNAVAILABLE`. Tách audit khỏi continuity và không nhân bản raw steps. Không ghi secret hoặc gửi raw Prompt/Response hay ID nghiệp vụ sang FastAPI chỉ để tracing. Xác định quyền, redaction, retention và điều kiện lưu nội dung audit. |

**Phụ thuộc dữ liệu và nghiệp vụ:** CF-DEC-019–021 về Embedding, Chunking và Outbox, CF-DEC-024–028 về retrieval/SoT, CF-DEC-029–036 về Context Package, quyền và Prompt, CF-DEC-037–051 về model/API/Credential, continuity, privacy, retrieval, tác vụ, lifecycle, SSE và Export. A-11 thiết kế chi tiết đáp ứng chính sách đã xác nhận. Nếu phát hiện xung đột kỹ thuật, ghi cùng mã quyết định liên quan để xử lý có truy vết.

---

### CF-OPEN-031 — Thiết kế Quote Persistence và Project KB Ingestion/Promotion (A-11)

**Trạng thái:** `OPEN`  
**Nguồn phân rã:** CF-DEC-015/021/029/034/035, với các cập nhật tính nhất quán tại CF-DEC-040–043/047/051.  
**Phạm vi:** Thiết kế kỹ thuật cho Quote Block và Project KB, gồm Promote nguyên văn, Condensed Context Note, Embedding và Index Generation. Quote độc lập và Provider Continuity Payload có vòng đời riêng.

| Mã           | Nội dung cần giải quyết                      | Trạng thái | Kết quả cần có / ràng buộc                                                                                                                                                                                                                                                                                                                                                                                                          |
| ------------ | -------------------------------------------- | ---------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| CF-OPEN-031A | Quote Block Persistence và Data Model        | OPEN       | Lưu nhiều Quote Block trong một Turn. Giữ snapshot nguyên văn, metadata nguồn, locator, revision/hash và trạng thái liên kết. Tách Quote Block khỏi văn bản thường và bảo toàn nội dung nguồn.                                                                                                                                                                                                                                      |
| CF-OPEN-031B | KB Ingestion Exclusion                       | OPEN       | Chỉ loại Quote Block có nguồn từ Sub-Branch chưa gộp khỏi auto-KB, Full-Text Search và Embedding. Phần văn bản Main thông thường và câu trả lời AI tiếp tục auto-KB. Quote loại khác theo quy tắc đã xác nhận.                                                                                                                                                                                                                      |
| CF-OPEN-031C | Promote Quote và Cherry-pick/AI Condense     | OPEN       | Promote nguyên văn có xác nhận riêng. Cherry-pick nguyên văn không gọi AI. Lưu Condensed Context Note đã được User xác nhận thành Knowledge Item độc lập truy xuất bằng Hybrid Retrieval. Core kiểm tra quyền ghi KB và Project còn khả dụng. Không Merge Sub-Branch hoặc ghi SoT từ các thao tác này.                                                                                                                              |
| CF-OPEN-031D | Index Lifecycle sau Promote/Condense         | OPEN       | Dùng `KB_CHUNK_EMBEDDING` qua Core → FastAPI → Gemini Embeddings API theo CF-DEC-042. Core quản lý Chunk/FTS/pgvector, Transactional Outbox, idempotency, retry có phân loại, Index Generation và chấp nhận kết quả theo trạng thái nguồn. Giữ Project ID, Job ID, Knowledge Item/Chunk/Batch/Index Generation refs và cho phép source Conversation/Turn refs NULL theo CF-DEC-043. V6 dùng Outbox PostgreSQL cho tác vụ Embedding. |
| CF-OPEN-031E | Integrity, Authorization và Source Lifecycle | OPEN       | Kiểm tra quyền, Project, trạng thái và tính toàn vẹn của từng Quote Block khi gửi theo CF-DEC-034. Khi nguồn bị xóa, giữ Quote snapshot đã gửi và đánh dấu nguồn không khả dụng theo CF-DEC-015. Tombstone không trở thành dữ liệu Prompt/RAG.                                                                                                                                                                                      |

**Phụ thuộc:** CF-DEC-008, CF-DEC-013/015, CF-DEC-018–022, CF-DEC-029/034/035, CF-DEC-039, CF-DEC-042/043 và CF-DEC-047. Thiết kế schema và ingestion độc lập Provider có thể tiến hành song song với PoC những hạng mục phụ thuộc Provider.

### CF-OPEN-032 — Lỗi/hủy khi xóa độc lập một Main Stage

**Trạng thái:** `RESOLVED — CF-DEC-049 (CONFIRMED)`  
**Phạm vi:** Xóa Main Stage độc lập theo USR-02A/CF-DEC-010/013. Xóa Conversation nhiều Main Stage tiếp tục áp dụng CF-OPEN-022/CF-DEC-016.

#### Kết quả xử lý theo CF-DEC-049

1. Khóa xử lý Main Stage ở chế độ chỉ đọc và ghi lại trạng thái trước đó `ACTIVE` hoặc `LOCKED_READONLY`.
2. Lỗi bất ngờ, không lưu được tri thức bắt buộc, User từ chối bản cô đọng hoặc hủy trước xác nhận cuối dẫn đến ABORT/UNLOCK. Khôi phục đúng trạng thái và giữ toàn bộ dữ liệu nguồn cùng mục KB gốc.
3. Giữ các Knowledge Item độc lập đã được User xác nhận và lưu thành công. Retry theo idempotency. Loại kết quả AI đến muộn sau abort/cancel hoặc khi nguồn không còn hiệu lực.
4. User có thể chủ động SKIP bước cô đọng với cảnh báo mất nội dung chưa được bảo toàn, kể cả khi hết quota ngày. Yêu cầu chấp nhận cảnh báo và xác nhận xóa cuối.
5. Chỉ xóa mềm KB gốc, xóa Main Stage và purge steps theo CF-DEC-041 sau xác nhận cuối. Chi tiết schema và AI Job thuộc A-11.

### CF-OPEN-033 — BYOK Terms & Public-Release Compliance Review

**Trạng thái:** `OPEN`  
**Nguồn:** Change Proposal B-05, CF-DEC-039/044/045.  
**Mục tiêu:** Xác minh trước public release rằng việc ContextFlow dùng API Key do User cung cấp (BYOK) đáp ứng điều khoản Google Gemini API áp dụng tại thời điểm phát hành.

#### Nội dung cần kiểm chứng

1. Điều khoản áp dụng cho User-supplied API Key và việc ContextFlow dùng Key thay mặt User.
2. Điều kiện Paid Services/Unpaid Services và chính sách xử lý dữ liệu request/response theo tier.
3. Trách nhiệm của User, chủ sở hữu Google Cloud Project và ContextFlow khi Key được cấu hình trong ứng dụng.
4. Hạn chế về lưu trữ, truyền, xử lý dữ liệu, khu vực cung cấp và yêu cầu thông báo/đồng ý.
5. Kết quả review, nguồn điều khoản, ngày kiểm tra, người chịu trách nhiệm và kết luận go/no-go cho public release.

**Ghi nhận nguồn ngày 24/11/2026.** Bản ghi V4.1.0 dẫn Gemini API Additional Terms có hiệu lực từ 23/03/2026 và ghi nhận nội dung cần rà soát về giới hạn 18+, mục đích phát triển chuyên nghiệp/kinh doanh, Available Regions và yêu cầu Paid Services khi cung cấp API Client tại EEA/Switzerland/UK. Bản ghi cũng phân biệt việc xử lý input/output, human review và mục đích lưu log giữa Unpaid/Paid Services. `store=false` chỉ điều khiển lưu Interaction phía API. Xác minh lại điều khoản và phạm vi áp dụng theo checklist dưới đây.

#### Checklist bắt buộc trước public release

1. Xác định bối cảnh professional/business hay consumer use. Kiểm tra điều khoản áp dụng với sản phẩm và đối tượng thực tế.
2. Xác định đối tượng tuổi. Kiểm tra yêu cầu 18+ và việc ứng dụng có hướng đến hoặc có khả năng được người dưới 18 tuổi truy cập.
3. Kiểm tra quốc gia/vùng cung cấp, Available Regions và điều kiện Paid Services tại EEA/Switzerland/UK. Ghi rõ yêu cầu blocking cho `FREE`/`UNKNOWN` sau khi xác minh thị trường áp dụng.
4. Xác định trách nhiệm của ContextFlow Operator, BYOK Owner và end User đối với Google Cloud Project, billing, API Key và dữ liệu gửi Provider.
5. Đối chiếu Privacy Notice/Terms với Unpaid/Paid Services, human review, retention/logging, DPA và data processing terms.
6. Lưu bằng chứng phiên bản điều khoản, ngày review, phạm vi sản phẩm, khu vực và người phê duyệt. Hoàn tất kết luận go/no-go trước public release.

**Điều kiện đóng:** CF-OPEN-033 chỉ đóng sau khi có review và bằng chứng được ghi nhận. Triển khai điều kiện khu vực theo kết luận review trước public release. A-11 và MVP nội bộ có thể tiếp tục; không có yêu cầu geolocation bắt buộc trong MVP nội bộ.

Nguồn tham chiếu của bản ghi gồm [Gemini API Additional Terms of Service](https://ai.google.dev/gemini-api/terms), [Gemini API Pricing](https://ai.google.dev/gemini-api/docs/pricing) và [Gemini API Getting Started](https://ai.google.dev/gemini-api/docs/get-started).

---

## 16. Trạng thái xử lý các quyết định

| Giai đoạn             | Nội dung                                                                                   | Trạng thái                                                                                                                                                                                                                                                                                          |
| --------------------- | ------------------------------------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 0                     | Rà soát baseline và hợp nhất yêu cầu                                                       | DONE                                                                                                                                                                                                                                                                                                |
| A-01                  | Cách lưu trữ Project Knowledge Base                                                        | DONE — CF-DEC-008                                                                                                                                                                                                                                                                                   |
| A-02                  | Cấu trúc Project → Conversation → Main Stage                                               | DONE — CF-DEC-009                                                                                                                                                                                                                                                                                   |
| A-03                  | Chính sách xóa riêng Main Stage                                                            | DONE — CF-DEC-010                                                                                                                                                                                                                                                                                   |
| A-04                  | Chính sách xóa Conversation chứa nhiều Main Stage                                          | DONE — CF-DEC-011; CF-OPEN-019 RESOLVED                                                                                                                                                                                                                                                             |
| A-05                  | Vòng đời mục KB gốc sau khi cô đọng và xóa nguồn                                           | DONE — CF-DEC-013; CF-OPEN-020 RESOLVED                                                                                                                                                                                                                                                             |
| A-06                  | Tham chiếu và xử lý lỗi trong quy trình xóa                                                | DONE — CF-DEC-015 và CF-DEC-016; CF-OPEN-021/022 RESOLVED                                                                                                                                                                                                                                           |
| A-07                  | Chính sách xóa dữ liệu Project                                                             | DONE — CF-DEC-017; CF-OPEN-003 RESOLVED                                                                                                                                                                                                                                                             |
| A-08                  | Kiến trúc truy xuất Project Knowledge Base                                                 | DONE — CF-DEC-018 đến CF-DEC-022 giải quyết CF-OPEN-004A–004E; CF-OPEN-004 đã RESOLVED. Các thông số triển khai, schema và đánh giá chất lượng chuyển sang thiết kế kỹ thuật.                                                                                                                       |
| A-09                  | Chính sách truy xuất Project Knowledge Base                                                | DONE ở mức chính sách — CF-DEC-023 đến CF-DEC-028 giải quyết CF-OPEN-024A–024F. Công thức xếp hạng, ngưỡng định lượng, bộ dữ liệu đánh giá, số Chunk cuối cùng, ngân sách Token và chi tiết thuật toán nhận diện được chuyển sang thiết kế kỹ thuật/kiểm thử; không xem các tham số này là đã chốt. |
| A-10                  | Biên dịch ngữ cảnh và xây dựng Prompt                                                      | DONE ở mức chính sách/kiến trúc logic — CF-DEC-029 đến CF-DEC-036 giải quyết CF-OPEN-029A–029F. Các chi tiết kỹ thuật và ánh xạ Provider được chuyển sang A-11; CF-SRS-V6 Rev 1.1 đã đồng bộ các quyết định CF-DEC-032–036 ở mức yêu cầu/chính sách.                                                |
| A-11                  | Thiết kế kỹ thuật Context Compiler, Prompt Builder, Provider Adapter và Quote/KB lifecycle | NEXT / OPEN — CF-OPEN-030A/B/D/E/F/G và CF-OPEN-031A–031E. CF-OPEN-030C giải quyết bằng CF-DEC-048. Thực hiện thiết kế trên các quyết định CF-DEC-040–051 đã xác nhận. Tiếp tục theo dõi PoC Gate và cổng public release riêng.                                                                     |
| CF-OPEN-005           | API/SSE contract                                                                           | RESOLVED — CF-DEC-050 (CONFIRMED)                                                                                                                                                                                                                                                                   |
| CF-OPEN-006           | Model, API/SDK và Credential routing                                                       | RESOLVED — CF-DEC-037/038/039                                                                                                                                                                                                                                                                       |
| CF-OPEN-007           | Export KB/SoT                                                                              | RESOLVED — CF-DEC-051 (CONFIRMED)                                                                                                                                                                                                                                                                   |
| CF-OPEN-030C          | Ngân sách ngữ cảnh, Chapter Summary và Rollover                                            | RESOLVED — CF-DEC-048 (CONFIRMED)                                                                                                                                                                                                                                                                   |
| CF-OPEN-032           | Xóa độc lập Main Stage khi lỗi/hủy                                                         | RESOLVED — CF-DEC-049 (CONFIRMED)                                                                                                                                                                                                                                                                   |
| CF-OPEN-033           | BYOK Terms & Public-Release Compliance Review                                              | OPEN. Phải đóng trước public release. A-11 có thể tiếp tục.                                                                                                                                                                                                                                         |
| PoC Gate — CF-DEC-038 | Xác minh SDK/API, stateless replay, streaming và usage                                     | PENDING — chưa có bằng chứng PASS; không pin phiên bản chính thức trước khi đạt gate.                                                                                                                                                                                                               |
| CF-DEC-040–051        | Nhánh tám quyết định và bốn quyết định xử lý CF-OPEN                                       | CONFIRMED — CF-DEC-043 được xác nhận từ V4.0.8. Các quyết định còn lại được phê chuẩn sau hiệu chỉnh V4.1.1.                                                                                                                                                                                        |

---

## 17. Lịch sử phiên bản

| Phiên bản | Ngày       | Nội dung                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         |
| --------- | ---------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1.0       | 23/11/2026 | Khởi tạo Master Decision Notes và quy trình xác nhận theo từng quyết định nhỏ.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   |
| 1.1       | 23/11/2026 | Rà soát baseline V6, phân biệt yêu cầu đã chốt và nội dung còn mở.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| 1.2       | 23/11/2026 | Ghi nhận phương án lưu Project Knowledge Base bằng một PostgreSQL dùng chung, cách ly theo `project_id`.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         |
| 1.3       | 23/11/2026 | Hợp nhất các quyết định đã xác nhận về lưu trữ Project KB, cấu trúc Project/Conversation/Main Stage và xóa Main Stage có bảo toàn tri thức; làm rõ CF-OPEN-019 ở cấp Conversation.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| 1.4       | 23/11/2026 | Xác nhận CF-DEC-011, đóng CF-OPEN-019; mở phân tích CF-OPEN-020 về vòng đời mục KB gốc và tách riêng vấn đề lỗi/hủy trong quy trình xóa.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         |
| 1.5       | 23/11/2026 | Làm rõ Project Knowledge Base là kho dùng chung xuyên Conversation/Main; xác nhận Source of Truth là nguồn chính thức duy nhất về quyết định hiện hành; viết lại CF-OPEN-020 theo đúng ranh giới trách nhiệm.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    |
| 1.6       | 23/11/2026 | Ghi nhận CF-DEC-013: xác nhận bộ tri thức cô đọng độc lập trước khi xóa mềm mục KB gốc; đóng CF-OPEN-020 và cập nhật trạng thái giai đoạn A-05.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  |
| 1.7       | 23/11/2026 | Đóng CF-OPEN-020 theo CF-DEC-013; bổ sung phân tích, các phương án và khuyến nghị cho CF-OPEN-021 về tham chiếu đến Main Stage/Conversation đã xóa.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |
| 1.8       | 23/11/2026 | Ghi nhận CF-DEC-014: loại bỏ Genesis Block; giữ Rollover và chuyển trách nhiệm tạo ngữ cảnh sang Context Compiler dùng Conversation History, Project KB và Source of Truth; viết lại CF-OPEN-021 không còn phụ thuộc Genesis Block.                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |
| 1.9       | 23/11/2026 | Ghi nhận CF-DEC-015 theo lựa chọn B: giữ tombstone tối thiểu cho nguồn hội thoại đã xóa; chốt cách xử lý Context Box, @Main, Dual-Pane, Quote và căn cứ SoT; đóng CF-OPEN-021, giữ CF-OPEN-022 ở trạng thái OPEN.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                |
| 2.0       | 23/11/2026 | Ghi nhận CF-DEC-016 theo lựa chọn B: xử lý độc lập từng Main Stage; cho phép thử lại/bỏ qua có cảnh báo; xác nhận xóa cuối cùng; hủy thì mở khóa Conversation và giữ tri thức đã lưu thành công; đóng CF-OPEN-022 và hoàn tất A-06.                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |
| 2.1       | 23/11/2026 | Ghi nhận CF-DEC-017 theo lựa chọn A: vô hiệu hóa Project ngay sau xác nhận cuối cùng, dọn vật lý bất đồng bộ, chặn truy xuất trong thời gian dọn, xử lý tác vụ AI đến muộn và bảo toàn dữ liệu cấp User/nền tảng/Project khác; đóng CF-OPEN-003 và hoàn tất A-07.                                                                                                                                                                                                                                                                                                                                                                                                                                                |
| 2.2       | 23/11/2026 | Ghi nhận CF-DEC-018 theo lựa chọn B: dùng Hybrid Retrieval trên PostgreSQL với pgvector/HNSW và Full-Text Search/GIN, hợp nhất bằng RRF; không dùng Vector Database riêng hoặc Reranker trong V6; phân rã CF-OPEN-004 thành các quyết định con và mở bước chọn mô hình Embedding.                                                                                                                                                                                                                                                                                                                                                                                                                                |
| 2.3       | 23/11/2026 | Ghi nhận CF-DEC-019 theo lựa chọn A: sử dụng Gemini Embedding 2 (`gemini-embedding-2`) với đầu ra 1.536 chiều; đóng CF-OPEN-004B và giữ CF-OPEN-004C–004E ở trạng thái OPEN.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |
| 2.4       | 23/11/2026 | Ghi nhận CF-DEC-020 theo lựa chọn B: chia Knowledge Chunk theo cấu trúc và ý nghĩa hội thoại, kết hợp chia nhỏ dự phòng theo token khi quá dài; giữ nguyên nội dung gốc và metadata nguồn; đóng CF-OPEN-004C, tiếp tục CF-OPEN-004D–004E.                                                                                                                                                                                                                                                                                                                                                                                                                                                                        |
| 2.5       | 23/11/2026 | Ghi nhận CF-DEC-021 theo lựa chọn B: tạo/cập nhật Embedding bất đồng bộ bằng PostgreSQL Transactional Outbox và Spring Boot Background Worker; bổ sung idempotency, retry, Index Generation và kiểm tra trạng thái nguồn trước khi lưu vector; không dùng Kafka/RabbitMQ/Redis riêng cho tác vụ này trong V6; đóng CF-OPEN-004D, tiếp tục CF-OPEN-004E.                                                                                                                                                                                                                                                                                                                                                          |
| 2.6       | 23/11/2026 | Ghi nhận CF-DEC-022 theo lựa chọn A: PostgreSQL Full-Text Search với `unaccent` + `simple`, GIN, tìm kiếm cụm từ và trường riêng cho mã định danh/thuật ngữ kỹ thuật; không triển khai PGroonga hoặc bộ phân đoạn từ riêng trong V6; đóng CF-OPEN-004E, CF-OPEN-004 và hoàn tất A-08.                                                                                                                                                                                                                                                                                                                                                                                                                            |
| 2.7       | 23/11/2026 | Ghi nhận CF-DEC-023 theo lựa chọn A: luôn chạy song song Vector Search và Full-Text Search; Exact Lookup chỉ kích hoạt bổ trợ khi nhận diện mã định danh/thuật ngữ cần khớp chính xác; xác nhận tính nhất quán với CF-DEC-012 và CF-DEC-018–022; mở CF-OPEN-024B và khởi động A-09.                                                                                                                                                                                                                                                                                                                                                                                                                              |
| 2.8       | 23/11/2026 | Ghi nhận CF-DEC-024 theo lựa chọn A: candidate cố định Vector 20, Full-Text 20, Exact Lookup tối đa 10; sau RRF tối đa 20; bảo toàn Exact Lookup thành tập riêng, không mặc định trộn thứ hạng vào RRF; đóng CF-OPEN-024B và mở CF-OPEN-024C.                                                                                                                                                                                                                                                                                                                                                                                                                                                                    |
| 2.9       | 23/11/2026 | Ghi nhận CF-DEC-025 theo lựa chọn B: giữ Exact Lookup thành tập riêng và hợp nhất với RRF bằng bộ xếp hạng cuối xác định ở Backend; khử trùng theo Chunk ID nhưng giữ metadata nhánh; không dùng LLM rerank; xác nhận SoT là nguồn quyết định chính thức duy nhất; đóng CF-OPEN-024C và mở CF-OPEN-024D.                                                                                                                                                                                                                                                                                                                                                                                                         |
| 3.0       | 23/11/2026 | Ghi nhận CF-DEC-026 theo lựa chọn C: SoT quản lý trạng thái hiệu lực và quan hệ thay thế; mặc định truy xuất quyết định hiện hành, chỉ truy xuất quyết định cũ cho lịch sử/so sánh/giải thích; KB giữ lịch sử thảo luận nhưng không ghi đè SoT; đóng CF-OPEN-024D và mở CF-OPEN-024E.                                                                                                                                                                                                                                                                                                                                                                                                                            |
| 3.1       | 23/11/2026 | Ghi nhận CF-DEC-027 theo lựa chọn C: Backend Relevance Gate kết hợp Evidence Sufficiency; hiệu chỉnh ngưỡng bằng dữ liệu đánh giá thực tế; không LLM rerank; SoT truy xuất riêng theo thẩm quyền; xử lý đủ căn cứ/đủ một phần/không đủ căn cứ; đóng CF-OPEN-024E và mở CF-OPEN-024F về nhận diện mục đích câu hỏi.                                                                                                                                                                                                                                                                                                                                                                                               |
| 3.2       | 23/11/2026 | Ghi nhận CF-DEC-028 theo lựa chọn C: Backend nhận diện mục đích kết hợp Conversation Context; không gọi Gemini riêng cho phân loại; không dùng Decision Key/Domain Enum đóng; câu hỏi mơ hồ dùng phạm vi truy xuất thận trọng và chỉ hỏi lại khi ảnh hưởng đáng kể; đóng CF-OPEN-024F và hoàn tất A-09 ở mức chính sách, chuyển tham số định lượng/thuật toán chi tiết sang thiết kế kỹ thuật và kiểm thử.                                                                                                                                                                                                                                                                                                       |
| 3.3       | 23/11/2026 | Ghi nhận CF-DEC-029 theo lựa chọn B: dùng Structured Context Package làm cấu trúc dữ liệu trung gian theo từng lượt gọi AI; các nguồn được tách thành khối riêng và giữ nguồn gốc, phạm vi, trạng thái tương ứng; không tạo database hoặc bộ nhớ mới; đóng CF-OPEN-029A và mở CF-OPEN-029B về thứ tự ưu tiên chỉ dẫn/nguồn.                                                                                                                                                                                                                                                                                                                                                                                      |
| 3.4       | 23/11/2026 | Ghi nhận CF-DEC-030 và CF-DEC-031: xác nhận hai cơ chế Instruction Precedence/Source Authority độc lập; chọn Conversation History theo tuyến Main tổ tiên và ngữ cảnh hoạt động, giữ KB/SoT độc lập toàn Project; đóng CF-OPEN-029B/029C và mở 029D–029F.                                                                                                                                                                                                                                                                                                                                                                                                                                                        |
| 3.5       | 24/11/2026 | Ghi nhận CF-DEC-032 theo xác nhận của người dùng: phân loại Project Rule thành MANDATORY/OVERRIDABLE; Project Information là thông tin nền theo công tắc tổng; Project Skill là hướng dẫn có thể ngoại lệ; phân loại trước priority; bất biến nền tảng/bảo mật/quyền truy cập và thẩm quyền SoT nằm ngoài Project Rule; chat không trực tiếp thay đổi cấu hình đã lưu; yêu cầu cập nhật BranOS-00-0/CF-SRS-V6; đóng CF-OPEN-029D và tiếp tục 029E–029F.                                                                                                                                                                                                                                                          |
| 3.6       | 24/11/2026 | Ghi nhận CF-DEC-033 theo xác nhận của người dùng: chốt phạm vi `@Main` trong cùng Conversation, cho phép Main khóa chỉ đọc và Macro-Fork song song; yêu cầu chọn rõ Main/Chapter/Turn, loại trừ mặc định Turn đã tách/Sub-Branch chưa gộp, chỉ lưu metadata, kiểm tra quyền/vòng đời lúc gửi và đóng gói `EXPLICIT_REFERENCE`; giải quyết CF-OPEN-029E.1, mở CF-OPEN-029E.2 và ghi nhận phân tích Quote-to-Prompt ở trạng thái OPEN.                                                                                                                                                                                                                                                                             |
| 3.7       | 24/11/2026 | Ghi nhận CF-DEC-034 theo xác nhận của người dùng: cho phép Quote-to-Prompt từ mọi nguồn còn khả dụng và được cấp quyền trong cùng Project, kể cả Conversation khác, KB độc lập và SoT nếu hiển thị; bắt buộc Backend xác thực Project/quyền/trạng thái và tính toàn vẹn Quote tại thời điểm gửi; bảo toàn Turn hội thoại đang hoạt động khi khử trùng lặp; tiếp tục chốt chính sách Sub-Branch chưa gộp và các chi tiết Quote còn mở.                                                                                                                                                                                                                                                                            |
| 3.8       | 24/11/2026 | Làm rõ CF-DEC-034 không tự quyết định việc Quote từ Sub-Branch chưa gộp được đưa vào Project KB; ghi nhận tương tác còn mở giữa Quote block và quy tắc Main Turn tự động vào KB để tránh diễn giải sai CF-DEC-007.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| 3.9       | 24/11/2026 | Ghi nhận CF-DEC-035 theo xác nhận của người dùng: Quote từ Sub-Branch chưa gộp được lưu nguyên văn trong Turn nhưng không tự động lập chỉ mục Project KB; nội dung Main thông thường vẫn auto-KB; Promote cần xác nhận riêng và tạo mục KB độc lập; hỗ trợ nhiều Quote Block, chuyển thành văn bản thường khi chỉnh sửa; làm rõ Retroactive Branching; đóng CF-OPEN-029E.2 và chuyển schema/locator/hash/ngân sách Token sang A-11.                                                                                                                                                                                                                                                                              |
| 4.0       | 24/11/2026 | Ghi nhận CF-DEC-036 theo xác nhận của người dùng: đóng CF-OPEN-029F; chốt Prompt Envelope logic A–E, tích hợp Intent Context/Evidence Sufficiency, quy tắc xung đột KB/SoT và MANDATORY/OVERRIDABLE, Backend kiểm tra bất nhất cấu trúc SoT, Gemini phân tích mâu thuẫn ngữ nghĩa trong cùng lượt sinh phản hồi; tách chỉ dẫn khỏi dữ liệu và duy trì Provider Adapter; không gọi thêm LLM; chuyển ngân sách Token, cắt/cô đọng, cảnh báo, schema vật lý và serialization sang A-11.                                                                                                                                                                                                                             |
| 4.0.1     | 24/11/2026 | Hiệu chỉnh có xác nhận: tách Baseline khỏi CF-DEC-032–036 đang chờ đồng bộ SRS; chuyển CF-DEC-024–028 về đúng nhóm A-08/A-09; chuyển CF-DEC-029–036 về nhóm A-10; sửa ranh giới B/E và mục 9 của CF-DEC-036 để không khóa cứng ánh xạ A/C/E, giữ bất biến B/D không đưa vào system instruction; sửa phạm vi Project KB Ingestion của CF-DEC-035; chuẩn hóa mục lục, sổ CF-OPEN, trạng thái A-11 và lịch sử. Không thay đổi quyết định nghiệp vụ đã xác nhận.                                                                                                                                                                                                                                                     |
| 4.0.2     | 24/11/2026 | Corrective Update: rà soát và đồng bộ CF-SRS-V6 Rev 1.1 theo CF-DEC-000–036; cập nhật ma trận truy xuất; bổ sung dependency CF-OPEN-006 cho 030A/030E/030F; phân rã truy vấn lịch sử Main trong 030B; bổ sung 030G Prompt Execution Logging & Audit; tách CF-OPEN-031 cho Quote Persistence/KB Ingestion/Promotion; chuẩn hóa trạng thái CF-OPEN-005/006/007/020 và tiêu đề CF-OPEN-021; ghi nhận CF-OPEN-032 cho phần lỗi/hủy còn mở của xóa Main Stage độc lập. Không sửa nội dung quyết định CONFIRMED và không tạo quyết định nghiệp vụ mới.                                                                                                                                                                 |
| 4.0.3     | 24/11/2026 | Ghi nhận CF-DEC-037 theo lựa chọn B của người dùng: mặc định `gemini-3.8-flash` cho toàn bộ tác vụ sinh văn bản; giữ `gemini-embedding-2` 1.536 chiều; cấu hình model độc lập theo nhóm tác vụ; không fallback âm thầm; quy tắc kiểm soát 429 và minh bạch chính sách dữ liệu Free Tier. Đóng CF-OPEN-006A; tách CF-OPEN-006B (API/SDK) và CF-OPEN-006C (credential routing); cập nhật dependency A-11 và đánh dấu đồng bộ CF-SRS-V6 là REQUIRED/PENDING.                                                                                                                                                                                                                                                        |
| 4.0.4     | 24/11/2026 | Ghi nhận CF-DEC-038 theo lựa chọn A cho CF-OPEN-006B: Interactions API + `google-genai`, Stateless `store=false`, streaming Chat/internal event model, non-streaming Condensation khi cần, Embeddings API/Background Worker giữ nguyên; bổ sung PoC Gate, GenerateContent compatibility fallback có cấu hình (không né quota), credential isolation ở cấp Client, hủy tác vụ ở cấp ContextFlow và giới hạn Provider-side cancellation; bảo toàn CF-DEC-036 và không khóa vị trí Context Compiler. Đóng CF-OPEN-006B ở mức quyết định; PoC Gate vẫn PENDING; CF-OPEN-006C tiếp tục OPEN; cập nhật dependency A-11 và trạng thái đồng bộ CF-SRS-V6.                                                                |
| 4.0.5     | 24/11/2026 | Hoàn tất ghi nhận CF-DEC-038 theo xác nhận rõ ràng của người dùng với bốn lựa chọn con A–B–A–A: Client Factory theo request; Stateless native multi-turn history (B), ContextFlow lưu/phát lại chính xác Provider steps theo continuity chain và tách khỏi lịch sử Main tổ tiên theo CF-DEC-031; thu thập Token Usage thực tế, kiểm tra stream/non-stream/continuation và trạng thái usage thiếu; Context Condensation không mặc định bật, chỉ theo CF-OPEN-030C. Client Pool chỉ là tối ưu có điều kiện với credential ID/version, LRU/TTL và invalidation chủ động. Cập nhật dependency 030A/030B/030D/030E/030G; PoC Gate vẫn PENDING; CF-OPEN-006C tiếp tục OPEN và không được xử lý trong lần cập nhật này. |
| 4.0.6     | 24/11/2026 | Ghi nhận CF-DEC-039 theo xác nhận toàn bộ phương án A: Strict Credential Ownership; User Credential chỉ dùng Chat Main/Sub-Branch; Platform Credential dùng Project KB source/chunk và Query Embedding, Main Stage/Conversation Condensation, Context Condensation chỉ nếu CF-OPEN-030C xác nhận; tách Task Model Registry/Credential Resolver; cấm fallback chéo; xử lý lỗi và Retrieval PARTIAL khi Query Embedding không khả dụng; quota/tier theo Google Cloud Project; disclosure Free/Unknown; quản lý vòng đời Credential. Đóng CF-OPEN-006C và nhóm CF-OPEN-006; cập nhật dependency 030D/E/F/G và 031, giữ 030C/032 OPEN; PoC Gate CF-DEC-038 vẫn PENDING; CF-SRS-V6 Rev 1.1 đồng bộ REQUIRED/PENDING.  |
| 4.0.7     | 24/11/2026 | Bản phát hành lịch sử theo nhánh gộp cũ được người dùng duyệt: CF-DEC-040 — Provider Continuity Payload Isolation, Epoch & Deletion Lifecycle; CF-DEC-041 — Credential Security Boundary, Effective Privacy Tier, Usage Attribution & Outbox Recovery; CF-DEC-042 — Embedding Call Path, Retrieval Degradation & Auxiliary AI Task Routing; bổ sung CF-OPEN-033 — BYOK Terms and Public-Release Compliance Review. Giữ nguyên bản này làm lịch sử; không tái sử dụng mapping CF-DEC-040–042 của nhánh gộp trong nhánh tám quyết định hiện hành.                                                                                                                                                                  |
| 4.0.8     | 24/11/2026 | Corrective branch update trên baseline V4.0.6: khôi phục/duy trì nhánh tám quyết định riêng CF-DEC-040–047, không trộn mapping gộp của V4.0.7; chỉ xác nhận CF-DEC-043 theo phương án B sau khi bổ sung năm điều chỉnh về data minimization Core/FastAPI, lifecycle Usage Record và ADM-07, credential_tier snapshot/timestamp, KB_CHUNK_EMBEDDING và KB/batch/index attribution, dispatch condition/idempotency. Bổ sung CF-OPEN-033 là gate tuân thủ BYOK độc lập, OPEN và không chặn A-11. Cập nhật dependency CF-OPEN-030D/030G/031D và đánh dấu SRS Rev 1.2 REQUIRED/PENDING; không đồng bộ SRS trong phiên bản này. CF-DEC-040–042 và CF-DEC-044–047 vẫn PROPOSED; PoC Gate CF-DEC-038 vẫn PENDING.        |
| 4.0.9     | 24/11/2026 | Corrective baseline update trên V4.0.8: bảo toàn nội dung CF-DEC-000–039 và CF-DEC-043; bổ sung ghi chú phạm vi CF-DEC-000–007; sửa các tham chiếu CF-OPEN-006C đã được CF-DEC-039 giải quyết; làm rõ Context Condensation chưa bật mặc định; phân biệt phần kỹ thuật A-11 với các đề xuất CF-DEC-040/041; sửa CF-OPEN-032 về đúng CF-OPEN-022/CF-DEC-016; chuẩn hóa heading CF-DEC-039; bổ sung trạng thái CF-OPEN-006, PoC Gate và nhánh CF-DEC-040–047. Không thay đổi trạng thái CONFIRMED/PROPOSED và không đồng bộ SRS.                                                                                                                                                                                    |
| 4.1.0     | 24/11/2026 | Hoàn tất phân tích và lựa chọn theo ủy quyền: bổ sung ba phương án, so sánh và lựa chọn cho CF-DEC-040/041/042/044/045/046/047; giữ nguyên CF-DEC-043 CONFIRMED; bổ sung CF-DEC-048–051 để xử lý CF-OPEN-030C/032/005/007. Cập nhật tác động xuyên quyết định, continuity isolation/epoch/deletion, embedding recovery, effective privacy tier, credential boundary/key rotation, retrieval degradation, Sub-Branch Condense mapping, API/SSE và Export KB/SoT. Các lựa chọn mới mang trạng thái ASSISTANT-SELECTED, chưa giả định là user-confirmed. CF-OPEN-030/031 và CF-OPEN-033 vẫn OPEN; PoC Gate và SRS Rev 1.2 vẫn PENDING.                                                                              |
| 4.1.1     | 24/11/2026 | Khôi phục nguyên văn CF-DEC-019/037/038/039 và ghi chú hiệu chỉnh có truy vết. Phê chuẩn CF-DEC-040–042 và CF-DEC-044–051 sau hiệu chỉnh. Bảo toàn CF-DEC-043. CF-OPEN-030C/032/005/007 RESOLVED theo CF-DEC-048/049/050/051. CF-OPEN-030/031 và 033 tiếp tục OPEN. PoC Gate CF-DEC-038 PENDING và CF-SRS-V6 Rev 1.2 REQUIRED — PENDING.                                                                                                                                                                                                                                                                                                                                                                         |

---

Ngày 24/11/2026 đã đối chiếu hai bản SRS Rev 1.2 và cập nhật trạng thái hiện hành tại Mục 2.2. Dòng lịch sử V4.1.1 ghi trạng thái tại thời điểm phát hành Master Decision Notes.

## 18. Quy tắc cập nhật tài liệu

1.  Không sửa nội dung `CONFIRMED` nếu chưa có quyết định thay thế được người dùng xác nhận.
2.  Mọi thay đổi phải có mã quyết định, trạng thái, ngày xác nhận và lý do.
3.  Khi quyết định mới ảnh hưởng CF-SRS-V6, phải cập nhật BranOS-00-0 trước hoặc đồng bộ cùng đợt với các tài liệu phụ thuộc.
4.  Không biến phương án khuyến nghị thành quyết định chính thức trước khi người dùng lựa chọn.
5.  Không tự suy diễn chính sách xóa mềm, xóa cứng, khôi phục hoặc thời hạn lưu giữ khi chưa được xác nhận.
6.  Giữ rõ ranh giới giữa lịch sử hội thoại, Project Knowledge Base và Source of Truth.
7.  Corrective Update chỉ sửa sai lệch, thiếu sót đồng bộ hoặc tổ chức backlog; không mở lại quyết định `CONFIRMED`. Mọi điểm kỹ thuật hoặc hành vi còn mở phải được theo dõi bằng CF-OPEN và không trình bày như yêu cầu đã xác nhận.
