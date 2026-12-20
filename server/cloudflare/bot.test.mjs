import test from "node:test";
import assert from "node:assert/strict";
import { DatabaseSync } from "node:sqlite";
import { deflateRawSync } from "node:zlib";
import { d1 as schemaDb } from "./testdb.mjs";
import { botUpdate, notifyUpdates, newestInFeed, tagRegex } from "./bot.js";

function authDb() {
  const sql = new DatabaseSync(":memory:");
  sql.exec("CREATE TABLE tg_session (token TEXT PRIMARY KEY, tg INTEGER, name TEXT, username TEXT, made INTEGER)");
  sql.exec("CREATE TABLE store_repo_app (id INTEGER PRIMARY KEY AUTOINCREMENT, tg INTEGER, author TEXT, name TEXT, about TEXT, repo TEXT, tag TEXT, pkg TEXT, icon TEXT, verified INTEGER, at INTEGER, platform TEXT DEFAULT 'android')");
  return {
    raw: sql,
    prepare(text) {
      let args = [];
      const s = {
        bind(...a) { args = a; return s; },
        async run() { const r = sql.prepare(text).run(...args); return { meta: { changes: Number(r.changes) } }; },
        async first() { return sql.prepare(text).get(...args) || null; },
        async all() { return { results: sql.prepare(text).all(...args) }; },
      };
      return s;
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

const env = { AUTH_DB: authDb(), DB: schemaDb(), TG_BOT_TOKEN: "T" };
const said = [];
let feed = "";
let files = {};
const send = async (url, o = {}) => {
  if (url.includes("/file/botT/")) return { ok: true, arrayBuffer: async () => files[url.split("/file/botT/")[1]] };
  if (url.endsWith("/releases.atom")) return { ok: true, text: async () => feed };
  const body = JSON.parse(o.body || "{}");
  const method = url.split("/").pop();
  said.push([method, body]);
  return { json: async () => (method === "getFile" ? { ok: true, result: { file_path: "docs/f.mtp" } } : { ok: true }) };
};
const fox = { id: 7, first_name: "Fox", username: "fox" };
const write = (text, extra = {}) => botUpdate(env, { message: { chat: { id: 7, type: "private" }, from: fox, text, ...extra } }, 1e12, send);
const press = (data) => botUpdate(env, { callback_query: { id: "c", data, from: fox, message: { chat: { id: 7 }, message_id: 5 } } }, 1e12, send);
const last = (method) => said.filter((s) => s[0] === method).at(-1)[1];
const buttons = () => last("editMessageText").reply_markup.inline_keyboard.flat().map((b) => b.text);

const plugin = (id, version) => zip({ "manifest.json": JSON.stringify({ id, version, name: "Ghost " + id, author: "Me", about: "boo" }) });
const publish = (id, version, at) => env.DB.prepare(
  "INSERT INTO plugin_versions (id, version, name, author, about, tiktok, size, sha256, file, verified, at) VALUES (?, ?, ?, 'Me', '', '', 1, 'x', x'00', 1, ?)")
  .bind(id, version, "Ghost " + id, at).run();

test("feed tags follow the tag format", () => {
  const atom = '<link href="https://github.com/a/b/releases/tag/v1.9.0"/><link href="https://github.com/a/b/releases/tag/v1.10.0"/><link href="https://github.com/a/b/releases/tag/nightly"/>';
  assert.equal(newestInFeed(atom, "vX.X.X"), "1.10.0");
  assert.equal(newestInFeed(atom, "nightly-X"), "");
  assert.equal(tagRegex("vX.X").exec("v2.1")[1], "2.1");
});

test("help, and settings with their buttons", async () => {
  await write("/start");
  assert.match(last("sendMessage").text, /\/settings/);
  await write("/settings");
  const m = last("sendMessage");
  assert.match(m.text, /Fox \(@fox\)/);
  assert.match(m.text, /включены/);
  await press("n");
  assert.match(last("editMessageText").text, /выключены/);
  await press("n");
  assert.match(last("editMessageText").text, /включены/);
});

test("signing out everywhere ends every session of this person only", async () => {
  for (const [t, tg] of [["a", 7], ["b", 7], ["c", 8]]) await env.AUTH_DB.prepare("INSERT INTO tg_session VALUES (?, ?, 'n', 'u', 1)").bind(t, tg).run();
  await write("/settings");
  assert.match(last("sendMessage").text, /Устройств, где вы вошли в магазин: 2/);
  await press("o");
  assert.match(last("editMessageText").text, /Выйти из магазина/);
  await press("oy");
  assert.equal((await env.AUTH_DB.prepare("SELECT COUNT(*) AS n FROM tg_session WHERE tg = 7").first()).n, 0);
  assert.equal((await env.AUTH_DB.prepare("SELECT COUNT(*) AS n FROM tg_session WHERE tg = 8").first()).n, 1);
});

test("a .mtp sent to the bot is a plugin waiting for review, once", async () => {
  files["docs/f.mtp"] = plugin("ghost.one", "1.0");
  const doc = { file_id: "f", file_name: "ghost.mtp", file_size: 200 };
  await write(undefined, { document: doc });
  assert.match(last("sendMessage").text, /ghost\.one 1\.0.*ждёт проверки/);
  await write(undefined, { document: doc });
  assert.match(last("sendMessage").text, /Такая версия уже есть/);
  await write(undefined, { document: { file_id: "f", file_name: "a.zip", file_size: 5 } });
  assert.match(last("sendMessage").text, /только файлы \.mtp/);
  await write(undefined, { document: { file_id: "f", file_name: "big.mtp", file_size: 2e6 } });
  assert.match(last("sendMessage").text, /больше 1 МБ/);
  await press("m");
  assert.match(last("editMessageText").text, /⏳ ghost\.one 1\.0/);
});

test("subscriptions: plugins and apps, and a word when a newer version appears", async () => {
  await publish("alpha", "1.0", 10);
  await env.AUTH_DB.prepare("INSERT INTO store_repo_app (tg, author, name, about, repo, tag, pkg, icon, verified, at) VALUES (1,'@a','Tool','','https://github.com/a/tool','vX.X.X','','',1,1)").run();
  await write("/subscribe");
  const keys = last("sendMessage").reply_markup.inline_keyboard.flat().map((b) => b.callback_data);
  assert.deepEqual(keys, ["t:p:alpha", "t:a:1"]);
  await press("t:p:alpha");
  await press("t:a:1");
  assert.deepEqual(buttons(), ["✅ 🧩 Ghost alpha", "✅ 📦 Tool"]);

  // nothing is new yet: the app's first look only learns its version
  feed = '<a href="https://github.com/a/tool/releases/tag/v1.0.0"/>';
  said.length = 0;
  assert.equal(await notifyUpdates(env, 1e12, send), 0);
  assert.equal(said.length, 0);

  await publish("alpha", "1.1", 20);
  feed += '<a href="https://github.com/a/tool/releases/tag/v1.1.0"/>';
  assert.equal(await notifyUpdates(env, 1e12, send), 2);
  const texts = said.filter((s) => s[0] === "sendMessage").map((s) => s[1].text);
  assert.ok(texts.some((t) => t.includes("Ghost alpha") && t.includes("1.1")));
  assert.ok(texts.some((t) => t.includes("Tool") && t.includes("1.1.0")));
  assert.equal(await notifyUpdates(env, 1e12, send), 0); // told once

  // notifications off: the version is remembered, nobody is written to
  await press("n");
  await publish("alpha", "1.2", 30);
  said.length = 0;
  assert.equal(await notifyUpdates(env, 1e12, send), 0);
  await press("n");
  assert.equal(await notifyUpdates(env, 1e12, send), 0);

  await press("t:p:alpha");
  await press("t:a:1");
  assert.deepEqual(buttons(), ["➕ 🧩 Ghost alpha", "➕ 📦 Tool"]);
});
