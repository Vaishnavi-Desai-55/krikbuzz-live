# Krikbuzz Live: Architecture

Based on the submitted source (backend `krikbuzz-live`, frontend `krikbuzz-frontend`). Where behaviour is not proven by the code or by recorded results, it is labelled **unverified**. Setup and API details are in [README.md](README.md).

## 1. System overview
```mermaid
flowchart LR
  subgraph Client["Browser: React SPA"]
    UI["Pages: Match, Predict, Leaderboard, Chat, Ask"]
    LC["LiveContext: one WebSocket and match state"]
  end

  subgraph Backend["Spring Boot instance"]
    SEC["Security chain: CORS and JwtAuthFilter"]
    API["REST controllers"]
    SVC["Services: Match, Prediction, Chat, Ask, Commentary, Moderation"]
    SIM["BallSimulator: scheduled tick"]
    PUB["EventPublisher"]
    HUB["WebSocket hub: MatchSocketHandler and ClientConnection per fan"]
    RB["RedisBus (optional)"]
  end

  DB[("MySQL 8")]
  REDIS[("Redis Pub/Sub and rate limit (optional)")]
  LLM["Google Gemini API"]
  OTHER["Other backend instances (unverified)"]

  UI -->|"REST + Bearer JWT"| SEC --> API --> SVC
  LC <-->|"WebSocket /ws?matchId&since"| HUB
  SIM --> SVC
  SVC <-->|"JPA"| DB
  SVC --> PUB --> HUB
  PUB --> RB <--> REDIS
  REDIS <--> OTHER
  HUB -->|"replay reads"| SVC
  SVC -->|"commentary, Ask, moderation"| LLM
```

**Process model.** A single Spring Boot process hosts the REST API, the WebSocket endpoint and the simulator. MySQL is the source of truth. Redis is optional and only carries events and rate-limit counters. Gemini is called from background threads (commentary) or inside request handling (Ask, moderation).

## 2. Data model
Entities in `com.krikbuzz.live.entity` (Hibernate creates the schema with `ddl-auto=update`; column names are Spring's default snake_case versions of these fields, **not checked against a live schema**).

```mermaid
erDiagram
  USERS ||--o{ PREDICTIONS : makes
  USERS ||--o{ CHAT_MESSAGES : sends
  MATCHES ||--o{ BALLS : has
  MATCHES ||--o{ PREDICTIONS : "scoped to"
  MATCHES ||--o{ CHAT_MESSAGES : has
  MATCHES ||--o{ COMMENTARY : has
```

| Table (entity) | Key fields | Keys, constraints, indexes |
|---|---|---|
| `users` (User) | `id`, `name` (60), `email` (150), `passwordHash`, `role` (`FAN`/`ADMIN`) | PK `id`; unique `uk_user_email` |
| `matches` (Match) | `id` (string, e.g. `demo`), `name`, `teamA`, `teamB`, `cycle` (game number), `innings`, `overNo`, `ballsInOver`, `legalInOver`, `runs`, `wickets`, `legalBalls`, `target`, `striker`, `nonStriker`, `lastSeq` | PK `id`. One row holds the *current* live state and is the lock target |
| `balls` (Ball) | `id`, `matchId`, `seq`, `cycle`, `innings`, `overNo`, `ballNo`, `deliveryType`, `runsBatter`, `extraRuns`, `wicket`, `batter`, `bowler`, score snapshot (`scoreRuns`, `scoreWickets`, `legalBalls`, `target`), `createdAt` | FK `match_id` → matches; unique `uk_ball_match_seq (match_id, seq)`; index `ix_ball_over (match_id, cycle, innings, over_no)` |
| `predictions` (Prediction) | `id`, `user`, `matchId`, `cycle`, `innings`, `overNo`, `bucket`, `points` (null until scored) | FKs to users and matches; unique `uk_prediction (user_id, match_id, cycle, innings, over_no)`; index `ix_prediction_over` |
| `chat_messages` (ChatMessage) | `id`, `user`, `matchId`, `username` (copied), `text` (300), `createdAt` | FKs to users and matches; index `ix_chat_match (match_id, id)` |
| `commentary` (Commentary) | `id`, `matchId`, `ballSeq`, `kind` (`BALL`/`SUMMARY`), `text` (1000), `source` (`AI`/`TEMPLATE`) | FK `match_id`; unique `uk_commentary (match_id, ball_seq, kind)`. `ballSeq` is a logical reference to `balls.seq`, not a foreign key |

Notes: `cycle` is needed because the demo loops, so "innings 1, over 5" occurs once per game. `ballNo` is the legal-ball number within the over (an illegal delivery stores the legal count plus one).

## 3. Key flows

### 3.1 A simulated ball and scoreboard update
```mermaid
sequenceDiagram
  participant T as BallSimulator tick or admin POST simulate
  participant M as MatchService.bowl (transaction)
  participant DB as MySQL
  participant P as EventPublisher
  participant H as WebSocket hub
  participant C as CommentaryService
  T->>M: bowl("demo")
  M->>DB: SELECT matches row FOR UPDATE
  M->>M: generate delivery, next seq, update counters, strike
  M->>DB: INSERT ball (seq, score snapshot)
  alt over or innings finished
    M->>DB: set points on that over's predictions
  end
  M->>DB: COMMIT (row lock released)
  M-->>T: BallDto
  T->>P: publish ball (after commit)
  P->>H: local broadcast
  P-->>P: RedisBus publish if connected
  T-->>C: onBall (async, never awaited)
  C->>DB: save commentary line
  C->>P: publish commentary event
```
- The match row lock makes sequence assignment and commit order strictly increasing. The unique `(match_id, seq)` constraint is the backstop.
- The scoreboard is **not computed by the client**. Each ball carries the score after that delivery (`runs`, `wickets`, `overs` from legal balls, `runRate`). `GET /api/matches/{id}` returns the live `Match` row, which resets when an innings ends.
- Publishing happens only after the transaction commits, so a replay triggered by a live event always finds the ball in the database.
- Commentary runs on virtual threads; if Gemini is slow or down, the ball has already been broadcast.

### 3.2 Reconnect and replay
```mermaid
sequenceDiagram
  participant B as Browser
  participant H as MatchSocketHandler
  participant Q as ClientConnection (queue and virtual thread)
  participant DB as MySQL
  B->>H: connect /ws?matchId=demo&since=N
  H->>H: clamp since to 0..lastSeq
  H->>Q: register client first, then start
  Q->>DB: balls with seq > N, ascending, pages of 500
  Q-->>B: ball N+1 ... latest (in order)
  loop live events from queue
    alt seq <= last sent
      Q->>Q: drop duplicate
    else seq == last + 1
      Q-->>B: send ball
    else seq > last + 1 (gap)
      Q->>DB: re-read after last sent
      Q-->>B: missing balls in order
    end
  end
```
- Registration before replay means no ball is lost between the replay read and the first live event. De-duplication by `seq` removes any overlap.
- Frontend: stores the last `seq`, reconnects with backoff (1–10 s) using `since=<last seq>`, batches incoming balls for 60 ms, and ignores `seq` it already has.
- Not replayed: `commentary`, `chat` and `summary` events.
- **Unverified:** replay after a genuine network drop, and timing. A passing test connects with `since=5` (the replay path) but does not interrupt a connection.

### 3.3 Prediction locking and scoring
```mermaid
sequenceDiagram
  participant F as Fan
  participant P as PredictionService
  participant DB as MySQL
  participant M as MatchService.bowl
  F->>P: POST predictions {innings, over, bucket}
  P->>DB: lock matches row (same lock as bowling)
  alt over greater than MATCH_OVERS
    P-->>F: 400
  else over started (earlier innings, earlier over, or first ball of current over bowled)
    P-->>F: 409 locked
  else duplicate for user, game, innings, over
    P-->>F: 409 already predicted
  else
    P->>DB: INSERT prediction (unique constraint as backstop)
    P-->>F: 201
  end
  M->>DB: when an over or innings ends, sum runs of that over (extras included)
  M->>DB: points = 10 same bucket, 3 adjacent, 0 otherwise
```
An over is "started" when its first delivery (even a wide) has been stored. Because prediction and bowling take the same row lock, a prediction cannot slip in as an over starts. Any not-yet-started over of the current game, including innings 2, can be predicted. The leaderboard is a grouped sum of `points` per user (unscored predictions count as 0), queried on every request.

### 3.4 Chat and moderation
1. `POST …/chat` requires a valid JWT (any role).
2. Match must exist. Rate limit: 5 attempts per 10 seconds per user (Redis sorted set via a Lua script when `RedisBus` is connected, otherwise an in-memory sliding window). Rejected messages count as attempts. Exceeding it gives `429`.
3. Moderation: regex blocklist (`422`), then Gemini replies `ALLOW`/`BLOCK` (`BLOCK` or a safety block gives `422`). If Gemini fails, `503`, unless `MODERATION_FAIL_OPEN=true`.
4. The message is saved, published as a `chat` event, and returned as `201`. Rejected messages are never stored.

### 3.5 Ask the match
1. JWT required. Rate limit 10 per minute per user. If the current game has no balls, the answer is "not available".
2. If the question contains the text "score", the server returns the team-score fact directly (no Gemini).
3. Otherwise the server builds numbered facts from MySQL, and Gemini returns only fact numbers. The server returns those fact sentences. If Gemini fails, a keyword match over the same facts is used.
4. No match means "Sorry, that information is not available in the match data."

Facts are written by the server, so numbers in an answer come from the database, not from the model.

## 4. Roles and access control
- **Enforcement point:** `SecurityConfig` (stateless, CSRF disabled because no cookies are used, CORS from `CORS_ORIGINS`). `JwtAuthFilter` reads `Authorization: Bearer`, verifies the HS256 signature and expiry with `JwtService`, and builds the `ROLE_<role>` authority from the token's `role` claim. An invalid token simply leaves the request unauthenticated.
- **Rules:**
  - Public: `/api/health`, `/api/auth/**`, `/ws`, `/error`, and all `GET /api/matches/**`.
  - `POST /api/matches/*/simulate`: `ADMIN` only.
  - `POST /api/matches/*/predictions`: `FAN` only (admins get 403).
  - Every other request (chat and Ask POSTs): any authenticated user.
- **Responses:** missing or invalid token gives `401 {"status":401,"message":"Authentication required"}`; wrong role gives `403 {"status":403,"message":"You do not have permission"}`.
- **Role assignment:** signup builds the user with `Role.FAN` and its request record has no role field. The only way to get an `ADMIN` is `DataSeeder` using `ADMIN_EMAIL` and `ADMIN_PASSWORD`.
- **Trade-offs:** the role comes from the token, so a role change takes effect only on the next login. Chat and prediction services re-load the user and answer `401` if the account no longer exists.
- **Frontend:** `RequireAuth` guards `/predictions` and `/ask`, and the admin panel renders only when the logged-in user's role is `ADMIN`. This is convenience only; the server enforces access.

## 5. Design trade-offs and scaling limits
| Decision | Benefit | Cost or limit |
|---|---|---|
| Per-match row lock in `bowl` and predictions | Strict, gap-free `seq`; no prediction/over race | Serialises all bowling and predictions for a match; one hot row |
| Replay from MySQL, client cursor by `seq` | Simple, correct reconnect with no in-memory history | Every reconnect is a DB read; a mass reconnect is a read spike; no cap on replay size |
| One virtual thread and bounded queue per client | A slow fan cannot delay others; ordering preserved | Memory per connection; slow fans are disconnected on overflow |
| Broadcast loops over all local clients for each event | Simple | Cost grows with connections per instance (JSON is built once per event) |
| Gemini only selects facts in Ask | No AI-written numbers | Less flexible answers; intent handling is crude (see the "score" shortcut) |
| Commentary quota with template fallback | Live feed never waits on AI; cost bounded | Few AI lines by default |
| Moderation fails closed | Safer | Chat stops when Gemini is down unless `MODERATION_FAIL_OPEN=true` |
| `ddl-auto=update` | Zero-setup schema | No migrations or rollback |
| One `Match` row for the live game | Cheap reads | Only the current game's state is in `matches`; history lives in `balls` |

**Redis and multiple instances.** Redis support exists in code: `RedisBus` publishes each event to `krikbuzz:match:<id>` and subscribes to `krikbuzz:match:*`, skipping its own messages by instance id. Local fans are served directly, so Redis being down does not stop them. The rate limiter also uses Redis when connected. **Multi-instance behaviour has not been run or tested.** Known constraints: the simulator must run on exactly one instance; Pub/Sub is not durable, so chat, commentary and summary events can be missed on other instances (balls are recovered via replay).

**What breaks first at 100,000 fans (reasoned from the code, not load-tested):**
1. Connections and memory on a single instance. Mitigation: more instances behind a load balancer with Redis fan-out (needs verification).
2. Replay and `GET …/balls?since=0` load. Reconnect storms hit MySQL, and the Hikari pool is 20 connections. Mitigation: cache recent balls (for example in Redis), cap replay size, add retention for the looping demo.
3. The match row lock under heavy prediction traffic, plus the per-request leaderboard aggregate. Mitigation: move prediction locking to a cheaper check, cache the leaderboard.
4. Gemini quota and latency for Ask and moderation. Mitigation: quotas and queueing (partly present).

## 6. Comparison with the brief's contract
| Brief requirement | Status in code | Notes and mismatches |
|---|---|---|
| `GET /api/health` → `{"status":"ok"}` | Matches | |
| `POST /api/auth/signup`, `/login` → `{token,user}`, Bearer auth | Matches | Signup returns HTTP 201 |
| `GET /api/matches` | Implemented | Returns `{"matches":[…]}`; the brief gives no shape, so the wrapper is an assumption |
| `GET /api/matches/:id/balls?since=<seq>` → `{balls}` | Matches | Unbounded result; ascending `seq` |
| WS `/ws?matchId&since`; messages with `"type":"ball"` and increasing integer `seq` | Matches | Extra event types (`commentary`, `chat`, `summary`) share the socket; only balls have `seq` |
| Reconnect gets every missed ball in order before live ones | Implemented | **Unverified** after a real network drop; one automated test covers replay from `since` |
| Fan-out within 1 s to 50 clients | Implemented | **Not measured; no test or result exists** |
| `POST …/predictions {innings, over, bucket}` | Matches | Extra rules: over ≤ `MATCH_OVERS`; locked on first delivery; admins get 403; any unstarted over is accepted, not only "the next over" |
| Scoring 10 exact, 3 next bucket; live leaderboard | Matches | Leaderboard is `{"leaderboard":[…]}`; refreshed by polling or on over end in the UI |
| `GET …/leaderboard` | Implemented | Shape not given in the brief |
| `POST …/chat {text}`, 5 per 10 s, AI moderation 422 | Matches | Rate limit counts rejected attempts; moderation returns 503 when AI is down (default) |
| `POST …/ask {question}` → `{answer}`, no invented numbers, refuses unanswerable | Mostly | **Mismatch:** questions containing "score", including the brief's "who is the top scorer?", return the team score |
| M6(a) one AI commentary line for every ball, from ball data only, never blocking | Partly | Every ball gets a line, but AI-written only up to `COMMENTARY_AI_PER_MINUTE` (default 2); others are templates |
| `POST …/simulate` admin only | Matches | 403 for fans, 401 without a token |
| Demo match `demo`, at least one ball every 3 s, looping forever | Matches with no margin | Default interval is exactly 3000 ms |
| Persistent storage for users, balls, predictions, chat | Matches | MySQL; also `matches` and `commentary` |
| LLM for commentary, Q&A and moderation | Matches | Gemini |
| G1 two instances with Redis Pub/Sub | Code present | **Unverified** |
| G2 AI innings summary with 3 highlights | Code present | **Unverified** |
| Bonus (push, offline PWA, voice) | Not implemented | |
| M7 responsive, loading/empty/error states, keyboard and screen-reader basics | Implemented | **Unverified** (no audit results) |
| Engineering: contract tests, unit tests, docs, commits | Partial | 7 tests (3 HTTP/WebSocket, 4 unit), none for the frontend; commit history is not part of the ZIPs |