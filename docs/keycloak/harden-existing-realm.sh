#!/usr/bin/env sh
# Aplica a um realm do Keycloak QUE JÁ EXISTE o que o keycloak/realm-export.json traz para realm novo:
#   1. papel manage-users (realm-management) na conta de serviço do cliente da aplicação, que é como o
#      backend entra na API de administração;
#   2. proteção de força bruta no login (bloqueio temporário, nunca permanente);
#   3. política de senha (8 caracteres, diferente do usuário e do e-mail);
#   4. senha direta desligada no admin-cli, cliente público que qualquer usuário do realm poderia usar
#      para obter token sem passar pelo /api/v1/auth/login do backend.
#
# O Keycloak só importa o realm-export.json quando o realm ainda não existe; por isso este roteiro.
# Pode rodar mais de uma vez: cada passo grava o mesmo estado.
#
# Uso (com a stack local de pé):   sh docs/keycloak/harden-existing-realm.sh
# A senha do administrador não passa por este arquivo nem pela linha de comando: o kcadm a lê da
# variável que o próprio contêiner do Keycloak já tem.
#
# Desfazer:
#   kcadm.sh remove-roles -r <realm> --uusername service-account-<client> --cclientid realm-management --rolename manage-users
#   kcadm.sh update realms/<realm> -s bruteForceProtected=false -s 'passwordPolicy='
#   kcadm.sh update clients/<id do admin-cli> -r <realm> -s directAccessGrantsEnabled=true
set -eu

CONTAINER="${KEYCLOAK_CONTAINER:-safralogic-keycloak}"
REALM="${KEYCLOAK_REALM:-safralogic-realm}"
CLIENT="${KEYCLOAK_CLIENT_ID:-safralogic-client}"

docker exec -e REALM="$REALM" -e CLIENT="$CLIENT" "$CONTAINER" sh -eu -c '
  KCADM=/opt/keycloak/bin/kcadm.sh
  export KC_CLI_PASSWORD="$KC_BOOTSTRAP_ADMIN_PASSWORD"
  $KCADM config credentials --server http://localhost:8080 --realm master \
      --user "$KC_BOOTSTRAP_ADMIN_USERNAME" >/dev/null

  $KCADM add-roles -r "$REALM" --uusername "service-account-$CLIENT" \
      --cclientid realm-management --rolename manage-users

  $KCADM update "realms/$REALM" \
      -s bruteForceProtected=true -s permanentLockout=false \
      -s failureFactor=10 -s waitIncrementSeconds=60 -s maxFailureWaitSeconds=900 \
      -s "passwordPolicy=length(8) and notUsername(undefined) and notEmail(undefined)"

  ADMIN_CLI_ID=$($KCADM get clients -r "$REALM" -q clientId=admin-cli --fields id --format csv --noquotes)
  $KCADM update "clients/$ADMIN_CLI_ID" -r "$REALM" -s directAccessGrantsEnabled=false

  echo "Papéis da conta de serviço em realm-management:"
  $KCADM get-roles -r "$REALM" --uusername "service-account-$CLIENT" --cclientid realm-management --fields name
  echo "admin-cli:"
  $KCADM get "clients/$ADMIN_CLI_ID" -r "$REALM" --fields clientId,directAccessGrantsEnabled
  echo "Realm:"
  $KCADM get "realms/$REALM" --fields bruteForceProtected,failureFactor,waitIncrementSeconds,maxFailureWaitSeconds,passwordPolicy
'
