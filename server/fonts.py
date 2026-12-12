import html
import os
import re
import time

NAMED = re.compile(r"^[a-z0-9_-]{1,32}$")
MOST_BYTES = 3 * 1024 * 1024
OWNER_FONT = "russo"
SUPPORTER_FONT = "poster"
QUEST_FONT = "mono"
QUESTS_FOR_FONT = 50

BUILTIN = [
    ("mono", "Mono", "Моно", "Моно", 1.0),
    ("poster", "Poster", "Плакатный", "Плакатний", 1.0),
    ("lilita", "Lilita", "Лилита", "Ліліта", 1.0),
    ("minecraft", "Minecraft", "Майнкрафт", "Майнкрафт", 0.95),
    ("lobster", "Lobster", "Лобстер", "Лобстер", 1.05),
    ("russo", "Russo", "Руссо", "Руссо", 1.0),
    ("hand", "Handwritten", "Рукописный", "Рукописний", 1.2),
]

use = {}


def prepare(db):
    db.executescript("""
        CREATE TABLE IF NOT EXISTS nick_font (
            id       TEXT PRIMARY KEY,
            title    TEXT NOT NULL DEFAULT '',
            title_ru TEXT NOT NULL DEFAULT '',
            title_uk TEXT NOT NULL DEFAULT '',
            file     TEXT NOT NULL DEFAULT '',
            scale    REAL NOT NULL DEFAULT 1.0,
            place    INTEGER NOT NULL DEFAULT 0,
            live     INTEGER NOT NULL DEFAULT 1
        );
        CREATE TABLE IF NOT EXISTS nick_font_given (
            uid      TEXT NOT NULL,
            font     TEXT NOT NULL,
            given_at INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY (uid, font)
        );
        CREATE TABLE IF NOT EXISTS nick_font_worn (
            uid  TEXT PRIMARY KEY,
            font TEXT NOT NULL DEFAULT ''
        );
    """)
    for place, (fid, title, title_ru, title_uk, scale) in enumerate(BUILTIN):
        db.execute("INSERT OR IGNORE INTO nick_font (id, title, title_ru, title_uk, file, scale, place, live)"
                   " VALUES (?,?,?,?,'',?,?,1)", (fid, title, title_ru, title_uk, scale, place))
    db.commit()


def ids(db):
    return [row[0] for row in db.execute("SELECT id FROM nick_font WHERE live = 1 ORDER BY place, id")]


def holds(db, uid=None):
    order = ids(db)
    out = {}
    query = "SELECT uid, font FROM nick_font_given" + (" WHERE uid = ?" if uid else "")
    for who, font in db.execute(query, (uid,) if uid else ()):
        out.setdefault(who, set()).add(font)
    supporters = set()
    query = "SELECT uid FROM held WHERE badge = ?" + (" AND uid = ?" if uid else "")
    for (who,) in db.execute(query, (use.get("supporter", "supporter"), uid) if uid else (use.get("supporter", "supporter"),)):
        supporters.add(who)
    query = "SELECT uid FROM perk WHERE perk = 'supporter'" + (" AND uid = ?" if uid else "")
    for (who,) in db.execute(query, (uid,) if uid else ()):
        supporters.add(who)
    for who in supporters:
        out.setdefault(who, set()).add(SUPPORTER_FONT)
    try:
        query = "SELECT uid FROM coin_claim" + (" WHERE uid = ?" if uid else "") + " GROUP BY uid HAVING COUNT(*) >= ?"
        for (who,) in db.execute(query, (uid, QUESTS_FOR_FONT) if uid else (QUESTS_FOR_FONT,)):
            out.setdefault(who, set()).add(QUEST_FONT)
    except Exception:
        pass
    query = "SELECT uid FROM held WHERE badge = 'owner'" + (" AND uid = ?" if uid else "")
    for (who,) in db.execute(query, (uid,) if uid else ()):
        out.setdefault(who, set()).update(order)
    ranked = {who: [font for font in order if font in theirs] for who, theirs in out.items()}
    return ranked.get(uid, []) if uid else ranked


def quests_done(db, uid):
    try:
        return db.execute("SELECT COUNT(*) FROM coin_claim WHERE uid = ?", (uid,)).fetchone()[0]
    except Exception:
        return 0


def mine(db, uid):
    held = holds(db, uid)
    row = db.execute("SELECT font FROM nick_font_worn WHERE uid = ?", (uid,)).fetchone()
    worn = row[0] if row and row[0] in held else ""
    return {"fonts": held, "font": worn, "font_quests": quests_done(db, uid), "font_quests_goal": QUESTS_FOR_FONT,
            "font_quest_id": QUEST_FONT}


def wear(db, uid, body):
    font = body.get("font") or ""
    if not isinstance(font, str):
        return 400, {"error": "that is not a font"}
    if font and font not in holds(db, uid):
        return 403, {"error": "not yours"}
    db.execute("INSERT INTO nick_font_worn (uid, font) VALUES (?, ?) ON CONFLICT(uid) DO UPDATE SET font = excluded.font",
               (uid, font))
    db.commit()
    return 200, mine(db, uid)


def public(db, stamped):
    fonts = [{"id": row[0], "title": row[1], "title_ru": row[2], "title_uk": row[3],
              "file": stamped(row[4]) if row[4] else "", "scale": row[5]}
             for row in db.execute("SELECT id, title, title_ru, title_uk, file, scale FROM nick_font"
                                   " WHERE live = 1 ORDER BY place, id")]
    everyone = holds(db)
    worn = {}
    for uid, font in db.execute("SELECT uid, font FROM nick_font_worn WHERE font != ''"):
        if font in everyone.get(uid, []):
            worn[uid] = font
    return fonts, worn


def give(db, uid, font):
    if not db.execute("SELECT 1 FROM nick_font WHERE id = ?", (font,)).fetchone():
        return False
    db.execute("INSERT OR IGNORE INTO nick_font_given (uid, font, given_at) VALUES (?,?,?)", (uid, font, int(time.time())))
    return True


def take(db, uid, font):
    db.execute("DELETE FROM nick_font_given WHERE uid = ? AND font = ?", (uid, font))


def save(db, fields, raw, icons):
    which = (fields.get("id") or "").strip().lower()
    if not NAMED.match(which):
        return "id: маленькие латинские буквы, цифры, _ и -"
    old = db.execute("SELECT file FROM nick_font WHERE id = ?", (which,)).fetchone()
    file = old[0] if old else ""
    if raw:
        if len(raw) > MOST_BYTES:
            return "файл больше 3 МБ"
        if raw[:4] not in (b"\x00\x01\x00\x00", b"OTTO", b"true"):
            return "это не TTF и не OTF"
        file = "font_%s.ttf" % which
        with open(os.path.join(icons, file), "wb") as handle:
            handle.write(raw)
    if not file and not any(b[0] == which for b in BUILTIN):
        return "нужен файл шрифта"
    try:
        scale = max(0.5, min(1.6, float(fields.get("scale") or 1.0)))
    except ValueError:
        return "масштаб: число"
    place = db.execute("SELECT COALESCE(MAX(place), 0) + 1 FROM nick_font").fetchone()[0]
    db.execute("INSERT INTO nick_font (id, title, title_ru, title_uk, file, scale, place, live) VALUES (?,?,?,?,?,?,?,1)"
               " ON CONFLICT(id) DO UPDATE SET title = excluded.title, title_ru = excluded.title_ru,"
               " title_uk = excluded.title_uk, file = excluded.file, scale = excluded.scale",
               (which, fields.get("title", ""), fields.get("title_ru", ""), fields.get("title_uk", ""), file, scale, place))
    db.commit()
    return "шрифт %s готов" % which


def toggle(db, which):
    db.execute("UPDATE nick_font SET live = 1 - live WHERE id = ?", (which,))
    db.commit()


def page_body(db):
    given = dict(db.execute("SELECT font, COUNT(*) FROM nick_font_given GROUP BY font").fetchall())
    worn = dict(db.execute("SELECT font, COUNT(*) FROM nick_font_worn WHERE font != '' GROUP BY font").fetchall())
    items = []
    for fid, title, title_ru, file, scale, live in db.execute(
            "SELECT id, title, title_ru, file, scale, live FROM nick_font ORDER BY place, id"):
        where = "свой файл" if file else "встроен в MargyT"
        extra = ""
        if fid == OWNER_FONT:
            extra = "<span class=chip>у владельца</span>"
        if fid == SUPPORTER_FONT:
            extra = "<span class=chip>у поддержавших</span>"
        if fid == QUEST_FONT:
            extra = "<span class=chip>за %d заданий</span>" % QUESTS_FOR_FONT
        items.append(
            "<div class=item%s><div class=main><div class=title>%s</div><div><span class=chip>%s</span><span class=chip>%s</span>"
            "<span class=chip>выдан %d</span><span class=chip>носят %d</span>%s</div></div><div class=side>"
            "<form method=post action='/admin/fonts/toggle'><input type=hidden name=id value='%s'>"
            "<button class='icon quiet' title='%s'><span class=ms>%s</span></button></form></div></div>"
            % ("" if live else " style='opacity:.5'", html.escape(title_ru or title or fid), html.escape(fid), where,
               given.get(fid, 0), worn.get(fid, 0), extra, html.escape(fid),
               "Скрыть" if live else "Показать", "toggle_on" if live else "toggle_off"))
    listed = "<div class=list>%s</div>" % "".join(items)
    return """
        <h1>Шрифты ников</h1>
        <p class=dim>Шрифт ника видят все, у кого MargyT 2.5.1 или новее. Владелец носит любой, поддержавшие получают «%s».
        Встроенные шрифты лежат в апк, новые сервер раздаёт сам.</p>
        %s
        <h2>Выдать или забрать</h2>
        <form method=post action='/admin/fonts/give' class=card>
          <label>id шрифта <input name=font required></label>
          <label>uid TikTok <input name=uid required inputmode=numeric></label>
          <div class=actions><button name=how value=give><span class=ms>add</span>Выдать</button>
          <button name=how value=take class=quiet><span class=ms>remove</span>Забрать</button></div>
        </form>
        <h2>Новый шрифт</h2>
        <form method=post action='/admin/fonts/new' enctype='multipart/form-data' class=card>
          <label>id <input name=id required placeholder='comic'></label>
          <label>Название <input name=title_ru placeholder='Комикс'></label>
          <label>Название (en) <input name=title placeholder='Comic'></label>
          <label>Название (uk) <input name=title_uk></label>
          <label>Масштаб (1 обычный) <input name=scale value=1></label>
          <label>Файл TTF или OTF, с кириллицей <input name=file type=file accept='.ttf,.otf'></label>
          <button>Добавить</button>
        </form>
    """ % (SUPPORTER_FONT, listed)
