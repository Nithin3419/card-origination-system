#!/usr/bin/env bash
# End-to-end API checks against a RUNNING server (start the app first).
#   Usage:  bash qa/api-tests.sh
#   Other server:  BASE_URL=http://localhost:8081 bash qa/api-tests.sh
# Needs only bash and curl. Exit code is 0 when every check passes.

# ---- Adjust these four lines if the real endpoints / field names differ ----------------------
BASE_URL="${BASE_URL:-http://localhost:8081}"
APPLY_PATH="${APPLY_PATH:-/api/applications}"
DEFAULT_ACTIVATE_PATH='/api/cards/{cardId}/activate'               # {cardId} is replaced
ACTIVATE_PATH="${ACTIVATE_PATH:-$DEFAULT_ACTIVATE_PATH}"
UNKNOWN_CARD_ID="${UNKNOWN_CARD_ID:-999999999}"
# JSON field names used below: applicantName, email, nationalId, annualIncome, creditScore, pin
# Response fields read back:   status, cardTier, creditLimit, cardId
# -----------------------------------------------------------------------------------------------

TMP=$(mktemp)
trap 'rm -f "$TMP"' EXIT
PASS=0
FAIL=0
STATUS=""
BODY=""
RUN_ID=$(date +%s)   # 10 digits, so every run uses fresh national IDs
SEQ=0

# new_national_id -> sets NID (a global, so the counter survives; $(...) would lose it)
new_national_id() { SEQ=$((SEQ + 1)); NID=$(printf '%s%02d' "$RUN_ID" "$SEQ"); }

# call METHOD PATH [JSON]   -> sets STATUS and BODY (an empty JSON string still sends a JSON content type)
call() {
  local method=$1 path=$2
  local args=(-s -g -o "$TMP" -w '%{http_code}' -X "$method" "$BASE_URL$path")
  if [[ $# -ge 3 ]]; then args+=(-H 'Content-Type: application/json' --data "$3"); fi
  STATUS=$(curl "${args[@]}")
  BODY=$(cat "$TMP")
}

# check LABEL EXPECTED_STATUS [TEXT_THAT_MUST_APPEAR_IN_BODY ...]
check() {
  local label=$1 expected=$2 ok=1
  shift 2
  [[ "$STATUS" == "$expected" ]] || ok=0
  for needle in "$@"; do [[ "$BODY" == *"$needle"* ]] || ok=0; done
  if (( ok )); then
    echo "PASS  $label"; PASS=$((PASS + 1))
  else
    echo "FAIL  $label  (wanted $expected ${*:-}; got $STATUS $BODY)"; FAIL=$((FAIL + 1))
  fi
}

# app_json INCOME SCORE NATIONAL_ID [EMAIL]
app_json() {
  printf '{"applicantName":"QA Tester","email":"%s","nationalId":"%s","annualIncome":%s,"creditScore":%s}' \
    "${4:-qa.tester@example.com}" "$3" "$1" "$2"
}

# apply INCOME SCORE  -> submits an application with a fresh national ID (kept in LAST_NID)
apply() { new_national_id; LAST_NID=$NID; call POST "$APPLY_PATH" "$(app_json "$1" "$2" "$LAST_NID")"; }

# json_field NAME -> value of a simple top-level field from BODY (string or number)
json_field() {
  echo "$BODY" | grep -o "\"$1\"[[:space:]]*:[[:space:]]*\"\{0,1\}[^\",}]*" | head -1 \
    | sed 's/^[^:]*:[[:space:]]*"\{0,1\}//'
}

activate() { call POST "${ACTIVATE_PATH//\{cardId\}/$1}" "$2"; }   # activate CARD_ID JSON

echo "== Credit decision rules =="
apply 90000 750; check "90000 / 750 -> APPROVED PREMIUM 10000" 201 APPROVED PREMIUM 10000
apply 50000 700; check "50000 / 700 -> APPROVED STANDARD 3000" 201 APPROVED STANDARD 3000
APPROVED_NID=$LAST_NID
apply 79999 750; check "income 79999 -> STANDARD 3000" 201 APPROVED STANDARD 3000
apply 80000 750; check "income 80000 -> PREMIUM 10000" 201 APPROVED PREMIUM 10000
apply 50000 599; check "score 599 -> REJECTED" 201 REJECTED
apply 50000 600; check "score 600 -> APPROVED STANDARD 3000" 201 APPROVED STANDARD 3000
apply 19999 700; check "income 19999 -> REJECTED" 201 REJECTED
apply 0 700;     check "income 0 -> REJECTED (not a validation error)" 201 REJECTED

echo "== Validation errors (400) =="
apply 50000 299; check "score 299 -> 400" 400 '"status":400'
apply 50000 851; check "score 851 -> 400" 400 '"status":400'
new_national_id
call POST "$APPLY_PATH" "$(app_json 50000 700 "$NID" not-an-email)"
check "bad email -> 400" 400 '"status":400' email
apply -1 700;    check "income -1 -> 400" 400 '"status":400'
call POST "$APPLY_PATH" '{"email":';  check "malformed JSON -> 400" 400 '"status":400'
call POST "$APPLY_PATH" '';           check "empty body -> 400" 400 '"status":400'

echo "== Duplicate application (409) =="
call POST "$APPLY_PATH" "$(app_json 50000 700 "$APPROVED_NID")"
check "same nationalId after APPROVED -> 409" 409 '"status":409' Conflict

echo "== Card activation =="
apply 50000 700; CARD_A=$(json_field cardId)
apply 50000 700; CARD_B=$(json_field cardId)
apply 50000 700; CARD_C=$(json_field cardId)
if [[ -z "$CARD_A" || -z "$CARD_B" || -z "$CARD_C" ]]; then
  echo "FAIL  could not read cardId from the application response - adjust json_field/field name"
  FAIL=$((FAIL + 1))
else
  activate "$CARD_A" '{"pin":"1234"}';  check "PIN 1234 -> 200" 200
  activate "$CARD_B" '{"pin":"0123"}';  check "PIN 0123 (leading zero) -> 200" 200
  activate "$CARD_C" '{"pin":"12"}';    check "PIN 12 -> 400" 400 '"status":400'
  activate "$CARD_C" '{"pin":"12345"}'; check "PIN 12345 -> 400" 400 '"status":400'
  activate "$CARD_C" '{"pin":"abcd"}';  check "PIN abcd -> 400" 400 '"status":400'
  activate "$CARD_C" '{}';              check "PIN missing -> 400" 400 '"status":400'
  activate "$CARD_A" '{"pin":"1234"}';  check "activate an already active card -> 409" 409 '"status":409'
fi
activate "$UNKNOWN_CARD_ID" '{"pin":"1234"}'; check "unknown cardId -> 404" 404 '"status":404' "Not Found"

echo
echo "Result: $PASS passed, $FAIL failed"
[[ $FAIL -eq 0 ]]