# finance-ai

Ktor (Kotlin/JVM 21) backend that turns a company's financial metrics into a plain-language explanation using an LLM.

## API

| Endpoint | Description |
|---|---|
| `GET /health` | `{"status":"ok","ai":"mock\|openai:<model>"}` |
| `GET /api/v1/companies/{symbol}/explanation` | Requires `X-API-Key` header. 200 explanation, 400 bad symbol, 401 missing/invalid key, 404 unknown symbol, 429 rate limited (see `Retry-After`), 502 AI or data failure |

## Configuration (environment variables)

| Var | Default | Notes |
|---|---|---|
| `PORT` | `8080` | |
| `API_KEYS` | _required_ | Comma-separated client keys (each 16+ chars; several allow rotation). Startup fails if unset, unless `ALLOW_NO_AUTH=true` (local dev only). `/health` stays open |
| `RATE_LIMIT_PER_MINUTE` | `60` | Per API key (per IP for invalid keys); protects LLM and data-API spend |
| `CORS_ALLOWED_ORIGINS` | _empty_ | Comma-separated origins, e.g. `https://app.example.com`. Empty = no cross-origin browser access (mobile/server clients are unaffected) |
| `STOCK_API_KEY` | _required_ | indianapi.in key; startup fails if unset. Each company fetch costs one request of your plan quota |
| `TRACKED_COMPANIES` | `TATASTEEL=Tata Steel,INFY=Infosys,TCS=Tata Consultancy Services` | `TICKER=Company Name,...`; the API looks companies up by name. These are the symbols served and refreshed |
| `INDIAN_API_CACHE_HOURS` | `6` | In-memory cache of fetched company data (protects the quota) |
| `INDIAN_API_BASE_URL` | `https://stock.indianapi.in` | |
| `OPENAI_API_KEY` | _required_ | Startup fails if unset, unless `ALLOW_MOCK_AI=true` (local dev only: `MockAiClient` returns static fake text) |
| `OPENAI_MODEL` | `gpt-4o-mini` | |
| `OPENAI_BASE_URL` | `https://api.openai.com/v1` | Any OpenAI-compatible endpoint (Groq, Gemini, ...) |
| `DATABASE_URL` | _unset_ | Postgres (`postgres://user:pass@host:5432/db?sslmode=require` or `jdbc:postgresql://...`). Unset = in-memory cache only. Table `company_explanations` is created at startup |
| `REFRESH_INTERVAL_HOURS` | `24` | Background job re-fetches data and calls the AI only if it changed; `0` disables. Needs `DATABASE_URL`. With several replicas only one runs it at a time (Postgres advisory lock; not compatible with transaction-pooling proxies like PgBouncer in transaction mode) |
| `AI_DAILY_TOKEN_LIMIT` | `1000000` | Max AI tokens per UTC day, per instance; once hit, new explanations return 503 until the next day. `0` disables |
| `EXPLANATION_TTL_HOURS` | `168` | How long a stored explanation is served before regenerating |

## Build & run

```
./gradlew test
./gradlew buildFatJar            # -> build/libs/finance-ai.jar
STOCK_API_KEY=... OPENAI_API_KEY=... java -jar build/libs/finance-ai.jar

docker build -t finance-ai . && docker run -p 8080:8080 -e STOCK_API_KEY=... -e OPENAI_API_KEY=... finance-ai
```

## Known gaps

- Auth is a shared API key per client, which is not a secret inside a mobile/web app; add per-user auth (JWT) if you need user identity. Behind a reverse proxy the rate limiter sees the proxy's IP for keyless requests (needs forwarded-header support).
- Company data is real (indianapi.in). Peer benchmarks are still placeholders (`PeerBenchmarkingService`); the API's `peerCompanyList` could feed Valuation/Profitability/Debt.
- Not available from the API: promoter pledging, lock-in, segment count (left null/default). Loss-making companies have no P/E, so they fail with 502 until `ValuationInputs.pe` becomes nullable.
- `database/`, `repository/`, `ingestion/`, `scheduler/` are empty stubs; stored explanations are only invalidated by TTL, prompt version (`PromptBuilder.VERSION`) or model change; refresh is change-detection polling, not tied to an earnings calendar.
