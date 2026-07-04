# KT Memory Copilot

A team knowledge-transfer tool that remembers. Engineers write short "KT notes" (a
bug fix, an architecture decision, a gotcha) into a workspace, and
[Cognee](https://www.cognee.ai) turns them into a real knowledge graph the whole
team can ask questions against, forever — not just search, *recall*.

Built for the [WeMakeDevs "The Hangover Part AI" hackathon](https://www.wemakedevs.org/hackathons/cognee/rules),
which asks entrants to lean as deeply as possible on Cognee's memory lifecycle:
**remember, recall, improve/memify, forget.** This app calls all four, end to end,
from a real UI.

## Why this exists

Knowledge transfer usually dies in three places: a Slack thread nobody re-reads, a
Confluence page nobody updates, and a departing engineer's head. This app gives
every workspace (team/project) its own persistent Cognee memory:

- **Remember** — every KT note is ingested into Cognee's knowledge graph the moment it's saved.
- **Recall** — teammates ask natural-language questions in a chat panel and get answers grounded in that workspace's memory (Cognee `GRAPH_COMPLETION` search).
- **Improve / memify** — a one-click "Improve memory" button runs Cognee's enrichment step, re-weighting the graph as more notes accumulate.
- **Forget** — deleting a note or an entire workspace tells Cognee to forget it too, so memory never gets stale or orphaned.
- **Explore Connections** — clicking a node in the Knowledge Graph view asks Cognee's `TRIPLET_COMPLETION` search (falling back to `GRAPH_COMPLETION` if unavailable) what else in the workspace connects to that note, surfacing the graph reasoning directly in the UI.

Cognee's raw output (especially `TRIPLET_COMPLETION`) can come back as structured/JSON-ish
data rather than prose. Both "Ask Memory" and "Explore Connections" run that
raw output through **Groq** (a free, very fast LLM API) as a final polish step,
so the person always sees a clean natural-language answer instead of mixed
text — see "How answers get formatted" below.

## Architecture

```
┌─────────────────────┐  REST/JSON  ┌──────────────────────┐  REST/JSON  ┌───────────────┐
│  Angular 17 SPA      │────────────▶│  Spring Boot 3 API    │────────────▶│  Cognee Cloud  │
│  (kt-memory-copilot- │◀────────────│  (kt-memory-coplilot) │◀────────────│  /api/v1/*     │
│  ui)                 │             │  local MySQL for      │             │  (per-workspace │
│                       │             │  workspaces/notes     │             │  dataset)      │
└─────────────────────┘             │  metadata             │             └───────────────┘
                                      │           │            │
                                      │           ▼            │
                                      │   Groq (chat completions) │
                                      │   rewrites Cognee's raw   │
                                      │   output as natural       │
                                      │   language before it's    │
                                      │   returned to the SPA     │
                                      └──────────────────────────┘
```

- **Frontend** — Angular 17, standalone components, no UI framework dependency (hand-rolled dark theme). Talks only to the Spring Boot API, never to Cognee or Groq directly.
- **Backend** — Spring Boot 3 / Java 17. A local MySQL instance (no Docker) stores workspace + note metadata (source of truth for CRUD, listing, editing). Cognee stores the *memory* — the graph, embeddings, and Q&A capability — scoped one dataset per workspace (`kt-workspace-{id}`). Groq is called only to reformat Cognee's already-retrieved output into prose.
- **Why both a database and Cognee?** MySQL gives you fast, ordinary CRUD (edit a note, list notes, soft-delete). Cognee gives you something MySQL can't: a knowledge graph you can ask questions against in plain English, and that gets smarter (via `improve`) as more notes go in.
- **Why Groq on top of Cognee?** Cognee's `GRAPH_COMPLETION` search is usually already prose, but its `TRIPLET_COMPLETION` search returns structured entity/relationship data, and either search type can occasionally mix the two. Rather than showing that raw shape to the user, the backend always passes it through Groq with a prompt that says "rewrite this as a clear answer to the user's question" before returning it. If `GROQ_API_KEY` isn't set, the app still works — it just shows Cognee's raw output unformatted instead of erroring out.

### Backend module layout

```
src/main/java/com/luqman/ktmemorycopilot/
├── workspace/       # Workspace CRUD (entity, repo, service, controller, DTOs)
├── knowledge/       # KnowledgeNote CRUD - the KT notes themselves
├── memory/          # Cognee + Groq integration
│   ├── client/CogneeCloudClient.java   # raw HTTP calls to Cognee Cloud
│   ├── client/GroqClient.java          # reformats Cognee's raw output as prose
│   ├── config/CogneeProperties.java, GroqProperties.java
│   ├── service/                        # MemoryService interface + Cognee impl
│   ├── controller/MemoryController.java
│   └── dto/
└── common/
    ├── config/CorsConfig.java
    └── exception/                       # centralized error handling
```

`MemoryService` is an interface on purpose — `CogneeMemoryService` is the only
implementation today, but it means you could add a `NoopMemoryService` for local
dev without a Cognee key, or a self-hosted variant, without touching any
controller code.

### Cognee endpoints used

| Operation | HTTP call | Where it's triggered |
|---|---|---|
| Remember | `POST /api/v1/remember` | Creating a KT note |
| Recall (chat) | `POST /api/v1/recall` (`search_type=GRAPH_COMPLETION`) | "Ask Memory" tab |
| Recall (connections) | `POST /api/v1/recall` (`search_type=TRIPLET_COMPLETION`, falls back to `GRAPH_COMPLETION`) | Clicking a node in "Knowledge Graph" |
| Improve / memify | `POST /api/v1/improve` | "Improve memory" button |
| Forget (one note) | `POST /api/v1/forget` | Deleting a note |
| Forget (whole dataset) | `POST /api/v1/forget` (`everything=true`) | Deleting a workspace |

> Cognee Cloud's exact response shape can evolve — if `improve`/`recall` return
> something the code doesn't expect, check the live reference at
> https://docs.cognee.ai/api-reference/introduction and adjust
> `CogneeCloudClient` accordingly. Every Cognee call is wrapped in error handling
> so a hiccup there never breaks the rest of the app (notes still save to MySQL
> even if Cognee is briefly unreachable).

### Troubleshooting Cognee quirks

These were found by actually running against a live Cognee Cloud account, not
guessed at, so they're worth knowing about:

- **`/api/v1/improve` can 404 on some tenants.** Per Cognee's own docs, "Improve
  is a memory-oriented alias for the memify endpoint" — if `/improve` 404s,
  `CogneeCloudClient.improve()` automatically retries `/api/v1/memify` with the
  same payload. You'll see a `WARN` log when this happens; it's expected
  fallback behavior, not an error.
- **`"INSIGHTS"` is not a valid `search_type`.** The real enum is `SUMMARIES`,
  `CHUNKS`, `RAG_COMPLETION`, `HYBRID_COMPLETION`, `TRIPLET_COMPLETION`,
  `GRAPH_COMPLETION`, `CYPHER`, `NATURAL_LANGUAGE`, and a few others — Cognee
  returns a 422 listing all of them if you send an invalid one. "Explore
  Connections" uses `TRIPLET_COMPLETION`.
- **A given `search_type` can 404 with "Recall prerequisites not met" even when
  the dataset has real, queryable data** — this doesn't necessarily mean
  nothing was remembered, it can mean that specific search_type needs more
  than a basic `cognify()` pass. `recall()` handles this by retrying
  `GRAPH_COMPLETION` (the most universally-supported search_type) before
  reporting "no knowledge yet" to the user.

### How answers get formatted (Groq)

`recall` and `explore` both hand Cognee's raw output to `GroqClient` before
returning it:

1. `CogneeCloudClient` parses whatever shape Cognee returned (prose, a JSON
   array of insight objects, or a mix) into one best-effort raw string.
2. `CogneeMemoryService` sends that raw string, plus the original question and
   a task-specific system prompt, to Groq's chat completions endpoint.
3. Groq's reply — a clean, natural-language answer — is what actually reaches
   the controller and the UI. If Groq isn't configured or the call fails, the
   raw Cognee string is returned instead so nothing breaks.

This is why "Ask Memory" and "Explore Connections" should now read like
sentences instead of dumping raw graph JSON at you.

## Getting started

### Prerequisites

- Java 17+, Maven (or the bundled `./mvnw`)
- Node 18+ and npm
- **A local MySQL 8 install — no Docker.** Install it yourself:
  - macOS: `brew install mysql && brew services start mysql`
  - Windows: [MySQL Installer](https://dev.mysql.com/downloads/installer/)
  - Linux: `sudo apt install mysql-server && sudo systemctl start mysql`
- A [Cognee Cloud](https://platform.cognee.ai) account and API key (free to create; sign in with Google/GitHub). Self-hosting Cognee instead? See "Using self-hosted Cognee" below.
- A [Groq](https://console.groq.com) account and API key (free) — used only to reformat Cognee's raw output into natural-language answers. Optional: the app runs without it, it just shows Cognee's raw output unformatted.

### 1. Create the local database

```bash
mysql -u root -p -e "CREATE DATABASE kt_memory_copilot;"
```

This matches the backend's defaults (`localhost:3306`, database
`kt_memory_copilot`, user `root`). Adjust `DB_URL` / `DB_USERNAME` /
`DB_PASSWORD` (see below) if your local MySQL uses different credentials.

### 2. Configure environment variables

```bash
cp .env.example .env
# then edit .env and paste in your Cognee API key and Groq API key
```

Spring Boot doesn't read `.env` files by itself. Export them before starting the app:

```bash
export $(grep -v '^#' .env | xargs)      # macOS/Linux
```

or set the same variables in your IDE's run configuration, **or** just paste
your keys straight into `src/main/resources/application.properties` — it has
the same annotated placeholders (`cognee.api-key`, `groq.api-key`, etc.) if you
prefer not to use a `.env` file at all.

At minimum you need `COGNEE_API_KEY` set for memory features to work — the app
still runs and lets you manage workspaces/notes without it, but "Ask Memory,"
"Explore Connections," and "Improve memory" will show a friendly error until
it's set. `GROQ_API_KEY` is optional but recommended: without it, "Ask Memory"
and "Explore Connections" still work, they just show Cognee's raw (sometimes
JSON-ish) output instead of a clean natural-language answer.

### 3. Run the backend

```bash
cd kt-memory-coplilot/kt-memory-coplilot
./mvnw spring-boot:run
```

The API starts on `http://localhost:8080`. `spring.jpa.hibernate.ddl-auto=update`
means the schema is created automatically on first run.

### 4. Run the frontend

```bash
cd kt-memory-copilot-ui
npm install
npm start
```

Visit `http://localhost:4200`.

### Using self-hosted Cognee instead of Cognee Cloud

Cognee also ships as a Docker container you run yourself
(`docker run --env-file ./.env -p 8000:8000 --rm -it cognee/cognee:main`, see
https://docs.cognee.ai/how-to-guides/cognee-sdk/rest-api-server). To point this
app at it:

```
COGNEE_BASE_URL=http://localhost:8000
```

and switch the auth header in `CogneeCloudClient` from `X-Api-Key` to a Bearer
token per Cognee's self-hosted auth flow (`POST /api/v1/auth/login`), if your
instance has `REQUIRE_AUTHENTICATION=true`.

## Using the app

1. **Create a workspace** for a team or project.
2. **Add KT notes** — pick a source type (`KT_NOTE`, `ISSUE_FIX`, `ARCHITECTURE`,
   `CODE_NOTE`, `LEARNING`) and write it like you're handing off to a new
   teammate. It's saved to MySQL and remembered by Cognee immediately.
3. **Ask Memory** — switch to the chat tab and ask a real question. Cognee
   answers using everything remembered in that workspace.
4. **Knowledge Graph** — see your notes laid out around the workspace, color-coded
   by type. Click any note to ask Cognee what else it connects to. Hit
   **Improve memory** to run Cognee's enrichment pass after adding a batch of notes.
5. **Delete** a note or workspace when it's outdated — Cognee forgets it too.

## REST API reference

Base URL: `http://localhost:8080/api`

| Method | Path | Description |
|---|---|---|
| GET | `/workspaces` | List active workspaces |
| POST | `/workspaces` | Create a workspace `{ name, description? }` |
| GET | `/workspaces/{id}` | Get one workspace |
| PUT | `/workspaces/{id}` | Update a workspace |
| DELETE | `/workspaces/{id}` | Soft-delete a workspace + forget its Cognee dataset |
| GET | `/workspaces/{id}/notes` | List active notes in a workspace |
| POST | `/workspaces/{id}/notes` | Create a note `{ title, content, sourceType }` (also calls Cognee `remember`) |
| GET | `/notes/{id}` | Get one note |
| PUT | `/notes/{id}` | Update a note `{ title, content, sourceType, status }` |
| DELETE | `/notes/{id}` | Soft-delete a note + Cognee `forget` |
| POST | `/memory/ask` | `{ workspaceId, question }` → Cognee `recall` (GRAPH_COMPLETION) |
| POST | `/memory/explore` | `{ workspaceId, topic }` → Cognee `recall` (TRIPLET_COMPLETION, falls back to GRAPH_COMPLETION) |
| POST | `/memory/{workspaceId}/improve` | Cognee `improve` / memify for that workspace |

## What's intentionally simple (and why)

This is a hackathon build, scoped for clarity over completeness:

- **Single-tenant, no auth.** Anyone who can reach the API can see/edit any
  workspace. Adding Spring Security + per-user datasets is the natural next step.
- **Soft deletes only.** Notes/workspaces are marked `DELETED`, not removed from
  MySQL, so history isn't lost even though Cognee's memory of them is gone.
- **Knowledge Graph view lays out nodes as a simple radial diagram** driven by
  our own note metadata (fast, dependency-free, always renders even if Cognee is
  down) rather than rendering Cognee's raw internal graph schema, which isn't
  publicly documented at the granularity needed for a reliable UI. The *reasoning*
  shown when you click a node, though, is 100% live Cognee `TRIPLET_COMPLETION`/`GRAPH_COMPLETION` output.

## Tech stack

- **Backend:** Spring Boot 3.5, Spring Data JPA, MySQL 8 (local install, no Docker), Lombok, Java 17
- **Frontend:** Angular 17 (standalone components), RxJS, no CSS framework
- **Memory:** Cognee Cloud (`remember` / `recall` / `improve` / `forget`)
- **Answer formatting:** Groq (free, OpenAI-compatible chat completions) — turns Cognee's raw output into natural language

## What else would make this "fully functional"

Scoped as a hackathon build, so these are the natural next steps rather than
things that are currently broken:

- **Auth & multi-tenancy.** Spring Security + per-user/per-team access control, so workspaces aren't globally visible to anyone who can reach the API.
- **Automated tests.** Unit tests for `CogneeMemoryService`/`GroqClient` (mock the HTTP calls) and at least a few `@SpringBootTest` integration tests for the controllers.
- **Resilience around external calls.** Retry/backoff (e.g. Spring Retry) and timeouts around both Cognee and Groq calls, plus circuit-breaking so a slow provider doesn't hang requests.
- **Rate limiting** on `/api/memory/*`, since every "Ask Memory" call costs a Cognee recall *and* a Groq completion.
- **Pagination** on `GET /workspaces/{id}/notes` — currently returns everything in one response.
- **API docs.** springdoc-openapi (Swagger UI) so the REST surface is self-documenting.
- **Structured logging / request tracing** (e.g. a correlation ID per request) to make debugging Cognee/Groq issues easier in production.
- **Frontend polish.** Loading skeletons instead of blank states, toast notifications for errors instead of inline text, and a proper "no Cognee/Groq key configured" banner instead of discovering it via a failed request.
- **Caching** recent `recall`/`explore` results per workspace+question to cut down on repeat Cognee+Groq costs for common questions.
- **CI.** A GitHub Actions workflow running `mvnw test` and `npm test` on every push.
