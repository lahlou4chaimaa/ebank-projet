#!/usr/bin/env bash
# Démonstration "l'API interdit..." : à lancer quand tous les services tournent.
KC=http://localhost:8180/realms/ebank/protocol/openid-connect/token
GW=http://localhost:5555
tok() { curl -s -d client_id=ebank-angular -d grant_type=password -d "username=$1" -d "password=$2" $KC \
        | python3 -c "import sys,json;print(json.load(sys.stdin)['access_token'])"; }
code() { curl -s -o /dev/null -w "%{http_code}" "$@"; }

C1=$(tok client1 client1); C2=$(tok client2 client2); ADV=$(tok conseiller1 conseiller1)
H() { echo "-H Authorization:Bearer\ $1"; }

echo "1) client1 dépose une demande (attendu 201)"
RESP=$(curl -s -X POST $GW/CREDIT-SERVICE/credits -H "Authorization: Bearer $C1" -H 'Content-Type: application/json' -d '{"amount":50000,"durationMonths":24}')
echo "$RESP"; ID=$(echo "$RESP" | python3 -c "import sys,json;print(json.load(sys.stdin)['id'])")

echo -n "2) client2 consulte la demande de client1 (attendu 403) : "; code $GW/CREDIT-SERVICE/credits/$ID -H "Authorization: Bearer $C2"; echo
echo -n "3) client2 accède au tableau de bord (attendu 403)      : "; code $GW/ANALYTICS-SERVICE/analytics/accounts -H "Authorization: Bearer $C2"; echo
echo -n "4) client2 tente de prendre une décision (attendu 403)  : "; code -X PUT $GW/CREDIT-SERVICE/credits/$ID/decision -H "Authorization: Bearer $C2" -H 'Content-Type: application/json' -d '{"accepted":true}'; echo
echo -n "5) sans token (attendu 401)                             : "; code $GW/CREDIT-SERVICE/credits/me; echo
echo -n "6) conseiller accepte la demande (attendu 200)          : "; code -X PUT $GW/CREDIT-SERVICE/credits/$ID/decision -H "Authorization: Bearer $ADV" -H 'Content-Type: application/json' -d '{"accepted":true,"reason":"Dossier complet"}'; echo
echo -n "7) conseiller re-décide la même demande (attendu 409)   : "; code -X PUT $GW/CREDIT-SERVICE/credits/$ID/decision -H "Authorization: Bearer $ADV" -H 'Content-Type: application/json' -d '{"accepted":false,"reason":"x"}'; echo
echo -n "8) appel direct de /mcp via le gateway (attendu 403)    : "; code -X POST $GW/CREDIT-SERVICE/mcp; echo
