# ContextFlow V6 — Thiết kế Cơ sở Dữ liệu & Sơ đồ ERD

**Phiên bản:** 1.0 (Full V6 Physical Schema — Ready for Flyway Migration)  
**Ngày cập nhật:** 25/11/2026  
**Hệ quản trị CSDL:** PostgreSQL 16 + `pgvector >= 0.8` + `unaccent`  
**Schema chính:** `contextflow` (extension `vector` và `unaccent` cài tại `public`)  
**Căn cứ đồng bộ:** `Master Decision Notes V4.1.1` (`CF-DEC-000–051`), `CF-SRS-V6 Rev 1.2` (`ALIGNED`) và `ContextFlow_A11_Thiet_ke_ky_thuat_v2.md`.

---

## 1. Nguyên tắc kiến trúc dữ liệu & Lộ trình Migration

1. **Một PostgreSQL dùng chung & Cách ly cứng bằng `project_id` (`CF-DEC-008`):** Toàn bộ Project dùng chung một database và một schema `contextflow`. Mọi thực thể cấp Project đều mang `project_id` và sử dụng **Composite Foreign Key** (`(project_id, ...)`) để ngăn chặn tuyệt đối tham chiếu chéo Project ngay ở tầng CSDL.
2. **Core Backend độc quyền truy cập PostgreSQL (`CF-DEC-042`):** Chỉ Spring Boot Core Backend kết nối PostgreSQL. AI Service (FastAPI) hoàn toàn stateless và không có quyền truy cập DB.
3. **Không tồn tại thực thể ngoài phạm vi V6 (`CF-DEC-002`, `CF-DEC-005`, `CF-DEC-014`, `CF-DEC-047`):** Không tạo bảng `genesis_blocks`, không tạo cơ chế `context_mounts`, không tạo Personal RAG, không tạo danh mục đóng `decision_keys`/`domain_enums` cho Source of Truth, không dùng Kafka/RabbitMQ/Redis thay Transactional Outbox.
4. **Phân tách vòng đời xóa dữ liệu (`CF-DEC-015`, `017`, `041`, `043`, `049`, `051`):**
   - Xóa Main Stage / Conversation: giữ `tombstones` tối thiểu (không chứa nội dung Turn hay Provider steps), purge sạch `continuity_epochs`/`continuity_turn_entries`/`ai_job_provider_steps`, **không** cascade-delete `ai_usage_records` và `ai_execution_audits`.
   - Xóa Project (`DELETING` → `DELETED`): dọn vật lý toàn bộ dữ liệu thuộc `project_id`, bao gồm cả `tombstones`, `export_jobs`, `ai_usage_records` và `ai_execution_audits`.
   - Bộ đếm hạn mức cấp tài khoản (`user_usage_counters`, `ADM-07`) độc lập hoàn toàn với vòng đời Project và Usage Record.

### Lộ trình 5 tệp Flyway Migration

| Migration                                     | Phạm vi phân hệ                                                                                                                                                                                                                                                          | Mốc triển khai                   |
| --------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | -------------------------------- |
| `V001__identity_credentials_admin.sql`        | `users`, `user_oauth_accounts`, `personal_skills`, `ai_credentials`, `privacy_disclosure_acknowledgements`, `task_model_registry`, `platform_settings`, `intelligence_templates`, `prompt_templates`, `usage_quota_limits`, `user_usage_counters`                        | **Mốc 1 (Chat Main)**            |
| `V002__projects_and_intelligence.sql`         | `projects`, `project_rules`, `project_skills`                                                                                                                                                                                                                            | **Mốc 1 (Chat Main)**            |
| `V003__conversations_chat_sse_continuity.sql` | `conversations`, `main_stages`, `chapters`, `chapter_summaries`, `sub_branches`, `continuity_epochs`, `ai_requests`, `ai_request_events`, `turns`, `turn_main_references`, `turn_quote_references`, `continuity_turn_entries`, `ai_usage_records`, `ai_execution_audits` | **Mốc 1 (Chat Main)**            |
| `V004__knowledge_base_sot_tombstones.sql`     | Extensions (`vector`, `unaccent`, `public.cf_vi`), `tombstones`, `index_generations`, `knowledge_items`, `knowledge_chunks` + trigger, `embedding_outbox`, `sot_decisions`, `sot_decision_evidences`, `context_box_items`                                                | **Mốc 2–3 (RAG & SoT)**          |
| `V005__ai_jobs_deletion_and_exports.sql`      | `ai_jobs`, `ai_job_provider_steps`, `deletion_sessions`, `deletion_stage_items`, `export_jobs`                                                                                                                                                                           | **Mốc 3–4 (Lifecycle & Export)** |

---

## 2. Sơ đồ ERD (Mermaid & DBML)

Để dễ đọc khi review, ERD Mermaid được tách thành 3 cụm miền nghiệp vụ liên kết nhau qua `users` và `projects`. Phần 2.4 cung cấp toàn bộ mã **DBML** đầy đủ 33 bảng để nhập trực tiếp vào `dbdiagram.io`.

### 2.1. Miền A — Identity, Credentials, Admin & Three-Layer Intelligence

```mermaid
erDiagram
    users ||--o{ user_oauth_accounts : "authenticates via"
    users ||--o{ personal_skills : "owns Layer 1"
    users ||--o{ ai_credentials : "owns USER key"
    users ||--o{ privacy_disclosure_acknowledgements : "acknowledges"
    users ||--o{ usage_quota_limits : "constrained by"
    users ||--o{ user_usage_counters : "tracks ADM-07"
    users ||--o{ projects : "owns"
    projects ||--o{ project_rules : "has Layer 2 rules"
    projects ||--o{ project_skills : "has Layer 2 skills"
    ai_credentials ||--o{ privacy_disclosure_acknowledgements : "scoped to version"

    users {
        uuid id PK
        text email UK
        text role
        text status
        boolean personal_intelligence_enabled
    }
    ai_credentials {
        uuid id PK
        text owner_scope
        uuid owner_user_id FK
        bigint credential_version
        text status
        text declared_tier
        text kek_version
    }
    projects {
        uuid id PK
        uuid owner_user_id FK
        text name
        boolean project_intelligence_enabled
        text status
    }
    project_rules {
        uuid id PK
        uuid project_id FK
        text enforcement_level
        int priority
        boolean is_enabled
    }
    project_skills {
        uuid id PK
        uuid project_id FK
        int priority
        boolean is_enabled
    }
```

### 2.2. Miền B — Two-Tier Conversation, Chapters, Explicit References, Continuity & SSE

```mermaid
erDiagram
    projects ||--o{ conversations : "contains"
    conversations ||--o{ main_stages : "contains"
    main_stages |o--o{ main_stages : "parent_stage_id"
    main_stages ||--o{ chapters : "organizes"
    chapters ||--o{ chapter_summaries : "summarized by"
    main_stages ||--o{ sub_branches : "branches into"
    main_stages ||--o{ continuity_epochs : "maintains"
    sub_branches |o--o{ continuity_epochs : "maintains"
    continuity_epochs |o--o{ ai_requests : "targeted by"
    ai_requests ||--o{ ai_request_events : "emits SSE"
    ai_requests ||--o| turns : "commits"
    main_stages ||--o{ turns : "contains"
    sub_branches |o--o{ turns : "contains"
    chapters |o--o{ turns : "groups"
    turns ||--o{ sub_branches : "anchor_turn_id"
    turns ||--o{ turn_main_references : "has @Main"
    turns ||--o{ turn_quote_references : "has Quotes"
    continuity_epochs ||--o{ continuity_turn_entries : "replays"
    turns ||--o{ continuity_turn_entries : "linked to"

    main_stages {
        uuid id PK
        uuid project_id FK
        uuid conversation_id FK
        uuid parent_stage_id FK
        text status
        text previous_status
    }
    turns {
        uuid id PK
        uuid project_id FK
        uuid main_stage_id FK
        uuid sub_branch_id FK
        uuid chapter_id FK
        uuid request_id UK
        bigint sequence_no
        jsonb user_content_blocks
    }
    turn_quote_references {
        uuid id PK
        uuid turn_id FK
        text source_kind
        uuid source_id
        boolean exclude_from_auto_kb
        text link_status
    }
    continuity_epochs {
        uuid id PK
        uuid main_stage_id FK
        uuid sub_branch_id FK
        bigint epoch_no
        text status
        text model
    }
```

### 2.3. Miền C — Project KB, Hybrid Retrieval, SoT, Tombstones, Jobs, Usage & Exports

```mermaid
erDiagram
    projects ||--o{ index_generations : "manages"
    projects ||--o{ knowledge_items : "stores"
    knowledge_items ||--o{ knowledge_chunks : "splits into"
    index_generations ||--o{ knowledge_chunks : "versions"
    knowledge_chunks ||--o{ embedding_outbox : "queues"
    projects ||--o{ sot_decisions : "governs"
    sot_decisions |o--o{ sot_decisions : "supersedes"
    sot_decisions ||--o{ sot_decision_evidences : "backed by"
    projects ||--o{ tombstones : "traces deleted"
    tombstones |o--o{ sot_decision_evidences : "marks unavailable"
    projects ||--o{ context_box_items : "navigates"
    projects ||--o{ ai_jobs : "runs async"
    ai_jobs ||--o{ ai_job_provider_steps : "stores temp steps"
    projects ||--o{ deletion_sessions : "coordinates delete"
    deletion_sessions ||--o{ deletion_stage_items : "tracks stages"
    projects |o--o{ export_jobs : "exports"
    projects |o--o{ ai_usage_records : "attributes"
    projects |o--o{ ai_execution_audits : "audits"

    knowledge_chunks {
        uuid id PK
        uuid project_id FK
        uuid knowledge_item_id FK
        uuid index_generation_id FK
        vector embedding
        tsvector search_document
        boolean is_active
    }
    sot_decisions {
        uuid id PK
        uuid project_id FK
        uuid supersedes_decision_id FK
        text status
        timestamptz confirmed_at
    }
    ai_usage_records {
        uuid provider_call_id PK
        uuid correlation_id
        uuid contextflow_project_id FK
        text task_type
        text credential_tier
        text usage_status
    }
```

### 2.4. Mã nguồn DBML đầy đủ (dùng cho `dbdiagram.io`)

```dbml
Project ContextFlow_V6 {
  database_type: 'PostgreSQL'
  Note: 'ContextFlow V6 Complete Physical Schema — PostgreSQL 16 + pgvector >= 0.8 + unaccent'
}

Table users {
  id uuid [pk]
  email text [unique, not null]
  password_hash text
  display_name text [not null]
  role text [not null, note: 'USER | ADMIN']
  status text [not null, note: 'ACTIVE | DISABLED']
  theme_preference text [not null, default: 'SYSTEM']
  personal_intelligence_enabled boolean [not null, default: true]
  personal_profile_text text
  personal_instructions text
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
}

Table user_oauth_accounts {
  id uuid [pk]
  user_id uuid [not null, ref: > users.id]
  provider text [not null, note: 'GOOGLE']
  provider_subject text [not null]
  email text
  created_at timestamptz [not null]
}

Table personal_skills {
  id uuid [pk]
  user_id uuid [not null, ref: > users.id]
  name text [not null]
  description text
  content text [not null]
  priority int [not null, default: 100]
  is_enabled boolean [not null, default: true]
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
}

Table ai_credentials {
  id uuid [pk]
  owner_scope text [not null, note: 'PLATFORM | USER']
  owner_user_id uuid [ref: > users.id]
  credential_version bigint [not null]
  status text [not null, note: 'ACTIVE | ROTATED | REMOVED | REVOKED | BLOCKED']
  masked_label text [not null]
  encrypted_secret bytea [not null]
  wrapped_dek bytea [not null]
  kek_version text [not null]
  declared_tier text [not null, note: 'FREE | PAID | UNKNOWN']
  google_cloud_project_ref text
  verified_at timestamptz
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
}

Table privacy_disclosure_acknowledgements {
  id uuid [pk]
  actor_user_id uuid [not null, ref: > users.id]
  credential_id uuid [not null, ref: > ai_credentials.id]
  credential_version bigint [not null]
  disclosure_version text [not null]
  scope text [not null, note: 'CREDENTIAL_SETUP | WORKSPACE_OPERATION']
  effective_tier text [not null, note: 'FREE | UNKNOWN']
  google_cloud_project_ref text
  acknowledged_at timestamptz [not null]
}

Table task_model_registry {
  task_type text [pk]
  credential_owner_scope text [not null, note: 'USER | PLATFORM']
  api_interface text [not null, note: 'INTERACTIONS | EMBEDDINGS | GENERATE_CONTENT']
  primary_model text [not null]
  fallback_model text
  is_enabled boolean [not null, default: true]
  updated_by_user_id uuid [ref: > users.id]
  updated_at timestamptz [not null]
}

Table platform_settings {
  setting_key text [pk]
  setting_value jsonb [not null]
  description text
  updated_by_user_id uuid [ref: > users.id]
  updated_at timestamptz [not null]
}

Table intelligence_templates {
  id uuid [pk]
  template_type text [not null, note: 'PERSONA | PROJECT_RULE | PROJECT_SKILL']
  name text [not null]
  description text
  content text [not null]
  default_enforcement_level text [note: 'MANDATORY | OVERRIDABLE (for PROJECT_RULE)']
  created_by_user_id uuid [ref: > users.id]
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
}

Table prompt_templates {
  id uuid [pk]
  task_type text [not null]
  version int [not null]
  name text [not null]
  template_body text [not null]
  is_active boolean [not null, default: false]
  updated_by_user_id uuid [ref: > users.id]
  created_at timestamptz [not null]
}

Table usage_quota_limits {
  id uuid [pk]
  scope_type text [not null, note: 'GLOBAL_DEFAULT | USER | PROJECT']
  scope_id uuid
  max_monthly_tokens bigint
  max_project_rules int
  max_project_skills int
  max_storage_bytes bigint
  updated_by_user_id uuid [ref: > users.id]
  updated_at timestamptz [not null]
}

Table user_usage_counters {
  user_id uuid [pk, ref: > users.id]
  period_key text [pk]
  total_input_tokens bigint [not null, default: 0]
  total_output_tokens bigint [not null, default: 0]
  total_requests bigint [not null, default: 0]
  updated_at timestamptz [not null]
}

Table projects {
  id uuid [pk]
  owner_user_id uuid [not null, ref: > users.id]
  name text [not null]
  description text
  project_information text
  project_intelligence_enabled boolean [not null, default: true]
  status text [not null, note: 'ACTIVE | ARCHIVED | DELETING | DELETED']
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
}

Table project_rules {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  name text [not null]
  content text [not null]
  enforcement_level text [not null, default: 'OVERRIDABLE', note: 'MANDATORY | OVERRIDABLE']
  priority int [not null, default: 100]
  is_enabled boolean [not null, default: true]
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
}

Table project_skills {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  name text [not null]
  description text
  content text [not null]
  priority int [not null, default: 100]
  is_enabled boolean [not null, default: true]
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
}

Table conversations {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  title text [not null]
  status text [not null, note: 'ACTIVE | ARCHIVED | LOCKED_READONLY | DELETING']
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
}

Table main_stages {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  conversation_id uuid [not null, ref: > conversations.id]
  parent_stage_id uuid [ref: > main_stages.id]
  stage_order int [not null]
  title text [not null]
  status text [not null, note: 'ACTIVE | LOCKED_READONLY | DELETION_PREPARING | DELETING']
  previous_status text [note: 'ACTIVE | LOCKED_READONLY']
  created_at timestamptz [not null]
}

Table chapters {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  conversation_id uuid [not null, ref: > conversations.id]
  main_stage_id uuid [not null, ref: > main_stages.id]
  title text [not null]
  display_order int [not null]
  start_sequence_no bigint
  end_sequence_no bigint
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
}

Table chapter_summaries {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  conversation_id uuid [not null, ref: > conversations.id]
  main_stage_id uuid [not null, ref: > main_stages.id]
  chapter_id uuid [not null, ref: > chapters.id]
  version int [not null]
  summary_text text [not null]
  approval_status text [not null, note: 'DRAFT | USER_APPROVED | USER_EDITED | SUPERSEDED']
  source_revision_snapshot bigint [not null]
  approved_by_user_id uuid [ref: > users.id]
  approved_at timestamptz
  created_at timestamptz [not null]
}

Table sub_branches {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  conversation_id uuid [not null, ref: > conversations.id]
  main_stage_id uuid [not null, ref: > main_stages.id]
  anchor_turn_id uuid [not null, ref: > turns.id]
  title text [not null]
  status text [not null, note: 'ACTIVE | ARCHIVED | LOCKED_READONLY | DELETING']
  created_at timestamptz [not null]
}

Table continuity_epochs {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  conversation_id uuid [not null, ref: > conversations.id]
  main_stage_id uuid [not null, ref: > main_stages.id]
  sub_branch_id uuid [ref: > sub_branches.id]
  epoch_no bigint [not null]
  status text [not null, note: 'ACTIVE | INVALIDATED']
  invalidation_reason text
  provider text [not null]
  api_interface text [not null]
  model text [not null]
  compatibility_key bytea [not null]
  created_at timestamptz [not null]
}

Table ai_requests {
  id uuid [pk]
  user_id uuid [not null, ref: > users.id]
  project_id uuid [not null, ref: > projects.id]
  conversation_id uuid [not null, ref: > conversations.id]
  main_stage_id uuid [not null, ref: > main_stages.id]
  sub_branch_id uuid [ref: > sub_branches.id]
  epoch_id uuid [ref: > continuity_epochs.id]
  idempotency_key text [not null]
  payload_hash bytea [not null]
  correlation_id uuid [unique, not null]
  status text [not null, note: 'ACCEPTED | IN_PROGRESS | COMPLETED | FAILED | CANCELLED']
  queued_input jsonb
  worker_token uuid
  lease_expires_at timestamptz
  last_event_id bigint [not null, default: 0]
  created_at timestamptz [not null]
  finished_at timestamptz
  error_code text
}

Table ai_request_events {
  request_id uuid [pk, ref: > ai_requests.id]
  event_id bigint [pk]
  event_type text [not null]
  payload jsonb [not null]
  created_at timestamptz [not null]
}

Table turns {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  conversation_id uuid [not null, ref: > conversations.id]
  main_stage_id uuid [not null, ref: > main_stages.id]
  sub_branch_id uuid [ref: > sub_branches.id]
  chapter_id uuid [ref: > chapters.id]
  request_id uuid [unique, not null, ref: - ai_requests.id]
  sequence_no bigint [not null]
  source_revision bigint [not null, default: 1]
  user_content_blocks jsonb [not null]
  assistant_text text [not null]
  created_at timestamptz [not null]
}

Table turn_main_references {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  conversation_id uuid [not null, ref: > conversations.id]
  turn_id uuid [not null, ref: > turns.id]
  granularity text [not null, note: 'STAGE | CHAPTER | TURN']
  target_stage_id uuid [not null]
  target_chapter_id uuid
  target_turn_id uuid
  display_label text [not null]
  link_status text [not null, note: 'AVAILABLE | UNAVAILABLE']
  tombstone_id uuid [ref: > tombstones.id]
  created_at timestamptz [not null]
}

Table turn_quote_references {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  conversation_id uuid [not null, ref: > conversations.id]
  turn_id uuid [not null, ref: > turns.id]
  source_kind text [not null, note: 'MAIN_TURN | SUB_BRANCH_TURN | KB_ITEM | SOT_RECORD | CHAPTER_SUMMARY']
  source_id uuid [not null]
  source_revision text [not null]
  locator jsonb [not null]
  content_hash bytea [not null]
  snapshot_text text [not null]
  exclude_from_auto_kb boolean [not null, default: false]
  link_status text [not null, note: 'AVAILABLE | UNAVAILABLE']
  tombstone_id uuid [ref: > tombstones.id]
  created_at timestamptz [not null]
}

Table continuity_turn_entries {
  project_id uuid [not null, ref: > projects.id]
  conversation_id uuid [not null, ref: > conversations.id]
  epoch_id uuid [pk, ref: > continuity_epochs.id]
  ordinal bigint [pk]
  turn_id uuid [not null, ref: > turns.id]
  native_output_steps json [not null]
}

Table tombstones {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  object_type text [not null, note: 'CONVERSATION | MAIN_STAGE | CHAPTER | TURN | SUB_BRANCH | KB_ITEM']
  original_object_id uuid [not null]
  display_label text [not null]
  deleted_at timestamptz [not null]
}

Table index_generations {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  embedding_model text [not null]
  output_dimensionality int [not null]
  status text [not null, note: 'BUILDING | ACTIVE | SUPERSEDED | FAILED']
  created_at timestamptz [not null]
  activated_at timestamptz
}

Table knowledge_items {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  item_type text [not null, note: 'MAIN_TURN | SUB_BRANCH_SELECTION | CONDENSED_CONTEXT_NOTE | PROMOTED_QUOTE']
  source_conversation_id uuid
  source_stage_id uuid
  source_turn_id uuid
  source_branch_id uuid
  promoted_from_quote_ref_id uuid
  source_tombstone_id uuid [ref: > tombstones.id]
  source_revision bigint [not null, default: 1]
  title text
  content text [not null]
  is_active boolean [not null, default: true]
  soft_deleted_at timestamptz
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
}

Table knowledge_chunks {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  knowledge_item_id uuid [not null, ref: > knowledge_items.id]
  index_generation_id uuid [not null, ref: > index_generations.id]
  source_stage_id uuid
  source_type text [not null]
  source_revision bigint [not null]
  chunk_index int [not null]
  content text [not null]
  search_text text [not null]
  search_document tsvector
  technical_terms text[] [not null]
  embedding vector_1536
  is_active boolean [not null, default: true]
  created_at timestamptz [not null]
}

Table embedding_outbox {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  knowledge_item_id uuid
  chunk_id uuid [not null, ref: > knowledge_chunks.id]
  index_generation_id uuid [not null, ref: > index_generations.id]
  source_revision bigint [not null]
  idempotency_key text [unique, not null]
  status text [not null]
  error_category text
  estimated_tokens int [not null, default: 0]
  attempt_count int [not null, default: 0]
  next_retry_at timestamptz [not null]
  worker_token uuid
  lease_expires_at timestamptz
  last_error_code text
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
}

Table sot_decisions {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  title text [not null]
  scope_description text [not null]
  decision_content text [not null]
  rationale text
  status text [not null, note: 'ACTIVE | SUPERSEDED | REVOKED']
  supersedes_decision_id uuid [ref: > sot_decisions.id]
  confirmed_by_user_id uuid [not null, ref: > users.id]
  confirmed_at timestamptz [not null]
  source_revision bigint [not null, default: 1]
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
}

Table sot_decision_evidences {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  decision_id uuid [not null, ref: > sot_decisions.id]
  evidence_kind text [not null, note: 'KB_ITEM | MAIN_TURN | SUB_BRANCH_TURN']
  evidence_source_id uuid [not null]
  display_label text
  evidence_status text [not null, note: 'AVAILABLE | UNAVAILABLE']
  tombstone_id uuid [ref: > tombstones.id]
  created_at timestamptz [not null]
}

Table context_box_items {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  conversation_id uuid
  target_kind text [not null, note: 'MAIN_STAGE | CHAPTER | TURN | SUB_BRANCH']
  target_id uuid [not null]
  summary_snippet text [not null]
  link_status text [not null, note: 'AVAILABLE | UNAVAILABLE']
  tombstone_id uuid [ref: > tombstones.id]
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
}

Table ai_jobs {
  id uuid [pk]
  project_id uuid [ref: > projects.id]
  initiated_by_user_id uuid [ref: > users.id]
  correlation_id uuid [not null]
  job_type text [not null]
  target_scope_type text
  target_scope_id uuid
  status text [not null, note: 'PENDING | PROCESSING | REVIEW_REQUIRED | COMPLETED | FAILED | CANCELLED']
  result_payload jsonb
  error_code text
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
  finished_at timestamptz
}

Table ai_job_provider_steps {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  job_id uuid [not null, ref: > ai_jobs.id]
  source_scope_type text [not null]
  source_scope_id uuid [not null]
  native_output_steps json [not null]
  created_at timestamptz [not null]
}

Table deletion_sessions {
  id uuid [pk]
  project_id uuid [not null, ref: > projects.id]
  initiated_by_user_id uuid [not null, ref: > users.id]
  target_type text [not null, note: 'MAIN_STAGE | CONVERSATION | PROJECT']
  target_id uuid [not null]
  status text [not null, note: 'PREPARING | READY_FOR_CONFIRM | EXECUTING | COMPLETED | ABORTED | CANCELLED']
  created_at timestamptz [not null]
  updated_at timestamptz [not null]
  finished_at timestamptz
}

Table deletion_stage_items {
  id uuid [pk]
  deletion_session_id uuid [not null, ref: > deletion_sessions.id]
  project_id uuid [not null, ref: > projects.id]
  main_stage_id uuid [not null]
  previous_stage_status text [not null, note: 'ACTIVE | LOCKED_READONLY']
  stage_status text [not null, note: 'PENDING | PROCESSING | REVIEW_REQUIRED | SAVED | FAILED | SKIPPED']
  skip_warning_acknowledged boolean [not null, default: false]
  condensation_job_id uuid [ref: > ai_jobs.id]
  updated_at timestamptz [not null]
}

Table export_jobs {
  id uuid [pk]
  user_id uuid [not null, ref: > users.id]
  project_id uuid [ref: > projects.id]
  conversation_id uuid
  export_scope text [not null, note: 'PROJECT_ARCHIVE | CONVERSATION | PERSONAL_INTELLIGENCE']
  export_format text [not null, note: 'MARKDOWN | JSON']
  status text [not null, note: 'PENDING | PROCESSING | COMPLETED | FAILED | EXPIRED | PURGED']
  storage_object_key text
  file_size_bytes bigint
  created_at timestamptz [not null]
  completed_at timestamptz
  expires_at timestamptz
}

Table ai_usage_records {
  provider_call_id uuid [pk]
  correlation_id uuid [not null]
  contextflow_user_id uuid [ref: > users.id]
  contextflow_project_id uuid [ref: > projects.id]
  source_conversation_id uuid
  source_turn_id uuid
  job_id uuid
  source_knowledge_item_id uuid
  source_chunk_id uuid
  chunk_batch_id uuid
  index_generation_id uuid
  task_type text [not null]
  provider text [not null]
  api_interface text [not null]
  model text [not null]
  provider_request_id text
  credential_id uuid [not null]
  credential_version bigint [not null]
  owner_scope text [not null]
  credential_tier text [not null]
  google_cloud_project_ref text
  attempt_number int [not null]
  occurred_at timestamptz [not null]
  completed_at timestamptz
  execution_status text [not null]
  error_code text
  usage_status text [not null]
  usage jsonb [not null]
}

Table ai_execution_audits {
  id uuid [pk]
  correlation_id uuid [not null]
  provider_call_id uuid
  contextflow_user_id uuid [ref: > users.id]
  contextflow_project_id uuid [ref: > projects.id]
  source_conversation_id uuid
  source_turn_id uuid
  job_id uuid
  prompt_envelope_version text [not null]
  adapter_version text [not null]
  effective_privacy_tier text [not null]
  intent_context jsonb
  evidence_sufficiency text
  retrieval_status text
  estimated_input_tokens int
  pruning_applied boolean [not null]
  selected_source_ids jsonb [not null]
  latency_ms int
  execution_status text [not null]
  normalized_error_code text
  created_at timestamptz [not null]
}
```

---

## 3. Từ điển Dữ liệu & Quy tắc Nghiệp vụ theo 6 Phân hệ

### Phân hệ 1 — Identity, Credentials & Platform Admin (11 bảng)

- **`users` & `user_oauth_accounts` (`USR-01`, `USR-03`, `ADM-01`):** Lưu tài khoản, mật khẩu băm có salt (`password_hash` nullable nếu chỉ dùng Google OAuth 2.0), vai trò (`USER`/`ADMIN`), trạng thái (`ACTIVE`/`DISABLED`), giao diện sáng/tối, công tắc độc lập `personal_intelligence_enabled` và hồ sơ cá nhân Lớp 1.
- **`personal_skills` (`USR-03`):** Lưu kỹ năng cá nhân của User; có thể sao chép từ `intelligence_templates` loại `PERSONA`/`PROJECT_SKILL` mà không bị ghi đè khi Admin sửa mẫu.
- **`ai_credentials` (`USR-15`, `ADM-02`, `CF-DEC-039/045`):** Envelope encryption (`encrypted_secret`, `wrapped_dek`, `kek_version` — KEK nằm hoàn toàn ngoài DB). Ràng buộc partial unique đảm bảo tối đa **1 `PLATFORM` key `ACTIVE`** toàn hệ thống và **1 `USER` key `ACTIVE`** mỗi tài khoản. Phân biệt rõ `ROTATED` với `REMOVED`/`REVOKED`.
- **`privacy_disclosure_acknowledgements` (`CF-DEC-044`):** Ghi dấu kiểm toán việc Owner/User đã xác nhận điều khoản Unpaid Services cho đúng `disclosure_version`, `credential_id`, `credential_version`, `effective_tier` và `google_cloud_project_ref`.
- **`task_model_registry` (`ADM-02`, `CF-DEC-037/039/047`):** Tách rời hoàn toàn `primary_model`/`fallback_model` khỏi `credential_owner_scope`. Seed mặc định theo bảng AI Studio Free Tier (`gemini-3.8-flash` cho Chat & Main/Conv Condensation; `gemini-3.5-flash-lite` cho `CHAPTER_*` và `SUB_BRANCH_*`; `gemini-embedding-2` cho Embeddings).
- **`platform_settings`, `intelligence_templates`, `prompt_templates` (`ADM-03`, `ADM-04`, `ADM-05`):** Cấu hình ngân sách Token (`SoftCap 32K`), thư viện mẫu Persona/Rule/Skill và mẫu Prompt A–E theo `task_type`.
- **`usage_quota_limits` & `user_usage_counters` (`ADM-07`, `CF-DEC-043`):** Tách hẳn bộ đếm hạn mức cấp tài khoản khỏi bảng `ai_usage_records` để xóa Project không bao giờ reset hạn mức người dùng.

### Phân hệ 2 — Project & Project Intelligence Lớp 2 (3 bảng)

- **`projects` (`USR-02`, `USR-04`, `CF-DEC-017/032`):** Lưu `project_information` (dữ liệu nền Lớp 2, không có công tắc con), công tắc tổng `project_intelligence_enabled` và vòng đời xóa `DELETING`/`DELETED`.
- **`project_rules` (`USR-04`, `CF-DEC-032`):** `enforcement_level` chỉ nhận `MANDATORY` hoặc `OVERRIDABLE` (mặc định `OVERRIDABLE`). Khi công tắc tổng Project tắt, `is_enabled` của từng Rule/Skill vẫn được giữ nguyên.
- **`project_skills` (`USR-04`, `CF-DEC-032`):** Hướng dẫn chuyên môn có thể ngoại lệ cục bộ; không có cột `enforcement_level`.

### Phân hệ 3 — Hội thoại Hai tầng, Chapters, Explicit References & Continuity (12 bảng)

- **`conversations`, `main_stages`, `sub_branches` (`CF-DEC-009/014`):** `main_stages.parent_stage_id` biểu diễn tuyến Rollover và Macro-Fork (không có Genesis Block). `main_stages.previous_status` lưu trạng thái trước khi khóa (`ACTIVE` hoặc `LOCKED_READONLY`) để `ABORT/UNLOCK` khôi phục chính xác (`CF-DEC-049`).
- **`chapters` & `chapter_summaries` (`USR-11`, `CF-DEC-047/048`):** `chapters` nhóm các Turn liên tiếp trong cùng Main Stage. `chapter_summaries.approval_status` bắt buộc là `USER_APPROVED` hoặc `USER_EDITED` mới đủ điều kiện để Context Compiler tái sử dụng làm `CHAPTER_SUMMARY` cho Main tổ tiên ngoài Active Window.
- **`turns`, `turn_main_references`, `turn_quote_references` (`CF-DEC-033/034/035`):** `turns.user_content_blocks` (JSONB) giữ thứ tự hiển thị nhiều block `TEXT`/`QUOTE_REF`. `turn_main_references` lưu metadata `@Main` (cùng Conversation, hiệu lực 1 Turn). `turn_quote_references` lưu snapshot bất biến, Dual-Anchor `locator`, `content_hash` SHA-256 và cờ `exclude_from_auto_kb`.
- **`continuity_epochs`, `continuity_turn_entries`, `ai_requests`, `ai_request_events` (`CF-DEC-038/040/041/050`):** Giữ nguyên toàn bộ thiết kế đã khóa ở `A-11 v2.0`, gồm 1-slot/tuyến, 1-active-epoch/tuyến, `ON DELETE SET NULL (epoch_id)` và `one_terminal_event_per_request`.

### Phân hệ 4 — Project Knowledge Base, Hybrid Retrieval & Outbox (4 bảng)

- **`index_generations`, `knowledge_items`, `knowledge_chunks`, `embedding_outbox` (`CF-DEC-018–022`, `042`):** Khớp hoàn toàn `A-11 v2.0` (`V002`): vector `1536` chiều HNSW cosine, trigger `public.cf_vi` điền `tsvector` GIN, `technical_terms text[]` GIN cho Exact Lookup, và Outbox 7 nhóm lỗi.

### Phân hệ 5 — Source of Truth, Context Box & Tombstones (4 bảng)

- **`tombstones` (`CF-DEC-015`):** Chỉ lưu metadata tối thiểu (`object_type`, `original_object_id`, `display_label`, `deleted_at`) — cấm lưu nội dung hội thoại hoặc Provider steps.
- **`sot_decisions` & `sot_decision_evidences` (`USR-08`, `CF-DEC-005/012/026`):** Quản lý trạng thái hiệu lực (`ACTIVE`, `SUPERSEDED`, `REVOKED`) và quan hệ thay thế (`supersedes_decision_id`) không dùng Domain Enum đóng. Khi nguồn căn cứ bị xóa, `sot_decision_evidences.evidence_status` chuyển `UNAVAILABLE` và trỏ `tombstone_id`, tuyệt đối không thu hồi quyết định trong `sot_decisions`.
- **`context_box_items` (`USR-12`, `CF-DEC-006/015`):** Chỉ phục vụ điều hướng. Khi Turn bị tách sang Sub-Branch, vẫn lần theo `target_id`; khi nguồn bị xóa, `link_status` chuyển `UNAVAILABLE` và xóa `summary_snippet` xem trước thành chuỗi rỗng/nhãn trạng thái.

### Phân hệ 6 — AI Jobs, Deletion State Machine, Usage, Audit & Exports (7 bảng)

- **`ai_jobs` & `ai_job_provider_steps` (`ADM-06`, `CF-DEC-041/047`):** Theo dõi trạng thái mọi tác vụ AI bất đồng bộ (`MAIN_STAGE_CONDENSATION`, `CONVERSATION_CONDENSATION`, `SUB_BRANCH_CHERRY_PICK_CONDENSE`, `SUB_BRANCH_CONDENSE_ALL`, `CHAPTER_TOPIC_DETECTION`, `CHAPTER_SUMMARY_GENERATION`, `PROJECT_DELETION`). Tách `ai_job_provider_steps` riêng có chỉ mục `(project_id, source_scope_type, source_scope_id)` để purge sạch ngay khi xóa nguồn hội thoại (`CF-DEC-041` Mục 7).
- **`deletion_sessions` & `deletion_stage_items` (`USR-02A/02B/02C`, `CF-DEC-016/049`):** Quản lý máy trạng thái xóa có cô đọng cho cả Main Stage độc lập (`ABORT`/`UNLOCK`/`SKIP` có cảnh báo) lẫn Conversation nhiều Main Stage (`PENDING`/`PROCESSING`/`REVIEW_REQUIRED`/`SAVED`/`FAILED`/`SKIPPED`).
- **`export_jobs` (`USR-14`, `CF-DEC-051`):** Lưu yêu cầu xuất Markdown/JSON; bị chặn tạo mới và chặn công bố khi Project ở trạng thái `DELETING`, đồng thời hỗ trợ Worker dọn file trên object storage/đĩa khi xóa Project.
- **`ai_usage_records` & `ai_execution_audits` (`CF-DEC-043`, `030G`):** Core-owned SoR; không lưu raw prompt/steps/secret.

---

## 4. Bộ DDL PostgreSQL 16 Hoàn chỉnh (`V001` – `V005`)

Toàn bộ script bên dưới được thiết kế để chạy tuần tự bằng Flyway trên PostgreSQL 16 (`pgvector >= 0.8`).

### 4.1. `V001__identity_credentials_admin.sql`

```sql
CREATE SCHEMA IF NOT EXISTS contextflow;
SET LOCAL search_path TO contextflow, public;

CREATE TABLE users (
    id uuid PRIMARY KEY,
    email text NOT NULL UNIQUE CHECK (length(btrim(email)) > 3),
    password_hash text,
    display_name text NOT NULL CHECK (length(btrim(display_name)) > 0),
    role text NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    status text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'DISABLED')),
    theme_preference text NOT NULL DEFAULT 'SYSTEM' CHECK (theme_preference IN ('LIGHT', 'DARK', 'SYSTEM')),
    personal_intelligence_enabled boolean NOT NULL DEFAULT true,
    personal_profile_text text,
    personal_instructions text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE user_oauth_accounts (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider text NOT NULL CHECK (provider IN ('GOOGLE')),
    provider_subject text NOT NULL,
    email text,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (provider, provider_subject)
);

CREATE TABLE personal_skills (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name text NOT NULL CHECK (length(btrim(name)) > 0),
    description text,
    content text NOT NULL,
    priority integer NOT NULL DEFAULT 100 CHECK (priority >= 0),
    is_enabled boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX personal_skills_user_idx ON personal_skills (user_id, is_enabled, priority, id);

-- Core-owned Envelope Encryption Credentials (CF-DEC-039 / CF-DEC-045)
CREATE TABLE ai_credentials (
    id uuid PRIMARY KEY,
    owner_scope text NOT NULL CHECK (owner_scope IN ('PLATFORM', 'USER')),
    owner_user_id uuid REFERENCES users(id) ON DELETE CASCADE,
    credential_version bigint NOT NULL CHECK (credential_version > 0),
    status text NOT NULL CHECK (status IN ('ACTIVE', 'ROTATED', 'REMOVED', 'REVOKED', 'BLOCKED')),
    masked_label text NOT NULL,
    encrypted_secret bytea NOT NULL,
    wrapped_dek bytea NOT NULL,
    kek_version text NOT NULL,
    declared_tier text NOT NULL CHECK (declared_tier IN ('FREE', 'PAID', 'UNKNOWN')),
    google_cloud_project_ref text,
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

CREATE TABLE privacy_disclosure_acknowledgements (
    id uuid PRIMARY KEY,
    actor_user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    credential_id uuid NOT NULL REFERENCES ai_credentials(id) ON DELETE CASCADE,
    credential_version bigint NOT NULL CHECK (credential_version > 0),
    disclosure_version text NOT NULL,
    scope text NOT NULL CHECK (scope IN ('CREDENTIAL_SETUP', 'WORKSPACE_OPERATION')),
    effective_tier text NOT NULL CHECK (effective_tier IN ('FREE', 'UNKNOWN')),
    google_cloud_project_ref text,
    acknowledged_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (actor_user_id, credential_id, credential_version, disclosure_version, scope)
);

-- Task Model Registry tách rời Credential Resolver (CF-DEC-037 / CF-DEC-039)
CREATE TABLE task_model_registry (
    task_type text PRIMARY KEY CHECK (task_type IN (
        'CHAT_MAIN', 'CHAT_SUB_BRANCH',
        'MAIN_STAGE_CONDENSATION', 'CONVERSATION_CONDENSATION',
        'SUB_BRANCH_CHERRY_PICK_CONDENSE', 'SUB_BRANCH_CONDENSE_ALL',
        'CHAPTER_TOPIC_DETECTION', 'CHAPTER_SUMMARY_GENERATION',
        'KB_CHUNK_EMBEDDING', 'QUERY_EMBEDDING'
    )),
    credential_owner_scope text NOT NULL CHECK (credential_owner_scope IN ('USER', 'PLATFORM')),
    api_interface text NOT NULL CHECK (api_interface IN ('INTERACTIONS', 'EMBEDDINGS', 'GENERATE_CONTENT')),
    primary_model text NOT NULL,
    fallback_model text,
    is_enabled boolean NOT NULL DEFAULT true,
    updated_by_user_id uuid REFERENCES users(id) ON DELETE SET NULL,
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- Seed cấu hình khởi điểm bám hạn mức AI Studio Free Tier (CF-DEC-037 / A-11 030A)
INSERT INTO task_model_registry (task_type, credential_owner_scope, api_interface, primary_model, fallback_model) VALUES
    ('CHAT_MAIN', 'USER', 'INTERACTIONS', 'gemini-3.8-flash', NULL),
    ('CHAT_SUB_BRANCH', 'USER', 'INTERACTIONS', 'gemini-3.8-flash', NULL),
    ('MAIN_STAGE_CONDENSATION', 'PLATFORM', 'INTERACTIONS', 'gemini-3.8-flash', NULL),
    ('CONVERSATION_CONDENSATION', 'PLATFORM', 'INTERACTIONS', 'gemini-3.8-flash', NULL),
    ('SUB_BRANCH_CHERRY_PICK_CONDENSE', 'PLATFORM', 'INTERACTIONS', 'gemini-3.5-flash-lite', NULL),
    ('SUB_BRANCH_CONDENSE_ALL', 'PLATFORM', 'INTERACTIONS', 'gemini-3.5-flash-lite', NULL),
    ('CHAPTER_TOPIC_DETECTION', 'PLATFORM', 'INTERACTIONS', 'gemini-3.5-flash-lite', NULL),
    ('CHAPTER_SUMMARY_GENERATION', 'PLATFORM', 'INTERACTIONS', 'gemini-3.5-flash-lite', NULL),
    ('KB_CHUNK_EMBEDDING', 'PLATFORM', 'EMBEDDINGS', 'gemini-embedding-2', NULL),
    ('QUERY_EMBEDDING', 'PLATFORM', 'EMBEDDINGS', 'gemini-embedding-2', NULL);

CREATE TABLE platform_settings (
    setting_key text PRIMARY KEY,
    setting_value jsonb NOT NULL,
    description text,
    updated_by_user_id uuid REFERENCES users(id) ON DELETE SET NULL,
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE intelligence_templates (
    id uuid PRIMARY KEY,
    template_type text NOT NULL CHECK (template_type IN ('PERSONA', 'PROJECT_RULE', 'PROJECT_SKILL')),
    name text NOT NULL CHECK (length(btrim(name)) > 0),
    description text,
    content text NOT NULL,
    default_enforcement_level text CHECK (
        default_enforcement_level IS NULL OR default_enforcement_level IN ('MANDATORY', 'OVERRIDABLE')
    ),
    created_by_user_id uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CHECK ((template_type = 'PROJECT_RULE') = (default_enforcement_level IS NOT NULL))
);

CREATE TABLE prompt_templates (
    id uuid PRIMARY KEY,
    task_type text NOT NULL REFERENCES task_model_registry(task_type),
    version integer NOT NULL CHECK (version > 0),
    name text NOT NULL,
    template_body text NOT NULL,
    is_active boolean NOT NULL DEFAULT false,
    updated_by_user_id uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (task_type, version)
);

CREATE UNIQUE INDEX one_active_prompt_template_per_task
    ON prompt_templates (task_type)
    WHERE is_active = true;

-- ADM-07: Hạn mức sử dụng và bộ đếm tách biệt khỏi vòng đời Project/Usage Record
CREATE TABLE usage_quota_limits (
    id uuid PRIMARY KEY,
    scope_type text NOT NULL CHECK (scope_type IN ('GLOBAL_DEFAULT', 'USER', 'PROJECT')),
    scope_id uuid,
    max_monthly_tokens bigint CHECK (max_monthly_tokens IS NULL OR max_monthly_tokens >= 0),
    max_project_rules integer CHECK (max_project_rules IS NULL OR max_project_rules >= 0),
    max_project_skills integer CHECK (max_project_skills IS NULL OR max_project_skills >= 0),
    max_storage_bytes bigint CHECK (max_storage_bytes IS NULL OR max_storage_bytes >= 0),
    updated_by_user_id uuid REFERENCES users(id) ON DELETE SET NULL,
    updated_at timestamptz NOT NULL DEFAULT now(),
    CHECK ((scope_type = 'GLOBAL_DEFAULT') = (scope_id IS NULL))
);

CREATE UNIQUE INDEX unique_quota_limit_scope
    ON usage_quota_limits (scope_type, scope_id) NULLS NOT DISTINCT;

CREATE TABLE user_usage_counters (
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    period_key text NOT NULL,
    total_input_tokens bigint NOT NULL DEFAULT 0 CHECK (total_input_tokens >= 0),
    total_output_tokens bigint NOT NULL DEFAULT 0 CHECK (total_output_tokens >= 0),
    total_requests bigint NOT NULL DEFAULT 0 CHECK (total_requests >= 0),
    updated_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, period_key)
);
```

### 4.2. `V002__projects_and_intelligence.sql`

```sql
SET LOCAL search_path TO contextflow, public;

CREATE TABLE projects (
    id uuid PRIMARY KEY,
    owner_user_id uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    name text NOT NULL CHECK (length(btrim(name)) > 0),
    description text,
    project_information text,
    project_intelligence_enabled boolean NOT NULL DEFAULT true,
    status text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'ARCHIVED', 'DELETING', 'DELETED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX projects_owner_status_idx ON projects (owner_user_id, status, updated_at DESC);

CREATE TABLE project_rules (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    name text NOT NULL CHECK (length(btrim(name)) > 0),
    content text NOT NULL,
    enforcement_level text NOT NULL DEFAULT 'OVERRIDABLE'
        CHECK (enforcement_level IN ('MANDATORY', 'OVERRIDABLE')),
    priority integer NOT NULL DEFAULT 100 CHECK (priority >= 0),
    is_enabled boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX project_rules_active_order_idx
    ON project_rules (project_id, enforcement_level, priority, id)
    WHERE is_enabled = true;

CREATE TABLE project_skills (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    name text NOT NULL CHECK (length(btrim(name)) > 0),
    description text,
    content text NOT NULL,
    priority integer NOT NULL DEFAULT 100 CHECK (priority >= 0),
    is_enabled boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX project_skills_active_order_idx
    ON project_skills (project_id, priority, id)
    WHERE is_enabled = true;
```

### 4.3. `V003__conversations_chat_sse_continuity.sql`

```sql
SET LOCAL search_path TO contextflow, public;

CREATE TABLE conversations (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    title text NOT NULL CHECK (length(btrim(title)) > 0),
    status text NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'ARCHIVED', 'LOCKED_READONLY', 'DELETING')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (project_id, id)
);

CREATE INDEX conversations_project_idx ON conversations (project_id, status, updated_at DESC);

CREATE TABLE main_stages (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    parent_stage_id uuid,
    stage_order integer NOT NULL CHECK (stage_order > 0),
    title text NOT NULL CHECK (length(btrim(title)) > 0),
    status text NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'LOCKED_READONLY', 'DELETION_PREPARING', 'DELETING')),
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

-- Living Outline Chapters & Summaries (USR-11 / CF-DEC-047 / CF-DEC-048)
CREATE TABLE chapters (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    main_stage_id uuid NOT NULL,
    title text NOT NULL CHECK (length(btrim(title)) > 0),
    display_order integer NOT NULL CHECK (display_order > 0),
    start_sequence_no bigint CHECK (start_sequence_no IS NULL OR start_sequence_no > 0),
    end_sequence_no bigint CHECK (end_sequence_no IS NULL OR end_sequence_no >= start_sequence_no),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (project_id, conversation_id, main_stage_id, id),
    FOREIGN KEY (project_id, conversation_id, main_stage_id)
        REFERENCES main_stages(project_id, conversation_id, id) ON DELETE CASCADE
);

CREATE TABLE chapter_summaries (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    main_stage_id uuid NOT NULL,
    chapter_id uuid NOT NULL,
    version integer NOT NULL CHECK (version > 0),
    summary_text text NOT NULL,
    approval_status text NOT NULL CHECK (approval_status IN (
        'DRAFT', 'USER_APPROVED', 'USER_EDITED', 'SUPERSEDED'
    )),
    source_revision_snapshot bigint NOT NULL CHECK (source_revision_snapshot > 0),
    approved_by_user_id uuid REFERENCES users(id) ON DELETE SET NULL,
    approved_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (chapter_id, version),
    FOREIGN KEY (project_id, conversation_id, main_stage_id, chapter_id)
        REFERENCES chapters(project_id, conversation_id, main_stage_id, id) ON DELETE CASCADE,
    CHECK ((approval_status IN ('USER_APPROVED', 'USER_EDITED')) = (approved_at IS NOT NULL))
);

CREATE UNIQUE INDEX one_active_approved_summary_per_chapter
    ON chapter_summaries (chapter_id)
    WHERE approval_status IN ('USER_APPROVED', 'USER_EDITED');

CREATE TABLE sub_branches (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    main_stage_id uuid NOT NULL,
    anchor_turn_id uuid NOT NULL,
    title text NOT NULL CHECK (length(btrim(title)) > 0),
    status text NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'ARCHIVED', 'LOCKED_READONLY', 'DELETING')),
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (project_id, conversation_id, main_stage_id, id),
    FOREIGN KEY (project_id, conversation_id, main_stage_id)
        REFERENCES main_stages(project_id, conversation_id, id) ON DELETE CASCADE
);

-- Provider Continuity Epochs (CF-DEC-040 / CF-DEC-041)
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

-- Chat Requests & SSE Event Store (CF-DEC-050)
CREATE TABLE ai_requests (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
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

-- Turns, @Main Metadata, Quote Snapshots & Continuity Entries
CREATE TABLE turns (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    main_stage_id uuid NOT NULL,
    sub_branch_id uuid,
    chapter_id uuid,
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
    FOREIGN KEY (project_id, conversation_id, main_stage_id, chapter_id)
        REFERENCES chapters(project_id, conversation_id, main_stage_id, id)
        ON DELETE SET NULL (chapter_id),
    FOREIGN KEY (project_id, conversation_id, main_stage_id, request_id)
        REFERENCES ai_requests(project_id, conversation_id, main_stage_id, id)
        DEFERRABLE INITIALLY DEFERRED
);

ALTER TABLE sub_branches
    ADD FOREIGN KEY (project_id, conversation_id, main_stage_id, anchor_turn_id)
    REFERENCES turns(project_id, conversation_id, main_stage_id, id)
    DEFERRABLE INITIALLY DEFERRED;

-- @Main explicit reference metadata (CF-DEC-033 — scoped to same conversation)
CREATE TABLE turn_main_references (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    turn_id uuid NOT NULL,
    granularity text NOT NULL CHECK (granularity IN ('STAGE', 'CHAPTER', 'TURN')),
    target_stage_id uuid NOT NULL,
    target_chapter_id uuid,
    target_turn_id uuid,
    display_label text NOT NULL,
    link_status text NOT NULL DEFAULT 'AVAILABLE' CHECK (link_status IN ('AVAILABLE', 'UNAVAILABLE')),
    tombstone_id uuid,
    created_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (project_id, conversation_id, turn_id)
        REFERENCES turns(project_id, conversation_id, id) ON DELETE CASCADE,
    CHECK ((granularity = 'CHAPTER') = (target_chapter_id IS NOT NULL)),
    CHECK ((granularity = 'TURN') = (target_turn_id IS NOT NULL))
);

CREATE INDEX turn_main_refs_by_turn ON turn_main_references (turn_id);
CREATE INDEX turn_main_refs_by_target ON turn_main_references (project_id, conversation_id, target_stage_id);

-- Quote-to-Prompt immutable snapshots (CF-DEC-034 / CF-DEC-035)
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
    link_status text NOT NULL DEFAULT 'AVAILABLE' CHECK (link_status IN ('AVAILABLE', 'UNAVAILABLE')),
    tombstone_id uuid,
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

-- Usage Attribution & Execution Audit (CF-DEC-043 / A-11 030G)
CREATE TABLE ai_usage_records (
    provider_call_id uuid PRIMARY KEY,
    correlation_id uuid NOT NULL,
    contextflow_user_id uuid REFERENCES users(id) ON DELETE SET NULL,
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

CREATE INDEX ai_usage_by_project ON ai_usage_records (contextflow_project_id, occurred_at DESC);
CREATE INDEX ai_usage_by_correlation ON ai_usage_records (correlation_id);

CREATE TABLE ai_execution_audits (
    id uuid PRIMARY KEY,
    correlation_id uuid NOT NULL,
    provider_call_id uuid,
    contextflow_user_id uuid REFERENCES users(id) ON DELETE SET NULL,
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
```

### 4.4. `V004__knowledge_base_sot_tombstones.sql`

```sql
CREATE EXTENSION IF NOT EXISTS vector WITH SCHEMA public;
CREATE EXTENSION IF NOT EXISTS unaccent WITH SCHEMA public;

CREATE TEXT SEARCH CONFIGURATION public.cf_vi (COPY = pg_catalog.simple);
ALTER TEXT SEARCH CONFIGURATION public.cf_vi
    ALTER MAPPING FOR hword, hword_part, word
    WITH public.unaccent, pg_catalog.simple;

SET LOCAL search_path TO contextflow, public;

-- Tombstones: chỉ lưu metadata tối thiểu (CF-DEC-015 — không chứa nội dung gốc hay Provider steps)
CREATE TABLE tombstones (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    object_type text NOT NULL CHECK (object_type IN (
        'CONVERSATION', 'MAIN_STAGE', 'CHAPTER', 'TURN', 'SUB_BRANCH', 'KB_ITEM'
    )),
    original_object_id uuid NOT NULL,
    display_label text NOT NULL,
    deleted_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (project_id, id),
    UNIQUE (project_id, object_type, original_object_id)
);

ALTER TABLE turn_main_references
    ADD FOREIGN KEY (project_id, tombstone_id)
    REFERENCES tombstones(project_id, id) ON DELETE SET NULL (tombstone_id);

ALTER TABLE turn_quote_references
    ADD FOREIGN KEY (project_id, tombstone_id)
    REFERENCES tombstones(project_id, id) ON DELETE SET NULL (tombstone_id);

-- Project Knowledge Base, pgvector HNSW, FTS GIN & Outbox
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
    source_branch_id uuid,
    promoted_from_quote_ref_id uuid,
    source_tombstone_id uuid,
    source_revision bigint NOT NULL DEFAULT 1 CHECK (source_revision > 0),
    title text,
    content text NOT NULL,
    is_active boolean NOT NULL DEFAULT true,
    soft_deleted_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (project_id, id),
    FOREIGN KEY (project_id, source_tombstone_id)
        REFERENCES tombstones(project_id, id) ON DELETE SET NULL (source_tombstone_id)
);

CREATE UNIQUE INDEX one_active_promoted_quote_per_ref
    ON knowledge_items (project_id, promoted_from_quote_ref_id)
    WHERE promoted_from_quote_ref_id IS NOT NULL AND is_active = true;

CREATE INDEX knowledge_items_source_turn_idx
    ON knowledge_items (project_id, source_turn_id)
    WHERE source_turn_id IS NOT NULL;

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

CREATE TABLE embedding_outbox (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    knowledge_item_id uuid,
    chunk_id uuid NOT NULL REFERENCES knowledge_chunks(id) ON DELETE CASCADE,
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

-- Source of Truth (CF-DEC-005 / CF-DEC-012 / CF-DEC-026 — không dùng Domain Enum đóng)
CREATE TABLE sot_decisions (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    title text NOT NULL CHECK (length(btrim(title)) > 0),
    scope_description text NOT NULL CHECK (length(btrim(scope_description)) > 0),
    decision_content text NOT NULL,
    rationale text,
    status text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'SUPERSEDED', 'REVOKED')),
    supersedes_decision_id uuid,
    confirmed_by_user_id uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    confirmed_at timestamptz NOT NULL DEFAULT now(),
    source_revision bigint NOT NULL DEFAULT 1 CHECK (source_revision > 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (project_id, id),
    FOREIGN KEY (project_id, supersedes_decision_id)
        REFERENCES sot_decisions(project_id, id) ON DELETE SET NULL (supersedes_decision_id),
    CHECK (supersedes_decision_id IS DISTINCT FROM id)
);

CREATE INDEX sot_decisions_project_status_idx
    ON sot_decisions (project_id, status, confirmed_at DESC);

CREATE TABLE sot_decision_evidences (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL,
    decision_id uuid NOT NULL,
    evidence_kind text NOT NULL CHECK (evidence_kind IN ('KB_ITEM', 'MAIN_TURN', 'SUB_BRANCH_TURN')),
    evidence_source_id uuid NOT NULL,
    display_label text,
    evidence_status text NOT NULL DEFAULT 'AVAILABLE' CHECK (evidence_status IN ('AVAILABLE', 'UNAVAILABLE')),
    tombstone_id uuid,
    created_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (project_id, decision_id)
        REFERENCES sot_decisions(project_id, id) ON DELETE CASCADE,
    FOREIGN KEY (project_id, tombstone_id)
        REFERENCES tombstones(project_id, id) ON DELETE SET NULL (tombstone_id)
);

CREATE INDEX sot_evidences_by_source
    ON sot_decision_evidences (project_id, evidence_kind, evidence_source_id);

-- Context Box (CF-DEC-006 / CF-DEC-015 — chỉ điều hướng, không tự nạp vào Prompt)
CREATE TABLE context_box_items (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    conversation_id uuid,
    target_kind text NOT NULL CHECK (target_kind IN ('MAIN_STAGE', 'CHAPTER', 'TURN', 'SUB_BRANCH')),
    target_id uuid NOT NULL,
    summary_snippet text NOT NULL DEFAULT '',
    link_status text NOT NULL DEFAULT 'AVAILABLE' CHECK (link_status IN ('AVAILABLE', 'UNAVAILABLE')),
    tombstone_id uuid,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (project_id, tombstone_id)
        REFERENCES tombstones(project_id, id) ON DELETE SET NULL (tombstone_id)
);

CREATE INDEX context_box_by_target ON context_box_items (project_id, target_kind, target_id);
```

### 4.5. `V005__ai_jobs_deletion_and_exports.sql`

```sql
SET LOCAL search_path TO contextflow, public;

-- Background AI Jobs & Provider Technical Steps (ADM-06 / CF-DEC-041 Mục 7 / CF-DEC-047)
CREATE TABLE ai_jobs (
    id uuid PRIMARY KEY,
    project_id uuid REFERENCES projects(id) ON DELETE CASCADE,
    initiated_by_user_id uuid REFERENCES users(id) ON DELETE SET NULL,
    correlation_id uuid NOT NULL,
    job_type text NOT NULL CHECK (job_type IN (
        'MAIN_STAGE_CONDENSATION', 'CONVERSATION_CONDENSATION',
        'SUB_BRANCH_CHERRY_PICK_CONDENSE', 'SUB_BRANCH_CONDENSE_ALL',
        'CHAPTER_TOPIC_DETECTION', 'CHAPTER_SUMMARY_GENERATION',
        'INDEX_GENERATION_REBUILD', 'PROJECT_DELETION_CLEANUP'
    )),
    target_scope_type text,
    target_scope_id uuid,
    status text NOT NULL CHECK (status IN (
        'PENDING', 'PROCESSING', 'REVIEW_REQUIRED', 'COMPLETED', 'FAILED', 'CANCELLED'
    )),
    result_payload jsonb,
    error_code text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    finished_at timestamptz
);

CREATE INDEX ai_jobs_admin_monitor_idx ON ai_jobs (status, created_at DESC);
CREATE INDEX ai_jobs_project_idx ON ai_jobs (project_id, job_type, created_at DESC);

CREATE TABLE ai_job_provider_steps (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    job_id uuid NOT NULL REFERENCES ai_jobs(id) ON DELETE CASCADE,
    source_scope_type text NOT NULL CHECK (source_scope_type IN (
        'TURN', 'SUB_BRANCH', 'MAIN_STAGE', 'CONVERSATION', 'PROJECT'
    )),
    source_scope_id uuid NOT NULL,
    native_output_steps json NOT NULL CHECK (json_typeof(native_output_steps) = 'array'),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX ai_job_steps_by_source
    ON ai_job_provider_steps (project_id, source_scope_type, source_scope_id);

-- State Machine xóa Main Stage độc lập (CF-DEC-049) & Conversation (CF-DEC-016)
CREATE TABLE deletion_sessions (
    id uuid PRIMARY KEY,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    initiated_by_user_id uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    target_type text NOT NULL CHECK (target_type IN ('MAIN_STAGE', 'CONVERSATION', 'PROJECT')),
    target_id uuid NOT NULL,
    status text NOT NULL CHECK (status IN (
        'PREPARING', 'READY_FOR_CONFIRM', 'EXECUTING', 'COMPLETED', 'ABORTED', 'CANCELLED'
    )),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    finished_at timestamptz
);

CREATE TABLE deletion_stage_items (
    id uuid PRIMARY KEY,
    deletion_session_id uuid NOT NULL REFERENCES deletion_sessions(id) ON DELETE CASCADE,
    project_id uuid NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    main_stage_id uuid NOT NULL,
    previous_stage_status text NOT NULL CHECK (previous_stage_status IN ('ACTIVE', 'LOCKED_READONLY')),
    stage_status text NOT NULL CHECK (stage_status IN (
        'PENDING', 'PROCESSING', 'REVIEW_REQUIRED', 'SAVED', 'FAILED', 'SKIPPED'
    )),
    skip_warning_acknowledged boolean NOT NULL DEFAULT false,
    condensation_job_id uuid REFERENCES ai_jobs(id) ON DELETE SET NULL,
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (deletion_session_id, main_stage_id)
);

-- Export Jobs (USR-14 / CF-DEC-051)
CREATE TABLE export_jobs (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    project_id uuid REFERENCES projects(id) ON DELETE CASCADE,
    conversation_id uuid,
    export_scope text NOT NULL CHECK (export_scope IN (
        'PROJECT_ARCHIVE', 'CONVERSATION', 'PERSONAL_INTELLIGENCE'
    )),
    export_format text NOT NULL CHECK (export_format IN ('MARKDOWN', 'JSON')),
    status text NOT NULL CHECK (status IN (
        'PENDING', 'PROCESSING', 'COMPLETED', 'FAILED', 'EXPIRED', 'PURGED'
    )),
    storage_object_key text,
    file_size_bytes bigint CHECK (file_size_bytes IS NULL OR file_size_bytes >= 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    completed_at timestamptz,
    expires_at timestamptz,
    CHECK ((export_scope = 'PERSONAL_INTELLIGENCE') = (project_id IS NULL))
);

CREATE INDEX export_jobs_project_idx ON export_jobs (project_id, status);
```

---

## 5. Ma trận Vòng đời Xóa, Cascade & Purge (`CF-DEC-013/015/016/017/041/043/049/051`)

| Thao tác xóa                                                           | Dữ liệu bị xóa cứng / Purge ngay                                                                                                                                                                                                                                                                                            | Dữ liệu bị xóa mềm / Đánh dấu `UNAVAILABLE`                                                                                                                                                            | Dữ liệu bắt buộc được BẢO TOÀN                                                                                                                                             |
| ---------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Xóa 1 Turn trong Sub-Branch (`USR-06`)**                             | `turns` (Turn đó), `continuity_turn_entries` của Turn, `ai_job_provider_steps` gắn Turn. Đánh dấu `continuity_epochs` hiện hành `INVALIDATED` và mở epoch mới.                                                                                                                                                              | Tạo `tombstones` (`TURN`), cập nhật `link_status = 'UNAVAILABLE'` cho `turn_quote_references`, `sot_decision_evidences`, `context_box_items` trỏ vào Turn.                                             | Quote snapshot đã gửi ở Turn đích khác; `knowledge_items` độc lập đã Promote/Condense; `sot_decisions`; `ai_usage_records`.                                                |
| **Xóa toàn bộ Sub-Branch (`USR-06`)**                                  | `sub_branches`, toàn bộ `turns` thuộc nhánh, toàn bộ `continuity_epochs` + `continuity_turn_entries` của nhánh, `ai_job_provider_steps` gắn nhánh.                                                                                                                                                                          | Tạo `tombstones` (`SUB_BRANCH`), cập nhật `UNAVAILABLE` cho tham chiếu liên quan.                                                                                                                      | Tri thức độc lập đã lưu trong `knowledge_items`; `sot_decisions`; `ai_usage_records`.                                                                                      |
| **Xóa Main Stage độc lập sau xác nhận cuối (`USR-02A`, `CF-DEC-049`)** | `main_stages`, `chapters`, `chapter_summaries`, `turns`, `sub_branches` trực thuộc, toàn bộ `continuity_epochs`/`entries` và `ai_job_provider_steps` gắn nguồn.                                                                                                                                                             | Xóa mềm `knowledge_items` & `knowledge_chunks` gốc (`is_active = false`, loại khỏi RAG ngay); tạo `tombstones` (`MAIN_STAGE`); đặt `UNAVAILABLE` cho `@Main`, Quote links, SoT evidences, Context Box. | `knowledge_items` độc lập mới cô đọng & đã xác nhận; `sot_decisions`; Quote snapshot ở Turn đích còn sống; `ai_usage_records` & `ai_execution_audits`.                     |
| **Xóa Conversation sau xác nhận cuối (`USR-02B`, `CF-DEC-016`)**       | `conversations` và toàn bộ cây `main_stages` → `turns` → `sub_branches` → `continuity_*` → `turn_quote_references` thuộc Turn trong Conversation bị xóa; `ai_job_provider_steps` gắn Conversation.                                                                                                                          | Xóa mềm mục KB gốc theo từng Main Stage; tạo `tombstones` (`CONVERSATION`); đặt `UNAVAILABLE` cho tham chiếu từ nơi khác.                                                                              | Tri thức độc lập đã xác nhận; mục Sub-Branch đã gộp độc lập; `sot_decisions`; Quote snapshot nằm ở Conversation khác còn sống; `ai_usage_records` & `ai_execution_audits`. |
| **Xóa Project (`USR-02C`, `CF-DEC-017`)**                              | Chuyển ngay `projects.status = 'DELETING'` (chặn toàn bộ API/RAG/SoT/Export mới). Deletion Worker dọn file Export trên server, rồi xóa vật lý `projects` (cascade toàn bộ cây hội thoại, KB, chunks/vectors, Outbox, SoT, Rules/Skills, `tombstones`, `export_jobs`, `ai_jobs`, `ai_usage_records`, `ai_execution_audits`). | Không giữ tombstone cấp Project; không hỗ trợ khôi phục.                                                                                                                                               | Dữ liệu cấp User: `users`, `personal_skills`, `ai_credentials`, `user_usage_counters` (`ADM-07`), `intelligence_templates`, và mọi Project khác.                           |

---

## 6. Chiến lược Index, Truy vấn Trọng yếu & Checklist Kiểm thử Schema

### 6.1. Truy vấn chuẩn bị sẵn cho Core Repository

- **Claim Chat Request (Mốc 1):** Dùng `FOR UPDATE SKIP LOCKED` trên chỉ mục partial `ai_requests_pending (created_at, id) WHERE status = 'ACCEPTED'`.
- **Hybrid Retrieval Vector Search (`pgvector >= 0.8`):** Bắt buộc chạy trong transaction `READ ONLY` với `SET LOCAL hnsw.iterative_scan = relaxed_order;`, lọc cứng `c.project_id = :pid AND c.index_generation_id = :gen_id AND c.is_active AND i.is_active`, sau đó `ORDER BY distance, id` trước RRF (`k = 60`).
- **Full-Text Search & Exact Lookup:** Truy vấn `search_document @@ websearch_to_tsquery('public.cf_vi', :q)` (hoặc `phraseto_tsquery` cho cụm từ) trên `knowledge_chunks_search_gin`, chạy song song với `technical_terms && :extracted_terms` trên `knowledge_chunks_terms_gin`.

### 6.2. Checklist kiểm thử Migration (chạy bằng Testcontainers PostgreSQL 16 + `pgvector/pgvector:pg16`)

1. **Chạy sạch `V001` → `V005` trên DB trắng** và kiểm tra `pg_proc.provolatile = 's'` của `unaccent` nhưng trigger `trg_fill_chunk_search_document` hoạt động không lỗi.
2. **Kiểm tra cách ly Project (`CF-DEC-008`):** Thử `INSERT` một `turn_quote_references` hoặc `continuity_turn_entries` có `project_id` lệch với `turns.project_id` → PostgreSQL phải ném lỗi vi phạm Composite Foreign Key.
3. **Kiểm tra Unique Partial Index:**
   - Tạo 2 `ai_credentials` `ACTIVE` cho cùng 1 `user_id` → thất bại.
   - Tạo 2 `ai_requests` `ACCEPTED`/`IN_PROGRESS` trên cùng 1 `main_stage_id` → thất bại; tạo trên 2 `sub_branch_id` khác nhau → thành công.
   - Xóa `continuity_epochs` đã `INVALIDATED` khi `ai_requests` đã `COMPLETED` → cột `ai_requests.epoch_id` tự động chuyển `NULL` mà không lỗi khóa ngoại (`ON DELETE SET NULL (epoch_id)`).
4. **Kiểm tra bảo toàn `ai_usage_records` và `user_usage_counters`:**
   - Xóa `conversations` → `ai_usage_records` vẫn còn nguyên.
   - Xóa `projects` → `ai_usage_records` thuộc Project bị xóa theo, nhưng `user_usage_counters` của User vẫn giữ nguyên số đếm.
