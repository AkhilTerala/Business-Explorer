#!/usr/bin/env bash
# Exercise the packaged API on a fresh, loopback-only pair of ports.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
seconds=${1:-600}
if [[ ! "$seconds" =~ ^[1-9][0-9]{0,2}$ ]] || (( seconds > 600 || $# > 1 )); then
  echo 'Usage: bash infra/benchmark.sh [seconds from 1 to 600]' >&2
  exit 2
fi
for tool in docker openssl java node; do
  command -v "$tool" >/dev/null || { echo "Install $tool to run the benchmark." >&2; exit 1; }
done
jars=(apps/api/target/eb-api-*.jar)
if (( ${#jars[@]} != 1 )) || [[ ! -f "${jars[0]}" ]]; then
  echo 'First package the API with bash infra/verify-api.sh' >&2
  exit 1
fi

# Ignore any development or deployment settings inherited by the shell.
for name in "${!EB_@}" "${!SPRING_@}" "${!SERVER_@}"; do
  unset "$name"
done
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS JDK_JAVA_OPTIONS
EB_DB_PASSWORD=$(openssl rand -hex 24)
EB_IDENTITY_KEY=$(openssl rand -base64 32)
export EB_DB_PASSWORD EB_IDENTITY_KEY EB_DB_USER=eb
runtime=$(mktemp -d)
log=$runtime/api.log
cleanup() {
  if [[ -n ${api:-} ]]; then
    kill "$api" 2>/dev/null || true
    wait "$api" 2>/dev/null || true
  fi
  if [[ -n ${container:-} ]]; then docker stop "$container" >/dev/null; fi
  rm -f "$log" "$runtime/api.jar"
  rmdir "$runtime"
}
trap cleanup EXIT
trap 'exit 130' INT TERM
cp "${jars[0]}" "$runtime/api.jar"

container=$(POSTGRES_PASSWORD="$EB_DB_PASSWORD" docker run --rm --detach \
  --publish 127.0.0.1::5432 --tmpfs /var/lib/postgresql/data \
  --env POSTGRES_PASSWORD --env POSTGRES_DB=eb_benchmark --env POSTGRES_USER=eb \
  --env 'POSTGRES_INITDB_ARGS=--encoding=UTF8 --locale=C.UTF-8' postgres:17-alpine)
address=$(docker port "$container" 5432/tcp)
[[ "$address" =~ ^127\.0\.0\.1:[0-9]+$ ]] || { echo 'Expected a loopback database port.' >&2; exit 1; }
export EB_DB_URL="jdbc:postgresql://$address/eb_benchmark"
sql() {
  docker exec -i "$container" psql -X -U eb -d eb_benchmark -v ON_ERROR_STOP=1 "$@"
}
deadline=$((SECONDS + 120))
until docker exec "$container" pg_isready -q -h 127.0.0.1 -U eb -d eb_benchmark; do
  if (( SECONDS > deadline )); then echo 'Database startup timed out.' >&2; exit 1; fi
  sleep 1
done

echo 'Starting the isolated benchmark API'
java -jar "$runtime/api.jar" --spring.config.location=classpath:/application.yml \
  --spring.profiles.active=local --server.address=127.0.0.1 --server.port=0 >"$log" 2>&1 &
api=$!
deadline=$((SECONDS + 480))
while kill -0 "$api" 2>/dev/null && (( SECONDS < deadline )); do
  port=$(sed -nE 's/.*Tomcat started on port ([0-9]+).*/\1/p' "$log")
  if [[ "$port" =~ ^[0-9]+$ ]] && [[ $(sql -Atc 'SELECT count(*) FROM account') == 2 ]]; then
    sql < infra/benchmark/fixtures.sql
    result=0
    node infra/benchmark/load.mjs "$port" "$seconds" || result=$?
    sql -c "SELECT (SELECT count(*) FROM business) businesses, (SELECT count(*) FROM public_listing) live,
      (SELECT count(*) FROM opportunity WHERE status='EXPIRED') inactive, (SELECT count(*) FROM seeker_profile) seekers"
    if [[ $(sql -Atc 'SELECT count(*) FROM seeker_profile') != 2000 ]]; then
      echo 'Expected 2,000 seeker profiles after sign-in.' >&2
      exit 1
    fi
    exit "$result"
  fi
  sleep 2
done
echo 'API failed to start or did not initialize the two local accounts.' >&2
tail -n 15 "$log" >&2
exit 1
