#!/usr/bin/env bash
set -euo pipefail
jar=backend/build/libs/adfontes.jar
unzip -Z1 "$jar" > /dev/null
unzip -p "$jar" BOOT-INF/classes/static/index.html | grep -q '<title>Ad Fontes</title>'
for asset in frontend/dist/assets/*; do
  unzip -p "$jar" "BOOT-INF/classes/static/assets/${asset##*/}" | cmp - "$asset"
done
export POSTGRES_PASSWORD=$(openssl rand -hex 24)
export ADFONTES_DB_PASSWORD=$(openssl rand -hex 24)
export ADFONTES_MIGRATION_PASSWORD=$(openssl rand -hex 24)
export ADFONTES_IMAGE_DIGEST=sha256:$(openssl rand -hex 32)
export ADFONTES_PORT=0 ADFONTES_DB_PORT=0
docker compose -f compose.infra.yaml config -q
docker compose -f compose.prod.yaml config -q
docker compose -f compose.yaml config -q
tmp=$(mktemp -d)
echo "services: {app: {image: $1}, gateway: {image: ${2:-adfontes-gateway:verify}}}" > "$tmp/test.yaml"
compose() { docker compose -p "adfontes-test-$$" -f compose.prod.yaml -f "$tmp/test.yaml" "$@"; }
cleanup() {
  compose down -v
  rm -f "$tmp/test.yaml" "$tmp/index" "$tmp/asset"
  rm -rf "$tmp/chrome" "$tmp/dom"
  rmdir "$tmp"
}
trap cleanup EXIT
compose pull db
if [[ $# == 1 ]]; then compose build gateway; fi
compose up -d --wait --wait-timeout 120 --no-build --pull never db gateway
source infrastructure/start-app.sh
infra_state() {
  docker inspect -f '{{.Id}} {{.State.StartedAt}}' "$(compose ps -q db)" "$(compose ps -q gateway)"
}
before=$(infra_state)
start_app || { compose logs app gateway >&2; exit 1; }
first=$(compose ps -q app)
compose rm -sf app
start_app || { compose logs app gateway >&2; exit 1; }
test "$first" != "$(compose ps -q app)"
test "$before" = "$(infra_state)"
id=$(compose ps -q app)
test "$(docker inspect -f '{{.Config.User}} {{.HostConfig.ReadonlyRootfs}}' "$id")" = '10001:10001 true'
base=http://$(compose port gateway 9080)
curl -fsS "$base/" -o "$tmp/index"
grep -q '<title>Ad Fontes</title>' "$tmp/index"
google-chrome --headless --disable-gpu --user-data-dir="$tmp/chrome" --dump-dom "$base/" > "$tmp/dom"
grep -q "<h1>Ad Fontes</h1>" "$tmp/dom"
grep -oE '/assets/[^"]+\.js"' "$tmp/index" >/dev/null
while read -r asset; do
  curl -fsS "$base$asset" -o "$tmp/asset"
  test -s "$tmp/asset"
  if [[ $asset == *.js ]]; then grep -q 'Ad Fontes' "$tmp/asset"; fi
done < <(grep -oE '/assets/[^"]+' "$tmp/index")
for probe in readiness liveness; do
  curl -fsS "$base/actuator/health/$probe" | grep -q '"status":"UP"'
done
for path in api/unknown login actuator/health actuator/prometheus actuator/metrics; do
  test "$(curl -sS -o /dev/null -w '%{http_code}' "$base/$path")" = 403
done
compose exec -T db psql -U postgres -d adfontes -Atc "select distinct usename from pg_stat_activity join pg_roles on usename=rolname where datname='adfontes' and not rolsuper" | grep -qx adfontes_app
