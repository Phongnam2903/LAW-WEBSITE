# Law Firm Website & Management System

A public marketing site plus an internal case/lead/appointment management back office for a law firm.

- **Frontend**: [`frontend/`](frontend/) — Next.js, TypeScript, Tailwind CSS
- **Backend**: [`backend/`](backend/) — Spring Boot, Spring Security, Spring Data JPA, MySQL
- **AI agent**: [`ai_agent/`](ai_agent/) — FastAPI service that answers legal questions from Vietnamese statutes (RAG)
- **Infra**: [`infra/`](infra/) — local development infrastructure (MySQL, MinIO)

## Documentation

- [`docs/README.md`](docs/README.md) — Phase 1 (Business Analysis & System Design) index
- [`docs/ui/README.md`](docs/ui/README.md) — Phase 2 (UI/UX Design & Frontend Planning) index
- [`docs/technical-foundation/README.md`](docs/technical-foundation/README.md) — Phase 3 (Technical Foundation & Application Bootstrapping) index, current progress tracker

- [`docs/implementation-decisions.md`](docs/implementation-decisions.md) — defaults the code uses for questions the firm has not answered yet
- [`docs/10-openapi.yaml`](docs/10-openapi.yaml) — REST API
- [`docs/deployment.md`](docs/deployment.md) — putting the site on a server, backups and operations (Vietnamese)

## Project Status

Phase 1 — Business Analysis & System Design: Completed
Phase 2 — UI/UX Design & Frontend Planning: Completed
Phase 3 — Technical Foundation & Application Bootstrapping: Completed (see [`docs/technical-foundation/README.md`](docs/technical-foundation/README.md))
Phase 4 — Business Features: Implemented; not deployed. The defaults in `docs/implementation-decisions.md` await approval

## Getting Started

Requires Docker Desktop running. Java/Maven are optional — the backend can run entirely through Docker if you don't have a local JDK.

### 1. Start infrastructure (MySQL, MinIO, Mailpit)

```powershell
docker compose up -d mysql minio minio-init mailpit
```

MySQL is published on host port **3307** (not 3306), to avoid clashing with any MySQL you may already have running locally. MinIO API is on 9000, console on 9001. Mailpit catches the emails the backend sends: read them at `http://localhost:8025`.

### 2. Run the backend

With a local JDK 17 installed (without the two `SPRING_MAIL_*` lines, emails are printed in the log instead):

```powershell
cd backend
$env:SPRING_MAIL_HOST = "localhost"
$env:SPRING_MAIL_PORT = "1025"
.\mvnw.cmd spring-boot:run
```

Without a local JDK (via Docker):

```powershell
docker run --rm `
  --add-host=host.docker.internal:host-gateway `
  -v "${PWD}\backend:/app" -v maven-repo-cache:/root/.m2 -w /app `
  -e DB_HOST=host.docker.internal -e DB_PORT=3307 -e DB_NAME=lawfirm -e DB_USERNAME=lawfirm -e DB_PASSWORD=lawfirm `
  -e STORAGE_ENDPOINT=http://host.docker.internal:9000 -e STORAGE_ACCESS_KEY=minioadmin -e STORAGE_SECRET_KEY=minioadmin -e STORAGE_BUCKET=lawfirm-documents `
  -p 8080:8080 -p 8081:8081 `
  eclipse-temurin:17-jdk sh -c "chmod +x mvnw; ./mvnw spring-boot:run"
```

Or run everything (MySQL + MinIO + backend + frontend) containerized in one shot:

```powershell
docker compose --profile full up --build
```

Verify it's up:

```powershell
curl.exe http://localhost:8081/actuator/health
```

Expected: `{"status":"UP",...}`. The API itself lives under `http://localhost:8080/api/v1/...` (see `docs/10-openapi.yaml`).

### 3. Run the frontend

```powershell
cd frontend
copy .env.example .env.local
npm install
npm run dev
```

Opens at `http://localhost:3000`; staff sign in at `/login`, clients at `/portal`.

The `local` profile creates demo accounts and sample content on the first start: `admin@`, `lawyer@`, `assistant@` and `content@lawfirm.test`. Their password is `DEMO_PASSWORD` (default in `backend/src/main/resources/application-local.yml`).

### 4. Run the AI agent

Needs Python 3.11+ and [Ollama](https://ollama.com) with the models named in `ai_agent/.env.example`. A Gemini key is optional: without one, answers come from Ollama.

```powershell
cd ai_agent
copy .env.example .env
pip install -r requirements.txt
python -m uvicorn src.main:app --port 8000
```

### Tests

```powershell
cd backend; .\mvnw.cmd test        # needs MySQL from step 1
cd frontend; npm run typecheck; npm run lint; npm run build
cd ai_agent; python -m ruff check src tests; python -m pytest
```

### Stopping / resetting

```powershell
docker compose down       # stop, keep data
docker compose down -v    # stop and wipe MySQL/MinIO data (fresh start next time)
```

### More detail

- [`docs/technical-foundation/04-frontend-foundation.md`](docs/technical-foundation/04-frontend-foundation.md)
- [`docs/technical-foundation/05-backend-foundation.md`](docs/technical-foundation/05-backend-foundation.md)
- [`docs/technical-foundation/08-docker-development.md`](docs/technical-foundation/08-docker-development.md)
- [`docs/technical-foundation/09-environment-configuration.md`](docs/technical-foundation/09-environment-configuration.md)
