// Adverts read out inside videos: where they are, and what they sound like.
//
//   GET  /sb?ids=<aid,...>          -> {"segments": {aid: [[start, stop, id], ...]}}   (ms)
//   GET  /sb/prints?since=<at>      -> {"prints": [{id, length, hashes}], "until": at}
//   POST /sb/report  {"uid","token","aid","start","stop","length","wrong"?,"print"?}
//                                   -> {"segments": [[start, stop, id], ...], "taken": bool}
//
// A mark takes a proved account. The owner's counts at once; other people's once several of
// them marked about the same stretch. The same goes for saying a part is no advert.

const AGREE = 3;
const CLOSE_MS = 3000;
const HOUR_MS = 3600 * 1000;
const MOST_AN_HOUR = 30;
const reply = (body, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json; charset=utf-8" } });
const validAid = (aid) => /^\d{5,25}$/.test(aid);
const alike = (a, start, stop) => Math.abs(a.start - start) <= CLOSE_MS && Math.abs(a.stop - stop) <= CLOSE_MS;

async function partsOf(db, aid) {
  const { results } = await db.prepare("SELECT id, start, stop FROM sb_parts WHERE aid = ? AND off = 0 ORDER BY start").bind(aid).all();
  return results.map((r) => [r.start, r.stop, r.id]);
}

export async function handleSponsor(request, env, path, now) {
  const db = env.DB;
  const url = new URL(request.url);
  if (path === "/sb" && request.method === "GET") {
    const segments = {};
    for (const aid of String(url.searchParams.get("ids") || "").split(",").filter(validAid).slice(0, 20)) {
      const parts = await partsOf(db, aid);
      if (parts.length) segments[aid] = parts;
    }
    return reply({ segments });
  }
  if (path === "/sb/prints" && request.method === "GET") {
    const since = Number(url.searchParams.get("since")) || 0;
    const { results } = await db.prepare(
      "SELECT id, start, stop, print, at FROM sb_parts WHERE at > ? AND off = 0 AND print != '' ORDER BY at LIMIT 200"
    ).bind(since).all();
    const prints = results.map((r) => ({ id: r.id, length: r.stop - r.start, hashes: JSON.parse(r.print) }));
    return reply({ prints, until: results.length ? results[results.length - 1].at : since });
  }
  if (path !== "/sb/report" || request.method !== "POST") return null;

  let b;
  try { b = await request.json(); } catch { return reply({ error: "bad body" }, 400); }
  const uid = String(b.uid || "");
  const key = /^\d{5,25}$/.test(uid) ? await db.prepare("SELECT token FROM keys WHERE uid = ?").bind(uid).first() : null;
  if (!key || String(b.token || "") !== key.token) return reply({ error: "prove" }, 401);

  const aid = String(b.aid || "");
  const start = Math.round(Number(b.start)), stop = Math.round(Number(b.stop)), length = Math.round(Number(b.length));
  if (!validAid(aid) || !(start >= 0 && stop - start >= 2000 && stop - start <= 5 * 60 * 1000 && stop <= length + 1000))
    return reply({ error: "bad part" }, 400);
  const wrong = b.wrong ? 1 : 0;
  const print = !wrong && Array.isArray(b.print) && b.print.length <= 12000 && b.print.every(Number.isInteger)
    ? JSON.stringify(b.print) : "";

  const lately = await db.prepare("SELECT COUNT(*) AS n FROM sb_marks WHERE uid = ? AND at > ?").bind(uid, now - HOUR_MS).first();
  if (lately.n >= MOST_AN_HOUR) return reply({ error: "slow" }, 429);
  await db.prepare(
    "INSERT INTO sb_marks (aid, uid, start, stop, wrong, print, at) VALUES (?, ?, ?, ?, ?, ?, ?) " +
      "ON CONFLICT(aid, uid, start) DO UPDATE SET stop = excluded.stop, wrong = excluded.wrong, print = excluded.print, at = excluded.at"
  ).bind(aid, uid, start, stop, wrong, print, now).run();

  const owner = String(env.OWNER_UID || "").split(",").map((x) => x.trim()).includes(uid);
  const { results: marks } = await db.prepare("SELECT uid, start, stop, print FROM sb_marks WHERE aid = ? AND wrong = ?")
    .bind(aid, wrong).all();
  const agreeing = marks.filter((m) => alike(m, start, stop));
  const enough = owner || new Set(agreeing.map((m) => m.uid)).size >= AGREE;
  let taken = false;
  if (enough) {
    const { results: had } = await db.prepare("SELECT id, start, stop FROM sb_parts WHERE aid = ? AND off = 0").bind(aid).all();
    const same = had.filter((p) => alike(p, start, stop));
    if (wrong) {
      for (const p of same) await db.prepare("UPDATE sb_parts SET off = 1 WHERE id = ?").bind(p.id).run();
    } else {
      if (!same.length) {
        const heard = print || (agreeing.find((m) => m.print) || {}).print || "";
        await db.prepare("INSERT INTO sb_parts (aid, start, stop, print, at, off) VALUES (?, ?, ?, ?, ?, 0)")
          .bind(aid, start, stop, heard, now).run();
      }
      taken = true;
    }
  }
  return reply({ segments: await partsOf(db, aid), taken });
}
