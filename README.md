# Customer Win-Back Agent

An AI agent that looks at inactive customers of a subscription company and drafts a win-back message, running on a job queue built with PostgreSQL. A human approves every message. All customer data is made up, and no real email is sent.

**Stack:** Java 21, Spring Boot, PostgreSQL, React, Docker Compose, Groq API

## How it works

1. An admin starts a win-back run.
2. SQL picks customers inactive for more than 30 days and skips "do not contact" ones.
3. Each customer becomes one job.
4. The agent reads the profile, activity and complaints with read-only tools, then drafts a message or skips.
5. The admin approves or rejects the draft. "Sending" only writes a log line.

## Job queue

- Workers claim jobs with `FOR UPDATE SKIP LOCKED`.
- Failed jobs are retried with exponential backoff. Jobs have a time limit.
- Heartbeats detect crashed workers so their jobs can be retried (at-least-once).
- Each tool result is saved, so a retried job can continue from the saved steps.
- JWT login with roles, scheduling, priorities and idempotency keys.

## Run it

You need Docker and a free API key from console.groq.com.

1. Copy `.env.example` to `.env`.
2. Set `JWT_SECRET` (32+ characters), `ADMIN_EMAIL`, `ADMIN_PASSWORD` and `GROQ_API_KEY`. Never commit `.env`.
3. Run `docker compose up --build`.
4. Open http://localhost:3000, log in as admin and press **Start win-back run**.

API docs: http://localhost:8080/swagger-ui.html

The Groq free tier has request limits, so use one worker and avoid repeated runs.

## Tests

`mvn test` (needs Java 21, Maven and Docker). The tests cover the queue, not the agent.

## Limitations

- AI output can be wrong, which is why a human approves it.
- Tool calls use a simple JSON format, not the API's built-in tool calling.
- Sending is simulated.
