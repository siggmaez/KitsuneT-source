// What the Telegram bot does besides signing people in (the sign-in is tg.js).
//
//   /settings   the account: notifications on or off, subscriptions, the plugins one has sent,
//               signing out of every device the store is open on
//   /subscribe  pick plugins and apps; the bot writes when a new version comes out
//   a .mtp file sent to the bot is a plugin sent for review, the same as from the store
//
// Telegram says who writes (the numeric id), so nothing here needs a token. New versions are looked for
// by notifyUpdates(), which the Worker runs on a schedule (wrangler.toml).

import { handlePlugins } from "./plugins.js";

const TABLES = [
  "CREATE TABLE IF NOT EXISTS bot_user (tg INTEGER PRIMARY KEY, notify INTEGER NOT NULL DEFAULT 1)",
  // key: "p:<plugin id>" or "a:<app id>"; seen: the version the person has been told about ("" = not looked at yet)
  "CREATE TABLE IF NOT EXISTS bot_sub (tg INTEGER NOT NULL, key TEXT NOT NULL, seen TEXT NOT NULL, PRIMARY KEY (tg, key))",
];

export const COMMANDS = [
  { command: "settings", description: "Настройки аккаунта" },
  { command: "subscribe", description: "Подписка на обновления" },
  { command: "help", description: "Что умеет бот" },
];

const MOST_FILE = 1024 * 1024;
const MOST_APPS_PER_RUN = 25;

async function sha256(text) {
  const out = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return [...new Uint8Array(out)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

async function api(env, method, body, send) {
  const res = await send(`https://api.telegram.org/bot${env.TG_BOT_TOKEN}/${method}`, {
    method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify(body),
  });
  return res.json();
}

/** "vX.X.X" -> a regex whose first group is the version (the same rule as in the stores). */
export function tagRegex(format) {
  const text = String(format || "vX.X.X");
  let out = "^";
  for (let i = 0; i < text.length;) {
    if (text[i] === "X") {
      let j = i + 1;
      while (j + 1 < text.length && text[j] === "." && text[j + 1] === "X") j += 2;
      out += "(\\d+(?:\\.\\d+)*)";
      i = j;
    } else {
      out += text[i].replace(/[.*+?^${}()|[\]\\/-]/g, "\\$&");
      i++;
    }
  }
  return new RegExp(out + "$");
}

export function compare(a, b) {
  const x = String(a).split(/[.\-]/).map((s) => parseInt(s, 10) || 0);
  const y = String(b).split(/[.\-]/).map((s) => parseInt(s, 10) || 0);
  for (let i = 0; i < Math.max(x.length, y.length); i++) {
    const d = (x[i] || 0) - (y[i] || 0);
    if (d) return d < 0 ? -1 : 1;
  }
  return 0;
}

/** The newest version a repository's releases feed names, among tags of the given format; "" if none. */
export function newestInFeed(atom, format) {
  const tag = tagRegex(format);
  let best = "";
  for (const m of String(atom).matchAll(/releases\/tag\/([^"<\s]+)/g)) {
    let name;
    try { name = decodeURIComponent(m[1]); } catch { continue; }
    const v = tag.exec(name)?.[1];
    if (v && (!best || compare(v, best) > 0)) best = v;
  }
  return best;
}

// ---------------------------------------------------------------- what can be subscribed to

async function offers(env) {
  const out = [];
  const seen = new Set();
  const { results: versions } = await env.DB.prepare(
    "SELECT id, version, name FROM plugin_versions WHERE verified = 1 ORDER BY at DESC").bind().all();
  for (const p of versions || []) {
    if (seen.has(p.id) || p.id.length > 58) continue; // a button's data holds 64 bytes
    seen.add(p.id);
    out.push({ key: "p:" + p.id, title: "🧩 " + p.name, version: p.version });
  }
  const { results: apps } = await env.AUTH_DB.prepare(
    "SELECT id, name, repo, tag FROM store_repo_app WHERE verified = 1 ORDER BY at").bind().all().catch(() => ({ results: [] }));
  for (const a of apps || []) out.push({ key: "a:" + a.id, title: "📦 " + a.name, repo: a.repo, tag: a.tag });
  return out;
}

// ---------------------------------------------------------------- the screens

const say = (env, send, chat, text, markup) =>
  api(env, "sendMessage", { chat_id: chat, text, ...(markup ? { reply_markup: markup } : {}) }, send);
const redo = (env, send, press, text, markup) =>
  api(env, "editMessageText", { chat_id: press.message.chat.id, message_id: press.message.message_id, text,
    ...(markup ? { reply_markup: markup } : {}) }, send);

async function user(env, tg) {
  await env.AUTH_DB.prepare("INSERT OR IGNORE INTO bot_user (tg, notify) VALUES (?, 1)").bind(tg).run();
  return env.AUTH_DB.prepare("SELECT notify FROM bot_user WHERE tg = ?").bind(tg).first();
}

async function settingsScreen(env, who) {
  const me = await user(env, who.id);
  const subs = await env.AUTH_DB.prepare("SELECT COUNT(*) AS n FROM bot_sub WHERE tg = ?").bind(who.id).first();
  const devices = await env.AUTH_DB.prepare("SELECT COUNT(*) AS n FROM tg_session WHERE tg = ?").bind(who.id).first()
    .catch(() => ({ n: 0 }));
  const name = [who.first_name, who.last_name].filter(Boolean).join(" ");
  return {
    text: `Аккаунт: ${name}${who.username ? " (@" + who.username + ")" : ""}\n`
      + `Уведомления об обновлениях: ${me.notify ? "включены" : "выключены"}\n`
      + `Подписок: ${subs.n}\nУстройств, где вы вошли в магазин: ${devices.n}`,
    markup: { inline_keyboard: [
      [{ text: me.notify ? "🔕 Выключить уведомления" : "🔔 Включить уведомления", callback_data: "n" }],
      [{ text: "📋 Мои подписки", callback_data: "l" }, { text: "🧩 Мои плагины", callback_data: "m" }],
      [{ text: "🚪 Выйти на всех устройствах", callback_data: "o" }],
    ] },
  };
}

async function subscribeScreen(env, tg) {
  const all = await offers(env);
  const { results } = await env.AUTH_DB.prepare("SELECT key FROM bot_sub WHERE tg = ?").bind(tg).all();
  const mine = new Set((results || []).map((r) => r.key));
  if (!all.length) return { text: "Пока подписываться не на что.", markup: null };
  return {
    text: "Нажмите на плагин или приложение, чтобы подписаться или отписаться. Когда выйдет новая версия, я напишу.",
    markup: { inline_keyboard: all.slice(0, 90).map((o) => [{ text: (mine.has(o.key) ? "✅ " : "➕ ") + o.title, callback_data: "t:" + o.key }]) },
  };
}

const HELP = "Я бот KitsuStore.\n\n"
  + "/settings: настройки аккаунта\n/subscribe: подписка на обновления плагинов и приложений\n\n"
  + "Пришлите мне файл .mtp, и я отправлю плагин на проверку (до 1 МБ).\n"
  + "Чтобы войти в магазин, нажмите «Войти через Telegram» в самом магазине.";

const UPLOAD_ERRORS = {
  "too often": "Слишком часто, попробуйте завтра.",
  "this plugin belongs to someone else": "Этот плагин уже выложил другой человек.",
  "this version is already here: raise the version": "Такая версия уже есть. Поднимите номер версии в manifest.json.",
  "the file is empty or too big": "Файл пустой или больше 1 МБ.",
  "not a plugin file": "Это не файл плагина.",
};

async function upload(env, message, nowMs, send) {
  const doc = message.document;
  if (!/\.mtp$/i.test(doc.file_name || "")) return say(env, send, message.chat.id, "Принимаю только файлы .mtp (плагины).");
  if ((doc.file_size || 0) > MOST_FILE) return say(env, send, message.chat.id, "Файл больше 1 МБ.");
  const info = await api(env, "getFile", { file_id: doc.file_id }, send);
  if (!info.ok || !info.result?.file_path) return say(env, send, message.chat.id, "Не получилось скачать файл от Telegram.");
  const got = await send(`https://api.telegram.org/file/bot${env.TG_BOT_TOKEN}/${info.result.file_path}`, {});
  const bytes = new Uint8Array(await got.arrayBuffer());
  // plugins.js knows a sender by a "device": here that is the Telegram account, as in the store
  const device = (await sha256("tg:" + message.from.id)).slice(0, 32);
  const answer = await handlePlugins(new Request("https://store.invalid/plugins", {
    method: "POST", headers: { "x-kitsunet-device": device, "content-length": String(bytes.byteLength) }, body: bytes,
  }), env, "/plugins", nowMs);
  const said = await answer.json();
  if (said.error) return say(env, send, message.chat.id, UPLOAD_ERRORS[said.error] || "Не получилось: " + said.error);
  return say(env, send, message.chat.id,
    `Принято: ${said.id} ${said.version}. Плагин ждёт проверки админом, после неё он появится в магазине.`);
}

/** A private message that is not a sign-in code. */
async function onMessage(env, message, nowMs, send) {
  const chat = message.chat.id;
  await user(env, message.from.id);
  if (message.document) return upload(env, message, nowMs, send);
  const command = /^\/(\w+)/.exec(message.text || "")?.[1]?.toLowerCase();
  if (command === "settings") {
    const s = await settingsScreen(env, message.from);
    return say(env, send, chat, s.text, s.markup);
  }
  if (command === "subscribe") {
    const s = await subscribeScreen(env, message.from.id);
    return say(env, send, chat, s.text, s.markup);
  }
  return say(env, send, chat, HELP);
}

async function onPress(env, press, send) {
  const tg = press.from.id;
  const data = String(press.data || "");
  const answered = (text) => api(env, "answerCallbackQuery", { callback_query_id: press.id, ...(text ? { text } : {}) }, send);
  if (!press.message) return answered();
  await user(env, tg);
  const screen = async (s) => { await redo(env, send, press, s.text, s.markup); await answered(); };

  if (data === "n") {
    await env.AUTH_DB.prepare("UPDATE bot_user SET notify = 1 - notify WHERE tg = ?").bind(tg).run();
    return screen(await settingsScreen(env, press.from));
  }
  if (data === "s") return screen(await settingsScreen(env, press.from));
  if (data === "l") {
    const { results } = await env.AUTH_DB.prepare("SELECT key FROM bot_sub WHERE tg = ?").bind(tg).all();
    const all = await offers(env);
    const names = (results || []).map((r) => all.find((o) => o.key === r.key)?.title).filter(Boolean);
    return screen({
      text: names.length ? "Вы подписаны на:\n" + names.join("\n") : "Подписок нет. Команда /subscribe.",
      markup: { inline_keyboard: [
        ...(names.length ? [[{ text: "Отписаться от всего", callback_data: "x" }]] : []),
        [{ text: "← Назад", callback_data: "s" }],
      ] },
    });
  }
  if (data === "x") {
    await env.AUTH_DB.prepare("DELETE FROM bot_sub WHERE tg = ?").bind(tg).run();
    return screen(await settingsScreen(env, press.from));
  }
  if (data === "m") {
    const device = await sha256((await sha256("tg:" + tg)).slice(0, 32));
    const { results } = await env.DB.prepare(
      "SELECT v.id, v.version, v.verified FROM plugin_versions v JOIN plugins p ON p.id = v.id WHERE p.owner = ? ORDER BY v.at DESC LIMIT 20")
      .bind(device).all();
    const lines = (results || []).map((r) => `${r.verified ? "✅" : "⏳"} ${r.id} ${r.version}`);
    return screen({
      text: lines.length ? "Ваши плагины:\n" + lines.join("\n") + "\n\n✅ проверен, ⏳ ждёт проверки" : "Вы ещё не выкладывали плагины. Пришлите мне файл .mtp.",
      markup: { inline_keyboard: [[{ text: "← Назад", callback_data: "s" }]] },
    });
  }
  if (data === "o") {
    return screen({ text: "Выйти из магазина на всех устройствах? Входить придётся заново.",
      markup: { inline_keyboard: [[{ text: "Да, выйти везде", callback_data: "oy" }, { text: "Нет", callback_data: "s" }]] } });
  }
  if (data === "oy") {
    await env.AUTH_DB.prepare("DELETE FROM tg_session WHERE tg = ?").bind(tg).run();
    return screen(await settingsScreen(env, press.from));
  }
  if (data.startsWith("t:")) {
    const key = data.slice(2);
    const offer = (await offers(env)).find((o) => o.key === key);
    if (!offer) return answered("Этого больше нет");
    const had = await env.AUTH_DB.prepare("DELETE FROM bot_sub WHERE tg = ? AND key = ?").bind(tg, key).run();
    // from now on only newer versions count: a plugin's current one is known, an app's is looked up on the next run
    if (!had.meta.changes) await env.AUTH_DB.prepare("INSERT INTO bot_sub (tg, key, seen) VALUES (?, ?, ?)")
      .bind(tg, key, offer.version || "").run();
    const now = await subscribeScreen(env, tg);
    await redo(env, send, press, now.text, now.markup);
    return answered(had.meta.changes ? "Отписался" : "Подписал");
  }
  return answered();
}

/** Everything the bot does that is not a sign-in. */
export async function botUpdate(env, update, nowMs, send = fetch) {
  for (const table of TABLES) await env.AUTH_DB.prepare(table).run();
  if (update.message?.chat?.type === "private" && update.message.from) return onMessage(env, update.message, nowMs, send);
  if (update.callback_query) return onPress(env, update.callback_query, send);
}

// ---------------------------------------------------------------- new versions

/** Looks for new versions of what people subscribed to and tells them. Run on a schedule. */
export async function notifyUpdates(env, nowMs, send = fetch) {
  if (!env.TG_BOT_TOKEN) return 0;
  for (const table of TABLES) await env.AUTH_DB.prepare(table).run();
  const { results: keys } = await env.AUTH_DB.prepare("SELECT DISTINCT key FROM bot_sub").bind().all();
  const all = await offers(env);
  let told = 0, looked = 0;
  for (const { key } of keys || []) {
    const offer = all.find((o) => o.key === key);
    if (!offer) continue;
    let version = offer.version || "";
    if (key.startsWith("a:")) {
      if (looked++ >= MOST_APPS_PER_RUN) continue;
      try {
        const feed = await send(offer.repo + "/releases.atom", { headers: { "user-agent": "KitsuStore-bot" } });
        version = feed.ok ? newestInFeed(await feed.text(), offer.tag) : "";
      } catch { version = ""; }
    }
    if (!version) continue;
    const { results: people } = await env.AUTH_DB.prepare(
      "SELECT s.tg, s.seen, COALESCE(u.notify, 1) AS notify FROM bot_sub s LEFT JOIN bot_user u ON u.tg = s.tg WHERE s.key = ?")
      .bind(key).all();
    for (const p of people || []) {
      if (p.seen && compare(version, p.seen) <= 0) continue;
      if (p.seen && p.notify) {
        const what = key.startsWith("p:") ? "плагина" : "приложения";
        const text = `🆕 Новая версия ${what} ${offer.title.slice(2)}: ${version}`
          + (key.startsWith("a:") ? `\n${offer.repo}/releases` : "\nОткройте «Плагины» в KitsuStore.");
        await say(env, send, p.tg, text);
        told++;
      }
      await env.AUTH_DB.prepare("UPDATE bot_sub SET seen = ? WHERE tg = ? AND key = ?").bind(version, p.tg, key).run();
    }
  }
  return told;
}
