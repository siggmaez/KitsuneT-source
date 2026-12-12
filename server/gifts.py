import html
import secrets
import threading
import time

use = {}

ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
PARTS = 3
PART = 4
FAILS_MOST = 25
FAILS_WINDOW = 600
PERKS = {"gradient": "доступ к градиенту ника"}

_fails = {}
_fails_lock = threading.Lock()


def prepare(db):
    db.executescript("""
        CREATE TABLE IF NOT EXISTS gift (
            code     TEXT PRIMARY KEY,
            badges   TEXT NOT NULL DEFAULT '',
            frames   TEXT NOT NULL DEFAULT '',
            uses_max INTEGER NOT NULL DEFAULT 1,
            uses     INTEGER NOT NULL DEFAULT 0,
            note     TEXT NOT NULL DEFAULT '',
            made     INTEGER NOT NULL DEFAULT 0,
            off      INTEGER NOT NULL DEFAULT 0
        );
        CREATE TABLE IF NOT EXISTS gift_used (
            code TEXT NOT NULL,
            uid  TEXT NOT NULL,
            at   INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY (code, uid)
        );
        CREATE TABLE IF NOT EXISTS supporter_invite (
            uid  TEXT PRIMARY KEY,
            link TEXT NOT NULL DEFAULT '',
            made INTEGER NOT NULL DEFAULT 0
        );
    """)
    gift_cols = [row[1] for row in db.execute("PRAGMA table_info(gift)")]
    if "perks" not in gift_cols:
        db.execute("ALTER TABLE gift ADD COLUMN perks TEXT NOT NULL DEFAULT ''")
    if "by_user" not in gift_cols:
        db.execute("ALTER TABLE gift ADD COLUMN by_user TEXT NOT NULL DEFAULT ''")
    if "presents" not in gift_cols:
        db.execute("ALTER TABLE gift ADD COLUMN presents TEXT NOT NULL DEFAULT ''")
    if "coins" not in gift_cols:
        db.execute("ALTER TABLE gift ADD COLUMN coins INTEGER NOT NULL DEFAULT 0")
    if "fonts" not in gift_cols:
        db.execute("ALTER TABLE gift ADD COLUMN fonts TEXT NOT NULL DEFAULT ''")
    columns = [row[1] for row in db.execute("PRAGMA table_info(mail)")]
    if columns and "action" not in columns:
        db.execute("ALTER TABLE mail ADD COLUMN action TEXT NOT NULL DEFAULT ''")
    db.commit()


def fresh_code():
    raw = "".join(secrets.choice(ALPHABET) for _ in range(PARTS * PART))
    return "-".join(raw[i:i + PART] for i in range(0, len(raw), PART))


def tidy(code):
    plain = "".join(ch for ch in str(code or "").upper() if ch.isalnum())
    if len(plain) != PARTS * PART:
        return ""
    return "-".join(plain[i:i + PART] for i in range(0, len(plain), PART))


def make(db, badges, frames, uses_max, count, note, perks=(), by_user="", presents=(), coins=0, fonts=()):
    badges = [b for b in badges if db.execute("SELECT 1 FROM badge WHERE id = ?", (b,)).fetchone()]
    frames = [f for f in frames if db.execute("SELECT 1 FROM frame WHERE id = ?", (f,)).fetchone()]
    perks = [p for p in perks if p in PERKS]
    presents = [k for k in presents if db.execute("SELECT 1 FROM present_kind WHERE id = ?", (k,)).fetchone()]
    fonts = [f for f in fonts if db.execute("SELECT 1 FROM nick_font WHERE id = ?", (f,)).fetchone()] if fonts else []
    coins = max(0, min(1000000, int(coins or 0)))
    if not badges and not frames and not perks and not presents and not coins and not fonts:
        return []
    uses_max = max(0, min(1000000, int(uses_max)))
    count = max(1, min(500, int(count)))
    now = int(time.time())
    made = []
    while len(made) < count:
        code = fresh_code()
        try:
            db.execute("INSERT INTO gift (code, badges, frames, uses_max, uses, note, made, off, perks, by_user, presents, coins, fonts)"
                       " VALUES (?,?,?,?,0,?,?,0,?,?,?,?,?)",
                       (code, ",".join(badges), ",".join(frames), uses_max, note[:200], now, ",".join(perks), by_user, ",".join(presents),
                        coins, ",".join(fonts)))
            made.append(code)
        except Exception:
            continue
    db.commit()
    return made


def _failed(keys):
    now = time.time()
    with _fails_lock:
        for key in keys:
            stamps = [t for t in _fails.get(key, []) if now - t < FAILS_WINDOW]
            stamps.append(now)
            _fails[key] = stamps


def _blocked(keys):
    now = time.time()
    with _fails_lock:
        for key in keys:
            if len([t for t in _fails.get(key, []) if now - t < FAILS_WINDOW]) >= FAILS_MOST:
                return True
    return False


def redeem(body, ip):
    uid = str(body.get("uid") or "")
    keys = ["uid:" + uid]
    if _blocked(keys):
        return 429, {"error": "too many wrong codes, try again in 10 minutes"}
    db = use["connect"]()
    try:
        if use["vouched"](db, body) != uid or not uid:
            return 403, {"error": "prove"}
        code = tidy(body.get("code"))
        row = db.execute("SELECT badges, frames, uses_max, uses, off, perks, presents, coins, fonts FROM gift WHERE code = ?",
                         (code,)).fetchone() if code else None
        if not row or row[4]:
            _failed(keys)
            return 404, {"error": "no such code"}
        if db.execute("SELECT 1 FROM gift_used WHERE code = ? AND uid = ?", (code, uid)).fetchone():
            return 409, {"error": "already used"}
        if row[2] and row[3] >= row[2]:
            return 410, {"error": "used up"}
        new_badges = [b for b in row[0].split(",") if b and not db.execute(
            "SELECT 1 FROM held WHERE uid = ? AND badge = ?", (uid, b)).fetchone()]
        new_frames = [f for f in row[1].split(",") if f and not db.execute(
            "SELECT 1 FROM frame_given WHERE uid = ? AND frame = ?", (uid, f)).fetchone()]
        new_perks = [p for p in (row[5] or "").split(",") if p in PERKS and not db.execute(
            "SELECT 1 FROM perk WHERE uid = ? AND perk = ?", (uid, p)).fetchone()]
        new_presents = [k for k in (row[6] or "").split(",")
                        if k and db.execute("SELECT 1 FROM present_kind WHERE id = ?", (k,)).fetchone()]
        new_coins = int(row[7] or 0)
        have_fonts = set(use["fonts"].holds(db, uid)) if use.get("fonts") else set()
        new_fonts = [f for f in (row[8] or "").split(",") if f and f not in have_fonts]
        if not new_badges and not new_frames and not new_perks and not new_presents and not new_coins and not new_fonts:
            return 409, {"error": "already have"}
        now = int(time.time())
        cur = db.execute("UPDATE gift SET uses = uses + 1 WHERE code = ? AND (uses_max = 0 OR uses < uses_max)",
                         (code,))
        if cur.rowcount != 1:
            db.rollback()
            return 410, {"error": "used up"}
        db.execute("INSERT INTO gift_used (code, uid, at) VALUES (?,?,?)", (code, uid, now))
        got_badges, got_frames, got_perks, got_presents, got_fonts = [], [], [], [], []
        if new_coins > 0:
            use["coins"].add(db, uid, new_coins, "code", code)
        for font in new_fonts:
            if use["fonts"].give(db, uid, font):
                title = db.execute("SELECT COALESCE(NULLIF(title_ru, ''), title, id) FROM nick_font WHERE id = ?", (font,)).fetchone()
                got_fonts.append({"id": font, "title": title[0] if title else font})
        for kind in new_presents:
            made = use["presents"].mint(db, kind, uid, "code", beyond=True)
            if made:
                title = db.execute("SELECT COALESCE(NULLIF(title_ru, ''), title, id) FROM present_kind WHERE id = ?", (kind,)).fetchone()
                made["title"] = title[0] if title else kind
                got_presents.append(made)
        for perk in new_perks:
            db.execute("INSERT OR IGNORE INTO perk (uid, perk, given_at) VALUES (?,?,?)", (uid, perk, now))
            got_perks.append({"id": perk, "title": PERKS[perk]})
        for badge in new_badges:
            title = db.execute("SELECT COALESCE(NULLIF(title_ru, ''), title, id) FROM badge WHERE id = ?",
                               (badge,)).fetchone()
            if not title:
                continue
            db.execute("INSERT OR IGNORE INTO held (uid, badge, given_at) VALUES (?, ?, ?)", (uid, badge, now))
            got_badges.append({"id": badge, "title": title[0]})
            granted(db, uid, badge)
        for frame in new_frames:
            title = db.execute("SELECT COALESCE(NULLIF(title_ru, ''), title, id) FROM frame WHERE id = ?",
                               (frame,)).fetchone()
            if not title:
                continue
            db.execute("INSERT OR IGNORE INTO frame_given (uid, frame, given_at) VALUES (?,?,?)", (uid, frame, now))
            got_frames.append({"id": frame, "title": title[0]})
        db.commit()
        if use.get("tell"):
            try:
                use["tell"]("Подарочный код <code>%s</code> активирован: <code>%s</code>" % (code, uid))
            except Exception:
                pass
        return 200, {"badges": got_badges, "frames": got_frames, "perks": got_perks, "presents": got_presents,
                     "coins": new_coins, "fonts": got_fonts}
    finally:
        db.close()


WELCOME_TITLE = "Спасибо за поддержку MargyT!"
WELCOME_BODY = (
    "Привет! Ты получил значок саппортера. Огромное спасибо, что поддерживаешь MargyT: "
    "благодаря тебе мод живёт и обновляется.\n\n"
    "Для саппортеров есть закрытый чат в Telegram: там бета-версии раньше всех, новости и общение. "
    "Нажми кнопку ниже, и я дам тебе личную ссылку-приглашение. Она одноразовая и работает только для тебя.")


def granted(db, uid, badge):
    if badge != use.get("supporter"):
        return
    if db.execute("SELECT 1 FROM mail WHERE to_uid = ? AND action = 'supporter_chat'", (uid,)).fetchone():
        return
    db.execute("INSERT INTO mail (to_uid, version, title, body, sender, sent, until, action)"
               " VALUES (?, '', ?, ?, ?, ?, 0, 'supporter_chat')",
               (uid, WELCOME_TITLE, WELCOME_BODY, "Нарезанный", int(time.time())))


def invite(body, ip):
    uid = str(body.get("uid") or "")
    db = use["connect"]()
    try:
        if use["vouched"](db, body) != uid or not uid:
            return 403, {"error": "prove"}
        if not db.execute("SELECT 1 FROM held WHERE uid = ? AND badge = ?", (uid, use["supporter"])).fetchone() \
                and not db.execute("SELECT 1 FROM perk WHERE uid = ? AND perk = 'supporter'", (uid,)).fetchone():
            return 403, {"error": "supporters only"}
        group = use["group"]()
        if not group:
            return 503, {"error": "no group"}
        row = db.execute("SELECT link, made FROM supporter_invite WHERE uid = ?", (uid,)).fetchone()
        if row and row[0]:
            return 200, {"link": row[0]}
        answer = use["telegram"]("createChatInviteLink", chat_id=group, member_limit=1,
                                 name=("MargyT " + uid)[:32])
        link = (answer.get("result") or {}).get("invite_link")
        if not link:
            return 502, {"error": "telegram did not give a link"}
        db.execute("INSERT INTO supporter_invite (uid, link, made) VALUES (?,?,?)"
                   " ON CONFLICT(uid) DO UPDATE SET link = excluded.link, made = excluded.made",
                   (uid, link, int(time.time())))
        db.commit()
        if use.get("tell"):
            try:
                use["tell"]("Ссылка в чат саппортеров выдана: <code>%s</code>" % uid)
            except Exception:
                pass
        return 200, {"link": link}
    finally:
        db.close()


def page_body(db, made=(), actor=None):
    is_owner = actor is None or actor.get("role") == "owner"
    badges = db.execute("SELECT id, COALESCE(NULLIF(title_ru, ''), title, id), image FROM badge ORDER BY id").fetchall()
    if not is_owner:
        badges = [b for b in badges if b[0] != "owner"]
    frames = db.execute("SELECT id, COALESCE(NULLIF(title_ru, ''), title, id) FROM frame ORDER BY place, id").fetchall()
    if is_owner:
        codes = db.execute("SELECT code, badges, frames, uses_max, uses, note, made, off, perks, by_user, presents, coins, fonts FROM gift"
                           " ORDER BY made DESC, code LIMIT 300").fetchall()
    else:
        codes = db.execute("SELECT code, badges, frames, uses_max, uses, note, made, off, perks, by_user, presents, coins, fonts FROM gift"
                           " WHERE by_user = ? ORDER BY made DESC, code LIMIT 300", (actor["user"],)).fetchall()
    ticks = "".join(
        "<label class=tick><input type=checkbox name=badge value='%s'><img src='/icon/%s'>%s</label>"
        % (html.escape(b[0]), html.escape((b[2] or "note.png").split("?")[0]), html.escape(b[1])) for b in badges)
    rings = "".join(
        "<label class=tick><input type=checkbox name=frame value='%s'>%s</label>"
        % (html.escape(f[0]), html.escape(f[1])) for f in frames)
    rows = []
    for c in codes:
        what = [x for x in c[1].split(",") if x] + ["рамка " + x for x in c[2].split(",") if x] \
            + [PERKS.get(x, x) for x in (c[8] or "").split(",") if x] \
            + ["подарок " + x for x in (c[10] or "").split(",") if x] \
            + ["шрифт " + x for x in (c[12] or "").split(",") if x] \
            + (["%d коинов" % c[11]] if c[11] else [])
        left = "%d из %s" % (c[4], c[3] if c[3] else "∞")
        spent = bool(c[3]) and c[4] >= c[3]
        by_chip = ("<span class=chip>от %s</span>" % html.escape(c[9])) if (is_owner and c[9]) else ""
        rows.append(
            "<div class=item%s><div class=main><div class=title style='font-family:monospace;letter-spacing:.04em'>"
            "%s</div><div>%s<span class='chip%s'>%s</span>%s%s</div>%s</div><div class=side>"
            "<button type=button class='icon quiet' title='Скопировать' onclick=\"navigator.clipboard&&"
            "navigator.clipboard.writeText('%s');this.firstChild.textContent='check'\"><span class=ms>content_copy</span></button>"
            "<form method=post action='/admin/gifts/off'><input type=hidden name=code value='%s'>"
            "<button class='icon quiet' title='%s'><span class=ms>%s</span></button></form></div></div>"
            % (" style='opacity:.5'" if c[7] else "", html.escape(c[0]),
               "".join("<span class=chip>%s</span>" % html.escape(w) for w in what),
               " bad" if spent else " ok", left,
               "<span class='chip bad'>выключен</span>" if c[7] else "",
               by_chip,
               ("<div class=dim>%s</div>" % html.escape(c[5])) if c[5] else "",
               html.escape(c[0]), html.escape(c[0]), "Включить" if c[7] else "Выключить",
               "toggle_off" if c[7] else "toggle_on"))
    fresh = ""
    if made:
        fresh = ("<h2>Только что созданы</h2><div class=card><textarea id=fresh rows=%d readonly"
                 " style='font-family:monospace'>%s</textarea><div class=actions>"
                 "<button type=button onclick=\"navigator.clipboard&&navigator.clipboard.writeText("
                 "document.getElementById('fresh').value);this.textContent='Скопировано'\">"
                 "<span class=ms>content_copy</span>Скопировать все</button></div></div>"
                 % (min(10, len(made) + 1), html.escape("\n".join(made))))
    listed = ("<div class=list>%s</div>" % "".join(rows)) if rows else "<div class=empty>пока пусто</div>"
    present_kinds = db.execute("SELECT id, COALESCE(NULLIF(title_ru, ''), title, id) FROM present_kind WHERE live = 1 ORDER BY made").fetchall()
    font_kinds = db.execute("SELECT id, COALESCE(NULLIF(title_ru, ''), title, id) FROM nick_font WHERE live = 1 ORDER BY place, id").fetchall()
    perks_block = (
        "<label>Доступы</label><div class=ticks><label class=tick><input type=checkbox name=perk value='gradient'>Градиент ника</label></div>"
        + ("<label>Подарки</label><div class=ticks>%s</div>" % "".join(
            "<label class=tick><input type=checkbox name=present value='%s'>%s</label>" % (html.escape(k[0]), html.escape(k[1])) for k in present_kinds)
           if present_kinds and (actor is None or actor.get("role") != "helper_nogifts") else "")
        + ("<label>Шрифты ника</label><div class=ticks>%s</div>" % "".join(
            "<label class=tick><input type=checkbox name=font value='%s'>%s</label>" % (html.escape(f[0]), html.escape(f[1])) for f in font_kinds)
           if font_kinds else "")
        + ("<label>Марги-коины</label><input name=coins type=number min=0 max=1000000 value=0>" if is_owner else "")
    )
    perk_card = (
        """
        <a class=card href="/admin/presents" style="display:block;color:inherit;text-decoration:none"><b>Подарки</b> <span class=dim>выпуск, тираж, цена, выдача</span></a>
        <a class=card href="/admin/fonts" style="display:block;color:inherit;text-decoration:none"><b>Шрифты ников</b> <span class=dim>выдача, новые шрифты</span></a>
        <a class=card href="/admin/coinshop" style="display:block;color:inherit;text-decoration:none"><b>Лавка за коины</b> <span class=dim>значки, рамки и шрифты за марги-коины</span></a>
        <details class=card>
          <summary><b>Доступ к градиенту ника</b></summary>
          <form method=post action="/admin/perk">
            <label>ID аккаунта TikTok</label><input name=uid inputmode=numeric placeholder="7629780849048077328">
            <input type=hidden name=perk value=gradient>
            <div class=actions><button name=how value=give><span class=ms>add</span>Выдать</button>
            <button name=how value=take class=quiet><span class=ms>remove</span>Забрать</button></div>
          </form>
        </details>
        """ if is_owner else ""
    )
    uses_label = "Активаций у одного кода, 0 без ограничений" if is_owner else "Активаций у одного кода (до 20; если выбран supporter, максимум 2)"
    uses_attrs = "min=0" if is_owner else "min=1 max=20"
    count_attrs = "min=1 max=500" if is_owner else "min=1 max=10"
    count_label = "Сколько кодов" if is_owner else "Сколько кодов (до 10; для supporter 1)"
    return """
        <h1>Подарочные коды</h1>
        <p class=dim>Код вводят в MargyT: Настройки › Профиль › «Промокод» (в 2.4.1: Значки › «Мои значки» › «Подарочный код»).
        Один человек активирует код один раз и только если получит что-то новое. 12 случайных знаков,
        после 10 неверных попыток за 10 минут ввод закрывается.</p>
        %s
        <details class=card%s>
          <summary><b>Создать коды</b></summary>
          <form method=post action="/admin/gifts/new">
            <label>Значки</label><div class=ticks>%s</div>
            <label>Рамки</label><div class=ticks>%s</div>
            %s
            <div class=row>
              <div><label>%s</label>
                   <input name=uses_max type=number value=1 %s inputmode=numeric></div>
              <div><label>%s</label><input name=count type=number value=1 %s inputmode=numeric></div>
            </div>
            <label>Заметка для себя</label><input name=note placeholder="розыгрыш, мерч...">
            <div class=actions><button><span class=ms>add</span>Создать</button></div>
          </form>
        </details>
        %s
        <h2>%s</h2>
        %s
    """ % (fresh, "" if made else " open", ticks or "<span class=dim>нет значков</span>",
           rings or "<span class=dim>нет рамок</span>", perks_block,
           uses_label, uses_attrs, count_label, count_attrs,
           perk_card, "Все коды" if is_owner else "Твои коды", listed)


def toggle(db, code, by_user=None):
    if by_user is not None:
        db.execute("UPDATE gift SET off = 1 - off WHERE code = ? AND by_user = ?", (code, by_user))
    else:
        db.execute("UPDATE gift SET off = 1 - off WHERE code = ?", (code,))
    db.commit()
