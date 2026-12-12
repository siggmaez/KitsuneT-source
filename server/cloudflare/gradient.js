// The gradient on a name: 2 to 5 colours and how they move. Saved by the account's owner (the key
// its proof earned), read by every mod.
//
//   POST /gradient   {"uid","token","colours":["FF6FA5",...],"mode":0..3}  -> {"ok":true}
//   POST /gradient   {"uid","token"}                                      -> takes it off
//   GET|POST /gradients                                -> {"gradients":{uid:{"c":[...],"m":n}}}

const WAIT = 10_000;
const reply = (body, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json; charset=utf-8" } });

export async function handleGradient(request, env, path, now) {
  if (path === "/gradients" && (request.method === "GET" || request.method === "POST")) {
    const { results } = await env.DB.prepare("SELECT uid, colours, mode FROM gradients WHERE colours != '' ORDER BY at DESC LIMIT 5000").all();
    const gradients = {};
    for (const r of results) gradients[r.uid] = { c: r.colours.split(","), m: r.mode };
    return reply({ gradients });
  }
  if (path !== "/gradient" || request.method !== "POST") return null;
  let b;
  try { b = await request.json(); } catch { return reply({ error: "bad body" }, 400); }
  const uid = String(b.uid || "");
  const key = /^\d{5,25}$/.test(uid) ? await env.DB.prepare("SELECT token FROM keys WHERE uid = ?").bind(uid).first() : null;
  if (!key || String(b.token || "") !== key.token) return reply({ error: "prove" }, 401);

  let colours = "";
  let mode = 0;
  if (b.colours !== undefined) {
    const list = b.colours;
    if (!Array.isArray(list) || list.length < 2 || list.length > 5 || !list.every((c) => /^[0-9A-Fa-f]{6}$/.test(c)))
      return reply({ error: "bad colours" }, 400);
    colours = list.join(",").toUpperCase();
    mode = [0, 1, 2, 3].includes(b.mode) ? b.mode : 0;
  }
  const before = await env.DB.prepare("SELECT at FROM gradients WHERE uid = ?").bind(uid).first();
  if (before && now - before.at < WAIT) return reply({ error: "wait" }, 429);
  await env.DB.prepare(
    "INSERT INTO gradients (uid, colours, mode, at) VALUES (?, ?, ?, ?) " +
      "ON CONFLICT(uid) DO UPDATE SET colours = excluded.colours, mode = excluded.mode, at = excluded.at"
  ).bind(uid, colours, mode, now).run();
  return reply({ ok: true });
}
