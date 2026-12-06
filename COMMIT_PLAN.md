# COMMIT_PLAN — Mốc 2 fixes
Trạng thái: [ ] = chưa, [x] = xong, [~] = đang làm dở

## P0 — Critical
- [x] C01 — GenerateAiClient: ép HTTP_1_1
- [x] C02 — Live smoke test: GenerateAiClient ↔ ai-service MOCK (condense)
- [x] C03 — Live smoke test: chapters/detect-topics
- [x] C04 — Live smoke test: summaries/generate

## P1 — @Main reference completeness
- [x] C05 — findStageRef: thêm user_content_blocks + Quote snapshot
- [x] C06 — findChapterRef: thêm user_content_blocks + Quote snapshot
- [ ] C07 — findMainTurnRef: thêm user_content_blocks + Quote snapshot
- [ ] C08 — Test: @Main reference completeness

## P1 — BRANCH_CONTEXT_LIMIT window
- [ ] C09 — continuityBytes: chỉ tính active window (8 turn gần nhất)
- [ ] C10 — Test: BRANCH_CONTEXT_LIMIT không báo oan khi step cũ trôi ra ngoài

## P1 — Rollover guard
- [ ] C11 — Decouple requireRouteIdle khỏi cờ lockSourceOnRollover
- [ ] C12 — Test: Rollover với chat active khi lockSourceOnRollover=false

## P2 — Minor
- [ ] C13 — ChapterLayoutRepository: thêm project_id vào preceding/areAdjacent
- [ ] C14 — GenerationJobRepository: nhãn User:/Assistant:
- [ ] C15 — BranchTurnRepository: nhãn User:/Assistant:
- [x] C16 — Cập nhật AI-MODULE-STATUS.md

## P2 — TEST_GAP
- [ ] C17 — IT: condense/{jobId}/confirm → embedding_outbox → Hybrid Retrieval
- [ ] C18 — Test: Rollover/Archive với scope DELETING
- [ ] C19 — Test: cursor pagination GET .../sub-branches/{branchId}/turns
- [ ] C20 — Test: cross-project isolation cho endpoint trên
- [ ] C21 — Test: topic-detection branch trong mock_adapter.py
- [ ] C22 — Changelog + đóng gói

