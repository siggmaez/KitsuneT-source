"""How a video's numbers grew: points gathered from the phones that have MargyT.

TikTok shows a video's views, likes and the rest as they are now, never as they were.
Every phone with the mod sends, now and then, the numbers of the videos it played; the
server keeps one point per video per half hour, and the stats screen draws them. The
same idea as Return YouTube Dislike: the more people have it, the fuller the graphs.

Only public counts and the video's id are sent. Nothing about who watched.

    POST /vstats          [{"aid": "...", "t": unix, "play": n, "digg": n, "comment": n,
                            "share": n, "collect": n}, ...]   (up to 50 at a time)
    GET  /vstats/<aid>    {"points": [[t, play, digg, comment, share, collect], ...]}
"""

import json
import os
import re
import sqlite3
import threading
import time

HERE = os.path.dirname(os.path.abspath(__file__))
DB = os.path.join(HERE, "vstats.db")

#: one point per video per this many seconds
SPACING = 30 * 60
#: points are kept this long
KEEP = 120 * 24 * 3600
#: a phone sends at most this many points an hour
PER_HOUR = 1500
FIELDS = ("play", "digg", "comment", "share", "collect")

_lock = threading.Lock()
_write_lock = threading.Lock()
_seen = {}
_ready = [False]


def _ensure_ready(db):
    if _ready[0]:
        return
    with _write_lock:
        if _ready[0]:
            return
        db.execute("PRAGMA journal_mode=WAL")
        db.execute("CREATE TABLE IF NOT EXISTS point ("
                   " aid TEXT NOT NULL, t INTEGER NOT NULL,"
                   " play INTEGER, digg INTEGER, comment INTEGER, share INTEGER, collect INTEGER,"
                   " PRIMARY KEY (aid, t))")
        db.commit()
        _ready[0] = True


def connect():
    db = sqlite3.connect(DB, timeout=15)
    db.execute("PRAGMA busy_timeout=15000")
    db.execute("PRAGMA synchronous=NORMAL")
    db.execute("PRAGMA cache_size=-32000")
    db.execute("PRAGMA temp_store=MEMORY")
    _ensure_ready(db)
    return db


def _allowed(ip, count):
    hour = int(time.time() // 3600)
    with _lock:
        key = (ip, hour)
        used = _seen.get(key, 0)
        if used + count > PER_HOUR:
            return False
        _seen[key] = used + count
        if len(_seen) > 20000:
            for old in [k for k in _seen if k[1] < hour]:
                del _seen[old]
    return True


def _number(value):
    return value if isinstance(value, int) and 0 <= value < 10 ** 13 else None


def report(body, ip):
    """Points from a phone. Ones that do not look like a video's numbers are left out."""
    try:
        points = json.loads(body) if isinstance(body, (bytes, str)) else body
    except Exception:
        return 400, {"error": "json"}
    if isinstance(points, dict):
        points = [points]
    if not isinstance(points, list) or not points or len(points) > 50:
        return 400, {"error": "points"}
    if not _allowed(ip, len(points)):
        return 429, {"error": "slow down"}
    now = int(time.time())
    kept = 0
    db = connect()
    try:
        with _write_lock:
            for p in points:
                if not isinstance(p, dict):
                    continue
                aid = str(p.get("aid", ""))
                if not re.fullmatch(r"\d{6,25}", aid):
                    continue
                values = [_number(p.get(f)) for f in FIELDS]
                if values[0] is None or any(v is None for v in values):
                    continue
                t = p.get("t")
                t = t if isinstance(t, int) and now - 3600 <= t <= now + 300 else now
                slot = t - t % SPACING
                last = db.execute("SELECT t, play FROM point WHERE aid = ? ORDER BY t DESC LIMIT 1", (aid,)).fetchone()
                if last:
                    if last[0] >= slot:
                        continue
                    if values[0] < last[1] * 0.95 or (last[1] > 1000 and values[0] > last[1] * 100):
                        continue
                db.execute("INSERT OR IGNORE INTO point (aid, t, play, digg, comment, share, collect) VALUES (?,?,?,?,?,?,?)",
                           [aid, slot] + values)
                kept += 1
            if kept:
                db.commit()
    finally:
        db.close()
    return 200, {"kept": kept}


def history(aid):
    if not re.fullmatch(r"\d{6,25}", aid or ""):
        return 400, {"error": "aid"}
    db = connect()
    try:
        rows = db.execute("SELECT t, play, digg, comment, share, collect FROM point WHERE aid = ?"
                          " ORDER BY t DESC LIMIT 600", (aid,)).fetchall()
    finally:
        db.close()
    return 200, {"points": [list(r) for r in reversed(rows)]}
