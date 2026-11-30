# ContextFlow V6 — CF-SRS-V6 Rev 1.2

Yêu cầu đề tài ContextFlow V6
Thiết kế và triển khai không gian làm việc AI với hội thoại phân nhánh và tri
thức dự án

**Phiên bản** Rev 1.2, hiệu chỉnh ngày 24/11/2026  
**Trạng thái** Đã đồng bộ CF-DEC-000–051 ở mức yêu cầu và chính sách. PoC Gate CF-DEC-038 PENDING. A-11 OPEN gồm CF-OPEN-030A/B/D/E/F/G và CF-OPEN-031A–031E. CF-OPEN-033 OPEN trước public release.

**Nguồn đối chiếu** _ContextFlow V6 — Master Decision Notes V4.1.1_

## Tóm tắt thay đổi Rev 1.2

Bản hiệu chỉnh Rev 1.2 áp dụng Master Decision Notes V4.1.1. CF-DEC-000–036 kế thừa baseline Rev 1.1, CF-DEC-037–051 được đối chiếu theo mapping của nhánh tám quyết định và bốn quyết định bổ sung. Phụ lục A ghi phạm vi đồng bộ, Phụ lục B ghi các cổng và gói kỹ thuật còn mở.

- **Hội thoại và vòng đời.** Cách ly continuity theo Turn/epoch, tạo hai epoch khi tách Turn, xử lý purge và khôi phục trạng thái khi hủy xóa. Xóa một Main Stage cho phép SKIP có cảnh báo và xác nhận cuối.
- **Credential và Usage.** Tách User và Platform Credential. Tính Effective Privacy Tier trước dispatch. Phân biệt Credential bị gỡ/thu hồi với xoay khóa hợp lệ và truy nguyên từng Provider Call.
- **Embedding và Retrieval.** Core độc quyền PostgreSQL, Outbox, retry và Index Generation. Cả hai tác vụ Embedding gọi Gemini qua FastAPI. Thiếu index chỉ báo PARTIAL theo chính sách CF-DEC-046.
- **Chapter và ngữ cảnh.** Hoãn Context Condensation sau V6. Giữ @Main/Quote nguyên vẹn, gợi ý Rollover khi gặp giới hạn History. Chỉ tái sử dụng Chapter Summary đã duyệt trong phạm vi cho phép.
- **SSE và Export.** Tạo Chat request idempotent, SSE có cursor và hủy riêng. Export Markdown/JSON tách KB/SoT, chặn khi Project DELETING và dọn file phía máy chủ.
- **Cổng còn mở.** PoC Gate CF-DEC-038 PENDING. A-11 OPEN gồm CF-OPEN-030A/B/D/E/F/G và CF-OPEN-031A–031E. CF-OPEN-033 OPEN trước public release.

## 3.1 Tên đề tài

Tên tiếng Việt. ContextFlow: Thiết kế và triển khai không gian làm việc AI với hội thoại phân nhánh
hai tầng, ngữ cảnh ba lớp và tri thức dự án.
Tên tiếng Anh. ContextFlow: Design and Implementation of an AI Workspace with Two-Tier
Conversations, Three-Layer Context, and Project Knowledge.

## 3.2 Nội dung đề xuất

### a) Bối cảnh mục tiêu và phạm vi

Bối cảnh. Khi làm một dự án qua nhiều lượt chat với AI, người dùng thường phải hỏi sâu về một ý, thử
phương án hoặc tra lại một quyết định. Hỏi tất cả trên luồng chính làm khó theo dõi công việc. Mở cuộc
trò chuyện mới lại buộc người dùng trình bày lại bối cảnh. Sau nhiều lần thảo luận, các câu trả lời cũ,
phương án đang cân nhắc và quyết định đang áp dụng cũng dễ bị lẫn với nhau.
Mục tiêu. Xây dựng ứng dụng Web để người dùng giữ mạch công việc trên Main, mở nhánh phụ theo
lượt, chọn nội dung có giá trị đưa vào kho tri thức dự án và tự xác nhận những quyết định chính thức. AI
chuẩn bị phản hồi theo phạm vi của người dùng, dự án và cuộc trò chuyện. Người dùng có thể tìm lại
quyết định và căn cứ còn khả dụng.

| Phạm vi                 | Nội dung                                                                                                                                                                                                                   |
| ----------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Triển khai trong đề tài | Chat văn bản với Gemini, Project/Conversation/Main Stage/Sub-Branch, Rollover không Genesis Block, ngữ cảnh ba lớp, Project KB, SoT, Hybrid Retrieval, @Main, Quote-to-Prompt/Promote, tìm kiếm, xuất dữ liệu và quản trị. |
| Giai đoạn sau           | Platform RAG và tải tài liệu. V6 hình thành Project KB từ hội thoại và nội dung do người dùng chọn/xác nhận.                                                                                                               |
| Ngoài phạm vi hiện tại  | AST và phân tích mã nguồn, IDE/môi trường chạy mã, tích hợp GitHub/Confluence/IDE, tác nhân thao tác máy tính, cộng tác thời gian thực và thanh toán.                                                                      |

#### Nội dung tài liệu

| Nội dung                                    | Mục     |
| ------------------------------------------- | ------- |
| Bối cảnh, mục tiêu và phạm vi               | a)      |
| Giải pháp đề xuất và mô hình dữ liệu        | b)      |
| Yêu cầu chức năng User/Administrator        | c)      |
| Quy tắc xử lý ngữ cảnh và truy xuất         | d)      |
| Thiết kế tổng thể và công nghệ              | e)      |
| Sản phẩm dự kiến và nhiệm vụ                | f)–g)   |
| Ma trận truy xuất quyết định và điểm còn mở | Phụ lục |

### b) Giải pháp đề xuất

#### Vai trò sử dụng

User (người dùng). Quản lý tài khoản, cấu hình AI cá nhân, tạo Project và Conversation, làm việc trên
Main hoặc Sub-Branch, chọn nội dung lưu vào Knowledge Base, chốt quyết định và xuất dữ liệu của
mình.
Administrator (quản trị viên). Quản lý trạng thái và vai trò tài khoản, khóa Gemini nền tảng, cấu hình
ngữ cảnh, thư viện mẫu, mẫu prompt, hạn mức cơ bản và trạng thái tác vụ AI.

#### Mô hình hội thoại hai tầng

- Project (dự án) thuộc một người dùng và chứa nhiều Conversation, cấu hình riêng, một Project
  Knowledge Base và một Source of Truth. Các Conversation trong cùng Project có thể truy xuất
  chung hai nguồn này theo quyền; lịch sử hội thoại vẫn độc lập theo từng Conversation.
- Conversation (cuộc trò chuyện) có lịch sử riêng, bắt đầu ở Main 1 và có thể có nhiều Main Stage.
  Rollover tạo Main Stage tiếp theo trong cùng Conversation; không tạo Genesis Block. Chapter nhóm
  các Turn liên tiếp trong một Main Stage.
- Sub-Branch (nhánh phụ) neo vào đúng một Turn trên Main. Một Turn có thể neo nhiều nhánh, mỗi
  nhánh có lịch sử riêng. Sub-Branch chưa gộp không tự động trở thành tri thức chung của Project.

#### Các nguồn dữ liệu của một dự án

| Nguồn                            | Dữ liệu lưu                                                                                                                      | Quy tắc sử dụng                                                                                                                                                                                          |
| -------------------------------- | -------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Conversation History             | Nội dung gốc Main/Sub-Branch, vị trí, thứ tự, quan hệ neo và tuyến Main tổ tiên.                                                 | Chọn cửa sổ hiện tại và Turn liên quan từ Main tổ tiên trong cùng Conversation. Loại nhánh anh em chưa gộp, nguồn đã xóa/tombstone và Macro-Fork ngoài tuyến kế thừa.                                    |
| Project Knowledge Base           | Knowledge Item/Chunk từ Main, phần Sub-Branch được chọn và xác nhận, bản cô đọng độc lập đã duyệt, metadata nguồn và trạng thái. | Dùng chung toàn Project theo quyền. Main Turn hợp lệ tự động vào KB, tách Turn khỏi Main làm xóa mềm mục tương ứng. Loại riêng Quote Block từ Sub-Branch chưa gộp khỏi auto-index. Promote cần xác nhận. |
| Source of Truth                  | Quyết định chính thức, phạm vi áp dụng, trạng thái, quan hệ thay thế, xác nhận User và căn cứ.                                   | Nguồn xác định quyết định hiện hành. Truy xuất quyết định cũ khi cần lịch sử, so sánh hoặc giải thích. Căn cứ mất khả dụng không làm quyết định tự mất hiệu lực.                                         |
| Explicit Reference / Quote Block | Metadata @Main, Quote snapshot nguyên văn và metadata nguồn trong Turn đích.                                                     | @Main cùng Conversation và có hiệu lực một Turn. Quote cùng Project. Core kiểm tra quyền, trạng thái và tính toàn vẹn. Quote từ Sub-Branch chưa gộp không auto-index.                                    |
| Tombstone                        | Định danh, loại đối tượng, nhãn tối thiểu, trạng thái và thời điểm xóa.                                                          | Dùng để truy nguyên và hiển thị nguồn không khả dụng. Không chứa nội dung gốc hoặc dữ liệu phục vụ RAG/Prompt.                                                                                           |

#### Vòng đời nội dung và căn cứ

| Sự kiện                             | Project Knowledge Base                                                                                                                                                   | Source of Truth                                                        |
| ----------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ---------------------------------------------------------------------- |
| Lưu Turn hoàn tất trên Main         | Tự động ghi nội dung Main đủ điều kiện vào KB theo quy tắc ingestion.                                                                                                    | Chỉ ghi quyết định khi User xác nhận theo USR-08.                      |
| Xác nhận gộp phần chọn ở Sub-Branch | Lưu phần chọn hoặc Note đã duyệt thành tri thức độc lập. Nội dung Main giữ nguyên.                                                                                       | Nội dung đã chọn có thể làm căn cứ cho quyết định được User chốt.      |
| Tách Turn khỏi Main                 | Xóa mềm mục tương ứng và loại khỏi RAG ngay khi thao tác có hiệu lực.                                                                                                    | Quyết định vẫn có hiệu lực, căn cứ có thể không còn khả dụng.          |
| Gộp lại Turn từng bị tách           | Chỉ khôi phục mục của Turn được chọn. Mục tương ứng với Turn bị bỏ qua vẫn xóa mềm.                                                                                      | Trạng thái quyết định được giữ.                                        |
| Quote từ Sub-Branch chưa gộp        | Lưu snapshot ở Turn đích. Loại riêng Quote Block khỏi auto-index. Câu hỏi Main thông thường và AI response vẫn auto-KB.                                                  | Quote không tạo hoặc thay đổi quyết định.                              |
| Promote Quote                       | Tạo mục KB độc lập từ snapshot sau xác nhận riêng, không Merge Sub-Branch.                                                                                               | Giữ nguyên SoT.                                                        |
| Xóa Main Stage hoặc Conversation    | Sau xác nhận cuối, xóa mềm mục nguồn theo USR-02A/02B. Luồng bảo toàn lưu tri thức độc lập trước. Luồng SKIP yêu cầu lựa chọn có cảnh báo. Giữ mục độc lập còn khả dụng. | Giữ quyết định. Hiển thị căn cứ đã xóa là không khả dụng.              |
| Xóa Project                         | Chặn retrieval ngay ở DELETING. Dọn KB, embedding và index bất đồng bộ.                                                                                                  | Vô hiệu hóa SoT của Project ngay, sau đó dọn theo phạm vi xóa Project. |

Vòng đời Provider Continuity. Khi xóa Main Stage, Conversation hoặc Project, phải xóa toàn bộ Provider Continuity Steps thuộc nguồn bị xóa, gồm User Request, model output, thought/signatures, metadata continuation và steps của AI Job cô đọng. Không lưu Provider steps trong tombstone. Quote snapshot ở Turn đích còn sống có vòng đời độc lập theo CF-DEC-015/035; nếu chính Turn đích/Conversation/Project đích bị xóa thì snapshot và steps thuộc đích bị xóa. Project DELETING chặn mọi ghi lại từ kết quả Provider đến muộn.

### c) Yêu cầu chức năng

#### Tài khoản dự án và hội thoại

#### USR-01 Tài khoản và phiên đăng nhập

- Đăng ký bằng email và mật khẩu, đăng nhập bằng email/mật khẩu hoặc Google OAuth 2.0, đăng
  xuất. Dùng JWT cho API cần xác thực.
- Cho sửa hồ sơ, lưu giao diện sáng/tối và đổi mật khẩu nếu tài khoản dùng mật khẩu.
- Sau đăng nhập, mở danh sách Project hoặc màn hình tạo Project nếu chưa có. Tài khoản vô hiệu hóa
  bị chặn ở các thao tác yêu cầu xác thực.

#### USR-02 Quản lý Project và Conversation

- Tạo, mở, đổi tên, chỉnh mô tả, lưu trữ hoặc bỏ lưu trữ Project. Khi khởi tạo, người dùng có thể lấy
  Rule và Skill từ mẫu.
- Tạo, mở, đổi tên và lưu trữ Conversation. Hiển thị Main Stage đang làm việc và thời điểm cập nhật.
  Mỗi Conversation bắt đầu ở Main 1.
- Cho xóa Project theo quyền sau khi hiển thị phạm vi ảnh hưởng và yêu cầu xác nhận cuối cùng
  không thể hoàn tác. Sau xác nhận, Project chuyển sang DELETING ngay; mọi truy cập, ghi dữ liệu,
  chat, truy xuất KB/SoT, tìm kiếm và Export mới bị chặn. Core chặn công bố Export cho Project đã DELETING. Dữ liệu thuộc Project được dọn bất đồng
  bộ; lỗi dọn giữ Project ở DELETING để tiếp tục thử lại/đối soát. Không hỗ trợ khôi phục sau xác
  nhận cuối cùng. Xóa Main Stage và Conversation thực hiện theo quy trình bảo toàn tri thức riêng
  dưới đây.

#### USR-02A Quy trình xóa Main Stage

1. Core kiểm tra quyền và lưu trạng thái trước khi khóa Main Stage ở chế độ chỉ đọc. Trạng thái cần khôi phục nếu hủy là `ACTIVE` hoặc `LOCKED_READONLY`.
2. Ở luồng bảo toàn, AI cô đọng Main Stage bằng Platform Credential qua Interactions API. Người dùng xem, sửa và xác nhận các đơn vị muốn giữ. Core lưu các bản đã xác nhận thành Knowledge Item độc lập. SoT tiếp tục theo luồng xác nhận USR-08.
3. Khi tác vụ lỗi bất ngờ, lưu tri thức bắt buộc thất bại, người dùng từ chối bản cô đọng hoặc hủy trước xác nhận cuối, Core thực hiện ABORT/UNLOCK và khôi phục đúng trạng thái trước khóa. Dữ liệu nguồn và mục KB gốc chưa bị xóa mềm. Core giữ Knowledge Item độc lập đã lưu thành công. Thử lại cùng thao tác phải tránh nhân bản dữ liệu. Kết quả AI đến muộn bị loại.
4. Người dùng có thể chủ động chọn `SKIP` bước cô đọng, kể cả khi Platform Credential hết quota ngày. UI cảnh báo tri thức chưa được bảo toàn sẽ mất khi xóa. Người dùng chấp nhận cảnh báo và xác nhận xóa cuối. Lỗi, từ chối hoặc hủy không tự chuyển sang `SKIP`.
5. Core chỉ xóa Main Stage và xóa mềm mục KB gốc sau xác nhận cuối. Luồng bảo toàn yêu cầu các đơn vị bắt buộc đã được xác nhận và lưu, luồng SKIP yêu cầu lựa chọn có cảnh báo. Mục KB gốc đã xóa mềm lập tức bị loại khỏi RAG. Tri thức độc lập vẫn còn theo quyền.
6. Core giữ tombstone tối thiểu gồm định danh, loại đối tượng, nhãn cần thiết, trạng thái và thời điểm xóa. Snapshot Quote thuộc Turn đích còn sống vẫn được giữ, liên kết nguồn chuyển sang không khả dụng. SoT giữ hiệu lực và ghi nhận căn cứ không còn khả dụng.
7. Xóa Provider Continuity Steps thuộc nguồn bị xóa cùng steps AI Job cô đọng phụ thuộc theo CF-DEC-041. Không lưu các step trong tombstone. Usage Record dùng tham chiếu nguồn mềm theo CF-DEC-043.

#### USR-02B Quy trình xóa Conversation

1. Trước khi xóa, hệ thống hiển thị phạm vi dữ liệu bị ảnh hưởng, khóa Conversation và các Main Stage thuộc Conversation ở chế độ chỉ đọc. Việc cô đọng được thực hiện riêng theo từng Main Stage bằng Platform Credential qua Interactions API, không gộp tất cả thành một bản duy nhất.
2. Mỗi Main Stage có trạng thái xử lý riêng: PENDING, PROCESSING, REVIEW_REQUIRED, SAVED, FAILED hoặc SKIPPED. Người dùng xem, chỉnh sửa và xác nhận bản cô đọng; với FAILED có thể thử lại hoặc chủ động bỏ qua sau cảnh báo. Hệ thống không tự chuyển FAILED thành SAVED hoặc tự bỏ qua.
3. Chỉ cho phép xác nhận xóa cuối cùng khi mọi Main Stage đã ở trạng thái SAVED hoặc SKIPPED. Nếu người dùng hủy toàn bộ quy trình trước xác nhận cuối cùng, Conversation được mở khóa; Main Stage và nội dung gốc không bị xóa; các đơn vị tri thức đã lưu thành công vẫn được giữ; các mục KB gốc chưa bị xóa mềm.
4. Sau xác nhận xóa cuối cùng, hệ thống xử lý các mục KB gốc theo CF-DEC-013, xóa Conversation và cây hội thoại con. Các đơn vị tri thức độc lập đã lưu, mục Sub-Branch đã gộp độc lập và Source of Truth tiếp tục được giữ theo quyền; căn cứ không còn khả dụng phải được thể hiện rõ.
5. Tham chiếu đến nguồn hội thoại bị xóa chuyển sang trạng thái không khả dụng theo CF-DEC-015. Tombstone chỉ giữ metadata tối thiểu, không giữ nội dung gốc và không được dùng làm dữ liệu truy xuất.
6. Phải xóa toàn bộ Provider Continuity Steps thuộc Conversation bị xóa, gồm steps của tất cả Main Stage/Sub-Branch và AI Job cô đọng, bao gồm thought/signatures và metadata continuation. Không lưu Provider steps trong tombstone. Quote snapshot gắn với Turn đích thuộc Conversation bị xóa cũng bị xóa theo Turn đích; snapshot gắn với Turn đích khác còn sống tiếp tục theo CF-DEC-015/035.

#### USR-02C Quy trình xóa Project

1. Trước xác nhận cuối cùng, hệ thống hiển thị Project và phạm vi dữ liệu bị ảnh hưởng. Xác nhận cuối cùng là thao tác không thể hoàn tác; hủy trước xác nhận không làm thay đổi dữ liệu.
2. Ngay sau xác nhận, Project chuyển sang DELETING. Backend chặn mọi thao tác đọc/ghi, chat, truy xuất Project KB/SoT, tìm kiếm và tạo Export mới thuộc Project; không chỉ ẩn Project trên giao diện.
3. Tác vụ nền dọn dữ liệu hội thoại, Project KB, Source of Truth, cấu hình Project, embedding, chỉ mục, cache, dữ liệu tác vụ AI, Export còn lưu trên máy chủ và tombstone thuộc Project. Tác vụ AI đang chạy phải bị hủy hoặc vô hiệu hóa; kết quả đến muộn không được ghi trở lại Project.
4. Nếu dọn dữ liệu thất bại, Project tiếp tục ở DELETING và tác vụ nền tiếp tục thử lại/đối soát. Chỉ khi toàn bộ phạm vi được dọn mới đánh dấu DELETED. Không hỗ trợ khôi phục sau xác nhận cuối cùng.
5. Dữ liệu cấp User, Personal Intelligence, User Credential, cấu hình/mẫu cấp nền tảng và Project khác không bị xóa theo Project. File Export người dùng đã tải về thiết bị cá nhân nằm ngoài khả năng xóa của ContextFlow.
6. Phải xóa toàn bộ Provider Continuity Steps thuộc Project, gồm thought/signatures, metadata continuation và steps của AI Job cô đọng; tuyệt đối không giữ các steps trong tombstone. Project DELETING phải chặn mọi Provider result đến muộn ghi lại dữ liệu hoặc tái tạo continuity chain.

**Sơ đồ 2. Vòng đời xóa Main Stage, Conversation và Project**

```mermaid
flowchart TD
    request{"Đối tượng được xác nhận xóa"}
    request --> main["Main Stage độc lập"]
    request --> conversation["Conversation"]
    request --> project["Project"]
    main --> lock["Khóa và lưu trạng thái trước đó"]
    lock --> choice{"Bảo toàn hoặc SKIP có cảnh báo"}
    choice -->|Lỗi, từ chối hoặc hủy| abort["ABORT và khôi phục trạng thái"]
    choice -->|Xác nhận cuối| remove["Xóa Stage và dọn steps"]
    conversation --> prepare["Khóa và xử lý riêng từng Main"]
    prepare -->|SAVED hoặc SKIPPED và xác nhận cuối| removeall["Xóa cây Conversation"]
    project -->|Xác nhận cuối| deleting["DELETING và chặn Export"]
    deleting --> cleanup["Dọn dữ liệu và file Export"]
    cleanup -->|Dọn xong| deleted["DELETED"]
```

#### USR-03 Trí thông minh cá nhân

- Quản lý thông tin, sở thích làm việc, chỉ dẫn và kỹ năng cá nhân ở cấp tài khoản. Có thể sao chép
  mẫu Persona rồi sửa bản cá nhân.
- Công tắc cấp tài khoản quyết định nguồn này có được xét ở các Project của người dùng hay không.
  Thay đổi áp dụng từ yêu cầu mới, còn nội dung đã lưu giữ nguyên.

#### USR-04 Trí thông minh dự án

- Quản lý Project Information, Project Rules và Project Skills. Project Information là thông tin nền
  thuộc Lớp 2; Project Rule được phân loại MANDATORY hoặc OVERRIDABLE; Project Skill là
  hướng dẫn có thể được ngoại lệ cục bộ trong phạm vi cho phép. Phân loại áp dụng trước priority;
  priority chỉ sắp xếp hoặc xử lý xung đột trong cùng nhóm.
- Công tắc tổng Project Intelligence bật/tắt toàn bộ nguồn Lớp 2, gồm Project Information và các
  Rule/Skill đang hiệu lực. MANDATORY chỉ áp dụng cho ràng buộc nghiệp vụ/kỹ thuật cấp Project;
  không thay thế bất biến nền tảng, bảo mật, quyền truy cập hoặc thẩm quyền Source of Truth. Yêu
  cầu chat không ghi đè MANDATORY và không trực tiếp sửa cấu hình đã lưu; người dùng thay đổi
  Rule/Skill/Profile tại màn hình cài đặt có thẩm quyền.

#### USR-05 Chat trên Main

- Gửi câu hỏi văn bản ở chặng hoạt động, nhận nội dung theo luồng SSE và hiển thị Markdown, bảng, đoạn mã có tô sáng hoặc công thức hợp lệ. Cho xem lại, sao chép và tạo nhánh từ Turn đã lưu.
- Core lưu kết quả hoàn tất vào đúng Turn, Main Stage và Chapter. Turn còn thuộc Main được đưa vào Project Knowledge Base tự động. Turn đã lưu giữ nguyên nội dung khi tách theo USR-09. Quote Block từ Sub-Branch chưa gộp được xử lý theo ngoại lệ riêng tại USR-12; không loại toàn bộ Turn Main chỉ vì Turn có Quote Block.
- Chat Main sử dụng User Credential của chính User sở hữu yêu cầu qua Interactions API; không dùng Platform Credential thay thế. Khi User Credential thiếu, bị REMOVED/REVOKED, sai hoặc Provider từ chối, Chat Generation bị chặn và giao diện hiển thị hướng xử lý phù hợp. Quản lý Credential chi tiết theo USR-15.

#### USR-06 Nhánh phụ theo Turn

- Tạo và đặt tên Sub-Branch từ một Turn neo trên Main. Một Turn có thể neo nhiều nhánh. Mỗi nhánh có lịch sử riêng và có thể xem nguồn kế thừa. Main và Sub-Branch truy xuất cùng Project KB và SoT theo quyền. Tri thức độc lập đã xác nhận có vòng đời riêng với nguồn nhánh.
- Cho lưu trữ nhánh để đọc, xóa một Turn hoặc xóa toàn bộ nhánh theo quyền. Xóa nhánh purge mọi Provider Continuity Step của nhánh. Xóa một Turn purge step thuộc nguồn đó, đánh dấu epoch hiện hành `INVALIDATED` và mở epoch mới từ Turn chuẩn còn hợp lệ. Xóa Provider steps của AI Job cô đọng gắn với nguồn bị xóa.
- Chat Sub-Branch dùng User Credential của chính người gửi. Nhánh có continuity chain riêng. Seed theo Turn neo và phạm vi Turn hợp lệ của CF-DEC-031/040, không replay lịch sử Main cha hoặc nhánh anh em ngoài phạm vi. Knowledge Item đã được lưu độc lập vẫn có thể được truy xuất theo quyền và trạng thái.

#### Gộp tri thức xác nhận quyết định và tách lượt

#### USR-07 Chọn lọc và gộp nội dung Sub-Branch

1. Cherry-pick nguyên văn cho phép người dùng chọn một hoặc nhiều tin nhắn/Turn để sao chép hoặc trích dẫn. Thao tác này không gọi AI. Promote một Quote nguyên văn vào Project KB yêu cầu hành động xác nhận riêng theo USR-12.
2. Khi người dùng yêu cầu AI Condense, `SUB_BRANCH_CHERRY_PICK_CONDENSE` chỉ gửi phần đã chọn, `SUB_BRANCH_CONDENSE_ALL` gửi toàn bộ nhánh được phép. Cả hai dùng Platform Credential, Interactions API và Task Model Registry. User xem tập nguồn và bản nháp `Condensed Context Note`, có thể sửa rồi xác nhận.
3. Core lưu Note đã xác nhận thành Knowledge Item độc lập trong Project KB với quan hệ nguồn. Main và Sub-Branch cùng truy xuất mục này qua Hybrid Retrieval nếu còn quyền và khả dụng. Nếu User chọn gộp lại một Turn từng tách từ Main, khôi phục mục tương ứng theo USR-09 và tránh tạo mục khả dụng trùng. Turn không chọn tiếp tục xóa mềm.
4. Gộp tri thức giữ nguyên nội dung Turn đang hiển thị trên Main. Tri thức có thể làm căn cứ cho SoT, còn thay đổi SoT áp dụng USR-08.

Ngoại lệ. Khi hủy ở bước xem trước, KB giữ nguyên. Nguồn mất quyền, bị xóa hoặc thay đổi yêu cầu người dùng kiểm tra lại tập chọn. Promote Quote không tự đổi trạng thái Merge của Sub-Branch.

#### USR-08 Chốt bổ sung hoặc thay thế quyết định

1. Người dùng hoặc AI có thể đề xuất phương án. Khi hệ thống tìm thấy quyết định hiện hành liên
   quan, quyết định và phạm vi áp dụng được đưa vào Prompt của lượt trả lời kế tiếp để AI hỗ trợ người
   dùng chọn bổ sung hoặc thay thế. SoT là nguồn xác định quyết định hiện hành; quyết định cũ chỉ
   được truy xuất khi câu hỏi cần lịch sử, so sánh hoặc giải thích thay đổi.
2. Người dùng xác nhận rõ trong chat hoặc chọn phương án để chốt. Bổ sung tạo quyết định cho phạm
   vi được xác nhận; thay thế cập nhật quyết định hiện hành trong phạm vi người dùng chỉ định. Nếu có
   nhiều quyết định liên quan hoặc chưa rõ đích, hệ thống yêu cầu người dùng xác định lại.
3. Core kiểm tra quyền, trạng thái và quan hệ thay thế trước khi ghi Source of Truth. Mỗi quyết định có
   thể tham chiếu căn cứ trong Project Knowledge Base. Khi căn cứ bị xóa mềm hoặc nguồn không còn
   khả dụng, quyết định vẫn giữ hiệu lực; AI phải thể hiện tình trạng căn cứ thay vì tự thu hồi quyết
   định.
   Giới hạn ghi. Phương án trong chat chỉ có hiệu lực khi người dùng chốt. Hủy hoặc tiếp tục thảo luận giữ
   nguyên quyết định hiện hành. Thao tác cập nhật Source of Truth không sửa nội dung Turn Main đã lưu.
   V6 không sử dụng luồng Squash & Patch hoặc lưu phiên bản riêng cho thao tác xác nhận tri thức.

#### USR-09 Tách lượt lạc đề từ Main

1. Trong chặng đang hoạt động, chọn một nhóm Turn liên tiếp sau Turn neo, xem trước tập lượt và
   nhánh sẽ tạo. Core kiểm tra quyền, Project, Conversation, chặng và các quan hệ phụ thuộc. Nếu thao
   tác làm hỏng quan hệ neo, yêu cầu chọn lại.
2. Sau xác nhận, tạo Sub-Branch và chuyển nhóm Turn theo đúng thứ tự. Lượt rời khỏi danh sách
   Main. Các mục Project KB tương ứng bị xóa mềm và phải bị loại khỏi RAG ngay khi thao tác có
   hiệu lực, kể cả khi chỉ mục dẫn xuất chưa kịp đồng bộ.
3. Người dùng có thể đọc hoặc xóa Turn trong Sub-Branch theo quyền. Khi gộp lại, chỉ các Turn được
   chọn mới được khôi phục để RAG sử dụng; Turn bị bỏ qua tiếp tục xóa mềm. Việc tách, xóa hoặc
   giữ phần nguồn trong nhánh không tự thu hồi hoặc thay đổi quyết định đã chốt trong Source of
   Truth.
   Ví dụ kiểm tra hành vi. Tách A và B khỏi Main khi A là căn cứ cho quyết định D. RAG loại A và B ngay khi tách có hiệu lực, còn D tiếp tục là quyết định hiện hành trong SoT. Nếu người dùng chỉ chọn B khi gộp, B được khôi phục cho RAG và A vẫn xóa mềm.
4. Retroactive Branching đánh dấu epoch Main hiện hành `INVALIDATED` và khởi tạo hai epoch mới độc lập cho tuyến Main còn lại và Sub-Branch mới. Dựng lại từ Conversation Turns còn hợp lệ của từng tuyến, gồm các Turn Main còn hợp lệ sau điểm tách. Không cắt giữa chuỗi rồi phát lại suffix raw steps cũ. Áp dụng CF-DEC-031/040/041.

#### Chuyển chặng điều hướng và xuất dữ liệu

#### USR-10 Rollover và chuyển chặng

- Cho người dùng chủ động thực hiện Rollover để kết thúc Main Stage đang làm việc và tạo Main
  Stage tiếp theo trong cùng Conversation. V6 không tạo, lưu hoặc gắn Genesis Block; không có bước
  Handover Checklist bắt buộc để tạo khối bàn giao cố định.
- Main Stage mới không nhận một bản tóm tắt bàn giao cố định làm bộ nhớ. Ở mỗi yêu cầu chat,
  Context Compiler lựa chọn ngữ cảnh từ Conversation History, Project Knowledge Base và Source of
  Truth theo quyền, mức liên quan, trạng thái nguồn và giới hạn mô hình. Main Stage nguồn được giữ
  theo chính sách vòng đời đã xác nhận; không tự sao chép toàn bộ lịch sử sang chặng mới.
- Khi cần khảo sát hướng khác, người dùng có thể tạo Macro-Fork thành các tuyến Main song song từ
  cùng chặng nguồn. Mỗi tuyến có lịch sử riêng; không tạo Genesis Block. Người dùng tham chiếu nội
  dung Main còn khả dụng qua @Main trong cùng Conversation hoặc Quote-to-Prompt trong phạm vi
  cùng Project.

#### USR-11 Living Outline và Chapter

- Living Outline hiển thị cây Main Stage, Chapter, Turn và Sub-Branch để điều hướng. Các Turn của một Chapter nằm liên tiếp. Người dùng có thể tạo, đổi tên, tách, gộp và điều chỉnh ranh giới Chapter.
- `CHAPTER_TOPIC_DETECTION` đề xuất phân chương và `CHAPTER_SUMMARY_GENERATION` tạo Chapter Summary. Hai tác vụ dùng Platform Credential, Interactions API và Task Model Registry. Core kiểm tra quyền/trạng thái và lưu kết quả. Người dùng xem, duyệt hoặc sửa Chapter Summary.
- Theo CF-DEC-048, Context Compiler chỉ tái sử dụng Chapter Summary đã lưu và đã được người dùng xem/duyệt hoặc tự sửa. Chapter phải thuộc Main tổ tiên và nằm ngoài Active Window, trong khi ngân sách History thiếu chỗ cho nguyên văn. Gắn nhãn `CHAPTER_SUMMARY` và giữ nguồn gốc. Summary không thay Active Window, SoT, @Main hoặc Quote. Luồng gửi Chat không gọi Gemini sinh summary đột xuất.
- Thu gọn hoặc mở rộng Chapter chỉ thay đổi cách hiển thị.

#### USR-12 Context Box và tra cứu hội thoại

- Context Box liệt kê tóm tắt ngắn từ các vị trí quan trọng và là cơ chế điều hướng đến nguồn, không
  phải kho tri thức. Mở Context Box chỉ phục vụ xem/điều hướng, không tự động nạp nội dung vào
  Prompt. Người dùng có thể mở rộng để đọc, chọn mục để nhảy đến đúng Turn/đoạn nguồn; khi Turn
  được tách, hệ thống lần theo vị trí mới bằng định danh nguồn. Hiển thị rõ khi nguồn đã mất hoặc
  không còn quyền.
- Dùng Command Palette (Ctrl + K) tìm theo từ khóa trong dữ liệu người dùng được phép. Kết quả
  hiển thị loại nguồn, vị trí và đoạn trích còn khả dụng. @Main cho phép chọn rõ Main Stage, Chapter
  hoặc Turn còn khả dụng trong cùng Conversation, bao gồm Main đã khóa chỉ đọc sau Rollover và
  Main thuộc tuyến Macro-Fork song song. Tham chiếu chỉ có hiệu lực cho Turn hiện tại, lưu metadata
  thay vì sao chép toàn bộ Main; Backend xác thực quyền và trạng thái tại thời điểm gửi.
- Mở nguồn ở Dual-Pane trong khi giữ bản nháp câu hỏi. Người dùng chủ động chọn đoạn văn bản
  bằng Quote-to-Prompt. Quote có thể lấy từ nguồn còn khả dụng mà người dùng có quyền truy cập
  trong cùng Project, kể cả Conversation khác, Sub-Branch, mục KB độc lập hoặc bản ghi SoT nếu
  giao diện hỗ trợ hiển thị. Backend xác thực Project, quyền, trạng thái và tính toàn vẹn nội dung tại
  thời điểm gửi.

Quy tắc Quote Block và chia sẻ Project KB

1. Một Turn có thể chứa nhiều Quote Block độc lập. Mỗi Block có nội dung snapshot, metadata nguồn
   và trạng thái xác thực riêng. Quote chỉ đọc đối với nguồn; người dùng không thể sửa nội dung gốc thông
   qua Quote.
2. Nếu người dùng chỉnh sửa văn bản bên trong một Quote Block trước khi gửi, Block đó chuyển thành
   văn bản thông thường và hệ thống gỡ trạng thái Quote cùng metadata/liên kết nguồn của riêng Block đã
   chỉnh sửa. Các Quote Block khác không bị ảnh hưởng.
3. Quote từ Sub-Branch chưa gộp được phép dùng để phân tích trong Prompt. Khi gửi thành công, hệ
   thống lưu nguyên văn Quote snapshot và metadata nguồn tại Turn đích. Nếu nguồn bị xóa về sau,
   snapshot vẫn được giữ; liên kết nguồn chuyển sang không khả dụng theo CF-DEC-015.

4. Chỉ Quote Block có nguồn từ Sub-Branch chưa gộp mới bị loại khỏi tự động tạo mục/Chunk, Full-
   Text Search và Embedding của Project KB. Ngoại lệ không áp dụng cho toàn bộ Turn: văn bản Main
   thông thường và câu trả lời AI trên Main vẫn tự động vào KB theo baseline.
5. Muốn đưa chính đoạn Quote từ Sub-Branch chưa gộp vào Project KB phải có xác nhận riêng qua
   Promote Quote to Project KB hoặc luồng chọn lọc tương đương. Kết quả là mục KB độc lập, không
   Merge Sub-Branch. Promote sử dụng Quote snapshot đã lưu tại Turn đích, không đọc lại hoặc khôi phục
   nguồn; nếu nguồn đã bị xóa, snapshot vẫn có thể được dùng theo quyền ghi KB và Project đích còn khả
   dụng, còn liên kết nguồn vẫn hiển thị không khả dụng. Nếu dùng Cherry-pick/Condense, phải phân biệt
   bản cô đọng đã xác nhận với Quote nguyên văn; hai kết quả không được mô tả là tương đương.
6. Quote Block không tự trở thành quyết định chính thức và không ghi đè Project Rule hoặc Source of
   Truth. Promote kiểm tra quyền ghi KB và Project còn khả dụng; thao tác Promote không thay đổi trạng
   thái Merge của Sub-Branch.
   Provider Continuity Chain và Quote lịch sử

- Continuity Chain chỉ lưu/replay yêu cầu gốc của User tại Turn tương ứng, Quote snapshot gắn với chính Turn đó (nếu có) và Provider-native model output steps cần thiết để tiếp tục multi-turn, gồm thought/signatures nếu Provider có.
- Quote User gửi trong request hiện tại thuộc D — KNOWLEDGE & EVIDENCE DATA, dưới EXPLICIT_REFERENCE, sau khi Backend xác thực quyền, Project, trạng thái nguồn và tính toàn vẹn.
- Quote snapshot lịch sử trong Continuity Chain được đóng khung như trích dẫn lịch sử của đúng Turn gốc; không nhập vào B — CURRENT USER REQUEST, không trộn vào EXPLICIT_REFERENCE của request hiện tại và không xem là Quote mới của Turn hiện tại.
- Continuity Chain không lưu/replay dynamic context cũ: C (Personal/Project Intelligence, Rules/Skills), Project KB/candidate cũ, SoT, @Main đã phân giải, E (Intent/Evidence/Retrieval/Response Instructions) hoặc dữ liệu quyền/trạng thái có thể thay đổi. Các nguồn này phải được xác thực, truy xuất và biên dịch lại ở mỗi request.
- Nếu Turn đã nằm trong native step chain thì không lặp lại cùng User Request/Provider steps trong Conversation History bổ sung. Provider steps là dữ liệu kỹ thuật, không phải nội dung hội thoại hiển thị, KB, SoT hoặc chỉ dẫn có thẩm quyền.

#### USR-13 Chỉ báo ngữ cảnh và mức sử dụng

- Hiển thị nguồn ngữ cảnh đang được xét, Rule/Skill hiệu lực, vị trí trong cây hội thoại và số Turn. Khi cắt giảm History do vượt ngân sách, UI nhận `rollover_suggested` và gợi ý chuyển chặng theo USR-10. Quyết định chuyển chặng thuộc người dùng.
- Hiển thị Token Usage thực tế do Provider trả về cùng trạng thái `AVAILABLE`, `PARTIAL` hoặc `UNAVAILABLE`. Hiển thị riêng số ước lượng trước request nếu có.
- Core ghi Usage Record theo từng Provider Call thực sự được dispatch. `provider_call_id` duy nhất cho lần gọi, `correlation_id` liên kết các Call trong thao tác. Core chụp `credential_tier`, Credential ID/version và Owner Scope lúc dispatch. ID Project nghiệp vụ tách khỏi tham chiếu Google Cloud Project. Nội dung chi tiết và vòng đời theo CF-DEC-043 và mô hình dữ liệu.
- Trước dispatch, Core lập kế hoạch các tác vụ gửi dữ liệu, phân giải User Credential và Platform Credential cần dùng, tính `effective_privacy_tier` và kiểm tra disclosure/xác nhận trước Call đầu tiên. Tier tổng hợp là `FREE` nếu có Call Free, `UNKNOWN` nếu có Call Unknown và không có Call Free, `PAID` nếu mọi Call đều Paid. Thao tác kết thúc mà chưa gửi Call nào là `NOT_DISPATCHED`. Sau thực thi, ghi nhận tier từ các Call đã dispatch.
- Nếu Chat dùng User Credential Paid và Platform Credential Free/Unknown, UI vẫn hiển thị cảnh báo Unpaid Services và nêu rõ các nhóm tác vụ Platform áp dụng, gồm Query Embedding, KB Chunk Embedding và Condensation. Người dùng xác nhận theo CF-DEC-044 trước lần gửi dữ liệu qua tier có cảnh báo, và xác nhận lại khi phiên bản disclosure, credential, tier hoặc phạm vi thay đổi đáng kể.
- Khuyến cáo sử dụng Free/Unknown theo disclosure và không gửi dữ liệu nhạy cảm, bí mật hoặc thông tin cá nhân qua Unpaid Services. `store=false` điều khiển việc lưu Interaction phía API. Điều kiện thị trường và Paid Services tại EEA/Switzerland/UK áp dụng theo kết luận CF-OPEN-033 trước public release.

#### USR-14 Xuất dữ liệu

- Cho xuất Conversation hoặc Project Archive thành Markdown hoặc JSON trong phạm vi quyền. Conversation giữ thứ tự, cấu trúc Main Stage/Chapter/Turn/Sub-Branch và tham chiếu còn được phép. Quote snapshot đã gửi đi theo Turn đích còn khả dụng.
- Project Archive có hai phần riêng Project Knowledge Base và Source of Truth trong Markdown, tương ứng `project_knowledge_base` và `source_of_truth` trong JSON. KB gồm mục còn quyền truy cập, nội dung, loại/trạng thái, mốc thời gian, nguồn và quan hệ. SoT gồm bản ghi hiện hành/lịch sử còn quyền, trạng thái, thời điểm xác nhận, căn cứ và quan hệ thay thế. Căn cứ đã xóa ghi `UNAVAILABLE`, trong khi bản ghi SoT vẫn được xuất.
- Core kiểm tra quyền và Project state khi tạo Export. Chặn ngay mọi yêu cầu tạo mới khi Project `DELETING`, không công bố file vừa sinh cho Project đó và dọn các file Export còn lưu phía máy chủ trong quy trình xóa.
- Loại dữ liệu xóa mềm, dữ liệu ngoài quyền, Genesis Block, vector/chỉ mục, Outbox, Provider Continuity Payload, secret Credential/DEK/KEK, Prompt Audit payload, internal log và Usage Record chi tiết. Tombstone, nếu cần cho tham chiếu, chỉ xuất metadata tối thiểu. Xuất hồ sơ Personal Intelligence và Rules/Skills theo chức năng riêng. V6 không hỗ trợ nhập dữ liệu phục hồi.

#### USR-15 Quản lý User Credential

- User được phép thêm, kiểm tra kết nối/tính hợp lệ, thay thế và gỡ User Credential của chính tài khoản. Credential mới phải được kiểm tra trước khi kích hoạt/thay thế.
- Frontend chỉ nhận trạng thái hoặc giá trị đã che; không trả API Key nguyên văn sau khi lưu. Administrator không được đọc bí mật của User Credential; Credential của User này không được dùng cho User khác.
- User Credential chỉ dùng cho Chat Main và Chat Sub-Branch của chính User. Khi User gỡ Credential, Core chuyển trạng thái thành `REMOVED` và chặn Chat Generation mới ngay lập tức; không fallback sang Platform Credential. `REVOKED` cũng là trạng thái không hợp lệ cho request mới.
- Khi Credential được thay thế hợp lệ, phiên bản cũ chuyển `ROTATED`. Kết quả của request đã dispatch trước thời điểm rotation không bị hủy chỉ vì version hiện tại thay đổi; chỉ được chấp nhận nếu request khởi tạo hợp lệ và quyền, User/Project/Conversation/Source, trạng thái không DELETING/vô hiệu hóa và điều kiện tác vụ vẫn đạt. Với Embedding/Index, Index Generation và source version phải còn khớp.
- Kết quả đến muộn từ Credential `REMOVED`/`REVOKED`, Project DELETING, nguồn mất hiệu lực hoặc tác vụ đã hủy bị từ chối. Khi gỡ User Credential, Core hủy request theo hợp đồng SSE và vô hiệu hóa chain phụ thuộc. Owner thực hiện thu hồi khóa tại Google theo CF-DEC-045.

#### Quản trị và giao diện sử dụng

#### ADM-01 Tài khoản và vai trò

Administrator đăng nhập Admin Portal để tìm và xem thông tin tài khoản, phương thức đăng nhập,
trạng thái hoạt động, kích hoạt hoặc vô hiệu hóa và quản lý vai trò. Giao diện quản trị chỉ hiển thị thông
tin nghiệp vụ cần cho các thao tác được cấp quyền. Hội thoại riêng của người dùng nằm trong phạm vi
quyền sở hữu của Project.

#### ADM-02 Cấu hình Gemini và Provider

ContextFlow V6 sử dụng hai nhóm Credential độc lập; quyền sở hữu nghiệp vụ không chuyển giao giữa các nhóm:

| Nhóm tác vụ                                                                                     | Credential                                   | Model/API và ranh giới                                                                                                                                         |
| ----------------------------------------------------------------------------------------------- | -------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Chat Main / Chat Sub-Branch                                                                     | User Credential do User sở hữu               | Interactions API; model mặc định `gemini-3.8-flash`; `stream=true`; chỉ dùng Credential của User sở hữu yêu cầu.                                               |
| Main Stage / Conversation Condensation                                                          | Platform Credential do Administrator quản lý | Interactions API; model mặc định `gemini-3.8-flash`; `stream=false` khi cần đầu ra hoàn chỉnh/structured output.                                               |
| Project KB Chunk Embedding                                                                      | Platform Credential                          | Gemini Embeddings API riêng; `gemini-embedding-2`, vector 1.536 chiều; Core Worker gọi FastAPI để thực hiện Provider call.                                     |
| Project KB Query Embedding                                                                      | Platform Credential                          | Cùng model/chiều/không gian vector với KB Chunk Embedding; Core gọi FastAPI đồng bộ trước khi Core truy vấn pgvector.                                          |
| Cherry-pick nguyên văn                                                                          | Không cần Gemini Credential                  | Sao chép/trích dẫn. Promote nguyên văn theo USR-12.                                                                                                            |
| Sub-Branch AI Condense                                                                          | Platform Credential                          | `SUB_BRANCH_CHERRY_PICK_CONDENSE` hoặc `SUB_BRANCH_CONDENSE_ALL` qua Interactions API và Task Model Registry. Note được xác nhận thành Knowledge Item độc lập. |
| Chapter Topic Detection / Chapter Summary Generation                                            | Platform Credential                          | Interactions API + Task Model Registry; kết quả được Core kiểm tra và lưu.                                                                                     |
| Context Condensation giữa phiên Chat                                                            | Không dispatch trong V6                      | `DEFERRED — Post-V6` (CF-DEC-048). Tái sử dụng Chapter Summary đã lưu theo USR-11.                                                                             |
| Intent Resolution, Full-Text Search, Exact Lookup, RRF, Final Ranking, Context Package Assembly | Không cần Gemini Credential                  | Tác vụ Backend/PostgreSQL; không gọi Gemini chỉ để thực hiện xử lý nội bộ.                                                                                     |

Administrator quản lý Platform Credential; User quản lý User Credential của chính tài khoản. Administrator không được đọc giá trị bí mật User Credential. Không dùng User Credential thay Platform Credential, Platform Credential thay User Credential hoặc Credential của User khác. Không fallback chéo khi thiếu khóa, bị thu hồi, lỗi hoặc hết quota.

Model Selection và Credential Selection là hai cơ chế độc lập: Task Model Registry chọn model theo Task Type; Credential Resolver chọn Credential theo Task Type và Owner Scope (`PLATFORM`/`USER`). Model fallback chỉ thực hiện khi Administrator cấu hình rõ và phải giữ nguyên Credential Owner Scope; không dùng đổi model/API/Key để né quota hoặc rate limit.

API/SDK: Interactions API + Google Gen AI Python SDK (`google-genai`) là lựa chọn chính; vận hành Stateless với `store=false`, không dùng `previous_interaction_id`. Chat Main/Sub-Branch dùng streaming; Main Stage/Conversation Condensation có thể non-streaming khi cần đầu ra hoàn chỉnh. GenerateContent chỉ là compatibility mode có cấu hình nếu PoC chứng minh Interactions API có giới hạn chặn. Project KB Embedding tiếp tục dùng Embeddings API riêng, không chuyển sang Interactions API. Client Factory tạo Client theo từng request/credential context; không triển khai Client Pool dài hạn mặc định.

Core mã hóa API Key bằng DEK và lưu ciphertext, wrapped DEK và phiên bản KEK. KEK nằm ngoài PostgreSQL. Khi xoay KEK, bọc lại DEK theo phiên bản mới và giữ khả năng giải mã trong thời gian chuyển đổi. Chỉ chuyển hoàn tất sau khi mọi Credential đang hoạt động có thể giải mã bằng phiên bản mới. FastAPI nhận API Key theo request qua HTTPS nội bộ xác thực danh tính dịch vụ, giữ trong bộ nhớ request và che khỏi log, exception và telemetry. Frontend nhận trạng thái hoặc giá trị đã che.

Tier gắn với Google Cloud Project và được chụp theo từng Call. Core áp dụng công thức tier tổng hợp, xác nhận disclosure trước dispatch và UI mixed-tier theo USR-13. PoC Gate CF-DEC-038 ở trạng thái PENDING cho việc pin SDK/API version và triển khai phụ thuộc Provider.

#### ADM-03 Cấu hình biên dịch ngữ cảnh

Quản lý cấu hình biên dịch ngữ cảnh và các tham số nền tảng đã được phê duyệt. Hai công tắc Personal Intelligence và Project Intelligence được quản lý độc lập theo đúng cấp tài khoản/Project. Task Model Registry quản lý model theo Task Type; Credential Resolver quản lý Credential theo Owner Scope. Hai cơ chế không được gộp làm một.

Model sinh văn bản mặc định là `gemini-3.8-flash`; Project KB Embedding dùng `gemini-embedding-2`, vector 1.536 chiều. Fallback model chỉ dùng khi Administrator cấu hình rõ. Không tự động chuyển model/API/Credential để né quota. Ngân sách Token, thuật toán cắt giảm, Prompt Caching, schema vật lý và serialization tiếp tục thuộc A-11.

Context Condensation `DEFERRED — Post-V6`. Áp dụng giảm History xác định và tái sử dụng Chapter Summary theo USR-11 khi đủ điều kiện. Vị trí vật lý Context Compiler/Prompt Builder, tham số ngân sách và serialization thuộc A-11. Core là thành phần duy nhất truy cập PostgreSQL.

#### ADM-04 Thư viện mẫu

Tạo, liệt kê, sửa và xóa mẫu Persona, Project Rule và Project Skill. Mỗi mẫu có tên, mô tả và nội dung.
Người dùng tùy chỉnh bản sao. Việc sửa hoặc xóa mẫu quản trị giữ nguyên các bản sao đã lưu.

#### ADM-05 Mẫu prompt AI

Quản lý mẫu prompt cho các tác vụ sinh văn bản đã được xác nhận gồm Chat, Main Stage/Conversation Condensation, AI Condense của Sub-Branch và hai tác vụ Chapter. Dùng Task Model Registry và Credential Resolver. Intent Resolution và các bước nội bộ của Retrieval/Context Package Assembly do Backend thực hiện theo CF-DEC-028/039. Prompt A–E giữ B và D ở đúng vai trò, không đưa B hoặc dữ liệu D vào `system_instruction` như chỉ dẫn nền tảng. Đổi mẫu giữ kết quả đã sinh và cấu hình tác vụ đã nhận. Context Condensation được hoãn sau V6.

#### ADM-06 Trạng thái tác vụ

Hiển thị tác vụ chờ, đang xử lý, hoàn tất hoặc lỗi. Cho tra loại việc, mã đối tượng liên quan và thông báo
phù hợp để nhận biết lỗi sinh phản hồi, cô đọng, lập chỉ mục, Promote Quote, dọn dữ liệu hoặc phân
chương.

#### ADM-07 Hạn mức sử dụng cơ bản

Cho đặt, sửa hoặc bỏ hạn mức phù hợp cho token tài khoản, số Rule/Skill và dung lượng dữ liệu của
Project hoặc tài khoản. Hiển thị mức đã dùng và báo khi hạn mức chặn yêu cầu hoặc việc tạo dữ liệu.
Thanh toán và hạn ngạch hạ tầng nằm ngoài phạm vi.

Bộ đếm hạn mức tài khoản có vòng đời riêng. Xóa chi tiết Usage Record khi xóa Project không tự reset bộ đếm tài khoản. Các tham chiếu nguồn trong Usage Record là tham chiếu mềm để xóa Main Stage/Conversation vẫn giữ lịch sử usage theo CF-DEC-043.
Các giao diện cần có. Bên User gồm đăng nhập và hồ sơ, danh sách và cài đặt Project,
Workspace/Main/Sub-Branch, Knowledge Base và Source of Truth, đối chiếu và xuất dữ liệu. Bên
Administrator gồm tài khoản, Gemini, bộ biên dịch, mẫu, hạn mức và tác vụ.

### d) Quy tắc xử lý ngữ cảnh

#### Các nguồn bộ biên dịch có thể dùng

| Lớp                       | Nguồn                                                | Điều kiện     |
| ------------------------- | ---------------------------------------------------- | ------------- | ---------------- | -------------- | ---------------- |
| 1. Trí thông minh cá nhân | Thông tin, hồ sơ, sở thích, chỉ dẫn và kỹ năng User. |               | Công tắc cá nhân | Công tắc dự án | Các lớp được xét |
| ---                       | ---                                                  | ---           |
| Tắt                       | Tắt                                                  | Lớp 3         |
| Bật                       | Tắt                                                  | Lớp 1 và 3    |
| Tắt                       | Bật                                                  | Lớp 2 và 3    |
| Bật                       | Bật                                                  | Lớp 1, 2 và 3 |

Main và Sub-Branch đều có thể truy xuất Project Knowledge Base và Source of Truth của cùng Project
theo quyền, trong cả bốn tổ hợp công tắc cá nhân/dự án. Tắt Personal Intelligence chỉ loại nguồn Lớp 1;
tắt Project Intelligence chỉ loại nguồn Lớp 2. Hai thao tác này không tắt Conversation History, Project
KB hoặc SoT thuộc Lớp 3. Project KB dùng Hybrid Retrieval; SoT được truy xuất riêng theo thẩm
quyền, không bị loại bởi Relevance Gate của Project KB.

#### Phân giải phạm vi theo vị trí chat

- Main. Xét các Turn gần nhất của Main Stage hiện tại và các Turn liên quan trên tuyến Main tổ tiên
  còn khả dụng trong cùng Conversation; Main đã khóa chỉ đọc nhưng chưa bị xóa vẫn có thể được
  xem xét nếu còn quyền và khả dụng. Không mặc định nạp toàn bộ lịch sử từ Turn đầu tiên; không lấy
  Sub-Branch khác chưa gộp, Turn đã tách khỏi tuyến Main, Main đã xóa/tombstone hoặc tuyến
  Macro-Fork song song không thuộc tuyến tổ tiên. Project KB và SoT vẫn được truy xuất độc lập trên
  toàn Project. Không có Genesis Block.
- Sub-Branch. Xét Turn neo, cửa sổ ngữ cảnh có kiểm soát trên Main cha trước điểm tách và các Turn
  gần nhất thuộc Sub-Branch hiện tại. Không mặc định nạp toàn bộ Main cha. Không tự động lấy Sub-
  Branch anh em chưa gộp hoặc tuyến Macro-Fork không thuộc tuyến kế thừa. Project KB và SoT vẫn
  được truy xuất độc lập trên toàn Project.
- Hỏi về quyết định. Mặc định lấy quyết định hiện hành và phạm vi áp dụng từ Source of Truth. Quyết
  định cũ chỉ được truy xuất khi mục đích câu hỏi cần lịch sử, so sánh hoặc giải thích thay đổi. Project
  KB cung cấp căn cứ, thông tin và lịch sử thảo luận nhưng không ghi đè SoT. Nếu căn cứ bị xóa hoặc
  không còn khả dụng, AI phải thông báo rõ; quyết định đã xác nhận vẫn giữ hiệu lực.

- Lịch sử vượt ngân sách. Nếu @Main đã phân giải hoặc Quote vượt phần ngân sách có thể dành cho tham chiếu, dừng gửi và yêu cầu thu hẹp @Main hoặc gỡ bớt Quote. Nếu lịch sử dài là nguyên nhân, áp dụng cắt giảm xác định theo A-11 và gợi ý Rollover khi đang ở Main Stage. Chỉ dùng Chapter Summary đủ điều kiện tại USR-11. Context Condensation `DEFERRED — Post-V6`.

#### Provider Continuity Chain, Epoch và Dynamic Context Isolation

1. Mỗi Main Stage/Sub-Branch có continuity chain riêng. Allowlist duy nhất gồm B nguyên văn của Turn, Quote snapshot của chính Turn đó trong khối trích dẫn lịch sử riêng, và Provider-native model output steps nguyên cấu trúc/thứ tự, gồm `thought`, signatures hoặc `function_call` nếu có.
2. Cấm lưu hoặc phát lại C (Personal/Project Intelligence, Rules, Skills), Project KB chunks, Source of Truth, @Main đã phân giải và E (Intent Context, Evidence Sufficiency, Retrieval Status, Response Instructions) của Turn cũ. Biên dịch lại mọi ngữ cảnh động từ nguồn hiện hành trên từng request.
3. Quote hiện tại thuộc D/`EXPLICIT_REFERENCE`. Quote lịch sử gắn với Turn tương ứng và không trộn vào B hoặc tham chiếu của lượt hiện tại. Quote snapshot có vòng đời riêng theo USR-12. Không đưa dữ liệu continuity vào KB, SoT, Export hoặc Prompt Audit.
4. Retroactive Branching đánh dấu epoch Main hiện hành `INVALIDATED`. Tạo hai epoch độc lập cho Main còn lại và Sub-Branch mới, re-seed từ Conversation Turns hợp lệ của đúng tuyến. Bao gồm cả Turn Main hợp lệ sau điểm tách. Không cắt giữa chuỗi rồi replay suffix raw steps cũ.
5. Thay Provider/API/model/cấu hình không tương thích yêu cầu epoch mới. Xoay Credential Version hợp lệ trên cùng Provider/API/model và cấu hình tương thích giữ epoch, trừ khi PoC chứng minh signature gắn Credential. Remove/revoke hoặc nguồn mất hiệu lực làm vô hiệu hóa chain phụ thuộc theo CF-DEC-041/045.
6. Xóa Turn/Sub-Branch/Main Stage/Conversation/Project xử lý invalidation và purge trong phạm vi CF-DEC-041, gồm Provider steps của AI Job cô đọng gắn với nguồn bị xóa. Core chỉ commit step hoàn tất từ request và epoch hiện hành khi nguồn còn hợp lệ.

#### Retrieval Degradation và Evidence Sufficiency

Core phân biệt `COMPLETE`, `PARTIAL` và `UNAVAILABLE` theo từng nhánh truy xuất. Khi một nhánh bắt buộc lỗi nhưng còn nguồn dùng được, tiếp tục nhánh khả dụng theo CF-DEC-046. Tất cả nhánh bắt buộc thất bại là UNAVAILABLE, còn truy vấn thành công không có candidate là kết quả rỗng hợp lệ. Ghi trạng thái SoT riêng và giữ thẩm quyền SoT. Truyền nguyên nhân suy giảm đã chuẩn hóa vào Prompt E và UI, áp dụng Evidence Sufficiency độc lập. Turn mới đã nằm trong Active Conversation History, nên độ trễ Outbox thường không gây PARTIAL do thiếu index. Chỉ dùng tín hiệu thiếu index nếu phạm vi bị ảnh hưởng bởi Job `CONFIGURATION_BLOCKED`, `HARD_QUOTA_BLOCKED`, `FAILED` hoặc full index rebuild.

#### Quy tắc khi dữ liệu thay đổi

Trước khi dựng Prompt và ngay tại thời điểm gửi, Backend kiểm tra lại quyền, ranh giới Project, trạng
thái Conversation/Main/Branch và khả dụng/tính toàn vẹn của từng nguồn tham chiếu. Project ở
DELETING bị chặn hoàn toàn. Mục KB xóa mềm, nguồn ngoài Project, dữ liệu User khác và nội dung
chỉ còn tombstone không được đưa vào Prompt. Tombstone chỉ phục vụ truy nguyên/hiển thị trạng thái.
Quote Block phải được xác thực riêng; Quote snapshot đã gửi được giữ độc lập khi nguồn bị xóa. Khi
thực hiện gộp, tách, Promote hoặc thay thế quyết định, Backend kiểm tra lại đối tượng đích và quyền để
tránh áp dụng trên dữ liệu đã thay đổi.

### e) Thiết kế tổng thể và công nghệ

#### Truy xuất Project Knowledge Base

1. V6 dùng một PostgreSQL 16 chung cho dữ liệu Project; cách ly logic bằng project_id và kiểm tra
   quyền tại Core Backend. Project Knowledge Base dùng PostgreSQL + pgvector/HNSW cho Vector
   Search và PostgreSQL Full-Text Search/GIN cho tìm kiếm từ khóa; kết quả hai nhánh được hợp nhất
   bằng Reciprocal Rank Fusion (RRF). Không triển khai Vector Database riêng hoặc LLM Reranker
   trong V6.
2. Vector Search và Full-Text Search luôn chạy song song. Exact Lookup được kích hoạt bổ trợ khi
   nhận diện mã định danh hoặc thuật ngữ kỹ thuật cần khớp chính xác. Cấu hình candidate khởi đầu:
   Vector Search 20, Full-Text Search 20, Exact Lookup tối đa 10; sau RRF giữ tối đa 20 kết quả. Exact
   Lookup được bảo toàn thành tập riêng và được hợp nhất với tập RRF bằng Final Ranker xác định tại
   Backend; khử trùng theo Chunk ID nhưng giữ metadata các nhánh tìm thấy.
3. Embedding Project KB sử dụng Gemini Embedding 2 (gemini-embedding-2), vector 1.536 chiều.
   Query Embedding và KB Chunk Embedding phải dùng cùng model, số chiều và không gian vector tương
   thích. Chunk ưu tiên ranh giới cấu trúc/ý nghĩa hội thoại; chỉ chia nhỏ dự phòng theo token khi đơn vị
   quá dài. Nội dung nguồn và metadata nguồn phải được giữ nguyên; dữ liệu chuẩn hóa phục vụ tìm kiếm
   được lưu riêng.
4. Tạo/cập nhật Embedding và chỉ mục thực hiện bất đồng bộ bằng PostgreSQL Transactional Outbox
   và Spring Boot Background Worker. Áp dụng idempotency, retry, Index Generation và kiểm tra trạng
   thái nguồn trước khi lưu vector. Không dùng Kafka, RabbitMQ hoặc Redis riêng chỉ cho tác vụ
   Embedding trong V6.
5. Full-Text Search tiếng Việt dùng unaccent + simple, GIN, tìm kiếm cụm từ và các trường tìm kiếm
   riêng cho mã định danh/thuật ngữ kỹ thuật. Không triển khai PGroonga hoặc bộ phân đoạn từ tiếng Việt
   riêng trong V6.

#### Source of Truth, Relevance Gate và Intent Context

1. Source of Truth là nguồn chính thức duy nhất xác định quyết định hiện hành. SoT quản lý trạng thái
   và quan hệ thay thế của quyết định. Mặc định truy xuất quyết định hiện hành; quyết định cũ chỉ được lấy
   khi câu hỏi yêu cầu lịch sử, so sánh hoặc giải thích thay đổi. Project KB giữ lịch sử thảo luận và căn cứ
   nhưng không ghi đè SoT. SoT được truy xuất riêng theo thẩm quyền.
2. Backend áp dụng Relevance Gate cho kết quả Project KB và xác định Evidence Sufficiency theo ba
   mức: đủ căn cứ, đủ căn cứ một phần hoặc không đủ căn cứ. Ngưỡng liên quan phải được hiệu chỉnh
   bằng dữ liệu đánh giá thực tế, không đặt tùy ý. SoT được truy xuất riêng và không bị loại bởi ngưỡng
   Project KB. Đủ căn cứ thì trả lời trong phạm vi bằng chứng; đủ một phần thì trả lời có giới hạn; không
   đủ thì thông báo thiếu căn cứ và không suy diễn.
3. Intent Resolver nhận diện mục đích và phạm vi câu hỏi bằng tín hiệu trong yêu cầu hiện tại kết hợp
   Conversation Context. Không gọi Gemini riêng để phân loại, không dùng Decision Key/Domain Enum
   đóng. Khi câu hỏi mơ hồ, chọn phạm vi truy xuất thận trọng và chỉ hỏi lại khi sự mơ hồ ảnh hưởng đáng
   kể đến tính đúng đắn.

#### Structured Context Package và Prompt A–E

1. Mỗi lượt gọi AI sử dụng Structured Context Package làm cấu trúc dữ liệu trung gian. Đây là cấu trúc
   logic theo lượt, không phải Database hoặc bộ nhớ mới. Các nguồn được tổ chức thành khối riêng, giữ
   nguồn gốc, phạm vi, trạng thái và thẩm quyền.
2. Prompt logic gồm: A — System/Platform Policy; B — Current User Request (nguyên văn yêu cầu và
   định dạng do User nêu); C — Intelligence Context; D — Knowledge & Evidence Data; E — Response
   Instructions (Intent Context và Evidence Sufficiency do Backend xác định/tổng hợp cùng quy tắc xử lý).
   Trong C, Project Information và thông tin cá nhân là dữ liệu nền; Project Rules/Skills là nội dung chỉ

dẫn và phải giữ đúng phân loại/phạm vi. Provider Adapter không đưa B hoặc D vào system instruction
như chỉ dẫn nền tảng. Cách ánh xạ A, các thành phần C và E phụ thuộc API/Provider và được chốt ở
A-11. Cấu trúc A–E không tạo cấp ưu tiên mới và không phải schema vật lý. 3. Instruction Precedence: System/Platform Instructions > Current User Request > Project Intelligence >
Personal Intelligence, đồng thời áp dụng phân loại Project Rule trước priority: MANDATORY không bị
yêu cầu chat ghi đè; OVERRIDABLE và Project Skill chỉ có thể được ngoại lệ cục bộ trong phạm vi đã
xác nhận. Source Authority được phân biệt theo chức năng; SoT có thẩm quyền quyết định chính thức,
còn KB/History/Explicit Reference là căn cứ hoặc dữ liệu tham khảo. 4. Project Information thuộc Lớp 2 và bật/tắt theo công tắc tổng Project Intelligence. Tắt công tắc cá
nhân hoặc dự án chỉ loại khối tương ứng khỏi Context Package; không ảnh hưởng Conversation History,
Project KB hoặc SoT. Nội dung trong KB, Conversation History và Explicit Reference phải được đóng
khung là dữ liệu, không tự trở thành chỉ dẫn điều khiển. 5. Khi Project KB mâu thuẫn SoT, Gemini trình bày SoT là quyết định hiện hành và nêu rõ khác biệt.
Khi MANDATORY Project Rule mâu thuẫn SoT, câu hỏi thông tin/đối chiếu vẫn có thể được trả lời
kèm cảnh báo; tác vụ triển khai không thể đáp ứng đồng thời phải dừng và yêu cầu rà soát.
OVERRIDABLE mâu thuẫn SoT được đối chiếu theo SoT; AI hướng dẫn người dùng cập nhật Rule tại
Settings, không tự sửa cấu hình. Nếu nhiều bản ghi SoT cùng hiệu lực mâu thuẫn, Backend kiểm tra bất
nhất cấu trúc; Gemini chỉ phân tích ngữ nghĩa trong các bản ghi đã truy xuất, không tự chọn hoặc sửa
SoT.

#### Quy tắc tham chiếu @Main và Quote-to-Prompt

1. @Main chỉ tham chiếu Main Stage còn khả dụng trong cùng Conversation, gồm Main đã khóa chỉ
   đọc sau Rollover và Main thuộc tuyến Macro-Fork song song. Người dùng phải chọn rõ Main, Chapter
   hoặc Turn; khi chọn Main/Chapter, mặc định loại Turn đã tách và Sub-Branch chưa gộp. @Main chỉ có
   hiệu lực ở Turn hiện tại, lưu metadata tham chiếu thay vì sao chép toàn bộ nguồn; Backend kiểm tra
   quyền và trạng thái tại thời điểm gửi.
2. Quote-to-Prompt có thể trích từ nguồn còn khả dụng mà User có quyền truy cập trong cùng Project,
   kể cả Conversation khác, Main, Chapter, Turn, Sub-Branch, mục KB độc lập và SoT nếu giao diện hỗ
   trợ hiển thị. Backend kiểm tra quyền, ranh giới Project, trạng thái và tính toàn vẹn nội dung tại thời
   điểm gửi. Không được xóa Turn thuộc mạch hội thoại đang hoạt động khi khử trùng lặp với Quote.
3. Quote snapshot được lưu nguyên văn tại Turn đích cùng metadata nguồn. Quote từ Sub-Branch chưa
   gộp không tự động được lập chỉ mục Project KB; chỉ Block đó bị loại, không loại toàn bộ Turn Main.
   Muốn chia sẻ Quote vào KB phải có xác nhận Promote riêng; mục KB được tạo độc lập, không Merge
   nhánh. Nếu nguồn bị xóa, snapshot vẫn giữ và liên kết nguồn không khả dụng.

#### Ranh giới giữa các thành phần

**Sơ đồ 1. Thành phần ứng dụng và đường giao tiếp chính**

```mermaid
flowchart TD
    web["Web Next.js"] -->|REST và SSE| core["Core Spring Boot"]
    core -->|Đọc và ghi| db["PostgreSQL"]
    core -->|HTTPS nội bộ xác thực| ai["FastAPI Provider Adapter"]
    ai -->|Interactions và Embeddings| gemini["Gemini API"]
    core -.->|Dữ liệu tạm khi cần| redis["Redis"]
```

| Thành phần                            | Công nghệ nền và trách nhiệm                                                                                                                                                                                                                                                                                                                       |
| ------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Giao diện Web                         | Next.js 15, React 19, TypeScript, Tailwind CSS, shadcn/ui; Zustand/TanStack Query; hiển thị hội thoại Markdown, bảng, mã và công thức; nhận SSE và cảnh báo Retrieval PARTIAL/Privacy Tier.                                                                                                                                                        |
| Core Backend                          | Java Spring Boot 3 và Spring Security. Xác thực, phân quyền, Project/Conversation lifecycle, API/SSE, Intent Resolution, điều phối Retrieval, quyền sở hữu Credential, Outbox/Worker, Index Generation, truy vấn PostgreSQL/pgvector/FTS, lưu dữ liệu và chặn kết quả AI đến muộn.                                                                 |
| Intent Resolver                       | Trách nhiệm logic tại Core Backend; xác định mục đích/phạm vi từ yêu cầu hiện tại và Conversation Context; không gọi Gemini riêng để phân loại.                                                                                                                                                                                                    |
| Retrieval Orchestrator                | Trách nhiệm điều phối logic thuộc Core Backend; điều phối Vector/Full-Text/Exact Lookup, RRF/Final Ranker và trạng thái PARTIAL. Mọi truy vấn Database vẫn do Core thực hiện.                                                                                                                                                                      |
| Context Compiler / Prompt Builder     | Trách nhiệm logic biên dịch Structured Context Package và Prompt A–E. Vị trí triển khai vật lý chưa được quyết định; tiếp tục A-11/CF-OPEN-030. Không gán mặc định toàn bộ hai thành phần cho FastAPI.                                                                                                                                             |
| AI Service / FastAPI Provider Adapter | Python FastAPI và Google Gen AI Python SDK (`google-genai`). Thực hiện Provider execution cho Embeddings API và các AI tasks được định tuyến; nhận API Credential tạm thời theo request từ Core qua kênh nội bộ có xác thực; không nhận master encryption key, không lưu Credential, không truy cập PostgreSQL và không chạy retry loop nghiệp vụ. |
| Project KB Retrieval                  | PostgreSQL 16 + pgvector/HNSW + Full-Text Search/GIN; Vector Search và Full-Text Search hợp nhất bằng RRF; Exact Lookup bổ trợ; không Vector Database riêng hoặc LLM Reranker trong V6.                                                                                                                                                            |
| KB Chunk Embedding                    | PostgreSQL Transactional Outbox → Spring Boot Background Worker → FastAPI (authenticated internal channel) → Gemini Embeddings API bằng `google-genai` → kết quả về Core; Core kiểm tra source/version/Index Generation và lưu vector.                                                                                                             |
| Query Embedding                       | Core Query Processing → FastAPI → Gemini Embeddings API bằng `google-genai` → vector về Core → Core truy vấn pgvector và tiếp tục Retrieval. Query Embedding không chạy qua Outbox Worker.                                                                                                                                                         |
| Provider AI                           | Interactions API + `google-genai` cho tác vụ sinh văn bản; `store=false`; Chat streaming; GenerateContent chỉ là compatibility mode có cấu hình nếu PoC chứng minh giới hạn chặn. Embeddings API là đường riêng, không chuyển sang Interactions API.                                                                                               |
| Lưu trữ và đóng gói                   | PostgreSQL 16 lưu dữ liệu nghiệp vụ, hội thoại, Project KB, SoT, Outbox và vector. Core là thành phần duy nhất truy cập PostgreSQL. Redis 7 chỉ dùng cho dữ liệu tạm/tác vụ khác khi có nhu cầu riêng; không thay Transactional Outbox. Docker Compose khởi chạy các thành phần.                                                                   |

**Ranh giới thành phần:** FastAPI chỉ thực hiện Provider execution và trả kết quả chuẩn hóa về Core; không được đọc/ghi Database, lưu vector, sở hữu Outbox, quyết định persistence hoặc chạy retry nghiệp vụ. Core giải mã API Credential trong bộ nhớ và chỉ truyền API Credential cần thiết theo request; master encryption key không rời Core. FastAPI phải redaction Credential khỏi application/access log, exception, tracing, telemetry và error report.

#### Luồng gửi câu hỏi và lưu lượt

1. Web tạo Chat request với vị trí Main/Sub-Branch, prompt và tham chiếu @Main/Quote. Core kiểm tra quyền và phạm vi, lưu trạng thái request trước Provider dispatch và trả 202 Accepted theo hợp đồng SSE.
2. Core phân giải cả User Credential và Platform Credential dự kiến dùng, thực hiện kiểm tra disclosure trước Provider Call đầu tiên. Core xác định Intent Context, chọn lịch sử theo CF-DEC-031, điều phối Query Embedding qua FastAPI và trực tiếp chạy truy vấn PostgreSQL cho pgvector/FTS/Exact Lookup. SoT được xử lý riêng theo thẩm quyền.
3. Core truyền trạng thái Retrieval theo CF-DEC-046 vào Prompt E và UI. Cụm Context Compiler/Prompt Builder dựng Structured Context Package và Prompt A–E cho request hiện tại. A-11 xác định vị trí triển khai vật lý. Provider Adapter thực thi qua Interactions API, dùng User Credential cho Chat và Platform Credential cho các tác vụ phụ trợ đã được xác nhận.
4. FastAPI truyền sự kiện nội bộ chuẩn hóa về Core. Core chỉ công bố assistant.completed khi đã commit Turn hợp lệ và trạng thái yêu cầu hoàn tất. Stream lỗi/hủy hoặc request lệch epoch/nguồn không được append vào continuity chain. Chỉ các payload thuộc allowlist tại mục d) được replay.
5. Sau khi lưu Turn Main hợp lệ, pipeline auto-KB loại riêng Quote Block từ Sub-Branch chưa gộp. Core quản lý Chunk, FTS, PostgreSQL Transactional Outbox, Index Generation và kiểm tra điều kiện commit. Spring Boot Worker thực thi `KB_CHUNK_EMBEDDING` qua FastAPI và lưu vector hợp lệ khi còn đúng nguồn, credential lifecycle và generation.

#### Hợp đồng logic của Chat và SSE

- `POST /api/v1/ai/chat-requests` nhận `Idempotency-Key`. Sau xác thực và validation, Core lưu request và trả `202 Accepted` với `requestId`, `status`, `eventsUrl`, `statusUrl`, `cancelUrl`. Cùng User, key và payload trả request cũ, còn khác payload trả `409 Conflict`.
- `GET /api/v1/ai/requests/{requestId}/events` trả `text/event-stream` với event ID tăng dần. Xác thực và kiểm tra quyền cả khi reconnect bằng `Last-Event-ID` hoặc cursor. `GET /api/v1/ai/requests/{requestId}` trả trạng thái và tham chiếu Turn/Message khả dụng.
- Sự kiện tối thiểu gồm `request.accepted`, `assistant.started`, `assistant.delta`, `retrieval.degraded`, `assistant.completed`, `request.failed` và `request.cancelled`. `assistant.started` mang `effective_privacy_tier` và `rollover_suggested`. `assistant.completed` có tham chiếu message/turn/version khi áp dụng, finish reason, usage status khi có và tier tổng hợp từ các Call đã gửi. Lỗi trước khi tạo request có HTTP error object, lỗi sau khi accepted dùng `request.failed` và mã lỗi ứng dụng. SSE chỉ phát dữ liệu chuẩn hóa dành cho Client.
- Browser ngắt SSE có thể reconnect trong thời gian lưu sự kiện, AI request vẫn chạy. Khi người dùng gọi `POST /api/v1/ai/requests/{requestId}/cancel`, Project chuyển `DELETING` hoặc User Credential bị `REMOVED`, Core đóng kênh nội bộ và vô hiệu request. FastAPI hủy coroutine cục bộ và đóng upstream stream. Core từ chối kết quả đến muộn theo CF-DEC-041/045.
- A-11 cụ thể hóa DTO, schema event store, thời gian lưu cursor và auth. Khi client dùng Authorization Bearer header, dùng fetch streaming. EventSource mặc định dùng cơ chế xác thực phiên/cookie tương thích nếu được chọn.

#### Phân loại lỗi Provider/Embedding và Outbox Recovery

| Nhóm lỗi                  | Điều kiện nhận diện                                                            | Hành vi bắt buộc                                             |
| ------------------------- | ------------------------------------------------------------------------------ | ------------------------------------------------------------ |
| `TRANSIENT_RETRYABLE`     | Timeout, connection reset hoặc Provider 5xx tạm thời.                          | Retry có giới hạn với backoff/jitter.                        |
| `RATE_LIMIT_RETRYABLE`    | 429 do RPM/TPM hoặc giới hạn tốc độ có thể phục hồi.                           | Retry có giới hạn theo retry metadata/Retry-After khi có.    |
| `CONFIGURATION_BLOCKED`   | Credential thiếu, sai, bị thu hồi, sai quyền hoặc endpoint/model cấu hình sai. | Chờ xử lý cấu hình hoặc quyền trước khi tiếp tục.            |
| `HARD_QUOTA_BLOCKED`      | Hết RPD/quota ngày, chạm spend cap hoặc billing cap.                           | Chờ quota reset hoặc Administrator xử lý trước khi tiếp tục. |
| `PERMANENT_INPUT_ERROR`   | Payload, định dạng hoặc số chiều không hợp lệ.                                 | Dừng retry tự động và ghi lý do.                             |
| `SOURCE_INVALIDATED`      | Nguồn bị xóa, đổi phiên bản hoặc mất hiệu lực.                                 | Bỏ kết quả. Không retry trên Index Generation cũ.            |
| `UNKNOWN_REQUIRES_REVIEW` | Chưa phân loại được sau số lần thử giới hạn.                                   | Dừng retry tự động và cho phép đối soát.                     |

Core phân loại 429 theo Provider reason/metadata, ghi FAILED khi lỗi vĩnh viễn hoặc hết lượt retry chưa có kết quả. Job blocked giữ cùng idempotency khi resume. Query Embedding chạy đồng bộ, xử lý trong ngân sách request và áp dụng Retrieval Degradation nếu không khả dụng. FastAPI không chạy retry loop nghiệp vụ. Generation mới chỉ active khi đầy đủ đơn vị bắt buộc. Nếu full rebuild thất bại, giữ generation cũ còn hợp lệ.

**Sơ đồ 3. Tạo yêu cầu Chat, truy xuất và lưu Turn**

```mermaid
flowchart TD
    post["Web POST chat-requests"] --> preflight{"Core precheck quyền, Credential, tham chiếu, Effective Privacy Tier và disclosure"}
    preflight -->|Không hợp lệ| reject["HTTP 4xx"]
    preflight -->|Hợp lệ| accepted["Commit request và trả 202"]
    accepted --> query["Core gọi Query Embedding qua FastAPI tới Gemini"]
    query --> retrieve["Core truy xuất PostgreSQL và SoT theo quyền"]
    retrieve --> prompt["Biên dịch A–E và nạp Provider Continuity Chain của epoch hiện hành"]
    prompt --> stream["FastAPI nhận Gemini stream và chuẩn hóa sự kiện"]
    stream --> commit["Core kiểm tra trạng thái và commit Turn cùng continuity"]
    accepted --> read["Web GET events theo cursor"]
    stream --> read
    commit -->|assistant.completed| read
```

#### Mô hình dữ liệu logic

| Nhóm                       | Dữ liệu và quan hệ                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         |
| -------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Tài khoản và cấu hình      | User, vai trò, trạng thái, đăng nhập, hồ sơ và Personal Intelligence. User/Platform Credential quản lý theo Owner Scope và Credential Version. Lưu ciphertext, wrapped DEK, phiên bản KEK và metadata tier, không lưu raw key.                                                                                                                                                                                                                                                                                                                                             |
| Project                    | Chủ sở hữu, tên, mô tả, trạng thái, công tắc Project Intelligence, Project Information, Rules và Skills; Project có trạng thái DELETING/DELETED trong vòng đời xóa.                                                                                                                                                                                                                                                                                                                                                                                                        |
| Cây hội thoại              | Project chứa Conversation; Conversation chứa Main Stage; Main Stage chứa Chapter và Turn; Sub-Branch neo vào một Turn Main. Rollover tạo Main Stage mới; không có thực thể Genesis Block.                                                                                                                                                                                                                                                                                                                                                                                  |
| Provider Continuity        | Chain/Epoch/Step theo Main hoặc Sub-Branch, Turn và thứ tự. Lưu B nguyên văn, tham chiếu/snapshot Quote lịch sử của đúng Turn và native model output steps nguyên cấu trúc. Quản lý epoch hiện hành/INVALIDATED, re-seed và purge theo CF-DEC-041. Dữ liệu động C/KB/SoT/@Main/E nằm ngoài store.                                                                                                                                                                                                                                                                          |
| Project Knowledge Base     | Knowledge Item và Knowledge Chunk thuộc Project, có nội dung nguồn, metadata nguồn, trạng thái khả dụng/xóa mềm và quan hệ cha-con. Quote Block từ Sub-Branch chưa gộp bị loại riêng khỏi auto-index; Promote/Condensed Context Note tạo Knowledge Item độc lập sau xác nhận.                                                                                                                                                                                                                                                                                              |
| Source of Truth            | Quyết định chính thức thuộc Project, có nội dung, phạm vi, trạng thái/quan hệ thay thế, xác nhận User và tham chiếu căn cứ. Trạng thái quyết định độc lập với khả dụng của nguồn căn cứ.                                                                                                                                                                                                                                                                                                                                                                                   |
| Explicit Reference / Quote | @Main reference metadata có phạm vi Conversation; Quote Block snapshot nguyên văn nằm trong Turn đích, có locator/revision/hash và trạng thái liên kết nguồn. Quote hiện tại thuộc D/EXPLICIT_REFERENCE; Quote lịch sử trong continuity chain có ranh giới riêng.                                                                                                                                                                                                                                                                                                          |
| Tombstone và tham chiếu    | Tombstone chỉ giữ metadata tối thiểu của nguồn đã xóa; không giữ nội dung Turn/Conversation hoặc Provider Continuity Steps. Tham chiếu hiển thị không khả dụng khi nguồn bị xóa.                                                                                                                                                                                                                                                                                                                                                                                           |
| Credential và Usage        | Core lưu Usage Record theo provider_call_id, correlation_id, Task Type, Provider/API/model, execution/usage status, actual token usage, Credential ID/version/owner/tier, tham chiếu Google Cloud Project, attempt_number, occurred_at và completed_at. Attribution gồm ContextFlow User/Project, source_conversation_id/source_turn_id khi có, Job và tham chiếu KB Item/Chunk/Batch/Index Generation. Cho phép nguồn Conversation/Turn NULL với KB độc lập hoặc batch/rebuild không có nguồn hội thoại. FastAPI chỉ nhận correlation_id và provider_call_id để truy vết. |
| Điều hành và chỉ mục       | Outbox, Background Worker, Embedding/Index Generation và AI Job, phân loại lỗi, blocked/resume và idempotency. Core sở hữu lifecycle và chỉ kích hoạt generation đủ dữ liệu. Usage Record theo Project được dọn khi xóa Project, bộ đếm tài khoản độc lập.                                                                                                                                                                                                                                                                                                                 |
| Chapter Summary            | Phiên bản summary đã lưu của Chapter, trạng thái User xem/duyệt hoặc chỉnh sửa, nguồn gốc và lịch sử sử dụng trong phạm vi CF-DEC-048.                                                                                                                                                                                                                                                                                                                                                                                                                                     |
| Chat request và SSE        | User scope, idempotency key, đối chiếu payload, project/conversation/stage/branch, trạng thái request, event ID/cursor và tham chiếu Turn/Message khi đã lưu.                                                                                                                                                                                                                                                                                                                                                                                                              |
| Export                     | Project/Conversation và phạm vi quyền, định dạng và file nếu lưu phía máy chủ. Core xử lý chặn công bố và dọn file theo trạng thái Project.                                                                                                                                                                                                                                                                                                                                                                                                                                |

PostgreSQL là nơi lưu trạng thái nghiệp vụ chính thức và Project Knowledge Base. Core Backend là thành phần duy nhất truy cập PostgreSQL và thực hiện thay đổi chính thức đối với lịch sử hội thoại, Project KB, Source of Truth, Outbox, vector và Index Generation. FastAPI không truy cập Database, không lưu vector và không tự quyết định persistence. Schema vật lý, index/constraint và API nội bộ thuộc thiết kế chi tiết A-11.

#### Nhóm giao tiếp cần có

| Nhóm giao tiếp          | Hành vi bắt buộc                                                                                                            |
| ----------------------- | --------------------------------------------------------------------------------------------------------------------------- |
| Tài khoản và cấu hình   | Quản lý phiên, hồ sơ, Project, Conversation, hai công tắc, Project Rules/Skills và Credential Chat.                         |
| Hội thoại và AI         | Đọc cây hội thoại, gửi Chat và nhận SSE, quản lý Main/Sub-Branch, Rollover không Genesis Block, Chapter và Context Package. |
| Tri thức và quyết định  | Xem trước/xác nhận gộp, tách Turn, quản lý KB, Promote Quote, đọc SoT và xác nhận bổ sung/thay thế.                         |
| Truy xuất và tham chiếu | Hybrid Retrieval, Exact Lookup, Relevance Gate, Evidence Sufficiency, @Main, Quote-to-Prompt, kiểm tra nguồn và điều hướng. |
| Quản trị                | Quản lý tài khoản, Platform Credential, cấu hình Provider/Context, mẫu, hạn mức và trạng thái tác vụ.                       |

#### Quyền truy cập gắn với chức năng

Backend kiểm tra JWT ở API cần đăng nhập, vai trò tại API quản trị và quyền sở hữu đối với mọi đối tượng được đọc, ghi, xóa, truy xuất hoặc xuất. Mọi truy vấn KB/SoT phải giới hạn trong Project đã xác thực và chỉ Core Backend được truy cập PostgreSQL. Project DELETING bị chặn toàn bộ truy cập; kết quả AI/Embedding đến muộn phải được kiểm tra lại quyền, source/version và Index Generation trước khi lưu, hoặc bị từ chối theo lifecycle. Tombstone chỉ dùng hiển thị trạng thái tham chiếu, không đưa vào Prompt và không chứa Provider steps. Mật khẩu lưu dưới dạng giá trị băm có salt. Core quản lý vòng đời Credential; API Credential chỉ truyền tạm thời tới FastAPI qua kênh nội bộ có xác thực, không truyền master encryption key, không persistence và phải redaction khỏi log/tracing. Giao diện chỉ hiển thị trạng thái hoặc giá trị đã che.
Hợp đồng logic Chat/SSE và Export áp dụng CF-DEC-050/051. DTO, bảng mã lỗi chi tiết, schema vật lý, serializer và endpoint Export tiếp tục thuộc thiết kế kỹ thuật.

### f) Sản phẩm dự kiến

#### Thành phần bàn giao

- Web ContextFlow cho User. Quản lý tài khoản, dự án, trò chuyện với Gemini, nhánh và các chặng
  Main, tri thức, quyết định, điều hướng và xuất dữ liệu.
- Admin Portal. Quản lý tài khoản, cấu hình Gemini và bộ biên dịch, thư viện mẫu, prompt, hạn mức
  sử dụng và tác vụ AI.
- Core Backend và AI Service. API nghiệp vụ và SSE; quản lý cây hội thoại, vòng đời dữ liệu, Project Knowledge Base, Source of Truth, Hybrid Retrieval, Intent Resolution, điều phối Retrieval, Outbox/Worker, Provider Continuity Chain/Epoch, Context Compiler/Prompt Builder theo vị trí được chốt ở A-11, FastAPI Provider Adapter, Embedding Call Path, Quote-to-Prompt/Promote, Condensed Context Note và Chapter AI tasks. V6 không triển khai Genesis Block.
- Cơ sở dữ liệu và môi trường chạy. PostgreSQL, Redis theo thiết kế, Docker Compose, mã nguồn và README hướng dẫn khởi chạy, cấu hình cơ sở dữ liệu, Google OAuth, Platform Credential và luồng User Credential tự quản lý.

#### Điều kiện hoàn thành chức năng

| Luồng minh họa                   | Kết quả có thể kiểm tra                                                                                                                                                                                            |
| -------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Tạo Project và Chat thật         | User đăng nhập, thiết lập khóa, tạo Project và Chat ở Main/Sub-Branch. Turn hoàn tất mở lại được và nằm đúng vị trí.                                                                                               |
| Gộp và tách nội dung             | Lưu phần Sub-Branch đã chọn thành mục độc lập. Turn tách khỏi Main bị loại khỏi RAG. Chỉ mục được chọn khi gộp mới được khôi phục.                                                                                 |
| Chốt và tra quyết định           | Đề xuất chưa chốt giữ nguyên SoT. Sau xác nhận, truy xuất quyết định và căn cứ còn khả dụng theo thẩm quyền.                                                                                                       |
| Rollover và biên dịch ngữ cảnh   | Rollover tạo Main Stage mới không có Genesis Block. Context Compiler chọn History, Project KB và SoT theo từng yêu cầu.                                                                                            |
| @Main, Quote và Promote          | @Main cùng Conversation, Quote cùng Project. Quote từ Sub-Branch chưa gộp không auto-index. Promote cần xác nhận riêng.                                                                                            |
| Xóa Main Stage hoặc Conversation | Xóa Main Stage độc lập theo luồng bảo toàn tri thức hoặc SKIP có cảnh báo và xác nhận cuối. ABORT/UNLOCK khôi phục trạng thái trước khóa. Hủy xóa Conversation trước xác nhận cuối mở khóa và giữ tri thức đã lưu. |
| Xóa Project                      | DELETING chặn truy cập ngay. Worker dọn dữ liệu, lỗi giữ DELETING. Không khôi phục sau xác nhận.                                                                                                                   |
| Quản trị                         | Administrator cấu hình nền tảng, quản lý mẫu và xem trạng thái tác vụ theo quyền.                                                                                                                                  |

Các kết quả trên mô tả hành vi chức năng cần hoạt động khi bàn giao. Chỉ tiêu định lượng về hiệu năng
hoặc chất lượng AI, bộ kiểm thử tự động, báo cáo thực nghiệm, bảo mật nâng cao và lịch triển khai theo
tuần nằm ngoài phạm vi yêu cầu đề tài.

### g) Nhiệm vụ đề xuất

1. Nền tảng ứng dụng. Thiết lập môi trường, xác thực, phân quyền, Project, Conversation và mô hình
   dữ liệu hội thoại.
2. Workspace và ngữ cảnh. Phát triển Main/Sub-Branch, UI cây hội thoại, hai công tắc, các nguồn cấu
   hình và chat SSE với Gemini.
3. Tri thức và điều hướng. Hoàn thiện Project Knowledge Base, Source of Truth, Hybrid Retrieval,
   tách/gộp, Rollover không Genesis Block, Chapter, Context Box, @Main và Quote-to-Prompt.
4. Hoàn thiện sản phẩm. Tìm kiếm, đối chiếu, xuất dữ liệu, Admin Portal, cấu hình khởi chạy và
   README.

## Phụ lục đối chiếu yêu cầu

| Nhóm yêu cầu cũ                                  | Xử lý trong V6                                                                                                                                                                  |
| ------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Tài khoản, Project, Conversation và cây hai tầng | Giữ USR-01, USR-02 và USR-06. Vòng đời xóa theo CF-DEC-010–017 và CF-DEC-049.                                                                                                   |
| Trí thông minh ba lớp                            | Giữ ba lớp và hai công tắc. Project Information thuộc Lớp 2. Project Rule/Skill theo CF-DEC-032.                                                                                |
| Main, chọn lọc, cô đọng, gộp                     | Main Turn hợp lệ tự động vào KB. Sub-Branch chỉ chia sẻ nội dung User chọn/xác nhận. Ngoại lệ Quote theo CF-DEC-035.                                                            |
| Squash & Patch và phiên bản xác nhận             | Dùng luồng User xác nhận bổ sung/thay thế trong SoT. Turn Main đã lưu giữ nguyên.                                                                                               |
| Tách lượt và truy xuất                           | Giữ Retroactive Branching. Xóa mềm mục KB khi tách, khôi phục chọn lọc khi gộp. Giữ hiệu lực SoT khi căn cứ rời kho.                                                            |
| Chuyển chặng, Chapter, tra cứu và xuất           | Giữ Rollover, Macro-Fork, Living Outline, Context Box, @Main, Dual-Pane và Quote-to-Prompt. Bỏ Genesis Block. Biên dịch theo từng lượt.                                         |
| Gemini và quản trị                               | Admin quản lý Platform Credential cho Embedding và các tác vụ AI được phép. User quản lý User Credential dùng cho Chat. Model, API/SDK và phân bổ khóa theo CF-DEC-037/038/039. |
| Platform RAG, upload, AST và chỉ tiêu V4         | Platform RAG và tải tài liệu để giai đoạn sau. AST, tiêu chí định lượng, kiểm thử chuyên sâu, bảo mật nâng cao và lịch cố định ngoài phạm vi V6.                                |

#### Điểm cần xác định tiếp

CF-OPEN-005/006/007/030C/032 đã được giải quyết ở mức logic/chính sách. PoC Gate CF-DEC-038 vẫn PENDING. A-11 tiếp tục các gói CF-OPEN-030A/B/D/E/F/G và CF-OPEN-031A–031E. Hợp đồng vật lý, cỡ chunk, ngân sách Token, ngưỡng Relevance Gate, schema, retry, retention và dọn vật lý thuộc thiết kế kỹ thuật. CF-OPEN-033 là cổng riêng trước public release.

#### Tài liệu tham chiếu

- _ContextFlow V6 — Master Decision Notes V4.1.1_ là nguồn đối chiếu các quyết định CF-DEC-000–051 hiện hành.
- Yêu cầu đề tài ContextFlow V4/V5, ContextFlow V5 Functional Only và Change Proposal — tài
  liệu lịch sử/baseline, không ghi đè quyết định V6 đã xác nhận.
- BranOS-00-0 / CF-SRS-V6 Rev 1.1 — bản lịch sử, được cập nhật thành Rev 1.2 trong đợt đồng bộ này.

## Phụ lục A. Ma trận truy xuất quyết định

| Quyết định     | Phạm vi đồng bộ                                                                                    | Vị trí trong SRS                           | Trạng thái                   |
| -------------- | -------------------------------------------------------------------------------------------------- | ------------------------------------------ | ---------------------------- |
| CF-DEC-000–009 | Governance, phạm vi V6, Project/Conversation/Main Stage, Main/Sub-Branch, Gemini và cách ly dự án. | Mục a)/b)/d)/e), USR-01–14                 | ALIGNED — yêu cầu/chính sách |
| CF-DEC-010–017 | Vòng đời nguồn, bảo toàn tri thức, tombstone, xóa Project và loại Genesis Block.                   | USR-02A–02C/09/10, Mục d)/e)               | ALIGNED — yêu cầu/chính sách |
| CF-DEC-018–022 | PostgreSQL Hybrid Retrieval, Embedding 1.536 chiều, chunking và Outbox.                            | Mục e)                                     | ALIGNED — yêu cầu/chính sách |
| CF-DEC-023–028 | Candidate/RRF/Final Ranker, Exact Lookup, SoT, Evidence Sufficiency và Intent Context.             | Mục e)                                     | ALIGNED — yêu cầu/chính sách |
| CF-DEC-029–031 | Structured Context Package, ưu tiên chỉ dẫn, thẩm quyền và Main lineage.                           | Mục d)/e)                                  | ALIGNED — yêu cầu/chính sách |
| CF-DEC-032–036 | Intelligence, @Main/Quote/Promote, Prompt A–E và xử lý xung đột.                                   | USR-04/12, Mục d)/e)                       | ALIGNED — yêu cầu/chính sách |
| CF-DEC-037     | Model mặc định, cấu hình theo Task Type, fallback minh bạch và 429.                                | ADM-02/03, Mục e)                          | ALIGNED — yêu cầu/chính sách |
| CF-DEC-038     | Interactions API, Stateless replay, stream, Client Factory và Token Usage.                         | USR-05/13, ADM-02, Mục d)/e), Phụ lục B    | ALIGNED — yêu cầu/chính sách |
| CF-DEC-039     | Strict Credential Ownership, Task Model Registry, tách User/Platform.                              | USR-05/06/15, ADM-02/03/05                 | ALIGNED — yêu cầu/chính sách |
| CF-DEC-040     | Allowlist continuity và Dynamic Context Isolation.                                                 | USR-12, Mục d), mô hình dữ liệu            | ALIGNED — yêu cầu/chính sách |
| CF-DEC-041     | Epoch, re-seed, retroactive branching, xoay key và purge steps.                                    | USR-02A–02C/06/09/15, Mục d)               | ALIGNED — yêu cầu/chính sách |
| CF-DEC-042     | Outbox, hard quota, hai đường Embedding và Core độc quyền PostgreSQL.                              | ADM-02, Mục e), mô hình dữ liệu            | ALIGNED — yêu cầu/chính sách |
| CF-DEC-043     | Usage Record Core, snapshot tier, attribution và idempotency theo Provider Call.                   | USR-13, ADM-07, mô hình dữ liệu            | ALIGNED — yêu cầu/chính sách |
| CF-DEC-044     | Mixed-tier disclosure, kiểm tra pre-dispatch và cổng BYOK.                                         | USR-13, ADM-02, Phụ lục B                  | ALIGNED — yêu cầu/chính sách |
| CF-DEC-045     | Envelope encryption, Credential rotation/removal và late result.                                   | USR-15, ADM-02, Mục d)/e), mô hình dữ liệu | ALIGNED — yêu cầu/chính sách |
| CF-DEC-046     | Retrieval status ở Prompt E/UI, điều kiện PARTIAL vì index.                                        | USR-13, Mục d)/e)                          | ALIGNED — yêu cầu/chính sách |
| CF-DEC-047     | Cherry-pick, AI Condense, Chapter AI và Note độc lập trong KB.                                     | USR-07/11, ADM-02/05                       | ALIGNED — yêu cầu/chính sách |
| CF-DEC-048     | Hoãn Context Condensation, giới hạn tham chiếu, CHAPTER_SUMMARY và Rollover.                       | USR-10/11/13, ADM-03/05, Mục d)            | ALIGNED — yêu cầu/chính sách |
| CF-DEC-049     | Main Stage độc lập ABORT/UNLOCK hoặc SKIP có cảnh báo.                                             | USR-02A, Phụ lục B                         | ALIGNED — yêu cầu/chính sách |
| CF-DEC-050     | REST/SSE logic, idempotency, reconnect, cancel, tier và Rollover.                                  | USR-05/13, Mục e), Phụ lục B               | ALIGNED — yêu cầu/chính sách |
| CF-DEC-051     | Export Markdown/JSON, tách KB/SoT, chặn và dọn file khi xóa Project.                               | USR-02C/14, Phụ lục B                      | ALIGNED — yêu cầu/chính sách |

## Phụ lục B. Trạng thái quyết định và cổng triển khai

Bảng ghi quy định đã chốt, các gói kỹ thuật còn mở và các cổng kiểm chứng/phát hành. ALIGNED ở Phụ lục A chỉ phản ánh đồng bộ ở mức yêu cầu/chính sách.

| Mã                   | Nội dung                                                     | Trạng thái và ranh giới                                                                                          |
| -------------------- | ------------------------------------------------------------ | ---------------------------------------------------------------------------------------------------------------- |
| CF-OPEN-005          | API Chat và SSE                                              | RESOLVED — CF-DEC-050 (CONFIRMED). DTO, event store và auth còn ở A-11.                                          |
| CF-OPEN-006          | Model, API/SDK và Credential                                 | RESOLVED — CF-DEC-037/038/039. Theo dõi PoC Gate riêng.                                                          |
| CF-OPEN-007          | Export KB và SoT                                             | RESOLVED — CF-DEC-051 (CONFIRMED). Serializer, schema và endpoint cụ thể tiếp tục ở thiết kế.                    |
| CF-OPEN-030          | Context Compiler, Prompt Builder và Provider Adapter         | OPEN — A-11 gồm CF-OPEN-030A/B/D/E/F/G. Vị trí vật lý và các chi tiết phụ thuộc Provider tiếp tục được thiết kế. |
| CF-OPEN-030C         | Ngân sách, Chapter Summary và Rollover                       | RESOLVED — CF-DEC-048 (CONFIRMED). Context Condensation DEFERRED — Post-V6.                                      |
| CF-OPEN-031          | Quote Persistence và Project KB Ingestion/Promotion          | OPEN — CF-OPEN-031A–031E ở A-11. Thiết kế Quote, Promote/Condense, index và vòng đời nguồn.                      |
| CF-OPEN-032          | Xóa độc lập một Main Stage                                   | RESOLVED — CF-DEC-049 (CONFIRMED). ABORT/UNLOCK và SKIP có cảnh báo.                                             |
| CF-OPEN-033          | BYOK Terms & Public-Release Compliance Review                | OPEN — phải hoàn tất trước public release. Điều kiện khu vực theo kết luận review. A-11 có thể tiếp tục.         |
| CF-DEC-038 PoC Gate  | Giới hạn model, Interactions API, replay, streaming và usage | PENDING — kết quả PoC là điều kiện pin SDK/API version và triển khai các phần phụ thuộc.                         |
| Thiết kế dữ liệu/RAG | Schema, tham số, recovery và xóa                             | Chi tiết ngưỡng, schema/index, retry và dọn vật lý tiếp tục thuộc A-11/thiết kế kỹ thuật.                        |

## Phụ lục C. Quy tắc bảo toàn quyết định khi triển khai

- Không mở lại hoặc sửa nội dung CF-DEC đã CONFIRMED chỉ vì cần thuận tiện triển khai.
- Không biến đề xuất kỹ thuật thành yêu cầu nghiệp vụ trước khi được xác nhận.
- Khi thiết kế phát hiện xung đột không thể đáp ứng đồng thời các quyết định, phải ghi nhận mâu thuẫn và xin quyết định thay thế riêng; không tự chọn một quyết định để bỏ qua quyết định khác.
- Mọi thay đổi hành vi sản phẩm phải cập nhật CF-SRS-V6 và Master Decision Notes đồng bộ, có lịch sử phiên bản và ma trận truy xuất.
- Các chi tiết chưa chốt được giữ ở trạng thái OPEN/DEFERRED tương ứng; không trình bày như tiêu chí nghiệm thu đã xác nhận.
- Provider Continuity Steps là dữ liệu kỹ thuật; không đưa vào tombstone, Project KB, SoT hoặc nội dung Export hiển thị khi chưa có hợp đồng riêng.
- PoC Gate, Open Gate tuân thủ và trạng thái đồng bộ SRS là các trạng thái độc lập; không tự động đóng Gate khi phát hành tài liệu.

## Lịch sử sửa đổi SRS

| Phiên bản | Ngày       | Nội dung                                                                                                                                                                                                                                                                        |
| --------- | ---------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1.1       | 24/11/2026 | Baseline đã đồng bộ CF-DEC-000–036 ở mức yêu cầu/chính sách; giữ làm bản lịch sử.                                                                                                                                                                                               |
| 1.2       | 24/11/2026 | Đồng bộ theo Master Decision Notes V4.1.1. Giữ baseline CF-DEC-000–036, đối chiếu CF-DEC-037–051 theo mapping hiện hành, cập nhật USR-15, Provider Continuity, SSE, Export, SKIP và Chapter Summary. Phụ lục A ghi đồng bộ yêu cầu. PoC Gate PENDING, A-11 và CF-OPEN-033 OPEN. |
