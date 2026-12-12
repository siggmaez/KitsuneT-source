// Shared clips: a moment of a TikTok video, from one second to another, with a caption.
//
//   POST /clip           {"device", "aid", "start", "end", "caption"}  -> {"code"}
//   GET  /clip/<code>    header x-kitsunet-device                      -> {"aid", "start", "end", "caption", "at"}
//
// Stored: the code, the video's id, the two seconds, the caption and when. Nothing about who.
// The device id is a random string the mod makes once; it is kept only as a count of recent
// requests, to hold back spam, and those counts are forgotten after an hour.

export const CODE_ALPHABET = "23456789abcdefghjkmnpqrstuvwxyz"; // no 0/o, 1/l/i
export const CODE_LENGTH = 7;
export const CAPTION_MAX = 60;
export const CLIP_LONGEST_S = 600;
export const VIDEO_LONGEST_S = 36000;
export const SHARES_PER_HOUR = 20;
export const OPENS_PER_HOUR = 120;
const HOUR_MS = 60 * 60 * 1000;

export const validDevice = (d) => typeof d === "string" && /^[a-f0-9]{16,64}$/.test(d);
export const validCode = (c) =>
  typeof c === "string" && c.length === CODE_LENGTH && [...c].every((ch) => CODE_ALPHABET.includes(ch));

/** A caption as it is kept: trimmed, without control characters, or null when too long. */
export function cleanCaption(raw) {
  const text = String(raw ?? "").replace(/[\u0000-\u001f\u007f]/g, " ").trim();
  return [...text].length > CAPTION_MAX ? null : text;
}

/** What is wrong with a clip, or "" when it can be kept. */
export function clipProblem(b) {
  if (!b || typeof b !== "object") return "bad json";
  if (!validDevice(b.device)) return "bad device";
  if (typeof b.aid !== "string" || !/^\d{10,25}$/.test(b.aid)) return "bad video id";
  const start = b.start, end = b.end;
  if (typeof start !== "number" || typeof end !== "number" || !Number.isFinite(start) || !Number.isFinite(end))
    return "bad seconds";
  if (start < 0 || end <= start) return "the end must come after the start";
  if (end > VIDEO_LONGEST_S) return "bad seconds";
  if (end - start > CLIP_LONGEST_S) return "the clip is too long";
  if (cleanCaption(b.caption) === null) return "the caption is too long";
  return "";
}

export function newCode(random = crypto.getRandomValues.bind(crypto)) {
  const raw = new Uint8Array(CODE_LENGTH);
  random(raw);
  return [...raw].map((b) => CODE_ALPHABET[b % CODE_ALPHABET.length]).join("");
}

/** Counts one request of a device; false when it is over its hourly limit. */
async function allowed(db, device, kind, limit, now) {
  await db.prepare("DELETE FROM clip_hits WHERE at < ?").bind(now - HOUR_MS).run();
  const row = await db
    .prepare("SELECT COUNT(*) AS n FROM clip_hits WHERE device = ? AND kind = ? AND at >= ?")
    .bind(device, kind, now - HOUR_MS)
    .first();
  if (row && row.n >= limit) return false;
  await db.prepare("INSERT INTO clip_hits (device, kind, at) VALUES (?, ?, ?)").bind(device, kind, now).run();
  return true;
}

function json(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json; charset=utf-8" },
  });
}

/** The answer for /clip requests, or null when the request is not one. */
export async function handleClip(request, env, path, now = Date.now(), makeCode = newCode) {
  if (request.method === "POST" && path === "/clip") {
    let b;
    try {
      b = await request.json();
    } catch {
      return json({ error: "bad json" }, 400);
    }
    const problem = clipProblem(b);
    if (problem) return json({ error: problem }, 400);
    if (!(await allowed(env.DB, b.device, "share", SHARES_PER_HOUR, now))) return json({ error: "too often" }, 429);
    const startMs = Math.round(b.start * 1000), endMs = Math.round(b.end * 1000);
    for (let attempt = 0; attempt < 5; attempt++) {
      const code = makeCode();
      const taken = await env.DB.prepare("SELECT 1 FROM clips WHERE code = ?").bind(code).first();
      if (taken) continue;
      await env.DB.prepare("INSERT INTO clips (code, aid, start_ms, end_ms, caption, at) VALUES (?, ?, ?, ?, ?, ?)")
        .bind(code, b.aid, startMs, endMs, cleanCaption(b.caption), now)
        .run();
      return json({ code });
    }
    return json({ error: "try again" }, 503);
  }
  const one = path.match(/^\/clip\/([^/]+)$/);
  if (request.method === "GET" && one) {
    const device = request.headers.get("x-kitsunet-device") || "";
    if (!validDevice(device)) return json({ error: "bad device" }, 400);
    const code = one[1].toLowerCase();
    if (!validCode(code)) return json({ error: "bad code" }, 400);
    if (!(await allowed(env.DB, device, "open", OPENS_PER_HOUR, now))) return json({ error: "too often" }, 429);
    const r = await env.DB.prepare("SELECT aid, start_ms, end_ms, caption, at FROM clips WHERE code = ?").bind(code).first();
    if (!r) return json({ error: "no such clip" }, 404);
    return json({ aid: r.aid, start: r.start_ms / 1000, end: r.end_ms / 1000, caption: r.caption, at: r.at });
  }
  return null;
}
