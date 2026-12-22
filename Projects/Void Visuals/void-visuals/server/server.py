#!/usr/bin/env python3
"""Dune Client cosmetics server.

A small self-hosted backend that lets Dune Client players see each other's cosmetics, characters
and emotes on any Minecraft server. It stores one JSON "look" per player UUID and relays emotes.

Only Python 3.9+ standard library. Run:  python3 server.py   (see README.md for options)

What a client sends: its own UUID, its look (cosmetic/character ids and their style numbers), the
emote it plays, and the UUIDs of players it wants looks for. Nothing else is stored.
"""

import json
import os
import queue
import re
import secrets
import sqlite3
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

VERSION = "1"
HOST = os.environ.get("VV_HOST", "0.0.0.0")
# Hosting services such as Render choose the port themselves and pass it as PORT.
PORT = int(os.environ.get("VV_PORT") or os.environ.get("PORT") or "8787")
# "1" behind a proxy or hosting service: players are told apart by the address the proxy reports. Leave it off
# when players connect directly, because then anyone could claim any address.
BEHIND_PROXY = os.environ.get("VV_PROXY", "0") == "1"
DB_PATH = os.environ.get("VV_DB", "vv-cosmetics.db")
# "mojang": a player proves they own their UUID with the same Mojang session check servers use.
# "none": anyone may set any UUID's look (only for testing or offline-mode friends).
AUTH = os.environ.get("VV_AUTH", "mojang").lower()
MAX_LOOK_BYTES = int(os.environ.get("VV_MAX_LOOK_BYTES", "16384"))
MAX_IDS = 200
TOKEN_TTL = 24 * 3600
CHALLENGE_TTL = 60
EVENT_KEEPALIVE = 15
MAX_EVENT_CLIENTS = int(os.environ.get("VV_MAX_EVENT_CLIENTS", "500"))
MOJANG_PROFILE = "https://sessionserver.mojang.com/session/minecraft/profile/{}"
MOJANG_HAS_JOINED = "https://sessionserver.mojang.com/session/minecraft/hasJoined?{}"

UUID_RE = re.compile(r"^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
EMOTE_RE = re.compile(r"^[A-Z_]{1,16}$")


def log(msg):
    print(time.strftime("[%H:%M:%S] ") + msg, flush=True)


def norm_uuid(value):
    """Lower-case dashed UUID, or None when the value is not one."""
    if not isinstance(value, str):
        return None
    v = value.strip().lower()
    if len(v) == 32 and re.fullmatch(r"[0-9a-f]{32}", v):
        v = "%s-%s-%s-%s-%s" % (v[:8], v[8:12], v[12:16], v[16:20], v[20:])
    return v if UUID_RE.match(v) else None


class Store:
    """Looks in SQLite. One connection guarded by a lock: writes are rare and small."""

    def __init__(self, path):
        self.lock = threading.Lock()
        self.db = sqlite3.connect(path, check_same_thread=False)
        self.db.execute("CREATE TABLE IF NOT EXISTS looks (uuid TEXT PRIMARY KEY, look TEXT NOT NULL, updated INTEGER NOT NULL)")
        self.db.commit()

    def get_many(self, ids):
        if not ids:
            return {}
        marks = ",".join("?" * len(ids))
        with self.lock:
            rows = self.db.execute("SELECT uuid, look, updated FROM looks WHERE uuid IN (%s)" % marks, ids).fetchall()
        return {u: {"look": json.loads(l), "updated": t} for u, l, t in rows}

    def put(self, uuid, look_text):
        now = int(time.time() * 1000)
        with self.lock:
            self.db.execute("INSERT INTO looks(uuid, look, updated) VALUES(?,?,?) "
                            "ON CONFLICT(uuid) DO UPDATE SET look=excluded.look, updated=excluded.updated",
                            (uuid, look_text, now))
            self.db.commit()
        return now

    def delete(self, uuid):
        with self.lock:
            self.db.execute("DELETE FROM looks WHERE uuid=?", (uuid,))
            self.db.commit()

    def count(self):
        with self.lock:
            return self.db.execute("SELECT COUNT(*) FROM looks").fetchone()[0]


class Hub:
    """Server-sent events: every connected client gets every event and keeps the ones it needs."""

    def __init__(self):
        self.lock = threading.Lock()
        self.clients = set()

    def join(self):
        q = queue.Queue(maxsize=256)
        with self.lock:
            if len(self.clients) >= MAX_EVENT_CLIENTS:
                return None
            self.clients.add(q)
        return q

    def leave(self, q):
        with self.lock:
            self.clients.discard(q)

    def publish(self, event):
        data = json.dumps(event, separators=(",", ":"))
        with self.lock:
            clients = list(self.clients)
        for q in clients:
            try:
                q.put_nowait(data)
            except queue.Full:
                pass  # A stuck client misses events rather than holding everyone up.


class Auth:
    def __init__(self):
        self.lock = threading.Lock()
        self.challenges = {}  # uuid -> (serverId, expires)
        self.tokens = {}  # token -> (uuid, expires)

    def challenge(self, uuid):
        server_id = secrets.token_hex(16)
        with self.lock:
            self._prune()
            self.challenges[uuid] = (server_id, time.time() + CHALLENGE_TTL)
        return server_id

    def verify(self, uuid, server_id):
        with self.lock:
            entry = self.challenges.pop(uuid, None)
        if AUTH != "none":
            if entry is None or entry[1] < time.time() or not secrets.compare_digest(entry[0], server_id or ""):
                return None
            if not mojang_has_joined(uuid, server_id):
                return None
        token = secrets.token_urlsafe(32)
        with self.lock:
            self.tokens[token] = (uuid, time.time() + TOKEN_TTL)
        return token

    def uuid_for(self, header):
        if not header or not header.startswith("Bearer "):
            return None
        with self.lock:
            entry = self.tokens.get(header[7:].strip())
        if entry is None or entry[1] < time.time():
            return None
        return entry[0]

    def _prune(self):
        now = time.time()
        for k in [k for k, v in self.challenges.items() if v[1] < now]:
            del self.challenges[k]
        for k in [k for k, v in self.tokens.items() if v[1] < now]:
            del self.tokens[k]


def mojang_has_joined(uuid, server_id):
    """True when Mojang confirms this UUID's owner just joined `server_id` (the vanilla server check)."""
    try:
        # The client only sends its UUID; the current name comes from Mojang.
        with urllib.request.urlopen(MOJANG_PROFILE.format(uuid.replace("-", "")), timeout=8) as r:
            name = json.load(r).get("name")
        if not name:
            return False
        query = urllib.parse.urlencode({"username": name, "serverId": server_id})
        with urllib.request.urlopen(MOJANG_HAS_JOINED.format(query), timeout=8) as r:
            if r.status != 200:
                return False
            body = json.load(r)
        return norm_uuid(body.get("id")) == uuid
    except (urllib.error.URLError, ValueError, OSError) as e:
        log("mojang check failed: %s" % e)
        return False


class RateLimit:
    def __init__(self, per_second, burst):
        self.lock = threading.Lock()
        self.rate = per_second
        self.burst = burst
        self.buckets = {}

    def allow(self, key):
        now = time.time()
        with self.lock:
            tokens, last = self.buckets.get(key, (self.burst, now))
            tokens = min(self.burst, tokens + (now - last) * self.rate)
            if tokens < 1:
                self.buckets[key] = (tokens, now)
                return False
            self.buckets[key] = (tokens - 1, now)
            if len(self.buckets) > 10000:
                self.buckets.clear()
            return True


STORE = None
HUB = Hub()
AUTHS = Auth()
READ_LIMIT = RateLimit(per_second=5, burst=20)
WRITE_LIMIT = RateLimit(per_second=0.5, burst=4)
EMOTE_LIMIT = RateLimit(per_second=1, burst=3)


def valid_look(look):
    """A look is a small JSON object; the client checks every id and number when it draws it."""
    if not isinstance(look, dict):
        return False
    allowed = {"v", "character", "characterPrefs", "equipped", "styles"}
    if any(k not in allowed for k in look):
        return False
    if "equipped" in look and not isinstance(look["equipped"], dict):
        return False
    if "styles" in look and not isinstance(look["styles"], dict):
        return False
    if "character" in look and look["character"] is not None and not isinstance(look["character"], str):
        return False
    return True


class Handler(BaseHTTPRequestHandler):
    server_version = "VoidVisualsCosmetics/" + VERSION
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        pass  # Quiet: no per-request logs (they would hold IPs and UUIDs).

    # ------------------------------------------------------------------ helpers

    def send_json(self, status, obj):
        body = json.dumps(obj, separators=(",", ":")).encode()
        unread = int(self.headers.get("Content-Length") or 0) > 0 and not getattr(self, "body_read", False)
        self.send_response(status)
        if unread:
            # A request body we did not read would be parsed as the next request: close instead.
            self.close_connection = True
            self.send_header("Connection", "close")
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def read_json(self, limit):
        length = int(self.headers.get("Content-Length") or 0)
        if length <= 0 or length > limit:
            return None, length > limit
        self.body_read = True
        try:
            return json.loads(self.rfile.read(length)), False
        except ValueError:
            return None, False

    def client_key(self):
        if BEHIND_PROXY:
            forwarded = self.headers.get("X-Forwarded-For", "").split(",")[0].strip()
            if forwarded:
                return forwarded[:64]
        return self.client_address[0]

    # ------------------------------------------------------------------ routes

    def do_GET(self):
        self.body_read = False
        url = urllib.parse.urlsplit(self.path)
        if url.path == "/v1/health":
            return self.send_json(200, {"ok": True, "version": VERSION, "auth": AUTH})
        if url.path == "/v1/looks":
            if not READ_LIMIT.allow(self.client_key()):
                return self.send_json(429, {"error": "slow down"})
            raw = urllib.parse.parse_qs(url.query).get("ids", [""])[0]
            ids = [u for u in (norm_uuid(x) for x in raw.split(",")[:MAX_IDS]) if u]
            return self.send_json(200, {"looks": STORE.get_many(sorted(set(ids)))})
        if url.path == "/v1/events":
            return self.events()
        self.send_json(404, {"error": "not found"})

    def do_POST(self):
        self.body_read = False
        path = urllib.parse.urlsplit(self.path).path
        if path == "/v1/auth/challenge":
            body, _ = self.read_json(512)
            uuid = norm_uuid((body or {}).get("uuid"))
            if not uuid:
                return self.send_json(400, {"error": "uuid required"})
            if not WRITE_LIMIT.allow("auth:" + self.client_key()):
                return self.send_json(429, {"error": "slow down"})
            return self.send_json(200, {"serverId": AUTHS.challenge(uuid), "auth": AUTH})
        if path == "/v1/auth/verify":
            body, _ = self.read_json(512)
            body = body or {}
            uuid = norm_uuid(body.get("uuid"))
            if not uuid:
                return self.send_json(400, {"error": "uuid required"})
            token = AUTHS.verify(uuid, body.get("serverId"))
            if token is None:
                return self.send_json(403, {"error": "could not verify this account with Mojang"})
            return self.send_json(200, {"token": token, "expiresIn": TOKEN_TTL})
        if path == "/v1/emote":
            uuid = AUTHS.uuid_for(self.headers.get("Authorization"))
            if not uuid:
                return self.send_json(401, {"error": "sign in first"})
            body, _ = self.read_json(256)
            emote = (body or {}).get("emote")
            if emote is not None and (not isinstance(emote, str) or not EMOTE_RE.match(emote)):
                return self.send_json(400, {"error": "bad emote"})
            if not EMOTE_LIMIT.allow(uuid):
                return self.send_json(429, {"error": "slow down"})
            HUB.publish({"type": "emote", "uuid": uuid, "emote": emote})
            return self.send_json(200, {"ok": True})
        self.send_json(404, {"error": "not found"})

    def do_PUT(self):
        self.body_read = False
        if urllib.parse.urlsplit(self.path).path != "/v1/look":
            return self.send_json(404, {"error": "not found"})
        uuid = AUTHS.uuid_for(self.headers.get("Authorization"))
        if not uuid:
            return self.send_json(401, {"error": "sign in first"})
        if not WRITE_LIMIT.allow(uuid):
            return self.send_json(429, {"error": "slow down"})
        look, too_big = self.read_json(MAX_LOOK_BYTES)
        if too_big:
            return self.send_json(413, {"error": "look too large"})
        if not valid_look(look):
            return self.send_json(400, {"error": "bad look"})
        updated = STORE.put(uuid, json.dumps(look, separators=(",", ":")))
        HUB.publish({"type": "look", "uuid": uuid, "updated": updated})
        self.send_json(200, {"ok": True, "updated": updated})

    def do_DELETE(self):
        self.body_read = False
        if urllib.parse.urlsplit(self.path).path != "/v1/look":
            return self.send_json(404, {"error": "not found"})
        uuid = AUTHS.uuid_for(self.headers.get("Authorization"))
        if not uuid:
            return self.send_json(401, {"error": "sign in first"})
        STORE.delete(uuid)
        HUB.publish({"type": "look", "uuid": uuid, "updated": int(time.time() * 1000)})
        self.send_json(200, {"ok": True})

    def events(self):
        q = HUB.join()
        if q is None:
            return self.send_json(503, {"error": "too many listeners"})
        try:
            self.send_response(200)
            self.send_header("Content-Type", "text/event-stream")
            self.send_header("Cache-Control", "no-store, no-transform")
            self.send_header("X-Accel-Buffering", "no")
            self.send_header("Connection", "close")
            self.end_headers()
            self.wfile.write(b": hello\n\n")
            self.wfile.flush()
            while True:
                try:
                    data = q.get(timeout=EVENT_KEEPALIVE)
                    self.wfile.write(b"data: " + data.encode() + b"\n\n")
                except queue.Empty:
                    self.wfile.write(b": ping\n\n")
                self.wfile.flush()
        except (BrokenPipeError, ConnectionResetError, TimeoutError, OSError):
            pass
        finally:
            HUB.leave(q)
            self.close_connection = True


class Server(ThreadingHTTPServer):
    daemon_threads = True
    allow_reuse_address = True

    def handle_error(self, request, client_address):
        pass  # Dropped connections are normal (clients come and go); no tracebacks.


def main():
    global STORE
    STORE = Store(DB_PATH)
    if AUTH not in ("mojang", "none"):
        raise SystemExit("VV_AUTH must be 'mojang' or 'none'")
    httpd = Server((HOST, PORT), Handler)
    log("Dune Client cosmetics server v%s on %s:%d (auth: %s, %d looks stored)"
        % (VERSION, HOST, PORT, AUTH, STORE.count()))
    if AUTH == "none":
        log("WARNING: auth is off, anyone can change any player's look")
    try:
        httpd.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        httpd.server_close()


if __name__ == "__main__":
    main()
