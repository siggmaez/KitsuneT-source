// KitsuneT gifts: numbered presents people buy with coins, upgrade, wear, sell and give.
//
//   GET  /presents/kinds                 -> {"kinds": [...], "looks": {...}}     what can be bought
//   GET  /presents/market?kind&sort...   -> {"items": [...], "floor", "count", "floors", "fee"}
//   GET  /presents?uid=                  -> a person's shown presents
//   GET  /presents/worn                  -> {badges: {"gift_<id>": {...}}}      the gift worn beside a name
//   GET  /presents/who?name=             -> {"uid", ...} a TikTok username to an id
//   GET  /icon/<kind>.png                -> a gift's picture
//   POST /presents/{own,buy,give,upgrade,refund,hide,pin,wear,sell,purchase}  {"uid","token",...}
//
// A present has a kind and a number (the 7th of 100 foxes). A collectible one can be upgraded for
// coins into a unique backdrop and pattern, and only then be worn, sold or given on. The market
// takes a small fee. Every coin movement goes through the ledger of coins.js.

import { balance, earn, spend } from "./coins.js";

export const GIVE_WAIT = 5;
export const UPGRADE_COST = 150;
export const DEFAULT_PRICE = 300;
export const MARKET_FEE = 0.05;
export const MOST_PINNED = 6;
export const REFUND_DAYS = 3;
export const REFUND_SHARE = 0.5;
export const SALE_MIN = 10;
export const SALE_MAX = 1000000;
const SECOND = 1000;

// id, title, top colour, bottom colour, weight (the rarer, the smaller)
export const BACKDROPS = [
  ["dawn", "Рассвет", "FFC09F", "E07A5F", 30],
  ["maple", "Клён", "FF8A3D", "B5441B", 30],
  ["snow", "Снег", "EAF2FF", "8FA8C9", 30],
  ["moon", "Луна", "C8B6FF", "5B4B9A", 25],
  ["bamboo", "Бамбук", "B5D36B", "4E7A2C", 25],
  ["ink", "Тушь", "6B6B6B", "151517", 20],
  ["sakura", "Сакура", "FFB7C5", "C2185B", 15],
  ["lake", "Озеро", "4FD1C5", "1D4E89", 12],
  ["sunset", "Закат", "FFB347", "C2185B", 8],
  ["aurora", "Сияние", "7CFFCB", "6A3093", 5],
  ["gold", "Золото", "FFE082", "B8860B", 3],
  ["void", "Пустота", "2B1055", "000000", 2],
];
// the pictures behind these ids are the phone's own icons
export const PATTERNS = [
  ["star", "Звёзды", 30],
  ["favorite_fill", "Сердца", 30],
  ["music_note", "Ноты", 25],
  ["public", "Планеты", 20],
  ["palette", "Палитры", 20],
  ["school", "Шапки", 15],
  ["mic", "Микрофоны", 15],
  ["bolt", "Молнии", 10],
  ["flare", "Вспышки", 8],
  ["verified", "Галочки", 5],
  ["workspace_premium", "Медали", 3],
  ["redeem", "Подарки", 2],
];

export function rarity(table, key) {
  const total = table.reduce((a, r) => a + r[r.length - 1], 0);
  const row = table.find((r) => r[0] === key);
  return row ? row[row.length - 1] / total : 1.0;
}

export function pick(table, random = Math.random) {
  let roll = random() * table.reduce((a, r) => a + r[r.length - 1], 0);
  for (const r of table) {
    roll -= r[r.length - 1];
    if (roll <= 0) return r;
  }
  return table[table.length - 1];
}

/** Hue and saturation of "RRGGBB", or null. */
export function hue(hex) {
  if (!/^[0-9a-fA-F]{6}$/.test(hex || "")) return null;
  const [r, g, b] = [0, 2, 4].map((i) => parseInt(hex.slice(i, i + 2), 16) / 255);
  const max = Math.max(r, g, b), min = Math.min(r, g, b), l = (max + min) / 2;
  if (max === min) return [0, 0];
  const d = max - min;
  const s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
  const h = max === r ? ((g - b) / d + (g < b ? 6 : 0)) / 6 : max === g ? ((b - r) / d + 2) / 6 : ((r - g) / d + 4) / 6;
  return [h, s];
}

/** What a present is worth: its price, scarcity, and (once upgraded) how rare its look is. */
export function worth(kind, made, backdrop, pattern) {
  const base = kind.price > 0 ? kind.price : DEFAULT_PRICE;
  const scarce = 1.0 + (kind.total > 0 ? Math.min(2.0, 10.0 / kind.total) : 0) + (made < 10 ? 0.3 : 0);
  let w = base * scarce;
  if (backdrop) {
    w *= 1.0 + 0.15 / Math.max(0.01, rarity(BACKDROPS, backdrop)) / 10;
    w += UPGRADE_COST;
  }
  if (pattern) w *= 1.0 + 0.15 / Math.max(0.01, rarity(PATTERNS, pattern)) / 10;
  if (backdrop && kind.colour) {
    const mine = hue(kind.colour);
    const look = BACKDROPS.find((r) => r[0] === backdrop);
    const theirs = look ? hue(look[2]) : null;
    if (mine && theirs && mine[1] > 0.15 && theirs[1] > 0.15) {
      const gap = Math.abs(mine[0] - theirs[0]);
      if (Math.min(gap, 1 - gap) < 0.06) w *= 1.6;
    }
  }
  return Math.round(w / 10) * 10;
}

export function looks() {
  return {
    backdrops: BACKDROPS.map((r) => ({ id: r[0], name: r[1], top: r[2], bottom: r[3], chance: Math.round(rarity(BACKDROPS, r[0]) * 1000) / 10 })),
    patterns: PATTERNS.map((r) => ({ id: r[0], name: r[1], chance: Math.round(rarity(PATTERNS, r[0]) * 1000) / 10 })),
    upgrade: UPGRADE_COST,
  };
}

const num = (v) => Number.isInteger(v) ? v : parseInt(v, 10);
const clean = (text, most) => String(text || "").replace(/[\u0000-\u001f\u007f​-‏‪-‮⁦-⁩]/g, "").slice(0, most);
const ID = /^[0-9]{3,25}$/;

async function madeCount(db, kind) {
  return (await db.prepare("SELECT COUNT(*) AS n FROM present WHERE kind = ?").bind(kind).first()).n;
}

async function logEvent(db, pid, event, from, to, price, now) {
  await db.prepare("INSERT INTO present_log (present, event, from_uid, to_uid, price, at) VALUES (?, ?, ?, ?, ?, ?)")
    .bind(pid, event, from || "", to || "", Math.trunc(price || 0), Math.floor(now / SECOND)).run();
}

// ---------------------------------------------------------------- reading

export async function kinds(db) {
  const { results } = await db.prepare(
    "SELECT k.id, k.total, k.title, k.title_ru, k.title_uk, k.colour, k.price, k.live, k.collectible, " +
    "(SELECT COUNT(*) FROM present p WHERE p.kind = k.id) AS made, " +
    "(SELECT at FROM present_art a WHERE a.kind = k.id) AS art FROM present_kind k ORDER BY made"
  ).all();
  return (results || []).map((r) => ({
    id: r.id, total: r.total, left: r.total > 0 ? Math.max(0, r.total - r.made) : -1, title: r.title, title_ru: r.title_ru,
    title_uk: r.title_uk, image: r.art ? `${r.id}.png?v=${r.art}` : "", colour: r.colour, price: r.live ? r.price : 0,
    live: !!r.live, made: r.made, collectible: !!r.collectible,
  }));
}

async function kindsById(db) {
  const { results } = await db.prepare("SELECT id, total, price, colour, collectible FROM present_kind").all();
  const out = new Map();
  for (const r of results || []) out.set(r.id, r);
  return out;
}

async function face(db, uid, faces) {
  if (!uid) return null;
  if (!faces.has(uid)) {
    const f = await db.prepare("SELECT name, handle, avatar FROM present_face WHERE uid = ?").bind(uid).first();
    faces.set(uid, f ? { name: f.name, handle: f.handle, avatar: f.avatar } : null);
  }
  return faces.get(uid);
}

async function history(db, pid) {
  const owners = await db.prepare("SELECT COUNT(DISTINCT to_uid) AS n FROM present_log WHERE present = ?").bind(pid).first();
  const sold = await db.prepare("SELECT price FROM present_log WHERE present = ? AND event = 'market' ORDER BY id DESC LIMIT 1").bind(pid).first();
  return [Math.max(1, owners.n), sold ? sold.price : 0];
}

async function shaped(db, row, byKind, faces, owner, now) {
  const sender = row.anon ? "" : row.from_uid || (row.origin === "buy" ? owner : "");
  const one = {
    id: row.id, kind: row.kind, num: row.num, got: row.got_at, origin: row.origin, from: sender, caption: row.caption,
    backdrop: row.backdrop, pattern: row.pattern, pinned: !!row.pinned, worn: !!row.worn, sale: row.sale, hidden: !!row.hidden, owner, anon: !!row.anon,
  };
  const kind = byKind.get(row.kind);
  if (kind && kind.collectible) {
    one.value = worth(kind, await madeCount(db, row.kind), row.backdrop, row.pattern);
  } else if (kind) {
    one.collectible = false;
    one.worth = kind.price;
    const left = REFUND_DAYS * 86400 - (Math.floor(now / SECOND) - row.got_at);
    if (left > 0 && kind.price > 0) {
      one.refund = Math.floor(kind.price * REFUND_SHARE);
      one.refund_left = left;
    }
  }
  const [owners, sold] = await history(db, row.id);
  one.owners = owners;
  if (sold) one.sold = sold;
  const f = await face(db, sender, faces);
  if (f) one.from_face = f;
  return one;
}

const COLUMNS = "id, kind, num, got_at, origin, from_uid, caption, backdrop, pattern, pinned, worn, sale, hidden, anon";

export async function of(db, uid, everything, now) {
  const byKind = await kindsById(db);
  const faces = new Map();
  const { results } = await db.prepare(
    `SELECT ${COLUMNS} FROM present WHERE owner = ?${everything ? "" : " AND hidden = 0"} ORDER BY pinned = 0, pinned, got_at DESC, id DESC`
  ).bind(uid).all();
  const out = [];
  for (const row of results || []) out.push(await shaped(db, row, byKind, faces, uid, now));
  return out;
}

const totalOf = (list) => list.reduce((a, one) => a + (one.value || one.worth || 0), 0);

export async function own(db, uid, body, now) {
  const listed = await of(db, uid, true, now);
  return [200, { uid, presents: listed, total: totalOf(listed) }];
}

export async function publicOf(db, uid, now) {
  const listed = await of(db, uid, false, now);
  return [200, { uid, presents: listed, total: totalOf(listed) }];
}

const SORTS = {
  cheap: "p.sale ASC, p.sale_at DESC", dear: "p.sale DESC, p.sale_at DESC", new: "p.sale_at DESC", number: "p.num ASC",
};

export async function market(db, query, now) {
  const where = ["p.sale > 0"], args = [];
  for (const [field, column] of [["kind", "p.kind"], ["backdrop", "p.backdrop"], ["pattern", "p.pattern"]]) {
    const wanted = String(query[field] || "");
    if (wanted) {
      where.push(column + " = ?");
      args.push(wanted);
    }
  }
  const order = SORTS[String(query.sort || "cheap")] || SORTS.cheap;
  const byKind = await kindsById(db);
  const faces = new Map();
  const { results } = await db.prepare(
    `SELECT ${COLUMNS.split(", ").map((c) => "p." + c).join(", ")}, p.owner FROM present p WHERE ${where.join(" AND ")} ORDER BY ${order} LIMIT 90`
  ).bind(...args).all();
  const items = [];
  for (const row of results || []) {
    const one = await shaped(db, row, byKind, faces, row.owner, now);
    one.seller = row.owner;
    const seller = await face(db, row.owner, faces);
    if (seller) one.seller_face = seller;
    items.push(one);
  }
  const stats = await db.prepare(`SELECT MIN(p.sale) AS low, COUNT(*) AS n FROM present p WHERE ${where.join(" AND ")}`).bind(...args).first();
  const floors = {};
  for (const r of ((await db.prepare("SELECT kind, MIN(sale) AS low FROM present WHERE sale > 0 GROUP BY kind").all()).results || [])) floors[r.kind] = r.low;
  return { items, floor: stats.low || 0, count: stats.n, floors, fee: MARKET_FEE };
}

/** The gift worn beside a name: what everybody sees next to the badges. */
export async function wornBadges(db, now) {
  const byKind = await kindsById(db);
  const faces = new Map();
  const { results } = await db.prepare(
    `SELECT ${COLUMNS.split(", ").map((c) => "p." + c).join(", ")}, p.owner, p.badge_place, k.title, k.title_ru, k.title_uk, ` +
    "(SELECT at FROM present_art a WHERE a.kind = p.kind) AS art FROM present p JOIN present_kind k ON k.id = p.kind " +
    "WHERE p.worn = 1 AND p.backdrop != ''"
  ).all();
  const out = {};
  for (const row of results || []) {
    if (!row.art) continue;
    const key = "gift_" + row.id;
    const present = await shaped(db, row, byKind, faces, row.owner, now);
    const look = BACKDROPS.find((r) => r[0] === row.backdrop);
    if (look) present.backdrop_colours = [look[2], look[3]];
    out[key] = {
      id: key, colour: "", image: `${row.kind}.png?v=${row.art}`, title: row.title || row.title_ru || row.kind,
      title_ru: row.title_ru || row.title || row.kind, title_uk: row.title_uk || row.title_ru || row.title || row.kind,
      text: "", button: "", users: [row.owner], place: row.badge_place, present,
    };
  }
  return out;
}

// ---------------------------------------------------------------- one's own present

async function owned(db, uid, body) {
  const pid = num(body.present);
  if (!Number.isFinite(pid)) return [null, null];
  const row = await db.prepare("SELECT owner, kind, backdrop, sale, got_at FROM present WHERE id = ?").bind(pid).first();
  return [pid, row && row.owner === uid ? row : null];
}

export async function pin(db, uid, body, now) {
  const [pid, row] = await owned(db, uid, body);
  if (!row) return [403, { error: "not yours" }];
  if (body.on) {
    const c = await db.prepare("SELECT COUNT(*) AS n FROM present WHERE owner = ? AND pinned > 0 AND id != ?").bind(uid, pid).first();
    if (c.n >= MOST_PINNED) return [409, { error: "too many pinned", most: MOST_PINNED }];
    await db.prepare("UPDATE present SET pinned = ? WHERE id = ?").bind(Math.floor(now / SECOND), pid).run();
  } else await db.prepare("UPDATE present SET pinned = 0 WHERE id = ?").bind(pid).run();
  return [200, { ok: true }];
}

export async function wear(db, uid, body) {
  const [pid, row] = await owned(db, uid, body);
  if (!row) return [403, { error: "not yours" }];
  if (body.on && !row.backdrop) return [412, { error: "upgrade first" }];
  await db.prepare("UPDATE present SET worn = 0 WHERE owner = ?").bind(uid).run();
  if (body.on) await db.prepare("UPDATE present SET worn = 1, hidden = 0, badge_place = 999 WHERE id = ?").bind(pid).run();
  return [200, { ok: true }];
}

export async function hide(db, uid, body) {
  const [pid, row] = await owned(db, uid, body);
  if (!row) return [403, { error: "not yours" }];
  if (body.on) await db.prepare("UPDATE present SET hidden = 1, worn = 0, pinned = 0 WHERE id = ?").bind(pid).run();
  else await db.prepare("UPDATE present SET hidden = 0 WHERE id = ?").bind(pid).run();
  return [200, { ok: true }];
}

export async function refund(db, uid, body, now) {
  const [pid, row] = await owned(db, uid, body);
  if (!row) return [403, { error: "not yours" }];
  const kind = await db.prepare("SELECT price, collectible FROM present_kind WHERE id = ?").bind(row.kind).first();
  if (!kind || kind.collectible) return [406, { error: "collectible" }];
  if (Math.floor(now / SECOND) - row.got_at > REFUND_DAYS * 86400) return [410, { error: "too late" }];
  const back = Math.floor(kind.price * REFUND_SHARE);
  // the present goes first: only one of two quick requests gets to delete it, and so to be paid
  const gone = await db.prepare("DELETE FROM present WHERE id = ? AND owner = ?").bind(pid, uid).run();
  if (!(gone.meta && gone.meta.changes === 1)) return [403, { error: "not yours" }];
  await logEvent(db, pid, "refund", uid, "", back, now);
  if (back > 0) await earn(db, uid, back, "refund", row.kind, now);
  return [200, { ok: true, coins: back, balance: await balance(db, uid) }];
}

async function remember(db, uid, body, now) {
  const f = body.face;
  if (!f || typeof f !== "object") return;
  let avatar = clean(f.avatar, 600);
  if (avatar && !/^https:\/\/[a-z0-9.-]+\.(tiktokcdn[a-z0-9-]*\.com|tiktokcdn\.com|ibyteimg\.com|byteimg\.com|muscdn\.com)\//.test(avatar)) avatar = "";
  await db.prepare(
    "INSERT INTO present_face (uid, name, handle, avatar, at) VALUES (?, ?, ?, ?, ?) ON CONFLICT(uid) DO UPDATE SET " +
    "name = excluded.name, handle = excluded.handle, avatar = excluded.avatar, at = excluded.at"
  ).bind(uid, clean(f.name, 60), clean(f.handle, 40), avatar, Math.floor(now / SECOND)).run();
}

export async function sell(db, uid, body, now) {
  const [pid, row] = await owned(db, uid, body);
  if (!row) return [403, { error: "not yours" }];
  const price = num(body.price || 0);
  if (!Number.isFinite(price)) return [400, { error: "price" }];
  if (price <= 0) {
    await db.prepare("UPDATE present SET sale = 0, sale_at = 0 WHERE id = ?").bind(pid).run();
    return [200, { ok: true }];
  }
  if (!row.backdrop) return [412, { error: "upgrade first" }];
  if (price < SALE_MIN || price > SALE_MAX) return [400, { error: "price" }];
  await remember(db, uid, body, now);
  await db.prepare("UPDATE present SET sale = ?, sale_at = ? WHERE id = ? AND owner = ?").bind(price, Math.floor(now / SECOND), pid, uid).run();
  return [200, { ok: true, fee: Math.floor(price * MARKET_FEE) }];
}

// ---------------------------------------------------------------- making and moving presents

/** Makes the next numbered present of a kind. Null when the kind is gone or sold out. */
export async function mint(db, kind, owner, origin, fromUid, caption, anon, beyond, now) {
  const k = await db.prepare("SELECT id, total FROM present_kind WHERE id = ?").bind(kind).first();
  if (!k) return null;
  for (let attempt = 0; attempt < 5; attempt++) {
    if (!beyond && k.total > 0 && (await madeCount(db, kind)) >= k.total) return null;
    const next = ((await db.prepare("SELECT MAX(num) AS n FROM present WHERE kind = ?").bind(kind).first()).n || 0) + 1;
    try {
      const r = await db.prepare(
        "INSERT INTO present (kind, num, owner, got_at, origin, from_uid, caption, anon) VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
      ).bind(kind, next, owner, Math.floor(now / SECOND), origin, fromUid || "", caption || "", anon ? 1 : 0).run();
      const id = r.meta.last_row_id;
      await logEvent(db, id, fromUid ? "gift" : origin, fromUid, owner, 0, now);
      return { id, kind, num: next };
    } catch (error) {
      // two at once took the same number: look again
    }
  }
  return null;
}

export async function buy(db, uid, body, now) {
  const kind = String(body.kind || "");
  const row = await db.prepare("SELECT id, total, price, live FROM present_kind WHERE id = ?").bind(kind).first();
  if (!row || !row.live) return [404, { error: "no such present" }];
  if (row.price <= 0) return [403, { error: "not for sale" }];
  const to = String(body.to || uid);
  if (!ID.test(to)) return [400, { error: "to whom" }];
  if (row.total > 0 && (await madeCount(db, kind)) >= row.total) return [410, { error: "sold out" }];
  // a line break or a tab becomes a space; invisible direction marks go
  const caption = String(body.caption || "").replace(/[\u0000-\u001f\u007f]/g, " ").replace(/[\u200b-\u200f\u202a-\u202e\u2066-\u2069]/g, "")
    .split(/\s+/).filter(Boolean).join(" ").slice(0, 60);
  if (!(await spend(db, uid, row.price, "present", kind, now))) return [402, { error: "not enough coins" }];
  await remember(db, uid, body, now);
  const made = await mint(db, kind, to, to === uid ? "buy" : "gift", to === uid ? "" : uid, caption, !!body.anon, false, now);
  if (!made) {
    await earn(db, uid, row.price, "refund", kind, now);
    return [410, { error: "sold out" }];
  }
  return [200, { present: made, balance: await balance(db, uid) }];
}

export async function upgrade(db, uid, body, now, random = Math.random) {
  const [pid, row] = await owned(db, uid, body);
  if (pid === null) return [400, { error: "which present" }];
  if (!row) return [403, { error: "not yours" }];
  const kind = await db.prepare("SELECT id, total, price, colour, collectible FROM present_kind WHERE id = ?").bind(row.kind).first();
  if (kind && !kind.collectible) return [406, { error: "not collectible" }];
  if (row.backdrop) return [409, { error: "already upgraded" }];
  const backdrop = pick(BACKDROPS, random)[0], pattern = pick(PATTERNS, random)[0];
  if (!(await spend(db, uid, UPGRADE_COST, "upgrade", `${row.kind} ${pid}`, now))) return [402, { error: "not enough coins" }];
  // only one of two quick requests upgrades it; the other gets its coins back
  const r = await db.prepare("UPDATE present SET backdrop = ?, pattern = ? WHERE id = ? AND owner = ? AND backdrop = ''").bind(backdrop, pattern, pid, uid).run();
  if (!(r.meta && r.meta.changes === 1)) {
    await earn(db, uid, UPGRADE_COST, "refund", `${row.kind} ${pid}`, now);
    return [409, { error: "already upgraded" }];
  }
  await logEvent(db, pid, "upgrade", uid, uid, 0, now);
  const made = await madeCount(db, row.kind);
  return [200, { backdrop, pattern, value: kind ? worth(kind, made, backdrop, pattern) : 0, balance: await balance(db, uid) }];
}

export async function give(db, uid, body, now) {
  const pid = num(body.present);
  if (!Number.isFinite(pid)) return [400, { error: "which present" }];
  const to = String(body.to || "");
  if (!ID.test(to) || to === uid) return [400, { error: "to whom" }];
  const row = await db.prepare("SELECT owner, got_at, backdrop FROM present WHERE id = ?").bind(pid).first();
  if (!row || row.owner !== uid) return [403, { error: "not yours" }];
  if (!row.backdrop) return [412, { error: "upgrade first" }];
  if (Math.floor(now / SECOND) - row.got_at < GIVE_WAIT) return [429, { error: "too often" }];
  await remember(db, uid, body, now);
  const r = await db.prepare(
    "UPDATE present SET owner = ?, from_uid = ?, got_at = ?, origin = 'gift', pinned = 0, worn = 0, sale = 0, sale_at = 0, hidden = 0, anon = ? " +
    "WHERE id = ? AND owner = ?"
  ).bind(to, uid, Math.floor(now / SECOND), body.anon ? 1 : 0, pid, uid).run();
  if (!(r.meta && r.meta.changes === 1)) return [403, { error: "not yours" }];
  await logEvent(db, pid, "give", uid, to, 0, now);
  return [200, { ok: true }];
}

export async function purchase(db, uid, body, now) {
  const pid = num(body.present), expected = num(body.price || 0);
  if (!Number.isFinite(pid)) return [400, { error: "which present" }];
  const row = await db.prepare("SELECT owner, sale, kind, num FROM present WHERE id = ?").bind(pid).first();
  if (!row || row.sale <= 0) return [410, { error: "not on sale" }];
  const seller = row.owner, price = row.sale;
  const to = String(body.to || uid);
  if (!ID.test(to)) return [400, { error: "to whom" }];
  if (seller === uid || seller === to) return [409, { error: "yours already" }];
  if (expected && expected !== price) return [409, { error: "price changed", price }];
  const note = `${row.kind} #${row.num}`;
  if (!(await spend(db, uid, price, "market_buy", note, now))) return [402, { error: "not enough coins" }];
  await remember(db, uid, body, now);
  const fee = Math.floor(price * MARKET_FEE);
  const gift = to !== uid;
  // the present changes hands only if it is still the seller's and still at that price
  const moved = await db.prepare(
    "UPDATE present SET owner = ?, from_uid = ?, got_at = ?, origin = ?, pinned = 0, worn = 0, sale = 0, sale_at = 0, hidden = 0, anon = ? " +
    "WHERE id = ? AND owner = ? AND sale = ?"
  ).bind(to, gift ? uid : seller, Math.floor(now / SECOND), gift ? "gift" : "market", gift && body.anon ? 1 : 0, pid, seller, price).run();
  if (!(moved.meta && moved.meta.changes === 1)) {
    await earn(db, uid, price, "refund", note, now);
    return [410, { error: "not on sale" }];
  }
  await earn(db, seller, price - fee, "market_sell", note, now);
  await logEvent(db, pid, "market", seller, uid, price, now);
  if (gift) await logEvent(db, pid, "gift", uid, to, 0, now);
  return [200, { ok: true, balance: await balance(db, uid) }];
}

// ---------------------------------------------------------------- the owner's side

export async function kindSave(db, f, png, now) {
  const id = String(f.id || "");
  if (!/^[a-z0-9_]{2,40}$/.test(id)) return [400, { error: "bad id" }];
  const total = num(f.total ?? 0), price = num(f.price ?? 0);
  if (!Number.isInteger(total) || total < 0 || total > 1000000 || !Number.isInteger(price) || price < 0 || price > 1000000) return [400, { error: "bad numbers" }];
  const colour = /^[0-9a-fA-F]{6}$/.test(f.colour || "") ? f.colour.toUpperCase() : "";
  await db.prepare(
    "INSERT INTO present_kind (id, title, title_ru, title_uk, colour, total, price, live, collectible) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) " +
    "ON CONFLICT(id) DO UPDATE SET title = excluded.title, title_ru = excluded.title_ru, title_uk = excluded.title_uk, colour = excluded.colour, " +
    "total = excluded.total, price = excluded.price, live = excluded.live, collectible = excluded.collectible"
  ).bind(id, clean(f.title, 60), clean(f.title_ru, 60), clean(f.title_uk, 60), colour, total, price, f.live === false ? 0 : 1, f.collectible === false ? 0 : 1).run();
  if (png && png.byteLength) {
    if (png.byteLength > 300 * 1024) return [413, { error: "the picture is too big" }];
    await db.prepare("INSERT INTO present_art (kind, png, at) VALUES (?, ?, ?) ON CONFLICT(kind) DO UPDATE SET png = excluded.png, at = excluded.at")
      .bind(id, png, Math.floor(now / SECOND)).run();
  }
  return [200, { ok: true, id }];
}

export async function toggle(db, id, live) {
  const r = await db.prepare("UPDATE present_kind SET live = ? WHERE id = ?").bind(live ? 1 : 0, id).run();
  return r.meta && r.meta.changes === 1 ? [200, { ok: true }] : [404, { error: "no such present" }];
}

/** Gives a present to somebody, past its total (the owner's own gifts to people). */
export async function giveOut(db, kind, to, caption, now) {
  if (!ID.test(String(to))) return [400, { error: "to whom" }];
  const made = await mint(db, kind, String(to), "owner", "", clean(caption, 60), false, true, now);
  return made ? [200, { present: made }] : [404, { error: "no such present" }];
}

export async function art(db, name) {
  const m = /^([a-z0-9_]{2,40})\.png$/.exec(name);
  if (!m) return null;
  const r = await db.prepare("SELECT png FROM present_art WHERE kind = ?").bind(m[1]).first();
  return r ? r.png : null;
}
