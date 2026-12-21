#!/usr/bin/env bash
# Build the API against disposable PostgreSQL without using the development volume.
set -euo pipefail

root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
for tool in docker openssl mvn; do
  if ! command -v "$tool" >/dev/null; then
    echo "Install $tool before running the isolated API build." >&2
    exit 1
  fi
done

# Use a fresh password for this process only. Do not pass it on the command line.
EB_DB_PASSWORD=$(openssl rand -hex 24)
export EB_DB_PASSWORD EB_DB_USER=eb
container=$(POSTGRES_PASSWORD="$EB_DB_PASSWORD" docker run --rm --detach \
  --publish 127.0.0.1::5432 --tmpfs /var/lib/postgresql/data \
  --env POSTGRES_PASSWORD --env POSTGRES_DB=eb --env POSTGRES_USER=eb \
  --env 'POSTGRES_INITDB_ARGS=--encoding=UTF8 --locale=C.UTF-8' postgres:17-alpine)
trap 'docker stop "$container" >/dev/null' EXIT

address=$(docker port "$container" 5432/tcp)
if [[ ! "$address" =~ ^127\.0\.0\.1:[0-9]+$ ]]; then
  echo "Docker did not publish the test database on a local port." >&2
  exit 1
fi
echo "Waiting for temporary PostgreSQL at $address"
# The entrypoint's initialization server accepts socket connections only.
for attempt in {1..60}; do
  if docker exec "$container" pg_isready -q -h 127.0.0.1 -U eb -d eb; then
    unset SPRING_DATASOURCE_URL SPRING_DATASOURCE_USERNAME SPRING_DATASOURCE_PASSWORD
    unset SPRING_FLYWAY_URL SPRING_FLYWAY_USER SPRING_FLYWAY_PASSWORD
    export EB_DB_URL="jdbc:postgresql://$address/eb"
    mvn -B -ntp -f "$root/apps/api/pom.xml" clean verify
    exit 0
  fi
  sleep 1
done
echo "The temporary PostgreSQL server did not become ready." >&2
exit 1
