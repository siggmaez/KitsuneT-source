// The routes of coins, gifts and gift codes, and the owner's side of them.
//
// A person's requests carry {"uid","token"}: the key their account proof earned (the `keys`
// table). The owner's requests carry the header x-admin-key (the Worker's ADMIN_KEY secret).

import * as coins from "./coins.js";
import * as presents from "./presents.js";
import * as codes from "./codes.js";

const UID = /^[0-9]{5,25}$/;

function json(body, status = 200, headers = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store", ...headers },
  });
}

const answer = ([status, body]) => json(body, status);

async function readBody(request) {
  try {
    const b = await request.json();
    return b && typeof b === "object" ? b : null;
  } catch {
    return null;
  }
}

/** The account a request speaks for, or null: its key must be the one its proof earned. */
export async function vouched(db, body) {
  const uid = String(body.uid || ""), token = String(body.token || "");
  if (!UID.test(uid) || !token) return null;
  const k = await db.prepare("SELECT token FROM keys WHERE uid = ?").bind(uid).first();
  return k && k.token === token ? uid : null;
}

export function isAdmin(request, env) {
  const key = request.headers.get("x-admin-key") || "";
  return !!env.ADMIN_KEY && key.length >= 32 && key === env.ADMIN_KEY;
}

const PLAYER = {
  "/coins/state": coins.state,
  "/coins/report": coins.report,
  "/coins/tap": coins.tap,
  "/coins/buy": coins.buy,
  "/coins/convert": coins.convert,
  "/presents/own": presents.own,
  "/presents/buy": presents.buy,
  "/presents/give": presents.give,
  "/presents/upgrade": (db, uid, body, now) => presents.upgrade(db, uid, body, now),
  "/presents/refund": presents.refund,
  "/presents/hide": presents.hide,
  "/presents/pin": presents.pin,
  "/presents/wear": presents.wear,
  "/presents/sell": presents.sell,
  "/presents/purchase": presents.purchase,
  "/gift": codes.redeem,
};

/** The answer for an economy request, or null when the request is not one. */
/** The owner from inside the app: an account in OWNER_UID, holding the key its own proof earned. */
async function isOwnerAccount(db, env, b) {
  const uid = String(b.owner || "");
  if (!uid || !String(env.OWNER_UID || "").split(",").map((x) => x.trim()).includes(uid)) return false;
  const key = await db.prepare("SELECT token FROM keys WHERE uid = ?").bind(uid).first();
  return !!key && String(b.token || "") === key.token;
}

export async function handleEconomy(request, env, path, now = Date.now(), tools = {}) {
  const db = env.DB;
  const url = new URL(request.url);

  // ---- what anybody may read
  if (request.method === "GET") {
    if (path === "/presents/kinds") return json({ kinds: await presents.kinds(db), looks: presents.looks() }, 200, { "cache-control": "public, max-age=30" });
    if (path === "/presents/worn") return json({ badges: await presents.wornBadges(db, now) }, 200, { "cache-control": "public, max-age=15" });
    if (path === "/presents/market") return json(await presents.market(db, Object.fromEntries(url.searchParams), now));
    if (path === "/presents") {
      const uid = url.searchParams.get("uid") || "";
      if (!UID.test(uid)) return json({ error: "that is not an account id" }, 400);
      return answer(await presents.publicOf(db, uid, now));
    }
    if (path === "/presents/who") {
      let name = (url.searchParams.get("name") || "").trim().replace(/^@/, "");
      const found = /tiktok\.com\/@([^/?#\s]+)/.exec(name);
      if (found) name = found[1];
      name = name.replace(/[^A-Za-z0-9._]/g, "");
      if (!name || !tools.profile) return json({ error: "name" }, 400);
      let info = null;
      try {
        info = await tools.profile(name, false);
      } catch {
        info = null;
      }
      return info ? json({ uid: info.uid, username: name, nickname: info.nickname || "", avatar: "" }) : json({ error: "nobody" }, 404);
    }
    const pic = /^\/icon\/([^/]+)$/.exec(path);
    if (pic) {
      const png = await presents.art(db, decodeURIComponent(pic[1]));
      if (!png) return json({ error: "no such picture" }, 404);
      return new Response(png instanceof ArrayBuffer ? png : new Uint8Array(png), {
        headers: { "content-type": "image/png", "cache-control": "public, max-age=86400" },
      });
    }
    return null;
  }
  if (request.method !== "POST") return null;

  // ---- a person's own requests
  if (PLAYER[path]) {
    const body = await readBody(request);
    if (!body) return json({ error: "bad json" }, 400);
    const uid = await vouched(db, body);
    if (!uid) return json({ error: "prove" }, 403);
    return answer(await PLAYER[path](db, uid, body, now));
  }

  // ---- the owner's
  if (path.startsWith("/admin/coins/") || path.startsWith("/admin/present/") || path.startsWith("/admin/gift/")) {
    const b = await readBody(request);
    if (!isAdmin(request, env) && !(b && (await isOwnerAccount(db, env, b)))) return json({ error: "only the owner" }, 403);
    if (!b) return json({ error: "bad json" }, 400);
    // whom, by username: the account's id is read off TikTok's own page
    if (b.name && (path === "/admin/coins/adjust" || path === "/admin/present/give")) {
      const found = await tools.profile(String(b.name).trim().replace(/^@/, "").replace(/[^A-Za-z0-9._]/g, ""), false).catch(() => null);
      if (!found) return json({ error: "no such account" }, 404);
      b.uid = b.to = found.uid;
    }
    switch (path) {
      case "/admin/gift/list": {
        const { results } = await db.prepare(
          "SELECT code, coins, presents, badges, uses_max, uses, off FROM gift_code ORDER BY made DESC, rowid DESC LIMIT 40").all();
        return json({ codes: results });
      }
      case "/admin/coins/adjust":
        return UID.test(String(b.uid || "")) ? answer(await coins.adjust(db, String(b.uid), Math.trunc(Number(b.delta)), String(b.note || ""), now)) : json({ error: "bad uid" }, 400);
      case "/admin/coins/offer":
        return answer(await coins.offerNew(db, String(b.type || "badge"), String(b.item || ""), Math.trunc(Number(b.price)), Math.trunc(Number(b.place || 0))));
      case "/admin/coins/offer/toggle": {
        const r = await db.prepare("UPDATE coin_offer SET live = ? WHERE id = ?").bind(b.live === false ? 0 : 1, Math.trunc(Number(b.id))).run();
        return r.meta && r.meta.changes === 1 ? json({ ok: true }) : json({ error: "no such offer" }, 404);
      }
      case "/admin/present/kind": {
        let png = null;
        if (b.png_b64) {
          try {
            png = Uint8Array.from(atob(String(b.png_b64)), (c) => c.charCodeAt(0));
          } catch {
            return json({ error: "bad picture" }, 400);
          }
        }
        return answer(await presents.kindSave(db, b, png, now));
      }
      case "/admin/present/toggle":
        return answer(await presents.toggle(db, String(b.id || ""), b.live !== false));
      case "/admin/present/give":
        return answer(await presents.giveOut(db, String(b.kind || ""), b.to, b.caption, now));
      case "/admin/gift/make":
        return answer(await codes.make(db, b, now));
      case "/admin/gift/toggle":
        return answer(await codes.toggle(db, b.code, b.off !== false));
      default:
        return json({ error: "not found" }, 404);
    }
  }
  return null;
}
