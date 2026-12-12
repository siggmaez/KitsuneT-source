// Gift codes: "ABCD-EFGH-JKLM" gives coins, numbered presents and badges to whoever enters it.
//
//   POST /gift   {"uid","token","code"} -> {"coins", "presents": [...], "badges": [...]}
//
// The owner makes codes with a number of uses (0 for no limit). A person uses a code once.
// Wrong codes are counted per account: after too many in ten minutes it stops answering.

import { earn } from "./coins.js";
import { mint } from "./presents.js";

export const ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
export const PARTS = 3;
export const PART = 4;
export const FAILS_MOST = 25;
export const FAILS_WINDOW_S = 600;
const SECOND = 1000;

export function freshCode(random = crypto.getRandomValues.bind(crypto)) {
  const raw = new Uint8Array(PARTS * PART);
  random(raw);
  const letters = [...raw].map((b) => ALPHABET[b % ALPHABET.length]).join("");
  return [...Array(PARTS)].map((_, i) => letters.slice(i * PART, (i + 1) * PART)).join("-");
}

/** "abcd efgh jklm" to "ABCD-EFGH-JKLM", or "" when it cannot be a code. */
export function tidy(code) {
  const plain = String(code || "").toUpperCase().replace(/[^A-Z0-9]/g, "");
  if (plain.length !== PARTS * PART) return plain.length >= 4 && plain.length <= 24 ? plain : "";  // a word the owner chose
  return [...Array(PARTS)].map((_, i) => plain.slice(i * PART, (i + 1) * PART)).join("-");
}

export async function make(db, f, now, makeCode = freshCode) {
  const coins = Math.max(0, Math.min(1000000, Math.trunc(Number(f.coins) || 0)));
  const presents = (Array.isArray(f.presents) ? f.presents : []).map(String).filter((k) => /^[a-z0-9_]{2,40}$/.test(k));
  const badges = (Array.isArray(f.badges) ? f.badges : []).map(String).filter((b) => /^[a-z0-9_]{2,40}$/.test(b));
  if (!coins && !presents.length && !badges.length) return [400, { error: "a code must give something" }];
  const usesMax = Math.max(0, Math.min(1000000, Math.trunc(Number(f.uses ?? 1))));
  const count = Math.max(1, Math.min(500, Math.trunc(Number(f.count ?? 1))));
  const made = [];
  // a word of the owner's choosing: one code, or nothing
  if (f.code) {
    const word = tidy(f.code);
    if (!word) return [400, { error: "a code is 4 to 24 letters and digits" }];
    makeCode = () => word;
  }
  for (let tries = 0; made.length < (f.code ? 1 : count) && tries < (f.code ? 1 : count * 10); tries++) {
    const code = makeCode();
    try {
      await db.prepare(
        "INSERT INTO gift_code (code, coins, presents, badges, uses_max, uses, note, made, off) VALUES (?, ?, ?, ?, ?, 0, ?, ?, 0)"
      ).bind(code, coins, presents.join(","), badges.join(","), usesMax, String(f.note || "").slice(0, 200), Math.floor(now / SECOND)).run();
      made.push(code);
    } catch (error) {
      // the same code twice: another one
    }
  }
  if (f.code && !made.length) return [409, { error: "such a code already exists" }];
  return [200, { codes: made }];
}

async function blocked(db, uid, now) {
  const r = await db.prepare("SELECT COUNT(*) AS n FROM gift_try WHERE uid = ? AND at >= ?").bind(uid, Math.floor(now / SECOND) - FAILS_WINDOW_S).first();
  return r.n >= FAILS_MOST;
}

async function failed(db, uid, now) {
  await db.prepare("DELETE FROM gift_try WHERE at < ?").bind(Math.floor(now / SECOND) - FAILS_WINDOW_S).run();
  await db.prepare("INSERT INTO gift_try (uid, at) VALUES (?, ?)").bind(uid, Math.floor(now / SECOND)).run();
}

export async function redeem(db, uid, body, now) {
  if (await blocked(db, uid, now)) return [429, { error: "too many wrong codes, try again in 10 minutes" }];
  const code = tidy(body.code);
  const row = code ? await db.prepare("SELECT coins, presents, badges, uses_max, uses, off FROM gift_code WHERE code = ?").bind(code).first() : null;
  if (!row || row.off) {
    await failed(db, uid, now);
    return [404, { error: "no such code" }];
  }
  if (await db.prepare("SELECT 1 AS x FROM gift_used WHERE code = ? AND uid = ?").bind(code, uid).first()) return [409, { error: "already used" }];
  if (row.uses_max && row.uses >= row.uses_max) return [410, { error: "used up" }];

  const kinds = [];
  for (const k of (row.presents || "").split(",").filter(Boolean)) {
    if (await db.prepare("SELECT 1 AS x FROM present_kind WHERE id = ?").bind(k).first()) kinds.push(k);
  }
  const badges = [];
  for (const b of (row.badges || "").split(",").filter(Boolean)) {
    if (!(await db.prepare("SELECT 1 AS x FROM grants WHERE uid = ? AND badge = ?").bind(uid, b).first())) badges.push(b);
  }
  if (!row.coins && !kinds.length && !badges.length) return [409, { error: "already have" }];

  // the code is taken first, in one guarded statement, so two at once cannot both use the last use
  const took = await db.prepare("UPDATE gift_code SET uses = uses + 1 WHERE code = ? AND (uses_max = 0 OR uses < uses_max)").bind(code).run();
  if (!(took.meta && took.meta.changes === 1)) return [410, { error: "used up" }];
  const marked = await db.prepare("INSERT OR IGNORE INTO gift_used (code, uid, at) VALUES (?, ?, ?)").bind(code, uid, Math.floor(now / SECOND)).run();
  if (!(marked.meta && marked.meta.changes === 1)) {
    await db.prepare("UPDATE gift_code SET uses = uses - 1 WHERE code = ?").bind(code).run();
    return [409, { error: "already used" }];
  }
  if (row.coins > 0) await earn(db, uid, row.coins, "code", code, now);
  const gotPresents = [];
  for (const kind of kinds) {
    const made = await mint(db, kind, uid, "code", "", "", false, true, now);
    if (made) {
      const t = await db.prepare("SELECT COALESCE(NULLIF(title_ru, ''), title, id) AS t FROM present_kind WHERE id = ?").bind(kind).first();
      made.title = t ? t.t : kind;
      gotPresents.push(made);
    }
  }
  for (const badge of badges) {
    await db.prepare("INSERT OR IGNORE INTO grants (uid, badge, source, by, at) VALUES (?, ?, 'code', 'code', ?)").bind(uid, badge, now).run();
  }
  return [200, { coins: row.coins, presents: gotPresents, badges: badges.map((id) => ({ id, title: id })) }];
}

export async function toggle(db, code, off) {
  const c = tidy(code);
  const r = await db.prepare("UPDATE gift_code SET off = ? WHERE code = ?").bind(off ? 1 : 0, c).run();
  return r.meta && r.meta.changes === 1 ? [200, { ok: true }] : [404, { error: "no such code" }];
}
