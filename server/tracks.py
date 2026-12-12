import re
import time

WAIT = 10
MOST_NAME = 40
MUSIC = re.compile(r"^[0-9]{5,25}$")


def prepare(db):
    db.executescript("""
        CREATE TABLE IF NOT EXISTS profile_track (
            uid     TEXT PRIMARY KEY,
            music   TEXT NOT NULL,
            name    TEXT NOT NULL DEFAULT '',
            changed INTEGER NOT NULL DEFAULT 0
        );
    """)
    db.commit()


def clean(name):
    if not isinstance(name, str):
        return ""
    name = re.sub(r"[\x00-\x1f\x7f​-‏‪-‮⁦-⁩]", "", name)
    return " ".join(name.split())[:MOST_NAME]


def of(db, uid):
    row = db.execute("SELECT music, name FROM profile_track WHERE uid = ?", (uid,)).fetchone()
    if not row:
        return {"uid": uid, "music": None}
    return {"uid": uid, "music": row[0], "name": row[1]}


def put(db, uid, body):
    row = db.execute("SELECT changed FROM profile_track WHERE uid = ?", (uid,)).fetchone()
    now = int(time.time())
    if row and now - row[0] < WAIT:
        return 429, {"error": "too often", "wait": WAIT - (now - row[0])}
    music = body.get("music")
    if music is None:
        db.execute("DELETE FROM profile_track WHERE uid = ?", (uid,))
        db.commit()
        return 200, {"uid": uid, "music": None}
    music = str(music)
    if not MUSIC.match(music):
        return 400, {"error": "music is a TikTok sound id"}
    name = clean(body.get("name"))
    db.execute("INSERT INTO profile_track (uid, music, name, changed) VALUES (?,?,?,?)"
               " ON CONFLICT(uid) DO UPDATE SET music = excluded.music, name = excluded.name,"
               " changed = excluded.changed", (uid, music, name, now))
    db.commit()
    return 200, {"uid": uid, "music": music, "name": name}
