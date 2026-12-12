// KitsuneT plugins (.mtp), kept in D1 with a "reviewed" mark on every version.
//
//   GET  /plugins?verified=1            -> {"plugins": [...]}  the newest reviewed version of each plugin
//   GET  /plugins?verified=0            -> {"plugins": [...]}  plugins whose newest version is not reviewed yet
//   GET  /plugins/<id>/<version>.mtp    -> the file
//   POST /plugins     body: the .mtp,   header x-kitsunet-device   -> {"id", "version", "verified": false}
//   POST /admin/plugins/verify  {"id", "version", "verified": true|false}   header x-admin-key
//   POST /admin/plugins/delete  {"id", "version"?}                         header x-admin-key
//
// What a plugin is called, who made it and what it does is read from the manifest.json inside the
// file, not typed by the sender: the store must show what the phone will load. Every new version
// arrives unreviewed, even of a plugin reviewed before, and only the owner marks it reviewed.
// Only the device that first sent a plugin may send new versions of it (kept as a SHA-256 hash).

export const MOST_BYTES = 1024 * 1024;
export const SUBMITS_PER_DAY = 5;
const DAY_MS = 24 * 60 * 60 * 1000;

export const validDevice = (d) => typeof d === "string" && /^[a-f0-9]{16,64}$/.test(d);
export const validId = (id) => typeof id === "string" && /^[a-z0-9][a-z0-9._-]{2,63}$/.test(id);
export const validVersion = (v) => typeof v === "string" && /^[0-9A-Za-z][0-9A-Za-z.+_-]{0,31}$/.test(v);

async function sha256(bytes) {
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

function json(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" },
  });
}

/** One file out of a zip, by name: its bytes, or null. Stored and deflated entries are read. */
export async function readZipEntry(bytes, wanted) {
  const b = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
  const view = new DataView(b.buffer, b.byteOffset, b.byteLength);
  // the end of the central directory: within the last 64 KiB + 22 bytes
  let end = -1;
  for (let i = b.length - 22; i >= Math.max(0, b.length - 65557); i--) {
    if (view.getUint32(i, true) === 0x06054b50) { end = i; break; }
  }
  if (end < 0) return null;
  const count = view.getUint16(end + 10, true);
  let at = view.getUint32(end + 16, true);
  for (let n = 0; n < count && at + 46 <= b.length; n++) {
    if (view.getUint32(at, true) !== 0x02014b50) return null;
    const method = view.getUint16(at + 10, true);
    const packed = view.getUint32(at + 20, true);
    const nameLength = view.getUint16(at + 28, true);
    const extraLength = view.getUint16(at + 30, true);
    const commentLength = view.getUint16(at + 32, true);
    const local = view.getUint32(at + 42, true);
    const name = new TextDecoder().decode(b.subarray(at + 46, at + 46 + nameLength));
    if (name === wanted) {
      if (local + 30 > b.length || view.getUint32(local, true) !== 0x04034b50) return null;
      const start = local + 30 + view.getUint16(local + 26, true) + view.getUint16(local + 28, true);
      const data = b.subarray(start, start + packed);
      if (method === 0) return data;
      if (method !== 8) return null;
      const stream = new Blob([data]).stream().pipeThrough(new DecompressionStream("deflate-raw"));
      return new Uint8Array(await new Response(stream).arrayBuffer());
    }
    at += 46 + nameLength + extraLength + commentLength;
  }
  return null;
}

/** What a plugin file says about itself, or a reason it is refused. */
export async function readManifest(bytes) {
  if (bytes.byteLength < 30 || bytes.byteLength > MOST_BYTES) return { error: "the file is empty or too big" };
  let raw;
  try {
    raw = await readZipEntry(bytes, "manifest.json");
  } catch {
    return { error: "not a plugin file" };
  }
  if (!raw) return { error: "no manifest.json in that file" };
  let m;
  try {
    m = JSON.parse(new TextDecoder().decode(raw));
  } catch {
    return { error: "manifest.json is not json" };
  }
  const id = String(m.id || "").trim();
  const version = String(m.version || "").trim();
  if (!validId(id)) return { error: "the manifest has no usable id" };
  if (!validVersion(version)) return { error: "the manifest has no usable version" };
  const text = (v, most) => String(v || "").replace(/[\u0000-\u001f\u007f]/g, " ").trim().slice(0, most);
  return {
    id, version,
    name: text(m.name, 60) || id,
    author: text(m.author, 60),
    about: text(m.about ?? m.description, 400),
    tiktok: text(m.tiktok, 20),
  };
}

function isAdmin(request, env) {
  const key = request.headers.get("x-admin-key") || "";
  return !!env.ADMIN_KEY && key.length >= 32 && key === env.ADMIN_KEY;
}

/** The answer for /plugins and /admin/plugins requests, or null when the request is not one. */
export async function handlePlugins(request, env, path, now = Date.now()) {
  const db = env.DB;
  const url = new URL(request.url);

  if (request.method === "GET" && path === "/plugins") {
    const verified = url.searchParams.get("verified") !== "0";
    // the newest version of each plugin, and the newest reviewed one
    const { results } = await db.prepare(
      "SELECT id, version, name, author, about, tiktok, size, sha256, verified, at FROM plugin_versions ORDER BY at DESC"
    ).all();
    const newest = new Map(), newestReviewed = new Map();
    for (const r of results || []) {
      if (!newest.has(r.id)) newest.set(r.id, r);
      if (r.verified && !newestReviewed.has(r.id)) newestReviewed.set(r.id, r);
    }
    const pick = verified ? [...newestReviewed.values()] : [...newest.values()].filter((r) => !r.verified);
    return json({
      plugins: pick.map((r) => ({
        id: r.id, name: r.name, version: r.version, author: r.author, about: r.about, tiktok: r.tiktok,
        size: r.size, sha256: r.sha256, verified: !!r.verified, at: r.at,
        url: `/plugins/${encodeURIComponent(r.id)}/${encodeURIComponent(r.version)}.mtp`,
      })),
    });
  }

  const file = path.match(/^\/plugins\/([^/]+)\/([^/]+)\.mtp$/);
  if (request.method === "GET" && file) {
    const id = decodeURIComponent(file[1]), version = decodeURIComponent(file[2]);
    if (!validId(id) || !validVersion(version)) return json({ error: "no such plugin" }, 404);
    const r = await db.prepare("SELECT file FROM plugin_versions WHERE id = ? AND version = ?").bind(id, version).first();
    if (!r) return json({ error: "no such plugin" }, 404);
    return new Response(r.file instanceof ArrayBuffer ? r.file : new Uint8Array(r.file), {
      headers: { "content-type": "application/octet-stream", "cache-control": "public, max-age=3600" },
    });
  }

  if (request.method === "POST" && path === "/plugins") {
    const device = request.headers.get("x-kitsunet-device") || "";
    const admin = isAdmin(request, env);
    if (!admin && !validDevice(device)) return json({ error: "bad device" }, 400);
    const length = Number(request.headers.get("content-length") || 0);
    if (length > MOST_BYTES) return json({ error: "the file is empty or too big" }, 413);
    const bytes = new Uint8Array(await request.arrayBuffer());
    const who = admin ? "admin" : await sha256(new TextEncoder().encode(device));
    if (!admin) {
      await db.prepare("DELETE FROM plugin_hits WHERE at < ?").bind(now - DAY_MS).run();
      const hits = await db.prepare("SELECT COUNT(*) AS n FROM plugin_hits WHERE who = ? AND at >= ?")
        .bind(who, now - DAY_MS).first();
      if (hits && hits.n >= SUBMITS_PER_DAY) return json({ error: "too often" }, 429);
      await db.prepare("INSERT INTO plugin_hits (who, at) VALUES (?, ?)").bind(who, now).run();
    }
    const m = await readManifest(bytes);
    if (m.error) return json({ error: m.error }, 400);
    const owner = await db.prepare("SELECT owner FROM plugins WHERE id = ?").bind(m.id).first();
    if (owner && !admin && owner.owner !== who) return json({ error: "this plugin belongs to someone else" }, 403);
    const taken = await db.prepare("SELECT 1 FROM plugin_versions WHERE id = ? AND version = ?").bind(m.id, m.version).first();
    if (taken) return json({ error: "this version is already here: raise the version" }, 409);
    if (!owner) await db.prepare("INSERT INTO plugins (id, owner, at) VALUES (?, ?, ?)").bind(m.id, who, now).run();
    const hash = await sha256(bytes);
    await db.prepare(
      "INSERT INTO plugin_versions (id, version, name, author, about, tiktok, size, sha256, file, verified, at) "
      + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?)"
    ).bind(m.id, m.version, m.name, m.author, m.about, m.tiktok, bytes.byteLength, hash, bytes, now).run();
    return json({ id: m.id, version: m.version, sha256: hash, verified: false });
  }

  if (request.method === "POST" && (path === "/admin/plugins/verify" || path === "/admin/plugins/delete")) {
    if (!isAdmin(request, env)) return json({ error: "only the owner" }, 403);
    let b;
    try {
      b = await request.json();
    } catch {
      return json({ error: "bad json" }, 400);
    }
    const id = String(b.id || ""), version = b.version == null ? "" : String(b.version);
    if (!validId(id) || (version && !validVersion(version))) return json({ error: "bad id or version" }, 400);
    if (path === "/admin/plugins/verify") {
      if (!version) return json({ error: "which version" }, 400);
      const r = await db.prepare("UPDATE plugin_versions SET verified = ? WHERE id = ? AND version = ?")
        .bind(b.verified === false ? 0 : 1, id, version).run();
      const changed = r && r.meta ? r.meta.changes : r && r.changes;
      if (!changed) return json({ error: "no such plugin" }, 404);
      return json({ ok: true, id, version, verified: b.verified !== false });
    }
    if (version) await db.prepare("DELETE FROM plugin_versions WHERE id = ? AND version = ?").bind(id, version).run();
    else await db.prepare("DELETE FROM plugin_versions WHERE id = ?").bind(id).run();
    const left = await db.prepare("SELECT COUNT(*) AS n FROM plugin_versions WHERE id = ?").bind(id).first();
    if (!left || left.n === 0) await db.prepare("DELETE FROM plugins WHERE id = ?").bind(id).run();
    return json({ ok: true });
  }
  return null;
}
