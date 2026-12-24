#!/usr/bin/env python3
"""One-time keys for the mod: a private page to make them, and an address where the mod redeems them. See README.md."""
import base64
import html
import json
import os
import re
import secrets
import socket
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlsplit

from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey

STORE = urlsplit(os.environ["KEYS_STORE"])                     # redis://host:6379
ADMIN = os.environ["KEYS_ADMIN"]                               # the secret part of the private page's address
SIGN = Ed25519PrivateKey.from_private_bytes(base64.b64decode(os.environ["KEYS_SIGN"]))
assert len(ADMIN) >= 20

KEY = re.compile(r"[A-Z0-9][A-Z0-9 _-]{4,38}[A-Z0-9]")
RULE = "Keys need 6 to 40 letters or numbers. Spaces, - and _ are fine in between."
LETTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"                    # nothing that looks like something else
KEYS, REVOKED = "lock:keys", "lock:revoked"                    # key -> "" or {id, player, name, day}; ids and players taken back
MASTER = "lock:master"                                         # player -> {id, player, name, day}, for the God key

# One step, so that two people with the same key at the same moment can't both get in.
CLAIM = """local v = redis.call('HGET', KEYS[1], ARGV[1])
if v == false then return 'none' end
if v == '' then redis.call('HSET', KEYS[1], ARGV[1], ARGV[2]) return ARGV[2] end
return v"""
# A key that someone uses but the store has lost is put back as used.
HEAL = "if (redis.call('HGET', KEYS[1], ARGV[1]) or '') == '' then redis.call('HSET', KEYS[1], ARGV[1], ARGV[2]) end return 1"

TRIES, WINDOW = 10, 600
wrong = {}


def store(*args):
    """Sends one command to the store and returns its answer."""
    with socket.create_connection((STORE.hostname, STORE.port or 6379), timeout=8) as s, s.makefile("rb") as f:
        parts = [str(a).encode() for a in args]
        s.sendall(b"*%d\r\n" % len(parts) + b"".join(b"$%d\r\n%s\r\n" % (len(p), p) for p in parts))

        def answer():
            line = f.readline().rstrip()
            kind, rest = line[:1], line[1:]
            if kind == b":":
                return int(rest)
            if kind == b"$":
                return None if int(rest) < 0 else f.read(int(rest) + 2)[:-2].decode()
            if kind == b"*":
                return [answer() for _ in range(int(rest))]
            if kind == b"+":
                return rest.decode()
            raise OSError("store: " + line.decode(errors="replace"))
        return answer()


def clean(key):
    key = " ".join(str(key).upper().split())
    return key if KEY.fullmatch(key) else None


def licence(key, info):
    """What the mod keeps. Signed, so it can't be made up, and it works without this server."""
    body = base64.urlsafe_b64encode(json.dumps({"key": key, **info}, separators=(",", ":")).encode())
    return (body + b"." + base64.urlsafe_b64encode(SIGN.sign(body))).decode()


def read_licence(text):
    body, _, sign = str(text).encode().partition(b".")
    SIGN.public_key().verify(base64.urlsafe_b64decode(sign), body)
    return json.loads(base64.urlsafe_b64decode(body))


# The God key works for everybody, any number of times. Only in Render's settings; without it there is none.
GOD = clean(os.environ.get("KEYS_GOD", ""))


def activate(ask):
    key, player, name = clean(ask.get("key")), str(ask.get("player")), str(ask.get("name"))
    if not re.fullmatch(r"[0-9a-f]{32}", player) or not re.fullmatch(r"\w{1,16}", name, re.ASCII):
        return 400, {"error": "Something is wrong with your Minecraft account"}
    if not key:
        return 404, {"error": "This key doesn't exist"}
    mine = {"id": secrets.token_hex(8), "player": player, "name": name, "day": time.strftime("%Y-%m-%d")}
    if GOD and secrets.compare_digest(key, GOD):
        if store("SISMEMBER", REVOKED, player):
            return 403, {"error": "You were locked out"}
        store("HSETNX", MASTER, player, json.dumps(mine))
        return 200, {"licence": licence("", json.loads(store("HGET", MASTER, player)))}
    found = store("EVAL", CLAIM, 1, KEYS, key, json.dumps(mine))
    if found == "none":
        return 404, {"error": "This key doesn't exist"}
    found = json.loads(found)
    if found["player"] != player:
        return 409, {"error": "Someone already used this key"}
    return 200, {"licence": licence(key, found)}


def check(ask):
    try:
        info = read_licence(ask.get("licence"))
    except Exception:
        return 400, {"error": "Not a licence"}
    if store("SISMEMBER", REVOKED, info["id"]):
        return 200, {"ok": False}
    data = json.dumps({k: info[k] for k in ("id", "player", "name", "day")})
    if info["key"]:
        store("EVAL", HEAL, 1, KEYS, info["key"], data)
    else:
        store("HSETNX", MASTER, info["player"], data)
    return 200, {"ok": True}


def all_keys():
    flat = store("HGETALL", KEYS)
    return {k: json.loads(v) if v else None for k, v in zip(flat[::2], flat[1::2])}


def change(form):
    """Carries out a button of the private page and returns what to say about it."""
    what = form.get("do", "")
    if what == "add":
        lines = [line for line in form.get("keys", "").splitlines() if line.strip()][:500]
        good = [k for k in map(clean, lines) if k]
        added = sum(store("HSETNX", KEYS, k, "") for k in good)
        text = f"{added} key{'s' * (added != 1)} added."
        if len(good) - added:
            text += f" {len(good) - added} already existed."
        if len(lines) - len(good):
            text += f" {len(lines) - len(good)} didn't work. {RULE}"
        return text
    if what == "random":
        n = max(1, min(100, int(form.get("count") or 1)))
        for _ in range(n):
            store("HSETNX", KEYS, "-".join("".join(secrets.choice(LETTERS) for _ in range(4)) for _ in range(3)), "")
        return f"{n} key{'s' * (n != 1)} made."
    if what == "delete":
        key = clean(form.get("key", ""))
        old = store("HGET", KEYS, key) if key else None
        if old is None:
            return "That key is already gone."
        if old:
            store("SADD", REVOKED, json.loads(old)["id"])
        store("HDEL", KEYS, key)
        return f"{key} is deleted." + (" That player gets locked out." if old else "")
    if what == "lockout":
        player = form.get("player", "")
        old = store("HGET", MASTER, player)
        if not old:
            return "That player is already gone."
        store("SADD", REVOKED, json.loads(old)["id"], player)
        store("HDEL", MASTER, player)
        return f"{json.loads(old)['name']} is locked out and can't use the God key again. A normal key still works."
    if what == "restore":
        for key, info in json.loads(form.get("copy", "{}")).items():
            if clean(key) == key and (info is None or set(info) == {"id", "player", "name", "day"}):
                store("HSETNX", KEYS, key, json.dumps(info) if info else "")
        return "The keys are back."
    return "Nothing happened."


STYLE = """body{margin:0;background:#14110b;color:#f6f0e2;font:16px system-ui,sans-serif}main{max-width:720px;margin:auto;padding:24px 16px}
h1{font-size:26px}h2{font-size:18px;margin:28px 0 8px}p,small{color:#b9ad94}form{margin:0}
textarea,input{box-sizing:border-box;font:16px ui-monospace,monospace;background:#1f1a11;color:inherit;border:1px solid #4a4029;border-radius:10px;padding:10px}
textarea{width:100%;height:96px}input{width:80px}button{font:600 15px system-ui;padding:10px 18px;border:0;border-radius:10px;background:#e8be5a;color:#14110b;cursor:pointer}
button.x{background:#33291a;color:#f0a08c;padding:6px 12px}.row{display:flex;gap:8px;align-items:center;margin-top:8px}
li{display:flex;gap:12px;align-items:center;justify-content:space-between;padding:8px 0;border-top:1px solid #2c2517}ul{list-style:none;padding:0;margin:0}
code{font:15px ui-monospace,monospace;user-select:all;overflow-wrap:anywhere}.say{background:#2a2415;color:#f6e0a4;padding:10px 14px;border-radius:10px}#lost{display:none}"""

# The browser keeps a copy, because the free store forgets everything when it restarts.
COPY = """var now=JSON.parse(document.getElementById('all').textContent),old=JSON.parse(localStorage.getItem('keys')||'{}');
var gone=Object.keys(old).filter(function(k){return !(k in now)});
if(gone.length&&!__CHANGED__){var c={};gone.forEach(function(k){c[k]=old[k]});document.getElementById('copy').value=JSON.stringify(c);
document.getElementById('gone').textContent=gone.length;document.getElementById('lost').style.display='block'}
else localStorage.setItem('keys',JSON.stringify(now));
document.getElementById('forget').onclick=function(){localStorage.setItem('keys',JSON.stringify(now));document.getElementById('lost').style.display='none'};"""


def admin_page(say=""):
    keys = all_keys()

    def row(key, info):
        key = html.escape(key)
        who = f"<br><small>{html.escape(info['name'])}, {html.escape(info['day'])}</small>" if info else ""
        ask = "Delete this key? The player gets locked out." if info else "Delete this key?"
        return (f"<li><span><code>{key}</code>{who}</span><form method='post' onsubmit=\"return confirm('{ask}')\"><input type='hidden' name='do' value='delete'>"
                f"<input type='hidden' name='key' value='{key}'><button class='x'>Delete</button></form></li>")
    free = "".join(row(k, v) for k, v in sorted(keys.items()) if not v)
    used = "".join(row(k, v) for k, v in sorted(keys.items(), key=lambda e: (e[1] or {}).get("day", ""), reverse=True) if v)
    gods = [json.loads(v) for v in store("HGETALL", MASTER)[1::2]]
    god = "".join(f"<li><span>{html.escape(g['name'])}<br><small>{html.escape(g['day'])}</small></span>"
                  "<form method='post' onsubmit=\"return confirm('Lock this player out?')\"><input type='hidden' name='do' value='lockout'>"
                  f"<input type='hidden' name='player' value='{html.escape(g['player'])}'><button class='x'>Lock out</button></form></li>" for g in gods)
    data = json.dumps(keys).replace("<", "\\u003c")
    return f"""<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width">
<meta name="robots" content="noindex"><title>Dune keys</title><style>{STYLE}</style></head><body><main><h1>Dune keys</h1>
{f'<p class="say">{html.escape(say)}</p>' if say else ''}
<form method="post" id="lost" class="say"><b><span id="gone"></span> of your keys are missing on the server.</b> The free server can lose them when it restarts.
<input type="hidden" name="do" value="restore"><input type="hidden" name="copy" id="copy"><div class="row"><button>Put them back</button>
<button type="button" class="x" id="forget">I don't need them</button></div></form>
<h2>Your own keys</h2><form method="post"><input type="hidden" name="do" value="add"><textarea name="keys" placeholder="One key per line" required></textarea>
<div class="row"><button>Add keys</button><small>{RULE}</small></div></form>
<h2>Random keys</h2><form method="post" class="row"><input type="hidden" name="do" value="random"><input type="number" name="count" value="1" min="1" max="100"><button>Make keys</button></form>
<h2>Free ({sum(not v for v in keys.values())})</h2><ul>{free or '<p>None yet.</p>'}</ul>
<h2>Used ({sum(bool(v) for v in keys.values())})</h2><ul>{used or '<p>None yet.</p>'}</ul>
{f"<h2>God key ({len(gods)} players)</h2><p>Works for everybody, as often as you like.</p><ul>{god}</ul>" if GOD else ""}
<script type="application/json" id="all">{data}</script><script>{COPY.replace('__CHANGED__', 'true' if say else 'false')}</script></main></body></html>""".encode()


class Handler(BaseHTTPRequestHandler):
    server_version = "Keys"
    timeout = 20

    def reply(self, status, body, kind="text/html; charset=utf-8"):
        if isinstance(body, dict):
            body, kind = json.dumps(body).encode(), "application/json"
        self.send_response(status)
        for name, value in (("Content-Type", kind), ("Content-Length", str(len(body))), ("Cache-Control", "no-store"),
                            ("Referrer-Policy", "no-referrer"), ("X-Frame-Options", "DENY")):
            self.send_header(name, value)
        self.end_headers()
        if self.command != "HEAD":
            self.wfile.write(body)

    def is_admin(self):
        return secrets.compare_digest(self.path.split("?")[0].encode(), ("/admin/" + ADMIN).encode())

    def do_GET(self):
        if self.path == "/health":
            return self.reply(200, b"ok", "text/plain")
        if self.is_admin():
            return self.reply(200, admin_page())
        self.reply(404, b"Nothing here", "text/plain")

    do_HEAD = do_GET

    def do_POST(self):
        size = int(self.headers.get("Content-Length") or 0)
        if self.is_admin() and size <= 400_000:
            form = {k: v[0] for k, v in parse_qs(self.rfile.read(size).decode()).items()}
            return self.reply(200, admin_page(change(form)))
        if self.path not in ("/activate", "/check") or size > 4000:
            self.close_connection = True
            return self.reply(404, b"Nothing here", "text/plain")
        ask = json.loads(self.rfile.read(size))
        if not isinstance(ask, dict):
            raise ValueError
        if self.path == "/check":
            return self.reply(*check(ask))
        who = self.headers.get("CF-Connecting-IP") or self.client_address[0]
        now = time.time()
        for old in [k for k, times in list(wrong.items()) if times[-1] < now - WINDOW]:
            wrong.pop(old, None)
        tries = [t for t in wrong.get(who, []) if t > now - WINDOW]
        if len(tries) >= TRIES:
            return self.reply(429, {"error": "Too many tries. Wait 10 minutes"})
        status, body = activate(ask)
        if status != 200:
            wrong[who] = tries + [now]
        self.reply(status, body)

    def handle_one_request(self):
        try:
            super().handle_one_request()
        except (OSError, ValueError) as e:
            # The store or the visitor is gone, or the visitor sent nonsense. Nobody gets in by that.
            print("failed:", type(e).__name__, flush=True)
            self.close_connection = True

    def log_message(self, *args):
        pass


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", int(os.environ.get("PORT", "8789"))), Handler).serve_forever()
