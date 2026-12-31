#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$1"
exec 9>.deploy.lock
flock -n 9
[[ $2 =~ ^sha256:[0-9a-f]{64}$ ]]
test -f .env
test "$(stat -c %a .env)" = 600
previous=
if [[ -f .current ]]; then
  previous=$(cat .current)
  [[ $previous =~ ^sha256:[0-9a-f]{64}$ ]]
fi
compose() { docker compose --env-file .env -f compose.prod.yaml "$@"; }
source infrastructure/start-app.sh
start() {
  export ADFONTES_IMAGE_DIGEST="$1"
  start_app
}
prepare() {
  compose pull app || return 1
  for service in db gateway; do
    if [[ -z $(compose ps -q "$service") ]]; then
      compose up -d --no-recreate --wait --wait-timeout 120 "$service" || return 1
    fi
  done
}
export ADFONTES_IMAGE_DIGEST="$2"
compose config -q
if ! prepare; then
  if [[ -z $previous ]]; then
    echo "First preparation failed. No previous application digest is available." >&2
  else
    echo "Preparation failed before changing the running services." >&2
  fi
  exit 1
fi
if start "$2"; then
  if [[ -n $previous ]]; then printf '%s\n' "$previous" > .previous; fi
  printf '%s\n' "$2" > .current.tmp
  mv .current.tmp .current
  exit 0
fi
if [[ -z $previous ]]; then
  echo 'First deployment failed. No previous application digest is available.' >&2
elif start "$previous"; then
  echo 'Deployment failed. Previous application restored and healthy.' >&2
else
  echo 'Deployment and rollback both failed readiness.' >&2
fi
exit 1
