# Ad Fontes

From question to source.

Ad Fontes means “to the sources.” This Java retrieval-augmented generation (RAG) project aims to let readers open the exact passages supporting an answer. The scaffold serves a heading. The four feature packages are empty.

## Local development

Install JDK 27, Node 26.15.1 LTS with npm 11.21.3, Docker Engine with Compose v2 and Bash. Testcontainers needs access to a running Docker daemon. The wrapper supplies Gradle 9.9.4. The backend uses Spring Boot 4.2.1 and Spring AI 2.1.1 libraries. PostgreSQL 19.0 with pgvector 1.0.0 is the only external service.

```sh
git clone https://github.com/ad-fontes-rag/adfontes.git
cd adfontes
cp .env.example .env
chmod 600 .env
```

Set distinct random hex values for `POSTGRES_PASSWORD`, `ADFONTES_DB_PASSWORD` and `ADFONTES_MIGRATION_PASSWORD` before first startup. Compose reads .env automatically. Database initialization runs once per volume. Changing passwords later also requires updating the roles in PostgreSQL.

```sh
docker compose up -d --wait db
set -a
. ./.env
set +a
unset POSTGRES_PASSWORD
SPRING_PROFILES_ACTIVE=local ./gradlew :backend:bootRun
```

Spring MVC runs on localhost port 8080. For independent frontend development run `cd frontend && npm ci && npm run dev` in another terminal. Vite serves port 5173 and proxies /api to 8080. The packaged app serves its own assets.

Port, pool and upload settings are in .env.example. Containers set `ADFONTES_DB_HOST` internally. Provider, embedding and storage variables are reserved and unused. No model credentials are needed.

## Verification and containers

- `./gradlew clean build` checks both projects and creates `backend/build/libs/adfontes.jar`. Use `java -jar backend/build/libs/adfontes.jar` with the exported database variables.
- `./gradlew :backend:test` runs architecture and pgvector tests. In frontend, use `npm test`, `npm run lint`, `npm run format:check`, `npm run typecheck` and `npm run build`.
- `docker compose up --build --wait` runs both services. Stop host processes using the same ports first. Check /actuator/health/readiness or /actuator/health/liveness. Other management endpoints are denied. `docker compose down` retains data.
- With Google Chrome installed, after the full build run `docker build -t adfontes:verify . && infrastructure/verify.sh adfontes:verify` to test an isolated stack. CI rejects secrets and fixable high or critical vulnerabilities.

The shell-free Debian 13 distroless image carries only the Temurin 27.0.1.1 JRE, packaged application and Java readiness probe above the base. The hardened registry required authentication during setup.

## Delivery

Protect main and release tags. Enable Actions, private GHCR publishing and OIDC. A version tag such as v1.0.0 runs verification, signs the image and records its digest in the release job summary. CI and release use the built-in GitHub token.

On the Linux VPS give a dedicated non-root deployment account Docker access and ownership of /opt/adfontes. Install Bash, flock, tar, Docker and Compose. As that account, log in to ghcr.io with read:packages only. Create .env there with mode 600 and the three database passwords. Leave the image digest to the workflow. The app binds to loopback for a future reverse proxy.

Restrict the GitHub production environment to main and configure approvals. Set variables `ADFONTES_SSH_HOST`, `ADFONTES_SSH_USER` and optionally `ADFONTES_DEPLOY_DIR`. Set secrets `ADFONTES_SSH_KEY` and `ADFONTES_KNOWN_HOSTS` using an independently verified host key. Dispatch Deploy on main with the signed digest. It syncs the production Compose file and database initialization SQL, checks readiness and restores the last healthy application digest on failure. Database changes are outside rollback.
