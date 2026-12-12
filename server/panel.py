#!/usr/bin/env python3
"""The panel: badges and plugins, from a browser.

Small on purpose. There is one person using it, from one machine, and what it
does -- hand out a badge, put a plugin in the store -- is what `badgectl` does
from a shell. It exists because typing account ids into a shell over ssh is a
poor way to spend an evening.

The pages are written out here rather than served from files: there are four
of them, they are all form and table, and a template engine would be more
machinery than the thing it renders.

Signing in is a name and a password, and a signed cookie afterwards. The
password is in the database as a salted hash rather than beside it in a file
anybody with the disk can read: the box that keeps it also serves the panel,
so a file of plain text there is the same as no password at all.

Not a session store, because there is one session: the cookie carries when it
was issued and a signature over that, so the server can check it without
remembering anything.
"""

import hashlib
import hmac
import html
import json
import os
import secrets
import sqlite3
import threading
import time
import urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
DB = os.path.join(HERE, "badges.db")
TOKEN_FILE = os.path.join(HERE, "bot.txt")
OWNER_TG = 7826361017

LASTS = 365 * 86400
TFA_LIVES = 300
ROUNDS = 240000
DUMMY_SALT = "00" * 16

HELPER_FORBIDDEN_BADGES = frozenset({"supporter", "owner"})
HELPER_GIVE_BATCH_MAX = 5
HELPER_GIVE_DAY_MAX = 15
HELPER_GIFT_USES_MAX = 20
HELPER_GIFT_SUPPORTER_USES_MAX = 2
HELPER_GIFT_COUNT_MAX = 10
HELPER_GIFT_SUPPORTER_COUNT_MAX = 1
HELPER_GIFT_DAY_MAX = 40
HELPER_GIFT_SUPPORTER_DAY_MAX = 3


def store():
    return sqlite3.connect(DB, timeout=10)


def prepare(db=None):
    own = db is None
    if own:
        db = store()
    try:
        cols = [r[1] for r in db.execute("PRAGMA table_info(admin)")]
        if cols:
            if "role" not in cols:
                db.execute("ALTER TABLE admin ADD COLUMN role TEXT NOT NULL DEFAULT 'owner'")
            if "tg_id" not in cols:
                db.execute("ALTER TABLE admin ADD COLUMN tg_id INTEGER NOT NULL DEFAULT 7826361017")
        db.executescript("""
            CREATE TABLE IF NOT EXISTS admin_2fa (
                id      TEXT PRIMARY KEY,
                user    TEXT NOT NULL,
                tg_id   INTEGER NOT NULL,
                ip      TEXT NOT NULL DEFAULT '',
                ua      TEXT NOT NULL DEFAULT '',
                status  TEXT NOT NULL DEFAULT 'pending',
                made    INTEGER NOT NULL,
                decided INTEGER NOT NULL DEFAULT 0,
                chat_id INTEGER NOT NULL DEFAULT 0,
                msg_id  INTEGER NOT NULL DEFAULT 0
            );
            CREATE TABLE IF NOT EXISTS admin_log (
                id     INTEGER PRIMARY KEY AUTOINCREMENT,
                user   TEXT NOT NULL,
                action TEXT NOT NULL,
                detail TEXT NOT NULL DEFAULT '',
                amount INTEGER NOT NULL DEFAULT 1,
                at     INTEGER NOT NULL
            );
            CREATE INDEX IF NOT EXISTS admin_log_u ON admin_log (user, action, at);
        """)
        db.commit()
    finally:
        if own:
            db.close()


def _tg(method, payload):
    try:
        with open(TOKEN_FILE, encoding="utf-8") as handle:
            tok = handle.read().strip()
        if not tok:
            return {}
        req = urllib.request.Request(
            "https://api.telegram.org/bot%s/%s" % (tok, method),
            data=json.dumps(payload).encode("utf-8"),
            headers={"Content-Type": "application/json"})
        with urllib.request.urlopen(req, timeout=12) as resp:
            return json.loads(resp.read().decode("utf-8", "replace"))
    except Exception:
        return {}


def notify_owner(text):
    def run():
        _tg("sendMessage", {"chat_id": OWNER_TG, "text": text, "parse_mode": "HTML"})
    threading.Thread(target=run, daemon=True).start()


def kept(user=None):
    try:
        db = store()
        prepare(db)
        if user is not None:
            row = db.execute("SELECT user, salt, hash, secret, role, tg_id FROM admin WHERE user = ?",
                             (user,)).fetchone()
        else:
            row = db.execute("SELECT user, salt, hash, secret, role, tg_id FROM admin"
                             " ORDER BY CASE WHEN role = 'owner' THEN 0 ELSE 1 END, user LIMIT 1").fetchone()
        db.close()
        return row
    except Exception:
        return None


def list_admins(db=None):
    own = db is None
    if own:
        db = store()
    try:
        prepare(db)
        return [{"user": r[0], "role": r[1], "tg_id": r[2], "changed": r[3]}
                for r in db.execute("SELECT user, role, tg_id, changed FROM admin ORDER BY CASE WHEN role='owner' THEN 0 ELSE 1 END, user")]
    finally:
        if own:
            db.close()


def recent_logs(db=None, limit=30):
    own = db is None
    if own:
        db = store()
    try:
        prepare(db)
        return [{"user": r[0], "action": r[1], "detail": r[2], "amount": r[3], "at": r[4]}
                for r in db.execute("SELECT user, action, detail, amount, at FROM admin_log ORDER BY id DESC LIMIT ?", (limit,))]
    finally:
        if own:
            db.close()


def log_action(db, user, action, detail="", amount=1):
    db.execute("INSERT INTO admin_log (user, action, detail, amount, at) VALUES (?,?,?,?,?)",
               (user, action, detail[:300], int(amount), int(time.time())))


def day_total(db, user, action):
    since = int(time.time()) - 86400
    row = db.execute("SELECT COALESCE(SUM(amount), 0) FROM admin_log WHERE user = ? AND action = ? AND at > ?",
                     (user, action, since)).fetchone()
    return int(row[0] or 0) if row else 0


def hashed(password, salt):
    return hashlib.pbkdf2_hmac(
        "sha256", password.encode("utf-8"), bytes.fromhex(salt), ROUNDS).hex()


def admit(user, password):
    if not user or not password:
        return None
    row = kept(user.strip())
    if not row:
        hashed(password, DUMMY_SALT)
        return None
    right = hmac.compare_digest(hashed(password, row[1]), row[2])
    if not (hmac.compare_digest(user.strip().encode("utf-8"), row[0].encode("utf-8")) and right):
        return None
    return {"user": row[0], "secret": row[3], "role": row[4], "tg_id": int(row[5] or OWNER_TG)}


def set_password(user, password, role=None, tg_id=None):
    salt = secrets.token_hex(16)
    secret_key = secrets.token_hex(32)
    db = store()
    prepare(db)
    existing = db.execute("SELECT role, tg_id FROM admin WHERE user = ?", (user,)).fetchone()
    final_role = role if role is not None else (existing[0] if existing else "owner")
    final_tg = int(tg_id) if tg_id is not None else (int(existing[1]) if existing else OWNER_TG)
    db.execute("INSERT INTO admin (user, salt, hash, secret, changed, role, tg_id)"
               " VALUES (?,?,?,?,?,?,?) ON CONFLICT(user) DO UPDATE SET"
               " salt = excluded.salt, hash = excluded.hash,"
               " secret = excluded.secret, changed = excluded.changed,"
               " role = excluded.role, tg_id = excluded.tg_id",
               (user, salt, hashed(password, salt), secret_key, int(time.time()), final_role, final_tg))
    db.commit()
    db.close()


def is_owner(actor):
    return bool(actor and actor.get("role") == "owner")


NO_PRESENTS = "helper_nogifts"


def may_present(actor):
    return actor is None or actor.get("role") != NO_PRESENTS


def secret(user=None):
    row = kept(user)
    return row[3] if row else ""


def who():
    row = kept()
    return row[0] if row else ""


def sign_value(payload, key):
    return hmac.new(key.encode(), payload.encode("utf-8"), hashlib.sha256).hexdigest()[:32]


def ticket(user=None):
    row = kept(user)
    if not row:
        return ""
    when_ts = int(time.time())
    uname, key = row[0], row[3]
    return "%s.%d.%s" % (uname, when_ts, sign_value("%s:%d" % (uname, when_ts), key))


def cookie(value):
    return ("margyt=%s; Path=/; Max-Age=%d; HttpOnly; Secure; SameSite=Strict"
            % (value, LASTS if value else 0))


def tfa_cookie(cid, user=None):
    if not cid:
        return "margyt_2fa=; Path=/admin; Max-Age=0; HttpOnly; Secure; SameSite=Strict"
    key = secret(user)
    sig = sign_value("2fa:%s:%s" % (user, cid), key)
    return ("margyt_2fa=%s.%s.%s; Path=/admin; Max-Age=%d; HttpOnly; Secure; SameSite=Strict"
            % (user, cid, sig, TFA_LIVES + 20))


def parse_tfa_cookie(raw_cookie):
    if not raw_cookie:
        return None, None
    for piece in raw_cookie.split(";"):
        piece = piece.strip()
        if not piece.startswith("margyt_2fa="):
            continue
        val = piece[len("margyt_2fa="):]
        parts = val.split(".")
        if len(parts) != 3:
            return None, None
        uname, cid, sig = parts
        row = kept(uname)
        if not row:
            return None, None
        expected = sign_value("2fa:%s:%s" % (uname, cid), row[3])
        if hmac.compare_digest(sig, expected):
            return uname, cid
        return None, None
    return None, None


def seen_cookie(mark):
    return ("margyt_seen=%s; Path=/admin; Max-Age=%d; HttpOnly; Secure; SameSite=Strict"
            % (mark, 180 * 86400))


def span(seconds):
    if seconds >= 3600:
        return "%d ч %d мин" % (seconds // 3600, seconds % 3600 // 60)
    return "%d мин" % max(1, (seconds + 59) // 60)


def current_admin(raw_cookie):
    if not raw_cookie:
        return None
    for piece in raw_cookie.split(";"):
        piece = piece.strip()
        if not piece.startswith("kitsunet="):
            continue
        value = piece[len("margyt="):]
        parts = value.split(".")
        if len(parts) != 3:
            return None
        uname, when_s, mark = parts
        try:
            when_ts = int(when_s)
        except ValueError:
            return None
        if int(time.time()) - when_ts > LASTS:
            return None
        row = kept(uname)
        if not row:
            return None
        if hmac.compare_digest(mark, sign_value("%s:%d" % (uname, when_ts), row[3])):
            return {"user": row[0], "role": row[4], "tg_id": int(row[5] or OWNER_TG)}
        return None
    return None


def allowed(raw_cookie):
    return current_admin(raw_cookie) is not None


def start_2fa(actor, ip, ua):
    cid = secrets.token_hex(16)
    now = int(time.time())
    ua_short = " ".join(str(ua or "").split())[:120]
    db = store()
    prepare(db)
    db.execute("DELETE FROM admin_2fa WHERE made < ?", (now - 3600,))
    db.execute("INSERT INTO admin_2fa (id, user, tg_id, ip, ua, status, made) VALUES (?,?,?,?,?,'pending',?)",
               (cid, actor["user"], actor["tg_id"], ip or "?", ua_short, now))
    db.commit()
    text = ("<b>Вход в админку MargyT</b>\n"
            "Аккаунт: <code>%s</code>\n"
            "IP: <code>%s</code>\n"
            "Браузер: <code>%s</code>\n\n"
            "Подтвердить вход?" % (html.escape(actor["user"]), html.escape(ip or "?"), html.escape(ua_short or "?")))
    res = _tg("sendMessage", {
        "chat_id": actor["tg_id"],
        "text": text,
        "parse_mode": "HTML",
        "reply_markup": {
            "inline_keyboard": [[
                {"text": "✅ Подтвердить вход", "callback_data": "2fa_ok:" + cid},
                {"text": "❌ Отклонить", "callback_data": "2fa_no:" + cid},
            ]]
        }
    })
    delivered = bool(res.get("ok"))
    if delivered:
        msg = res.get("result") or {}
        db.execute("UPDATE admin_2fa SET chat_id = ?, msg_id = ? WHERE id = ?",
                   (int((msg.get("chat") or {}).get("id") or 0), int(msg.get("message_id") or 0), cid))
        db.commit()
    db.close()
    return cid, delivered


def tfa_status(cid, user):
    db = store()
    prepare(db)
    row = db.execute("SELECT id, user, tg_id, ip, status, made FROM admin_2fa WHERE id = ? AND user = ?",
                     (cid, user)).fetchone()
    db.close()
    if not row:
        return "expired", None
    status = row[4]
    if status == "pending" and int(time.time()) - int(row[5]) > TFA_LIVES:
        return "expired", row
    return status, row


def tfa_decide(cid, tg_uid, approve):
    db = store()
    prepare(db)
    now = int(time.time())
    row = db.execute("SELECT id, user, tg_id, ip, ua, status, made FROM admin_2fa WHERE id = ?",
                     (cid,)).fetchone()
    if not row:
        db.close()
        return False, "Запрос не найден", None
    if int(row[2]) != int(tg_uid):
        db.close()
        return False, "Это не твой вход", None
    if row[5] != "pending":
        db.close()
        return False, "Уже обработано", row
    if now - int(row[6]) > TFA_LIVES:
        db.execute("UPDATE admin_2fa SET status = 'expired', decided = ? WHERE id = ?", (now, cid))
        db.commit()
        db.close()
        return False, "Время подтверждения вышло", row
    new_status = "approved" if approve else "denied"
    cur = db.execute("UPDATE admin_2fa SET status = ?, decided = ? WHERE id = ? AND status = 'pending'",
                     (new_status, now, cid))
    db.commit()
    db.close()
    if cur.rowcount != 1:
        return False, "Уже обработано", row
    return True, ("Вход подтверждён" if approve else "Вход отклонён"), row


def tfa_consume(cid, user):
    db = store()
    prepare(db)
    now = int(time.time())
    cur = db.execute(
        "UPDATE admin_2fa SET status = 'used', decided = ? WHERE id = ? AND user = ? AND status = 'approved' AND made >= ?",
        (now, cid, user, now - TFA_LIVES - 60))
    db.commit()
    db.close()
    return cur.rowcount == 1


# ------------------------------------------------------------------ the look

STYLE = """
:root { color-scheme: dark; --bg:#0f1412; --surface:#161d1a; --card:#1c2420; --high:#24302a;
        --line:#2e3a34; --text:#e8f0ec; --dim:#93a39b; --accent:#8dd1b0; --on:#0b2a1e;
        --danger:#ffb4ab; --radius:20px; }
* { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
html { scroll-padding-top: 76px; }
body { margin:0; background:var(--bg); color:var(--text);
       font:15px/1.45 Inter, Roboto, -apple-system, "Segoe UI", sans-serif; overflow-x:hidden; }
.ms { font-family:"Material Symbols Rounded"; font-weight:400; font-style:normal; font-size:22px;
      line-height:1; display:inline-block; vertical-align:middle;
      font-variation-settings:"FILL" 0,"wght" 400,"GRAD" 0,"opsz" 24; }
header.top { position:sticky; top:0; z-index:5; display:flex; align-items:center; gap:12px;
      padding:14px 16px; background:color-mix(in srgb, var(--bg) 88%, transparent);
      backdrop-filter: blur(12px); border-bottom:1px solid var(--line); }
header.top b { font-size:18px; }
header.top .grow { flex:1; }
header.top a { color:var(--dim); text-decoration:none; }
main { max-width: 760px; margin: 0 auto; padding: 16px 16px 110px; }
h1 { font-size: 24px; margin: 6px 0 4px; }
h2 { font-size: 13px; letter-spacing:.06em; text-transform:uppercase; margin: 26px 4px 10px;
     color: var(--accent); font-weight: 700; }
p { margin: 8px 0; }
.dim { color: var(--dim); font-size: 13px; }
.card { background:var(--card); border-radius:var(--radius); padding:16px; margin-bottom:12px; }
.list { display:flex; flex-direction:column; gap:3px; margin-bottom:12px; }
.item { background:var(--card); padding:12px 14px; display:flex; align-items:center; gap:12px; min-width:0; }
.list .item:first-child { border-radius:var(--radius) var(--radius) 6px 6px; }
.list .item:last-child { border-radius:6px 6px var(--radius) var(--radius); }
.list .item:only-child { border-radius:var(--radius); }
.item .main { flex:1; min-width:0; }
.item .main > * { overflow-wrap:anywhere; }
.item .title { font-weight:600; }
.uid { font-family: ui-monospace, "Roboto Mono", monospace; font-size:13.5px; white-space:nowrap;
       overflow:hidden; text-overflow:ellipsis; }
.item .side { display:flex; gap:6px; flex-shrink:0; align-items:center; }
.item form { margin:0; }
.empty { color:var(--dim); text-align:center; padding:18px; background:var(--card); border-radius:var(--radius); }
.pic { width:40px; height:40px; border-radius:12px; object-fit:contain; background:var(--high); flex-shrink:0; }
.chip { display:inline-block; padding:2px 10px; border-radius:999px; background:var(--high); color:var(--dim);
        font-size:12px; margin:2px 4px 2px 0; }
.chip.ok { background:#1f3a2e; color:var(--accent); }
.chip.bad { background:#3a1f22; color:var(--danger); }
.bar { display:block; height:12px; border-radius:6px; margin-top:6px; }
input, textarea, select { width:100%; padding:13px 14px; border-radius:14px; border:1px solid var(--line);
      background:var(--surface); color:var(--text); font:inherit; font-size:16px; }
input:focus, textarea:focus, select:focus { outline:2px solid var(--accent); border-color:transparent; }
input[type=file] { padding:10px; }
input[type=checkbox] { width:20px; height:20px; accent-color: var(--accent); }
label { display:block; font-size:13px; color:var(--dim); margin:12px 4px 6px; }
button, .button { display:inline-flex; align-items:center; justify-content:center; gap:6px;
      min-height:44px; padding:10px 18px; border-radius:999px; border:none; background:var(--accent);
      color:var(--on); font:inherit; font-weight:650; cursor:pointer; text-decoration:none; }
.quiet { background:var(--high); color:var(--text); }
.danger { background:transparent; color:var(--danger); border:1px solid #5a2f33; }
.icon { min-height:40px; width:40px; padding:0; }
.actions { display:flex; gap:8px; flex-wrap:wrap; margin-top:14px; }
.actions > button, .actions > .button { flex:1 1 auto; }
.row { display:grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap:0 12px; }
pre { white-space: pre-wrap; word-break: break-word; font-size: 12px; margin: 8px 0 0;
      background:var(--surface); padding:10px; border-radius:12px; max-height:320px; overflow:auto; }
details summary { cursor:pointer; overflow-wrap:anywhere; }
.said { position:sticky; top:62px; z-index:4; background:#1f3a2e; color:var(--accent);
        padding:12px 16px; border-radius:16px; margin-bottom:14px; font-weight:600;
        animation: fade 6s forwards; }
@keyframes fade { 0%,80% { opacity:1 } 100% { opacity:0; visibility:hidden } }
.ticks { display:grid; grid-template-columns: repeat(auto-fill, minmax(150px, 1fr)); gap:6px; }
.tick { display:flex; align-items:center; gap:10px; background:var(--surface); border-radius:14px;
        padding:10px 12px; margin:0; color:var(--text); font-size:14px; }
.tick img { width:24px; height:24px; object-fit:contain; }
section[data-tab] { display:none; }
section[data-tab].on { display:block; }
nav.bottom { position:fixed; left:0; right:0; bottom:0; z-index:6; display:flex;
      background:var(--surface); border-top:1px solid var(--line);
      padding:6px 4px calc(6px + env(safe-area-inset-bottom)); }
nav.bottom a { flex:1; display:flex; flex-direction:column; align-items:center; gap:2px; padding:6px 0;
      color:var(--dim); text-decoration:none; font-size:12px; font-weight:600; min-width:0; }
nav.bottom a .ms { padding:4px 18px; border-radius:999px; }
nav.bottom a.on { color:var(--text); }
nav.bottom a.on .ms { background:#2b4a3c; color:var(--accent); font-variation-settings:"FILL" 1; }
@media (min-width: 900px) {
  nav.bottom { top:0; bottom:0; right:auto; width:96px; flex-direction:column; justify-content:flex-start;
        padding-top:84px; border-top:none; border-right:1px solid var(--line); }
  nav.bottom a { flex:0; padding:10px 0; }
  header.top, main { margin-left:96px; }
  main { padding-bottom:40px; }
}
"""

FONTS = ("<link rel=preconnect href='https://fonts.gstatic.com' crossorigin>"
         "<link rel=stylesheet href='https://fonts.googleapis.com/css2?family=Inter:wght@400;600;700&"
         "family=Material+Symbols+Rounded:opsz,wght,FILL,GRAD@24,400,0..1,0&display=block'>")

TABS = [("badges", "workspace_premium", "Значки"), ("gifts", "redeem", "Коды"),
        ("people", "group", "Люди"), ("plugins", "extension", "Плагины"), ("more", "more_horiz", "Ещё")]

SCRIPT = """
<script>
(function(){
  var tabs=[].slice.call(document.querySelectorAll('section[data-tab]'));
  if(!tabs.length)return;
  var links=[].slice.call(document.querySelectorAll('nav.bottom a[data-to]'));
  function show(name){
    var hit=tabs.some(function(t){return t.dataset.tab===name});
    if(!hit)name=tabs[0].dataset.tab;
    tabs.forEach(function(t){t.classList.toggle('on',t.dataset.tab===name)});
    links.forEach(function(a){a.classList.toggle('on',a.dataset.to===name)});
    try{localStorage.setItem('margyt-tab',name)}catch(e){}
  }
  links.forEach(function(a){a.addEventListener('click',function(e){
    e.preventDefault();history.replaceState(null,'','#'+a.dataset.to);show(a.dataset.to);window.scrollTo(0,0);});});
  window.addEventListener('hashchange',function(){show(location.hash.slice(1));window.scrollTo(0,0);});
  var start=location.hash.slice(1);
  if(!start){try{start=localStorage.getItem('margyt-tab')||''}catch(e){}}
  show(start);
})();
document.querySelectorAll('form[data-ask]').forEach(function(f){
  f.addEventListener('submit',function(e){if(!confirm(f.dataset.ask))e.preventDefault();});});
</script>
"""


def nav(current="", actor=None):
    links = []
    allowed_tabs = TABS if (actor is None or is_owner(actor)) else [t for t in TABS if t[0] in ("badges", "gifts", "more")]
    for name, icon, label in allowed_tabs:
        target = "/admin/gifts" if name == "gifts" else "/admin#" + name
        links.append("<a href='%s'%s%s><span class=ms>%s</span>%s</a>"
                     % (target, "" if name == "gifts" else " data-to='%s'" % name,
                        " class=on" if name == current else "", icon, label))
    return "<nav class=bottom>%s</nav>" % "".join(links)


def page(title, body, said="", current="", back=None, actor=None):
    who_chip = ""
    if actor:
        role_txt = "" if is_owner(actor) else " · помощник"
        who_chip = "<span class=chip style='margin-right:4px'>%s%s</span>" % (html.escape(actor["user"]), role_txt)
    top = ("<header class=top>%s<b>%s</b><span class=grow></span>%s"
           "<a href='/admin/out' title='Выйти'><span class=ms>logout</span></a></header>"
           % (("<a href='%s'><span class=ms>arrow_back</span></a>" % html.escape(back)) if back else
              "<span class=ms style='color:var(--accent)'>music_note</span>",
              html.escape(title), who_chip))
    return ("<!doctype html><html lang=ru><meta charset=utf-8>"
            "<meta name=viewport content='width=device-width,initial-scale=1,viewport-fit=cover'>"
            "<meta name=theme-color content='#0f1412'>"
            "<title>%s</title>%s<style>%s</style>%s<main>%s%s</main>%s%s"
            % (html.escape(title), FONTS, STYLE, top,
               ("<div class=said>%s</div>" % html.escape(said)) if said else "",
               body, nav(current, actor), SCRIPT)).encode("utf-8")


def wait_2fa_page(user, delivered=True, trouble=""):
    warn = ""
    if not delivered:
        warn = ("<div class=said style='background:#3a1f22;color:var(--danger);animation:none'>"
                "Бот @margy_robot не смог написать тебе в Telegram. Открой бота, нажми Start и попробуй войти снова.</div>")
    body_note = (
        "<p class=dim>Мы отправили запрос на вход для <b>%s</b> в бот <b>@margy_robot</b>. "
        "Нажми в Telegram кнопку «Подтвердить вход».</p>" % html.escape(user)
    )
    js = """
<script>
(function(){
  var st=document.getElementById('tfa-state');
  var form=document.getElementById('tfa-go');
  var done=false;
  function poll(){
    if(done)return;
    fetch('/admin/2fa/status',{credentials:'same-origin',cache:'no-store'})
      .then(function(r){return r.json();})
      .then(function(d){
        if(d.status==='approved'){
          done=true;
          st.textContent='Подтверждено, входим…';
          form.submit();
        }else if(d.status==='denied'){
          done=true;
          st.textContent='Вход отклонён в Telegram.';
          st.style.color='var(--danger)';
        }else if(d.status==='expired'){
          done=true;
          st.textContent='Время подтверждения вышло. Попробуй войти снова.';
          st.style.color='var(--danger)';
        }else{
          setTimeout(poll,1500);
        }
      })
      .catch(function(){setTimeout(poll,2500);});
  }
  setTimeout(poll,1200);
})();
</script>
"""
    return ("<!doctype html><html lang=ru><meta charset=utf-8>"
            "<meta name=viewport content='width=device-width,initial-scale=1'>"
            "<title>Подтверждение входа · MargyT</title>%s<style>%s</style>"
            "<main style='max-width:440px;padding-top:12vh'>"
            "<h1>Подтверди вход</h1>%s%s"
            "<div class=card>%s<p id=tfa-state style='font-weight:600;color:var(--accent)'>Ждём подтверждения в @margy_robot…</p>"
            "<form id=tfa-go method=post action='/admin/2fa/finish'></form>"
            "<div class=actions><a class='button quiet' href='/admin/out'>Отмена</a></div></div></main>%s"
            % (FONTS, STYLE,
               ("<div class=said>%s</div>" % html.escape(trouble)) if trouble else "",
               warn, body_note, js)).encode("utf-8")


def sign_in_page(trouble=""):
    return ("<!doctype html><html lang=ru><meta charset=utf-8>"
            "<meta name=viewport content='width=device-width,initial-scale=1'>"
            "<title>MargyT</title>%s<style>%s</style><main style='max-width:420px;padding-top:12vh'>"
            "<h1>MargyT</h1><p class=dim>Панель</p>%s"
            "<form class=card method=post action='/admin/in'>"
            "<label>Имя</label><input name=user autocomplete=username>"
            "<label>Пароль</label><input name=password type=password autocomplete=current-password>"
            "<div class=actions><button>Войти</button></div></form></main>"
            % (FONTS, STYLE, ("<div class=said>%s</div>" % html.escape(trouble)) if trouble else "")
            ).encode("utf-8")


def when(stamp):
    try:
        gone = int(time.time()) - int(stamp or 0)
    except Exception:
        return "-"
    if gone < 90:
        return "только что"
    if gone < 3600:
        return "%d мин назад" % (gone // 60)
    if gone < 86400:
        return "%d ч назад" % (gone // 3600)
    return "%d дн назад" % (gone // 86400)


def items(rows, empty="пока пусто"):
    return "<div class=list>%s</div>" % "".join(rows) if rows else "<div class=empty>%s</div>" % empty


def small_form(action, fields, label, kind="quiet", ask=None, icon=None):
    hidden = "".join("<input type=hidden name='%s' value='%s'>" % (html.escape(k), html.escape(v))
                     for k, v in fields)
    return ("<form method=post action='%s'%s>%s<button class='%s'>%s%s</button></form>"
            % (action, (" data-ask='%s'" % html.escape(ask)) if ask else "", hidden, kind,
               ("<span class=ms>%s</span>" % icon) if icon else "", label))


def frames_block(frames):
    rows = []
    for frame in frames:
        rows.append("<a class=item href='/admin/frame?id=%s' style='color:inherit;text-decoration:none'>"
                    "<img class=pic src='/icon/%s'><div class=main><div class=title>%s</div>"
                    "<div class=dim>%s</div><div><span class=chip>#%s</span><span class=chip>%d по значку</span>"
                    "<span class=chip>%d вручную</span></div></div>"
                    "<span class=ms style='color:var(--dim)'>chevron_right</span></a>"
                    % (html.escape(frame["id"]), html.escape(frame["image"]), html.escape(frame["title"]),
                       html.escape(frame["text"] or ""), html.escape(frame["id"]), frame["by_badge"], frame["by_hand"]))
    return """
        <h2>Рамки аватарки</h2>
        <p class=dim>Рамка, привязанная к значку, приходит вместе с ним. Любую можно выдать и вручную.</p>
        %s
    """ % items(rows)


def frame_page(frame, holders, by_badge, said=""):
    rows = [
        "<div class=item><div class=main><div class='title uid'>%s</div><div><span class=chip>%s</span>"
        "<span class='chip %s'>%s</span></div></div><div class=side>%s</div></div>"
        % (html.escape(uid), when(at), "ok" if proved else "", "подтверждён" if proved else "не подтверждён",
           small_form("/admin/frame/take", [("id", frame["id"]), ("uids", uid)], "Забрать", "quiet",
                      "Забрать рамку у %s?" % uid))
        for uid, at, proved in holders]
    linked = ""
    if frame.get("badge"):
        linked = ("<p class=dim>Ещё у %d она приходит вместе со значком "
                  "<a href='/admin/badge?id=%s' style='color:var(--accent)'>%s</a>, их забирают через значок.</p>"
                  % (by_badge, html.escape(frame["badge"]), html.escape(frame["badge"])))
    body = """
        <div class="item card" style="border-radius:var(--radius)"><img class=pic src='/icon/%s'>
          <div class=main><div class=title>%s</div><div class=dim>#%s</div></div></div>
        <h2>Выдать</h2>
        <form class=card method=post action="/admin/frame/give">
          <input type=hidden name=id value='%s'>
          <label>Айди аккаунтов через пробел или с новой строки</label>
          <textarea name=uids rows=3 placeholder="7551880794956989495" inputmode=numeric></textarea>
          <div class=actions><button><span class=ms>add</span>Выдать</button></div>
        </form>
        <h2>Выдана вручную: %d</h2>
        %s
        %s
    """ % (html.escape(frame["image"]), html.escape(frame["title"]), html.escape(frame["id"]),
           html.escape(frame["id"]), len(rows), linked, items(rows, "пока ни у кого"))
    return page(frame["title"], body, said, current="badges", back="/admin#badges")


def main_page(badges, plugins, gradients=(), said="", crashes=(), verdicts=(), frames=(), actor=None, admins=(), logs=()):
    owner = actor is None or is_owner(actor)
    rows = []
    for badge in badges:
        if not owner and badge["id"] in HELPER_FORBIDDEN_BADGES:
            continue
        rows.append(
            "<a class=item href='/admin/badge?id=%s' style='color:inherit;text-decoration:none'>"
            "<img class=pic src='/icon/%s'><div class=main><div class=title>%s</div>"
            "<div class=dim>%s</div><div><span class=chip>#%s</span><span class=chip>у %d</span></div></div>"
            "<span class=ms style='color:var(--dim)'>chevron_right</span></a>"
            % (html.escape(badge["id"]), html.escape(badge["image"] or "note.png"), html.escape(badge["id"]),
               html.escape(badge["text"] or ""), html.escape(badge["colour"] or "-"), badge["worn"]))

    if not owner:
        helper_note = (
            "<div class=card><div class=dim>"
            "Права помощника: выдача обычных значков (до %d за раз, до %d в сутки; "
            "без <b>supporter</b> и <b>owner</b>) и генерация подарочных кодов "
            "(до %d активаций на код, для <b>supporter</b> максимум %d активации).</div></div>"
            % (HELPER_GIVE_BATCH_MAX, HELPER_GIVE_DAY_MAX, HELPER_GIFT_USES_MAX, HELPER_GIFT_SUPPORTER_USES_MAX)
        )
        body = """
            <section data-tab=badges>
              <h1>Значки</h1>
              %s
              %s
            </section>
            <section data-tab=more>
              <h1>Ещё</h1>
              <h2>Сменить свой пароль</h2>
              <form class=card method=post action="/admin/password">
                <label>Старый</label><input name=now type=password autocomplete=current-password>
                <label>Новый, от десяти знаков</label><input name=fresh type=password autocomplete=new-password>
                <div class=actions><button>Сменить</button></div>
              </form>
              <div class=actions><a class='button danger' href="/admin/out"><span class=ms>logout</span>Выйти</a></div>
            </section>
        """ % (helper_note, items(rows))
        return page("MargyT", body, said, current="badges", actor=actor)

    packs = []
    for one in plugins:
        packs.append(
            "<div class=item><img class=pic src='%s'><div class=main><div class=title>%s "
            "<span class=dim>%s</span></div><div class=dim>%s · TikTok %s</div></div><div class=side>%s</div></div>"
            % (html.escape(one["icon"] or "/icon/note.png"), html.escape(one["name"]), html.escape(one["version"]),
               html.escape(one["author"]), html.escape(one["tiktok"] or "любой"),
               small_form("/admin/plugin/drop", [("id", one["id"])], "", "icon quiet",
                          "Убрать плагин %s из магазина?" % one["name"], "delete")))

    painted = []
    for one in gradients:
        strip = ", ".join("#" + c for c in one["colours"])
        painted.append(
            "<div class=item><div class=main><div class='title uid'>%s</div>"
            "<span class=bar style=\"background:linear-gradient(90deg,%s)\"></span></div>"
            "<div class=side>%s</div></div>"
            % (html.escape(one["uid"]), html.escape(strip),
               small_form("/admin/gradient/drop", [("uid", one["uid"])], "Снять", "quiet",
                          "Снять градиент у %s?" % one["uid"])))

    marked = []
    for one in verdicts:
        marked.append(
            "<div class=item><div class=main><div class='title uid'>%s</div>"
            "<div><span class='chip %s'>%s</span><span class=chip>%s</span></div>"
            "<div class=dim>%s</div></div><div class=side>%s</div></div>"
            % (html.escape(one["uid"]), "ok" if one["good"] else "bad",
               "Рекомендуемый" if one["good"] else "Не рекомендуемый", when(one["at"]),
               html.escape(one["reason"]) or "без причины",
               small_form("/admin/verdict/drop", [("uid", one["uid"])], "Снять", "quiet")))

    fallen = []
    for one in crashes:
        fallen.append(
            "<div class=item><div class=main><div><span class=chip>%s</span><span class=chip>%s</span></div>"
            "<details><summary>%s</summary><pre>%s</pre></details></div></div>"
            % (when(one["at"]), html.escape(one["mod"] or "?"), html.escape(one["what"] or "?"),
               html.escape(one["body"])))

    adm_rows = [
        "<div class=item><div class=main><div class=title>%s</div>"
        "<div><span class='chip %s'>%s</span><span class=chip>TG %s</span></div></div></div>"
        % (html.escape(a["user"]), "ok" if a["role"] == "owner" else "",
           "владелец" if a["role"] == "owner" else ("помощник без подарков" if a["role"] == NO_PRESENTS else "помощник"), html.escape(str(a["tg_id"])))
        for a in admins]
    log_rows = [
        "<div class=item><div class=main><div><b>%s</b> <span class=chip>%s</span><span class=chip>%s</span></div>"
        "<div class=dim>%s</div></div></div>"
        % (html.escape(l["user"]), html.escape(l["action"]), when(l["at"]), html.escape(l["detail"]))
        for l in logs]

    body = """
        <section data-tab=badges>
          <h1>Значки</h1>
          %s
          <details class=card>
            <summary><b>Новый значок</b></summary>
            <form method=post action="/admin/badge/new" enctype="multipart/form-data">
              <div class=row>
                <div><label>id</label><input name=id placeholder="supporter" autocapitalize=off></div>
                <div><label>Цвет</label><input name=colour placeholder="FF6FA5" autocapitalize=off></div>
              </div>
              <label>Картинка: png с прозрачным фоном, пусто оставит ноту</label>
              <input type=file name=picture accept="image/png,image/webp">
              <div class=row>
                <div><label>Название</label><input name=title placeholder="Supporter"></div>
                <div><label>Название (ru)</label><input name=title_ru></div>
                <div><label>Название (uk)</label><input name=title_uk></div>
              </div>
              <label>Текст</label><input name=text placeholder="supported MargyT">
              <div class=row>
                <div><label>Текст (ru)</label><input name=text_ru></div>
                <div><label>Текст (uk)</label><input name=text_uk></div>
              </div>
              <div class=actions><button><span class=ms>add</span>Создать</button></div>
            </form>
          </details>
          %s
        </section>

        <section data-tab=people>
          <h1>Люди</h1>
          <h2>Пометки профилей</h2>
          <p class=dim>Плашка в профиле TikTok у всех, у кого стоит MargyT.</p>
          <form class=card method=post action="/admin/verdict/set">
            <label>Айди аккаунтов через пробел или запятую</label>
            <input name=uids placeholder="6812345678901234567" inputmode=numeric>
            <label>Какая</label>
            <select name=good>
              <option value=1>Рекомендуемый</option>
              <option value=0>Не рекомендуемый</option>
            </select>
            <label>Причина</label><input name=reason maxlength=300>
            <div class=actions><button><span class=ms>flag</span>Пометить</button></div>
          </form>
          %s
          <h2>Градиенты ников</h2>
          %s
        </section>

        <section data-tab=plugins>
          <h1>Плагины</h1>
          <form class=card method=post action="/admin/plugin/add" enctype="multipart/form-data">
            <label>Файл .mtp: манифест и иконка берутся из него</label>
            <input type=file name=file accept=".mtp,.zip">
            <div class=actions><button><span class=ms>upload</span>Загрузить</button></div>
          </form>
          <div class=list><a class=item href="/admin/patches" style="color:inherit;text-decoration:none">
            <div class=main><div class=title>Заплатки</div><div class=dim>Ставятся сами, выключить нельзя</div></div>
            <div class=side><span class=ms>chevron_right</span></div></a></div>
          %s
        </section>

        <section data-tab=more>
          <h1>Ещё</h1>
          <div class=list>
            <a class=item href="/admin/devices" style="color:inherit;text-decoration:none">
              <span class=ms>smartphone</span><div class=main><div class=title>Устройства админки</div>
              <div class=dim>Телефоны, с которых работает админка в TikTok</div></div>
              <span class=ms style="color:var(--dim)">chevron_right</span></a>
          </div>
          <h2>Аккаунты панели</h2>
          %s
          <h2>Журнал действий</h2>
          %s
          <h2>Сбои</h2>
          %s
          <h2>Пароль от панели</h2>
          <form class=card method=post action="/admin/password">
            <p class=dim>Хранится солёным хешем в базе, не текстом.</p>
            <label>Старый</label><input name=now type=password autocomplete=current-password>
            <label>Новый, от десяти знаков</label><input name=fresh type=password autocomplete=new-password>
            <div class=actions><button>Сменить</button></div>
          </form>
          <div class=actions><a class='button danger' href="/admin/out"><span class=ms>logout</span>Выйти</a></div>
        </section>
    """ % (items(rows), frames_block(frames) if frames else "", items(marked), items(painted),
           items(packs), items(adm_rows), items(log_rows, "пока тихо"), items(fallen))
    return page("MargyT", body, said, current="badges", actor=actor)


def badge_page(badge, wearers, said="", actor=None):
    owner = actor is None or is_owner(actor)
    forbidden = (not owner) and (badge["id"] in HELPER_FORBIDDEN_BADGES)
    rows = [
        "<div class=item><div class=main><div class='title uid'>%s</div><div><span class=chip>%s</span>"
        "<span class='chip %s'>%s</span></div></div><div class=side>%s</div></div>"
        % (html.escape(uid), "показан" if shown else "скрыт", "ok" if proved else "",
           "подтверждён" if proved else "не подтверждён",
           "" if forbidden else small_form("/admin/badge/take", [("id", badge["id"]), ("uid", uid)], "Забрать", "quiet",
                                           "Забрать значок у %s?" % uid))
        for uid, shown, proved in wearers]
    give_block = (
        "<div class=card><div class=dim>Этот значок может выдавать только владелец.</div></div>"
        if forbidden else
        ("""
        <h2>Выдать</h2>
        <form class=card method=post action="/admin/badge/give">
          <input type=hidden name=id value='%s'>
          %s
          <label>Айди аккаунтов через пробел или с новой строки</label>
          <textarea name=uids rows=3 placeholder="7551880794956989495" inputmode=numeric></textarea>
          <div class=actions><button><span class=ms>add</span>Выдать</button></div>
        </form>
        """ % (html.escape(badge["id"]),
               "" if owner else ("<p class=dim>Лимит: до %d за раз, максимум %d в сутки.</p>"
                                 % (HELPER_GIVE_BATCH_MAX, HELPER_GIVE_DAY_MAX))))
    )
    body = """
        <div class="item card" style="border-radius:var(--radius)"><img class=pic src='/icon/%s'>
          <div class=main><div class=title>%s</div><div class=dim>#%s</div></div></div>
        %s
        <h2>У кого он есть: %d</h2>
        %s
    """ % (html.escape(badge["image"] or "note.png"), html.escape(badge["text"] or badge["id"]),
           html.escape(badge["id"]), give_block, len(rows),
           items(rows, "пока ни у кого"))
    return page(badge["id"], body, said, current="badges", back="/admin#badges", actor=actor)


def devices_page(devices, said=""):
    rows = [
        "<div class=item><span class=ms>smartphone</span><div class=main><div class=title>%s</div>"
        "<div class=dim>%s · %s</div><div><span class='chip %s'>%s</span><span class=chip>%s</span></div></div>"
        "<div class=side>%s</div></div>"
        % (html.escape(name), html.escape(uid), html.escape(which), "ok" if approved else "",
           "подтверждено" if approved else "ждёт код", when(last) if last else "не заходило",
           small_form("/admin/device/forget", [("id", which)], "Отключить", "quiet",
                      "Отключить устройство %s?" % name))
        for which, uid, name, approved, made, last in devices]
    body = """
        <p class=dim>Админка внутри TikTok работает только с этих телефонов. Новый подтверждается кодом
        из Telegram.</p>
        %s
    """ % items(rows, "пока ни одного")
    return page("Устройства админки", body, said, current="more", back="/admin#more")
