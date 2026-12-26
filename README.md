# Krikbuzz Live (v2 — Full Contract Implementation)

Real-time cricket match centre with AI commentary, grounded match Q&A, innings summary with 3 highlights, over predictions, live leaderboard, moderated fan chat, PWA offline scorecard support, and WebSocket replay.

## What's Included in v2
- **Fixed `Map.of` compilation bug** in `MatchController.java` (uses `LinkedHashMap`).
- **Real async Gemini API hook** (`AiService`) with deterministic fallback so commentary never blocks the live feed or invents numbers.
- **Innings summary & 3 highlights (G2)** via `GET /api/matches/:id/summary`.
- **Chat moderation HTTP 422** on abusive text + **429** rate limit (5 messages / 10 seconds).
- **Predictions & Leaderboard**: over locking, no duplicate predictions, 10/3 scoring, live leaderboard.
- **WebSocket replay hub (`/ws?matchId=<id>&since=<seq>`)** + `localStorage` `lastSeq` persistence on reconnect.
- **Sign-in, Sign-out, Error banners, ARIA labels, PWA manifest & service worker** in React frontend.
- **Integration tests** in `backend/src/test/java/com/krikbuzz/backend/ContractTests.java`.
- **Free-tier deployment config** (`Dockerfile`, `render.yaml`, `README.md`, `ARCHITECTURE.md`).

## Free Hosting Guide
1. Push this folder to a **new public GitHub repository**.
2. Deploy on **Render** using `render.yaml` (Blueprint) or create:
   - Free PostgreSQL database
   - Web Service (Docker) pointing to `backend/Dockerfile`
   - Static Site pointing to `frontend` (`npm install && npm run build`, publish `dist`)
3. Set `VITE_API_BASE` to `https://<your-backend>.onrender.com` and `VITE_WS_BASE` to `wss://<your-backend>.onrender.com`.
4. Note on free tiers: Free web services may spin down after idle periods unless pinged by an external uptime monitor (e.g., UptimeRobot every 5–10 minutes).
