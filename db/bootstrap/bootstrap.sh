#!/usr/bin/env bash
# Cria ou atualiza os usuários do banco do SafraLogic (00_bootstrap.sql). Idempotente.
#
# As senhas vêm só do ambiente (DB_MIGRATOR_PASSWORD e DB_APP_PASSWORD), e o SQL as lê com \getenv:
# não ficam em arquivo versionado nem nos argumentos do processo. Precisa de superusuário e psql 15+.
#
#   DB_MIGRATOR_PASSWORD=... DB_APP_PASSWORD=... POSTGRES_PASSWORD=... ./db/bootstrap/bootstrap.sh
#
# Com o compose de desenvolvimento, sem psql na máquina:
#   docker exec -i -e DB_MIGRATOR_PASSWORD -e DB_APP_PASSWORD safralogic-postgres \
#     psql -U postgres -d safralogic < db/bootstrap/00_bootstrap.sql
set -euo pipefail

: "${DB_MIGRATOR_PASSWORD:?defina DB_MIGRATOR_PASSWORD}"
: "${DB_APP_PASSWORD:?defina DB_APP_PASSWORD}"
export DB_MIGRATOR_PASSWORD DB_APP_PASSWORD

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

PGPASSWORD="${POSTGRES_PASSWORD:-}" psql \
  --host "${POSTGRES_HOST:-localhost}" \
  --port "${POSTGRES_PORT:-5440}" \
  --username "${POSTGRES_USER:-postgres}" \
  --dbname "${POSTGRES_DB:-safralogic}" \
  --no-psqlrc --quiet --file "${DIR}/00_bootstrap.sql"
echo "Bootstrap aplicado em ${POSTGRES_DB:-safralogic}."
