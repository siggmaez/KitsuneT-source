// KitsuneT on Cloudflare: proving an account and the badge each account shows.
//
//   POST /prove          {"uid", "holder"?, "fresh"?}         -> {"code", "holder"}
//   POST /prove/check    {"uid", "holder", "name"}            -> {"token"}
//   GET  /whois/<name>                                        -> {"uid"}
//   GET  /shown                                               -> {"shown": {uid: badge}}
//   GET  /shown/<uid>                                         -> {"badge"}
//   POST /publish        {"uid", "badge", "token"}            -> {"ok": true}
//
// A proof: the code goes into the profile's bio; the Worker reads TikTok's
// public embed page of that profile, which carries the account's numeric id
// and its bio, and finds both. Nobody can write into somebody else's bio.
// Nothing is stored but ids, codes and keys -- no names, no IPs.

import { handleGradient } from "./gradient.js";
import { handleSponsor } from "./sponsor.js";
import { handleClip } from "./clips.js";
import { handleRoom } from "./rooms.js";
import { carries, readProfile } from "./proof.js";
import { handlePlugins } from "./plugins.js";
import { handleEconomy, isAdmin } from "./economy.js";
import { handleTg } from "./tg.js";
import { handleStore, storeIcon } from "./community.js";
import { handleQuiet } from "./quiet.js";
import { notifyUpdates } from "./bot.js";

const EARNABLE = new Set(["novice", "night", "pioneer", "tracker", "hoarder", "nine", ""]);
const SAME_UID_EVERY_MS = 30 * 1000;
const CODE_LIVES_MS = 3 * 60 * 60 * 1000;
const MOST_LOOKS = 40;
const UA =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36";

function json(body, status = 200, extra = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", ...extra },
  });
}

function hex(bytes) {
  const raw = new Uint8Array(bytes);
  crypto.getRandomValues(raw);
  return [...raw].map((b) => b.toString(16).padStart(2, "0")).join("");
}

const validUid = (uid) => /^\d{5,25}$/.test(uid);
const cleanName = (name) =>
  String(name || "").trim().replace(/^@/, "").replace(/[^A-Za-z0-9._]/g, "");

/**
 * The public embed page of a profile: its numeric id, bio and name, or null. TikTok's site takes
 * a while to show a changed bio and sometimes answers a bot wall, so it is asked up to three times.
 */
async function profile(name, fresh = true) {
  // fresh: the bio is read as it is now (proving an account). Otherwise only the account's id is
  // wanted (giving a badge by name), which never changes: one quick look, kept for an hour.
  for (let attempt = 0; attempt < (fresh ? 3 : 2); attempt++) {
    if (attempt) await new Promise((r) => setTimeout(r, fresh ? 1500 : 300));
    try {
      const res = await fetch(
        "https://www.tiktok.com/embed/@" + encodeURIComponent(name) + (fresh ? "?kt=" + Date.now() + attempt : ""),
        fresh
          ? { headers: { "user-agent": UA, "accept-language": "en", "cache-control": "no-cache" }, redirect: "follow" }
          : { headers: { "user-agent": UA, "accept-language": "en" }, redirect: "follow", cf: { cacheTtl: 3600, cacheEverything: true } }
      );
      if (!res.ok) continue;
      const found = readProfile(await res.text());
      if (found) return found;
    } catch {
      // the next attempt
    }
  }
  return null;
}

async function body(request) {
  try {
    return await request.json();
  } catch {
    return null;
  }
}

const worker = {
  // the bot looks for new versions of what people subscribed to (wrangler.toml: [triggers])
  async scheduled(event, env, ctx) {
    ctx.waitUntil(notifyUpdates(env, Date.now()));
  },

  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "");
    const now = Date.now();

    // ---------------------------------------------------------- the newest KitsuneT, for the mod's update window
    // The mod does not follow redirects, and GitHub's "latest release" file is one; the Worker reads
    // it and answers {"version", "url": "store"}. Cached five minutes, so GitHub is asked rarely.
    if (request.method === "GET" && path === "/kitsunet/latest") {
      try {
        const res = await fetch("https://github.com/siggmaez/KitsuneT-releases/releases/latest/download/KitsuneT.json", {
          redirect: "follow", headers: { "user-agent": "KitsuneT-worker" }, cf: { cacheTtl: 300, cacheEverything: true },
        });
        if (!res.ok) return json({ error: "no release" }, 502);
        const r = await res.json();
        const version = String(r.version || "");
        if (!/^\d+(\.\d+){1,3}$/.test(version)) return json({ error: "no version" }, 502);
        return json({ version, url: "store", title: String(r.title || ""), notes: String(r.notes || "") }, 200,
          { "cache-control": "public, max-age=300" });
      } catch {
        return json({ error: "github did not answer" }, 502);
      }
    }

    // ---------------------------------------------------------- asked of the old server, answered quietly (quiet.js)
    {
      const answer = handleQuiet(request, path);
      if (answer) return answer;
    }

    // ---------------------------------------------------------- coins, gifts, gift codes (economy.js)
    if (path.startsWith("/coins/") || path === "/presents" || path.startsWith("/presents/") || path === "/gift" ||
        path.startsWith("/icon/") || path.startsWith("/admin/coins/") || path.startsWith("/admin/present/") || path.startsWith("/admin/gift/")) {
      const answer = await handleEconomy(request, env, path, now, { profile });
      if (answer) return answer;
    }

    // ---------------------------------------------------------- name gradients (gradient.js)
    if (request.method === "GET" && path.startsWith("/store/icon/")) {
      const picture = await storeIcon(env, path);
      return picture || json({ error: "no such picture" }, 404);
    }
    if (path.startsWith("/store/")) {
      const [status, said] = await handleStore(request, env, path, now, handlePlugins);
      return json(said, status);
    }
    if (path.startsWith("/tg/") || path === "/admin/tg/setup") {
      const [status, said] = await handleTg(request, env, path, now, isAdmin(request, env));
      return json(said, status);
    }
    if (path === "/sb" || path.startsWith("/sb/")) {
      const answer = await handleSponsor(request, env, path, now);
      if (answer) return answer;
    }
    if (path === "/gradient" || path === "/gradients") {
      const answer = await handleGradient(request, env, path, now);
      if (answer) return answer;
    }

    // ---------------------------------------------------------- plugins (plugins.js)
    if (path === "/plugins" || path.startsWith("/plugins/") || path.startsWith("/admin/plugins/")) {
      const answer = await handlePlugins(request, env, path, now);
      if (answer) return answer;
    }

    // ---------------------------------------------------------- watching together (rooms.js)
    if (path === "/room" || path.startsWith("/room/")) {
      const answer = await handleRoom(request, env, path, now);
      if (answer) return answer;
    }

    // ---------------------------------------------------------- shared clips (clips.js)
    if (path === "/clip" || path.startsWith("/clip/")) {
      const answer = await handleClip(request, env, path, now);
      if (answer) return answer;
    }

    // ---------------------------------------------------------- proving

    if (request.method === "POST" && path === "/prove") {
      const b = await body(request);
      if (!b) return json({ error: "bad json" }, 400);
      const uid = String(b.uid || "");
      if (!validUid(uid)) return json({ error: "bad uid" }, 400);
      const holder = String(b.holder || "");
      const row = await env.DB.prepare("SELECT code, holder, at FROM proofs WHERE uid = ?").bind(uid).first();
      // the same phone asking again gets its own code back, unless it asks for a fresh one
      if (row && !b.fresh && holder && row.holder === holder && now - row.at < CODE_LIVES_MS) {
        return json({ code: row.code, holder: row.holder });
      }
      if (row && now - row.at < 10 * 1000) return json({ error: "too often" }, 429);
      const code = "kitsunet-" + hex(3);
      const keep = holder && row && row.holder === holder ? holder : hex(16);
      await env.DB.prepare(
        "INSERT INTO proofs (uid, code, holder, at, looks) VALUES (?, ?, ?, ?, 0) " +
          "ON CONFLICT(uid) DO UPDATE SET code = excluded.code, holder = excluded.holder, at = excluded.at, looks = 0"
      )
        .bind(uid, code, keep, now)
        .run();
      return json({ code, holder: keep });
    }

    if (request.method === "POST" && path === "/prove/check") {
      const b = await body(request);
      if (!b) return json({ error: "bad json" }, 400);
      const uid = String(b.uid || "");
      if (!validUid(uid)) return json({ error: "bad uid" }, 400);
      const row = await env.DB.prepare("SELECT code, holder, at, looks FROM proofs WHERE uid = ?").bind(uid).first();
      if (!row || now - row.at > CODE_LIVES_MS) return json({ error: "the code ran out" }, 410);
      if (String(b.holder || "") !== row.holder) return json({ error: "that is not the code's owner" }, 403);
      if (row.looks >= MOST_LOOKS) return json({ error: "too often" }, 429);
      const name = cleanName(b.name);
      if (!name) return json({ error: "tell me the name" }, 400);
      let found;
      try {
        found = await profile(name);
      } catch {
        found = null;
      }
      // TikTok not answering is not the person's fault: it does not use up a look
      if (!found) return json({ error: "tiktok did not answer" }, 502);
      await env.DB.prepare("UPDATE proofs SET looks = looks + 1 WHERE uid = ?").bind(uid).run();
      if (found.uid !== uid) return json({ error: "that name belongs to another account" }, 409);
      if (!carries(found.signature, row.code) && !carries(found.nickname, row.code))
        return json({ error: "the code is not in that profile yet" }, 409);
      const token = hex(24);
      await env.DB.prepare(
        "INSERT INTO keys (uid, token, at) VALUES (?, ?, ?) ON CONFLICT(uid) DO UPDATE SET token = excluded.token, at = excluded.at"
      )
        .bind(uid, token, now)
        .run();
      await env.DB.prepare("DELETE FROM proofs WHERE uid = ?").bind(uid).run();
      return json({ token, uid });
    }

    const who = path.match(/^\/whois\/@?([A-Za-z0-9._]{2,40})$/);
    if (request.method === "GET" && who) {
      let found;
      try {
        found = await profile(who[1], false);
      } catch {
        found = null;
      }
      if (!found) return json({ error: "tiktok did not answer" }, 502);
      return json({ uid: found.uid });
    }

    // ---------------------------------------------------------- badges given by hand

    if (request.method === "GET" && path === "/grants") {
      const { results } = await env.DB.prepare("SELECT uid, badge, source, by, at FROM grants").all();
      const grants = {};
      for (const r of results) (grants[r.uid] = grants[r.uid] || []).push({ id: r.badge, source: r.source, by: r.by, at: r.at });
      return json({ grants }, 200, { "cache-control": "public, max-age=60" });
    }

    if (request.method === "POST" && (path === "/admin/grant" || path === "/admin/revoke" || path === "/admin/journal")) {
      const b = await body(request);
      if (!b) return json({ error: "bad json" }, 400);
      const admin = String(b.uid || "");
      const admins = String(env.OWNER_UID || "").split(",").map(s => s.trim()).filter(Boolean);
      if (!admins.includes(admin)) return json({ error: "only the owner gives badges" }, 403);
      const key = await env.DB.prepare("SELECT token FROM keys WHERE uid = ?").bind(admin).first();
      if (!key || String(b.token || "") !== key.token) return json({ error: "prove the account first" }, 401);

      if (path === "/admin/journal") {
        const { results } = await env.DB.prepare(
          "SELECT by, uid, name, badge, action, source, at FROM journal ORDER BY id DESC LIMIT 50"
        ).all();
        return json({ journal: results });
      }

      const badge = String(b.badge || "");
      if (!/^[a-z_]{2,30}$/.test(badge)) return json({ error: "bad badge" }, 400);
      const source = b.source === "giveaway" ? "giveaway" : "granted";
      // whom: a username, read off TikTok's own page; a numeric id is taken as it is
      let target = String(b.target || "");
      const name = cleanName(b.name);
      if (!validUid(target)) {
        if (!name) return json({ error: "tell me the name" }, 400);
        let found;
        try {
          found = await profile(name, false);
        } catch {
          found = null;
        }
        if (!found) return json({ error: "no such account" }, 404);
        target = found.uid;
      }

      if (path === "/admin/grant") {
        await env.DB.prepare(
          "INSERT INTO grants (uid, badge, source, by, at) VALUES (?, ?, ?, ?, ?) " +
            "ON CONFLICT(uid, badge) DO UPDATE SET source = excluded.source, by = excluded.by, at = excluded.at"
        )
          .bind(target, badge, source, admin, now)
          .run();
        // what others see beside the name: the granted badge, unless one is shown already
        const shown = await env.DB.prepare("SELECT badge FROM shown WHERE uid = ?").bind(target).first();
        if (!shown || !shown.badge) {
          await env.DB.prepare(
            "INSERT INTO shown (uid, badge, at) VALUES (?, ?, ?) ON CONFLICT(uid) DO UPDATE SET badge = excluded.badge, at = excluded.at"
          )
            .bind(target, badge, 0)
            .run();
        }
      } else {
        await env.DB.prepare("DELETE FROM grants WHERE uid = ? AND badge = ?").bind(target, badge).run();
        await env.DB.prepare("UPDATE shown SET badge = '' WHERE uid = ? AND badge = ?").bind(target, badge).run();
      }
      await env.DB.prepare(
        "INSERT INTO journal (by, uid, name, badge, action, source, at) VALUES (?, ?, ?, ?, ?, ?, ?)"
      )
        .bind(admin, target, name, badge, path === "/admin/grant" ? "grant" : "revoke", source, now)
        .run();
      return json({ ok: true, uid: target, name });
    }

    // ---------------------------------------------------------- shown badges

    if (request.method === "GET" && path === "/shown") {
      const { results } = await env.DB.prepare("SELECT uid, badge FROM shown WHERE badge != ''").all();
      const shown = {};
      for (const r of results) shown[r.uid] = r.badge;
      return json({ shown }, 200, { "cache-control": "public, max-age=60" });
    }

    const one = path.match(/^\/shown\/(\d{5,25})$/);
    if (request.method === "GET" && one) {
      const r = await env.DB.prepare("SELECT badge FROM shown WHERE uid = ?").bind(one[1]).first();
      return json({ badge: r ? r.badge : "" });
    }

    if (request.method === "POST" && path === "/publish") {
      const b = await body(request);
      if (!b) return json({ error: "bad json" }, 400);
      const uid = String(b.uid || "");
      const badge = String(b.badge || "");
      if (!validUid(uid)) return json({ error: "bad uid" }, 400);
      if (!EARNABLE.has(badge)) {
        // a badge given by hand may be shown by the account it was given to
        const given = await env.DB.prepare("SELECT 1 FROM grants WHERE uid = ? AND badge = ?").bind(uid, badge).first();
        if (!given) return json({ error: "this badge is not published here" }, 400);
      }
      const key = await env.DB.prepare("SELECT token FROM keys WHERE uid = ?").bind(uid).first();
      if (!key || String(b.token || "") !== key.token) return json({ error: "prove the account first" }, 401);
      const last = await env.DB.prepare("SELECT at FROM shown WHERE uid = ?").bind(uid).first();
      if (last && now - last.at < SAME_UID_EVERY_MS) return json({ error: "too often" }, 429);
      await env.DB.prepare(
        "INSERT INTO shown (uid, badge, at) VALUES (?, ?, ?) ON CONFLICT(uid) DO UPDATE SET badge = excluded.badge, at = excluded.at"
      )
        .bind(uid, badge, now)
        .run();
      return json({ ok: true });
    }

    return json({ error: "not found" }, 404);
  },
};

// The public website (a Pages site of its own) reads the catalogues from the browser: these answers, and only
// these, may be read from any page. Nothing here is private, and no answer depends on who asks.
const OPEN_TO_PAGES = new Set(["/plugins", "/store/catalog", "/store/reviews", "/store/releases"]);
const CORS = { "access-control-allow-origin": "*", "access-control-allow-methods": "GET, POST, OPTIONS",
  "access-control-allow-headers": "content-type", "access-control-max-age": "86400" };

export default {
  scheduled: worker.scheduled,
  async fetch(request, env, ctx) {
    const path = new URL(request.url).pathname.replace(/\/+$/, "");
    const open = OPEN_TO_PAGES.has(path) && (request.method === "OPTIONS" || request.method === "GET" || path === "/store/reviews");
    if (open && request.method === "OPTIONS") return new Response(null, { status: 204, headers: CORS });
    const answer = await worker.fetch(request, env, ctx);
    if (!open) return answer;
    const out = new Response(answer.body, answer);
    for (const [k, v] of Object.entries(CORS)) out.headers.set(k, v);
    return out;
  },
};
