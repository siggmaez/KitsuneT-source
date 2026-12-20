// What a signed-in person does in KitsuStore (the sign-in is tg.js).
//
//   POST /store/me             {"token"}                        -> {"name", "username", "admin"}
//   POST /store/reviews        {"app", "token"?}                -> {"rating", "count", "reviews": [...]}
//   POST /store/review         {"token", "app", "stars", "text"}
//   POST /store/review/delete  {"token", "id"}                  one's own, or any for an admin
//   GET  /store/apps?verified=1|0                               -> {"apps": [...]}
//   POST /store/app            {"token", "name", "about", "link"}  waits for an admin
//   GET  /store/catalog                                         -> {"apps": [...]}  apps built from a repository's releases
//   GET  /store/icon/<id>                                       -> the app's picture
//   POST /store/repo-app       {"token", "name", "about", "repo", "tag", "pkg"?, "icon", "platform"?: "android"|"pc"|"both"}
//   GET  /store/releases?id=<app>    -> {"releases": [...]}  the repository's releases, cached, for when a phone is refused
//   GET  /store/catalog?platform=pc  the PC store's apps (no platform: the phone's)
//                              an admin's goes straight into the main section, anyone else's waits
//   POST /store/plugin         body: the .mtp, header x-kitsu-token   waits for an admin
//   POST /store/admin/queue    {"token"}                        -> {"plugins": [...], "apps": [...]}
//   POST /store/admin/decide   {"token", "kind": "plugin"|"app"|"repoapp", "id", "version"?, "ok"}
//
// An admin is a Telegram account whose numeric id is in ADMIN_TG_IDS: a username can change hands.
// Reviews and apps are in AUTH_DB; plugins stay where plugins.js keeps them.

import { sha } from "./tg.js";

const DAY_S = 24 * 60 * 60;
const APPS_PER_DAY = 3;

const TABLES = [
  "CREATE TABLE IF NOT EXISTS store_review (id INTEGER PRIMARY KEY AUTOINCREMENT, app TEXT NOT NULL, tg INTEGER NOT NULL, name TEXT NOT NULL, stars INTEGER NOT NULL, text TEXT NOT NULL, at INTEGER NOT NULL, UNIQUE (app, tg))",
  "CREATE TABLE IF NOT EXISTS store_app (id INTEGER PRIMARY KEY AUTOINCREMENT, tg INTEGER NOT NULL, author TEXT NOT NULL, name TEXT NOT NULL, about TEXT NOT NULL, link TEXT NOT NULL, verified INTEGER NOT NULL, at INTEGER NOT NULL)",
  // an app that is a repository: its releases are read from there by the store, so a new version needs nothing here
  "CREATE TABLE IF NOT EXISTS store_repo_app (id INTEGER PRIMARY KEY AUTOINCREMENT, tg INTEGER NOT NULL, author TEXT NOT NULL, name TEXT NOT NULL, about TEXT NOT NULL, repo TEXT NOT NULL, tag TEXT NOT NULL, pkg TEXT NOT NULL, icon TEXT NOT NULL, verified INTEGER NOT NULL, at INTEGER NOT NULL)",
];

const MOST_ICON = 150000; // base64 characters; the store sends a 192 px picture, a few tens of kilobytes

/** https://host/owner/name, or null: GitHub, or any Gitea-like host with the same layout */
export function repoOf(text) {
  const m = /^https:\/\/([a-z0-9][a-z0-9.-]*\.[a-z]{2,})\/([\w.-]+)\/([\w.-]+?)(?:\.git)?\/?$/i.exec(String(text || "").trim());
  return m ? `https://${m[1].toLowerCase()}/${m[2]}/${m[3]}` : null;
}

/** "vX.X.X": the letters around the X's are the tag's own, the X's stand for the version */
export const tagOk = (t) => /^[A-Za-z0-9._\-/X]{1,40}$/.test(t) && t.includes("X");

function pictureOf(base64) {
  const text = String(base64 || "");
  if (!text || text.length > MOST_ICON || !/^[A-Za-z0-9+/=]+$/.test(text)) return null;
  let head;
  try { head = atob(text); } catch { return null; }
  const png = head.startsWith("\x89PNG"), jpeg = head.startsWith("\xff\xd8");
  return png || jpeg ? text : null;
}

/** GET /store/icon/<id>: a Response, or null when there is no such picture */
export async function storeIcon(env, path) {
  const id = Number((/^\/store\/icon\/(\d+)$/.exec(path) || [])[1]);
  if (!id) return null;
  const row = await env.AUTH_DB.prepare("SELECT icon FROM store_repo_app WHERE id = ?").bind(id).first().catch(() => null);
  if (!row || !row.icon) return null;
  const raw = Uint8Array.from(atob(row.icon), (c) => c.charCodeAt(0));
  const png = raw[0] === 0x89;
  return new Response(raw, { headers: { "content-type": png ? "image/png" : "image/jpeg", "cache-control": "public, max-age=300" } });
}

const clean = (v, most) => String(v || "").replace(/[\u0000-\u0009\u000b-\u001f\u007f]/g, " ").trim().slice(0, most);

async function signed(db, token) {
  if (!token) return null;
  return db.prepare("SELECT tg, name, username FROM tg_session WHERE token = ?").bind(await sha(String(token))).first();
}

export const isStoreAdmin = (env, who) =>
  !!who && String(env.ADMIN_TG_IDS || "").split(",").map((s) => s.trim()).includes(String(who.tg));

/** [status, body]; "plugins" is plugins.js's handler, given by the Worker */
export async function handleStore(request, env, path, nowMs, plugins) {
  const db = env.AUTH_DB;
  const now = Math.floor(nowMs / 1000);
  for (const table of TABLES) await db.prepare(table).run();
  // tables made before the PC store have no platform: they were all for the phone
  await db.prepare("ALTER TABLE store_repo_app ADD COLUMN platform TEXT NOT NULL DEFAULT 'android'").run().catch(() => {});

  if (request.method === "GET" && path === "/store/apps") {
    const verified = new URL(request.url).searchParams.get("verified") === "0" ? 0 : 1;
    const { results } = await db.prepare(
      "SELECT id, author, name, about, link FROM store_app WHERE verified = ? ORDER BY at DESC LIMIT 100").bind(verified).all();
    return [200, { apps: results || [] }];
  }
  if (request.method === "GET" && path === "/store/catalog") {
    // ?platform=pc asks for the PC store's apps; anything else is the phone's (old stores ask with no platform)
    const want = new URL(request.url).searchParams.get("platform") === "pc" ? "pc" : "android";
    const { results } = await db.prepare(
      "SELECT id, author, name, about, repo, tag, pkg, platform FROM store_repo_app WHERE verified = 1 AND (platform = ? OR platform = 'both') ORDER BY at")
      .bind(want).all();
    return [200, { apps: results || [] }];
  }
  if (request.method === "GET" && path === "/store/releases") {
    // an app's releases as its repository's host lists them, kept ten minutes: GitHub answers a phone only
    // 60 times an hour per address, and many phones share one, so the store asks here when its own try fails
    const id = Number(new URL(request.url).searchParams.get("id"));
    const row = id ? await db.prepare("SELECT repo FROM store_repo_app WHERE id = ? AND verified = 1").bind(id).first() : null;
    const repo = row && repoOf(row.repo);
    if (!repo) return [404, { error: "no such app" }];
    const m = /^https:\/\/([^/]+)\/([^/]+)\/([^/]+)$/.exec(repo);
    const api = m[1] === "github.com" ? `https://api.github.com/repos/${m[2]}/${m[3]}/releases?per_page=15`
      : `https://${m[1]}/api/v1/repos/${m[2]}/${m[3]}/releases?limit=15`;
    try {
      const got = await fetch(api, { headers: { "user-agent": "KitsuStore-worker", accept: "application/vnd.github+json" },
        cf: { cacheTtl: 600, cacheEverything: true } });
      if (!got.ok) return [502, { error: "the host answered " + got.status }];
      return [200, { releases: await got.json() }];
    } catch {
      return [502, { error: "the host did not answer" }];
    }
  }
  if (request.method !== "POST") return [405, { error: "post only" }];

  if (path === "/store/plugin") {
    const who = await signed(db, request.headers.get("x-kitsu-token"));
    if (!who) return [401, { error: "sign in first" }];
    // plugins.js knows a sender by a "device": here that is the Telegram account
    const headers = new Headers({ "x-kitsunet-device": (await sha("tg:" + who.tg)).slice(0, 32) });
    const length = request.headers.get("content-length");
    if (length) headers.set("content-length", length);
    const forwarded = new Request(new URL("/plugins", request.url), { method: "POST", headers, body: await request.arrayBuffer() });
    const answer = await plugins(forwarded, env, "/plugins", nowMs);
    return [answer.status, await answer.json()];
  }

  const b = (await request.json().catch(() => null)) || {};
  const who = await signed(db, b.token);

  if (path === "/store/reviews") {
    const app = clean(b.app, 64);
    const { results } = await db.prepare(
      "SELECT id, tg, name, stars, text, at FROM store_review WHERE app = ? ORDER BY at DESC LIMIT 100").bind(app).all();
    const total = await db.prepare("SELECT COUNT(*) AS n, AVG(stars) AS a FROM store_review WHERE app = ?").bind(app).first();
    return [200, {
      rating: total.a || 0, count: total.n,
      reviews: (results || []).map((r) => ({
        id: r.id, name: r.name, stars: r.stars, text: r.text, at: r.at,
        mine: !!who && r.tg === who.tg, removable: !!who && (r.tg === who.tg || isStoreAdmin(env, who)),
      })),
    }];
  }
  if (!who) return [401, { error: "sign in first" }];

  if (path === "/store/me") return [200, { name: who.name, username: who.username, admin: isStoreAdmin(env, who) }];

  if (path === "/store/review") {
    const app = clean(b.app, 64);
    const stars = Math.trunc(Number(b.stars));
    if (!app || !(stars >= 1 && stars <= 5)) return [400, { error: "1 to 5 stars" }];
    await db.prepare(
      "INSERT INTO store_review (app, tg, name, stars, text, at) VALUES (?, ?, ?, ?, ?, ?) "
      + "ON CONFLICT (app, tg) DO UPDATE SET name = excluded.name, stars = excluded.stars, text = excluded.text, at = excluded.at"
    ).bind(app, who.tg, who.name, stars, clean(b.text, 1000), now).run();
    return [200, { ok: true }];
  }
  if (path === "/store/review/delete") {
    const gone = isStoreAdmin(env, who)
      ? await db.prepare("DELETE FROM store_review WHERE id = ?").bind(Number(b.id)).run()
      : await db.prepare("DELETE FROM store_review WHERE id = ? AND tg = ?").bind(Number(b.id), who.tg).run();
    return gone.meta.changes ? [200, { ok: true }] : [404, { error: "no such review" }];
  }
  if (path === "/store/app") {
    const name = clean(b.name, 60), about = clean(b.about, 400), link = clean(b.link, 300);
    if (name.length < 2 || !/^https:\/\/[^\s]+\.[^\s]+$/.test(link)) return [400, { error: "a name and an https link" }];
    const sent = await db.prepare("SELECT COUNT(*) AS n FROM store_app WHERE tg = ? AND at >= ?").bind(who.tg, now - DAY_S).first();
    if (!isStoreAdmin(env, who) && sent.n >= APPS_PER_DAY) return [429, { error: "too often" }];
    await db.prepare("INSERT INTO store_app (tg, author, name, about, link, verified, at) VALUES (?, ?, ?, ?, ?, 0, ?)")
      .bind(who.tg, who.username ? "@" + who.username : who.name, name, about, link, now).run();
    return [200, { ok: true }];
  }

  if (path === "/store/repo-app") {
    const name = clean(b.name, 60), about = clean(b.about, 400), tag = clean(b.tag, 40) || "vX.X.X";
    const repo = repoOf(b.repo), pkg = clean(b.pkg, 100), icon = pictureOf(b.icon);
    const platform = ["android", "pc", "both"].includes(b.platform) ? b.platform : "android";
    if (name.length < 2 || !repo) return [400, { error: "a name and a repository link" }];
    if (!tagOk(tag)) return [400, { error: "the tag format, like vX.X.X" }];
    if (pkg && !/^[A-Za-z][\w]*(\.[A-Za-z][\w]*)+$/.test(pkg)) return [400, { error: "the package name, like com.example.app" }];
    if (!icon) return [400, { error: "a png or jpeg picture" }];
    const admin = isStoreAdmin(env, who);
    const sent = await db.prepare("SELECT COUNT(*) AS n FROM store_repo_app WHERE tg = ? AND at >= ?").bind(who.tg, now - DAY_S).first();
    if (!admin && sent.n >= APPS_PER_DAY) return [429, { error: "too often" }];
    const same = await db.prepare("SELECT id FROM store_repo_app WHERE repo = ?").bind(repo).first();
    if (same) return [409, { error: "this repository is already in the store" }];
    const made = await db.prepare(
      "INSERT INTO store_repo_app (tg, author, name, about, repo, tag, pkg, icon, verified, at, platform) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
      .bind(who.tg, who.username ? "@" + who.username : who.name, name, about, repo, tag, pkg, icon, admin ? 1 : 0, now, platform).run();
    return [200, { ok: true, published: admin, id: made.meta.last_row_id ?? null }];
  }

  if (!isStoreAdmin(env, who)) return [403, { error: "only an admin" }];
  if (path === "/store/admin/queue") {
    const repos = await db.prepare(
      "SELECT id, author, name, about, repo, tag, pkg, verified, platform FROM store_repo_app ORDER BY verified, at DESC").bind().all();
    const apps = await db.prepare("SELECT id, author, name, about, link FROM store_app WHERE verified = 0 ORDER BY at").bind().all();
    const waiting = await env.DB.prepare(
      "SELECT id, version, name, author, about, size, sha256 FROM plugin_versions WHERE verified = 0 ORDER BY at").bind().all();
    return [200, {
      apps: apps.results || [],
      repos: repos.results || [],
      plugins: (waiting.results || []).map((p) => ({
        ...p, url: `/plugins/${encodeURIComponent(p.id)}/${encodeURIComponent(p.version)}.mtp`,
      })),
    }];
  }
  if (path === "/store/admin/decide") {
    let done;
    if (b.kind === "repoapp") {
      done = await db.prepare(b.ok ? "UPDATE store_repo_app SET verified = 1 WHERE id = ?" : "DELETE FROM store_repo_app WHERE id = ?")
        .bind(Number(b.id)).run();
    } else if (b.kind === "app") {
      done = await db.prepare(b.ok ? "UPDATE store_app SET verified = 1 WHERE id = ?" : "DELETE FROM store_app WHERE id = ?")
        .bind(Number(b.id)).run();
    } else if (b.kind === "plugin") {
      const id = String(b.id || ""), version = String(b.version || "");
      done = await env.DB.prepare(b.ok ? "UPDATE plugin_versions SET verified = 1 WHERE id = ? AND version = ?"
        : "DELETE FROM plugin_versions WHERE id = ? AND version = ?").bind(id, version).run();
      // a plugin with no version left is nobody's again
      if (!b.ok) await env.DB.prepare("DELETE FROM plugins WHERE id = ? AND NOT EXISTS (SELECT 1 FROM plugin_versions WHERE id = ?)")
        .bind(id, id).run();
    } else return [400, { error: "plugin, app or repoapp" }];
    return done.meta.changes ? [200, { ok: true }] : [404, { error: "nothing there" }];
  }
  return [404, { error: "not found" }];
}
