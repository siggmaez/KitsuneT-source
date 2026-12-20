import test from "node:test";
import assert from "node:assert/strict";
import { DatabaseSync } from "node:sqlite";
import { handleStore, storeIcon } from "./community.js";
import { sha } from "./tg.js";

function d1() {
  const sql = new DatabaseSync(":memory:");
  return {
    prepare(text) {
      let args = [];
      const s = {
        bind(...a) { args = a; return s; },
        async run() { return { meta: { changes: Number(sql.prepare(text).run(...args).changes) } }; },
        async first() { return sql.prepare(text).get(...args) || null; },
        async all() { return { results: sql.prepare(text).all(...args) }; },
      };
      return s;
    },
  };
}

const env = { AUTH_DB: d1(), DB: d1(), ADMIN_TG_IDS: "1" };
const call = (path, body) => handleStore(
  new Request("https://x.test" + path, { method: "POST", body: JSON.stringify(body) }), env, path, 1e12);

async function people() {
  await env.AUTH_DB.prepare("CREATE TABLE tg_session (token TEXT PRIMARY KEY, tg INTEGER, name TEXT, username TEXT, made INTEGER)").run();
  await env.DB.prepare("CREATE TABLE plugin_versions (id TEXT, version TEXT, name TEXT, author TEXT, about TEXT, size INTEGER, sha256 TEXT, verified INTEGER, at INTEGER)").run();
  await env.DB.prepare("CREATE TABLE plugins (id TEXT)").run();
  for (const [token, tg] of [["boss", 1], ["guest", 2]]) {
    await env.AUTH_DB.prepare("INSERT INTO tg_session VALUES (?, ?, ?, ?, 0)").bind(await sha(token), tg, token, token).run();
  }
}

test("reviews, submissions and the admin's word", async () => {
  await people();
  assert.equal((await call("/store/review", { app: "kitsunet", stars: 5 }))[0], 401);
  await call("/store/review", { token: "guest", app: "kitsunet", stars: 2, text: "hm" });
  await call("/store/review", { token: "guest", app: "kitsunet", stars: 4, text: "ok" });
  const [, got] = await call("/store/reviews", { app: "kitsunet", token: "guest" });
  assert.equal(got.count, 1);
  assert.equal(got.rating, 4);
  assert.equal(got.reviews[0].mine, true);
  assert.equal((await call("/store/app", { token: "guest", name: "App", link: "javascript:alert(1)" }))[0], 400);
  assert.equal((await call("/store/app", { token: "guest", name: "App", link: "https://a.test/x.apk" }))[0], 200);
  assert.equal((await call("/store/admin/queue", { token: "guest" }))[0], 403);
  const [, queue] = await call("/store/admin/queue", { token: "boss" });
  assert.equal(queue.apps.length, 1);
  assert.equal((await call("/store/admin/decide", { token: "guest", kind: "app", id: queue.apps[0].id, ok: true }))[0], 403);
  assert.equal((await call("/store/admin/decide", { token: "boss", kind: "app", id: queue.apps[0].id, ok: true }))[0], 200);
  assert.equal((await call("/store/review/delete", { token: "boss", id: got.reviews[0].id }))[0], 200);
});

test("apps from a repository: an admin's go straight into the catalogue, anyone else's wait", async () => {
  const icon = "iVBORw0KGgoAAAANSUhEUgAAAAA=";
  const app = { name: "Tool", about: "does things", repo: "https://github.com/someone/tool", tag: "vX.X.X", icon };
  assert.equal((await call("/store/repo-app", { ...app, token: "nobody" }))[0], 401);
  assert.equal((await call("/store/repo-app", { ...app, token: "guest", repo: "http://github.com/a/b" }))[0], 400);
  assert.equal((await call("/store/repo-app", { ...app, token: "guest", tag: "v1.0" }))[0], 400);
  assert.equal((await call("/store/repo-app", { ...app, token: "guest", pkg: "nodots" }))[0], 400);
  assert.equal((await call("/store/repo-app", { ...app, token: "guest", icon: "bm90IGEgcGljdHVyZQ==" }))[0], 400);

  const [code, sent] = await call("/store/repo-app", { ...app, token: "guest" });
  assert.equal(code, 200);
  assert.equal(sent.published, false);
  assert.equal((await call("/store/repo-app", { ...app, token: "boss", repo: "https://github.com/someone/tool.git" }))[0], 409);
  const catalog = () => handleStore(new Request("https://x.test/store/catalog"), env, "/store/catalog", 1e12);
  assert.equal((await catalog())[1].apps.length, 0);

  const [, queue] = await call("/store/admin/queue", { token: "boss" });
  assert.equal(queue.repos.length, 1);
  assert.equal(queue.repos[0].repo, "https://github.com/someone/tool");
  assert.equal((await call("/store/admin/decide", { token: "guest", kind: "repoapp", id: queue.repos[0].id, ok: true }))[0], 403);
  await call("/store/admin/decide", { token: "boss", kind: "repoapp", id: queue.repos[0].id, ok: true });
  assert.equal((await catalog())[1].apps[0].name, "Tool");

  const [, mine] = await call("/store/repo-app", { ...app, token: "boss", repo: "https://git.example.org/me/mine", name: "Mine", pkg: "org.example.mine" });
  assert.equal(mine.published, true);
  const apps = (await catalog())[1].apps;
  assert.deepEqual(apps.map((a) => a.name), ["Tool", "Mine"]);
  assert.equal(apps[1].pkg, "org.example.mine");
  assert.equal(apps[1].tag, "vX.X.X");
  assert.equal(JSON.stringify(apps).includes("iVBOR"), false); // the picture is its own request

  const picture = await storeIcon(env, "/store/icon/" + apps[0].id);
  assert.equal(picture.headers.get("content-type"), "image/png");
  assert.equal(await storeIcon(env, "/store/icon/999"), null);
  await call("/store/admin/decide", { token: "boss", kind: "repoapp", id: apps[0].id, ok: false });
  assert.equal((await catalog())[1].apps.length, 1);
});

test("apps for the PC store, the phone's, or both", async () => {
  const icon = "iVBORw0KGgoAAAANSUhEUgAAAAA=";
  const base = { token: "boss", about: "", tag: "vX.X.X", icon };
  await call("/store/repo-app", { ...base, name: "OnlyPc", repo: "https://github.com/a/onlypc", platform: "pc" });
  await call("/store/repo-app", { ...base, name: "Both", repo: "https://github.com/a/both", platform: "both" });
  await call("/store/repo-app", { ...base, name: "Odd", repo: "https://github.com/a/odd", platform: "linux" }); // unknown: the phone's
  const names = async (q) => (await handleStore(new Request("https://x.test/store/catalog" + q), env, "/store/catalog", 1e12))[1].apps.map((a) => a.name);
  assert.ok((await names("")).includes("Both") && (await names("")).includes("Odd"));
  assert.equal((await names("")).includes("OnlyPc"), false); // an old store never sees a PC app
  assert.deepEqual((await names("?platform=pc")).sort(), ["Both", "OnlyPc"]);
  const [, queue] = await call("/store/admin/queue", { token: "boss" });
  assert.equal(queue.repos.find((r) => r.name === "OnlyPc").platform, "pc");
});

test("releases through the server: only for apps that are in the store", async () => {
  const ask = (q) => handleStore(new Request("https://x.test/store/releases" + q), env, "/store/releases", 1e12);
  assert.equal((await ask("?id=99999"))[0], 404);
  assert.equal((await ask(""))[0], 404);
});
