// node --test server/cloudflare/plugins.test.mjs   (real SQL: node:sqlite with the Worker's schema; real zip files)
import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { DatabaseSync } from "node:sqlite";
import { deflateRawSync } from "node:zlib";
import { handlePlugins, readManifest, readZipEntry, SUBMITS_PER_DAY, MOST_BYTES } from "./plugins.js";

function d1() {
  const db = new DatabaseSync(":memory:");
  db.exec(readFileSync(new URL("./schema.sql", import.meta.url), "utf8"));
  return {
    raw: db,
    prepare(sql) {
      const st = db.prepare(sql);
      return {
        bind(...a) {
          const args = a.map((x) => (x instanceof Uint8Array ? Buffer.from(x) : x));
          return {
            run: async () => { const r = st.run(...args); return { meta: { changes: r.changes } }; },
            first: async () => st.get(...args) ?? null,
            all: async () => ({ results: st.all(...args) }),
          };
        },
        all: async () => ({ results: st.all() }),
      };
    },
  };
}

/** A real zip with the given files, each deflated or stored. */
function zip(files, deflate = true) {
  const locals = [], centrals = [];
  let offset = 0;
  for (const [name, text] of Object.entries(files)) {
    const data = Buffer.from(text);
    const packed = deflate ? deflateRawSync(data) : data;
    const n = Buffer.from(name);
    const local = Buffer.alloc(30);
    local.writeUInt32LE(0x04034b50, 0); local.writeUInt16LE(20, 4); local.writeUInt16LE(deflate ? 8 : 0, 8);
    local.writeUInt32LE(packed.length, 18); local.writeUInt32LE(data.length, 22); local.writeUInt16LE(n.length, 26);
    const central = Buffer.alloc(46);
    central.writeUInt32LE(0x02014b50, 0); central.writeUInt16LE(deflate ? 8 : 0, 10);
    central.writeUInt32LE(packed.length, 20); central.writeUInt32LE(data.length, 24); central.writeUInt16LE(n.length, 28);
    central.writeUInt32LE(offset, 42);
    locals.push(local, n, packed);
    centrals.push(central, n);
    offset += 30 + n.length + packed.length;
  }
  const dir = Buffer.concat(centrals);
  const end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0); end.writeUInt16LE(centrals.length / 2, 8); end.writeUInt16LE(centrals.length / 2, 10);
  end.writeUInt32LE(dir.length, 12); end.writeUInt32LE(offset, 16);
  return new Uint8Array(Buffer.concat([...locals, dir, end]));
}

const plugin = (id, version, extra = {}) =>
  zip({ "main.js": "// code", "manifest.json": JSON.stringify({ id, version, name: "Ghost", author: "Me", about: "boo", ...extra }) });

const ADMIN = "k".repeat(40);
const DEVICE = "a1b2c3d4e5f60718", OTHER = "ffffffffffffffff";
const env = () => ({ DB: d1(), ADMIN_KEY: ADMIN });

async function send(e, bytes, headers = { "x-kitsunet-device": DEVICE }, now = 1000) {
  const r = await handlePlugins(new Request("https://x/plugins", { method: "POST", body: bytes, headers }), e, "/plugins", now);
  return { status: r.status, body: await r.json() };
}
async function list(e, verified) {
  const r = await handlePlugins(new Request("https://x/plugins?verified=" + (verified ? 1 : 0)), e, "/plugins", 1);
  return (await r.json()).plugins;
}
async function admin(e, path, body, key = ADMIN) {
  const r = await handlePlugins(new Request("https://x" + path,
    { method: "POST", body: JSON.stringify(body), headers: { "x-admin-key": key } }), e, path, 1);
  return { status: r.status, body: await r.json() };
}

test("zip entries are read, deflated or stored", async () => {
  for (const deflate of [true, false]) {
    const got = await readZipEntry(zip({ "a.txt": "hello", "manifest.json": "{\"x\":1}" }, deflate), "manifest.json");
    assert.equal(new TextDecoder().decode(got), "{\"x\":1}");
  }
  assert.equal(await readZipEntry(new Uint8Array(100), "manifest.json"), null);
});

test("the manifest decides what the store shows", async () => {
  const m = await readManifest(plugin("margyt.ghost", "3.1", { about: "a\u0000b" }));
  assert.deepEqual(m, { id: "margyt.ghost", version: "3.1", name: "Ghost", author: "Me", about: "a b", tiktok: "" });
  assert.match((await readManifest(zip({ "main.js": "x" }))).error, /no manifest/);
  assert.match((await readManifest(zip({ "manifest.json": "{" }))).error, /not json/);
  assert.match((await readManifest(plugin("Bad Id!", "1"))).error, /usable id/);
  assert.match((await readManifest(plugin("good.id", ""))).error, /usable version/);
  assert.match((await readManifest(new Uint8Array(MOST_BYTES + 1))).error, /too big/);
});

test("a new plugin arrives unreviewed; the owner reviews each version", async () => {
  const e = env();
  const sent = await send(e, plugin("margyt.ghost", "1.0"));
  assert.equal(sent.status, 200);
  assert.equal(sent.body.verified, false);
  assert.equal((await list(e, true)).length, 0);
  assert.deepEqual((await list(e, false)).map((p) => [p.id, p.version, p.verified]), [["margyt.ghost", "1.0", false]]);

  assert.equal((await admin(e, "/admin/plugins/verify", { id: "margyt.ghost", version: "1.0" })).status, 200);
  assert.deepEqual((await list(e, true)).map((p) => p.version), ["1.0"]);
  assert.equal((await list(e, false)).length, 0);

  // an update arrives unreviewed again: the reviewed tab keeps 1.0, the unreviewed one shows 1.1
  await send(e, plugin("margyt.ghost", "1.1"), undefined, 2000);
  assert.deepEqual((await list(e, true)).map((p) => p.version), ["1.0"]);
  assert.deepEqual((await list(e, false)).map((p) => p.version), ["1.1"]);
  await admin(e, "/admin/plugins/verify", { id: "margyt.ghost", version: "1.1" });
  assert.deepEqual((await list(e, true)).map((p) => p.version), ["1.1"]);
  assert.equal((await list(e, false)).length, 0);
});

test("the file is served as sent, with the hash the list gives", async () => {
  const e = env();
  const bytes = plugin("margyt.ghost", "1.0");
  await send(e, bytes);
  const [p] = await list(e, false);
  const r = await handlePlugins(new Request("https://x" + p.url), e, p.url, 1);
  const got = new Uint8Array(await r.arrayBuffer());
  assert.deepEqual(got, bytes);
  const hash = Buffer.from(await crypto.subtle.digest("SHA-256", got)).toString("hex");
  assert.equal(hash, p.sha256);
  assert.equal((await handlePlugins(new Request("https://x/plugins/nope/1.mtp"), e, "/plugins/nope/1.mtp", 1)).status, 404);
});

test("only the owner reviews or deletes", async () => {
  const e = env();
  await send(e, plugin("margyt.ghost", "1.0"));
  assert.equal((await admin(e, "/admin/plugins/verify", { id: "margyt.ghost", version: "1.0" }, "wrong".repeat(10))).status, 403);
  assert.equal((await admin(e, "/admin/plugins/verify", { id: "margyt.ghost", version: "9.9" })).status, 404);
  assert.equal((await admin(e, "/admin/plugins/delete", { id: "margyt.ghost" })).status, 200);
  assert.equal((await list(e, false)).length, 0);
  // with no key configured, nobody is the owner
  const none = { DB: d1() };
  assert.equal((await admin(none, "/admin/plugins/verify", { id: "margyt.ghost", version: "1.0" }, "")).status, 403);
});

test("a plugin's updates come from the device that sent it, or the owner", async () => {
  const e = env();
  await send(e, plugin("margyt.ghost", "1.0"));
  const other = await send(e, plugin("margyt.ghost", "2.0"), { "x-kitsunet-device": OTHER });
  assert.equal(other.status, 403);
  assert.equal((await send(e, plugin("margyt.ghost", "2.0"), { "x-admin-key": ADMIN })).status, 200);
  assert.equal((await send(e, plugin("margyt.ghost", "2.0"))).status, 409, "the same version twice");
});

test("a device may send only so many plugins a day, and bad files are refused", async () => {
  const e = env();
  assert.equal((await send(e, zip({ "x": "y" }))).status, 400);
  assert.equal((await send(e, plugin("a.b.c", "1"), {})).status, 400, "no device");
  for (let i = 1; i < SUBMITS_PER_DAY; i++) assert.equal((await send(e, plugin("p" + i + ".x", "1"))).status, 200);
  assert.equal((await send(e, plugin("late.x", "1"))).status, 429);
  assert.equal((await send(e, plugin("late.x", "1"), undefined, 1000 + 24 * 3600 * 1000 + 1)).status, 200, "a day later");
});
