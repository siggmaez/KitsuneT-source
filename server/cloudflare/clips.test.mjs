// node --test server/cloudflare/clips.test.mjs
import test from "node:test";
import assert from "node:assert/strict";
import {
  handleClip, clipProblem, cleanCaption, newCode, validCode,
  CAPTION_MAX, CODE_ALPHABET, SHARES_PER_HOUR, OPENS_PER_HOUR, CODE_LENGTH,
} from "./clips.js";

/** Just enough of D1 for the queries clips.js makes. */
function fakeDb() {
  const clips = new Map();
  let hits = [];
  return {
    clips,
    get hits() { return hits; },
    prepare(sql) {
      return {
        bind(...a) {
          return {
            async run() {
              if (sql.startsWith("DELETE FROM clip_hits")) hits = hits.filter((h) => h.at >= a[0]);
              else if (sql.startsWith("INSERT INTO clip_hits")) hits.push({ device: a[0], kind: a[1], at: a[2] });
              else if (sql.startsWith("INSERT INTO clips"))
                clips.set(a[0], { aid: a[1], start_ms: a[2], end_ms: a[3], caption: a[4], at: a[5] });
              else throw new Error("unexpected " + sql);
            },
            async first() {
              if (sql.startsWith("SELECT COUNT(*)"))
                return { n: hits.filter((h) => h.device === a[0] && h.kind === a[1] && h.at >= a[2]).length };
              if (sql.startsWith("SELECT 1 FROM clips")) return clips.has(a[0]) ? { 1: 1 } : null;
              if (sql.startsWith("SELECT aid")) return clips.get(a[0]) || null;
              throw new Error("unexpected " + sql);
            },
          };
        },
      };
    },
  };
}

const DEVICE = "a1b2c3d4e5f60718";
const AID = "7441234567890123456";
const post = (b) => new Request("https://x/clip", { method: "POST", body: JSON.stringify(b) });
const get = (code, device = DEVICE) =>
  new Request("https://x/clip/" + code, { headers: { "x-kitsunet-device": device } });
const good = (extra = {}) => ({ device: DEVICE, aid: AID, start: 12.5, end: 20, caption: "смотри тут", ...extra });

test("a clip is kept and opened with its seconds", async () => {
  const env = { DB: fakeDb() };
  const made = await handleClip(post(good()), env, "/clip", 1000, () => "abc2345");
  assert.equal(made.status, 200);
  assert.deepEqual(await made.json(), { code: "abc2345" });
  const opened = await handleClip(get("ABC2345"), env, "/clip/ABC2345", 2000);
  assert.equal(opened.status, 200);
  assert.deepEqual(await opened.json(), { aid: AID, start: 12.5, end: 20, caption: "смотри тут", at: 1000 });
});

test("validation", () => {
  assert.equal(clipProblem(good()), "");
  assert.equal(clipProblem(good({ device: "x" })), "bad device");
  assert.equal(clipProblem(good({ aid: "12ab" })), "bad video id");
  assert.equal(clipProblem(good({ start: "1" })), "bad seconds");
  assert.equal(clipProblem(good({ start: 5, end: 5 })), "the end must come after the start");
  assert.equal(clipProblem(good({ start: -1 })), "the end must come after the start");
  assert.equal(clipProblem(good({ start: 0, end: 601 })), "the clip is too long");
  assert.equal(clipProblem(good({ start: NaN })), "bad seconds");
  assert.equal(clipProblem(good({ caption: "я".repeat(CAPTION_MAX) })), "");
  assert.equal(clipProblem(good({ caption: "я".repeat(CAPTION_MAX + 1) })), "the caption is too long");
  assert.equal(clipProblem(null), "bad json");
  assert.equal(cleanCaption("  a\u0000b\n "), "a b");
});

test("a bad request is refused and nothing is stored", async () => {
  const env = { DB: fakeDb() };
  const r = await handleClip(post(good({ caption: "x".repeat(61) })), env, "/clip", 1);
  assert.equal(r.status, 400);
  assert.equal(env.DB.clips.size, 0);
  const bad = await handleClip(new Request("https://x/clip", { method: "POST", body: "{" }), env, "/clip", 1);
  assert.equal(bad.status, 400);
});

test("a device may share only so many clips an hour", async () => {
  const env = { DB: fakeDb() };
  let n = 0;
  // distinct valid codes: "c" then the counter written in the code alphabet
  const code = () => { let k = n++, out = ""; for (let i = 1; i < CODE_LENGTH; i++) { out = CODE_ALPHABET[k % CODE_ALPHABET.length] + out; k = Math.floor(k / CODE_ALPHABET.length); } return "c" + out; };
  for (let i = 0; i < SHARES_PER_HOUR; i++) {
    const r = await handleClip(post(good()), env, "/clip", 1000 + i, code);
    assert.equal(r.status, 200, "share " + i);
  }
  const over = await handleClip(post(good()), env, "/clip", 2000, code);
  assert.equal(over.status, 429);
  // another device is not held back
  const other = await handleClip(post(good({ device: "ffffffffffffffff" })), env, "/clip", 2000, () => "zzzzzzz");
  assert.equal(other.status, 200);
  // an hour later the device may share again, and the old counts are gone
  const later = await handleClip(post(good()), env, "/clip", 1000 + 60 * 60 * 1000 + 50, () => "yyyyyyy");
  assert.equal(later.status, 200);
  assert.ok(env.DB.hits.every((h) => h.at >= 1000 + 50));
});

test("opening is limited too, and checks the code and the device", async () => {
  const env = { DB: fakeDb() };
  await handleClip(post(good()), env, "/clip", 1, () => "abc2345");
  assert.equal((await handleClip(get("abc"), env, "/clip/abc", 2)).status, 400);
  assert.equal((await handleClip(get("abc0345"), env, "/clip/abc0345", 2)).status, 400, "0 is not in the alphabet");
  assert.equal((await handleClip(get("abc2345", "nope"), env, "/clip/abc2345", 2)).status, 400);
  assert.equal((await handleClip(get("zzz2345"), env, "/clip/zzz2345", 2)).status, 404);
  for (let i = 0; i < OPENS_PER_HOUR - 1; i++) await handleClip(get("abc2345"), env, "/clip/abc2345", 3);
  assert.equal((await handleClip(get("abc2345"), env, "/clip/abc2345", 4)).status, 429);
});

test("a taken code is not reused", async () => {
  const env = { DB: fakeDb() };
  const codes = ["abc2345", "abc2345", "def6789"];
  await handleClip(post(good()), env, "/clip", 1, () => codes.shift());
  const second = await handleClip(post(good()), env, "/clip", 2, () => codes.shift());
  assert.deepEqual(await second.json(), { code: "def6789" });
});

test("codes are random, long enough and unambiguous", () => {
  const seen = new Set();
  for (let i = 0; i < 500; i++) {
    const c = newCode();
    assert.ok(validCode(c), c);
    seen.add(c);
  }
  assert.ok(seen.size > 495);
  assert.ok(CODE_LENGTH >= 6);
});

test("other paths are not answered here", async () => {
  assert.equal(await handleClip(new Request("https://x/clips"), { DB: fakeDb() }, "/clips", 1), null);
});
