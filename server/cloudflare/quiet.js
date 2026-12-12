// What the mod asks of its server that KitsuneT has no service for: answered quietly, so a phone
// does not keep asking. These are stubs, not features: no mail is kept, no patch is offered, and
// crash reports are dropped (nothing is stored of them).

const quiet = (body, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" } });

export function handleQuiet(request, path) {
  if (request.method === "GET" && path === "/patches") return quiet({ patches: [] });
  if (request.method === "POST" && path === "/mail") return quiet({ mail: [] });
  if (request.method === "POST" && path === "/crash") return quiet({ ok: true });
  if (path.startsWith("/cats/")) return quiet({ error: "no cats here" }, 404);
  return null;
}
