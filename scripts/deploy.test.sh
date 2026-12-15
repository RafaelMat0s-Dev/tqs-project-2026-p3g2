#!/usr/bin/env bash
# Deploy bem-sucedido e deploy falhado com rollback, com um `docker` falso: não toca em contentores nem volumes.
set -u

AQUI="$(cd "$(dirname "$0")" && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
FALHAS=0

verificar() {
  if [ "$2" = "$3" ]; then echo "ok   $1"; else echo "FALHA $1: esperado [$3] obtido [$2]"; FALHAS=$((FALHAS + 1)); fi
}

export DEPLOY_DIR="$TMP/vm"
mkdir -p "$TMP/bin" "$TMP/scripts" "$DEPLOY_DIR/infra/mosquitto"
cp "$AQUI/deploy.sh" "$AQUI/snapshot-config.sh" "$TMP/scripts/"
printf '#!/usr/bin/env bash\nexit 0\n' > "$TMP/scripts/smoke.sh"
chmod +x "$TMP/scripts/smoke.sh"

# Regista, em cada `up`, a versão e a configuração que o compose veria; falha se IMAGE_TAG == FAIL_TAG
cat > "$TMP/bin/docker" <<'STUB'
#!/usr/bin/env bash
case " $* " in
  *" up "*)
    echo "$IMAGE_TAG $(cat "$DEPLOY_DIR/docker-compose.yml") $(cat "$DEPLOY_DIR/infra/mosquitto/mosquitto.conf") $(grep -c MQTT "$DEPLOY_DIR/.env")" >> "$DEPLOY_DIR/../ups.log"
    [ "$IMAGE_TAG" != "${FAIL_TAG:-}" ] ;;
esac
STUB
chmod +x "$TMP/bin/docker"
export PATH="$TMP/bin:$PATH"

instalar_config() { # $1 = geração (old|new); como o passo do CD: snapshot e depois substituir
  umask 077 # o CD escreve o .env com umask 077
  [ -f "$DEPLOY_DIR/docker-compose.yml" ] && "$TMP/scripts/snapshot-config.sh"
  echo "compose-$1" > "$DEPLOY_DIR/docker-compose.yml"
  echo "broker-$1" > "$DEPLOY_DIR/infra/mosquitto/mosquitto.conf"
  if [ "$1" = new ]; then echo "MQTT_BACKEND_PASSWORD='x'" > "$DEPLOY_DIR/.env"; else echo "DB_PASSWORD='x'" > "$DEPLOY_DIR/.env"; fi
}

touch "$DEPLOY_DIR/docker-compose.prod.yml"
instalar_config old
"$TMP/scripts/deploy.sh" v1 > /dev/null 2>&1
verificar "deploy bem-sucedido guarda a versão" "$(cat "$DEPLOY_DIR/deployed-sha")" v1

instalar_config new
FAIL_TAG=v2 "$TMP/scripts/deploy.sh" v2 > /dev/null 2>&1
verificar "deploy falhado devolve erro" "$?" 1
verificar "deployed-sha continua na versão anterior" "$(cat "$DEPLOY_DIR/deployed-sha")" v1
verificar "v2 arrancou com a configuração nova" "$(grep '^v2 ' "$TMP/ups.log")" "v2 compose-new broker-new 1"
verificar "rollback arrancou v1 com a configuração antiga" "$(tail -1 "$TMP/ups.log")" "v1 compose-old broker-old 0"
verificar ".env restaurado sem as passwords MQTT" "$(grep -c MQTT "$DEPLOY_DIR/.env")" 0
verificar "cópia dos segredos só para o dono" "$(stat -c %a "$DEPLOY_DIR/previous" "$DEPLOY_DIR/previous/.env" | tr '\n' ' ')" "700 600 "

rm -rf "$DEPLOY_DIR/previous"
FAIL_TAG=v3 "$TMP/scripts/deploy.sh" v3 > /dev/null 2>&1
verificar "sem cópia da configuração não há rollback às cegas" "$(tail -1 "$TMP/ups.log" | cut -d' ' -f1)" v3

[ "$FALHAS" -eq 0 ]
