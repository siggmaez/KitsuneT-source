// Signing in to KitsuStore through a Telegram bot.
//
//   POST /tg/start   {}          -> {"link", "poll"}   the store opens the link and keeps "poll"
//   POST /tg/poll    {"poll"}    -> {"pending": true} or {"token", "name", "username"}
//   POST /tg/logout  {"token"}   -> {"ok": true}
//   POST /tg/hook                Telegram's updates, proved by the secret header
//   POST /admin/tg/setup         the owner's: points the bot's webhook here
//
// The code in the link and the store's "poll" secret are different things: somebody who
// sees the link cannot collect the sign-in. The bot asks before it signs anybody in, since a
// link can be sent to a stranger. Kept: Telegram's id, name and username; tokens only as hashes.
// The bot's token is the Worker secret TG_BOT_TOKEN and is nowhere else.

import { botUpdate, COMMANDS } from "./bot.js";

const LIVES_S = 10 * 60;

const TABLES = [
  "CREATE TABLE IF NOT EXISTS tg_login (code TEXT PRIMARY KEY, poll TEXT NOT NULL, made INTEGER NOT NULL, tg INTEGER, name TEXT, username TEXT)",
  "CREATE TABLE IF NOT EXISTS tg_session (token TEXT PRIMARY KEY, tg INTEGER NOT NULL, name TEXT NOT NULL, username TEXT NOT NULL, made INTEGER NOT NULL)",
];

function random() {
  const raw = new Uint8Array(24);
  crypto.getRandomValues(raw);
  return [...raw].map((b) => b.toString(16).padStart(2, "0")).join("");
}

export async function sha(text) {
  const out = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return [...new Uint8Array(out)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

async function telegram(env, method, body, send = fetch) {
  const res = await send(`https://api.telegram.org/bot${env.TG_BOT_TOKEN}/${method}`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify(body),
  });
  return res.json();
}

async function hook(db, env, update, now, send) {
  const message = update.message;
  if (message && message.chat && message.chat.type === "private") {
    const code = /^\/start ([0-9a-f]{48})$/.exec(message.text || "")?.[1];
    // anything but a sign-in link is the bot's other work (bot.js)
    if (!code) return botUpdate(env, update, now * 1000, send);
    const waiting = code && (await db.prepare("SELECT code FROM tg_login WHERE code = ? AND tg IS NULL AND made >= ?")
      .bind(code, now - LIVES_S).first());
    // callback data holds 64 bytes at most
    await telegram(env, "sendMessage", waiting
      ? {
          chat_id: message.chat.id,
          text: "Войти в KitsuStore?\n\nНажимайте, только если вы сами сейчас нажали «Войти» в магазине. Если ссылку вам кто-то прислал, не нажимайте.",
          reply_markup: { inline_keyboard: [[{ text: "Да, это я", callback_data: "in:" + code }]] },
        }
      : { chat_id: message.chat.id, text: "Это бот входа в KitsuStore. Откройте магазин: Настройки → Войти через Telegram." }, send);
    return;
  }
  const press = update.callback_query;
  if (press && !String(press.data || "").startsWith("in:")) return botUpdate(env, update, now * 1000, send);
  if (press && String(press.data || "").startsWith("in:")) {
    const who = press.from;
    const name = [who.first_name, who.last_name].filter(Boolean).join(" ").slice(0, 80);
    const took = await db.prepare("UPDATE tg_login SET tg = ?, name = ?, username = ? WHERE code = ? AND tg IS NULL AND made >= ?")
      .bind(who.id, name, who.username || "", press.data.slice(3), now - LIVES_S).run();
    const text = took.meta.changes ? "Готово. Вернитесь в KitsuStore." : "Ссылка устарела. Нажмите «Войти» в магазине ещё раз.";
    await telegram(env, "answerCallbackQuery", { callback_query_id: press.id, text }, send);
    if (press.message) {
      await telegram(env, "editMessageText", { chat_id: press.message.chat.id, message_id: press.message.message_id, text }, send);
    }
  }
}

/** [status, body] */
export async function handleTg(request, env, path, nowMs, isAdmin, send = fetch) {
  if (request.method !== "POST") return [405, { error: "post only" }];
  if (!env.TG_BOT_TOKEN) return [503, { error: "the bot is not set up yet" }];
  const db = env.AUTH_DB;  // a database of its own
  const now = Math.floor(nowMs / 1000);
  for (const table of TABLES) await db.prepare(table).run();
  const secret = await sha("hook:" + env.TG_BOT_TOKEN);

  if (path === "/tg/hook") {
    if (request.headers.get("x-telegram-bot-api-secret-token") !== secret) return [403, { error: "not telegram" }];
    const update = await request.json().catch(() => null);
    if (update) await hook(db, env, update, now, send);
    return [200, { ok: true }];
  }
  if (path === "/admin/tg/setup") {
    if (!isAdmin) return [403, { error: "only the owner" }];
    const set = await telegram(env, "setWebhook", {
      url: new URL("/tg/hook", request.url).href, secret_token: secret,
      allowed_updates: ["message", "callback_query"],
    }, send);
    await telegram(env, "setMyCommands", { commands: COMMANDS }, send);
    const me = await telegram(env, "getMe", {}, send);
    return [set.ok && me.ok ? 200 : 502, { ok: !!set.ok, bot: me.result?.username, said: set.description }];
  }

  const b = (await request.json().catch(() => null)) || {};
  if (path === "/tg/start") {
    await db.prepare("DELETE FROM tg_login WHERE made < ?").bind(now - LIVES_S).run();
    const open = await db.prepare("SELECT COUNT(*) AS n FROM tg_login").bind().first();
    if (open.n >= 500) return [429, { error: "too many sign-ins at once, try later" }];
    const me = await telegram(env, "getMe", {}, send);
    if (!me.ok) return [502, { error: "the bot does not answer" }];
    const code = random(), poll = random();
    await db.prepare("INSERT INTO tg_login (code, poll, made) VALUES (?, ?, ?)").bind(code, await sha(poll), now).run();
    return [200, { link: `https://t.me/${me.result.username}?start=${code}`, poll }];
  }
  if (path === "/tg/poll") {
    const hashed = await sha(String(b.poll || ""));
    const row = await db.prepare("SELECT tg, name, username FROM tg_login WHERE poll = ? AND made >= ?").bind(hashed, now - LIVES_S).first();
    if (!row) return [410, { error: "this sign-in is over" }];
    if (row.tg == null) return [200, { pending: true }];
    // collected once
    const gone = await db.prepare("DELETE FROM tg_login WHERE poll = ?").bind(hashed).run();
    if (!gone.meta.changes) return [410, { error: "this sign-in is over" }];
    const token = random();
    await db.prepare("INSERT INTO tg_session (token, tg, name, username, made) VALUES (?, ?, ?, ?, ?)")
      .bind(await sha(token), row.tg, row.name, row.username, now).run();
    return [200, { token, name: row.name, username: row.username }];
  }
  if (path === "/tg/logout") {
    await db.prepare("DELETE FROM tg_session WHERE token = ?").bind(await sha(String(b.token || ""))).run();
    return [200, { ok: true }];
  }
  return [404, { error: "not found" }];
}
