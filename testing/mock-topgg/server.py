"""In-memory mock of the top.gg OAuth and developer API endpoints the plugin uses, plus test hooks.

Test hooks: GET /__requests lists the recorded API requests, POST /__reset clears all state and
POST /__sign-vote {secret, user_name?, query?} returns a signed vote.create as {body, signature} without sending it.
"""
import hashlib
import hmac
import ipaddress
import json
import random
import re
import secrets
import threading
import time
import urllib.parse
from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

CLIENT_ID = "907616700175613952"
SETUP_CODE_GRANT = "urn:topgg:params:oauth:grant-type:setup_code"
SCOPE = "user.projects.write project.information.write project.metrics.write"
EXPIRES_IN = 90
PROJECT_FIELDS = {"platform", "type", "platform_id", "name"}
INT_METRICS = ("players_online", "players_max", "uptime_seconds", "world_size_x", "world_size_y")
FLOAT_METRICS = ("tick_rate", "tick_duration_avg")
HOSTNAME = re.compile(r"(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z](?:[a-z0-9-]{0,61}[a-z0-9])?", re.I)
NO_STORE = [("Cache-Control", "no-store")]


class State:
    def __init__(self):
        self.requests = []
        self.used_codes = set()
        self.access = {}  # access token -> {"grant", "expires"}
        self.refresh = {}  # refresh token -> {"grant", "used"}
        self.projects = {}  # platform_id -> project response body


lock = threading.Lock()
state = State()


def snowflake():
    return str(random.randrange(10**18, 2**63))


def reply(status, body=None, ctype="application/json", headers=()):
    return status, body, ctype, list(headers)


def oauth_error(status, error, description=None, headers=()):
    body = {"error": error}
    if description:
        body["error_description"] = description
    return reply(status, body, headers=headers)


def problem(status, code, title, detail, headers=()):
    return reply(status, {"title": title, "detail": detail, "code": code}, "application/problem+json", headers)


def invalid(detail):
    return problem(422, "INVALID_PARAMETERS", "Invalid parameters", detail)


def reject_constant(name):
    raise ValueError(name)


def json_object(headers, body):
    if headers.get_content_type() != "application/json":
        return None, problem(415, "UNSUPPORTED_MEDIA_TYPE", "Unsupported media type", "Content-Type must be application/json")
    try:
        data = json.loads(body, parse_constant=reject_constant)
    except ValueError:
        data = None
    if not isinstance(data, dict):
        return None, invalid("Body must be a JSON object")
    return data, None


def authorize(headers, scope):
    auth = headers.get("Authorization", "")
    entry = state.access.get(auth[7:]) if auth.startswith("Bearer ") else None
    if not entry or entry["expires"] < time.time() or entry["grant"]["revoked"]:
        return None, problem(401, "UNAUTHORIZED", "Unauthorized", "Missing, invalid or expired access token",
                             [("WWW-Authenticate", 'Bearer realm="topgg"')])
    if scope not in entry["grant"]["scope"].split():
        return None, problem(403, "INSUFFICIENT_SCOPE", "Forbidden", f"Access token lacks the {scope} scope")
    return entry["grant"], None


def bound_project(grant, project_id):
    project = grant["project"]
    if not project or project["id"] != project_id:
        return problem(404, "PROJECT_NOT_FOUND", "Project not found", f"Project {project_id} not found")
    return None


def token(headers, body):
    if headers.get_content_type() != "application/x-www-form-urlencoded":
        return oauth_error(400, "invalid_request", "Content-Type must be application/x-www-form-urlencoded")
    form = dict(urllib.parse.parse_qsl(body.decode("utf-8", "replace")))
    grant_type = form.get("grant_type")
    if not grant_type:
        return oauth_error(400, "invalid_request", "grant_type is required")
    if grant_type not in (SETUP_CODE_GRANT, "refresh_token"):
        return oauth_error(400, "unsupported_grant_type")
    if form.get("client_id") != CLIENT_ID:
        return oauth_error(401, "invalid_client", headers=[("WWW-Authenticate", 'Basic realm="topgg-oauth"')])

    if grant_type == SETUP_CODE_GRANT:
        code = form.get("code")
        if not code:
            return oauth_error(400, "invalid_request", "code is required")
        if code in state.used_codes or code.startswith("expired"):
            return oauth_error(400, "invalid_grant")
        state.used_codes.add(code)
        grant = {"scope": SCOPE, "project": None, "revoked": False}
    else:
        refresh_token = form.get("refresh_token")
        if not refresh_token:
            return oauth_error(400, "invalid_request", "refresh_token is required")
        entry = state.refresh.get(refresh_token)
        if not entry or entry["grant"]["revoked"]:
            return oauth_error(400, "invalid_grant")
        if entry["used"]:
            entry["grant"]["revoked"] = True  # replaying a rotated refresh token kills the whole grant
            return oauth_error(400, "invalid_grant")
        entry["used"] = True
        grant = entry["grant"]

    access_token, refresh_token = "mock_at_" + secrets.token_urlsafe(24), "mock_rt_" + secrets.token_urlsafe(24)
    state.access[access_token] = {"grant": grant, "expires": time.time() + EXPIRES_IN}
    state.refresh[refresh_token] = {"grant": grant, "used": False}
    return reply(200, {"access_token": access_token, "token_type": "Bearer", "expires_in": EXPIRES_IN,
                       "refresh_token": refresh_token, "scope": grant["scope"]}, headers=NO_STORE)


def revoke(headers, body):
    if headers.get_content_type() != "application/x-www-form-urlencoded":
        return oauth_error(400, "invalid_request", "Content-Type must be application/x-www-form-urlencoded")
    form = dict(urllib.parse.parse_qsl(body.decode("utf-8", "replace")))
    if form.get("client_id") != CLIENT_ID:
        return oauth_error(401, "invalid_client", headers=[("WWW-Authenticate", 'Basic realm="topgg-oauth"')])
    token_value = form.get("token")
    if not token_value:
        return oauth_error(400, "invalid_request", "token is required")
    entry = state.refresh.get(token_value) or state.access.get(token_value)
    if entry:
        entry["grant"]["revoked"] = True
    return reply(200)


def create_project(headers, body):
    grant, error = authorize(headers, "user.projects.write")
    if error:
        return error
    data, error = json_object(headers, body)
    if error:
        return error
    unknown = set(data) - PROJECT_FIELDS
    if unknown:
        return invalid("Unknown fields: " + ", ".join(sorted(unknown)))
    if data.get("platform") != "minecraft":
        return invalid("platform must be minecraft")
    if data.get("type") != "game_server":
        return invalid("type must be game_server")
    for field in ("platform_id", "name"):
        value = data.get(field)
        if not isinstance(value, str) or not 1 <= len(value) <= 100:
            return invalid(f"{field} must be a string of 1 to 100 characters")

    owned = state.projects.get(data["platform_id"])
    if owned is not None:
        if grant["project"] is owned:
            return reply(200, owned)
        return problem(409, "PROJECT_ALREADY_LISTED", "Project already listed",
                       "A project with this platform_id is already listed")
    if grant["project"]:
        return problem(409, "SETUP_GRANT_ALREADY_BOUND", "Setup grant already bound",
                       "This setup grant already created a project")
    project = {"id": snowflake(), "platform_id": data["platform_id"], "name": data["name"], "platform": "minecraft",
               "type": "game_server", "headline": "", "review_status": "draft"}
    state.projects[project["platform_id"]] = project
    grant["project"] = project
    return reply(201, project)


def public_host(host):
    if not isinstance(host, str):
        return False
    try:
        return ipaddress.ip_address(host).is_global
    except ValueError:
        return HOSTNAME.fullmatch(host) is not None


def update_project(headers, body, project_id):
    grant, error = authorize(headers, "project.information.write")
    if error:
        return error
    error = bound_project(grant, project_id)
    if error:
        return error
    data, error = json_object(headers, body)
    if error:
        return error
    data = data.get("additional_data")
    data = data.get("minecraft_server") if isinstance(data, dict) else None
    if not isinstance(data, dict):
        return invalid("Provide additional_data.minecraft_server")
    if "host" in data and not public_host(data["host"]):
        return invalid("host must be a public hostname or IP address without a port")
    if "port" in data and not (type(data["port"]) is int and 1 <= data["port"] <= 65535):
        return invalid("port must be an integer between 1 and 65535")
    return reply(204)


def update_metrics(headers, body, project_id):
    grant, error = authorize(headers, "project.metrics.write")
    if error:
        return error
    error = bound_project(grant, project_id)
    if error:
        return error
    data, error = json_object(headers, body)
    if error:
        return error
    metrics = {k: data[k] for k in INT_METRICS + FLOAT_METRICS if k in data}
    if not metrics:
        return invalid("Provide at least one metric")
    for key, value in metrics.items():
        allowed = (int,) if key in INT_METRICS else (int, float)
        if type(value) not in allowed or value < 0:
            return invalid(f"{key} must be a non-negative {'integer' if key in INT_METRICS else 'number'}")
    if "players_online" in metrics and "players_max" in metrics and metrics["players_online"] > metrics["players_max"]:
        return invalid("players_online must not exceed players_max")
    return reply(204)


def route(method, path, headers, body):
    global state
    if (method, path) == ("GET", "/__requests"):
        return reply(200, list(state.requests))
    if (method, path) == ("POST", "/__reset"):
        state = State()
        return reply(204)
    if (method, path) == ("POST", "/api/v1/oauth2/token"):
        return token(headers, body)
    if (method, path) == ("POST", "/api/v1/oauth2/revoke"):
        return revoke(headers, body)
    if (method, path) == ("POST", "/api/v1/users/@me/projects"):
        return create_project(headers, body)
    match = re.fullmatch(r"/api/v1/projects/([^/]+)(/metrics)?", path)
    if method == "PATCH" and match:
        return (update_metrics if match[2] else update_project)(headers, body, match[1])
    return problem(404, "NOT_FOUND", "Not found", f"No route for {method} {path}")


def sign_vote(body):
    try:
        request = json.loads(body)
        secret = request["secret"]
    except (ValueError, KeyError, TypeError):
        return reply(400, {"error": "secret is required"})
    with lock:
        project = next(reversed(state.projects.values()), None) or {"id": snowflake(), "platform_id": "unlinked"}
    now = datetime.now(timezone.utc)
    payload = {"type": "vote.create", "data": {
        "id": snowflake(),
        "weight": 1,
        "created_at": now.isoformat(timespec="milliseconds"),
        "expires_at": (now + timedelta(hours=12)).isoformat(timespec="milliseconds"),
        "project": {"id": project["id"], "type": "game_server", "platform": "minecraft",
                    "platform_id": project["platform_id"]},
        "query": request.get("query") or {},
        "user": {"id": snowflake(), "platform_id": snowflake(), "name": request.get("user_name") or "SmokeVoter",
                 "avatar_url": "https://cdn.discordapp.com/embed/avatars/0.png"},
    }}
    raw = json.dumps(payload).encode()
    timestamp = str(int(time.time()))
    signature = hmac.new(secret.encode(), timestamp.encode() + b"." + raw, hashlib.sha256).hexdigest()
    return reply(200, {"body": raw.decode(), "signature": f"t={timestamp},v1={signature}"})


class Handler(BaseHTTPRequestHandler):
    # HTTP/1.0 closes after each reply without "Connection: close", so a pooling client that never retries
    # (retryOnConnectionFailure(false)) would send its next request into the dead socket.
    protocol_version = "HTTP/1.1"

    def dispatch(self):
        body = self.rfile.read(int(self.headers.get("Content-Length") or 0))
        path = urllib.parse.urlsplit(self.path).path
        if (self.command, path) == ("POST", "/__sign-vote"):
            status, data, ctype, headers = sign_vote(body)
        else:
            with lock:
                status, data, ctype, headers = route(self.command, path, self.headers, body)
                if not path.startswith("/__"):
                    state.requests.append({"method": self.command, "path": self.path, "status": status,
                                           "headers": {k.lower(): v for k, v in self.headers.items()},
                                           "body": body.decode("utf-8", "replace")})
        self.send_response(status)
        for name, value in headers:
            self.send_header(name, value)
        payload = b"" if data is None else json.dumps(data).encode()
        if data is not None:
            self.send_header("Content-Type", ctype)
        if status != 204:
            self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)

    do_GET = do_POST = do_PATCH = do_PUT = do_DELETE = dispatch

    def log_message(self, format, *args):
        print(f"{self.address_string()} {format % args}", flush=True)


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", 8000), Handler).serve_forever()
