#!/usr/bin/env bash
set -u

AQUI="$(cd "$(dirname "$0")" && pwd)"
SCRIPT="$AQUI/xray-ligar-resultados.sh"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
FALHAS=0
TOTAL=0

verificar() {
  TOTAL=$((TOTAL + 1))
  if [ "$2" = "$3" ]; then
    echo "ok   $1"
  else
    echo "FALHA $1: esperado [$3] obtido [$2]"
    FALHAS=$((FALHAS + 1))
  fi
}

mkdir -p "$TMP/bin"
cat > "$TMP/bin/curl" <<'STUB'
#!/usr/bin/env bash
cat > "$FAKE_DIR/stdin.txt"
echo "$*" >> "$FAKE_DIR/argv.txt"
corpo=""
while [ $# -gt 0 ]; do
  case "$1" in
    --data) corpo="${2#@}"; shift ;;
  esac
  shift
done
case "$FAKE_MODE" in
  invalido) echo 'isto nao e json' ;;
  falha) exit 22 ;;
  erros) echo '{"errors":[{"message":"x"}]}' ;;
  semtotal) echo '{"data":{"getTests":{"results":[]}}}' ;;
  paginas)
    inicio="$(jq -r '.query | capture("start: (?<s>[0-9]+)").s' "$corpo")"
    cat "$FAKE_DIR/pagina-$inicio.json"
    ;;
esac
STUB
chmod +x "$TMP/bin/curl"
export FAKE_DIR="$TMP"

cat > "$TMP/cucumber.json" <<'JSON'
[{"uri":"a.feature","id":"a","keyword":"Funcionalidade","name":"A","elements":[
{"id":"a;1","keyword":"Cenário","name":"A Marta reserva a B-17","type":"scenario","line":3,"tags":[{"name":"@REQ_SCRUM-1"},{"name":"@E6"}]},
{"id":"a;2","keyword":"Cenário","name":"A Helena não abre o painel","type":"scenario","line":9,"tags":[{"name":"@REQ_SCRUM-2"},{"name":"@TEST_SCRUM-50"}]},
{"id":"a;3","keyword":"Cenário","name":"Título repetido","type":"scenario","line":15,"tags":[{"name":"@E6"}]},
{"id":"a;4","keyword":"Cenário","name":"Sem Test no Xray","type":"scenario","line":21,"tags":[{"name":"@E6"}]},
{"id":"a;5","keyword":"Cenário","name":"A Sofia sem etiquetas","type":"scenario","line":27},
{"keyword":"Contexto","name":"","type":"background","line":2}
]}]
JSON

cat > "$TMP/mapa.json" <<'JSON'
{"A Marta reserva a B-17":"SCRUM-401","A Helena não abre o painel":"SCRUM-402","A Sofia sem etiquetas":"SCRUM-403"}
JSON

bash "$SCRIPT" aplicar "$TMP/cucumber.json" "$TMP/mapa.json" "$TMP/ligado.json" > /dev/null
verificar "aplicar termina com 0" "$?" "0"
verificar "aplicar acrescenta a etiqueta ao cenário sem etiqueta" \
  "$(jq -c '.[0].elements[0].tags | map(.name)' "$TMP/ligado.json")" '["@REQ_SCRUM-1","@E6","@TEST_SCRUM-401"]'
verificar "aplicar mantém a etiqueta que já existia" \
  "$(jq -c '.[0].elements[1].tags | map(.name)' "$TMP/ligado.json")" '["@REQ_SCRUM-2","@TEST_SCRUM-50"]'
verificar "aplicar deixa igual o cenário fora do mapa" \
  "$(jq -c '.[0].elements[3]' "$TMP/ligado.json")" "$(jq -c '.[0].elements[3]' "$TMP/cucumber.json")"
verificar "aplicar cria a lista de etiquetas em cenários sem etiquetas" \
  "$(jq -c '.[0].elements[4].tags' "$TMP/ligado.json")" '[{"name":"@TEST_SCRUM-403"}]'
verificar "aplicar não toca no contexto" \
  "$(jq -c '.[0].elements[5]' "$TMP/ligado.json")" "$(jq -c '.[0].elements[5]' "$TMP/cucumber.json")"
verificar "aplicar mantém o número de cenários" \
  "$(jq '[.[0].elements[] | select(.type == "scenario")] | length' "$TMP/ligado.json")" "5"

echo '{"x":' > "$TMP/mapa-mau.json"
cp "$TMP/cucumber.json" "$TMP/destino.json"
bash "$SCRIPT" aplicar "$TMP/cucumber.json" "$TMP/mapa-mau.json" "$TMP/destino.json" > /dev/null
verificar "aplicar com mapa inválido falha" "$?" "1"
verificar "aplicar com mapa inválido deixa o destino intacto" "$(cmp -s "$TMP/cucumber.json" "$TMP/destino.json"; echo $?)" "0"

cat > "$TMP/features.json" <<'JSON'
{"errors":[],"updatedOrCreatedTests":[{"id":"1","key":"SCRUM-401"},{"id":"2","key":"SCRUM-402"},{"id":"3","key":"SCRUM-403"},{"id":"4","key":"SCRUM-404"},{"id":"5","key":"SCRUM-405"}],"updatedOrCreatedPreconditions":[]}
JSON
jq -n '{data:{getTests:{total:5,results:[{jira:{key:"SCRUM-401",summary:"A Marta reserva a B-17"}},{jira:{key:"SCRUM-402",summary:"A Helena não abre o painel"}}]}}}' > "$TMP/pagina-0.json"
jq -n '{data:{getTests:{total:5,results:[{jira:{key:"SCRUM-403",summary:"A Sofia sem etiquetas"}},{jira:{key:"SCRUM-404",summary:"Título repetido"}}]}}}' > "$TMP/pagina-2.json"
jq -n '{data:{getTests:{total:5,results:[{jira:{key:"SCRUM-405",summary:"Título repetido"}}]}}}' > "$TMP/pagina-4.json"

executar() {
  rm -f "$TMP/argv.txt" "$TMP/stdin.txt" "$TMP/saida.json"
  PATH="$TMP/bin:$PATH" FAKE_MODE="$1" XRAY_PAGINA=2 XRAY_URL="https://exemplo.invalid/api/v2" XRAY_TOKEN="$2" \
    bash "$SCRIPT" ligar "${3:-$TMP/features.json}" "$TMP/cucumber.json" "$TMP/saida.json" > "$TMP/log.txt" 2>&1
  echo $?
}

verificar "ligar com respostas válidas termina com 0" "$(executar paginas segredo-de-teste)" "0"
verificar "ligar percorre as 3 páginas" "$(wc -l < "$TMP/argv.txt" | tr -d ' ')" "3"
verificar "ligar acrescenta a etiqueta pelo título" \
  "$(jq -c '.[0].elements[0].tags | map(.name)' "$TMP/saida.json")" '["@REQ_SCRUM-1","@E6","@TEST_SCRUM-401"]'
verificar "ligar não liga títulos repetidos" \
  "$(jq -c '.[0].elements[2].tags | map(.name)' "$TMP/saida.json")" '["@E6"]'
verificar "ligar mantém o número de cenários" \
  "$(jq '[.[0].elements[] | select(.type == "scenario")] | length' "$TMP/saida.json")" "5"
verificar "o token não vai na linha de comandos" "$(grep -c segredo-de-teste "$TMP/argv.txt")" "0"
verificar "o token vai pelo ficheiro de configuração do curl" "$(grep -c segredo-de-teste "$TMP/stdin.txt")" "1"
verificar "o log não mostra o token" "$(grep -c segredo-de-teste "$TMP/log.txt")" "0"

for modo in invalido falha erros semtotal; do
  verificar "fallback com resposta '$modo': termina com 0" "$(executar "$modo" segredo-de-teste)" "0"
  verificar "fallback com resposta '$modo': ficheiro original intacto" "$(cmp -s "$TMP/cucumber.json" "$TMP/saida.json"; echo $?)" "0"
  verificar "fallback com resposta '$modo': log sem o token" "$(grep -c segredo-de-teste "$TMP/log.txt")" "0"
done

verificar "fallback com token vazio: termina com 0" "$(executar paginas "")" "0"
verificar "fallback com token vazio: ficheiro original intacto" "$(cmp -s "$TMP/cucumber.json" "$TMP/saida.json"; echo $?)" "0"
verificar "fallback com token vazio: não chama o Xray" "$([ -e "$TMP/argv.txt" ]; echo $?)" "1"

echo '{"errors":[]}' > "$TMP/features-sem-campo.json"
verificar "fallback sem updatedOrCreatedTests: termina com 0" "$(executar paginas segredo-de-teste "$TMP/features-sem-campo.json")" "0"
verificar "fallback sem updatedOrCreatedTests: ficheiro original intacto" "$(cmp -s "$TMP/cucumber.json" "$TMP/saida.json"; echo $?)" "0"

echo 'lixo' > "$TMP/features-mau.json"
verificar "fallback com features.json inválido: termina com 0" "$(executar paginas segredo-de-teste "$TMP/features-mau.json")" "0"
verificar "fallback com features.json inválido: ficheiro original intacto" "$(cmp -s "$TMP/cucumber.json" "$TMP/saida.json"; echo $?)" "0"

echo "$((TOTAL - FALHAS))/$TOTAL verificações passaram"
[ "$FALHAS" -eq 0 ]
