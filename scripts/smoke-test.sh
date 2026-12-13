#!/usr/bin/env bash
#
# Smoke test della demo SupplierOps.
#
# Verifica, senza dipendere da un URL pubblico specifico:
#   1. /actuator/health risponde 200 con status UP;
#   2. /v3/api-docs risponde 200 (springdoc attivo);
#   3. il login restituisce un access token;
#   4. una chiamata protetta (/auth/me) risponde 200;
#   5. i KPI per fornitore rispondono 200.
#
# Uso (nessun segreto nel repository; URL, utente e password sono obbligatori):
#   bash scripts/smoke-test.sh https://supplierops-demo.onrender.com \
#       buyer@demo.supplierops.example 'Demo-Password-2026!'
#
# Oppure da variabili d'ambiente:
#   BASE_URL=... DEMO_EMAIL=... DEMO_PASSWORD=... bash scripts/smoke-test.sh
#
# Lo script non stampa mai il token né la password.

set -euo pipefail

BASE_URL="${1:-${BASE_URL:-}}"
EMAIL="${2:-${DEMO_EMAIL:-}}"
PASSWORD="${3:-${DEMO_PASSWORD:-}}"

if [ -z "$BASE_URL" ] || [ -z "$EMAIL" ] || [ -z "$PASSWORD" ]; then
    echo "uso: $0 <base-url> <email> <password>" >&2
    echo "oppure: BASE_URL=... DEMO_EMAIL=... DEMO_PASSWORD=... $0" >&2
    exit 2
fi

BASE_URL="${BASE_URL%/}"
echo "Smoke test su $BASE_URL"

health="$(curl -sS -f "$BASE_URL/actuator/health")"
if ! printf '%s' "$health" | grep -q '"status":"UP"'; then
    echo "health non UP: $health" >&2
    exit 1
fi
echo "  health: OK (UP)"

curl -sS -f -o /dev/null "$BASE_URL/v3/api-docs"
echo "  api-docs: OK (HTTP 200)"

# Le credenziali demo non contengono virgolette o backslash: il corpo JSON è
# costruito direttamente. Con credenziali arbitrarie usare il valore JSON-escaped.
login="$(curl -sS -f -H 'Content-Type: application/json' \
    -d "{\"email\":\"$EMAIL\",\"password\":\"$PASSWORD\"}" \
    "$BASE_URL/api/v1/auth/login")"
token="$(printf '%s' "$login" | sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p')"
if [ -z "$token" ]; then
    echo "login senza accessToken" >&2
    exit 1
fi
echo "  login: OK"

me="$(curl -sS -f -H "Authorization: Bearer $token" "$BASE_URL/api/v1/auth/me")"
if ! printf '%s' "$me" | grep -q '"email"'; then
    echo "auth/me senza email" >&2
    exit 1
fi
echo "  chiamata protetta: OK"

curl -sS -f -o /dev/null -H "Authorization: Bearer $token" \
    "$BASE_URL/api/v1/reports/suppliers?page=0&size=5&sort=supplierName,asc"
echo "  KPI: OK"

echo "Smoke test superato."
