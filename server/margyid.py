import hmac
import json
import os
import re
import sqlite3
import time
import urllib.error
import urllib.request

import coins
import fonts
import gram
import patcher

BADGE = "margyid"
ID_URL = os.environ.get("MARGYT_ID_URL", "http://127.0.0.1:8097")
KEY_FILE = os.environ.get("MARGYT_ID_KEY", "/opt/margyt/margyid.key")
GRAM_BADGES_FILE = os.environ.get(
    "MARGYT_GRAM_BADGES",
    os.path.join(os.path.dirname(os.path.abspath(__file__)), "gram_badges.json"),
)
UID_RE = re.compile(r"^[0-9]{1,24}$")

BADGE_ROW = {
    "id": BADGE,
    "colour": "2EC476",
    "image": "margyid.png",
    "title": "Margy ID",
    "title_ru": "Margy ID",
    "title_uk": "Margy ID",
    "text": "Linked TikTok account to Margy ID",
    "text_ru": "Привязал аккаунт TikTok к Margy ID",
    "text_uk": "Прив’язав акаунт TikTok до Margy ID",
    "button": "Got it",
    "claimable": 0,
}


def prepare(db):
    if not db.execute("SELECT 1 FROM badge WHERE id = ?", (BADGE,)).fetchone():
        keys = sorted(BADGE_ROW)
        db.execute(
            "INSERT INTO badge (%s) VALUES (%s)" % (", ".join(keys), ",".join("?" * len(keys))),
            [BADGE_ROW[key] for key in keys],
        )


def _key():
    env = os.environ.get("MARGYT_ID_KEY_VALUE", "").strip()
    if env:
        return env
    try:
        with open(KEY_FILE, encoding="utf-8") as handle:
            return handle.read().strip()
    except OSError:
        return ""


def _check_key(provided):
    expected = _key()
    return bool(expected and provided and hmac.compare_digest(provided.strip(), expected))


def _call_id(path, payload):
    secret = _key()
    if not secret:
        return 503, {"error": "Margy ID не настроен"}
    req = urllib.request.Request(
        ID_URL.rstrip("/") + path,
        data=json.dumps(payload).encode("utf-8"),
        method="POST",
        headers={"Content-Type": "application/json", "X-Internal-Key": secret},
    )
    try:
        with urllib.request.urlopen(req, timeout=8) as resp:
            raw = resp.read()
            return resp.status, json.loads(raw) if raw else {}
    except urllib.error.HTTPError as err:
        raw = err.read()
        try:
            return err.code, json.loads(raw)
        except Exception:
            return err.code, {"error": "Margy ID отклонил запрос"}
    except Exception:
        return 503, {"error": "Margy ID сейчас недоступен"}


def _table_exists(db, name):
    row = db.execute("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", (name,)).fetchone()
    return row is not None


def _has_supporter_perk(db, uid):
    if not _table_exists(db, "perk"):
        return False
    return db.execute("SELECT 1 FROM perk WHERE uid = ? AND perk = 'supporter'", (uid,)).fetchone() is not None


def _held_frame_ids(db, uid, held_badges=None):
    if not _table_exists(db, "frame"):
        return [], set(), {}
    rows = db.execute(
        "SELECT id, COALESCE(image, ''), COALESCE(NULLIF(title_ru, ''), title, id), COALESCE(badge, '') "
        "FROM frame ORDER BY place, id"
    ).fetchall()
    if held_badges is None:
        held_badges = {r[0] for r in db.execute("SELECT badge FROM held WHERE uid = ?", (uid,))}
    has_perk = _has_supporter_perk(db, uid)
    direct = set()
    if _table_exists(db, "frame_given"):
        direct = {r[0] for r in db.execute("SELECT frame FROM frame_given WHERE uid = ?", (uid,))}
    held_ids = []
    meta = {}
    for fid, image, title, badge in rows:
        by_badge = bool(badge and (badge in held_badges or (badge == "supporter" and has_perk)))
        is_direct = fid in direct
        if is_direct or by_badge:
            held_ids.append(fid)
            meta[fid] = {
                "id": fid,
                "title": title,
                "image": image,
                "direct": is_direct,
                "via_badge": badge if (by_badge and not is_direct) else "",
            }
    return held_ids, direct, meta


def _wearing_frame(holds, choice):
    if choice is None:
        return holds[0] if holds else ""
    if choice == "":
        return ""
    return choice if choice in holds else (holds[0] if holds else "")


def _frames_for_uid(db, uid, held_badges=None):
    held_ids, _direct, meta = _held_frame_ids(db, uid, held_badges)
    if not held_ids:
        return []
    choice = None
    if _table_exists(db, "worn"):
        row = db.execute("SELECT frame FROM worn WHERE uid = ?", (uid,)).fetchone()
        if row is not None:
            choice = row[0]
    worn_id = _wearing_frame(held_ids, choice)
    out = []
    for fid in held_ids:
        item = dict(meta[fid])
        item["worn"] = fid == worn_id
        out.append(item)
    return out


def _fonts_for_uid(db, uid, held_badges=None):
    if not _table_exists(db, "nick_font"):
        return []
    if held_badges is None:
        held_badges = {r[0] for r in db.execute("SELECT badge FROM held WHERE uid = ?", (uid,))}
    rows = db.execute(
        "SELECT id, COALESCE(NULLIF(title_ru, ''), title, id) FROM nick_font WHERE live = 1 ORDER BY place, id"
    ).fetchall()
    order = [r[0] for r in rows]
    titles = {r[0]: r[1] for r in rows}
    direct = set()
    if _table_exists(db, "nick_font_given"):
        direct = {r[0] for r in db.execute("SELECT font FROM nick_font_given WHERE uid = ?", (uid,))}
    has_perk = _has_supporter_perk(db, uid)
    supporter = ("supporter" in held_badges) or has_perk
    quests = fonts.quests_done(db, uid) if _table_exists(db, "coin_claim") else 0
    is_owner = "owner" in held_badges
    held_set = set(direct)
    if supporter:
        held_set.add(fonts.SUPPORTER_FONT)
    if quests >= fonts.QUESTS_FOR_FONT:
        held_set.add(fonts.QUEST_FONT)
    if is_owner:
        held_set.update(order)
    held_ids = [fid for fid in order if fid in held_set]
    if not held_ids:
        return []
    worn_id = ""
    if _table_exists(db, "nick_font_worn"):
        row = db.execute("SELECT font FROM nick_font_worn WHERE uid = ?", (uid,)).fetchone()
        if row and row[0] in held_ids:
            worn_id = row[0]
    out = []
    for fid in held_ids:
        is_direct = fid in direct
        via = ""
        if not is_direct:
            if fid == fonts.SUPPORTER_FONT and supporter:
                via = "badge:supporter"
            elif fid == fonts.QUEST_FONT and quests >= fonts.QUESTS_FOR_FONT:
                via = "quests"
            elif is_owner:
                via = "badge:owner"
        out.append({
            "id": fid,
            "title": titles.get(fid, fid),
            "worn": fid == worn_id,
            "direct": is_direct,
            "via": via,
        })
    return out


def _dedupe_ids(raw):
    if not isinstance(raw, list):
        return []
    seen = set()
    out = []
    for item in raw:
        val = str(item or "").strip()
        if val and val not in seen:
            seen.add(val)
            out.append(val)
    return out


def status(db, uid, body):
    code, out = _call_id("/internal/tt-status", {"uid": uid})
    if code != 200:
        return code, out
    return 200, out


def ticket(db, uid, body):
    row = db.execute("SELECT name FROM owner WHERE uid = ?", (uid,)).fetchone()
    handle = str(body.get("handle") or "").strip().lstrip("@")
    if not handle and row and row[0]:
        handle = str(row[0]).strip().lstrip("@")
    nickname = str(body.get("nickname") or "").strip()[:80]
    avatar = str(body.get("avatar") or "").strip()[:512]
    bal = coins.balance(db, uid)
    code, out = _call_id(
        "/internal/tt-ticket",
        {
            "uid": uid,
            "handle": handle[:64],
            "nickname": nickname,
            "avatar": avatar,
            "coins": int(bal),
        },
    )
    if code != 200:
        return code, out
    return 200, out


def internal_grant(db, body, key_header):
    if not _check_key(key_header):
        return 403, {"error": "forbidden"}
    uid = str(body.get("uid") or "").strip()
    if not UID_RE.fullmatch(uid):
        return 400, {"error": "bad uid"}
    prepare(db)
    db.execute(
        "INSERT OR IGNORE INTO held (uid, badge, given_at) VALUES (?, ?, ?)",
        (uid, BADGE, int(time.time())),
    )
    db.commit()
    return 200, {"ok": True}


def internal_revoke(db, body, key_header):
    if not _check_key(key_header):
        return 403, {"error": "forbidden"}
    uid = str(body.get("uid") or "").strip()
    if not UID_RE.fullmatch(uid):
        return 400, {"error": "bad uid"}
    db.execute("DELETE FROM held WHERE uid = ? AND badge = ?", (uid, BADGE))
    db.commit()
    return 200, {"ok": True}


def internal_tt_info(db, body, key_header):
    if not _check_key(key_header):
        return 403, {"error": "forbidden"}
    uids = body.get("uids")
    if not isinstance(uids, list):
        return 400, {"error": "uids"}
    accounts = {}
    for raw in uids[:50]:
        uid = str(raw or "").strip()
        if not UID_RE.fullmatch(uid):
            continue
        owner_row = db.execute("SELECT name, proved FROM owner WHERE uid = ?", (uid,)).fetchone()
        held_rows = db.execute(
            "SELECT h.badge, COALESCE(NULLIF(b.title_ru, ''), b.title, h.badge), "
            "COALESCE(b.colour, ''), COALESCE(b.image, ''), COALESCE(h.shown, 1) "
            "FROM held h LEFT JOIN badge b ON b.id = h.badge WHERE h.uid = ? ORDER BY h.place ASC, h.given_at ASC",
            (uid,),
        ).fetchall()
        held_set = {r[0] for r in held_rows}
        has_badge = BADGE in held_set
        all_badges = [
            {
                "id": r[0],
                "title": r[1],
                "colour": r[2],
                "image": r[3],
                "shown": bool(r[4]),
                "transferable": r[0] != BADGE,
            }
            for r in held_rows
        ]
        transferable = [b for b in all_badges if b["transferable"]]
        frames_list = _frames_for_uid(db, uid, held_set)
        fonts_list = _fonts_for_uid(db, uid, held_set)
        accounts[uid] = {
            "handle": (owner_row[0] or "") if owner_row else "",
            "proved": bool(owner_row[1]) if owner_row else False,
            "coins": int(coins.balance(db, uid)),
            "badges_count": len(all_badges),
            "transferable_badges_count": len(transferable),
            "badges": transferable,
            "all_badges": all_badges,
            "frames": frames_list,
            "fonts": fonts_list,
            "transferable_frames_count": sum(1 for f in frames_list if f["direct"]),
            "transferable_fonts_count": sum(1 for f in fonts_list if f["direct"]),
            "has_margyid_badge": has_badge,
        }
    return 200, {"accounts": accounts}


def internal_transfer_badges(db, body, key_header):
    if not _check_key(key_header):
        return 403, {"error": "forbidden"}
    from_uid = str(body.get("from_uid") or "").strip()
    to_uid = str(body.get("to_uid") or "").strip()
    if not UID_RE.fullmatch(from_uid) or not UID_RE.fullmatch(to_uid) or from_uid == to_uid:
        return 400, {"error": "Укажите два разных аккаунта TikTok"}

    selective = any(k in body for k in ("badges", "frames", "fonts"))
    if selective:
        req_badges = _dedupe_ids(body.get("badges"))
        req_frames = _dedupe_ids(body.get("frames"))
        req_fonts = _dedupe_ids(body.get("fonts"))
        if BADGE in req_badges:
            return 400, {"error": "Значок Margy ID нельзя переносить отдельно"}
    else:
        req_badges = [
            r[0]
            for r in db.execute(
                "SELECT badge FROM held WHERE uid = ? AND badge != ? ORDER BY place ASC, given_at ASC",
                (from_uid, BADGE),
            ).fetchall()
        ]
        req_frames = []
        req_fonts = []

    if not req_badges and not req_frames and not req_fonts:
        return 400, {"error": "Выберите хотя бы один значок, рамку или шрифт для переноса"}

    held_map = {
        r[0]: (r[1], r[2], r[3])
        for r in db.execute(
            "SELECT badge, shown, place, given_at FROM held WHERE uid = ? AND badge != ?",
            (from_uid, BADGE),
        ).fetchall()
    }
    for bid in req_badges:
        if bid not in held_map:
            return 400, {"error": "Значок «%s» не найден на исходном аккаунте" % bid}

    frame_map = {}
    if _table_exists(db, "frame_given"):
        frame_map = {
            r[0]: r[1]
            for r in db.execute("SELECT frame, given_at FROM frame_given WHERE uid = ?", (from_uid,)).fetchall()
        }
    for fid in req_frames:
        if fid not in frame_map:
            return 400, {"error": "Рамка «%s» не найдена для переноса на исходном аккаунте" % fid}

    font_map = {}
    if _table_exists(db, "nick_font_given"):
        font_map = {
            r[0]: r[1]
            for r in db.execute("SELECT font, given_at FROM nick_font_given WHERE uid = ?", (from_uid,)).fetchall()
        }
    for font_id in req_fonts:
        if font_id not in font_map:
            return 400, {"error": "Шрифт «%s» не найден для переноса на исходном аккаунте" % font_id}

    db.execute(
        "CREATE TABLE IF NOT EXISTS badge_transfer_log ("
        "id INTEGER PRIMARY KEY AUTOINCREMENT, from_uid TEXT NOT NULL, to_uid TEXT NOT NULL, "
        "badges TEXT NOT NULL, at INTEGER NOT NULL)"
    )

    moved_badges = []
    if req_badges:
        top_place = db.execute("SELECT COALESCE(MAX(place), 0) FROM held WHERE uid = ?", (to_uid,)).fetchone()[0]
        for idx, bid in enumerate(req_badges, start=1):
            shown, _place, given_at = held_map[bid]
            db.execute(
                "INSERT OR IGNORE INTO held (uid, badge, shown, place, given_at) VALUES (?, ?, ?, ?, ?)",
                (to_uid, bid, shown, top_place + idx, given_at),
            )
            db.execute("DELETE FROM held WHERE uid = ? AND badge = ?", (from_uid, bid))
            moved_badges.append(bid)

    moved_frames = []
    if req_frames:
        for fid in req_frames:
            db.execute(
                "INSERT OR IGNORE INTO frame_given (uid, frame, given_at) VALUES (?, ?, ?)",
                (to_uid, fid, frame_map[fid]),
            )
            db.execute("DELETE FROM frame_given WHERE uid = ? AND frame = ?", (from_uid, fid))
            moved_frames.append(fid)

    moved_fonts = []
    if req_fonts:
        for font_id in req_fonts:
            db.execute(
                "INSERT OR IGNORE INTO nick_font_given (uid, font, given_at) VALUES (?, ?, ?)",
                (to_uid, font_id, font_map[font_id]),
            )
            db.execute("DELETE FROM nick_font_given WHERE uid = ? AND font = ?", (from_uid, font_id))
            moved_fonts.append(font_id)

    if (moved_badges or moved_frames) and _table_exists(db, "worn"):
        remaining_frames, _, _ = _held_frame_ids(db, from_uid)
        worn_row = db.execute("SELECT frame FROM worn WHERE uid = ?", (from_uid,)).fetchone()
        if worn_row and worn_row[0] and worn_row[0] not in remaining_frames:
            db.execute("DELETE FROM worn WHERE uid = ?", (from_uid,))

    if (moved_badges or moved_fonts) and _table_exists(db, "nick_font_worn"):
        remaining_fonts = {f["id"] for f in _fonts_for_uid(db, from_uid)}
        worn_font_row = db.execute("SELECT font FROM nick_font_worn WHERE uid = ?", (from_uid,)).fetchone()
        if worn_font_row and worn_font_row[0] and worn_font_row[0] not in remaining_fonts:
            db.execute("DELETE FROM nick_font_worn WHERE uid = ?", (from_uid,))

    log_payload = {"badges": moved_badges, "frames": moved_frames, "fonts": moved_fonts}
    db.execute(
        "INSERT INTO badge_transfer_log (from_uid, to_uid, badges, at) VALUES (?, ?, ?, ?)",
        (from_uid, to_uid, json.dumps(log_payload, ensure_ascii=False), int(time.time())),
    )
    db.commit()
    total = len(moved_badges) + len(moved_frames) + len(moved_fonts)
    return 200, {
        "moved": moved_badges,
        "moved_badges": moved_badges,
        "moved_frames": moved_frames,
        "moved_fonts": moved_fonts,
        "count": total,
    }


def internal_gram_badges(body, key_header):
    if not _check_key(key_header):
        return 403, {"error": "forbidden"}
    raw_tg = body.get("tg_id")
    try:
        tg_id = int(raw_tg)
    except (TypeError, ValueError):
        return 400, {"error": "bad tg_id"}
    try:
        with open(GRAM_BADGES_FILE, encoding="utf-8") as handle:
            listed = json.load(handle)
    except Exception:
        listed = []

    items = []
    seen_ids = set()
    for entry in listed:
        if entry.get("peer") != tg_id:
            continue
        bid = str(entry.get("id") or entry.get("kind") or "").strip()
        if not bid or bid in seen_ids:
            continue
        seen_ids.add(bid)
        items.append({
            "id": bid,
            "title": entry.get("title_ru") or entry.get("title") or bid,
            "text": entry.get("about_ru") or entry.get("about") or "",
            "colour": str(entry.get("color") or "").lstrip("#"),
        })

    order = []
    hidden = set()
    try:
        gdb = gram.connect()
        try:
            is_sup = gdb.execute("SELECT 1 FROM supporter WHERE uid = ?", (tg_id,)).fetchone() is not None
            if is_sup and "supporter" not in seen_ids:
                seen_ids.add("supporter")
                items.append({
                    "id": "supporter",
                    "title": gram.SUPPORTER.get("title_ru") or gram.SUPPORTER.get("title"),
                    "text": gram.SUPPORTER.get("about_ru") or gram.SUPPORTER.get("about"),
                    "colour": str(gram.SUPPORTER.get("color") or "").lstrip("#"),
                })
            prefs = gdb.execute("SELECT ord, hidden FROM badge_prefs WHERE uid = ?", (tg_id,)).fetchone()
            if prefs:
                order = [w for w in (prefs[0] or "").split(",") if w]
                hidden = {w for w in (prefs[1] or "").split(",") if w}
        finally:
            gdb.close()
    except sqlite3.Error:
        pass

    rank = {bid: idx for idx, bid in enumerate(order)}
    items.sort(key=lambda item: (rank.get(item["id"], 999), item["id"]))
    for item in items:
        item["shown"] = item["id"] not in hidden

    store_supporter = False
    try:
        store_supporter = bool(patcher.supporter(tg_id))
    except Exception:
        pass

    return 200, {"badges": items, "store_supporter": store_supporter}


def internal_tg_owner(body, key_header):
    if not _check_key(key_header):
        return 403, {"error": "forbidden"}
    token = str(body.get("token") or "").strip()
    if not token:
        return 400, {"error": "token"}
    row = patcher.db().execute("SELECT who, name FROM token WHERE token = ?", (token,)).fetchone()
    if not row:
        return 404, {"error": "not found"}
    return 200, {"who": int(row[0]), "name": str(row[1] or "")}


def internal_coins_adjust(db, body, key_header):
    if not _check_key(key_header):
        return 403, {"error": "forbidden"}
    uid = str(body.get("uid") or "").strip()
    if not UID_RE.fullmatch(uid):
        return 400, {"error": "Некорректный TikTok uid"}
    try:
        delta = int(body.get("delta"))
    except (TypeError, ValueError):
        return 400, {"error": "Некорректная сумма марги-коинов"}
    if delta == 0 or abs(delta) > 1000000:
        return 400, {"error": "Сумма должна быть от 1 до 1 000 000 марги-коинов"}
    reason = str(body.get("reason") or "margyid_app").strip()[:40] or "margyid_app"
    note = str(body.get("note") or "").strip()[:120]
    try:
        db.isolation_level = None
        db.execute("BEGIN IMMEDIATE")
        cur_bal = int(coins.balance(db, uid))
        if delta < 0 and cur_bal < -delta:
            db.execute("ROLLBACK")
            return 400, {"error": "Недостаточно марги-коинов на выбранном аккаунте", "balance": cur_bal}
        coins.add(db, uid, delta, reason, note)
        new_bal = int(coins.balance(db, uid))
        db.execute("COMMIT")
        return 200, {"ok": True, "balance": new_bal}
    except sqlite3.Error:
        try:
            db.execute("ROLLBACK")
        except sqlite3.Error:
            pass
        return 503, {"error": "Не удалось выполнить операцию с марги-коинами"}
