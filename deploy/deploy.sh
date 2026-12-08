#!/usr/bin/env bash
# Sobe uma versão nova do SafraLogic no servidor (/opt/safralogic), no molde do
# scripts/prod/deploy.sh do asbraer:
#   - jar e portal montados AQUI (o servidor não compila; vai o jar testado);
#   - pg_dump e cópia do api.jar e do portal atuais ANTES de trocar;
#   - portal extraído com rm -rf + tar (o mv quebraria o bind mount do Caddy);
#   - prova no fim: portal 200, API sem login 401, backend healthy.
#
# Uso (da raiz do safralogic-backend, com o frontend ao lado em FRONT_DIR):
#   deploy/deploy.sh            # backend + portal
#   deploy/deploy.sh backend    # só backend
#   deploy/deploy.sh portal     # só portal
#
# Conexão: alias "safralogic" do ~/.ssh/config (chave, sem senha).
# Reversão: o script imprime o comando com o jar e o portal guardados.
set -euo pipefail
export COPYFILE_DISABLE=1   # sem isso o tar do macOS leva os ._ e os xattr

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
: "${SSH_HOST:=safralogic}"
: "${REMOTE_DIR:=/opt/safralogic}"
: "${PUBLIC_URL:=https://189.12.111.93}"
: "${FRONT_DIR:=$ROOT/../safralogic-frontend-zarc}"
WHAT="${1:-all}"
STAMP="$(date +%Y%m%d_%H%M%S)"

step() { printf '\n==> %s\n' "$*"; }

if [[ "$WHAT" == all || "$WHAT" == backend ]]; then
  step "Jar (sem testes: rode ./mvnw test antes de subir)"
  (cd "$ROOT" && ./mvnw -q package -DskipTests)
  JAR="$(ls "$ROOT"/target/safralogic-backend-*.jar | grep -v plain | head -n 1)"
fi
if [[ "$WHAT" == all || "$WHAT" == portal ]]; then
  step "Portal (API pelo mesmo endereço, /api/v1)"
  (cd "$FRONT_DIR" && VITE_API_BASE_URL=/api/v1 npm run build >/dev/null)
  tar --no-xattrs -czf "/tmp/safralogic-front-$STAMP.tgz" -C "$FRONT_DIR/dist" .
fi

step "Backup no servidor (banco, jar e portal atuais)"
ssh "$SSH_HOST" "set -e; cd $REMOTE_DIR; mkdir -p backups
  docker compose exec -T postgres sh -c 'pg_dump -U \"\$POSTGRES_USER\" -Fc safralogic' > backups/db_$STAMP.dump
  cp api.jar backups/api_$STAMP.jar
  tar czf backups/frontend_$STAMP.tgz -C frontend .
  ls -la backups | tail -n 3"

if [[ "$WHAT" == all || "$WHAT" == backend ]]; then
  step "Backend"
  scp -q "$JAR" "$SSH_HOST:$REMOTE_DIR/api.jar"
  scp -q "$ROOT/deploy/Dockerfile.api" "$ROOT/deploy/docker-compose.yml" "$ROOT/deploy/Caddyfile" "$SSH_HOST:$REMOTE_DIR/"
  ssh "$SSH_HOST" "cd $REMOTE_DIR && docker compose build backend >/dev/null && docker compose up -d backend caddy"
  ssh "$SSH_HOST" "for i in \$(seq 1 60); do h=\$(docker inspect -f '{{.State.Health.Status}}' safralogic-backend-1); [ \"\$h\" = healthy ] && exit 0; [ \"\$h\" = unhealthy ] && break; sleep 5; done
    echo 'Backend não ficou healthy. Causa:'; docker logs safralogic-backend-1 2>&1 | grep -E 'ERROR|Caused by' | tail -n 15; exit 1"
fi

if [[ "$WHAT" == all || "$WHAT" == portal ]]; then
  step "Portal"
  scp -q "/tmp/safralogic-front-$STAMP.tgz" "$SSH_HOST:/tmp/front.tgz"
  ssh "$SSH_HOST" "cd $REMOTE_DIR && find frontend -mindepth 1 -delete && tar xzf /tmp/front.tgz -C frontend && rm /tmp/front.tgz"
fi

step "Prova no ar"
portal=$(curl -s -o /dev/null -w '%{http_code}' "$PUBLIC_URL/")
api=$(curl -s -o /dev/null -w '%{http_code}' "$PUBLIC_URL/api/v1/fields")
echo "portal: $portal (esperado 200) | API sem login: $api (esperado 401)"
if [[ "$portal" != 200 || "$api" != 401 ]]; then
  echo "FALHOU. Para voltar:"
  echo "  ssh $SSH_HOST 'cd $REMOTE_DIR && cp backups/api_$STAMP.jar api.jar && find frontend -mindepth 1 -delete && tar xzf backups/frontend_$STAMP.tgz -C frontend && docker compose build backend && docker compose up -d backend'"
  exit 1
fi
echo "OK. Falta a prova com login real: entre em $PUBLIC_URL e abra um talhão e o chat."
echo "Reversão desta subida: backups/api_$STAMP.jar e backups/frontend_$STAMP.tgz em $REMOTE_DIR."
