"use strict";
// KitsuStore for PC. Every piece of text from the server goes in as text (never as markup).

const SERVER = "https://kitsunet-badges.sonic-nurali.workers.dev";

// ---------------------------------------------------------------- words

const WORDS = {
  ru: {
    apps: "Приложения", plugins: "Плагины", publish: "Выложить", admin: "Админка", account: "Аккаунт", settings: "Настройки",
    search: "Поиск", nothing: "Пока ничего нет", loading: "Загрузка…", back: "← Назад", offline: "Нет связи с сервером",
    download: "Скачать", install: "Установить", open: "Открыть", folder: "Показать в папке", saved: "Сохранено: ",
    versions: "Версии", beta: "бета", repo: "Репозиторий", verified: "Проверенные", unverified: "Непроверенные",
    pluginsNote: "Плагины работают в KitsuneT на телефоне. Скачайте файл .mtp и откройте его на телефоне.",
    unverifiedWarn: "Непроверенные плагины ещё никто не смотрел. Ставьте только то, чему доверяете.",
    reviews: "Отзывы", yourReview: "Ваш отзыв", send: "Отправить", remove: "Удалить",
    signInToReview: "Войдите, чтобы оставить отзыв", signIn: "Войти через Telegram", signOut: "Выйти",
    signedAs: "Вы вошли как ", waiting: "Подтвердите вход в Telegram, жду…", signInHint: "Откроется бот в Telegram, нажмите там «Старт».",
    theme: "Тема", dark: "Тёмная", light: "Светлая", language: "Язык", showUnverified: "Показывать непроверенные плагины",
    about: "О программе", version: "Версия",
    pluginFile: "Плагин", pluginHelp: "Файл .mtp, до 1 МБ. Проверяется админом.", pickFile: "Выбрать файл",
    sentWaiting: "Отправлено, ждёт проверки", published: "Опубликовано",
    appFromRepo: "Приложение из репозитория",
    appFromRepoHelp: "Версии берутся из релизов репозитория. Новая версия не требует ничего здесь.",
    name: "Название", repoLink: "Ссылка на репозиторий", tagFormat: "Формат тега (X = цифры версии)",
    pkg: "Имя пакета Android (если нужно)", description: "Описание", pickIcon: "Выбрать иконку", otherIcon: "Другая иконка",
    forPlatform: "Для", both: "Оба", pc: "ПК", publishBtn: "Опубликовать", approve: "Одобрить", reject: "Отклонить",
    takeDown: "Убрать из магазина", nothingToReview: "Проверять нечего", waitingList: "Ждут проверки", inStore: "В магазине",
    pluginsQueue: "Плагины", linkApp: "Ссылка на приложение", linkAppHelp: "Приложение с сайта или из репозитория, которое проверит админ.",
    openLink: "Открыть ссылку", noReleases: "У репозитория нет подходящих релизов для Windows",
    adminOnly: "Только для админов",
    err: {
      offline: "Нет связи с сервером", "sign in first": "Сначала войдите через Telegram", "too often": "Слишком часто, попробуйте завтра",
      "this version is already here: raise the version": "Такая версия уже есть, поднимите номер",
      "this repository is already in the store": "Этот репозиторий уже есть в магазине",
      "a name and a repository link": "Нужны название и ссылка на репозиторий вида https://github.com/автор/проект",
      "the tag format, like vX.X.X": "Формат тега: буквы и X вместо цифр версии, например vX.X.X",
      "the package name, like com.example.app": "Имя пакета вида com.example.app или пусто",
      "a png or jpeg picture": "Нужна иконка (png или jpeg)",
      "this plugin belongs to someone else": "Этот плагин уже выложил другой человек",
      "the file did not arrive whole": "Файл дошёл не целиком, попробуйте ещё раз",
      "what was made is not the release": "Результат не совпал с релизом: патч не для этого файла или собран иначе",
      "this is not the file the patch is for": "Этот файл не подходит для патча",
      "the build's compressor is needed to make this file exactly": "Этот патч нельзя собрать на ПК: файл сжат другим сжатием",
      "no room to save": "Не удалось сохранить файл (нет места?)",
      "a name and an https link": "Нужны название и ссылка https://…",
      "only an admin": "Только для админов",
    },
    failed: "Не получилось: ",
    withPatch: "Обновить патчем", patchHelp: "Маленький файл вместо целой программы: нужен оригинал, с которого сделан патч.",
    needOriginal: "Нужен оригинал, с которого сделан патч (", pickOriginal: "Выбрать оригинал",
    wrongOriginal: "Этот файл не подходит для патча", making: "Собираю…",
    home: "Главная", free: "Бесплатно", seeAll: "Все", searchAll: "Поиск приложений и плагинов",
    heroTitle: "Всё для KitsuneT в одном месте", heroText: "Приложения для ПК, плагины для мода, отзывы и обновления.",
    newPlugins: "Свежие плагины", results: "Результаты поиска", system: "Как в системе", app1: "Приложение", plugin1: "Плагин",
  },
  en: {
    apps: "Apps", plugins: "Plugins", publish: "Publish", admin: "Admin", account: "Account", settings: "Settings",
    search: "Search", nothing: "Nothing here yet", loading: "Loading…", back: "← Back", offline: "No connection",
    download: "Download", install: "Install", open: "Open", folder: "Show in folder", saved: "Saved: ",
    versions: "Versions", beta: "beta", repo: "Repository", verified: "Reviewed", unverified: "Unreviewed",
    pluginsNote: "Plugins run in KitsuneT on the phone. Download the .mtp file and open it on the phone.",
    unverifiedWarn: "Nobody has looked at unreviewed plugins yet. Install only what you trust.",
    reviews: "Reviews", yourReview: "Your review", send: "Send", remove: "Delete",
    signInToReview: "Sign in to leave a review", signIn: "Sign in with Telegram", signOut: "Sign out",
    signedAs: "Signed in as ", waiting: "Confirm the sign-in in Telegram, waiting…", signInHint: "The bot opens in Telegram: press Start there.",
    theme: "Theme", dark: "Dark", light: "Light", language: "Language", showUnverified: "Show unreviewed plugins",
    about: "About", version: "Version",
    pluginFile: "Plugin", pluginHelp: "An .mtp file, up to 1 MB. An admin reviews it.", pickFile: "Pick a file",
    sentWaiting: "Sent, waiting for review", published: "Published",
    appFromRepo: "App from a repository",
    appFromRepoHelp: "Versions come from the repository's releases. A new version needs nothing here.",
    name: "Name", repoLink: "Repository link", tagFormat: "Tag format (X = version digits)",
    pkg: "Android package name (if needed)", description: "Description", pickIcon: "Pick an icon", otherIcon: "Another icon",
    forPlatform: "For", both: "Both", pc: "PC", publishBtn: "Publish", approve: "Approve", reject: "Reject",
    takeDown: "Take down", nothingToReview: "Nothing to review", waitingList: "Waiting for review", inStore: "In the store",
    pluginsQueue: "Plugins", linkApp: "Link to an app", linkAppHelp: "An app from a site or a repository, for an admin to review.",
    openLink: "Open the link", noReleases: "This repository has no release for Windows",
    adminOnly: "Admins only",
    err: {}, failed: "Failed: ",
    withPatch: "Update with a patch", patchHelp: "A small file instead of the whole program: it needs the original the patch was made from.",
    needOriginal: "The original the patch was made from is needed (", pickOriginal: "Pick the original",
    wrongOriginal: "This file does not fit the patch", making: "Making…",
    home: "Home", free: "Free", seeAll: "See all", searchAll: "Search apps and plugins",
    heroTitle: "Everything for KitsuneT in one place", heroText: "PC apps, plugins for the mod, reviews and updates.",
    newPlugins: "Fresh plugins", results: "Search results", system: "System", app1: "App", plugin1: "Plugin",
  },
};

let state = { view: "home", arg: null, lang: "ru", theme: "system", unverified: false, who: null, admin: false };
const w = (k) => (WORDS[state.lang] && WORDS[state.lang][k]) || WORDS.ru[k] || k;
const said = (e) => (WORDS[state.lang].err[e] || WORDS.ru.err[e]) || (w("failed") + e);

// ---------------------------------------------------------------- small helpers

function h(tag, props, ...kids) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) {
    if (v === undefined || v === null || v === false) continue;
    if (k === "class") el.className = v;
    else if (k.startsWith("on")) el.addEventListener(k.slice(2), v);
    else if (k === "value") el.value = v;
    else if (k === "checked" || k === "disabled") el[k] = !!v;
    else el.setAttribute(k, v === true ? "" : v);
  }
  for (const kid of kids.flat()) if (kid !== undefined && kid !== null && kid !== false) el.append(kid.nodeType ? kid : String(kid));
  return el;
}
const $main = () => document.getElementById("main");
const show = (...nodes) => { $main().replaceChildren(...nodes.flat()); };
const server = (m, p, j) => window.kitsu.server(m, p, j);
const size = (n) => (n >= 1048576 ? (n / 1048576).toFixed(1) + " MB" : n >= 1024 ? Math.round(n / 1024) + " KB" : n + " B");
const go = (view, arg) => { state.view = view; state.arg = arg ?? null; draw(); };

function field(label, input) { return h("label", { class: "field" }, h("span", {}, label), input); }

// ---------------------------------------------------------------- downloads

const bars = new Map();
window.kitsu.onProgress((p) => {
  const bar = bars.get(p.url);
  if (bar && p.total) bar.style.width = Math.min(100, (p.done / p.total) * 100) + "%";
});

/** A button that makes the new version from a patch and the original the person has. */
function patchButton(app, release, patch) {
  const box = h("div", {});
  const out = h("div", { class: "small dim" });
  const bar = h("i", {});
  bars.set(patch.url, bar);
  const name = `${app.name} ${release.version}`;
  const finish = (got) => out.replaceChildren(w("saved") + got.path + " ",
    h("button", { class: "link", onclick: () => window.kitsu.openPath(got.path) }, w("open")), " ",
    h("button", { class: "link", onclick: () => window.kitsu.showPath(got.path) }, w("folder")));
  const run = async (original) => {
    button.disabled = true;
    out.textContent = w("making");
    box.querySelector(".bar")?.remove();
    box.append(h("div", { class: "bar" }, bar));
    const got = await window.kitsu.updateWithPatch(patch.url, patch.sha256, patch.size, name, original);
    box.querySelector(".bar")?.remove();
    button.disabled = false;
    if (got.need) {
      out.replaceChildren(w("needOriginal") + size(got.need.size) + ") ",
        h("button", { class: "link", onclick: async () => { const f = await window.kitsu.pickOriginal(); if (f) run(f); } }, w("pickOriginal")));
    } else if (got.error) out.replaceChildren(h("span", { class: "err" }, said(got.error)));
    else finish(got);
  };
  const button = h("button", { class: "b alt", onclick: () => run(null), title: w("patchHelp") }, `${w("withPatch")} · ${size(patch.size)}`);
  box.append(button, out);
  return box;
}

/** A button that downloads a file and then offers to open it. */
function downloadButton({ url, name, sha256, size: bytes, label, run }) {
  const box = h("div", {});
  const out = h("div", { class: "small dim" });
  const bar = h("i", {});
  bars.set(url, bar);
  const button = h("button", { class: "b", onclick: async () => {
    button.disabled = true;
    out.textContent = w("loading");
    box.append(h("div", { class: "bar" }, bar));
    const got = await window.kitsu.download(url, name, sha256, bytes);
    box.querySelector(".bar")?.remove();
    button.disabled = false;
    if (got.error) { out.replaceChildren(h("span", { class: "err" }, said(got.error))); return; }
    out.replaceChildren(w("saved") + got.path + " ",
      run ? h("button", { class: "link", onclick: () => window.kitsu.openPath(got.path) }, w("open")) : null, " ",
      h("button", { class: "link", onclick: () => window.kitsu.showPath(got.path) }, w("folder")));
  } }, label || w("download"));
  box.append(button, out);
  return box;
}

// ---------------------------------------------------------------- apps

const iconUrl = (id) => `${SERVER}/store/icon/${id}`;

async function appsView() {
  show(h("h1", {}, w("apps")), h("p", { class: "dim" }, w("loading")));
  const data = await loadCatalog(true);
  if (data.error) return show(h("h1", {}, w("apps")), h("p", { class: "err" }, said(data.error)));
  show(h("h1", {}, w("apps")), data.apps.length ? h("div", { class: "tiles" }, data.apps.map((x) => tile("app", x))) : h("p", { class: "dim" }, w("nothing")));
}

async function appView(a) {
  const page = h("div", {}, h("button", { class: "link", onclick: () => go("apps") }, w("back")),
    h("div", { class: "row field" }, h("img", { class: "icon big", src: iconUrl(a.id) }),
      h("div", {}, h("h1", {}, a.name), h("div", { class: "dim" }, a.author))),
    h("p", {}, a.about || ""),
    h("button", { class: "link", onclick: () => window.kitsu.link(a.repo) }, w("repo") + ": " + a.repo));
  const versions = h("div", {}, h("p", { class: "dim" }, w("loading")));
  page.append(h("h2", {}, w("versions")), versions);
  show(page);
  const got = await window.kitsu.releases(a.repo, a.tag);
  if (got.error) versions.replaceChildren(h("p", { class: "err" }, said(got.error)));
  else if (!got.releases.length) versions.replaceChildren(h("p", { class: "dim" }, w("noReleases")));
  else versions.replaceChildren(...got.releases.map((r, i) => h("div", { class: "card field" },
    h("div", { class: "row" }, h("b", {}, r.version), r.beta ? h("span", { class: "tag" }, w("beta")) : null,
      r.url ? h("span", { class: "dim small" }, r.name + (r.size ? " · " + size(r.size) : "")) : null),
    r.notes ? h("div", { class: "notes" }, r.notes.slice(0, 1500)) : null,
    r.url ? h("div", { class: "field" }, downloadButton({ url: r.url, name: r.name, sha256: r.sha256, size: r.size,
      label: i === 0 ? w("install") : w("download"), run: true })) : null,
    ...(r.patches || []).map((p) => h("div", { class: "field" }, patchButton(a, r, p))))));
  page.append(await reviews("app-" + a.id));
}

// ---------------------------------------------------------------- reviews

async function reviews(app) {
  const box = h("div", {});
  let stars = 0;
  const draw1 = async () => {
    const got = await server("POST", "/store/reviews", { app });
    const head = w("reviews") + (got.count ? ` · ${got.rating.toFixed(1)} ★ (${got.count})` : "");
    const parts = [h("h2", {}, head)];
    if (got.error) parts.push(h("p", { class: "err" }, said(got.error)));
    const mine = h("div", { class: "card field" });
    if (!state.who) {
      mine.append(h("p", {}, w("signInToReview")), h("button", { class: "b", onclick: () => go("account") }, w("signIn")));
    } else {
      const star = h("div", { class: "stars" });
      const paint = () => star.replaceChildren(...[1, 2, 3, 4, 5].map((i) => h("button", { onclick: () => { stars = i; paint(); } }, i <= stars ? "★" : "☆")));
      paint();
      const text = h("textarea", { placeholder: w("yourReview"), maxlength: 1000 });
      const err = h("div", { class: "err" });
      mine.append(star, text, err, h("button", { class: "b", onclick: async () => {
        if (!stars) return;
        const r = await server("POST", "/store/review", { app, stars, text: text.value });
        if (r.error) err.textContent = said(r.error); else { stars = 0; draw1(); }
      } }, w("send")));
    }
    parts.push(mine);
    for (const r of got.reviews || []) {
      parts.push(h("div", { class: "card field" }, h("b", {}, r.name), " ", h("span", { class: "stars" }, "★".repeat(r.stars) + "☆".repeat(5 - r.stars)),
        r.text ? h("p", {}, r.text) : null,
        r.removable ? h("button", { class: "link", onclick: async () => { await server("POST", "/store/review/delete", { id: r.id }); draw1(); } }, w("remove")) : null));
    }
    box.replaceChildren(...parts);
  };
  await draw1();
  return box;
}

// ---------------------------------------------------------------- plugins

async function pluginsView() {
  const which = state.arg === "0" ? "0" : "1";
  show(h("h1", {}, w("plugins")), h("p", { class: "dim" }, w("loading")));
  const got = await server("GET", "/plugins?verified=" + which);
  const head = [h("h1", {}, w("plugins")), h("p", { class: "dim" }, w("pluginsNote"))];
  if (state.unverified) head.push(h("div", { class: "chips field" },
    h("button", { class: "chip" + (which === "1" ? " on" : ""), onclick: () => go("plugins", "1") }, w("verified")),
    h("button", { class: "chip" + (which === "0" ? " on" : ""), onclick: () => go("plugins", "0") }, w("unverified"))));
  if (which === "0") head.push(h("div", { class: "warn" }, w("unverifiedWarn")));
  if (got.error) return show(head, h("p", { class: "err" }, said(got.error)));
  const list = (got.plugins || []).filter((p) => p.url && String(p.sha256 || "").length === 64);
  show(head, list.length ? h("div", { class: "grid" }, list.map(pluginCard)) : h("p", { class: "dim" }, w("nothing")));
}

function pluginCard(p) {
  const url = p.url.startsWith("https://") ? p.url : SERVER + p.url;
  return h("div", { class: "card" },
    h("h3", {}, p.name || p.id), h("div", { class: "dim small" }, `${p.version || ""} · ${p.author || ""} · ${size(p.size || 0)}`),
    h("p", {}, p.about || ""),
    downloadButton({ url, name: (p.id || "plugin") + ".mtp", sha256: p.sha256, size: p.size }));
}

// ---------------------------------------------------------------- publishing

/** The picked picture as a 192 px png in base64: the middle square. */
function iconOf(dataUrl) {
  return new Promise((ok, bad) => {
    const img = new Image();
    img.onload = () => {
      const side = Math.min(img.width, img.height);
      const c = document.createElement("canvas");
      c.width = c.height = 192;
      c.getContext("2d").drawImage(img, (img.width - side) / 2, (img.height - side) / 2, side, side, 0, 0, 192, 192);
      ok(c.toDataURL("image/png"));
    };
    img.onerror = bad;
    img.src = dataUrl;
  });
}

function repoForm(admin, done) {
  let icon = null, platform = "pc";
  const name = h("input", { maxlength: 60 }), repo = h("input", { placeholder: "https://github.com/author/project" });
  const tag = h("input", { value: "vX.X.X" }), pkg = h("input", { placeholder: "com.example.app" });
  const about = h("textarea", { maxlength: 400 });
  const preview = h("img", { class: "icon" });
  preview.hidden = true;
  const result = h("div", {});
  const chips = h("div", { class: "chips" });
  const paint = () => chips.replaceChildren(...[["android", "Android"], ["pc", w("pc")], ["both", w("both")]].map(([k, label]) =>
    h("button", { class: "chip" + (platform === k ? " on" : ""), onclick: () => { platform = k; paint(); } }, label)));
  paint();
  const pick = h("button", { class: "b alt", onclick: async () => {
    const data = await window.kitsu.pickImage();
    if (!data) return;
    try { icon = await iconOf(data); preview.src = icon; preview.hidden = false; pick.textContent = w("otherIcon"); } catch { /* not a picture */ }
  } }, w("pickIcon"));
  const send = h("button", { class: "b", onclick: async () => {
    result.replaceChildren();
    if (name.value.trim().length < 2 || !repo.value.startsWith("https://") || !icon) { result.replaceChildren(h("div", { class: "err" }, said("a name and a repository link"))); return; }
    const r = await server("POST", "/store/repo-app", {
      name: name.value, about: about.value, repo: repo.value.trim(), tag: tag.value.trim() || "vX.X.X",
      pkg: pkg.value.trim(), icon: icon.split(",")[1], platform: admin ? platform : "pc" });
    if (r.error) result.replaceChildren(h("div", { class: "err" }, said(r.error)));
    else { result.replaceChildren(h("div", { class: "ok" }, r.published ? w("published") : w("sentWaiting"))); name.value = repo.value = pkg.value = about.value = ""; icon = null; preview.hidden = true; if (done) done(); }
  } }, admin ? w("publishBtn") : w("send"));
  return h("div", { class: "card field" }, h("h3", {}, w("appFromRepo")), h("p", { class: "dim small" }, w("appFromRepoHelp")),
    field(w("name"), name), field(w("repoLink"), repo), field(w("tagFormat"), tag), field(w("pkg"), pkg), field(w("description"), about),
    admin ? h("div", { class: "field" }, h("div", { class: "dim small" }, w("forPlatform")), chips) : null,
    h("div", { class: "row field" }, preview, pick), result, send);
}

function pluginForm() {
  const result = h("div", {});
  return h("div", { class: "card field" }, h("h3", {}, w("pluginFile")), h("p", { class: "dim small" }, w("pluginHelp")), result,
    h("button", { class: "b", onclick: async () => {
      const f = await window.kitsu.pickPlugin();
      if (!f) return;
      const r = f.error ? f : await window.kitsu.sendPlugin(f.bytes);
      result.replaceChildren(r.error ? h("div", { class: "err" }, said(r.error)) : h("div", { class: "ok" }, w("sentWaiting")));
    } }, w("pickFile")));
}

function linkForm() {
  const name = h("input", { maxlength: 60 }), link = h("input", { placeholder: "https://…" }), about = h("textarea", { maxlength: 400 });
  const result = h("div", {});
  return h("div", { class: "card field" }, h("h3", {}, w("linkApp")), h("p", { class: "dim small" }, w("linkAppHelp")),
    field(w("name"), name), field(w("linkApp"), link), field(w("description"), about), result,
    h("button", { class: "b", onclick: async () => {
      const r = await server("POST", "/store/app", { name: name.value, about: about.value, link: link.value.trim() });
      result.replaceChildren(r.error ? h("div", { class: "err" }, said(r.error)) : h("div", { class: "ok" }, w("sentWaiting")));
      if (!r.error) name.value = link.value = about.value = "";
    } }, w("send")));
}

function publishView() {
  if (!state.who) return show(h("h1", {}, w("publish")), h("p", {}, w("signInToReview")), h("button", { class: "b", onclick: () => go("account") }, w("signIn")));
  show(h("h1", {}, w("publish")), pluginForm(), repoForm(false), linkForm());
}

// ---------------------------------------------------------------- admin

const platformName = (p) => (p === "pc" ? w("pc") : p === "both" ? "Android + " + w("pc") : "Android");

async function adminView() {
  if (!state.admin) return show(h("h1", {}, w("admin")), h("p", { class: "err" }, w("adminOnly")));
  const queue = await server("POST", "/store/admin/queue", {});
  if (queue.error) return show(h("h1", {}, w("admin")), h("p", { class: "err" }, said(queue.error)));
  const decide = async (body) => { const r = await server("POST", "/store/admin/decide", body); if (r.error) alert(said(r.error)); adminView(); };
  const buttons = (body, ok = w("approve"), no = w("reject"), waiting = true) => h("div", { class: "row" },
    waiting ? h("button", { class: "b", onclick: () => decide({ ...body, ok: true }) }, ok) : null,
    h("button", { class: "b alt", onclick: () => decide({ ...body, ok: false }) }, no));
  const parts = [h("h1", {}, w("admin")), repoForm(true, adminView)];
  const repos = queue.repos || [], apps = queue.apps || [], plugins = queue.plugins || [];
  if (!repos.length && !apps.length && !plugins.length) parts.push(h("p", { class: "dim" }, w("nothingToReview")));
  if (plugins.length) parts.push(h("h2", {}, w("pluginsQueue")), ...plugins.map((p) => h("div", { class: "card field" },
    pluginCard({ ...p, sha256: p.sha256 }), buttons({ kind: "plugin", id: p.id, version: p.version }))));
  if (repos.length) parts.push(h("h2", {}, w("apps")), ...repos.map((r) => {
    const waiting = !r.verified;
    return h("div", { class: "card field" }, h("div", { class: "row" }, h("img", { class: "icon", src: iconUrl(r.id) }),
      h("div", {}, h("h3", {}, r.name + (waiting ? "" : "  ✓")), h("div", { class: "dim small" }, `${r.author} · ${platformName(r.platform)} · ${r.tag}${r.pkg ? " · " + r.pkg : ""}`))),
      r.about ? h("p", {}, r.about) : null,
      h("button", { class: "link", onclick: () => window.kitsu.link(r.repo) }, r.repo),
      h("div", { class: "field" }, buttons({ kind: "repoapp", id: r.id }, w("approve"), waiting ? w("reject") : w("takeDown"), waiting)));
  }));
  if (apps.length) parts.push(h("h2", {}, w("linkApp")), ...apps.map((a) => h("div", { class: "card field" },
    h("h3", {}, a.name), h("div", { class: "dim small" }, a.author), h("p", {}, a.about || ""),
    h("button", { class: "link", onclick: () => window.kitsu.link(a.link) }, a.link),
    h("div", { class: "field" }, buttons({ kind: "app", id: a.id })))));
  show(parts);
}

// ---------------------------------------------------------------- account and settings

async function refreshWho() {
  state.who = await window.kitsu.who();
  state.admin = false;
  if (state.who) {
    const me = await server("POST", "/store/me", {});
    if (me.error === "sign in first") { await window.kitsu.tgOut(); state.who = null; } else state.admin = !!me.admin;
  }
}

function accountView() {
  if (state.who) {
    return show(h("h1", {}, w("account")), h("div", { class: "card" },
      h("p", {}, w("signedAs"), h("b", {}, state.who.name || ""), state.who.username ? " (@" + state.who.username + ")" : ""),
      state.admin ? h("p", { class: "ok" }, w("admin")) : null,
      h("button", { class: "b alt", onclick: async () => { await window.kitsu.tgOut(); await refreshWho(); drawNav(); accountView(); } }, w("signOut"))));
  }
  const note = h("p", { class: "dim" }, w("signInHint"));
  const button = h("button", { class: "b", onclick: async () => {
    button.disabled = true;
    const start = await window.kitsu.tgStart();
    if (start.error) { note.replaceChildren(h("span", { class: "err" }, said(start.error))); button.disabled = false; return; }
    note.textContent = w("waiting");
    for (let i = 0; i < 100 && state.view === "account"; i++) {
      await new Promise((r) => setTimeout(r, 3000));
      const got = await window.kitsu.tgPoll(start.poll);
      if (got.error) { note.replaceChildren(h("span", { class: "err" }, said(got.error))); break; }
      if (got.name !== undefined) { await refreshWho(); drawNav(); accountView(); return; }
    }
    button.disabled = false;
  } }, w("signIn"));
  show(h("h1", {}, w("account")), h("div", { class: "card" }, button, note));
}

function settingsView() {
  const pick = (key, value) => async () => { await window.kitsu.setSettings({ [key]: value }); state[key === "language" ? "lang" : key] = value; applyTheme(); draw(); };
  const chips = (key, current, options) => h("div", { class: "chips" }, options.map(([v, label]) =>
    h("button", { class: "chip" + (current === v ? " on" : ""), onclick: pick(key, v) }, label)));
  show(h("h1", {}, w("settings")),
    h("div", { class: "switch" }, h("span", {}, w("language")), chips("language", state.lang, [["ru", "Русский"], ["en", "English"]])),
    h("div", { class: "switch" }, h("span", {}, w("theme")), chips("theme", state.theme, [["system", w("system")], ["light", w("light")], ["dark", w("dark")]])),
    h("div", { class: "switch" }, h("span", {}, w("showUnverified")),
      h("input", { type: "checkbox", checked: state.unverified, onchange: async (e) => { state.unverified = e.target.checked; await window.kitsu.setSettings({ unverified: state.unverified }); } })),
    h("h2", {}, w("about")), h("p", { class: "dim" }, w("version") + " 1.2.0 · KitsuStore for PC"),
    h("button", { class: "link", onclick: () => window.kitsu.link("https://github.com/siggmaez/KitsuneT") }, "github.com/siggmaez/KitsuneT"));
}

// ---------------------------------------------------------------- shell

function applyTheme() {
  const dark = state.theme === "dark" || (state.theme === "system" && matchMedia("(prefers-color-scheme: dark)").matches);
  document.documentElement.dataset.theme = dark ? "dark" : "light";
  document.documentElement.lang = state.lang;
}
matchMedia("(prefers-color-scheme: dark)").addEventListener("change", applyTheme);

// ---------------------------------------------------------------- the store's front

const ICONS = {
  home: "M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z",
  apps: "M4 8h4V4H4v4zm6 12h4v-4h-4v4zm-6 0h4v-4H4v4zm0-6h4v-4H4v4zm6 0h4v-4h-4v4zm6-10v4h4V4h-4zm-6 4h4V4h-4v4zm6 6h4v-4h-4v4zm0 6h4v-4h-4v4z",
  plugins: "M20.5 11H19V7c0-1.1-.9-2-2-2h-4V3.5C13 2.12 11.88 1 10.5 1S8 2.12 8 3.5V5H4c-1.1 0-1.99.9-1.99 2v3.8H3.5c1.49 0 2.7 1.21 2.7 2.7s-1.21 2.7-2.7 2.7H2V20c0 1.1.9 2 2 2h3.8v-1.5c0-1.49 1.21-2.7 2.7-2.7 1.49 0 2.7 1.21 2.7 2.7V22H17c1.1 0 2-.9 2-2v-4h1.5c1.38 0 2.5-1.12 2.5-2.5S21.88 11 20.5 11z",
  publish: "M9 16h6v-6h4l-7-7-7 7h4zm-4 2h14v2H5z",
  admin: "M12 1 3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4z",
  settings: "M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58a.49.49 0 0 0 .12-.61l-1.92-3.32a.488.488 0 0 0-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54a.484.484 0 0 0-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58a.49.49 0 0 0-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.01-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z",
  search: "M15.5 14h-.79l-.28-.27A6.471 6.471 0 0 0 16 9.5 6.5 6.5 0 1 0 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z",
};
function svg(name) {
  const ns = "http://www.w3.org/2000/svg";
  const el = document.createElementNS(ns, "svg");
  el.setAttribute("viewBox", "0 0 24 24");
  const path = document.createElementNS(ns, "path");
  path.setAttribute("d", ICONS[name]);
  el.append(path);
  return el;
}

/** The apps for PC and the reviewed plugins, read once and kept until asked for again. */
async function loadCatalog(fresh) {
  if (state.data && !fresh) return state.data;
  const [apps, plugins] = await Promise.all([server("GET", "/store/catalog?platform=pc"), server("GET", "/plugins?verified=1")]);
  if (apps.error && plugins.error) return { error: apps.error, apps: [], plugins: [] };
  state.data = {
    apps: apps.apps || [],
    plugins: (plugins.plugins || []).filter((p) => p.url && String(p.sha256 || "").length === 64),
  };
  return state.data;
}

const ratings = new Map();
/** Fills a line with the stars people gave an app (nothing if nobody has). */
async function ratingInto(line, app) {
  if (!ratings.has(app)) ratings.set(app, server("POST", "/store/reviews", { app }));
  const got = await ratings.get(app);
  if (got && got.count) line.replaceChildren(h("span", { class: "stars" }, "★"), ` ${got.rating.toFixed(1)} · ${got.count}`);
}

/** A tile like the store's shelves: a big picture, the name, what it is, the stars, the price. */
function tile(kind, item) {
  const letter = (item.name || item.id || "?")[0].toUpperCase();
  const picture = kind === "app" ? h("img", { class: "tile-icon", src: iconUrl(item.id) }) : h("div", { class: "tile-icon letter" }, letter);
  const line = h("div", { class: "tile-stars dim small" }, "\u00a0");
  if (kind === "app") ratingInto(line, "app-" + item.id);
  return h("button", { class: "tile", onclick: () => (kind === "app" ? go("app", item) : go("plugins")) },
    picture, h("div", { class: "tile-name" }, item.name || item.id),
    h("div", { class: "dim small" }, kind === "app" ? w("app1") : w("plugin1")), line, h("div", { class: "tile-price" }, w("free")));
}

/** A row like the "top free apps" list: a small picture, name and kind, a button. */
function row(kind, item) {
  const letter = (item.name || item.id || "?")[0].toUpperCase();
  return h("div", { class: "line" },
    kind === "app" ? h("img", { class: "icon", src: iconUrl(item.id) }) : h("div", { class: "icon letter" }, letter),
    h("div", { class: "grow" }, h("div", { class: "tile-name" }, item.name || item.id),
      h("div", { class: "dim small" }, kind === "app" ? (item.author || w("app1")) : `${item.version || ""} · ${item.author || ""}`)),
    h("button", { class: "b small-b", onclick: () => (kind === "app" ? go("app", item) : go("plugins")) }, w("open")));
}

function shelf(title, more, content) {
  return h("section", { class: "section" }, h("div", { class: "section-head" }, h("h2", {}, title),
    more ? h("button", { class: "link", onclick: more }, w("seeAll")) : null), content);
}

async function homeView() {
  const hero = h("div", { class: "hero" }, h("div", { class: "hero-text" }, h("h1", {}, w("heroTitle")), h("p", {}, w("heroText")),
    h("div", { class: "row" }, h("button", { class: "b", onclick: () => go("apps") }, w("apps")),
      h("button", { class: "b alt", onclick: () => go("plugins") }, w("plugins")))),
    h("img", { class: "hero-fox", src: "logo.png" }));
  show(hero, h("p", { class: "dim" }, w("loading")));
  const data = await loadCatalog(true);
  const parts = [hero];
  if (data.error) parts.push(h("p", { class: "err" }, said(data.error)));
  if (data.apps.length) parts.push(shelf(w("apps"), () => go("apps"), h("div", { class: "shelf" }, data.apps.map((a) => tile("app", a)))));
  if (data.plugins.length) {
    parts.push(shelf(w("plugins"), () => go("plugins"), h("div", { class: "shelf" }, data.plugins.map((p) => tile("plugin", p)))));
    parts.push(shelf(w("newPlugins"), null, h("div", { class: "lines" }, data.plugins.slice(0, 6).map((p) => row("plugin", p)))));
  }
  show(parts);
}

async function searchView() {
  const q = String(state.arg || "").trim().toLowerCase();
  const data = await loadCatalog(false);
  const has = (x) => `${x.name || ""} ${x.about || ""} ${x.author || ""} ${x.id || ""}`.toLowerCase().includes(q);
  const apps = data.apps.filter(has), plugins = data.plugins.filter(has);
  show(h("h1", {}, w("results")),
    apps.length ? shelf(w("apps"), null, h("div", { class: "tiles" }, apps.map((a) => tile("app", a)))) : null,
    plugins.length ? shelf(w("plugins"), null, h("div", { class: "tiles" }, plugins.map((p) => tile("plugin", p)))) : null,
    !apps.length && !plugins.length ? h("p", { class: "dim" }, w("nothing")) : null);
}

// ---------------------------------------------------------------- the frame: rail on the left, search on top

let searching = 0;

function drawNav() {
  const items = [["home", w("home")], ["apps", w("apps")], ["plugins", w("plugins")], ["publish", w("publish")]];
  if (state.admin) items.push(["admin", w("admin")]);
  const item = (k, label) => h("button", { class: "rail-item" + (state.view === k || (k === "apps" && state.view === "app") ? " on" : ""), onclick: () => go(k) },
    h("span", { class: "pill" }, svg(k)), h("span", { class: "rail-label" }, label));
  document.getElementById("nav").replaceChildren(
    h("div", { class: "rail-top" }, ...items.map(([k, label]) => item(k, label))),
    h("div", { class: "rail-bottom" }, item("settings", w("settings"))));

  const input = h("input", { id: "q", placeholder: w("searchAll"), value: state.view === "search" ? String(state.arg || "") : "",
    oninput: (e) => {
      clearTimeout(searching);
      const text = e.target.value;
      searching = setTimeout(() => { if (text.trim()) { state.view = "search"; state.arg = text; draw(true); } else go("home"); }, 250);
    } });
  const initial = state.who ? (state.who.name || "?")[0].toUpperCase() : null;
  document.getElementById("top").replaceChildren(
    h("div", { class: "brand" }, h("img", { src: "logo.png", width: 28, height: 28 }), h("span", {}, "KitsuStore")),
    h("div", { class: "search" }, svg("search"), input),
    h("button", { class: "avatar" + (state.view === "account" ? " on" : ""), title: state.who ? state.who.name : w("signIn"), onclick: () => go("account") },
      initial || h("span", { class: "dim" }, "☺")));
}

function draw(keepSearch) {
  if (keepSearch) {
    // the typed text stays where it is: only the rail and the page change
    const typed = document.getElementById("q");
    const value = typed ? typed.value : "";
    drawNav();
    const again = document.getElementById("q");
    again.value = value;
    again.focus();
  } else drawNav();
  const v = state.view;
  if (v === "home") homeView();
  else if (v === "search") searchView();
  else if (v === "apps") appsView();
  else if (v === "app") appView(state.arg);
  else if (v === "plugins") pluginsView();
  else if (v === "publish") publishView();
  else if (v === "admin") adminView();
  else if (v === "account") accountView();
  else settingsView();
  document.getElementById("main").scrollTop = 0;
}

(async () => {
  const s = await window.kitsu.settings();
  state.lang = s.language || (navigator.language.startsWith("ru") ? "ru" : "en");
  state.theme = s.theme || "system";
  state.unverified = !!s.unverified;
  applyTheme();
  draw();
  await refreshWho();
  drawNav();
})();
