import colorsys
import html
import os
import random
import re
import time

NAMED = re.compile(r"^[A-Za-z0-9._-]{1,40}$")
GIVE_WAIT = 5
UPGRADE_COST = 150
DEFAULT_PRICE = 300
MARKET_FEE = 0.05
MOST_PINNED = 6
REFUND_DAYS = 3
REFUND_SHARE = 0.5
SALE_MIN = 10
SALE_MAX = 1000000
use = {}

BACKDROPS = [
    ("mint", "Мята", "8DD1B0", "3E8F6E", 30),
    ("sky", "Небо", "8EC5FF", "3F6FC9", 30),
    ("peach", "Персик", "FFC09F", "E07A5F", 30),
    ("lilac", "Сирень", "C8B6FF", "7B61C9", 25),
    ("sand", "Песок", "E9D8A6", "B08D57", 25),
    ("graphite", "Графит", "6B6B6B", "232323", 20),
    ("cherry", "Вишня", "FF7A90", "A3203D", 15),
    ("ocean", "Океан", "4FD1C5", "1D4E89", 12),
    ("sunset", "Закат", "FFB347", "C2185B", 8),
    ("aurora", "Сияние", "7CFFCB", "6A3093", 5),
    ("gold", "Золото", "FFE082", "B8860B", 3),
    ("void", "Пустота", "2B1055", "000000", 2),
]
PATTERNS = [
    ("star", "Звёзды", 30),
    ("favorite_fill", "Сердца", 30),
    ("music_note", "Ноты", 25),
    ("public", "Планеты", 20),
    ("palette", "Палитры", 20),
    ("school", "Шапки", 15),
    ("mic", "Микрофоны", 15),
    ("bolt", "Молнии", 10),
    ("flare", "Вспышки", 8),
    ("verified", "Галочки", 5),
    ("workspace_premium", "Медали", 3),
    ("redeem", "Подарки", 2),
]


def rarity(table, key):
    total = sum(row[-1] for row in table)
    for row in table:
        if row[0] == key:
            return row[-1] / total
    return 1.0


def pick(table):
    roll = random.uniform(0, sum(row[-1] for row in table))
    for row in table:
        roll -= row[-1]
        if roll <= 0:
            return row
    return table[-1]


def hue(hex_colour):
    try:
        r, g, b = (int(hex_colour[i:i + 2], 16) / 255 for i in (0, 2, 4))
        h, l, s = colorsys.rgb_to_hls(r, g, b)
        return h, s
    except Exception:
        return None


def value(db, kind_row, backdrop, pattern):
    kind, total, price, colour = kind_row
    base = price if price > 0 else DEFAULT_PRICE
    made = made_count(db, kind)
    scarce = 1.0 + (min(2.0, 10.0 / total) if total > 0 else 0.0) + (0.3 if made < 10 else 0.0)
    worth = base * scarce
    if backdrop:
        worth *= 1.0 + 0.15 / max(0.01, rarity(BACKDROPS, backdrop)) / 10
        worth += UPGRADE_COST
    if pattern:
        worth *= 1.0 + 0.15 / max(0.01, rarity(PATTERNS, pattern)) / 10
    if backdrop and colour:
        mine, theirs = hue(colour), None
        for row in BACKDROPS:
            if row[0] == backdrop:
                theirs = hue(row[2])
        if mine and theirs and mine[1] > 0.15 and theirs[1] > 0.15:
            gap = abs(mine[0] - theirs[0])
            if min(gap, 1 - gap) < 0.06:
                worth *= 1.6
    return int(round(worth / 10.0) * 10)


def looks():
    return {
        "backdrops": [{"id": r[0], "name": r[1], "top": r[2], "bottom": r[3], "chance": round(rarity(BACKDROPS, r[0]) * 100, 1)} for r in BACKDROPS],
        "patterns": [{"id": r[0], "name": r[1], "chance": round(rarity(PATTERNS, r[0]) * 100, 1)} for r in PATTERNS],
        "upgrade": UPGRADE_COST,
    }


def prepare(db):
    db.executescript("""
        CREATE TABLE IF NOT EXISTS present_kind (
            id       TEXT PRIMARY KEY,
            title    TEXT NOT NULL DEFAULT '',
            title_ru TEXT NOT NULL DEFAULT '',
            title_uk TEXT NOT NULL DEFAULT '',
            image    TEXT NOT NULL DEFAULT '',
            colour   TEXT NOT NULL DEFAULT '',
            total    INTEGER NOT NULL DEFAULT 0,
            price    INTEGER NOT NULL DEFAULT 0,
            live     INTEGER NOT NULL DEFAULT 1,
            made     INTEGER NOT NULL DEFAULT 0
        );
        CREATE TABLE IF NOT EXISTS present (
            id      INTEGER PRIMARY KEY AUTOINCREMENT,
            kind    TEXT NOT NULL,
            num     INTEGER NOT NULL,
            owner   TEXT NOT NULL,
            got_at  INTEGER NOT NULL DEFAULT 0,
            origin  TEXT NOT NULL DEFAULT '',
            from_uid TEXT NOT NULL DEFAULT '',
            UNIQUE (kind, num)
        );
        CREATE INDEX IF NOT EXISTS present_owner ON present (owner);
    """)
    columns = [row[1] for row in db.execute("PRAGMA table_info(present)")]
    if "caption" not in columns:
        db.execute("ALTER TABLE present ADD COLUMN caption TEXT NOT NULL DEFAULT ''")
    if "backdrop" not in columns:
        db.execute("ALTER TABLE present ADD COLUMN backdrop TEXT NOT NULL DEFAULT ''")
    if "pattern" not in columns:
        db.execute("ALTER TABLE present ADD COLUMN pattern TEXT NOT NULL DEFAULT ''")
    for column in ("pinned", "worn", "sale", "sale_at", "hidden", "badge_place", "anon"):
        if column not in columns:
            db.execute("ALTER TABLE present ADD COLUMN %s INTEGER NOT NULL DEFAULT 0" % column)
    db.executescript("""
        CREATE TABLE IF NOT EXISTS present_log (
            id       INTEGER PRIMARY KEY AUTOINCREMENT,
            present  INTEGER NOT NULL,
            event    TEXT NOT NULL,
            from_uid TEXT NOT NULL DEFAULT '',
            to_uid   TEXT NOT NULL DEFAULT '',
            price    INTEGER NOT NULL DEFAULT 0,
            at       INTEGER NOT NULL DEFAULT 0
        );
        CREATE INDEX IF NOT EXISTS present_log_present ON present_log (present);
        CREATE INDEX IF NOT EXISTS present_log_from ON present_log (from_uid, at);
        CREATE INDEX IF NOT EXISTS present_sale ON present (sale);
    """)
    if "collectible" not in [row[1] for row in db.execute("PRAGMA table_info(present_kind)")]:
        db.execute("ALTER TABLE present_kind ADD COLUMN collectible INTEGER NOT NULL DEFAULT 1")
    db.executescript("""
        CREATE TABLE IF NOT EXISTS present_face (
            uid    TEXT PRIMARY KEY,
            name   TEXT NOT NULL DEFAULT '',
            handle TEXT NOT NULL DEFAULT '',
            avatar TEXT NOT NULL DEFAULT '',
            at     INTEGER NOT NULL DEFAULT 0
        );
    """)
    db.commit()


def made_count(db, kind):
    return db.execute("SELECT COUNT(*) FROM present WHERE kind = ?", (kind,)).fetchone()[0]


def left(db, row):
    total = row[1]
    if total <= 0:
        return -1
    return max(0, total - made_count(db, row[0]))


def kinds(db, stamped):
    out = []
    for row in db.execute("SELECT id, total, title, title_ru, title_uk, image, colour, price, live, collectible FROM present_kind ORDER BY made"):
        out.append({
            "id": row[0], "total": row[1], "left": left(db, row), "title": row[2], "title_ru": row[3],
            "title_uk": row[4], "image": stamped(row[5]), "colour": row[6], "price": row[7] if row[8] else 0,
            "live": bool(row[8]), "made": made_count(db, row[0]), "collectible": bool(row[9]),
        })
    return out


def face_of(db, uid, faces):
    if not uid:
        return None
    if uid not in faces:
        face = db.execute("SELECT name, handle, avatar FROM present_face WHERE uid = ?", (uid,)).fetchone()
        faces[uid] = {"name": face[0], "handle": face[1], "avatar": face[2]} if face else None
    return faces[uid]


def history(db, pid):
    owners = db.execute("SELECT COUNT(DISTINCT to_uid) FROM present_log WHERE present = ?", (pid,)).fetchone()[0]
    sold = db.execute("SELECT price FROM present_log WHERE present = ? AND event = 'market' ORDER BY id DESC LIMIT 1", (pid,)).fetchone()
    return max(1, owners), (sold[0] if sold else 0)


def shaped(db, row, kinds_by, faces, owner):
    pid, kind, num, got, origin, from_uid, caption, backdrop, pattern, pinned, worn, sale, hidden, anon = row
    sender = "" if anon else (from_uid or (owner if origin == "buy" else ""))
    one = {"id": pid, "kind": kind, "num": num, "got": got, "origin": origin, "from": sender, "caption": caption,
           "backdrop": backdrop, "pattern": pattern, "pinned": bool(pinned), "worn": bool(worn), "sale": sale,
           "hidden": bool(hidden), "owner": owner, "anon": bool(anon)}
    if kind in kinds_by and kinds_by[kind][4]:
        one["value"] = value(db, kinds_by[kind][:4], backdrop, pattern)
    elif kind in kinds_by:
        one["collectible"] = False
        one["worth"] = kinds_by[kind][2]
        left = REFUND_DAYS * 86400 - (int(time.time()) - got)
        if left > 0 and kinds_by[kind][2] > 0:
            one["refund"] = int(kinds_by[kind][2] * REFUND_SHARE)
            one["refund_left"] = left
    owners, sold = history(db, pid)
    one["owners"] = owners
    if sold:
        one["sold"] = sold
    face = face_of(db, sender, faces)
    if face:
        one["from_face"] = face
    return one


COLUMNS = "id, kind, num, got_at, origin, from_uid, caption, backdrop, pattern, pinned, worn, sale, hidden, anon"


def kinds_by_id(db):
    return {r[0]: r for r in db.execute("SELECT id, total, price, colour, collectible FROM present_kind")}


def of(db, uid, everything=False):
    kinds_by = kinds_by_id(db)
    faces = {}
    rows = db.execute("SELECT " + COLUMNS + " FROM present WHERE owner = ?" + ("" if everything else " AND hidden = 0") +
                      " ORDER BY pinned = 0, pinned, got_at DESC, id DESC", (uid,)).fetchall()
    return [shaped(db, row, kinds_by, faces, uid) for row in rows]


def total_of(presents_list):
    return sum(one.get("value", 0) or one.get("worth", 0) for one in presents_list)


def log(db, pid, event, from_uid, to_uid, price=0):
    db.execute("INSERT INTO present_log (present, event, from_uid, to_uid, price, at) VALUES (?,?,?,?,?,?)",
               (pid, event, from_uid or "", to_uid or "", int(price), int(time.time())))


def owned(db, uid, body):
    try:
        pid = int(body.get("present"))
    except Exception:
        return None, None
    row = db.execute("SELECT owner, kind, backdrop, sale FROM present WHERE id = ?", (pid,)).fetchone()
    if not row or row[0] != uid:
        return pid, None
    return pid, row


def pin(db, uid, body):
    pid, row = owned(db, uid, body)
    if row is None:
        return 403, {"error": "not yours"}
    if body.get("on"):
        count = db.execute("SELECT COUNT(*) FROM present WHERE owner = ? AND pinned > 0 AND id != ?", (uid, pid)).fetchone()[0]
        if count >= MOST_PINNED:
            return 409, {"error": "too many pinned", "most": MOST_PINNED}
        db.execute("UPDATE present SET pinned = ? WHERE id = ?", (int(time.time()), pid))
    else:
        db.execute("UPDATE present SET pinned = 0 WHERE id = ?", (pid,))
    db.commit()
    return 200, {"ok": True}


def wear(db, uid, body):
    pid, row = owned(db, uid, body)
    if row is None:
        return 403, {"error": "not yours"}
    if body.get("on") and not row[2]:
        return 412, {"error": "upgrade first"}
    db.execute("UPDATE present SET worn = 0 WHERE owner = ?", (uid,))
    if body.get("on"):
        db.execute("UPDATE present SET worn = 1, hidden = 0, badge_place = 999 WHERE id = ?", (pid,))
    db.commit()
    return 200, {"ok": True}


def hide(db, uid, body):
    pid, row = owned(db, uid, body)
    if row is None:
        return 403, {"error": "not yours"}
    if body.get("on"):
        db.execute("UPDATE present SET hidden = 1, worn = 0, pinned = 0 WHERE id = ?", (pid,))
    else:
        db.execute("UPDATE present SET hidden = 0 WHERE id = ?", (pid,))
    db.commit()
    return 200, {"ok": True}


def refund(db, uid, body):
    pid, row = owned(db, uid, body)
    if row is None:
        return 403, {"error": "not yours"}
    kind = db.execute("SELECT price, collectible FROM present_kind WHERE id = ?", (row[1],)).fetchone()
    if not kind or kind[1]:
        return 406, {"error": "collectible"}
    got = db.execute("SELECT got_at, num FROM present WHERE id = ?", (pid,)).fetchone()
    if int(time.time()) - got[0] > REFUND_DAYS * 86400:
        return 410, {"error": "too late"}
    back = int(kind[0] * REFUND_SHARE)
    db.execute("DELETE FROM present WHERE id = ?", (pid,))
    log(db, pid, "refund", uid, "", back)
    coins = use["coins"]
    if back > 0:
        coins.add(db, uid, back, "refund", row[1])
    db.commit()
    return 200, {"ok": True, "coins": back, "balance": coins.balance(db, uid)}


def own(db, uid, body):
    listed = of(db, uid, True)
    return 200, {"uid": uid, "presents": listed, "total": total_of(listed)}


def worn_of(db, uid):
    row = db.execute("SELECT id, badge_place FROM present WHERE owner = ? AND worn = 1 AND backdrop != ''", (uid,)).fetchone()
    return ("gift_%d" % row[0], row[1]) if row else None


def place_worn(db, uid, badge, place, hidden):
    if not badge.startswith("gift_"):
        return False
    try:
        pid = int(badge[5:])
    except ValueError:
        return True
    if hidden:
        db.execute("UPDATE present SET worn = 0 WHERE id = ? AND owner = ?", (pid, uid))
    else:
        db.execute("UPDATE present SET badge_place = ? WHERE id = ? AND owner = ? AND worn = 1", (place, pid, uid))
    return True


def worn_badges(db, stamped):
    out = {}
    kinds_by = kinds_by_id(db)
    faces = {}
    rows = db.execute("SELECT p." + COLUMNS.replace(", ", ", p.") + ", p.owner, p.badge_place, k.title, k.title_ru, k.title_uk, k.image"
                      " FROM present p JOIN present_kind k ON k.id = p.kind"
                      " WHERE p.worn = 1 AND p.backdrop != '' AND k.image != ''").fetchall()
    for row in rows:
        owner, place, title, title_ru, title_uk, image = row[14:]
        key = "gift_%d" % row[0]
        out[key] = {
            "id": key, "colour": "", "image": stamped(image),
            "title": title or title_ru or row[1], "title_ru": title_ru or title or row[1], "title_uk": title_uk or title_ru or row[1],
            "text": "", "button": "", "users": [owner], "place": place,
            "present": shaped(db, row[:14], kinds_by, faces, owner),
        }
        for look in BACKDROPS:
            if look[0] == row[7]:
                out[key]["present"]["backdrop_colours"] = [look[2], look[3]]
    return out


def sell(db, uid, body):
    pid, row = owned(db, uid, body)
    if row is None:
        return 403, {"error": "not yours"}
    try:
        price = int(body.get("price") or 0)
    except Exception:
        return 400, {"error": "price"}
    if price <= 0:
        db.execute("UPDATE present SET sale = 0, sale_at = 0 WHERE id = ?", (pid,))
        db.commit()
        return 200, {"ok": True}
    if not row[2]:
        return 412, {"error": "upgrade first"}
    if price < SALE_MIN or price > SALE_MAX:
        return 400, {"error": "price"}
    remember_face(db, uid, body)
    db.execute("UPDATE present SET sale = ?, sale_at = ? WHERE id = ?", (price, int(time.time()), pid))
    db.commit()
    return 200, {"ok": True, "fee": int(price * MARKET_FEE)}


SORTS = {
    "cheap": "p.sale ASC, p.sale_at DESC",
    "dear": "p.sale DESC, p.sale_at DESC",
    "new": "p.sale_at DESC",
    "number": "p.num ASC",
}


def market(db, query):
    where, args = ["p.sale > 0"], []
    for field, column in (("kind", "p.kind"), ("backdrop", "p.backdrop"), ("pattern", "p.pattern")):
        wanted = str(query.get(field) or "")
        if wanted:
            where.append(column + " = ?")
            args.append(wanted)
    order = SORTS.get(str(query.get("sort") or "cheap"), SORTS["cheap"])
    kinds_by = kinds_by_id(db)
    faces = {}
    rows = db.execute("SELECT p.id, p.kind, p.num, p.got_at, p.origin, p.from_uid, p.caption, p.backdrop, p.pattern,"
                      " p.pinned, p.worn, p.sale, p.hidden, p.anon, p.owner FROM present p WHERE " + " AND ".join(where)
                      + " ORDER BY " + order + " LIMIT 90", args).fetchall()
    items = []
    for row in rows:
        one = shaped(db, row[:14], kinds_by, faces, row[14])
        one["seller"] = row[14]
        seller = face_of(db, row[14], faces)
        if seller:
            one["seller_face"] = seller
        items.append(one)
    stats = db.execute("SELECT MIN(p.sale), COUNT(*) FROM present p WHERE " + " AND ".join(where), args).fetchone()
    floors = {kind: low for kind, low in db.execute("SELECT kind, MIN(sale) FROM present WHERE sale > 0 GROUP BY kind")}
    return {"items": items, "floor": stats[0] or 0, "count": stats[1], "floors": floors, "fee": MARKET_FEE}


def purchase(db, uid, body):
    try:
        pid = int(body.get("present"))
        expected = int(body.get("price") or 0)
    except Exception:
        return 400, {"error": "which present"}
    row = db.execute("SELECT owner, sale, kind, num FROM present WHERE id = ?", (pid,)).fetchone()
    if not row or row[1] <= 0:
        return 410, {"error": "not on sale"}
    seller, price = row[0], row[1]
    to = str(body.get("to") or uid)
    if not re.match(r"^[0-9]{3,25}$", to):
        return 400, {"error": "to whom"}
    if seller == uid or seller == to:
        return 409, {"error": "yours already"}
    if expected and expected != price:
        return 409, {"error": "price changed", "price": price}
    coins = use["coins"]
    if coins.balance(db, uid) < price:
        return 402, {"error": "not enough coins"}
    remember_face(db, uid, body)
    fee = int(price * MARKET_FEE)
    now = int(time.time())
    gift = to != uid
    db.execute("UPDATE present SET owner = ?, from_uid = ?, got_at = ?, origin = ?, pinned = 0, worn = 0,"
               " sale = 0, sale_at = 0, hidden = 0, anon = ? WHERE id = ?",
               (to, uid if gift else seller, now, "gift" if gift else "market", 1 if gift and body.get("anon") else 0, pid))
    coins.add(db, uid, -price, "market_buy", "%s #%d" % (row[2], row[3]))
    coins.add(db, seller, price - fee, "market_sell", "%s #%d" % (row[2], row[3]))
    log(db, pid, "market", seller, uid, price)
    if gift:
        log(db, pid, "gift", uid, to)
    db.commit()
    return 200, {"ok": True, "balance": coins.balance(db, uid)}


def mint_possible(db, kind):
    row = db.execute("SELECT total FROM present_kind WHERE id = ?", (kind,)).fetchone()
    return bool(row) and (row[0] <= 0 or made_count(db, kind) < row[0])


def mint(db, kind, owner, origin, from_uid="", caption="", anon=0, beyond=False):
    row = db.execute("SELECT id, total FROM present_kind WHERE id = ?", (kind,)).fetchone()
    if not row:
        return None
    if not beyond and row[1] > 0 and made_count(db, kind) >= row[1]:
        return None
    num = (db.execute("SELECT MAX(num) FROM present WHERE kind = ?", (kind,)).fetchone()[0] or 0) + 1
    cur = db.execute("INSERT INTO present (kind, num, owner, got_at, origin, from_uid, caption, anon) VALUES (?,?,?,?,?,?,?,?)",
                     (kind, num, owner, int(time.time()), origin, from_uid, caption, 1 if anon else 0))
    log(db, cur.lastrowid, "gift" if from_uid else origin, from_uid, owner)
    return {"id": cur.lastrowid, "kind": kind, "num": num}


def remember_face(db, uid, body):
    face = body.get("face")
    if not isinstance(face, dict):
        return
    def clean(value, most):
        value = re.sub(r"[\x00-\x1f\x7f]", "", str(value or ""))
        return value[:most]
    avatar = clean(face.get("avatar"), 600)
    if avatar and not re.match(r"^https://[a-z0-9.-]+\.(tiktokcdn[a-z0-9-]*\.com|tiktokcdn\.com|ibyteimg\.com|byteimg\.com|muscdn\.com)/", avatar):
        avatar = ""
    db.execute("INSERT INTO present_face (uid, name, handle, avatar, at) VALUES (?,?,?,?,?) ON CONFLICT(uid) DO UPDATE SET"
               " name = excluded.name, handle = excluded.handle, avatar = excluded.avatar, at = excluded.at",
               (uid, clean(face.get("name"), 60), clean(face.get("handle"), 40), avatar, int(time.time())))


def buy(db, uid, body):
    kind = str(body.get("kind") or "")
    row = db.execute("SELECT id, total, price, live FROM present_kind WHERE id = ?", (kind,)).fetchone()
    if not row or not row[3]:
        return 404, {"error": "no such present"}
    price = row[2]
    if price <= 0:
        return 403, {"error": "not for sale"}
    if row[1] > 0 and made_count(db, kind) >= row[1]:
        return 410, {"error": "sold out"}
    to = str(body.get("to") or uid)
    if not re.match(r"^[0-9]{3,25}$", to):
        return 400, {"error": "to whom"}
    caption = re.sub(r"[\x00-\x1f\x7f\u200b-\u200f\u202a-\u202e\u2066-\u2069]", "", str(body.get("caption") or ""))
    caption = " ".join(caption.split())[:60]
    coins = use["coins"]
    if coins.balance(db, uid) < price:
        return 402, {"error": "not enough coins"}
    remember_face(db, uid, body)
    made = mint(db, kind, to, "buy" if to == uid else "gift", "" if to == uid else uid, caption, bool(body.get("anon")))
    if made is None:
        return 410, {"error": "sold out"}
    coins.add(db, uid, -price, "present", "%s #%d" % (kind, made["num"]))
    db.commit()
    return 200, {"present": made, "balance": coins.balance(db, uid)}


def upgrade(db, uid, body):
    try:
        pid = int(body.get("present"))
    except Exception:
        return 400, {"error": "which present"}
    row = db.execute("SELECT owner, kind, backdrop FROM present WHERE id = ?", (pid,)).fetchone()
    if not row or row[0] != uid:
        return 403, {"error": "not yours"}
    collectible = db.execute("SELECT collectible FROM present_kind WHERE id = ?", (row[1],)).fetchone()
    if collectible and not collectible[0]:
        return 406, {"error": "not collectible"}
    if row[2]:
        return 409, {"error": "already upgraded"}
    coins = use["coins"]
    if coins.balance(db, uid) < UPGRADE_COST:
        return 402, {"error": "not enough coins"}
    backdrop, pattern = pick(BACKDROPS)[0], pick(PATTERNS)[0]
    db.execute("UPDATE present SET backdrop = ?, pattern = ? WHERE id = ?", (backdrop, pattern, pid))
    coins.add(db, uid, -UPGRADE_COST, "upgrade", "%s %d" % (row[1], pid))
    log(db, pid, "upgrade", uid, uid)
    kind_row = db.execute("SELECT id, total, price, colour FROM present_kind WHERE id = ?", (row[1],)).fetchone()
    db.commit()
    return 200, {"backdrop": backdrop, "pattern": pattern, "value": value(db, kind_row, backdrop, pattern) if kind_row else 0,
                 "balance": coins.balance(db, uid)}


def give(db, uid, body):
    try:
        pid = int(body.get("present"))
    except Exception:
        return 400, {"error": "which present"}
    to = str(body.get("to") or "")
    if not re.match(r"^[0-9]{3,25}$", to) or to == uid:
        return 400, {"error": "to whom"}
    row = db.execute("SELECT owner, got_at, backdrop FROM present WHERE id = ?", (pid,)).fetchone()
    if not row or row[0] != uid:
        return 403, {"error": "not yours"}
    if not row[2]:
        return 412, {"error": "upgrade first"}
    if int(time.time()) - row[1] < GIVE_WAIT:
        return 429, {"error": "too often"}
    remember_face(db, uid, body)
    db.execute("UPDATE present SET owner = ?, from_uid = ?, got_at = ?, origin = 'gift', pinned = 0, worn = 0,"
               " sale = 0, sale_at = 0, hidden = 0, anon = ? WHERE id = ?", (to, uid, int(time.time()), 1 if body.get("anon") else 0, pid))
    log(db, pid, "give", uid, to)
    db.commit()
    return 200, {"ok": True}


def page_body(db, stamped):
    items = []
    for k in kinds(db, stamped):
        picture = ("<img src='/api/icon/%s' style='width:48px;height:48px;border-radius:12px;margin-right:12px'>" % html.escape(k["image"])) if k["image"] else ""
        total = "всего %d, осталось %d" % (k["total"], k["left"]) if k["total"] > 0 else "без ограничения"
        if not k["collectible"]:
            total = "неколлекционный, без номеров"
        price = ("цена: %d марги-коинов" % k["price"]) if k["price"] > 0 else "не продаётся, только коды и выдача"
        items.append(
            "<div class=item%s><div class=main style='display:flex;align-items:center'>%s<div><div class=title>%s</div>"
            "<div><span class=chip>%s</span><span class=chip>выдано %d</span><span class=chip>%s</span>%s</div></div></div><div class=side>"
            "<form method=post action='/admin/presents/toggle'><input type=hidden name=id value='%s'>"
            "<button class='icon quiet' title='%s'><span class=ms>%s</span></button></form></div></div>"
            % ("" if k["live"] else " style='opacity:.5'", picture, html.escape(k["title_ru"] or k["title"] or k["id"]),
               html.escape(k["id"]), k["made"], total, price, "" if k["live"] else "<span class='chip bad'>скрыт</span>",
               html.escape(k["id"]), "Скрыть" if k["live"] else "Показать", "toggle_on" if k["live"] else "toggle_off"))
    listed = ("<div class=list>%s</div>" % "".join(items)) if items else "<div class=empty>подарков пока нет</div>"
    return """
        <h1>Подарки</h1>
        <p class=dim>Подарок выпускается тиражом: у каждого экземпляра свой номер. Цена в марги-коинах.
        Цена 0: только по промокоду или выдаче отсюда.</p>
        %s
        <h2>Новый подарок</h2>
        <form method=post action='/admin/presents/new' enctype='multipart/form-data' class=card>
          <label>id <input name=id required placeholder='tilcayo'></label>
          <label>Название <input name=title_ru placeholder='Тилкайо'></label>
          <label>Название (en) <input name=title placeholder='Tilcayo'></label>
          <label>Название (uk) <input name=title_uk></label>
          <label>Цвет <input name=colour placeholder='8DD1B0'></label>
          <label>Тираж (0 без ограничения) <input name=total type=number min=0 value=20></label>
          <label>Цена в марги-коинах (0 не продаётся) <input name=price type=number min=0 value=300></label>
          <label><input type=checkbox name=collectible value=1 checked> Коллекционный (номер, тираж, улучшение)</label>
          <label>Картинка PNG <input name=picture type=file accept='image/png'></label>
          <button>Выпустить</button>
        </form>
        <h2>Выдать подарок</h2>
        <form method=post action='/admin/presents/give' class=card>
          <label>id подарка <input name=kind required></label>
          <label>uid TikTok <input name=uid required></label>
          <button>Выдать</button>
        </form>
    """ % listed


def save_kind(db, fields, picture_bytes, icons):
    which = fields.get("id", "")
    if not NAMED.match(which):
        return "id: буквы, цифры, точка, дефис"
    picture = ""
    if picture_bytes:
        picture = "present_" + which + ".png"
        with open(os.path.join(icons, picture), "wb") as handle:
            handle.write(picture_bytes)
    old = db.execute("SELECT image FROM present_kind WHERE id = ?", (which,)).fetchone()
    if not picture and old:
        picture = old[0]
    try:
        total = max(0, int(fields.get("total") or 0))
        price = max(0, int(fields.get("price") or 0))
    except ValueError:
        return "тираж и цена: числа"
    collectible = 1 if fields.get("collectible") else 0
    if not collectible:
        total = 0
    db.execute("INSERT INTO present_kind (id, title, title_ru, title_uk, image, colour, total, price, live, made, collectible)"
               " VALUES (?,?,?,?,?,?,?,?,1,?,?) ON CONFLICT(id) DO UPDATE SET title=excluded.title,"
               " title_ru=excluded.title_ru, title_uk=excluded.title_uk, image=excluded.image, colour=excluded.colour,"
               " total=excluded.total, price=excluded.price, collectible=excluded.collectible",
               (which, fields.get("title", ""), fields.get("title_ru", ""), fields.get("title_uk", ""), picture,
                fields.get("colour", "").lstrip("#"), total, price, int(time.time()), collectible))
    db.commit()
    return "подарок %s готов" % which


def toggle(db, which):
    db.execute("UPDATE present_kind SET live = 1 - live WHERE id = ?", (which,))
    db.commit()
