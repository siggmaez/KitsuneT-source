<div align="center">

<img src="icons/kitsunet/full.png" width="140" alt="KitsuneT">

# KitsuneT² · KitsuStore

**A modded TikTok for Android, its own app store, and the server behind both.**
Open source, GPL-3.0-or-later.

![platform](https://img.shields.io/badge/Android-arm64-8DD1B0?style=for-the-badge&logo=android&logoColor=white)
![store](https://img.shields.io/badge/KitsuStore-Android%20%2B%20PC-FF8A3D?style=for-the-badge)
![licence](https://img.shields.io/badge/licence-GPL--3.0--or--later-1a1a1d?style=for-the-badge)
![root](https://img.shields.io/badge/root-not%20needed-E8702B?style=for-the-badge)

[Website](https://kitsu-site.sonic-nurali.workers.dev) ·
[Download](https://kitsu-site.sonic-nurali.workers.dev/download.html) ·
[Catalog](https://kitsu-site.sonic-nurali.workers.dev/catalog.html) ·
[Plugins](docs/plugins.md) ·
[Fork notes](FORK.md)

</div>

---

## ✨ What is in this repository

| | Part | What it is |
| --- | --- | --- |
| 🦊 | **KitsuneT** | The mod. It keeps TikTok's own package, `com.zhiliaoapp.musically`, so it replaces the official app instead of sitting beside it. |
| 🛍️ | **KitsuStore** | The app store for the mod, its plugins and other apps. Android app in `store/app`, desktop app in `store/pc` (Rust and Tauri). |
| 🧩 | **Plugins** | `.mtp` files that add features to the mod. See [docs/plugins.md](docs/plugins.md). |
| ☁️ | **Server** | Cloudflare Worker in `server/cloudflare`: badges, accounts through a Telegram bot, reviews, the review queue. |
| 🌐 | **Site** | Static pages in `kitsu-site`. |
| 🩹 | **Patcher** | `.mpatch` files: updates that ship only the difference, rebuilt byte for byte. |

---

## 🦊 KitsuneT

arm64 only. No root. Uninstall the official app first, then install this one.
Every feature lives on one screen: **Settings and privacy → KitsuneT**, and every
switch says what it does and what it does not reach.

| | Feature | |
| --- | --- | --- |
| 🎨 | **Colours** | Palette from your wallpaper (Android 12+) or a custom accent that recolours the pink and its shades. |
| 🚫 | **Feed** | Hides advertisements from the feed. |
| 💾 | **Downloads** | Videos and pictures without the watermark; avatars, stickers and comments too. |
| 🔊 | **Sound** | Keeps the sound when a track was pulled for copyright. |
| 🔓 | **Features** | Turns on features that are shipped but off for most accounts. |
| 🔥 | **Streaks** | Optionally sends one sticker a day to keep a streak alive. |
| 🏅 | **Badges** | A mark after a name, read from `badges.json`. |
| 🌍 | **Region** | SIM country, carrier and MCC/MNC for 24 countries. Off by default. |
| 🧩 | **Plugins** | Installs DEX plugins. They have full access to the app. |
| 📓 | **Diary** | A short log you can copy from the settings screen. |

> [!TIP]
> If the sign-in code never arrives, the cause is almost always the region
> setting. Region spoofing is **off by default**; keep it off while you sign in
> and turn it on later in **Settings → KitsuneT → Region**.

---

## 🛍️ KitsuStore

One place for the mod, plugins and apps.

- 📱 **Android** and 🖥️ **PC** versions, with the same catalog.
- 🔐 Sign in with Telegram through the bot; reviews and ratings for each item.
- 📤 Anyone can submit a plugin or an app; an admin reviews it before it appears.
- 🩹 **Update by patch.** The store downloads only the difference and rebuilds the
  new file from the one you already have. A hash check guarantees the result is
  identical, or nothing is installed.
- 🧹 Removes an older install of the app before putting the new one in.

---

## 🧩 Plugins

A plugin is a `.mtp` file: a zip with `manifest.json`, `classes.dex` and an
optional `icon.png`.

```powershell
python -m kitsunet.plugin examples\hello -o hello.mtp
```

Examples live in [`examples/`](examples). The one in `examples/mybadge` lets you
pick a picture and shows it as a badge, only to you and without touching the server.
Full guide: [docs/plugins.md](docs/plugins.md). Styles: [docs/mtui.md](docs/mtui.md).

---

## 🔨 Building

The apk is **not** in this repository. Bring your own official one:
universal (not a bundle), arm64-v8a, nodpi.

```powershell
python -m kitsunet path\to\tiktok.apk
```

Linux and macOS: `./build.sh path/to/tiktok.apk`. You need a JDK and Python 3.

| Part | How |
| --- | --- |
| Android store | `store/build.sh` (Gradle, JDK 17 or newer) |
| PC store | `cd store/pc` then `cargo build --release` (Rust, Windows with WebView2); the program is `target/release/kitsustore-pc.exe` |
| Server | `cd server/cloudflare` then `npx wrangler deploy` |
| Tests | `node --test ./*.test.mjs` in `server/cloudflare`; `python -m unittest` for the mod, with `PYTHONPATH=tests` |

> [!IMPORTANT]
> `version.json` and `badges.json` are the update feed and the badge list. Point
> them at your own server, or remove the update URL, before you ship a build.
> Never commit keys, tokens or signing files.

---

## 📚 Docs

- [docs/plugins.md](docs/plugins.md): writing plugins
- [docs/mtui.md](docs/mtui.md): the styles
- [FORK.md](FORK.md): how this fork is built and what the licence requires
- [kitsu-site/MODS-FORMAT.md](kitsu-site/MODS-FORMAT.md): how a mod is listed in the catalog

---

## ⚖️ Authorship and licence

KitsuneT is based on the work of **@narezany**, and the original author's notices
are kept as the licence requires. It is GPL-3.0-or-later with the additional terms
in [ADDITIONAL-TERMS.md](ADDITIONAL-TERMS.md).

> **This build is modified and is not the original author's build.**

The names of the original project and its icon are not ours and are not used as
this build's name or face. TikTok is a trademark of its owner; this project is
not affiliated with it.

<div align="center">

🦊 Made with care by [siggmaez](https://github.com/siggmaez)

</div>
