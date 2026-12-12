// KitsuneT coins: what a person earns by watching, liking and tapping, and what they spend.
//
// Everything is counted here, never on the phone: the phone only reports what it saw, and the
// server decides what counts. Auth is the proved account's key: {"uid", "token"} in every body.
//
//   POST /coins/state    {"lang"}                       -> balance, today's and the week's quests, history, shop
//   POST /coins/report   {"events": [{k,a,s}]}          -> counts watched videos, likes and comments
//   POST /coins/tap      {"events": [{t,x,y}]}          -> the tapper, with a daily cap and a robot check
//   POST /coins/buy      {"offer", "price"}             -> buys a shop offer
//   POST /coins/convert  {"type","id"}                  -> nothing here is sold back for coins: 403
//
// The balance is the sum of a ledger of rows; a spend is one guarded insert, so two requests
// at once cannot spend the same coins twice.

export const MIN_WATCH = 5;
export const MAX_WATCH = 600;
export const REPORT_GAP = 15;
export const MAX_EVENTS = 120;
export const DEEP_SECONDS = 30;
export const REWARD_SCALE = 3.0;
export const ALL_DAILY = "all_daily";
export const ALL_BASE = 50;
export const ALL_STEP = 12;
export const ALL_MOST_STREAK = 6;
export const TAPS_PER_COIN = 10;
export const TAP_COINS_A_DAY = 250;
export const TAP_GAP = 3;
export const TAP_MOST = 80;
export const TAP_REST = 60;
export const NOT_FOR_COINS = new Set(["owner", "admin", "moderator", "helper", "supporter", "creator", "friend"]);

const MSK_MS = 3 * 3600 * 1000;
const AID = /^[0-9]{15,25}$/;
const SECOND = 1000;

// ---------------------------------------------------------------- quests

function quest(id, kind, goal, reward, tier, icon, ru, uk, en) {
  return { id, kind, goal, reward: Math.round((reward * REWARD_SCALE) / 5.0) * 5, tier, icon, ru, uk, en };
}

export const DAILY_POOL = [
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
];
export const WEEKLY_POOL = [
  quest("week_watch400", "watched", 400, 100, 1, "play_circle", "Посмотри 400 видео за неделю", "Переглянь 400 відео за тиждень", "Watch 400 videos this week"),
  quest("week_time300", "minutes", 300, 110, 1, "schedule", "Проведи в TikTok 5 часов за неделю", "Проведи в TikTok 5 годин за тиждень", "Spend 5 hours in TikTok this week"),
  quest("week_like80", "likes", 80, 70, 1, "favorite", "Лайкни 80 видео за неделю", "Вподобай 80 відео за тиждень", "Like 80 videos this week"),
  quest("week_deep60", "deep", 60, 90, 1, "visibility", "Досмотри 60 видео дольше 30 секунд", "Додивись 60 відео довше 30 секунд", "Watch 60 videos for over 30 seconds"),
  quest("week_gift", "gifts", 1, 60, 1, "redeem", "Подари или передай кому-нибудь подарок", "Подаруй або передай комусь подарунок", "Give someone a gift"),
  quest("week_market", "market", 1, 50, 1, "sell", "Купи или продай подарок на маркете", "Купи або продай подарунок на маркеті", "Buy or sell a gift on the market"),
  quest("week_upgrade", "upgrades", 1, 40, 1, "upgrade", "Улучши подарок", "Покращ подарунок", "Upgrade a gift"),
];
export const WEEKLY_ALL = quest("week_alldays4", "alldays", 4, 150, 2, "local_fire_department",
  "Закрой все задания дня 4 раза за неделю", "Закрий усі завдання дня 4 рази за тиждень", "Finish all daily quests on 4 days this week");

// a small seeded generator: the same person gets the same quests the whole day
function seeded(text) {
  let h = 1779033703 ^ text.length;
  for (let i = 0; i < text.length; i++) {
    h = Math.imul(h ^ text.charCodeAt(i), 3432918353);
    h = (h << 13) | (h >>> 19);
  }
  let a = (h ^ (h >>> 16)) >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function sample(list, count, random) {
  const pool = list.slice();
  const out = [];
  while (out.length < count && pool.length) out.push(pool.splice(Math.floor(random() * pool.length), 1)[0]);
  return out;
}

export function dailyFor(uid, day) {
  const random = seeded(uid + ":" + day);
  const chosen = [], kinds = new Set();
  for (const [tier, count] of [[0, 1], [1, 2], [2, 1]]) {
    let options = DAILY_POOL.filter((q) => q.tier === tier && !kinds.has(q.kind));
    if (options.length < count) options = DAILY_POOL.filter((q) => q.tier === tier && !chosen.includes(q));
    for (const q of sample(options, count, random)) {
      chosen.push(q);
      kinds.add(q.kind);
    }
  }
  return chosen;
}

export function weeklyFor(uid, week) {
  return [...sample(WEEKLY_POOL, 3, seeded(uid + ":" + week)), WEEKLY_ALL];
}

// ---------------------------------------------------------------- time (Moscow, like the days people live by)

const iso = (ms) => new Date(ms + MSK_MS).toISOString().slice(0, 10);
export const today = (now) => iso(now);

export function weekDays(now) {
  const d = new Date(now + MSK_MS);
  const monday = Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate()) - ((d.getUTCDay() + 6) % 7) * 86400000;
  return [...Array(7)].map((_, i) => new Date(monday + i * 86400000).toISOString().slice(0, 10));
}

export function weekStartMs(now) {
  return Date.parse(weekDays(now)[0] + "T00:00:00Z") - MSK_MS;
}

export function weekKey(now) {
  const d = new Date(now + MSK_MS);
  const day = new Date(Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate()));
  day.setUTCDate(day.getUTCDate() + 3 - ((day.getUTCDay() + 6) % 7));
  const first = new Date(Date.UTC(day.getUTCFullYear(), 0, 4));
  const number = 1 + Math.round(((day - first) / 86400000 - 3 + ((first.getUTCDay() + 6) % 7)) / 7);
  return `${day.getUTCFullYear()}-W${String(number).padStart(2, "0")}`;
}

// ---------------------------------------------------------------- ledger

export async function balance(db, uid) {
  const r = await db.prepare("SELECT COALESCE(SUM(delta), 0) AS n FROM coin_ledger WHERE uid = ?").bind(uid).first();
  return r ? r.n : 0;
}

export async function earn(db, uid, delta, reason, note, now) {
  await db.prepare("INSERT INTO coin_ledger (uid, delta, reason, note, at) VALUES (?, ?, ?, ?, ?)")
    .bind(uid, Math.trunc(delta), reason, String(note || "").slice(0, 120), Math.floor(now / SECOND)).run();
}

/** Spends coins only if the balance covers it, in one statement. True when it was spent. */
export async function spend(db, uid, price, reason, note, now) {
  if (!(price > 0)) return true;
  const r = await db.prepare(
    "INSERT INTO coin_ledger (uid, delta, reason, note, at) SELECT ?1, ?2, ?3, ?4, ?5 " +
    "WHERE (SELECT COALESCE(SUM(delta), 0) FROM coin_ledger WHERE uid = ?1) >= ?6"
  ).bind(uid, -Math.trunc(price), reason, String(note || "").slice(0, 120), Math.floor(now / SECOND), Math.trunc(price)).run();
  return !!(r.meta && r.meta.changes === 1);
}

// ---------------------------------------------------------------- numbers of the day and the week

const EMPTY = () => ({ watched: 0, minutes: 0, likes: 0, comments: 0, deep: 0 });

async function dayRow(db, uid, day) {
  const r = await db.prepare("SELECT watched, seconds, likes, comments, deep FROM coin_day WHERE uid = ? AND day = ?").bind(uid, day).first();
  return r ? { watched: r.watched, minutes: Math.floor(r.seconds / 60), likes: r.likes, comments: r.comments, deep: r.deep } : EMPTY();
}

async function weekNumbers(db, uid, now) {
  const days = weekDays(now);
  const total = EMPTY();
  const marks = days.map(() => "?").join(",");
  const { results } = await db.prepare(
    `SELECT watched, seconds, likes, comments, deep FROM coin_day WHERE uid = ? AND day IN (${marks})`
  ).bind(uid, ...days).all();
  let seconds = 0;
  for (const r of results || []) {
    total.watched += r.watched;
    seconds += r.seconds;
    total.likes += r.likes;
    total.comments += r.comments;
    total.deep += r.deep;
  }
  total.minutes = Math.floor(seconds / 60);
  const done = await db.prepare(
    `SELECT COUNT(*) AS n FROM coin_claim WHERE uid = ? AND quest = ? AND period IN (${marks})`
  ).bind(uid, ALL_DAILY, ...days.map((d) => "d:" + d)).first();
  total.alldays = done ? done.n : 0;
  const since = Math.floor(weekStartMs(now) / SECOND);
  const count = async (sql, ...args) => {
    const r = await db.prepare(sql).bind(...args).first();
    return r ? r.n : 0;
  };
  total.gifts = await count("SELECT COUNT(*) AS n FROM present_log WHERE from_uid = ? AND at >= ? AND event IN ('gift', 'give')", uid, since);
  total.market = await count("SELECT COUNT(*) AS n FROM present_log WHERE (from_uid = ? OR to_uid = ?) AND at >= ? AND event = 'market'", uid, uid, since);
  total.upgrades = await count("SELECT COUNT(*) AS n FROM present_log WHERE from_uid = ? AND at >= ? AND event = 'upgrade'", uid, since);
  return total;
}

async function streak(db, uid, now) {
  let count = 0;
  let day = now - 86400000;
  while (count < 60) {
    const r = await db.prepare("SELECT 1 AS x FROM coin_claim WHERE uid = ? AND period = ? AND quest = ?").bind(uid, "d:" + iso(day), ALL_DAILY).first();
    if (!r) break;
    count++;
    day -= 86400000;
  }
  return count;
}

export const allReward = (run) => ALL_BASE + ALL_STEP * Math.min(run, ALL_MOST_STREAK);

async function claimed(db, uid, period, qid) {
  return !!(await db.prepare("SELECT 1 AS x FROM coin_claim WHERE uid = ? AND period = ? AND quest = ?").bind(uid, period, qid).first());
}

/** Pays a quest once: the claim row and the coins go in together, and a second try pays nothing. */
async function claim(db, uid, period, qid, reward, got, now) {
  const [first] = await db.batch([
    db.prepare("INSERT OR IGNORE INTO coin_claim (uid, period, quest, at) VALUES (?, ?, ?, ?)").bind(uid, period, qid, Math.floor(now / SECOND)),
    db.prepare("INSERT INTO coin_ledger (uid, delta, reason, note, at) SELECT ?, ?, 'quest', ?, ? WHERE changes() = 1")
      .bind(uid, reward, qid, Math.floor(now / SECOND)),
  ]);
  if (first.meta && first.meta.changes === 1) got.push(qid);
}

export async function settle(db, uid, now) {
  const day = today(now), wk = weekKey(now);
  const got = [];
  const numbers = await dayRow(db, uid, day);
  const todays = dailyFor(uid, day);
  let finished = 0;
  for (const q of todays) {
    if (numbers[q.kind] >= q.goal) {
      finished++;
      if (!(await claimed(db, uid, "d:" + day, q.id))) await claim(db, uid, "d:" + day, q.id, q.reward, got, now);
    }
  }
  if (finished === todays.length && !(await claimed(db, uid, "d:" + day, ALL_DAILY))) {
    await claim(db, uid, "d:" + day, ALL_DAILY, allReward(await streak(db, uid, now)), got, now);
  }
  const week = await weekNumbers(db, uid, now);
  for (const q of weeklyFor(uid, wk)) {
    if (week[q.kind] >= q.goal && !(await claimed(db, uid, "w:" + wk, q.id))) await claim(db, uid, "w:" + wk, q.id, q.reward, got, now);
  }
  return got;
}

// ---------------------------------------------------------------- report

export async function report(db, uid, body, now) {
  const clock = await db.prepare("SELECT last FROM coin_clock WHERE uid = ?").bind(uid).first();
  const last = clock ? clock.last : 0;
  const nowS = Math.floor(now / SECOND);
  if (last && nowS - last < REPORT_GAP) return [429, { error: "too often", wait: REPORT_GAP - (nowS - last) }];
  let budget = last ? Math.floor((nowS - last) * 1.05 + 5) : 90;
  budget = Math.min(budget, 3 * 3600);
  const events = body.events;
  if (!Array.isArray(events)) return [400, { error: "events" }];
  const day = today(now);
  await db.prepare("INSERT INTO coin_day (uid, day) VALUES (?, ?) ON CONFLICT(uid, day) DO NOTHING").bind(uid, day).run();

  // first decide which events can count at all, then let the table say which are new
  const chosen = [];
  let spent = 0;
  for (const one of events.slice(0, MAX_EVENTS)) {
    if (!one || typeof one !== "object") continue;
    const kind = String(one.k || ""), aid = String(one.a || "");
    if (!AID.test(aid) || !["w", "l", "c"].includes(kind)) continue;
    if (kind === "w") {
      let seconds = parseInt(one.s, 10);
      if (!Number.isFinite(seconds)) continue;
      seconds = Math.min(seconds, MAX_WATCH);
      if (seconds < MIN_WATCH || spent + seconds > budget) continue;
      spent += seconds;
      chosen.push({ kind, aid, seconds });
    } else {
      chosen.push({ kind, aid, seconds: 0 });
    }
  }
  const statements = chosen.map((c) => c.kind === "w"
    ? db.prepare("INSERT OR IGNORE INTO coin_seen (uid, day, aid, kind) VALUES (?, ?, ?, 'w')").bind(uid, day, c.aid)
    // a like or a comment counts only on a video that was watched today
    : db.prepare("INSERT OR IGNORE INTO coin_seen (uid, day, aid, kind) SELECT ?1, ?2, ?3, ?4 " +
      "WHERE EXISTS (SELECT 1 FROM coin_seen WHERE uid = ?1 AND day = ?2 AND aid = ?3 AND kind = 'w')").bind(uid, day, c.aid, c.kind));
  const results = statements.length ? await db.batch(statements) : [];
  const counted = { w: 0, l: 0, c: 0 };
  let addSeconds = 0, addDeep = 0;
  chosen.forEach((c, i) => {
    if (!(results[i] && results[i].meta && results[i].meta.changes === 1)) return;
    counted[c.kind]++;
    if (c.kind === "w") {
      addSeconds += c.seconds;
      if (c.seconds >= DEEP_SECONDS) addDeep++;
    }
  });
  if (counted.w || counted.l || counted.c) {
    await db.prepare(
      "UPDATE coin_day SET watched = watched + ?, seconds = seconds + ?, deep = deep + ?, likes = likes + ?, comments = comments + ? WHERE uid = ? AND day = ?"
    ).bind(counted.w, addSeconds, addDeep, counted.l, counted.c, uid, day).run();
  }
  await db.prepare("INSERT INTO coin_clock (uid, last) VALUES (?, ?) ON CONFLICT(uid) DO UPDATE SET last = excluded.last").bind(uid, nowS).run();
  // yesterday's reports are no longer needed to tell a repeat from a new view
  await db.prepare("DELETE FROM coin_seen WHERE day < ?").bind(iso(now - 86400000)).run();
  const got = await settle(db, uid, now);
  return [200, { counted, got, balance: await balance(db, uid) }];
}

// ---------------------------------------------------------------- state

function questView(q, progress, done, language) {
  return { id: q.id, title: q[language] || q.en, goal: q.goal, progress: Math.min(progress, q.goal), reward: q.reward, done, icon: q.icon, tier: q.tier };
}

export async function state(db, uid, body, now) {
  let language = String(body.lang || "ru");
  if (!["ru", "uk", "en"].includes(language)) language = "en";
  await settle(db, uid, now);
  const day = today(now), wk = weekKey(now);
  const numbers = await dayRow(db, uid, day);
  const names = async (period) => new Set(((await db.prepare("SELECT quest FROM coin_claim WHERE uid = ? AND period = ?").bind(uid, period).all()).results || []).map((r) => r.quest));
  const claimedDay = await names("d:" + day), claimedWeek = await names("w:" + wk);
  const week = await weekNumbers(db, uid, now);
  const todays = dailyFor(uid, day);
  const daily = todays.map((q) => questView(q, numbers[q.kind], claimedDay.has(q.id), language));
  const run = await streak(db, uid, now);
  const finished = daily.filter((q) => q.done).length;
  const titles = { ru: "Выполни все задания дня", uk: "Виконай усі завдання дня", en: "Finish every quest of the day" };
  const runs = { ru: (n) => ` · серия ${n} дн.`, uk: (n) => ` · серія ${n} дн.`, en: (n) => ` · ${n}-day streak` };
  daily.push({
    id: ALL_DAILY, title: titles[language] + (run > 0 ? runs[language](run) : ""), goal: todays.length, progress: finished,
    reward: allReward(run), done: claimedDay.has(ALL_DAILY), icon: "local_fire_department", tier: 3, streak: run,
  });
  const history = ((await db.prepare("SELECT delta, reason, note, at FROM coin_ledger WHERE uid = ? ORDER BY id DESC LIMIT 60").bind(uid).all()).results || [])
    .map((r) => ({ delta: r.delta, reason: r.reason, note: r.note, at: r.at }));
  return [200, {
    balance: await balance(db, uid),
    daily,
    weekly: weeklyFor(uid, wk).map((q) => questView(q, week[q.kind], claimedWeek.has(q.id), language)),
    streak: run,
    history,
    sellable: [],
    tap: await tapView(db, uid, now),
    shop: await shop(db, uid),
  }];
}

// ---------------------------------------------------------------- tapper

async function tapRow(db, uid, day) {
  const r = await db.prepare("SELECT taps, coins, strikes, last, hold FROM coin_tap WHERE uid = ? AND day = ?").bind(uid, day).first();
  return r || { taps: 0, coins: 0, strikes: 0, last: 0, hold: 0 };
}

async function tapView(db, uid, now) {
  const r = await tapRow(db, uid, today(now));
  return {
    taps: r.taps, coins: r.coins, most: TAP_COINS_A_DAY, per_coin: TAPS_PER_COIN,
    left: TAPS_PER_COIN - (r.taps % TAPS_PER_COIN), locked: r.coins >= TAP_COINS_A_DAY, hold: Math.max(0, r.hold - Math.floor(now / SECOND)),
  };
}

/** A tap pattern no hand makes: even gaps or the same spot over and over. */
export function robotic(events) {
  if (events.length < 30) return false;
  const times = events.map((e) => e[0]);
  const gaps = [];
  for (let i = 1; i < times.length; i++) if (times[i] - times[i - 1] > 0) gaps.push(times[i] - times[i - 1]);
  if (gaps.length >= 20) {
    const mean = gaps.reduce((a, b) => a + b, 0) / gaps.length;
    const spread = Math.sqrt(gaps.reduce((a, g) => a + (g - mean) ** 2, 0) / gaps.length);
    if (mean > 0 && spread / mean < 0.04) return true;
  }
  const spots = new Map();
  for (const e of events) spots.set(e[1] + "," + e[2], (spots.get(e[1] + "," + e[2]) || 0) + 1);
  return Math.max(...spots.values()) > events.length * 0.7;
}

export async function tap(db, uid, body, now) {
  const nowS = Math.floor(now / SECOND), day = today(now);
  const row = await tapRow(db, uid, day);
  if (row.coins >= TAP_COINS_A_DAY) return [200, { tap: await tapView(db, uid, now), counted: 0, locked: true }];
  if (row.hold > nowS) return [200, { tap: await tapView(db, uid, now), counted: 0, hold: row.hold - nowS }];
  if (row.last && nowS - row.last < TAP_GAP) return [429, { error: "too often", wait: TAP_GAP - (nowS - row.last) }];
  const raw = body.events;
  if (!Array.isArray(raw) || !raw.length) return [400, { error: "events" }];
  const cut = raw.slice(0, TAP_MOST);
  const flagged = cut.filter((o) => o && typeof o === "object" && o.f).length;
  const events = [];
  for (const o of cut) {
    if (!o || typeof o !== "object" || o.f) continue;
    const t = parseInt(o.t, 10), x = parseInt(o.x, 10), y = parseInt(o.y, 10);
    if (![t, x, y].every(Number.isFinite) || t < 0 || x < 0 || y < 0 || x > 2000 || y > 2000) continue;
    events.push([t, x, y]);
  }
  events.sort((a, b) => a[0] - b[0]);
  await db.prepare("INSERT INTO coin_tap (uid, day) VALUES (?, ?) ON CONFLICT(uid, day) DO NOTHING").bind(uid, day).run();
  let strike = cut.length >= 20 && flagged > cut.length * 0.8;
  if (events.length) {
    const span = (events[events.length - 1][0] - events[0][0]) / 1000;
    const allowed = row.last ? nowS - row.last + 5 : 120;
    if (span > allowed) strike = true;
    if (robotic(events)) strike = true;
  }
  if (strike) {
    const rest = TAP_REST * Math.min(row.strikes + 1, 10);
    await db.prepare("UPDATE coin_tap SET strikes = strikes + 1, last = ?, hold = ? WHERE uid = ? AND day = ?").bind(nowS, nowS + rest, uid, day).run();
    return [200, { tap: await tapView(db, uid, now), counted: 0, rejected: true, hold: rest }];
  }
  const room = Math.max(0, (TAP_COINS_A_DAY - row.coins) * TAPS_PER_COIN - (row.taps % TAPS_PER_COIN));
  const counted = Math.min(events.length, room);
  let earned = Math.floor(((row.taps % TAPS_PER_COIN) + counted) / TAPS_PER_COIN);
  earned = Math.min(earned, TAP_COINS_A_DAY - row.coins);
  await db.prepare("UPDATE coin_tap SET taps = taps + ?, coins = coins + ?, last = ? WHERE uid = ? AND day = ?").bind(counted, earned, nowS, uid, day).run();
  if (earned > 0) {
    // one ledger row for the day's taps, grown as it goes
    const r = await db.prepare("UPDATE coin_ledger SET delta = delta + ?, at = ? WHERE uid = ? AND reason = 'tap' AND note = ?").bind(earned, nowS, uid, day).run();
    if (!(r.meta && r.meta.changes > 0)) await earn(db, uid, earned, "tap", day, now);
  }
  return [200, { tap: await tapView(db, uid, now), counted, earned, balance: await balance(db, uid) }];
}

// ---------------------------------------------------------------- shop

async function owns(db, uid, type, item) {
  if (type === "badge") return !!(await db.prepare("SELECT 1 AS x FROM grants WHERE uid = ? AND badge = ?").bind(uid, item).first());
  return false;
}

export async function shop(db, uid) {
  const { results } = await db.prepare("SELECT id, type, item, price FROM coin_offer WHERE live = 1 ORDER BY place, id").all();
  const out = [];
  for (const r of results || []) out.push({ id: r.id, type: r.type, item: r.item, price: r.price, owned: !!uid && (await owns(db, uid, r.type, r.item)) });
  return out;
}

export async function buy(db, uid, body, now) {
  const oid = parseInt(body.offer, 10);
  if (!Number.isFinite(oid)) return [400, { error: "which offer" }];
  const row = await db.prepare("SELECT id, type, item, price, live FROM coin_offer WHERE id = ?").bind(oid).first();
  if (!row || !row.live) return [404, { error: "no such offer" }];
  if (row.type !== "badge" || NOT_FOR_COINS.has(row.item)) return [403, { error: "not for coins" }];
  if (await owns(db, uid, row.type, row.item)) return [409, { error: "already have" }];
  const expected = body.price == null ? row.price : parseInt(body.price, 10);
  if (expected !== row.price) return [409, { error: "price changed", price: row.price }];
  if (!(await spend(db, uid, row.price, "shop_badge", row.item, now))) return [402, { error: "not enough coins" }];
  const given = await db.prepare("INSERT OR IGNORE INTO grants (uid, badge, source, by, at) VALUES (?, ?, 'shop', 'coins', ?)").bind(uid, row.item, now).run();
  if (!(given.meta && given.meta.changes === 1)) {
    // it arrived by another door in the meantime: the coins go back
    await earn(db, uid, row.price, "refund", row.item, now);
    return [409, { error: "already have" }];
  }
  return [200, { ok: true, balance: await balance(db, uid) }];
}

export async function convert() {
  return [403, { error: "not for coins" }];
}

// ---------------------------------------------------------------- admin

/** The owner adds or takes coins away (a ledger row, so it can be read back later). */
export async function adjust(db, uid, delta, note, now) {
  if (!Number.isInteger(delta) || delta === 0 || Math.abs(delta) > 1000000) return [400, { error: "bad amount" }];
  if (delta < 0) {
    if (!(await spend(db, uid, -delta, "admin", note, now))) return [402, { error: "not enough coins" }];
  } else await earn(db, uid, delta, "admin", note, now);
  return [200, { balance: await balance(db, uid) }];
}

export async function offerNew(db, type, item, price, place) {
  if (type !== "badge" || !/^[a-z0-9_]{2,40}$/.test(item) || !Number.isInteger(price) || price < 1 || price > 1000000) return [400, { error: "bad offer" }];
  const r = await db.prepare("INSERT INTO coin_offer (type, item, price, live, place) VALUES (?, ?, ?, 1, ?)").bind(type, item, price, place || 0).run();
  return [200, { id: r.meta.last_row_id }];
}
