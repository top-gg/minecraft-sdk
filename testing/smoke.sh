#!/usr/bin/env bash
# Usage: testing/smoke.sh <target>   (target = targets/<target>.env; SKIP_BUILD=1 reuses the last built jar)
set -euo pipefail
# Git Bash would otherwise rewrite container paths and request paths passed to docker.
export MSYS_NO_PATHCONV=1
# itzg chowns /data to UID:GID, so Linux passes the host ids or the next run cannot remove it.
# Git Bash's UID is a Windows number, so there the compose defaults of 1000 apply.
if [[ $OSTYPE == linux* ]]; then
  GID=$(id -g)
  export UID GID
fi

target=${1:?usage: smoke.sh <target>}
cd "$(dirname "$0")"
env_file=targets/$target.env
[[ -f $env_file ]] || { echo "unknown target: $target" >&2; exit 2; }
. "$env_file"
export TARGET=$target

data=run/$target/data
code=smoke-code-0123456789abcdefghijkl
client=907616700175613952
api=/api/v1
metrics="PATCH $api/projects/\d+/metrics 204 players_online players_max uptime_seconds tick_rate world_size_x"
# A paused server does not tick, so it reports no tick_rate.
paused_metrics="PATCH $api/projects/\d+/metrics 204 players_online players_max uptime_seconds world_size_x -tick_rate"
mark=0

# Reads the mock's request log from index argv[1]. A spec is "METHOD PATH STATUS field[=value]..."
# whose first three words are one regex; "a.b" names a nested field and a "-field" must be absent.
# Prints the index after the specs matched in order (the log length without specs); exits 1 while
# one is missing and 3 once a "!"-prefixed spec has matched.
CHECK=$(cat <<'PY'
import json, re, sys, urllib.parse, urllib.request

def lookup(body, key):
    for part in key.split("."):
        if not isinstance(body, dict) or part not in body:
            return False, None
        body = body[part]
    return True, body

def hit(request, spec):
    words = spec.split()
    if not re.fullmatch(" ".join(words[:3]), f"{request['method']} {request['path']} {request['status']}"):
        return False
    if request["headers"].get("content-type", "").startswith("application/json"):
        try:
            body = json.loads(request["body"])
        except ValueError:
            return False
        if not isinstance(body, dict):
            return False
    else:
        body = dict(urllib.parse.parse_qsl(request["body"]))
    for field in words[3:]:
        key, eq, value = field.partition("=")
        if key.startswith("-"):
            if lookup(body, key[1:])[0]:
                return False
        else:
            found, actual = lookup(body, key)
            if not found or eq and str(actual) != value:
                return False
    return True

requests = json.load(urllib.request.urlopen("http://127.0.0.1:8000/__requests"))
index, specs = int(sys.argv[1]), sys.argv[2:]
wanted = [s for s in specs if not s.startswith("!")]
if any(hit(r, s[1:]) for r in requests[index:] for s in specs if s.startswith("!")):
    sys.exit(3)
for spec in wanted:
    index = next((i + 1 for i in range(index, len(requests)) if hit(requests[i], spec)), None)
    if index is None:
        sys.exit(1)
print(index if wanted else len(requests))
PY
)

compose() { docker compose -p "topgg-${target//./-}" --env-file "$env_file" "$@"; }
rcon() { compose exec -T server rcon-cli "$@"; }
fail() { echo "$*" >&2; exit 1; }

# poll <seconds> <what> <command...>
poll() {
  local deadline=$((SECONDS + $1)) what=$2
  shift 2
  until "$@"; do
    (( SECONDS < deadline )) || fail "timed out waiting for $what"
    sleep 3
  done
}

ready() {
  [[ -n $(compose ps -q --status running server) ]] || fail "server container exited"
  rcon list >/dev/null 2>&1
}

# seen [spec...]: matches the specs from $mark on and moves $mark past them
seen() {
  local out rc=0
  out=$(compose exec -T mock python - "$mark" "$@" <<<"$CHECK") || rc=$?
  (( rc != 3 )) || fail "unexpected request after restart: $*"
  (( rc == 0 )) && mark=$out
}

vote_logged() { compose logs --no-log-prefix server | grep -F 'SmokeVoter voted on top.gg.' >/dev/null; }
paused_logged() { compose logs --no-log-prefix server | grep -F 'pausing' >/dev/null; }

finish() {
  local rc=$?
  if (( rc )); then
    compose logs --no-log-prefix --tail 80 server || true
    echo "FAIL $target"
  else
    echo "PASS $target"
  fi
  compose down -v >/dev/null 2>&1 || true
  exit "$rc"
}
trap finish EXIT

if [[ ${SKIP_BUILD:-} != 1 ]]; then
  # GRADLE_ARGS is intentionally split into separate -P arguments.
  read -ra gradle_args <<<"$GRADLE_ARGS"
  (cd .. && ./gradlew ":$MODULE:build" "${gradle_args[@]}")
fi
shopt -s nullglob
jars=(../$JAR_GLOB)
(( ${#jars[@]} )) || fail "no jar matches $JAR_GLOB"
jar=$(ls -t "${jars[@]}" | head -n 1)

rm -rf "run/$target"
mkdir -p "$data/$PLUGIN_DIR" "$data/$CONFIG_DIR"
cp "$jar" "$data/$PLUGIN_DIR/"
cp smoke-config.properties "$data/$CONFIG_DIR/config.properties"
# These JDKs have the HTTP header size limit, so the plugin allows a bind beyond loopback there.
webhook_host=127.0.0.1
if [[ $IMAGE_TAG =~ ^java(17|21|25)$ ]]; then
  webhook_host=0.0.0.0
  echo "webhook-host=$webhook_host" >>"$data/$CONFIG_DIR/config.properties"
fi

compose up -d
compose exec -T mock wget -q -O - --post-data= http://127.0.0.1:8000/__reset
echo "waiting for $TYPE $VERSION with $(basename "$jar")"
poll 1800 "the server to start" ready

rcon topgg auth "$code"
poll 180 "exchange, draft creation, address and metrics" seen \
  "POST $api/oauth2/token 200 grant_type=urn:topgg:params:oauth:grant-type:setup_code client_id=$client code=$code" \
  "POST $api/users/@me/projects 201 platform=minecraft type=game_server platform_id name" \
  "PATCH $api/projects/\d+ 204 additional_data.minecraft_server.host=play.example.com additional_data.minecraft_server.port=25570" \
  "$metrics"
[[ -f $data/$DATA_DIR/credentials.properties ]] || fail "no credentials.properties in $DATA_DIR"

if [[ $webhook_host == 0.0.0.0 ]]; then
  compose logs --no-log-prefix server | grep -F 'Receiving top.gg votes on 0.0.0.0:8080' >/dev/null ||
    fail "the webhook did not bind to 0.0.0.0"
fi

# The default bind is 127.0.0.1 and 0.0.0.0 includes loopback, so the signed vote is posted from
# inside the server container.
signed=$(compose exec -T mock wget -q -O - --header 'Content-Type: application/json' \
  --post-data '{"secret": "whs_smoke_secret"}' http://127.0.0.1:8000/__sign-vote) || fail "the mock could not sign a vote"
body=$(printf '%s' "$signed" | compose exec -T mock python -c 'import json, sys; sys.stdout.write(json.load(sys.stdin)["body"])')
signature=$(printf '%s' "$signed" | compose exec -T mock python -c 'import json, sys; sys.stdout.write(json.load(sys.stdin)["signature"])')
vote_status=$(printf '%s' "$body" | compose exec -T server curl -s -o /dev/null -w '%{http_code}' \
  -H 'content-type: application/json' -H "x-topgg-signature: $signature" --data-binary @- \
  http://127.0.0.1:8080/webhook) || true
[[ $vote_status == 204 ]] || fail "vote delivery returned ${vote_status:-an error}"
poll 60 "the vote log line" vote_logged

# No player ever joins, so the server has been empty since it started. Vanilla 1.21.2+ pauses an
# empty server after 60 s, and metrics must keep flowing while it is paused.
sleep 75
seen
# Only the vanilla-based 1.21.2+ targets (fabric-1.21.11, fabric-26.3, forge-26.3, neoforge-26.3) pause
# an empty server. Paper, Spigot and SpongeVanilla 26.3 logged no pause while empty for over two
# minutes, so they do not set EXPECT_PAUSE; their metrics are still checked after the same idle wait.
idle_metrics=$metrics
if [[ ${EXPECT_PAUSE:-} == 1 ]]; then
  pause_deadline=$((SECONDS + 120))
  until paused_logged; do
    (( SECONDS < pause_deadline )) || fail "server did not pause"
    sleep 3
  done
  # Marks past the pause line, so the metrics poll only counts reports sent while paused.
  seen
  idle_metrics=$paused_metrics
fi
interval=$(sed -n 's/^metrics-interval=//p' smoke-config.properties | tr -d '\r')
poll $((interval + 30)) "metrics after the idle wait" seen "$idle_metrics"

compose stop server
seen
compose start server
poll 600 "the server to restart" ready
poll 180 "a refresh and metrics after the restart" seen \
  "POST $api/oauth2/token 200 grant_type=refresh_token client_id=$client refresh_token" \
  "$metrics" \
  "!POST $api/oauth2/token \d+ grant_type=urn:topgg:params:oauth:grant-type:setup_code"

rcon topgg unlink
poll 60 "the revoke" seen "POST $api/oauth2/revoke 200 token token_type_hint=refresh_token client_id=$client"
