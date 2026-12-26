# Krikbuzz Live

A real-time cricket match centre. A server-side simulator bowls a looping demo match (`demo`). Every delivery is stored with a sequence number and pushed over WebSocket. Fans can predict overs, chat, and ask questions about the match. Gemini is used for commentary, grounded Q&A and chat moderation.

> **Documentation basis.** Everything below was written from the source code in the two submitted folders. Anything not proven by the code or by recorded evidence is labelled **unverified**. Placeholders look like `<THIS>` or `TBD`.

## Contents
1. [Key features](#key-features) · 
2. [Tech stack](#tech-stack) · 
3. [Folder structure](#folder-structure) · 
4. [Prerequisites](#prerequisites) · 
5. [Setup (Windows PowerShell)](#setup-windows-powershell) · 
6. [Environment variables](#environment-variables) · 
7. [Demo accounts](#demo-accounts) · 
8. [API contract](#api-contract) · 
9. [WebSocket](#websocket) · 
10. [Simulator](#simulator) · 
11. [Feature status](#feature-status-against-the-brief) · 
12. [Tests](#tests) · 
13. [AI usage log](#ai-usage-log) · 
14. [Deployment](#deployment) · 
15. [Known limitations and next steps](#known-limitations-and-next-steps)

See [ARCHITECTURE.md](ARCHITECTURE.md) for diagrams, data model, flows and the contract comparison.

## Key features
- **Auth and roles:** signup and login with BCrypt passwords and JWT. New users are always `FAN`. The `ADMIN` account is created from environment variables.
- **Live feed:** every delivery is stored with a per-match increasing `seq`. Overs count legal deliveries only. Each ball carries a score snapshot (runs, wickets, overs, run rate, target).
- **Realtime:** a native WebSocket hub per instance, with replay from the database on connect. Optional Redis Pub/Sub for fan-out between instances.
- **Predictions:** runs bucket (`0-5`, `6-10`, `11+`) per over. An over locks once its first delivery is bowled. One prediction per fan per over. Scored 10 for the exact bucket and 3 for an adjacent one. Leaderboard of total points.
- **Fan chat:** persisted, broadcast live, limited to 5 messages per 10 seconds per user, with AI moderation (HTTP 422 on rejection).
- **AI:** one commentary line per ball (AI-written for a limited share, template text otherwise, see [AI usage log](#ai-usage-log)). "Ask the match" answers from stored data. Innings summary with three highlights.
- **Frontend:** a React single-page app (match centre with pitch visualisation, predictions, leaderboard, chat, Ask AI, login/signup), dark "stadium night" theme, responsive layout.

## Tech stack
| Layer | Actual technology (from `pom.xml` / `package.json`) |
|---|---|
| Backend | Java 25, Spring Boot 4.2.1, Spring Web MVC, Spring Security (stateless JWT), Spring Data JPA / Hibernate, Bean Validation, Spring WebSocket (native), Spring Data Redis |
| Auth libs | JJWT 0.13.0 (HS256), BCrypt (`BCryptPasswordEncoder`) |
| Database | MySQL 8 (`mysql-connector-j`); tests use H2 in MySQL mode |
| Messaging | Redis Pub/Sub (optional, see limits) |
| AI | Google Gemini REST API (`generativelanguage.googleapis.com/v1beta`), default model `gemini-3.5-flash-lite` |
| Backend build | Maven (no Maven wrapper is included) |
| Frontend | React 19, Vite 8, React Router 7, `lucide-react`, `@fontsource-variable/inter`, `@fontsource-variable/space-grotesk`; plain CSS; native `WebSocket` and `fetch` |

## Folder structure
```
krikbuzz-live/                      # backend (Spring Boot)
├── pom.xml
├── .env.example                    # copy to .env (never commit .env)
├── docker-compose.yml              # Redis only
├── database/create-database.sql    # creates DB and an app user
├── postman/krikbuzz-live.postman_collection.json
└── src/
    ├── main/java/com/krikbuzz/live/
    │   ├── config/        DataSeeder (demo match, admin), WebSocketConfig
    │   ├── controller/    AuthController, MatchController
    │   ├── dto/           AuthDtos, MatchDtos, FanDtos
    │   ├── entity/        User, Match, Ball, Prediction, ChatMessage, Commentary, Role, DeliveryType
    │   ├── exception/     ApiException, ApiError, GlobalExceptionHandler
    │   ├── repository/    Spring Data repositories
    │   ├── security/      SecurityConfig, JwtService, JwtAuthFilter, AuthUser
    │   ├── service/       Auth, Match, Prediction, Chat, Moderation, Commentary, Ask, GeminiClient, RateLimiter
    │   ├── simulator/     BallSimulator, DeliveryGenerator
    │   ├── util/          Cricket, MatchStats, Teams
    │   └── websocket/     MatchSocketHandler, ClientConnection, EventPublisher, RedisBus, LiveEvent
    ├── main/resources/application.properties
    └── test/              UnitTest, ApiIntegrationTest, application-test.properties

krikbuzz-frontend/                  # React + Vite
├── .env.example
├── index.html · vite.config.js (dev proxy for /api and /ws)
├── public/                         # favicon.svg, stadium.svg, player.svg
└── src/
    ├── api/ (client, auth, matches) · context/ (Auth, Live, Toast) · lib/ (liveSocket, session, format)
    ├── components/ (layout, brand, match, ui, RequireAuth) · pages/ · styles/
    └── App.jsx · config.js · main.jsx
```

## Prerequisites
- **JDK 25** and **Maven 3.9+** on `PATH` (`java -version`, `mvn -v`).
- **MySQL 8** running locally, plus the `mysql` command-line client.
- **Node.js** and npm. `package.json` declares no `engines`, so a current LTS is assumed (**unverified minimum version**).
- **Redis** is optional. Docker Desktop is only needed for the supplied `docker-compose.yml`.
- A **Gemini API key** is optional. Without it the app still runs, with the fallbacks described under [AI usage log](#ai-usage-log).

## Setup (Windows PowerShell)

**Startup order:** MySQL → (Redis) → backend → frontend.

### 1. Database
`database/create-database.sql` creates the `krikbuzz` database and a `krikbuzz` user with the placeholder password `change-me`. Edit that password first (or skip the user and set `DB_USERNAME=root` in `.env`). Note that the JDBC URL also uses `createDatabaseIfNotExist=true`.
```powershell
cd krikbuzz-live
mysql -u root -p -e "source database/create-database.sql"
```
Tables, keys and indexes are created by Hibernate on first start (`spring.jpa.hibernate.ddl-auto=update`). There are no migration scripts.

### 2. Backend configuration
```powershell
cd krikbuzz-live
Copy-Item .env.example .env
notepad .env        # set DB_PASSWORD, JWT_SECRET (32+ chars), GEMINI_API_KEY, ADMIN_EMAIL, ADMIN_PASSWORD
```
The backend reads `.env` from the **current working directory** (`spring.config.import=optional:file:.env[.properties]`), so run Maven from `krikbuzz-live`. Variables already set in the Windows environment take precedence over `.env`.

### 3. Redis (optional)
```powershell
docker compose up -d
```
Set `REDIS_ENABLED=true` in `.env` to use it. With Redis disabled or unreachable the backend still runs as a single instance (it retries a disabled-or-down Redis every 10 seconds, with warnings in the log).

### 4. Run the backend
```powershell
mvn spring-boot:run
Invoke-RestMethod http://localhost:8080/api/health     # expect: status = ok
```

### 5. Run the frontend
```powershell
cd ..\krikbuzz-frontend
npm install
Copy-Item .env.example .env
npm run dev
```

### Local URLs
| What | URL |
|---|---|
| Frontend | http://localhost:5173 |
| Backend REST | http://localhost:8080/api |
| WebSocket | `ws://localhost:8080/ws?matchId=demo&since=0` |

### Direct mode vs dev-proxy mode (frontend)
- **Direct mode** (the supplied `.env.example`): the browser calls `http://localhost:8080` and `ws://localhost:8080`. The backend must allow the frontend origin in `CORS_ORIGINS` (the default already includes `http://localhost:5173`).
- **Dev-proxy mode:** `vite.config.js` proxies `/api` and `/ws` to `localhost:8080` for `npm run dev`. To use it, set `VITE_API_BASE_URL=/` and `VITE_WS_BASE_URL=ws://localhost:5173`. This proxy exists only in the dev server (**unverified** for `vite preview` or production hosting).

## Environment variables

### Backend (`krikbuzz-live/.env`, read in `application.properties`)
| Variable | Required? | Default in code | Purpose | Safe example |
|---|---|---|---|---|
| `JWT_SECRET` | **Required** (no default, app will not start) | none | HMAC key for JWTs; must be at least 32 bytes | `<random-32+-char-string>` |
| `DB_USERNAME` | Optional | `root` | MySQL user | `krikbuzz` |
| `DB_PASSWORD` | Optional in code, needed in practice | empty | MySQL password | `<db-password>` |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | Optional | `localhost` / `3306` / `krikbuzz` | MySQL location | `localhost` |
| `SERVER_PORT` | Optional | `8080` | HTTP port | `8080` |
| `CORS_ORIGINS` | Optional | `http://localhost:5173,http://localhost:3000` | Comma-separated allowed origins, used for REST CORS **and** the WebSocket origin check | `http://localhost:5173` |
| `JWT_EXPIRY_HOURS` | Optional | `12` | Token lifetime | `12` |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | Optional | empty | Admin is created at startup only if both are set and the email is not already registered | `<admin-email>` / `<admin-password>` |
| `SIMULATOR_ENABLED` | Optional | `true` | Runs the automatic simulator. Enable on exactly one instance | `true` |
| `SIMULATOR_INTERVAL_MS` | Optional | `3000` | Milliseconds between simulated balls | `3000` |
| `MATCH_OVERS` | Optional | `20` | Overs per innings (also validated in predictions) | `20` |
| `GEMINI_API_KEY` | Optional | empty | Enables Gemini. Empty means AI calls are skipped | `<gemini-api-key>` |
| `GEMINI_MODEL` | Optional | `gemini-3.5-flash-lite` | Gemini model id (availability for your key is **unverified**) | `gemini-3.5-flash-lite` |
| `COMMENTARY_AI_PER_MINUTE` | Optional | `2` | Maximum Gemini-written commentary lines per minute; other balls get template text | `2` |
| `MODERATION_FAIL_OPEN` | Optional | `false` | If `true`, chat is allowed when Gemini is unavailable (the word blocklist still applies) | `false` |
| `REDIS_ENABLED` | Optional | `true` | Enables Redis Pub/Sub and the Redis-backed rate limiter | `false` |
| `REDIS_HOST` / `REDIS_PORT` | Optional | `localhost` / `6379` | Redis location | `localhost` |

Not configurable by environment: the Gemini read timeout is fixed at 15000 ms in `application.properties` (there is no `GEMINI_TIMEOUT_MS`).

### Frontend (`krikbuzz-frontend/.env`, read at build time by Vite)
| Variable | Required? | Default in code | Purpose | Safe example |
|---|---|---|---|---|
| `VITE_API_BASE_URL` | Optional | `http://localhost:8080` | REST base URL. `/` means same origin (use with the dev proxy) | `http://localhost:8080` |
| `VITE_WS_BASE_URL` | Optional | API URL with `http` → `ws` | WebSocket base URL | `ws://localhost:8080` |
| `VITE_MATCH_ID` | Optional | `demo` | Match shown by the UI | `demo` |
| `VITE_MATCH_OVERS` | Optional | `20` | Overs grid on the Predict page. **Must equal backend `MATCH_OVERS`** (the API does not expose it) | `20` |

Vite inlines `VITE_*` values into the built JavaScript, so never put secrets in them.

## Demo accounts
- **Admin:** created by the backend at startup from `ADMIN_EMAIL` and `ADMIN_PASSWORD`. The account is named "Admin" and has role `ADMIN`. If the email already exists, the existing user is left unchanged (the password is not reset). Log in at `/login` with `<ADMIN_EMAIL>` / `<ADMIN_PASSWORD>`.
- **Fan:** open `/signup` in the UI (or `POST /api/auth/signup`), or use `<DEMO_FAN_EMAIL>` / `<DEMO_FAN_PASSWORD>` if you create one for reviewers. Signup always gives role `FAN`, and any `role` field in the request is ignored.
- **Reviewer credentials:** `[to be shared privately, not committed]`.

## API contract
Base URL `http://localhost:8080`. Errors use `{"status": <int>, "message": "<text>"}`. Only the match id `demo` is seeded.

| Method and path | Auth | Request example | Success response |
|---|---|---|---|
| `GET /api/health` | none | n/a | `200 {"status":"ok"}` |
| `POST /api/auth/signup` | none | `{"name":"Asha","email":"asha@example.com","password":"Password123"}` (name ≤ 60, password 8–72) | `201 {"token":"…","user":{"id":1,"name":"Asha","email":"asha@example.com","role":"FAN"}}`. `409` if the email exists, `400` on validation |
| `POST /api/auth/login` | none | `{"email":"asha@example.com","password":"Password123"}` | `200` same shape as signup. `401` "Invalid email or password" |
| `GET /api/matches` | none | n/a | `200 {"matches":[MatchDto]}` |
| `GET /api/matches/{id}` | none | n/a | `200 MatchDto`. **Not in the brief.** `404` if unknown |
| `GET /api/matches/{id}/balls?since=N` | none | `since` defaults to `0` | `200 {"balls":[BallDto]}`, ascending `seq`, every ball with `seq > since` (no page limit) |
| `POST /api/matches/{id}/predictions` | Bearer, **FAN only** | `{"innings":1,"over":5,"bucket":"6-10"}` | `201 {"id":1,"matchId":"demo","innings":1,"over":5,"bucket":"6-10"}`. `400` invalid, `401`, `403` (admin), `404`, `409` (over already started, or already predicted) |
| `GET /api/matches/{id}/leaderboard` | none | n/a | `200 {"leaderboard":[{"rank":1,"userId":3,"name":"Asha","points":23}]}` |
| `GET /api/matches/{id}/chat` | none | n/a | `200 [ChatDto]`, last 50, oldest first. **Not in the brief** |
| `POST /api/matches/{id}/chat` | Bearer (any role) | `{"text":"What a six!"}` (≤ 300 chars) | `201 {"type":"chat","id":7,"matchId":"demo","username":"Asha","text":"What a six!","timestamp":"…"}`. `422` blocked, `429` rate limit, `503` moderation unavailable |
| `POST /api/matches/{id}/ask` | Bearer (any role) | `{"question":"What is the run rate?"}` (≤ 300 chars) | `200 {"answer":"…"}`. `429` after 10 requests per minute per user |
| `GET /api/matches/{id}/summaries` | none | n/a | `200 ["…"]`, up to 10 innings summaries, newest first. **Not in the brief** |
| `POST /api/matches/{id}/simulate` | Bearer, **ADMIN only** | no body | `200 BallDto` of the ball just bowled. `403` for fans |

Shared shapes:
```
MatchDto: { id, name, teamA, teamB, status, game, innings, currentOver, currentOverStarted, lastSeq,
            score: { runs, wickets, overs, runRate, target|null } }
BallDto:  { type:"ball", matchId, seq, game, innings, over, ball, deliveryType, legal, runs, runsBatter,
            extras, wicket, batter, bowler, score:{runs,wickets,overs,runRate,target|null},
            commentary|null, timestamp }
```
`deliveryType` is `NORMAL`, `WIDE`, `NO_BALL` or `LEG_BYE`. `overs` is a string such as `"4.3"`. `runs` is the total for the delivery (bat plus extras).

Authentication: send `Authorization: Bearer <token>`. A missing or invalid token on a protected route gives `401`. A valid token without the required role gives `403`. Reads (`GET`) and `/ws` are public.

PowerShell example:
```powershell
$login = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/login `
  -ContentType 'application/json' -Body '{"email":"<ADMIN_EMAIL>","password":"<ADMIN_PASSWORD>"}'
$h = @{ Authorization = "Bearer $($login.token)" }
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/matches/demo/simulate -Headers $h
```
A Postman collection with 18 requests is in `krikbuzz-live/postman/` (variables `base`, `fan`, `admin`; the login requests store the tokens). Its "Ask top scorer" request is affected by the Ask limitation listed under [Known limitations](#known-limitations-and-next-steps).

## WebSocket
`ws://localhost:8080/ws?matchId=demo&since=<seq>` (no authentication; `since` defaults to `0`).

- **Messages are JSON text frames** with a `type`: `ball` (BallDto, has an increasing integer `seq`), `commentary` (`{type, matchId, ballSeq, text, source}`, `source` is `AI` or `TEMPLATE`), `chat` (ChatDto) and `summary` (`{type, matchId, text, highlights[]}`). Only `ball` events carry `seq`.
- **Sequence numbers** are per match, assigned under a database row lock (`matches.last_seq`) and protected by a unique constraint on `(match_id, seq)`. They never reset when the demo loops.
- **Connect and replay:** the server clamps `since` to `[0, lastSeq]`, registers the client first, then replays all balls with `seq > since` from MySQL in ascending order (pages of 500), and only then delivers live events from the client's queue. A bad `matchId` or a non-numeric `since` closes the socket (`BAD_DATA`).
- **Ordering and duplicates (server side):** each client has a queue (2000 events) and its own virtual thread. A live ball with `seq <= lastSent` is dropped. A ball with `seq > lastSent + 1` triggers a re-read from the database. If the queue overflows, the server closes the session (`SESSION_NOT_RELIABLE`) and the client is expected to reconnect.
- **What is not replayed:** `commentary`, `chat` and `summary` events. A replayed ball carries its `commentary` text if it already exists. Chat history is available via `GET …/chat`.
- **Frontend behaviour:** the app loads the last 60 balls over REST, then connects with `since=<last seq>`. It reconnects with backoff (1 s doubling to 10 s) using the last received `seq`, and ignores duplicate or older balls.
- **Test it:** Postman → New → WebSocket, or `npx wscat -c "ws://localhost:8080/ws?matchId=demo&since=0"`. Note a `seq`, disconnect, reconnect with `since=<that seq>`, and the next ball should be `seq + 1`.

## Simulator
- The match with id `demo` ("Bengaluru Blazers vs Mumbai Mariners") is created at startup by `DataSeeder` if it does not exist.
- `BallSimulator` runs on a Spring scheduler with `fixedRate = SIMULATOR_INTERVAL_MS` (default **3000 ms**) and a 3-second initial delay. One delivery per tick, stored, scored, and published.
- **Looping:** an innings ends after 10 wickets, `MATCH_OVERS` legal overs (default 20), or when the chasing side reaches the target. After innings 2 the game counter increases and a new game starts at innings 1, forever. `seq` keeps increasing.
- Deliveries come from `DeliveryGenerator` using fixed probabilities (roughly 3% wide, 1% no-ball, 2% leg bye, 5% wicket, the rest runs 0, 1, 2, 3, 4 or 6). Players come from fixed fictional squads in `Teams.java`.
- `POST /api/matches/demo/simulate` (admin) bowls one additional ball using the same code path.
- Run the simulator on **one** instance only (`SIMULATOR_ENABLED=false` elsewhere).

## Feature status against the brief
"Implemented" means the code exists. "Verified" lists only evidence that is recorded. "Unverified" lists what has no evidence.

Evidence used:
- **Manual (reported by the project owner):** admin and fan login; admin-only next-ball action; live scoreboard and commentary; fan prediction submission; admin prediction restriction; leaderboard display; cross-account chat; an Ask AI score answer matching the scoreboard.
- **Automated (found in the ZIP):** Maven Surefire reports from 23 Dec 2026 showing 7 tests, 0 failures. Four source files have later modification times (`MatchService`, `AskService`, `GeminiClient`, `application.properties`), so **these results need re-running** (see [Tests](#tests)).

| Requirement | Implemented | Verified | Unverified |
|---|---|---|---|
| **M1** Auth and roles | Signup/login, BCrypt, JWT, server-side role rules, role `FAN` by default, admin from env | Manual: fan and admin login, admin-only action. Automated (23 Dec): 401 without or with a bad token, 403 for a fan on simulate, signup ignores a `role` field | Token expiry, brute-force protection (none implemented) |
| **M2** Live feed | Sequenced balls, legal-ball overs, run rate, per-ball score snapshot | Manual: live scoreboard. Automated (23 Dec): contiguous `seq` from 1, running score equals snapshot in innings 1; unit test for overs and run-rate maths | Innings change, all-out, chase-finish and wide/no-ball cases end to end |
| **M3** Realtime | WebSocket hub, replay from DB, ordered and de-duplicated per client | Manual: live updates. Automated (23 Dec): connecting with `since=5` receives `6…N` in order | Delivery within 1 s, **50-client test (no results exist)**, replay after a real network drop, Redis fan-out between two instances |
| **M4** Predictions | Buckets, lock at over start, one per fan per over, scoring 10/3, leaderboard | Manual: fan submission, admin restriction, leaderboard display. Automated (23 Dec): 201, duplicate 409, locked-over 409, leaderboard points in {0, 3, 10}; unit test for 10/3/0 points | Exact leaderboard totals against a known over, scoring when an innings ends mid-over |
| **M5** Fan chat | Persisted, live broadcast, rate limit, moderation | Manual: cross-account chat. Automated (23 Dec): blocklisted word gives 422, sixth message in a window gives 429 (tests ran without a Gemini key with fail-open) | Gemini-based moderation rejection, rate limit through Redis |
| **M6** AI | Commentary, grounded Ask, moderation, innings summary, all with fallbacks | Manual: live commentary, Ask score answer matches scoreboard. Automated (23 Dec): unrelated question returns "not available" | Share of AI-written commentary in practice, grounding of every Ask path, summary event (G2), top-scorer question (see limitations) |
| **M7** Product quality | Responsive layout, loading/empty/error states, ARIA labels and live regions, skip link, focus styles, reduced-motion CSS | Manual: general use only | Mobile-device testing, keyboard and screen-reader audit (no tool results exist), cross-browser |
| **G1** Redis scale-out | `RedisBus` Pub/Sub, Redis-backed rate limit | none | Everything (no two-instance run recorded) |
| **G2** Innings summary | Generated at innings end (AI with fallback), stored, `summary` event, `GET /summaries` | none | Everything |
| **Bonus** | Not implemented (no push notifications, PWA/offline, or voice) | n/a | n/a |

## Tests
Backend (needs no MySQL, Redis or Gemini key; uses H2 and `application-test.properties`):
```powershell
cd krikbuzz-live
mvn test
```

Latest result: 7 tests passed, 0 failures, 0 errors, 0 skipped. `BUILD SUCCESS`.

**Existing coverage (source):**
- `UnitTest` (4): overs and run-rate maths; prediction points (10/3/0); JWT round trip, subject/role claims and a tampered token; rate limiter (sixth call in a window rejected).
- `ApiIntegrationTest` (3, real HTTP and WebSocket against a random port, simulator disabled): `authAndRoles`; `sequenceScorePredictionsAndReplay`; `chatModerationRateLimitAndAsk`.

**Latest test run (26 Dec 2026):** `mvn test` — 7 tests run, 0 failures, 0 errors, 0 skipped.

**Not covered by any automated test:** Gemini calls (key empty in tests), Redis, an actual dropped-and-restored WebSocket, multi-client load or latency (**no 50-client test was written or run, and no results exist**), the 10-per-minute Ask limit, innings rollover, and the whole frontend (`package.json` has no test script). Frontend check available: `npm run build`.

## AI usage log

### Runtime AI (what the running system calls)
- **Provider:** Google Gemini over REST. Endpoint `https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent`, key sent in the `x-goog-api-key` header, model from `GEMINI_MODEL` (default `gemini-3.5-flash-lite`). Connect timeout 3 s, read timeout 15 s, no retries. If `GEMINI_API_KEY` is empty, AI calls are skipped.
- **Commentary (`CommentaryService`):** runs in the background and never blocks the ball broadcast. The prompt contains only data from the ball (over, ball, bowler, batter, result). Gemini is called only while under `COMMENTARY_AI_PER_MINUTE` (default 2 per minute, at most 4 calls in flight). The reply is kept only if it is a single line of at most 300 characters and every number in it appears in the supplied facts. Otherwise, and for all other balls, a template line such as "5.3 Name to Name: 4 run(s)" is stored. Each stored line is tagged `AI` or `TEMPLATE`. **With the defaults, only a small fraction of balls get AI-written text.**
- **Ask the match (`AskService`):** the server builds numbered fact sentences from MySQL (score, run rate, target, current batter, per-innings score and boundaries, each batter's and bowler's figures, top scorer, best bowler). Gemini is asked only to return the numbers of the facts that answer the question (at most 3). The server returns those sentences verbatim, so Gemini never writes text or numbers. If Gemini fails, a keyword match over the same facts is used. If nothing matches, the answer is "Sorry, that information is not available in the match data." Questions containing the text "score" bypass Gemini and return the team-score fact (see limitations). Ask is limited to 10 requests per minute per user.
- **Moderation (`ModerationService`):** a regex blocklist first, then Gemini, instructed to reply `ALLOW` or `BLOCK`. A Gemini safety block counts as `BLOCK`. If Gemini is unavailable or returns something else, the message is rejected with 503, unless `MODERATION_FAIL_OPEN=true`.
- **Innings summary:** at innings end, three highlights (top scorer, best bowler, boundary counts) are computed from stored balls. Gemini may rephrase the summary under the same number check, otherwise a template line is used.
- **Secrets:** the key is read from the environment only and is not logged by the code (error logs record HTTP status or exception class and message).

### Development assistance
- **Tool:** Claude (Anthropic), used in chat to generate the initial backend and frontend source code and this documentation. `[other tools used, if any]`
- **Prompts, dates, and share of AI-written code:** `[to be completed by the author]`
- **Hand-edited or externally edited parts:** `[to be completed. Files that differ from the first generated version include AskService, GeminiClient, application.properties and the frontend stadium styling layer; confirm authorship]`
- **Review and testing of AI-written code:** manual flows listed under [Feature status](#feature-status-against-the-brief); automated tests under [Tests](#tests).

## Deployment
- **Live URL: TBD**
- **The submitted link must remain available through 31 January.** Choose hosting that does not sleep or expire before then, because the demo match is meant to be always live.
- Hosting provider, database host and Redis host: `[TBD]`

Checklist for whoever deploys (derived from the code, **not yet performed**):
1. Provision MySQL 8. Set `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` on the backend. Tables are created on first start.
2. Set a strong `JWT_SECRET` (32+ chars), `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `GEMINI_API_KEY` as host secrets (not in the repository).
3. Set `CORS_ORIGINS` to the exact deployed frontend origin (scheme, host, port, no trailing slash). The WebSocket origin check uses the same list.
4. Run **one** backend instance with `SIMULATOR_ENABLED=true`. Redis is optional; a second instance is **unverified**.
5. Build the frontend with `VITE_API_BASE_URL` and `VITE_WS_BASE_URL` pointing at the deployed backend (use `https://` and `wss://` when served over HTTPS), then host the `dist/` folder: `npm run build`. The Vite dev proxy is not used in production.
6. Check `/api/health`, log in as admin and fan, and confirm the scoreboard updates.
7. Do not upload `.env`, `target/` or `node_modules/`.

## Known limitations and next steps
- **Ask "top scorer":** any question containing the text "score" (including "Who is the top scorer?" and "highest scorer") returns the team-score sentence instead of the top scorer.
- **Commentary:** AI text is rate-limited (default 2 per minute); most lines are templates, so "AI commentary on every ball" is not met in the default configuration.
- **Simulator interval:** the default is exactly 3000 ms. A tick that runs late would break "at least one ball every 3 seconds"; a smaller `SIMULATOR_INTERVAL_MS` gives headroom.
- **Chat limits:** the rate limit counts every attempt, including rejected ones. Moderation fails closed (503) when Gemini is unavailable. Without Redis, rate limits are per instance.
- **Unbounded history:** the demo loops forever and `GET …/balls?since=0` and WebSocket `since=0` replay everything ever stored. There is no retention or pagination.
- **WebSocket and chat reads are public.** There is no token check on `/ws`.
- **Tokens:** the JWT is kept in `localStorage` in the frontend; the role is read from the token without re-checking the database.
- **Predictions:** any not-yet-started over (including innings 2) can be predicted, not only the next one. There is no endpoint listing a user's own predictions, so the UI lists only predictions made in the current browser.
- **Schema management:** `ddl-auto=update`, no migrations.
- **Redis:** Pub/Sub is not durable; chat, commentary and summary events can be missed by other instances. Multi-instance behaviour is unverified.
- **No load test, accessibility audit or frontend tests exist.**
- **Next steps:** re-run and record the test suite; add a reconnect test and a 50-client latency test; fix the Ask intent matching; decide the commentary quota; add retention and pagination; deploy and record the live URL.