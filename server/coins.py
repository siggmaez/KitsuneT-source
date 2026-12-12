import random
import re
import time
from datetime import datetime, timedelta, timezone

MSK = timezone(timedelta(hours=3))
AID = re.compile(r"^[0-9]{15,25}$")
MIN_WATCH = 5
MAX_WATCH = 600
REPORT_GAP = 15
MAX_EVENTS = 120

DEEP_SECONDS = 30


REWARD_SCALE = 3.0


def quest(qid, kind, goal, reward, tier, icon, ru, uk, en):
    return {"id": qid, "kind": kind, "goal": goal, "reward": int(round(reward * REWARD_SCALE / 5.0) * 5), "tier": tier, "icon": icon, "ru": ru, "uk": uk, "en": en}


DAILY_POOL = [
    quest("watch20", "watched", 20, 10, 0, "play_circle", "Посмотри 20 видео", "Переглянь 20 відео", "Watch 20 videos"),
    quest("time10", "minutes", 10, 10, 0, "schedule", "Смотри TikTok 10 минут", "Дивись TikTok 10 хвилин", "Watch TikTok for 10 minutes"),
    quest("like5", "likes", 5, 8, 0, "favorite", "Лайкни 5 видео", "Вподобай 5 відео", "Like 5 videos"),
    quest("watch50", "watched", 50, 20, 1, "play_circle", "Посмотри 50 видео", "Переглянь 50 відео", "Watch 50 videos"),
    quest("time30", "minutes", 30, 22, 1, "schedule", "Смотри TikTok 30 минут", "Дивись TikTok 30 хвилин", "Watch TikTok for 30 minutes"),
    quest("like15", "likes", 15, 18, 1, "favorite", "Лайкни 15 видео", "Вподобай 15 відео", "Like 15 videos"),
    quest("deep5", "deep", 5, 20, 1, "visibility", "Досмотри 5 видео дольше 30 секунд", "Додивись 5 відео довше 30 секунд", "Watch 5 videos for over 30 seconds"),
    quest("watch120", "watched", 120, 40, 2, "play_circle", "Посмотри 120 видео", "Переглянь 120 відео", "Watch 120 videos"),
    quest("time60", "minutes", 60, 45, 2, "schedule", "Смотри TikTok целый час", "Дивись TikTok цілу годину", "Watch TikTok for a whole hour"),
    quest("like30", "likes", 30, 32, 2, "favorite", "Лайкни 30 видео", "Вподобай 30 відео", "Like 30 videos"),
    quest("deep15", "deep", 15, 38, 2, "visibility", "Досмотри 15 видео дольше 30 секунд", "Додивись 15 відео довше 30 секунд", "Watch 15 videos for over 30 seconds"),
]
WEEKLY_POOL = [
    quest("week_watch400", "watched", 400, 100, 1, "play_circle", "Посмотри 400 видео за неделю", "Переглянь 400 відео за тиждень", "Watch 400 videos this week"),
    quest("week_time300", "minutes", 300, 110, 1, "schedule", "Проведи в TikTok 5 часов за неделю", "Проведи в TikTok 5 годин за тиждень", "Spend 5 hours in TikTok this week"),
    quest("week_like80", "likes", 80, 70, 1, "favorite", "Лайкни 80 видео за неделю", "Вподобай 80 відео за тиждень", "Like 80 videos this week"),
    quest("week_deep60", "deep", 60, 90, 1, "visibility", "Досмотри 60 видео дольше 30 секунд", "Додивись 60 відео довше 30 секунд", "Watch 60 videos for over 30 seconds"),
    quest("week_gift", "gifts", 1, 60, 1, "redeem", "Подари или передай кому-нибудь подарок", "Подаруй або передай комусь подарунок", "Give someone a gift"),
    quest("week_market", "market", 1, 50, 1, "sell", "Купи или продай подарок на маркете", "Купи або продай подарунок на маркеті", "Buy or sell a gift on the market"),
    quest("week_upgrade", "upgrades", 1, 40, 1, "upgrade", "Улучши подарок", "Покращ подарунок", "Upgrade a gift"),
]
WEEKLY_ALL = quest("week_alldays4", "alldays", 4, 150, 2, "local_fire_department", "Закрой все задания дня 4 раза за неделю",
                   "Закрий усі завдання дня 4 рази за тиждень", "Finish all daily quests on 4 days this week")
ALL_DAILY = "all_daily"
ALL_BASE = 50
ALL_STEP = 12
ALL_MOST_STREAK = 6


def daily_for(uid, day):
    pick = random.Random("%s:%s" % (uid, day))
    chosen, kinds = [], set()
    for tier, count in ((0, 1), (1, 2), (2, 1)):
        options = [q for q in DAILY_POOL if q["tier"] == tier and q["kind"] not in kinds]
        if len(options) < count:
            options = [q for q in DAILY_POOL if q["tier"] == tier and q not in chosen]
        for q in pick.sample(options, min(count, len(options))):
            chosen.append(q)
            kinds.add(q["kind"])
    return chosen


def weekly_for(uid, wk):
    pick = random.Random("%s:%s" % (uid, wk))
    return pick.sample(WEEKLY_POOL, 3) + [WEEKLY_ALL]


BADGE_VALUE = 150
FRAME_VALUE = 200
WORTH_RARE = 800
WORTH_MOST = 1000
NOT_FOR_COINS = {"supporter", "owner", "admin", "moderator", "helper", "margychat", "margyid"}

use = {}


def prepare(db):
    db.executescript("""
        CREATE TABLE IF NOT EXISTS coin_ledger (
            id     INTEGER PRIMARY KEY AUTOINCREMENT,
            uid    TEXT NOT NULL,
            delta  INTEGER NOT NULL,
            reason TEXT NOT NULL DEFAULT '',
            note   TEXT NOT NULL DEFAULT '',
            at     INTEGER NOT NULL DEFAULT 0
        );
        CREATE INDEX IF NOT EXISTS coin_ledger_uid ON coin_ledger (uid, id);
        CREATE TABLE IF NOT EXISTS coin_day (
            uid      TEXT NOT NULL,
            day      TEXT NOT NULL,
            watched  INTEGER NOT NULL DEFAULT 0,
            seconds  INTEGER NOT NULL DEFAULT 0,
            likes    INTEGER NOT NULL DEFAULT 0,
            comments INTEGER NOT NULL DEFAULT 0,
            deep     INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY (uid, day)
        );
        CREATE TABLE IF NOT EXISTS coin_seen (
            uid  TEXT NOT NULL,
            day  TEXT NOT NULL,
            aid  TEXT NOT NULL,
            kind TEXT NOT NULL,
            PRIMARY KEY (uid, day, aid, kind)
        );
        CREATE INDEX IF NOT EXISTS coin_seen_day ON coin_seen (day);
        CREATE TABLE IF NOT EXISTS coin_claim (
            uid    TEXT NOT NULL,
            period TEXT NOT NULL,
            quest  TEXT NOT NULL,
            at     INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY (uid, period, quest)
        );
        CREATE TABLE IF NOT EXISTS coin_clock (
            uid  TEXT PRIMARY KEY,
            last INTEGER NOT NULL DEFAULT 0
        );
    """)
    if "deep" not in [row[1] for row in db.execute("PRAGMA table_info(coin_day)")]:
        db.execute("ALTER TABLE coin_day ADD COLUMN deep INTEGER NOT NULL DEFAULT 0")
    db.commit()


def today():
    return datetime.now(MSK).strftime("%Y-%m-%d")


def week():
    now = datetime.now(MSK)
    year, number, _ = now.isocalendar()
    return "%d-W%02d" % (year, number)


def week_days():
    now = datetime.now(MSK)
    start = now - timedelta(days=now.isocalendar()[2] - 1)
    return [(start + timedelta(days=i)).strftime("%Y-%m-%d") for i in range(7)]


def balance(db, uid):
    return db.execute("SELECT COALESCE(SUM(delta), 0) FROM coin_ledger WHERE uid = ?", (uid,)).fetchone()[0]


def add(db, uid, delta, reason, note=""):
    db.execute("INSERT INTO coin_ledger (uid, delta, reason, note, at) VALUES (?,?,?,?,?)",
               (uid, int(delta), reason, note[:120], int(time.time())))


def day_row(db, uid, day):
    row = db.execute("SELECT watched, seconds, likes, comments, deep FROM coin_day WHERE uid = ? AND day = ?", (uid, day)).fetchone()
    if not row:
        return {"watched": 0, "minutes": 0, "likes": 0, "comments": 0, "deep": 0}
    return {"watched": row[0], "minutes": row[1] // 60, "likes": row[2], "comments": row[3], "deep": row[4]}


def week_start():
    return int(datetime.strptime(week_days()[0], "%Y-%m-%d").replace(tzinfo=MSK).timestamp())


def week_numbers(db, uid):
    total = {"watched": 0, "minutes": 0, "likes": 0, "comments": 0, "deep": 0}
    seconds = 0
    for day in week_days():
        row = db.execute("SELECT watched, seconds, likes, comments, deep FROM coin_day WHERE uid = ? AND day = ?", (uid, day)).fetchone()
        if row:
            total["watched"] += row[0]
            seconds += row[1]
            total["likes"] += row[2]
            total["comments"] += row[3]
            total["deep"] += row[4]
    total["minutes"] = seconds // 60
    total["alldays"] = db.execute("SELECT COUNT(*) FROM coin_claim WHERE uid = ? AND quest = ? AND period IN (%s)"
                                  % ",".join("?" * 7), [uid, ALL_DAILY] + ["d:" + d for d in week_days()]).fetchone()[0]
    since = week_start()
    try:
        total["gifts"] = db.execute("SELECT COUNT(*) FROM present_log WHERE from_uid = ? AND at >= ? AND event IN ('gift', 'give')",
                                    (uid, since)).fetchone()[0]
        total["market"] = db.execute("SELECT COUNT(*) FROM present_log WHERE (from_uid = ? OR to_uid = ?) AND at >= ? AND event = 'market'",
                                     (uid, uid, since)).fetchone()[0]
        total["upgrades"] = db.execute("SELECT COUNT(*) FROM present_log WHERE from_uid = ? AND at >= ? AND event = 'upgrade'",
                                       (uid, since)).fetchone()[0]
    except Exception:
        total["gifts"] = total["market"] = total["upgrades"] = 0
    return total


def streak(db, uid):
    count = 0
    day = datetime.now(MSK) - timedelta(days=1)
    while count < 60:
        if not db.execute("SELECT 1 FROM coin_claim WHERE uid = ? AND period = ? AND quest = ?",
                          (uid, "d:" + day.strftime("%Y-%m-%d"), ALL_DAILY)).fetchone():
            break
        count += 1
        day -= timedelta(days=1)
    return count


def all_reward(run):
    return ALL_BASE + ALL_STEP * min(run, ALL_MOST_STREAK)


def claimed(db, uid, period, qid):
    return db.execute("SELECT 1 FROM coin_claim WHERE uid = ? AND period = ? AND quest = ?", (uid, period, qid)).fetchone() is not None


def claim(db, uid, period, qid, reward, got):
    db.execute("INSERT INTO coin_claim (uid, period, quest, at) VALUES (?,?,?,?)", (uid, period, qid, int(time.time())))
    add(db, uid, reward, "quest", qid)
    got.append(qid)


def settle(db, uid):
    day, wk = today(), week()
    got = []
    numbers = day_row(db, uid, day)
    todays = daily_for(uid, day)
    finished = 0
    for q in todays:
        if numbers[q["kind"]] >= q["goal"]:
            finished += 1
            if not claimed(db, uid, "d:" + day, q["id"]):
                claim(db, uid, "d:" + day, q["id"], q["reward"], got)
    if finished == len(todays) and not claimed(db, uid, "d:" + day, ALL_DAILY):
        claim(db, uid, "d:" + day, ALL_DAILY, all_reward(streak(db, uid)), got)
    numbers = week_numbers(db, uid)
    for q in weekly_for(uid, wk):
        if numbers[q["kind"]] >= q["goal"] and not claimed(db, uid, "w:" + wk, q["id"]):
            claim(db, uid, "w:" + wk, q["id"], q["reward"], got)
    return got


_pruned_seen = [0.0]


def prune_seen(db, now):
    if now - _pruned_seen[0] < 3600:
        return
    _pruned_seen[0] = now
    cutoff = (datetime.now(MSK) - timedelta(days=1)).strftime("%Y-%m-%d")
    db.execute("DELETE FROM coin_seen WHERE rowid IN (SELECT rowid FROM coin_seen WHERE day < ? LIMIT 25000)", (cutoff,))


def report(db, uid, body):
    now = int(time.time())
    row = db.execute("SELECT last FROM coin_clock WHERE uid = ?", (uid,)).fetchone()
    last = row[0] if row else 0
    if last and now - last < REPORT_GAP:
        return 429, {"error": "too often", "wait": REPORT_GAP - (now - last)}
    budget = int((now - last) * 1.05 + 5) if last else 90
    budget = min(budget, 3 * 3600)
    events = body.get("events")
    if not isinstance(events, list):
        return 400, {"error": "events"}
    day = today()
    db.execute("INSERT INTO coin_day (uid, day) VALUES (?, ?) ON CONFLICT(uid, day) DO NOTHING", (uid, day))
    counted = {"w": 0, "l": 0, "c": 0}
    spent = 0
    add_sec = 0
    add_deep = 0
    seen_w = set()
    for one in events[:MAX_EVENTS]:
        if not isinstance(one, dict):
            continue
        kind, aid = str(one.get("k") or ""), str(one.get("a") or "")
        if not AID.match(aid) or kind not in ("w", "l", "c"):
            continue
        if kind == "w":
            try:
                seconds = int(one.get("s") or 0)
            except (TypeError, ValueError):
                continue
            seconds = min(seconds, MAX_WATCH)
            if seconds < MIN_WATCH or spent + seconds > budget:
                continue
            cur = db.execute("INSERT OR IGNORE INTO coin_seen (uid, day, aid, kind) VALUES (?,?,?,'w')", (uid, day, aid))
            if cur.rowcount == 0:
                continue
            spent += seconds
            add_sec += seconds
            if seconds >= DEEP_SECONDS:
                add_deep += 1
            seen_w.add(aid)
            counted["w"] += 1
        else:
            if aid not in seen_w:
                if not db.execute("SELECT 1 FROM coin_seen WHERE uid = ? AND day = ? AND aid = ? AND kind = 'w'", (uid, day, aid)).fetchone():
                    continue
                seen_w.add(aid)
            cur = db.execute("INSERT OR IGNORE INTO coin_seen (uid, day, aid, kind) VALUES (?,?,?,?)", (uid, day, aid, kind))
            if cur.rowcount == 0:
                continue
            counted[kind] += 1
    if counted["w"] or counted["l"] or counted["c"]:
        db.execute(
            "UPDATE coin_day SET watched = watched + ?, seconds = seconds + ?, deep = deep + ?, likes = likes + ?, comments = comments + ? WHERE uid = ? AND day = ?",
            (counted["w"], add_sec, add_deep, counted["l"], counted["c"], uid, day),
        )
    db.execute("INSERT INTO coin_clock (uid, last) VALUES (?, ?) ON CONFLICT(uid) DO UPDATE SET last = excluded.last", (uid, now))
    prune_seen(db, now)
    got = settle(db, uid)
    db.commit()
    return 200, {"counted": counted, "got": got, "balance": balance(db, uid)}


def quest_view(q, progress, done, language):
    return {"id": q["id"], "title": q.get(language) or q["en"], "goal": q["goal"], "progress": min(progress, q["goal"]),
            "reward": q["reward"], "done": done, "icon": q["icon"], "tier": q["tier"]}


def state(db, uid, body):
    language = str(body.get("lang") or "ru")
    if language not in ("ru", "uk", "en"):
        language = "en"
    settle(db, uid)
    db.commit()
    day, wk = today(), week()
    numbers = day_row(db, uid, day)
    claimed_day = {r[0] for r in db.execute("SELECT quest FROM coin_claim WHERE uid = ? AND period = ?", (uid, "d:" + day))}
    weekly_numbers = week_numbers(db, uid)
    claimed_week = {r[0] for r in db.execute("SELECT quest FROM coin_claim WHERE uid = ? AND period = ?", (uid, "w:" + wk))}
    todays = daily_for(uid, day)
    daily = [quest_view(q, numbers[q["kind"]], q["id"] in claimed_day, language) for q in todays]
    run = streak(db, uid)
    finished = sum(1 for one in daily if one["done"])
    titles = {"ru": "Выполни все задания дня", "uk": "Виконай усі завдання дня", "en": "Finish every quest of the day"}
    runs = {"ru": " · серия %d дн.", "uk": " · серія %d дн.", "en": " · %d-day streak"}
    title = titles[language] + (runs[language] % run if run > 0 else "")
    daily.append({"id": ALL_DAILY, "title": title, "goal": len(todays), "progress": finished, "reward": all_reward(run),
                  "done": ALL_DAILY in claimed_day, "icon": "local_fire_department", "tier": 3, "streak": run})
    history = [{"delta": r[0], "reason": r[1], "note": r[2], "at": r[3]} for r in db.execute(
        "SELECT delta, reason, note, at FROM coin_ledger WHERE uid = ? ORDER BY id DESC LIMIT 60", (uid,))]
    held = [r[0] for r in db.execute("SELECT badge FROM held WHERE uid = ?", (uid,))]
    frames = [r[0] for r in db.execute("SELECT frame FROM frame_given WHERE uid = ?", (uid,))]
    sellable = [{"type": "badge", "id": b, "value": worth(db, "badge", b)} for b in held if b not in NOT_FOR_COINS]
    sellable += [{"type": "frame", "id": f, "value": worth(db, "frame", f)} for f in frames]
    return 200, {
        "balance": balance(db, uid),
        "daily": daily,
        "weekly": [quest_view(q, weekly_numbers[q["kind"]], q["id"] in claimed_week, language) for q in weekly_for(uid, wk)],
        "streak": run,
        "history": history,
        "sellable": sellable,
        "tap": tap_view(db, uid),
        "shop": shop(db, uid),
    }


def worth(db, kind, item):
    if kind == "badge":
        holders = db.execute("SELECT COUNT(*) FROM held WHERE badge = ?", (item,)).fetchone()[0]
        base = BADGE_VALUE
    else:
        holders = db.execute("SELECT COUNT(*) FROM frame_given WHERE frame = ?", (item,)).fetchone()[0]
        row = db.execute("SELECT badge FROM frame WHERE id = ?", (item,)).fetchone()
        if row and row[0]:
            holders += db.execute("SELECT COUNT(*) FROM held WHERE badge = ?", (row[0],)).fetchone()[0]
        base = FRAME_VALUE
    rare = WORTH_RARE / max(1.0, holders) ** 0.5
    return int(round(max(base, min(WORTH_MOST, base + rare)) / 10.0) * 10)


def convert(db, uid, body):
    kind, item = str(body.get("type") or ""), str(body.get("id") or "")
    if kind == "badge":
        if item in NOT_FOR_COINS:
            return 403, {"error": "not for coins"}
        if not db.execute("SELECT 1 FROM held WHERE uid = ? AND badge = ?", (uid, item)).fetchone():
            return 403, {"error": "not yours"}
        value = worth(db, "badge", item)
        db.execute("DELETE FROM held WHERE uid = ? AND badge = ?", (uid, item))
        add(db, uid, value, "badge", item)
    elif kind == "frame":
        if not db.execute("SELECT 1 FROM frame_given WHERE uid = ? AND frame = ?", (uid, item)).fetchone():
            return 403, {"error": "not yours"}
        value = worth(db, "frame", item)
        db.execute("DELETE FROM frame_given WHERE uid = ? AND frame = ?", (uid, item))
        db.execute("UPDATE worn SET frame = '' WHERE uid = ? AND frame = ?", (uid, item))
        add(db, uid, value, "frame", item)
    else:
        return 400, {"error": "what"}
    db.commit()
    return 200, {"balance": balance(db, uid)}


TAPS_PER_COIN = 10
TAP_COINS_A_DAY = 250
TAP_GAP = 3
TAP_MOST = 80
TAP_REST = 60
TAP_STRIKES = 3
FONT_VALUE = 300


def prepare_more(db):
    db.executescript("""
        CREATE TABLE IF NOT EXISTS coin_tap (
            uid     TEXT NOT NULL,
            day     TEXT NOT NULL,
            taps    INTEGER NOT NULL DEFAULT 0,
            coins   INTEGER NOT NULL DEFAULT 0,
            strikes INTEGER NOT NULL DEFAULT 0,
            last    INTEGER NOT NULL DEFAULT 0,
            hold    INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY (uid, day)
        );
        CREATE TABLE IF NOT EXISTS coin_offer (
            id     INTEGER PRIMARY KEY AUTOINCREMENT,
            type   TEXT NOT NULL,
            item   TEXT NOT NULL,
            mode   TEXT NOT NULL DEFAULT 'fixed',
            price  INTEGER NOT NULL DEFAULT 0,
            markup INTEGER NOT NULL DEFAULT 0,
            live   INTEGER NOT NULL DEFAULT 1,
            place  INTEGER NOT NULL DEFAULT 0
        );
    """)
    if "hold" not in [r[1] for r in db.execute("PRAGMA table_info(coin_tap)")]:
        db.execute("ALTER TABLE coin_tap ADD COLUMN hold INTEGER NOT NULL DEFAULT 0")
    db.commit()


def tap_row(db, uid, day):
    row = db.execute("SELECT taps, coins, strikes, last, hold FROM coin_tap WHERE uid = ? AND day = ?", (uid, day)).fetchone()
    return row if row else (0, 0, 0, 0, 0)


def tap_view(db, uid):
    taps, got, strikes, _, hold = tap_row(db, uid, today())
    rest = max(0, hold - int(time.time()))
    return {"taps": taps, "coins": got, "most": TAP_COINS_A_DAY, "per_coin": TAPS_PER_COIN,
            "left": TAPS_PER_COIN - taps % TAPS_PER_COIN, "locked": got >= TAP_COINS_A_DAY, "hold": rest}


def robotic(events):
    if len(events) < 30:
        return False
    times = [e[0] for e in events]
    gaps = [b - a for a, b in zip(times, times[1:]) if b - a > 0]
    if len(gaps) >= 20:
        mean = sum(gaps) / len(gaps)
        spread = (sum((g - mean) ** 2 for g in gaps) / len(gaps)) ** 0.5
        if mean > 0 and spread / mean < 0.04:
            return True
    spots = {}
    for e in events:
        spots[(e[1], e[2])] = spots.get((e[1], e[2]), 0) + 1
    if max(spots.values()) > len(events) * 0.7:
        return True
    return False


def tap(db, uid, body):
    now = int(time.time())
    day = today()
    taps, got, strikes, last, hold = tap_row(db, uid, day)
    if got >= TAP_COINS_A_DAY:
        return 200, {"tap": tap_view(db, uid), "counted": 0, "locked": True}
    if hold > now:
        return 200, {"tap": tap_view(db, uid), "counted": 0, "hold": hold - now}
    if last and now - last < TAP_GAP:
        return 429, {"error": "too often", "wait": TAP_GAP - (now - last)}
    raw = body.get("events")
    if not isinstance(raw, list) or not raw:
        return 400, {"error": "events"}
    raw = raw[:TAP_MOST]
    flagged = sum(1 for one in raw if isinstance(one, dict) and one.get("f"))
    events = []
    for one in raw:
        if not isinstance(one, dict):
            continue
        try:
            t, x, y = int(one.get("t")), int(one.get("x")), int(one.get("y"))
        except (TypeError, ValueError):
            continue
        if one.get("f"):
            continue
        if t < 0 or x < 0 or y < 0 or x > 2000 or y > 2000:
            continue
        events.append((t, x, y))
    events.sort()
    db.execute("INSERT INTO coin_tap (uid, day) VALUES (?, ?) ON CONFLICT(uid, day) DO NOTHING", (uid, day))
    strike = len(raw) >= 20 and flagged > len(raw) * 0.8
    if events:
        span = (events[-1][0] - events[0][0]) / 1000.0
        budget = (now - last + 5) if last else 120
        if span > budget:
            strike = True
        if robotic(events):
            strike = True
    if strike:
        rest = TAP_REST * min(strikes + 1, 10)
        db.execute("UPDATE coin_tap SET strikes = strikes + 1, last = ?, hold = ? WHERE uid = ? AND day = ?",
                   (now, now + rest, uid, day))
        db.commit()
        return 200, {"tap": tap_view(db, uid), "counted": 0, "rejected": True, "hold": rest}
    room = max(0, (TAP_COINS_A_DAY - got) * TAPS_PER_COIN - taps % TAPS_PER_COIN)
    counted = min(len(events), room)
    earned = (taps % TAPS_PER_COIN + counted) // TAPS_PER_COIN
    earned = min(earned, TAP_COINS_A_DAY - got)
    db.execute("UPDATE coin_tap SET taps = taps + ?, coins = coins + ?, last = ? WHERE uid = ? AND day = ?",
               (counted, earned, now, uid, day))
    if earned > 0:
        row = db.execute("SELECT id FROM coin_ledger WHERE uid = ? AND reason = 'tap' AND note = ?", (uid, day)).fetchone()
        if row:
            db.execute("UPDATE coin_ledger SET delta = delta + ?, at = ? WHERE id = ?", (earned, now, row[0]))
        else:
            add(db, uid, earned, "tap", day)
    db.commit()
    return 200, {"tap": tap_view(db, uid), "counted": counted, "earned": earned, "balance": balance(db, uid)}


def owns(db, uid, kind, item):
    if kind == "badge":
        return db.execute("SELECT 1 FROM held WHERE uid = ? AND badge = ?", (uid, item)).fetchone() is not None
    if kind == "frame":
        return db.execute("SELECT 1 FROM frame_given WHERE uid = ? AND frame = ?", (uid, item)).fetchone() is not None
    if kind == "font":
        return item in use["fonts"].holds(db, uid)
    return False


def offer_price(db, row):
    oid, kind, item, mode, price, markup = row[:6]
    if mode == "worth":
        base = worth(db, kind, item) if kind in ("badge", "frame") else font_worth(db, item)
        return int(round(base * (100 + markup) / 100.0 / 10.0) * 10)
    return price


def font_worth(db, item):
    holders = db.execute("SELECT COUNT(*) FROM nick_font_given WHERE font = ?", (item,)).fetchone()[0]
    rare = WORTH_RARE / max(1.0, holders) ** 0.5
    return int(round(max(FONT_VALUE, min(WORTH_MOST, FONT_VALUE + rare)) / 10.0) * 10)


def shop(db, uid):
    out = []
    for row in db.execute("SELECT id, type, item, mode, price, markup FROM coin_offer WHERE live = 1 ORDER BY place, id").fetchall():
        out.append({"id": row[0], "type": row[1], "item": row[2], "price": offer_price(db, row),
                    "owned": bool(uid) and owns(db, uid, row[1], row[2])})
    return out


def buy(db, uid, body):
    try:
        oid = int(body.get("offer"))
    except (TypeError, ValueError):
        return 400, {"error": "which offer"}
    row = db.execute("SELECT id, type, item, mode, price, markup, live FROM coin_offer WHERE id = ?", (oid,)).fetchone()
    if not row or not row[6]:
        return 404, {"error": "no such offer"}
    kind, item = row[1], row[2]
    if kind == "badge" and item in NOT_FOR_COINS:
        return 403, {"error": "not for coins"}
    if owns(db, uid, kind, item):
        return 409, {"error": "already have"}
    price = offer_price(db, row)
    try:
        expected = int(body.get("price") or price)
    except (TypeError, ValueError):
        expected = price
    if expected != price:
        return 409, {"error": "price changed", "price": price}
    if balance(db, uid) < price:
        return 402, {"error": "not enough coins"}
    now = int(time.time())
    if kind == "badge":
        place = db.execute("SELECT COALESCE(MAX(place), 0) + 1 FROM held WHERE uid = ?", (uid,)).fetchone()[0]
        db.execute("INSERT OR IGNORE INTO held (uid, badge, given_at) VALUES (?,?,?)", (uid, item, now))
        db.execute("UPDATE held SET shown = 1, place = ? WHERE uid = ? AND badge = ?", (place, uid, item))
    elif kind == "frame":
        db.execute("INSERT OR IGNORE INTO frame_given (uid, frame, given_at) VALUES (?,?,?)", (uid, item, now))
    elif kind == "font":
        use["fonts"].give(db, uid, item)
    else:
        return 400, {"error": "what"}
    add(db, uid, -price, "shop_" + kind, item)
    db.commit()
    return 200, {"ok": True, "balance": balance(db, uid)}


def shop_page(db):
    badges = db.execute("SELECT id, COALESCE(NULLIF(title_ru, ''), title, id) FROM badge ORDER BY id").fetchall()
    frames = db.execute("SELECT id, COALESCE(NULLIF(title_ru, ''), title, id) FROM frame ORDER BY place, id").fetchall()
    fonts = db.execute("SELECT id, COALESCE(NULLIF(title_ru, ''), title, id) FROM nick_font ORDER BY place, id").fetchall()
    names = {("badge", b[0]): b[1] for b in badges}
    names.update({("frame", f[0]): f[1] for f in frames})
    names.update({("font", f[0]): f[1] for f in fonts})
    kinds = {"badge": "значок", "frame": "рамка", "font": "шрифт"}
    items = []
    for row in db.execute("SELECT id, type, item, mode, price, markup, live FROM coin_offer ORDER BY place, id").fetchall():
        how = ("цена продажи +%d%%" % row[5]) if row[3] == "worth" else "своя цена"
        items.append(
            "<div class=item%s><div class=main><div class=title>%s</div><div><span class=chip>%s</span><span class=chip>%s</span>"
            "<span class=chip>%d коинов</span></div></div><div class=side>"
            "<form method=post action='/admin/coinshop/toggle'><input type=hidden name=id value='%d'>"
            "<button class='icon quiet' title='%s'><span class=ms>%s</span></button></form>"
            "<form method=post action='/admin/coinshop/delete'><input type=hidden name=id value='%d'>"
            "<button class='icon quiet' title='Убрать'><span class=ms>delete</span></button></form></div></div>"
            % ("" if row[6] else " style='opacity:.5'", html_escape(names.get((row[1], row[2]), row[2])), kinds.get(row[1], row[1]),
               how, offer_price(db, row), row[0], "Скрыть" if row[6] else "Показать", "toggle_on" if row[6] else "toggle_off", row[0]))
    listed = ("<div class=list>%s</div>" % "".join(items)) if items else "<div class=empty>пока ничего не продаётся</div>"

    def options(rows, kind):
        return "".join("<option value='%s:%s'>%s · %s</option>" % (kind, html_escape(r[0]), kinds[kind], html_escape(r[1])) for r in rows
                       if not (kind == "badge" and r[0] in NOT_FOR_COINS))
    return """
        <h1>Лавка за марги-коины</h1>
        <p class=dim>Значки, рамки и шрифты, которые можно купить за коины. Цена своя или от цены продажи с наценкой.
        Значки поддержавшего, владельца и команды продавать нельзя.</p>
        %s
        <h2>Новое предложение</h2>
        <form method=post action='/admin/coinshop/new' class=card>
          <label>Что продаём <select name=what>%s%s%s</select></label>
          <label>Цена <select name=mode><option value=fixed>своя</option><option value=worth>цена продажи + наценка</option></select></label>
          <label>Своя цена <input name=price type=number min=1 value=1000></label>
          <label>Наценка, %% <input name=markup type=number min=-50 max=100000 value=10></label>
          <button>Выставить</button>
        </form>
    """ % (listed, options(badges, "badge"), options(frames, "frame"), options(fonts, "font"))


def html_escape(text):
    import html
    return html.escape(str(text))


def offer_new(db, fields):
    what = fields.get("what", "")
    if ":" not in what:
        return "что продаём?"
    kind, item = what.split(":", 1)
    if kind not in ("badge", "frame", "font"):
        return "не то"
    if kind == "badge" and item in NOT_FOR_COINS:
        return "этот значок не продаётся"
    mode = "worth" if fields.get("mode") == "worth" else "fixed"
    try:
        price = max(1, int(fields.get("price") or 1))
        markup = max(-50, min(100000, int(fields.get("markup") or 0)))
    except ValueError:
        return "числа не числа"
    place = db.execute("SELECT COALESCE(MAX(place), 0) + 1 FROM coin_offer").fetchone()[0]
    db.execute("INSERT INTO coin_offer (type, item, mode, price, markup, live, place) VALUES (?,?,?,?,?,1,?)",
               (kind, item, mode, price, markup, place))
    db.commit()
    return "выставлено"


def offer_toggle(db, oid):
    db.execute("UPDATE coin_offer SET live = 1 - live WHERE id = ?", (oid,))
    db.commit()


def offer_delete(db, oid):
    db.execute("DELETE FROM coin_offer WHERE id = ?", (oid,))
    db.commit()
