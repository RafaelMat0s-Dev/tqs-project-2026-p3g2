#!/bin/sh
cd "$(dirname "$0")" || exit 1
pict reserva.pict /o:2 | tr '\t' ',' > reserva-casos.csv
