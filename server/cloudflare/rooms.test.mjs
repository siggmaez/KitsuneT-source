// node --test server/cloudflare/rooms.test.mjs   (real SQL: node:sqlite with the Worker's schema)
import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { DatabaseSync } from "node:sqlite";
import {
  handleRoom, pollAllowed, validCode, randomCode, EMOJI,
  MOST_MEMBERS, ROOMS_PER_DEVICE, ROOM_LIVES_MS, CODE_LENGTH, ACTIONS_PER_MINUTE, POLLS_PER_MINUTE,
} from "./rooms.js";

/** D1's shape over a real in-memory SQLite with the Worker's schema. */
function d1() {
  const db = new DatabaseSync(":memory:");
  db.exec(readFileSync(new URL("./schema.sql", import.meta.url), "utf8"));
  return {
    raw: db,
    prepare(sql) {
      const st = db.prepare(sql);
      return {
        bind(...a) {
          return {
            run: async () => st.run(...a),
            first: async () => st.get(...a) ?? null,
            all: async () => ({ results: st.all(...a) }),
          };
        },
      };
    },
  };
}

const A = "aaaaaaaaaaaaaaaa", B = "bbbbbbbbbbbbbbbb";
const AID = "7441234567890123456", AID2 = "7441234567890123457";
const req = (method, path, body) =>
  new Request("https://x" + path, method === "GET" ? {} : { method, body: JSON.stringify(body) });

async function call(env, method, path, body, now) {
  const r = await handleRoom(req(method, path, body), env, path.split("?")[0], now);
  return { status: r.status, body: await r.json() };
}

let codes = 0;
const seq = () => {
  let k = codes++, out = "";
  for (let i = 0; i < CODE_LENGTH; i++) { out = "23456789abcdefghjkmnpqrstuvwxyz"[k % 31] + out; k = Math.floor(k / 31); }
  return out;
};

async function room(env, now = 1000) {
  const r = await handleRoom(req("POST", "/room", { device: A }), env, "/room", now, { code: seq });
  return r.json();
}

test("create, join, follow the video and the position", async () => {
  const env = { DB: d1() };
  const made = await room(env);
  assert.ok(validCode(made.code) && made.owner);
  const joined = await call(env, "POST", "/room/join", { device: B, code: made.code.toUpperCase() }, 1100);
  assert.equal(joined.status, 200);
  assert.equal(joined.body.owner, false);
  const turned = await call(env, "POST", `/room/${made.code}/state`, { member: joined.body.member, aid: AID, position: 4200 }, 1200);
  assert.equal(turned.body.version, 1);
  const seen = await call(env, "GET", `/room/${made.code}?member=${made.member}`, null, 1300);
  assert.equal(seen.body.aid, AID);
  assert.equal(seen.body.position, 4200);
  assert.equal(seen.body.at, 1200);
  assert.equal(seen.body.members, 2);
  assert.equal(seen.body.owner, true);
});

test("at most four people", async () => {
  const env = { DB: d1() };
  const made = await room(env);
  for (let i = 1; i < MOST_MEMBERS; i++) {
    const j = await call(env, "POST", "/room/join", { device: ("c" + i).repeat(8), code: made.code }, 1000 + i);
    assert.equal(j.status, 200, "member " + i);
  }
  const full = await call(env, "POST", "/room/join", { device: "dddddddddddddddd", code: made.code }, 2000);
  assert.equal(full.status, 409);
});

test("'only the creator turns the page'", async () => {
  const env = { DB: d1() };
  const made = await room(env);
  const j = await call(env, "POST", "/room/join", { device: B, code: made.code }, 1100);
  assert.equal((await call(env, "POST", `/room/${made.code}/mode`, { member: j.body.member, leaderOnly: true }, 1200)).status, 403);
  assert.equal((await call(env, "POST", `/room/${made.code}/mode`, { member: made.member, leaderOnly: true }, 1200)).status, 200);
  assert.equal((await call(env, "POST", `/room/${made.code}/state`, { member: j.body.member, aid: AID, position: 0 }, 1300)).status, 403);
  assert.equal((await call(env, "POST", `/room/${made.code}/state`, { member: made.member, aid: AID2, position: 0 }, 1300)).status, 200);
});

test("reactions: the six emoji, shown two seconds, deleted later", async () => {
  const env = { DB: d1() };
  const made = await room(env);
  assert.equal((await call(env, "POST", `/room/${made.code}/react`, { member: made.member, emoji: "💩" }, 1100)).status, 400);
  assert.equal((await call(env, "POST", `/room/${made.code}/react`, { member: made.member, emoji: EMOJI[0] }, 1100)).status, 200);
  const now = await call(env, "GET", `/room/${made.code}?member=${made.member}`, null, 2000);
  assert.deepEqual(now.body.reactions.map((r) => r.emoji), [EMOJI[0]]);
  const later = await call(env, "GET", `/room/${made.code}?member=${made.member}`, null, 3200);
  assert.equal(later.body.reactions.length, 0);
  await call(env, "POST", `/room/${made.code}/react`, { member: made.member, emoji: EMOJI[1] }, 20000);
  const kept = env.DB.raw.prepare("SELECT COUNT(*) AS n FROM room_reactions").get().n;
  assert.equal(kept, 1, "the old reaction is deleted");
});

test("validation: codes, members, state", async () => {
  const env = { DB: d1() };
  const made = await room(env);
  assert.equal((await call(env, "POST", "/room/join", { device: B, code: "abc" }, 1)).status, 400);
  assert.equal((await call(env, "POST", "/room/join", { device: B, code: "zzzzzz" }, 1)).status, 404);
  assert.equal((await call(env, "POST", "/room/join", { device: "x", code: made.code }, 1)).status, 400);
  assert.equal((await call(env, "GET", `/room/${made.code}?member=nope`, null, 1)).status, 400);
  assert.equal((await call(env, "GET", `/room/${made.code}?member=${"f".repeat(32)}`, null, 1)).status, 403);
  for (const bad of [{ aid: "x", position: 1 }, { aid: AID, position: -1 }, { aid: AID, position: "1" }]) {
    assert.equal((await call(env, "POST", `/room/${made.code}/state`, { member: made.member, ...bad }, 1)).status, 400);
  }
  for (let i = 0; i < 20; i++) assert.ok(validCode(randomCode()));
  assert.ok(CODE_LENGTH >= 6);
});

test("a device holds at most two rooms", async () => {
  const env = { DB: d1() };
  for (let i = 0; i < ROOMS_PER_DEVICE; i++) assert.ok((await room(env, 1000 + i)).code);
  const r = await handleRoom(req("POST", "/room", { device: A }), env, "/room", 2000, { code: seq });
  assert.equal(r.status, 429);
  // another device is not held back
  const other = await handleRoom(req("POST", "/room", { device: B }), env, "/room", 2000, { code: seq });
  assert.equal(other.status, 200);
});

test("actions are limited per minute", async () => {
  const env = { DB: d1() };
  const made = await room(env);
  for (let i = 0; i < ACTIONS_PER_MINUTE; i++) {
    await call(env, "POST", `/room/${made.code}/react`, { member: made.member, emoji: EMOJI[2] }, 5000 + i);
  }
  assert.equal((await call(env, "POST", `/room/${made.code}/react`, { member: made.member, emoji: EMOJI[2] }, 6000)).status, 429);
  assert.equal((await call(env, "POST", `/room/${made.code}/react`, { member: made.member, emoji: EMOJI[2] }, 70000)).status, 200);
});

test("polls are limited per member and minute", () => {
  const counts = new Map();
  for (let i = 0; i < POLLS_PER_MINUTE; i++) assert.ok(pollAllowed("m", 0, counts));
  assert.equal(pollAllowed("m", 0, counts), false);
  assert.ok(pollAllowed("m", 60000, counts), "a new minute");
  assert.ok(pollAllowed("other", 0, counts));
});

test("a room nobody touches for two hours is deleted", async () => {
  const env = { DB: d1() };
  const made = await room(env, 1000);
  await call(env, "POST", "/room/join", { device: B, code: made.code }, 1000 + ROOM_LIVES_MS - 1000);
  // a create anywhere sweeps
  await handleRoom(req("POST", "/room", { device: B }), env, "/room", 1000 + 2 * ROOM_LIVES_MS, { code: seq });
  const left = env.DB.raw.prepare("SELECT COUNT(*) AS n FROM rooms WHERE code = ?").get(made.code).n;
  const members = env.DB.raw.prepare("SELECT COUNT(*) AS n FROM room_members WHERE code = ?").get(made.code).n;
  assert.equal(left, 0);
  assert.equal(members, 0);
});

test("the room goes when its last member leaves", async () => {
  const env = { DB: d1() };
  const made = await room(env);
  const j = await call(env, "POST", "/room/join", { device: B, code: made.code }, 1100);
  await call(env, "POST", `/room/${made.code}/leave`, { member: made.member }, 1200);
  assert.equal(env.DB.raw.prepare("SELECT COUNT(*) AS n FROM rooms").get().n, 1, "one still there");
  await call(env, "POST", `/room/${made.code}/leave`, { member: j.body.member }, 1300);
  assert.equal(env.DB.raw.prepare("SELECT COUNT(*) AS n FROM rooms").get().n, 0);
  assert.equal((await call(env, "GET", `/room/${made.code}?member=${j.body.member}`, null, 1400)).status, 404);
});

test("only what is needed is stored", async () => {
  const env = { DB: d1() };
  const made = await room(env);
  const row = env.DB.raw.prepare("SELECT * FROM rooms").get();
  assert.notEqual(row.owner, A, "the device is kept only as a hash");
  assert.equal(row.owner.length, 64);
  assert.deepEqual(Object.keys(row).sort(),
    ["active", "aid", "at", "code", "leader_only", "owner", "owner_member", "position", "version"]);
  assert.ok(made.member);
});

test("other paths are not answered here", async () => {
  assert.equal(await handleRoom(req("GET", "/rooms"), { DB: d1() }, "/rooms", 1), null);
});
