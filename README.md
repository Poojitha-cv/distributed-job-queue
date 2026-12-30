# Customer Win-Back Agent

Set `GROQ_API_KEY` in `.env`, start the app, log in as admin and press **Start win-back run**.
Flow: SQL picks customers idle 30+ days, the agent reads them with read-only tools and drafts or skips,
an admin approves or rejects, and sending is only a log line.

1. `cp .env.example .env` and change the values.
2. `docker compose up --build --scale worker=3`
3. Dashboard: http://localhost:3000  Swagger: http://localhost:8080/swagger-ui.html

Tests: `mvn test` (queue behaviour only).

Load test: use a fresh database (`docker compose down -v`, then start again), run `k6 run load/test.js`,
wait for queue size 0, then:
`docker compose exec -T db psql -U jobs -d jobs < load/results.sql`

Job types: email (pretend), sleep `{"ms":1000}`, fail. Handlers must be safe to repeat.
