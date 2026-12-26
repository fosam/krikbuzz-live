# Architecture — Krikbuzz Live v2

## Components
- **Backend (Java 21, Spring Boot 3.4, Spring Security JWT, WebSocket, JPA, Flyway)**
- **Database (PostgreSQL 16)** — `users`, `matches`, `ball_events`, `predictions`, `chat_messages`
- **Simulator (`BallSimulatorService`)** — emits 1 ball every 3s on `demo`, loops across innings, scores completed overs, exposes `GET /api/matches/:id/summary`
- **WebSocket Hub (`MatchWebSocketHandler`)** — replays `seq > since` in ascending order before live fan-out
- **Grounded AI (`AiService`)** — async commentary with optional Gemini API + strict fallback; SQL-backed `/ask` with refusal on unanswerable questions; HTTP 422 moderation
- **Frontend (React 18 + Vite + PWA Service Worker)** — mobile-first UI, `localStorage` `lastSeq` reconnect, Sign out, Error banners, ARIA attributes

## Walkthrough Answers
1. **Reconnect replay:** DB cursor query `seq > since` on connect before registering live delivery, plus client-side `seq` deduplication and `localStorage` persistence.
2. **Preventing AI hallucinations:** Commentary uses only ball fields; `/ask` computes aggregates from `ball_events` and refuses outside/untracked stats.
3. **100,000 fans bottleneck:** In-memory WebSocket session map and DB write contention break first; add Redis Pub/Sub fan-out, read replicas/Redis scoreboard cache, and sharded connections.
