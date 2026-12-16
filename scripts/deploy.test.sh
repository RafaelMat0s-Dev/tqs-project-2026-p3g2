#!/usr/bin/env bash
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

instalar_config() {
  umask 077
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

instalar_config newer
instalar_config newest
verificar "snapshot continua a ser a configuração instalada" "$(cat "$DEPLOY_DIR/previous/docker-compose.yml") $(cat "$DEPLOY_DIR/previous/sha")" "compose-old v1"
FAIL_TAG=v3 "$TMP/scripts/deploy.sh" v3 > /dev/null 2>&1
verificar "rollback depois de um CD falhado repõe a configuração da versão instalada" "$(tail -1 "$TMP/ups.log")" "v1 compose-old broker-old 0"

chmod 000 "$DEPLOY_DIR/previous/infra"
FAIL_TAG=v3b "$TMP/scripts/deploy.sh" v3b > /dev/null 2>&1
chmod 700 "$DEPLOY_DIR/previous/infra"
verificar "cópia falhada no rollback não arranca a versão anterior" "$(tail -1 "$TMP/ups.log" | cut -d' ' -f1)" v3b

rm -rf "$DEPLOY_DIR/previous"
FAIL_TAG=v3 "$TMP/scripts/deploy.sh" v3 > /dev/null 2>&1
verificar "sem cópia da configuração não há rollback às cegas" "$(tail -1 "$TMP/ups.log" | cut -d' ' -f1)" v3

(
  FALHAS=0
  export DEPLOY_DIR="$TMP/vm/staging" OVERLAYS="docker-compose.prod.yml docker-compose.staging.yml" PROJECT=marazul-staging
  mkdir -p "$DEPLOY_DIR/infra/mosquitto"
  touch "$DEPLOY_DIR/docker-compose.prod.yml"
  instalar_staging() {
    [ -f "$DEPLOY_DIR/docker-compose.yml" ] && "$TMP/scripts/snapshot-config.sh"
    echo "compose-$1" > "$DEPLOY_DIR/docker-compose.yml"
    echo "staging-$1" > "$DEPLOY_DIR/docker-compose.staging.yml"
    echo "broker-$1" > "$DEPLOY_DIR/infra/mosquitto/mosquitto.conf"
    echo "MQTT_BACKEND_PASSWORD='x'" > "$DEPLOY_DIR/.env"
  }
  instalar_staging old
  "$TMP/scripts/deploy.sh" s1 --reset > /dev/null 2>&1
  instalar_staging new
  FAIL_TAG=s2 "$TMP/scripts/deploy.sh" s2 --reset > /dev/null 2>&1
  verificar "staging: deploy falhado devolve erro" "$?" 1
  verificar "staging: rollback arrancou s1" "$(tail -1 "$TMP/vm/ups.log" | cut -d' ' -f1-3)" "s1 compose-old broker-old"
  verificar "staging: rollback repõe o docker-compose.staging.yml" "$(cat "$DEPLOY_DIR/docker-compose.staging.yml")" staging-old
  verificar "staging: a produção não foi tocada" "$(cat "$TMP/vm/deployed-sha")" v1
  exit "$FALHAS"
)
FALHAS=$((FALHAS + $?))

python3 -c 'import sys, yaml
steps = yaml.safe_load(open(sys.argv[1]))["jobs"]["deploy"]["steps"]
print(next(s["run"] for s in steps if s.get("name") == "Check secrets and write .env"))' "$AQUI/../.github/workflows/cd.yml" > "$TMP/secrets-step.sh"
forte="abcdefghijklmnopqrstuvwxyz0123456789"
passo() {
  DB_PASSWORD=a CODE_PEPPER=$forte JWT_SECRET=$forte MARAZUL_SECURITY_JWT_SECRET=$forte \
    MARAZUL_SECURITY_BOOTSTRAP_ADMIN_EMAIL=a@b MARAZUL_SECURITY_BOOTSTRAP_ADMIN_PASSWORD=$forte GRAFANA_ADMIN_PASSWORD=$forte \
    MQTT_BACKEND_PASSWORD=$1 MQTT_SIMULATOR_PASSWORD=$2 EVENT=workflow_dispatch bash "$TMP/secrets-step.sh" 2>&1
}
rm -f "$DEPLOY_DIR/.env"
saida="$(passo "$forte" "$forte")"
verificar "passwords MQTT iguais são recusadas" "$?" 1
verificar "o erro diz os nomes e não o valor" "$(grep -c "$forte" <<< "$saida")/$(grep -c 'MQTT_BACKEND_PASSWORD and MQTT_SIMULATOR_PASSWORD must be different' <<< "$saida")" "0/1"
verificar "passwords MQTT iguais não escrevem o .env" "$([ -e "$DEPLOY_DIR/.env" ] && echo escrito || echo intacto)" intacto
mkdir -p "$DEPLOY_DIR/scripts"; touch "$DEPLOY_DIR/scripts/deploy.sh"; chmod +x "$DEPLOY_DIR/scripts/deploy.sh"
passo "${forte}1" "${forte}2" > /dev/null
verificar "passwords MQTT diferentes passam" "$?" 0

python3 -c 'import sys, yaml
steps = yaml.safe_load(open(sys.argv[1]))["jobs"]["deploy-staging"]["steps"]
print(next(s["run"] for s in steps if s.get("name") == "Check secrets and write .env"))' "$AQUI/../.github/workflows/staging.yml" > "$TMP/staging-secrets-step.sh"
rm -f "$DEPLOY_DIR/.env"
saida="$(DB_PASSWORD=a CODE_PEPPER=$forte JWT_SECRET=$forte MARAZUL_SECURITY_JWT_SECRET=$forte \
  MARAZUL_SECURITY_BOOTSTRAP_ADMIN_EMAIL=a@b MARAZUL_SECURITY_BOOTSTRAP_ADMIN_PASSWORD=$forte \
  MQTT_BACKEND_PASSWORD=$forte MQTT_SIMULATOR_PASSWORD=$forte bash "$TMP/staging-secrets-step.sh" 2>&1)"
verificar "staging: passwords MQTT iguais são recusadas" "$?" 1
verificar "staging: o erro diz os nomes e não o valor" "$(grep -c "$forte" <<< "$saida")/$(grep -c 'MQTT_BACKEND_PASSWORD and MQTT_SIMULATOR_PASSWORD must be different' <<< "$saida")" "0/1"
saida="$(DB_PASSWORD=a CODE_PEPPER=$forte JWT_SECRET=$forte MARAZUL_SECURITY_JWT_SECRET=$forte \
  MARAZUL_SECURITY_BOOTSTRAP_ADMIN_EMAIL=a@b MARAZUL_SECURITY_BOOTSTRAP_ADMIN_PASSWORD=$forte bash "$TMP/staging-secrets-step.sh" 2>&1)"
verificar "staging: sem passwords MQTT o deploy recusa" "$?/$(grep -c 'Secret MQTT_BACKEND_PASSWORD is empty' <<< "$saida")" "1/1"

saida="$(DB_PASSWORD=a CODE_PEPPER=$forte JWT_SECRET=$forte MARAZUL_SECURITY_JWT_SECRET=$forte \
  MARAZUL_SECURITY_BOOTSTRAP_ADMIN_EMAIL=a@b MARAZUL_SECURITY_BOOTSTRAP_ADMIN_PASSWORD=curta \
  MQTT_BACKEND_PASSWORD="${forte}1" MQTT_SIMULATOR_PASSWORD="${forte}2" bash "$TMP/staging-secrets-step.sh" 2>&1)"
verificar "staging: password do admin com menos de 12 caracteres é recusada" "$?/$(grep -c 'MARAZUL_SECURITY_BOOTSTRAP_ADMIN_PASSWORD must have at least 12 characters' <<< "$saida")" "1/1"

[ "$FALHAS" -eq 0 ] || { echo "$FALHAS falha(s)"; exit 1; }
