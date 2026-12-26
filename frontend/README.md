# Krikbuzz Live: frontend

React 19, Vite, React Router, native WebSocket, Lucide icons. No UI framework; the design system is plain CSS (`src/styles/tokens.css`).

## Run on Windows PowerShell
Needs Node.js 20 or newer (`node -v`).

    cd krikbuzz-frontend
    npm install
    Copy-Item .env.example .env
    npm run dev

Open http://localhost:5173. Start the Spring Boot backend first (`mvn spring-boot:run`). Its default CORS origins already allow http://localhost:5173.
Production build: `npm run build`, then `npm run preview`.

## Configuration (`.env`)
| Variable | Default | Meaning |
|---|---|---|
| VITE_API_BASE_URL | http://localhost:8080 | REST base URL |
| VITE_WS_BASE_URL | API URL with ws:// | WebSocket base, for example ws://localhost:8080 |
| VITE_MATCH_ID | demo | match to show |
| VITE_MATCH_OVERS | 20 | must equal backend MATCH_OVERS (the API does not expose it) |

For a deployed site, add its origin to the backend `CORS_ORIGINS` and use `wss://` behind HTTPS. No secrets belong in this project.

## Backend contract used (checked against the source)
* `GET /api/matches/{id}` (teams, innings, `currentOver`, `currentOverStarted`, `lastSeq`), `GET .../balls?since=`, `GET .../summaries`
* `POST /api/auth/signup|login` returns `{token, user{id,name,email,role}}`
* `POST .../predictions {innings, over, bucket}` (FAN only), `GET .../leaderboard` returns `{leaderboard:[{rank,userId,name,points}]}`
* `GET|POST .../chat`, `POST .../ask`, `POST .../simulate` (ADMIN, shown only to admins)
* WebSocket `/ws?matchId=&since=`; events `ball`, `commentary` (`ballSeq`, `text`, `source`), `chat`, `summary`

## How it works
* `context/LiveContext.jsx` loads the match and the last 60 balls, then opens one socket for the whole app. It reconnects with backoff and always asks for `since=<last seq>`. Balls are de-duplicated by `seq`, batched for 60 ms and kept in order. Commentary is a separate event and never delays a score update.
* The scoreboard shows the `score` object of the latest ball exactly as sent. The only derived value is "runs needed" (`target - runs`).
* The pitch animation plays only for balls that arrive live (not replayed bursts), driven by `deliveryType`, `runsBatter`, `runs` and `wicket`. Shot direction is cosmetic, derived from `seq`.
* The JWT is kept in `localStorage` (`kb.session`), sent as a Bearer header, and cleared on 401 or expiry. Admin controls render only for `role === 'ADMIN'`; the server enforces it regardless.

## Structure
    src/api        fetch client and endpoint functions
    src/context    Auth, Live (socket and match state), Toast
    src/lib        socket, session, formatting
    src/components ui primitives, layout, brand, match widgets
    src/pages      MatchCentre, Predictions, Leaderboard, Chat, Ask, AuthPage
    src/styles     tokens, base, ui, layout, match, pages

## Testing each feature (backend running)
1. Match centre: score and overs change every ball; the pitch plays FOUR, SIX, WICKET and run animations; commentary follows a moment later (AI badge when `source` is AI).
2. Reconnect: stop the backend for 20 seconds, then restart it. The badge shows Reconnecting, then Live, and the feed fills in without repeats.
3. Auth: sign up, log out, log in. A wrong password shows the server message. `/predictions` and `/ask` redirect to login when logged out.
4. Predictions: pick an open over, choose a bucket, lock it in. Repeating it, or picking an over that has started, shows the server's 409 message.
5. Leaderboard: refreshes after each scored over and every 30 seconds.
6. Chat: messages appear for everyone. An insult shows the moderation message (422); six quick messages show the rate-limit message (429).
7. Ask: use a suggestion, then ask something unrelated; the server says the data is unavailable.
8. Admin: log in as `ADMIN_EMAIL`; "Bowl next ball" appears on the match centre.

## Limitations
* The backend has no "my predictions" endpoint, so that list only holds predictions made in this browser, and per-prediction points are not shown. Totals are on the leaderboard.
* Squads are not exposed by the API, so player names appear only as they arrive in ball events. Batter and bowler are those of the last delivery; the non-striker is not available.
* Chat sending, Ask and Predictions need a login. Reading chat and the leaderboard is public, as in the backend.
* The batting team is derived as the backend does: innings 1 is `teamA`, innings 2 is `teamB`.
