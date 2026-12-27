# finance-ai

Ktor (Kotlin/JVM 21) backend that turns a company's financial metrics into a plain-language explanation using an LLM.

## API

| Endpoint | Description |
|---|---|
| `GET /health` | `{"status":"ok","ai":"mock\|openai:<model>"}` |
| `GET /api/v1/companies/{symbol}/explanation` | 200 explanation, 400 bad symbol, 404 unknown symbol, 502 AI failure |

## Configuration (environment variables)

| Var | Default | Notes |
|---|---|---|
| `PORT` | `8080` | |
| `STOCK_API_KEY` | _required_ | indianapi.in key; startup fails if unset. Each company fetch costs one request of your plan quota |
| `TRACKED_COMPANIES` | `TATASTEEL=Tata Steel,INFY=Infosys,TCS=Tata Consultancy Services` | `TICKER=Company Name,...`; the API looks companies up by name. These are the symbols served and refreshed |
| `INDIAN_API_CACHE_HOURS` | `6` | In-memory cache of fetched company data (protects the quota) |
| `INDIAN_API_BASE_URL` | `https://stock.indianapi.in` | |
| `OPENAI_API_KEY` | _required_ | Startup fails if unset, unless `ALLOW_MOCK_AI=true` (local dev only: `MockAiClient` returns static fake text) |
| `OPENAI_MODEL` | `gpt-4o-mini` | |
| `OPENAI_BASE_URL` | `https://api.openai.com/v1` | Any OpenAI-compatible endpoint (Groq, Gemini, ...) |
| `DATABASE_URL` | _unset_ | Postgres (`postgres://user:pass@host:5432/db?sslmode=require` or `jdbc:postgresql://...`). Unset = in-memory cache only. Table `company_explanations` is created at startup |
| `REFRESH_INTERVAL_HOURS` | `24` | Background job re-fetches data and calls the AI only if it changed; `0` disables. Needs `DATABASE_URL` |
| `EXPLANATION_TTL_HOURS` | `168` | How long a stored explanation is served before regenerating |

## Build & run

```
./gradlew test
./gradlew buildFatJar            # -> build/libs/finance-ai.jar
STOCK_API_KEY=... OPENAI_API_KEY=... java -jar build/libs/finance-ai.jar

docker build -t finance-ai . && docker run -p 8080:8080 -e STOCK_API_KEY=... -e OPENAI_API_KEY=... finance-ai
```

## Known gaps

- Company data is real (indianapi.in). Peer benchmarks are still placeholders (`PeerBenchmarkingService`); the API's `peerCompanyList` could feed Valuation/Profitability/Debt.
- Not available from the API: promoter pledging, lock-in, segment count (left null/default). Loss-making companies have no P/E, so they fail with 502 until `ValuationInputs.pe` becomes nullable.
- `database/`, `repository/`, `ingestion/`, `scheduler/` are empty stubs; stored explanations are only invalidated by TTL, prompt version (`PromptBuilder.VERSION`) or model change; refresh is change-detection polling, not tied to an earnings calendar.
