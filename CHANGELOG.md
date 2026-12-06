# Changelog

## 2026-12-06 — Mốc 2 test coverage

- Added a Spring Boot integration test for condense confirmation through `embedding_outbox` and the public Hybrid Retrieval port.
- Added integration coverage for rollover/archive requests against `DELETING` scopes, cursor pagination boundaries, and cross-project branch isolation.
- Added a mock-adapter unit test for topic detection, including the returned chapter partition.

### Verification and packaging

- Core backend: the C17–C20 Spring Boot integration tests use JDK 21 and Docker-backed PostgreSQL Testcontainers. C17 additionally uses the `contextflow-ai-service:live-smoke` image with `AI_SERVICE_MOCK=true`.
- AI service: `uv run pytest` from `ai-service/`.
- Backend package: `./mvnw -q -DskipTests package` from `core-backend/`. Generated artifacts under `core-backend/target/` are not committed.
