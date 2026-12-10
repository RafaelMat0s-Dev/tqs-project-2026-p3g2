#!/bin/sh
set -eu
dir="$(cd "$(dirname "$0")/../../backend/src/test/resources/pict" && pwd)"
csv="$dir/reserva-casos.csv"
generated="$(mktemp)"
trap 'rm -f "$generated" "$csv.new"' EXIT
pict "$dir/reserva.pict" /o:2 | tr '\t' ',' > "$generated"
awk -F, -v OFS=, '
NR == FNR { if (FNR > 1) { known[$1 "," $2 "," $3 "," $4 "," $5] = $6 "," $7 } next }
FNR == 1 { print $0, "Expected,Offered"; next }
{ print $0, ($0 in known ? known[$0] : ",") }
' "$csv" "$generated" > "$csv.new"
mv "$csv.new" "$csv"
