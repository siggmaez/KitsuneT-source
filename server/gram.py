"""Margy Gram: banners and profile gradients, kept by the bot.

Margy Gram (the Telegram fork) used to post a banner as a message in a public
group, and every client searched that group for it. Now the client sends the
bot a quiet command from the person's own account, and Telegram itself says
who sent it: `from.id` cannot be faked, so whoever set a banner owns that
account. The client deletes its command right after, so the chat with the
bot stays clean.

Commands, private chat only:

    /gram_banner          with a photo (or an image sent as a file)
    /gram_banner_off
    /gram_gradient RRGGBB RRGGBB
    /gram_gradient_off
    /gram_badges order=a,b hide=c   one's own badges: order and which to hide
    /gram_give <telegram id>     the owner only: a Margy Gram supporter badge
    /gram_take <telegram id>     the owner only: take it back

The bot answers nothing: the client checks the result over HTTP.

    GET /gram/<telegram id>          {"banner": <version or 0>, "gradient": ["RRGGBB", "RRGGBB"] or []}
    GET /gram/banner/<telegram id>   the picture, image/jpeg
"""

import os
import re
import sqlite3
import threading
import time
import urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
DB = os.path.join(HERE, "gram.db")
BANNERS = os.path.join(HERE, "gram")

#: the only account that may give supporter badges; Telegram vouches for from.id
OWNER = 7826361017

#: how a supporter badge looks, merged into the badge list for every supporter
SUPPORTER = {
    "title": "Margy Gram supporter", "title_ru": "Поддержал Margy Gram", "title_zh": "Margy Gram 支持者",
    "about": "Supported Margy Gram with a donation.", "about_ru": "Поддержал Margy Gram донатом.",
    "about_zh": "捐助支持了 Margy Gram。", "color": "F48FB1", "url": "https://t.me/margygram",
}

#: a person changes things at most this often, in seconds
WAIT = 5
#: biggest picture we keep, bytes
MOST = 6 * 1024 * 1024

_lock = threading.Lock()
_last = {}


def connect():
    db = sqlite3.connect(DB, timeout=10)
    db.execute("CREATE TABLE IF NOT EXISTS profile ("
               " uid INTEGER PRIMARY KEY,"
               " banner INTEGER NOT NULL DEFAULT 0,"
               " gradient TEXT NOT NULL DEFAULT '',"
               " changed INTEGER NOT NULL DEFAULT 0)")
    db.execute("CREATE TABLE IF NOT EXISTS supporter ("
               " uid INTEGER PRIMARY KEY, given INTEGER NOT NULL)")
    db.execute("CREATE TABLE IF NOT EXISTS badge_prefs ("
               " uid INTEGER PRIMARY KEY, ord TEXT NOT NULL DEFAULT '', hidden TEXT NOT NULL DEFAULT '')")
    return db


def badges(static_file):
    """The badge list for clients: the hand-written file plus every supporter."""
    import json
    try:
        with open(static_file, encoding="utf-8") as handle:
            listed = json.load(handle)
    except Exception:
        listed = []
    db = connect()
    try:
        ids = [row[0] for row in db.execute("SELECT uid FROM supporter ORDER BY given")]
    finally:
        db.close()
    for uid in ids:
        listed.append(dict(SUPPORTER, peer=uid, kind="supporter", id="supporter"))
    # how each person ordered and hid their own badges; old clients skip these rows
    db = connect()
    try:
        for uid, ord_, hidden in db.execute("SELECT uid, ord, hidden FROM badge_prefs"):
            listed.append({"prefs": uid, "order": [w for w in ord_.split(",") if w],
                           "hidden": [w for w in hidden.split(",") if w]})
    finally:
        db.close()
    return json.dumps(listed, ensure_ascii=False).encode("utf-8")


def banner_file(uid):
    return os.path.join(BANNERS, "%d.jpg" % uid)


def info(uid):
    """What the clients see about one person."""
    db = connect()
    try:
        row = db.execute("SELECT banner, gradient FROM profile WHERE uid = ?", (uid,)).fetchone()
    finally:
        db.close()
    if not row:
        return {"banner": 0, "gradient": []}
    banner = row[0] if row[0] and os.path.isfile(banner_file(uid)) else 0
    gradient = [c for c in (row[1] or "").split(",") if c]
    return {"banner": banner, "gradient": gradient}


def _save(uid, banner=None, gradient=None):
    db = connect()
    try:
        db.execute("INSERT OR IGNORE INTO profile (uid) VALUES (?)", (uid,))
        if banner is not None:
            db.execute("UPDATE profile SET banner = ? WHERE uid = ?", (banner, uid))
        if gradient is not None:
            db.execute("UPDATE profile SET gradient = ? WHERE uid = ?", (gradient, uid))
        db.execute("UPDATE profile SET changed = ? WHERE uid = ?", (int(time.time()), uid))
        db.commit()
    finally:
        db.close()


def _hex(word):
    word = word.strip().lstrip("#")
    return word.upper() if re.fullmatch(r"[0-9a-fA-F]{6}", word) else None


def _too_soon(uid):
    now = time.time()
    with _lock:
        if now - _last.get(uid, 0) < WAIT:
            return True
        _last[uid] = now
    return False


def _download(call, file_id, token):
    """The picture's bytes, through the Bot API's own file link."""
    got = call("getFile", file_id=file_id).get("result") or {}
    path = got.get("file_path")
    if not path or (got.get("file_size") or 0) > MOST:
        return None
    url = "https://api.telegram.org/file/bot%s/%s" % (token, path)
    try:
        with urllib.request.urlopen(url, timeout=60) as answer:
            blob = answer.read(MOST + 1)
    except Exception:
        return None
    if not blob or len(blob) > MOST:
        return None
    # jpeg, png or webp by their first bytes; anything else is not a picture
    if not (blob[:3] == b"\xff\xd8\xff" or blob[:8] == b"\x89PNG\r\n\x1a\n" or blob[8:12] == b"WEBP"):
        return None
    return blob


def command(message, call, token):
    """Handle a Margy Gram command. True when it was one (then nothing else should answer)."""
    chat = message.get("chat") or {}
    if chat.get("type") != "private":
        return False
    who = (message.get("from") or {}).get("id")
    text = (message.get("text") or message.get("caption") or "").strip()
    word = text.split()[0].split("@")[0].lower() if text else ""
    if not who or not word.startswith("/gram_"):
        return False
    if _too_soon(who):
        return True

    if word == "/gram_banner":
        file_id = None
        if message.get("photo"):
            # the biggest size no wider than 1600: a banner is a strip, not a poster
            sizes = sorted(message["photo"], key=lambda s: s.get("width", 0))
            fit = [s for s in sizes if s.get("width", 0) <= 1600] or sizes[:1]
            file_id = fit[-1].get("file_id")
        elif (message.get("document") or {}).get("mime_type", "").startswith("image/"):
            file_id = message["document"].get("file_id")
        if not file_id:
            return True
        blob = _download(call, file_id, token)
        if not blob:
            return True
        os.makedirs(BANNERS, exist_ok=True)
        part = banner_file(who) + ".part"
        with open(part, "wb") as handle:
            handle.write(blob)
        os.replace(part, banner_file(who))
        _save(who, banner=int(time.time()))
        return True

    if word == "/gram_banner_off":
        try:
            os.remove(banner_file(who))
        except FileNotFoundError:
            pass
        _save(who, banner=0)
        return True

    if word == "/gram_gradient":
        colours = [_hex(w) for w in text.split()[1:3]]
        if len(colours) == 2 and all(colours):
            _save(who, gradient=",".join(colours))
        return True

    if word == "/gram_gradient_off":
        _save(who, gradient="")
        return True

    if word == "/gram_badges":
        # /gram_badges order=a,b,c hide=d,e : one's own badges, in this order, without these
        order, hidden = "", ""
        for part in text.split()[1:]:
            key, _, value = part.partition("=")
            value = ",".join(w for w in value.split(",") if re.fullmatch(r"[a-z0-9_]{1,32}", w))
            if key == "order":
                order = value
            elif key == "hide":
                hidden = value
        db = connect()
        try:
            db.execute("INSERT INTO badge_prefs (uid, ord, hidden) VALUES (?,?,?) ON CONFLICT(uid) DO UPDATE"
                       " SET ord = excluded.ord, hidden = excluded.hidden", (who, order, hidden))
            db.commit()
        finally:
            db.close()
        return True

    if word in ("/gram_give", "/gram_take"):
        # only the owner, and only because Telegram says it is him
        target = text.split()[1] if len(text.split()) > 1 else ""
        if who != OWNER or not target.lstrip("-").isdigit():
            return True
        db = connect()
        try:
            if word == "/gram_give":
                db.execute("INSERT OR IGNORE INTO supporter (uid, given) VALUES (?, ?)", (int(target), int(time.time())))
            else:
                db.execute("DELETE FROM supporter WHERE uid = ?", (int(target),))
            db.commit()
        finally:
            db.close()
        return True

    return True
