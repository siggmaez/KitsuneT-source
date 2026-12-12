import html
import os
import random
import re
import sqlite3
import threading
import time
from datetime import datetime, timedelta, timezone

HERE = os.path.dirname(os.path.abspath(__file__))
DB = os.path.join(HERE, "giveaway.db")
BADGES = os.path.join(HERE, "badges.db")
MSK = timezone(timedelta(hours=3))
OWNER = 7826361017
MOST_WINNERS = 100
LONGEST = 7 * 24 * 3600
SHORTEST = 10
LOCK = threading.Lock()
DRAW = random.SystemRandom()
PARTS, PART = 3, 4


def connect():
    db = sqlite3.connect(DB, timeout=30)
    db.executescript("""
        CREATE TABLE IF NOT EXISTS giveaway (
            id         INTEGER PRIMARY KEY AUTOINCREMENT,
            code       TEXT NOT NULL,
            winners    INTEGER NOT NULL,
            ends       INTEGER NOT NULL,
            channel    TEXT NOT NULL,
            message_id INTEGER NOT NULL DEFAULT 0,
            started_by INTEGER NOT NULL DEFAULT 0,
            done       INTEGER NOT NULL DEFAULT 0,
            created    INTEGER NOT NULL DEFAULT 0
        );
        CREATE TABLE IF NOT EXISTS entry (
            giveaway INTEGER NOT NULL,
            tg_id    INTEGER NOT NULL,
            name     TEXT NOT NULL DEFAULT '',
            at       INTEGER NOT NULL DEFAULT 0,
            won      INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY (giveaway, tg_id)
        );
        CREATE TABLE IF NOT EXISTS setting (
            key   TEXT PRIMARY KEY,
            value TEXT NOT NULL DEFAULT ''
        );
    """)
    if "shown" not in [r[1] for r in db.execute("PRAGMA table_info(giveaway)")]:
        db.execute("ALTER TABLE giveaway ADD COLUMN shown INTEGER NOT NULL DEFAULT 0")
    if "prize" not in [r[1] for r in db.execute("PRAGMA table_info(giveaway)")]:
        db.execute("ALTER TABLE giveaway ADD COLUMN prize TEXT NOT NULL DEFAULT ''")
    if "codes" not in [r[1] for r in db.execute("PRAGMA table_info(giveaway)")]:
        db.execute("ALTER TABLE giveaway ADD COLUMN codes TEXT NOT NULL DEFAULT ''")
    if "code" not in [r[1] for r in db.execute("PRAGMA table_info(entry)")]:
        db.execute("ALTER TABLE entry ADD COLUMN code TEXT NOT NULL DEFAULT ''")
    return db


def button(gid, bot_name, count):
    label = "🎁 Участвовать (%d)" % count if count else "🎁 Участвовать"
    return {"inline_keyboard": [[{"text": label, "url": "https://t.me/%s?start=ga_%d" % (bot_name, gid)}]]}


def channel():
    db = connect()
    row = db.execute("SELECT value FROM setting WHERE key = 'channel'").fetchone()
    db.close()
    return row[0] if row else ""


def clock(stamp):
    return datetime.fromtimestamp(stamp, MSK).strftime("%H:%M")


def span(words):
    text = " ".join(words).lower().replace(",", ".")
    found = re.match(r"^(\d+(?:\.\d+)?)\s*([a-zа-яё]*)", text)
    if not found:
        return None, words
    number, unit = float(found.group(1)), found.group(2)
    if unit.startswith(("с", "s")):
        seconds = number
    elif unit.startswith(("ч", "h")):
        seconds = number * 3600
    elif unit.startswith(("д", "d")):
        seconds = number * 86400
    else:
        seconds = number * 60
    rest = text[found.end():].split()
    return int(seconds), rest


def tidy(code):
    plain = "".join(ch for ch in str(code or "").upper() if ch.isalnum())
    if len(plain) != PARTS * PART:
        return ""
    return "-".join(plain[i:i + PART] for i in range(0, len(plain), PART))


def remember(where):
    db = connect()
    db.execute("INSERT INTO setting (key, value) VALUES ('channel', ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value",
               (str(where),))
    db.commit()
    db.close()


def joined(update):
    chat = update.get("chat") or {}
    who = (update.get("from") or {}).get("id")
    status = (update.get("new_chat_member") or {}).get("status")
    if chat.get("type") == "channel" and who == OWNER and status == "administrator":
        remember(chat["id"])
        return chat
    return None


def code_left(code):
    try:
        db = sqlite3.connect("file:%s?mode=ro" % BADGES, uri=True, timeout=30)
        row = db.execute("SELECT uses_max, uses, off FROM gift WHERE code = ?", (code,)).fetchone()
        db.close()
    except Exception:
        return None
    if not row or row[2]:
        return None
    if not row[0]:
        return -1
    return max(0, row[0] - row[1])


def plural(n, one, few, many):
    if n % 10 == 1 and n % 100 != 11:
        return one
    if 2 <= n % 10 <= 4 and not 12 <= n % 100 <= 14:
        return few
    return many


def names(db, table, ids):
    out = []
    for one in ids:
        try:
            row = db.execute("SELECT title_ru, title FROM %s WHERE id = ?" % table, (one,)).fetchone()
        except Exception:
            row = None
        out.append((row and (row[0] or row[1])) or one)
    return out


def prize(code):
    try:
        db = sqlite3.connect("file:%s?mode=ro" % BADGES, uri=True, timeout=30)
        row = db.execute("SELECT badges, frames, perks, presents, coins, fonts FROM gift WHERE code = ?", (code,)).fetchone()
        if not row:
            db.close()
            return []
        split = lambda text: [x for x in (text or "").split(",") if x]
        lines = []
        badges = names(db, "badge", split(row[0]))
        if badges:
            lines.append("🏅 %s %s" % (plural(len(badges), "Значок", "Значки", "Значки"), ", ".join("«%s»" % b for b in badges)))
        frames = names(db, "frame", split(row[1]))
        if frames:
            lines.append("🖼 %s на аватарку %s" % (plural(len(frames), "Рамка", "Рамки", "Рамки"), ", ".join("«%s»" % f for f in frames)))
        gifts = names(db, "present_kind", split(row[3]))
        if gifts:
            lines.append("🎁 %s %s" % (plural(len(gifts), "Подарок", "Подарки", "Подарки"), ", ".join("«%s»" % g for g in gifts)))
        if row[4]:
            lines.append("🪙 %d %s" % (row[4], plural(row[4], "марги-коин", "марги-коина", "марги-коинов")))
        fonts = names(db, "nick_font", split(row[5]))
        if fonts:
            lines.append("🔤 %s для ника %s" % (plural(len(fonts), "Шрифт", "Шрифты", "Шрифты"), ", ".join("«%s»" % f for f in fonts)))
        perks = {"gradient": "🌈 Градиент ника"}
        for perk in split(row[2]):
            lines.append(perks.get(perk, perk))
        db.close()
        return lines
    except Exception:
        return []


def split(code, count, gid):
    import badges as service
    import gifts
    db = service.connect()
    try:
        db.execute("BEGIN IMMEDIATE")
        row = db.execute("SELECT badges, frames, uses_max, uses, off, perks, presents, coins, fonts, by_user FROM gift WHERE code = ?",
                         (code,)).fetchone()
        if not row or row[4]:
            db.rollback()
            return [], 0
        left = row[2] - row[3] if row[2] else count
        count = min(count, left)
        if count <= 0:
            db.rollback()
            return [], 0
        rest = left - count if row[2] else -1
        if row[2]:
            db.execute("UPDATE gift SET uses_max = uses_max - ?, off = ? WHERE code = ?", (count, 1 if rest == 0 else 0, code))
        else:
            db.execute("UPDATE gift SET off = 1 WHERE code = ?", (code,))
            rest = 0
        split_ = lambda text: [x for x in (text or "").split(",") if x]
        made = gifts.make(db, split_(row[0]), split_(row[1]), 1, count, "розыгрыш %d из %s" % (gid, code),
                          perks=split_(row[5]), by_user=row[9] or "", presents=split_(row[6]), coins=row[7] or 0,
                          fonts=split_(row[8]))
        if len(made) != count:
            db.rollback()
            return [], 0
        db.commit()
        return made, rest
    finally:
        db.close()


def unsplit(code, made, had_limit):
    import badges as service
    db = service.connect()
    try:
        for one in made:
            db.execute("DELETE FROM gift WHERE code = ? AND uses = 0", (one,))
        if had_limit:
            db.execute("UPDATE gift SET uses_max = uses_max + ?, off = 0 WHERE code = ?", (len(made), code))
        else:
            db.execute("UPDATE gift SET off = 0 WHERE code = ?", (code,))
        db.commit()
    finally:
        db.close()


def is_admin(call, where, who):
    if who == OWNER:
        return True
    try:
        answer = call("getChatMember", chat_id=where, user_id=who)
        status = ((answer or {}).get("result") or {}).get("status")
        return status in ("creator", "administrator")
    except Exception:
        return False


HELP = ("Розыгрыш промокода:\n"
        "<code>/ga КОД ВРЕМЯ [победителей]</code>\n"
        "Например <code>/ga ABCD-EFGH-IJKL 10м</code> или <code>/ga ABCD-EFGH-IJKL 1 час 3</code>.\n"
        "Время: секунды (с), минуты (м), часы (ч), дни (д). Без числа победителей их столько, "
        "сколько у кода осталось активаций.\n"
        "Канал запоминается сам, когда владелец добавляет бота в него админом.")


def command(call, say, bot_name, chat, who, text):
    words = text.split()
    head = words[0].lower().split("@")[0]
    if head == "/gachannel":
        if who != OWNER:
            return say(chat, "Канал для розыгрышей меняет только владелец.")
        if len(words) < 2:
            now = channel()
            return say(chat, "Канал для розыгрышей: %s" % (now or "не задан"))
        target = words[1]
        if not re.match(r"^(@[A-Za-z0-9_]{4,64}|-100\d{5,20})$", target):
            return say(chat, "Нужен @username канала или его id вида -100…")
        remember(target)
        return say(chat, "Розыгрыши будут в %s. Бот должен быть там админом и уметь публиковать." % target)
    where = channel()
    if not where:
        return say(chat, "Канал ещё не задан: владелец добавляет бота в канал админом или пишет <code>/gachannel @канал</code>.")
    if not is_admin(call, where, who):
        return say(chat, "Запускать розыгрыши могут только админы канала.")
    if len(words) < 3:
        return say(chat, HELP)
    code = tidy(words[1])
    seconds, rest = span(words[2:])
    if seconds is None or seconds < SHORTEST or seconds > LONGEST:
        return say(chat, "Время от 10 секунд до 7 дней, например <code>10м</code> или <code>1 час</code>.")
    left = code_left(code)
    if left is None:
        return say(chat, "Такого кода нет или он выключен.")
    if left == 0:
        return say(chat, "У этого кода не осталось активаций.")
    winners = None
    for word in rest:
        if word.isdigit():
            winners = int(word)
            break
    if winners is None:
        winners = left if left > 0 else 1
    if left > 0:
        winners = min(winners, left)
    if winners > MOST_WINNERS:
        return say(chat, "Больше %d победителей нельзя. Укажи число: <code>/ga %s %s %d</code>" % (MOST_WINNERS, code, words[2], MOST_WINNERS))
    winners = max(1, winners)
    ends = int(time.time()) + seconds
    inside = "\n".join(html.escape(line) for line in prize(code))
    db = connect()
    cur = db.execute("INSERT INTO giveaway (code, winners, ends, channel, started_by, created, prize) VALUES (?,?,?,?,?,?,?)",
                     (code, winners, ends, where, who, int(time.time()), inside))
    gid = cur.lastrowid
    db.commit()
    made, rest = split(code, winners, gid)
    if not made:
        db.execute("DELETE FROM giveaway WHERE id = ?", (gid,))
        db.commit()
        db.close()
        return say(chat, "Не получилось разделить код, попробуй ещё раз.")
    winners = len(made)
    db.execute("UPDATE giveaway SET codes = ?, winners = ? WHERE id = ?", (",".join(made), winners, gid))
    db.commit()
    post = call("sendMessage", chat_id=where, parse_mode="HTML", text=announce(winners, ends, inside),
                reply_markup=button(gid, bot_name, 0))
    message_id = ((post or {}).get("result") or {}).get("message_id")
    if not message_id:
        db.execute("DELETE FROM giveaway WHERE id = ?", (gid,))
        db.commit()
        db.close()
        unsplit(code, made, left > 0)
        return say(chat, "Не получилось опубликовать в %s. Бот там админ и может публиковать?" % where)
    db.execute("UPDATE giveaway SET message_id = ? WHERE id = ?", (message_id, gid))
    remember_name(bot_name)
    db.commit()
    db.close()
    after = ("Код %s выключен." % code) if rest == 0 else ("В коде %s осталось активаций: %d." % (code, rest))
    return say(chat, "Розыгрыш запущен: %s, победителей %d, итоги в %s по Москве.\n"
                     "Сделал %d %s по одной активации, у каждого победителя будет свой. %s"
                     % (where, winners, clock(ends), winners, plural(winners, "код", "кода", "кодов"), after))


def announce(winners, ends, inside):
    lines = ["🎁 <b>Розыгрыш промокода MargyT</b>", ""]
    if inside:
        lines += ["<b>В промокоде:</b>", inside, ""]
    lines += ["Победителей: <b>%d</b>" % winners,
              "Итоги в <b>%s</b> по Москве" % clock(ends)]
    lines += ["", "Жми «Участвовать», бот запишет тебя. Победителям промокод придёт в личку."]
    return "\n".join(lines)


def join(say, chat, who, name, gid_text):
    try:
        gid = int(gid_text)
    except ValueError:
        return say(chat, "Такого розыгрыша нет.")
    with LOCK:
        db = connect()
        row = db.execute("SELECT ends, done FROM giveaway WHERE id = ?", (gid,)).fetchone()
        if not row:
            db.close()
            return say(chat, "Такого розыгрыша нет.")
        if row[1] or row[0] <= time.time():
            db.close()
            return say(chat, "Этот розыгрыш уже закончился. Следи за каналом, будут новые 💚")
        added = db.execute("INSERT OR IGNORE INTO entry (giveaway, tg_id, name, at) VALUES (?,?,?,?)",
                           (gid, who, (name or "")[:64], int(time.time()))).rowcount
        db.commit()
        db.close()
    if not added:
        return say(chat, "Ты уже участвуешь. Итоги в %s по Москве, если выиграешь, пришлю промокод сюда." % clock(row[0]))
    return say(chat, "🎁 Ты участвуешь в розыгрыше! Итоги в %s по Москве. Если выиграешь, пришлю промокод сюда." % clock(row[0]))


def finish(call, gid):
    with LOCK:
        db = connect()
        row = db.execute("SELECT code, winners, channel, message_id, done, prize, codes, started_by FROM giveaway WHERE id = ?", (gid,)).fetchone()
        if not row or row[4]:
            db.close()
            return
        db.execute("UPDATE giveaway SET done = 1 WHERE id = ?", (gid,))
        db.commit()
        code, winners, where, message_id, inside = row[0], row[1], row[2], row[3], row[5]
        people = [r[0] for r in db.execute("SELECT tg_id FROM entry WHERE giveaway = ?", (gid,))]
        pool = [c for c in (row[6] or "").split(",") if c] or [code] * winners
        lucky = DRAW.sample(people, min(len(pool), len(people))) if people else []
        chosen = {}
        for tg, one in zip(lucky, pool):
            chosen[tg] = one
            db.execute("UPDATE entry SET won = 1, code = ? WHERE giveaway = ? AND tg_id = ?", (one, gid, tg))
        db.commit()
        db.close()
    spare = pool[len(lucky):] if row[6] else []
    if spare:
        try:
            call("sendMessage", chat_id=row[7], parse_mode="HTML",
                 text="Розыгрыш закончился, участников меньше, чем кодов. Не разыграно %d:\n%s"
                      % (len(spare), "\n".join("<code>%s</code>" % c for c in spare)))
        except Exception:
            pass
    for tg in people:
        try:
            if tg in chosen:
                call("sendMessage", chat_id=tg, parse_mode="HTML",
                     text="🎉 <b>Ты выиграл в розыгрыше!</b>\n\nТвой промокод: <code>%s</code>\n%s"
                          "Введи его в MargyT: настройки MargyT → Профиль → Промокод. Код только твой, на одну активацию." % (chosen[tg], ("\nВ нём:\n%s\n\n" % inside) if inside else ""))
            else:
                call("sendMessage", chat_id=tg, text="В этот раз не повезло, получится в следующий раз 💚")
        except Exception:
            pass
        time.sleep(0.05)
    try:
        call("editMessageText", chat_id=where, message_id=message_id, parse_mode="HTML",
             text="🎁 <b>Розыгрыш промокода MargyT завершён</b>\n\n%sУчаствовали: <b>%d</b>\nПобедителей: <b>%d</b>\n\n"
                  "Победителям промокод уже в личке. Следите за новыми розыгрышами 💚"
                  % (("<b>Разыгрывали:</b>\n%s\n\n" % inside) if inside else "", len(people), len(lucky)))
    except Exception:
        pass


BOT = {"name": "margy_app"}


def remember_name(bot_name):
    BOT["name"] = bot_name


def counters(call):
    db = connect()
    rows = db.execute("SELECT g.id, g.channel, g.message_id, g.shown, COUNT(e.tg_id) FROM giveaway g "
                      "LEFT JOIN entry e ON e.giveaway = g.id WHERE g.done = 0 AND g.message_id > 0 "
                      "GROUP BY g.id").fetchall()
    db.close()
    for gid, where, message_id, shown, count in rows:
        if count == shown:
            continue
        answer = call("editMessageReplyMarkup", chat_id=where, message_id=message_id,
                      reply_markup=button(gid, BOT["name"], count))
        if (answer or {}).get("ok"):
            db = connect()
            db.execute("UPDATE giveaway SET shown = ? WHERE id = ?", (count, gid))
            db.commit()
            db.close()


def tick(call):
    while True:
        try:
            db = connect()
            due = [r[0] for r in db.execute("SELECT id FROM giveaway WHERE done = 0 AND ends <= ?", (int(time.time()),))]
            db.close()
            for gid in due:
                finish(call, gid)
            counters(call)
        except Exception:
            pass
        time.sleep(5)


def start(call):
    name = (((call("getMe") or {}).get("result")) or {}).get("username")
    if name:
        remember_name(name)
    threading.Thread(target=tick, args=(call,), daemon=True, name="giveaways").start()
