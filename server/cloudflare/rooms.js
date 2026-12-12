// Watching together: up to four people see the same video at the same place.
//
//   POST /room                 {"device"}                              -> {"code", "member"}
//   POST /room/join            {"device", "code"}                      -> {"code", "member", "owner": false}
//   GET  /room/<code>?member=  (polled every 1-2 s)                   -> {"aid", "position", "at", "version",
//                                                                         "leaderOnly", "members", "owner", "reactions"}
//   POST /room/<code>/state    {"member", "aid", "position"}           -> {"version"}
//   POST /room/<code>/react    {"member", "emoji"}                     -> {"ok": true}
//   POST /room/<code>/mode     {"member", "leaderOnly"}                -> {"ok": true}   (the creator only)
//   POST /room/<code>/leave    {"member"}                              -> {"ok": true}
//
// Kept: the code, the video's id and the position, and for each member a random id and when it was
// last seen. The creating device is kept only as a SHA-256 hash, to limit how many rooms it holds.
// Reactions live a few seconds and are deleted; there is no chat. A room nobody has touched for two
// hours is deleted with everything in it, and so is a room its last member leaves.

export const CODE_ALPHABET = "23456789abcdefghjkmnpqrstuvwxyz";
export const CODE_LENGTH = 6;
export const MOST_MEMBERS = 4;
export const ROOMS_PER_DEVICE = 2;
export const ROOM_LIVES_MS = 2 * 60 * 60 * 1000;
export const REACTION_SHOWN_MS = 2000;
export const REACTION_KEPT_MS = 10000;
export const EMOJI = ["❤️", "😂", "😮", "🔥", "👍", "😢"];
export const CREATES_PER_HOUR = 10;
export const JOINS_PER_HOUR = 30;
export const ACTIONS_PER_MINUTE = 60;
export const POLLS_PER_MINUTE = 160;
const SEEN_EVERY_MS = 20000;
const HOUR_MS = 60 * 60 * 1000;

export const validDevice = (d) => typeof d === "string" && /^[a-f0-9]{16,64}$/.test(d);
export const validMember = (m) => typeof m === "string" && /^[a-f0-9]{32}$/.test(m);
export const validCode = (c) =>
  typeof c === "string" && c.length === CODE_LENGTH && [...c].every((ch) => CODE_ALPHABET.includes(ch));
export const validAid = (a) => typeof a === "string" && /^\d{10,25}$/.test(a);
export const validPosition = (p) => typeof p === "number" && Number.isFinite(p) && p >= 0 && p <= 36000000;

export function randomCode(random = crypto.getRandomValues.bind(crypto)) {
  const raw = new Uint8Array(CODE_LENGTH);
  random(raw);
  return [...raw].map((b) => CODE_ALPHABET[b % CODE_ALPHABET.length]).join("");
}

export function randomMember(random = crypto.getRandomValues.bind(crypto)) {
  const raw = new Uint8Array(16);
  random(raw);
  return [...raw].map((b) => b.toString(16).padStart(2, "0")).join("");
}

async function sha256(text) {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

function json(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" },
  });
}

/**
 * Polls are counted in memory, per Worker instance: writing a row for each poll would cost more
 * D1 writes a day than the free plan has. It is a soft limit; everything that writes is counted in D1.
 */
const pollCounts = new Map();
export function pollAllowed(member, now, counts = pollCounts) {
  const minute = Math.floor(now / 60000);
  const key = member + ":" + minute;
  const n = (counts.get(key) || 0) + 1;
  counts.set(key, n);
  if (counts.size > 5000) for (const k of counts.keys()) if (!k.endsWith(":" + minute)) counts.delete(k);
  return n <= POLLS_PER_MINUTE;
}

/** Counts one request in D1; false when over the limit for the window. */
async function allowed(db, who, kind, limit, windowMs, now) {
  await db.prepare("DELETE FROM room_hits WHERE at < ?").bind(now - HOUR_MS).run();
  const row = await db
    .prepare("SELECT COUNT(*) AS n FROM room_hits WHERE who = ? AND kind = ? AND at >= ?")
    .bind(who, kind, now - windowMs)
    .first();
  if (row && row.n >= limit) return false;
  await db.prepare("INSERT INTO room_hits (who, kind, at) VALUES (?, ?, ?)").bind(who, kind, now).run();
  return true;
}

/** Rooms nobody has touched for two hours go, with their members and reactions. */
export async function sweep(db, now) {
  const old = now - ROOM_LIVES_MS;
  await db.prepare("DELETE FROM room_members WHERE code IN (SELECT code FROM rooms WHERE active < ?)").bind(old).run();
  await db.prepare("DELETE FROM room_reactions WHERE code IN (SELECT code FROM rooms WHERE active < ?)").bind(old).run();
  await db.prepare("DELETE FROM rooms WHERE active < ?").bind(old).run();
}

async function dropRoom(db, code) {
  await db.prepare("DELETE FROM room_members WHERE code = ?").bind(code).run();
  await db.prepare("DELETE FROM room_reactions WHERE code = ?").bind(code).run();
  await db.prepare("DELETE FROM rooms WHERE code = ?").bind(code).run();
}

async function bodyOf(request) {
  try {
    return await request.json();
  } catch {
    return null;
  }
}

async function memberOf(db, code, member) {
  if (!validMember(member)) return null;
  return db.prepare("SELECT member, seen FROM room_members WHERE code = ? AND member = ?").bind(code, member).first();
}

/** The answer for /room requests, or null when the request is not one. */
export async function handleRoom(request, env, path, now = Date.now(), make = {}) {
  const db = env.DB;
  const newCode = make.code || randomCode;
  const newMember = make.member || randomMember;

  if (request.method === "POST" && path === "/room") {
    const b = await bodyOf(request);
    if (!b || !validDevice(b.device)) return json({ error: "bad device" }, 400);
    const owner = await sha256(b.device);
    if (!(await allowed(db, owner, "create", CREATES_PER_HOUR, HOUR_MS, now))) return json({ error: "too often" }, 429);
    await sweep(db, now);
    const held = await db.prepare("SELECT COUNT(*) AS n FROM rooms WHERE owner = ?").bind(owner).first();
    if (held && held.n >= ROOMS_PER_DEVICE) return json({ error: "too many rooms" }, 429);
    for (let attempt = 0; attempt < 5; attempt++) {
      const code = newCode();
      const taken = await db.prepare("SELECT 1 FROM rooms WHERE code = ?").bind(code).first();
      if (taken) continue;
      const member = newMember();
      await db.prepare(
        "INSERT INTO rooms (code, owner, owner_member, aid, position, at, version, leader_only, active) VALUES (?, ?, ?, '', 0, ?, 0, 0, ?)"
      ).bind(code, owner, member, now, now).run();
      await db.prepare("INSERT INTO room_members (code, member, seen) VALUES (?, ?, ?)").bind(code, member, now).run();
      return json({ code, member, owner: true });
    }
    return json({ error: "try again" }, 503);
  }

  if (request.method === "POST" && path === "/room/join") {
    const b = await bodyOf(request);
    if (!b || !validDevice(b.device)) return json({ error: "bad device" }, 400);
    const code = String(b.code || "").trim().toLowerCase();
    if (!validCode(code)) return json({ error: "bad code" }, 400);
    const who = await sha256(b.device);
    if (!(await allowed(db, who, "join", JOINS_PER_HOUR, HOUR_MS, now))) return json({ error: "too often" }, 429);
    await sweep(db, now);
    const room = await db.prepare("SELECT code FROM rooms WHERE code = ?").bind(code).first();
    if (!room) return json({ error: "no such room" }, 404);
    // members not seen for a while no longer hold a seat
    await db.prepare("DELETE FROM room_members WHERE code = ? AND seen < ?").bind(code, now - 3 * SEEN_EVERY_MS).run();
    const count = await db.prepare("SELECT COUNT(*) AS n FROM room_members WHERE code = ?").bind(code).first();
    if (count && count.n >= MOST_MEMBERS) return json({ error: "the room is full" }, 409);
    const member = newMember();
    await db.prepare("INSERT INTO room_members (code, member, seen) VALUES (?, ?, ?)").bind(code, member, now).run();
    await db.prepare("UPDATE rooms SET active = ? WHERE code = ?").bind(now, code).run();
    return json({ code, member, owner: false });
  }

  const m = path.match(/^\/room\/([^/]+)(?:\/(state|react|mode|leave))?$/);
  if (!m || m[1] === "join") return null;
  const code = m[1].toLowerCase();
  const action = m[2] || "";
  if (!validCode(code)) return json({ error: "bad code" }, 400);

  if (request.method === "GET" && action === "") {
    const member = new URL(request.url).searchParams.get("member") || "";
    if (!validMember(member)) return json({ error: "bad member" }, 400);
    if (!pollAllowed(member, now)) return json({ error: "too often" }, 429);
    const room = await db.prepare(
      "SELECT aid, position, at, version, leader_only, owner_member, active FROM rooms WHERE code = ?"
    ).bind(code).first();
    if (!room || room.active < now - ROOM_LIVES_MS) return json({ error: "no such room" }, 404);
    const me = await memberOf(db, code, member);
    if (!me) return json({ error: "not in this room" }, 403);
    if (now - me.seen > SEEN_EVERY_MS) {
      await db.prepare("UPDATE room_members SET seen = ? WHERE code = ? AND member = ?").bind(now, code, member).run();
    }
    const count = await db.prepare("SELECT COUNT(*) AS n FROM room_members WHERE code = ? AND seen >= ?")
      .bind(code, now - 3 * SEEN_EVERY_MS).first();
    const shown = await db.prepare("SELECT id, emoji, at FROM room_reactions WHERE code = ? AND at >= ?")
      .bind(code, now - REACTION_SHOWN_MS).all();
    return json({
      aid: room.aid, position: room.position, at: room.at, version: room.version,
      leaderOnly: !!room.leader_only, members: count ? count.n : 1, owner: room.owner_member === member,
      now, reactions: (shown && shown.results) || [],
    });
  }

  if (request.method !== "POST") return json({ error: "not found" }, 404);
  const b = await bodyOf(request);
  if (!b) return json({ error: "bad json" }, 400);
  const me = await memberOf(db, code, b.member);
  if (!me) return json({ error: "not in this room" }, 403);
  if (!(await allowed(db, b.member, "act", ACTIONS_PER_MINUTE, 60000, now))) return json({ error: "too often" }, 429);
  const room = await db.prepare("SELECT version, leader_only, owner_member FROM rooms WHERE code = ?").bind(code).first();
  if (!room) return json({ error: "no such room" }, 404);
  const isOwner = room.owner_member === b.member;

  if (action === "state") {
    if (room.leader_only && !isOwner) return json({ error: "only the creator turns the page" }, 403);
    if (!validAid(b.aid) || !validPosition(b.position)) return json({ error: "bad state" }, 400);
    const version = room.version + 1;
    await db.prepare("UPDATE rooms SET aid = ?, position = ?, at = ?, version = ?, active = ? WHERE code = ?")
      .bind(b.aid, Math.round(b.position), now, version, now, code).run();
    return json({ version });
  }
  if (action === "react") {
    if (!EMOJI.includes(b.emoji)) return json({ error: "bad emoji" }, 400);
    await db.prepare("DELETE FROM room_reactions WHERE at < ?").bind(now - REACTION_KEPT_MS).run();
    await db.prepare("INSERT INTO room_reactions (code, emoji, at) VALUES (?, ?, ?)").bind(code, b.emoji, now).run();
    await db.prepare("UPDATE rooms SET active = ? WHERE code = ?").bind(now, code).run();
    return json({ ok: true });
  }
  if (action === "mode") {
    if (!isOwner) return json({ error: "only the creator" }, 403);
    await db.prepare("UPDATE rooms SET leader_only = ?, active = ? WHERE code = ?").bind(b.leaderOnly ? 1 : 0, now, code).run();
    return json({ ok: true });
  }
  if (action === "leave") {
    await db.prepare("DELETE FROM room_members WHERE code = ? AND member = ?").bind(code, b.member).run();
    const left = await db.prepare("SELECT COUNT(*) AS n FROM room_members WHERE code = ?").bind(code).first();
    if (!left || left.n === 0) await dropRoom(db, code);
    return json({ ok: true });
  }
  return json({ error: "not found" }, 404);
}
