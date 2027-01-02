# Ad Fontes

From question to source.

Ad Fontes means “to the sources.” This Java retrieval-augmented generation (RAG) project aims to let readers open the exact passages supporting an answer. The scaffold serves a heading. The Java models track immutable document versions. File storage supports streaming writes, reads and rollback cleanup. Upload, parsing and query workflows are still scaffolding.

## Backend layout

Under `backend/src/main/java/com/adfontes`, follow the flow `controller → service → repository`. Controllers handle HTTP requests and responses, services coordinate operations, and repositories handle database access. File storage and parsing live in their own services. Use `dto` for request and response data, `model` for document rules, `exception` for application errors and `config` for Spring configuration.

`DocumentService` is a Spring service whose unfinished methods return `null`. The other scaffold classes with abstract methods remain unregistered. No upload endpoints are active.

## Local development

Install JDK 27, Node 26.15.1 LTS with npm 11.21.3, Docker Engine with Compose v2 and Bash. Testcontainers needs access to a running Docker daemon. The wrapper supplies Gradle 9.9.4. The backend uses Spring Boot 4.2.1 and Spring AI 2.1.1 libraries. Compose runs PostgreSQL 19.0 with pgvector 1.0.0 and Apache APISIX 3.21.0.

```sh
git clone --recurse-submodules https://github.com/ad-fontes-rag/adfontes.git
cd adfontes
cp infra/.env.example .env
chmod 600 .env
```

For an existing checkout run `git submodule update --init` after pulling. Set distinct random hex values for `POSTGRES_PASSWORD`, `ADFONTES_DB_PASSWORD` and `ADFONTES_MIGRATION_PASSWORD` before first startup. Database initialization runs once per volume. Changing passwords later also requires updating the roles in PostgreSQL.

```sh
docker compose --env-file .env -f infra/compose.yaml up -d --wait db
set -a
. ./.env
set +a
unset POSTGRES_PASSWORD
SPRING_PROFILES_ACTIVE=local ./gradlew :backend:bootRun
```

Spring MVC runs on localhost port 8080. For independent frontend development run `cd frontend && npm ci && npm run dev` in another terminal. Vite serves port 5173 and proxies /api to 8080. The packaged app serves its own assets.

Port, pool and upload settings are in infra/.env.example. Containers set `ADFONTES_DB_HOST` internally. Compose mounts a persistent document volume at `/var/lib/adfontes/documents`. Host runs default to `~/.adfontes/documents`. The `ADFONTES_DOCUMENT_STORAGE_PATH` override in the example environment uses `./data/documents` relative to the application working directory. The test profile uses an isolated path under the JVM temporary directory. Each version is stored at `{documentId}/{versionId}/content` under the configured directory. Provider and embedding variables are reserved. No model credentials are needed.

If you use nvm, select the pinned Node and npm versions from the repository root before running Gradle.

```sh
nvm install "$(cat frontend/.nvmrc)"
nvm use "$(cat frontend/.nvmrc)"
```

## Database migrations

Spring Boot runs Flyway on startup against the application database. The infrastructure bootstrap provisions pgvector and both roles. Flyway owns `public.flyway_schema_history` as `adfontes_migration`. The application connects as `adfontes_app`.

`V1__create_documents.sql` creates `documents` and `document_versions`. Insert the document and its first version in one transaction. Supply UUIDs and lowercase SHA-256 digests. Versions are append-only and numbered consecutively from 1 per document. Add the next migration under `backend/src/main/resources/db/migration/` as `V2__description.sql`. Grant only required table and sequence privileges to `adfontes_app` in each migration. Keep applied files immutable and use a new version for corrections. Plan backward-compatible changes because rolling back the app image leaves the database in place.

Run `./gradlew :backend:test` to migrate a fresh pgvector database and verify a second run has nothing to apply. The test-only role check stays out of the JAR. Startup rejects invalid migration names and checksum mismatches. Automatic baselining and clean are disabled.

## Verification and containers

[adfontes-infra](https://github.com/ad-fontes-rag/adfontes-infra) owns the Dockerfiles, Compose services, database provisioning, APISIX and deployment workflow. The `infra` submodule pins the revision used by the build and Testcontainers.

- `./gradlew clean build` checks both projects and creates `backend/build/libs/adfontes.jar`. Use `java -jar backend/build/libs/adfontes.jar` with the exported database variables.
- `./gradlew :backend:test` runs model, architecture and PostgreSQL integration tests. `./gradlew :backend:check` requires at least 80% combined backend line coverage. See `backend/build/reports/jacoco/test/html/index.html`. In frontend, use `npm test`, `npm run lint`, `npm run format:check`, `npm run typecheck` and `npm run build`.
- `docker compose --env-file .env -f infra/compose.yaml up --build --wait` runs the stack. Stop host processes using the same ports first. Check /actuator/health/readiness or /actuator/health/liveness. Other management endpoints are denied. `docker compose --env-file .env -f infra/compose.yaml down` retains data.
- With Google Chrome installed, after the full build run `docker build -f infra/Dockerfile -t adfontes:verify . && infra/verify.sh adfontes:verify` to test an isolated stack. CI rejects secrets and fixable high or critical vulnerabilities.

## Delivery

Protect main and release tags. Enable Actions, private GHCR publishing and OIDC. A version tag such as v1.0.0 runs verification, signs the image and records its digest in the release job summary. Use the signed digest in the [infrastructure deployment workflow](https://github.com/ad-fontes-rag/adfontes-infra/actions/workflows/deploy.yml).
