"use strict";
// The frame of every page, and the few things that come from the store's server. Text from the server
// is always put in as text, never as markup.

const SERVER = "https://kitsunet-badges.sonic-nurali.workers.dev";
const PAGES = [["index.html", "Главная"], ["mods.html", "Моды"], ["download.html", "Скачать"], ["catalog.html", "Каталог"], ["guide.html", "Инструкции"], ["about.html", "О проекте"]];

function h(tag, props, ...kids) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) {
    if (v === undefined || v === null || v === false) continue;
    if (k === "class") el.className = v;
    else if (k.startsWith("on")) el.addEventListener(k.slice(2), v);
    else el.setAttribute(k, v === true ? "" : v);
  }
  for (const kid of kids.flat()) if (kid !== undefined && kid !== null && kid !== false) el.append(kid.nodeType ? kid : String(kid));
  return el;
}

/** Only web links from the data files are followed. */
const safe = (url) => (/^https:\/\//i.test(String(url || "")) ? url : "#");

function frame() {
  const here = location.pathname.split("/").pop() || "index.html";
  document.querySelector("header.top")?.replaceChildren(h("div", { class: "wrap" },
    h("a", { class: "brand", href: "index.html" }, h("img", { src: "assets/favicon.png", alt: "" }), "KitsuSite"),
    h("nav", { class: "links" }, PAGES.map(([href, label]) => h("a", { href, class: href === here ? "on" : "" }, label)))));
  document.querySelector("footer")?.replaceChildren(h("div", { class: "wrap" },
    h("p", {}, "KitsuneT — изменённая версия MargyT, не от автора MargyT. Лицензия GPL-3.0 с дополнительными условиями автора. Исходный код: ",
      h("a", { href: "https://github.com/siggmaez/KitsuneT-source" }, "github.com/siggmaez/KitsuneT-source"), "."),
    h("p", {}, "Сайт не раздаёт файлы TikTok и не связан с TikTok.")));
}

async function ask(method, path, json) {
  try {
    const r = await fetch(SERVER + path, { method, ...(json ? { headers: { "content-type": "application/json" }, body: JSON.stringify(json) } : {}) });
    return await r.json();
  } catch {
    return { error: "offline" };
  }
}

async function site() {
  try { return await (await fetch("data/site.json", { cache: "no-cache" })).json(); } catch { return {}; }
}

const stars = (n) => "★".repeat(Math.round(n)) + "☆".repeat(5 - Math.round(n));
const size = (n) => (n >= 1048576 ? (n / 1048576).toFixed(1) + " МБ" : Math.max(1, Math.round(n / 1024)) + " КБ");

/** A card of the catalogue; [kind] is "plugin" or "app". */
function entry(kind, x, rating) {
  const name = x.name || x.id;
  const icon = kind === "app" ? h("img", { class: "ic", src: `${SERVER}/store/icon/${x.id}`, alt: "", loading: "lazy" })
    : h("div", { class: "ic letter" }, name[0].toUpperCase());
  const line = h("div", { class: "small dim" });
  if (rating) rating.then((r) => { if (r && r.count) line.replaceChildren(h("span", { class: "stars" }, stars(r.rating)), ` ${r.rating.toFixed(1)} · отзывов: ${r.count}`); });
  const tags = h("div", {}, h("span", { class: "tag" }, kind === "plugin" ? "Плагин" : "Приложение"),
    ...(x.platform ? [h("span", { class: "tag" }, x.platform === "pc" ? "ПК" : x.platform === "both" ? "ПК и Android" : "Android")] : []));
  const action = kind === "plugin"
    ? h("a", { class: "btn small", href: SERVER + x.url, download: "" }, "Скачать .mtp")
    : h("a", { class: "btn small", href: safe(x.repo) }, "Репозиторий и релизы");
  return h("div", { class: "card lift" }, icon, h("h3", {}, name),
    h("div", { class: "small dim" }, kind === "plugin" ? `${x.version || ""} · ${x.author || ""} · ${size(x.size || 0)}` : x.author || ""),
    tags, h("p", { class: "dim" }, x.about || ""), line, h("div", { class: "row" }, action));
}

const ratingOf = (app) => ask("POST", "/store/reviews", { app });

document.addEventListener("DOMContentLoaded", frame);
