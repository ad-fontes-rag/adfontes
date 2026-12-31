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
start() {
  export ADFONTES_IMAGE_DIGEST="$1"
  compose up -d --wait --wait-timeout 150 &&
    [[ $(docker inspect --format '{{.State.Health.Status}}' "$(compose ps -q app)") == healthy ]]
}
export ADFONTES_IMAGE_DIGEST="$2"
compose config -q
if ! compose pull app db; then
  if [[ -z $previous ]]; then
    echo "First pull failed. No previous application digest is available." >&2
  else
    echo "Pull failed before changing the running services." >&2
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
