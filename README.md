# Job queue

1. `cp .env.example .env` and change the values.
2. `docker compose up --build --scale worker=3`
3. Dashboard: http://localhost:3000  Swagger: http://localhost:8080/swagger-ui.html

Tests: `mvn test` (queue behaviour only).

Load test: use a fresh database (`docker compose down -v`, then start again), run `k6 run load/test.js`,
wait for queue size 0, then:
`docker compose exec -T db psql -U jobs -d jobs < load/results.sql`

Job types: email (pretend), sleep `{"ms":1000}`, fail. Handlers must be safe to repeat.
