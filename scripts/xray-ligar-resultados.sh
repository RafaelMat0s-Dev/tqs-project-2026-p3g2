#!/usr/bin/env bash
set +x
set +e

PAGINA="${XRAY_PAGINA:-100}"
LOTE=50
MAX_PAGINAS=40

aviso() {
  echo "::warning::Xray: ligação por título não aplicada ($1); os resultados seguem sem ela."
}

contar_cenarios() {
  jq '[.[] | (.elements // [])[] | select(.type == "scenario")] | length' "$1"
}

aplicar() {
  local cucumber="$1" mapa="$2" saida="$3" tmp
  tmp="$(mktemp)" || return 1
  if ! jq empty "$cucumber" 2>/dev/null || ! jq -e 'type == "object"' "$mapa" >/dev/null 2>&1; then
    rm -f "$tmp"
    return 1
  fi
  jq --slurpfile mapa "$mapa" '
    ($mapa[0]) as $m
    | map(
        if .elements then
          .elements |= map(
            if .type == "scenario"
               and ((.name | type) == "string")
               and (([(.tags // [])[] | .name | select(type == "string" and startswith("@TEST_"))] | length) == 0)
               and ($m[.name] != null)
            then .tags = ((.tags // []) + [{name: ("@TEST_" + $m[.name])}])
            else . end)
        else . end)' "$cucumber" > "$tmp"
  if [ $? -ne 0 ] || ! jq empty "$tmp" 2>/dev/null; then
    rm -f "$tmp"
    return 1
  fi
  local antes depois
  antes="$(contar_cenarios "$cucumber")"
  depois="$(contar_cenarios "$tmp")"
  if [ -z "$antes" ] || [ "$antes" != "$depois" ]; then
    rm -f "$tmp"
    return 1
  fi
  local ligados
  ligados="$(jq -n --slurpfile a "$cucumber" --slurpfile b "$tmp" '
    def sem: [.[] | (.elements // [])[] | select(.type == "scenario")
      | select(([(.tags // [])[] | .name | select(type == "string" and startswith("@TEST_"))] | length) == 0)] | length;
    ($a[0] | sem) - ($b[0] | sem)')"
  mv "$tmp" "$saida" || { rm -f "$tmp"; return 1; }
  echo "Xray: ${depois} cenários, ${ligados} ligados ao Test pelo título."
  return 0
}

consultar() {
  printf 'header = "Authorization: Bearer %s"\n' "$XRAY_TOKEN" |
    curl -sS --fail-with-body --max-time 60 -K - \
      -H "Content-Type: application/json" --data @"$1" "${XRAY_URL}/graphql"
}

pedir_pagina() {
  local jql="$1" inicio="$2" corpo="$3"
  jq -n --arg jql "$jql" --argjson inicio "$inicio" --argjson limite "$PAGINA" '
    {query: ("{ getTests(jql: " + ($jql | @json) + ", limit: " + ($limite | tostring) + ", start: " + ($inicio | tostring) + ") { total results { jira(fields: [\"key\",\"summary\"]) } } }")}' > "$corpo"
}

obter_tests() {
  local chaves="$1" lista="$2" tmpdir="$3" jql inicio total n pagina
  : > "$lista"
  while IFS= read -r lote; do
    [ -n "$lote" ] || continue
    jql="key in ($lote)"
    inicio=0
    total=1
    pagina=0
    while [ "$inicio" -lt "$total" ]; do
      pagina=$((pagina + 1))
      [ "$pagina" -le "$MAX_PAGINAS" ] || return 1
      pedir_pagina "$jql" "$inicio" "$tmpdir/corpo.json" || return 1
      consultar "$tmpdir/corpo.json" > "$tmpdir/resposta.json" 2>/dev/null || return 1
      jq -e '(.errors // [] | length) == 0 and (.data.getTests.results | type) == "array" and (.data.getTests.total | type) == "number"' \
        "$tmpdir/resposta.json" >/dev/null 2>&1 || return 1
      total="$(jq '.data.getTests.total' "$tmpdir/resposta.json")"
      n="$(jq '.data.getTests.results | length' "$tmpdir/resposta.json")"
      jq -c '.data.getTests.results[] | .jira | select(type == "object" and (.key | type) == "string" and (.summary | type) == "string") | {key, summary}' \
        "$tmpdir/resposta.json" >> "$lista" || return 1
      [ "$n" -gt 0 ] || break
      inicio=$((inicio + PAGINA))
    done
  done < <(jq -r --argjson lote "$LOTE" '
    (.updatedOrCreatedTests | map(.key) | map(select(type == "string" and test("^[A-Z][A-Z0-9]*-[0-9]+$"))) | unique) as $k
    | range(0; ($k | length); $lote) as $i
    | $k[$i:$i + $lote] | join(",")' "$chaves")
  return 0
}

mapa_por_titulo() {
  jq -s 'group_by(.summary) | map(select(length == 1) | {(.[0].summary): .[0].key}) | add // {}' "$1"
}

ligar() {
  local features="$1" cucumber="$2" saida="$3" tmpdir
  if [ "$cucumber" != "$saida" ]; then
    cp "$cucumber" "$saida" || { aviso "cópia do ficheiro"; return 0; }
  fi
  if [ -z "$XRAY_TOKEN" ] || [ -z "$XRAY_URL" ]; then
    aviso "token ou URL em falta"
    return 0
  fi
  if ! jq -e '(.updatedOrCreatedTests | type) == "array" and (.updatedOrCreatedTests | length) > 0' "$features" >/dev/null 2>&1; then
    aviso "resposta do import/feature sem updatedOrCreatedTests"
    return 0
  fi
  tmpdir="$(mktemp -d)" || { aviso "diretório temporário"; return 0; }
  if ! obter_tests "$features" "$tmpdir/tests.ndjson" "$tmpdir"; then
    aviso "consulta GraphQL"
    rm -rf "$tmpdir"
    return 0
  fi
  echo "Xray: $(wc -l < "$tmpdir/tests.ndjson" | tr -d ' ') Tests devolvidos pela consulta."
  if ! mapa_por_titulo "$tmpdir/tests.ndjson" > "$tmpdir/mapa.json" 2>/dev/null; then
    aviso "mapa título-chave"
    rm -rf "$tmpdir"
    return 0
  fi
  echo "Xray: $(jq 'length' "$tmpdir/mapa.json") títulos únicos no mapa."
  if ! aplicar "$cucumber" "$tmpdir/mapa.json" "$saida"; then
    aviso "transformação do cucumber.json"
  fi
  rm -rf "$tmpdir"
  return 0
}

uso() {
  echo "uso: $0 ligar <features.json> <cucumber.json> <saida.json>" >&2
  echo "     $0 aplicar <cucumber.json> <mapa.json> <saida.json>" >&2
}

case "$1" in
  ligar)
    [ $# -eq 4 ] || { uso; exit 0; }
    ligar "$2" "$3" "$4"
    exit 0
    ;;
  aplicar)
    [ $# -eq 4 ] || { uso; exit 2; }
    aplicar "$2" "$3" "$4"
    exit $?
    ;;
  *)
    uso
    exit 2
    ;;
esac
