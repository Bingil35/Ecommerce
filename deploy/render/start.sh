#!/usr/bin/env bash
set -euo pipefail

: "${DATABASE_URL:?Set DATABASE_URL to the internal PostgreSQL URL}"
: "${DB_USERNAME:?Set DB_USERNAME}" "${DB_PASSWORD:?Set DB_PASSWORD}" "${JWT_SECRET:?Set JWT_SECRET}"
connection_pattern='^postgres(ql)?://.+@([a-zA-Z0-9.-]+)(:([0-9]+))?/([a-zA-Z0-9_-]+)(\?sslmode=(disable|allow|prefer|require|verify-ca|verify-full))?$'
if [[ ! "$DATABASE_URL" =~ $connection_pattern ]]; then
  echo "DATABASE_URL must be a Render PostgreSQL connection URL." >&2
  exit 1
fi
db_host="${BASH_REMATCH[2]}"
db_port="${BASH_REMATCH[4]:-5432}"
db_name="${BASH_REMATCH[5]}"
db_options="${BASH_REMATCH[6]}"
db_sslmode="${BASH_REMATCH[7]:-prefer}"
unset DATABASE_URL

port="${PORT:-10000}"
[[ "$port" =~ ^[1-9][0-9]{3,4}$ ]] && (( port >= 1024 && port <= 65535 && port != 8080 )) || {
  echo "PORT must be between 1024 and 65535 and must not be 8080." >&2
  exit 1
}

PGHOST="$db_host" PGPORT="$db_port" PGDATABASE="$db_name" \
PGUSER="$DB_USERNAME" PGPASSWORD="$DB_PASSWORD" PGCONNECT_TIMEOUT=10 PGSSLMODE="$db_sslmode" \
  psql -X -v ON_ERROR_STOP=1 --single-transaction -f /app/bootstrap.sql

export DB_URL="jdbc:postgresql://$db_host:$db_port/$db_name$db_options"
export APP_CORS_ALLOWED_ORIGINS="${APP_CORS_ALLOWED_ORIGINS:-${RENDER_EXTERNAL_URL:-http://localhost:$port}}"
export SERVER_ADDRESS=127.0.0.1 SERVER_PORT=8080 SERVER_FORWARD_HEADERS_STRATEGY=framework
export SPRING_JPA_SHOW_SQL=false SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE=5

sed "s/__PORT__/$port/g" /app/nginx.conf.template > /tmp/kala-nginx.conf
nginx -t -c /tmp/kala-nginx.conf
# Keep cold starts on the free instance from competing with full JIT compilation.
java -Xmx220m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -jar /app/app.jar &
backend_pid=$!
nginx -c /tmp/kala-nginx.conf -g 'daemon off;' &
nginx_pid=$!

stop() {
  kill "$nginx_pid" "$backend_pid" 2>/dev/null || true
  wait "$nginx_pid" "$backend_pid" 2>/dev/null || true
}
trap stop EXIT
trap 'exit 143' TERM
trap 'exit 130' INT
wait -n "$backend_pid" "$nginx_pid"
