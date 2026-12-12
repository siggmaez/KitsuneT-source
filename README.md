# KitsuneT

> **KitsuneT is a modified version of [MargyT](https://github.com/narezany/MargyT) by @narezany. It is not made or released by them.** GPL-3.0 with the terms in [ADDITIONAL-TERMS.md](ADDITIONAL-TERMS.md). Parts of the patcher come from ttcuz by tremorttcuz, as marked in the files.

A TikTok mod for Android. It keeps TikTok's own package, `com.zhiliaoapp.musically`,
so it replaces the official app rather than sitting beside it: uninstall TikTok
first, then install this. arm64 only. No root.

Every feature lives on one screen: **Settings and privacy → KitsuneT**.
Every switch says what it does and what it does not reach.

## Signing in

If the sign-in code never arrives, the cause is almost always the region setting.
**Region spoofing is off by default** in this version, so the app sees your real
SIM and your code is sent through the right route. Keep it off while you sign in.
Once you are logged in you can turn it on in **Settings → KitsuneT → Region**.

## What it does

- **Region.** Changes the SIM country, carrier and MCC/MNC the app reads, for 24
  countries. Off by default; see above.
- **Colours.** Takes the palette from the phone's wallpaper (Android 12+), or a
  custom accent colour that recolours TikTok's pink and its shades.
- **Feed.** Hides advertisements from the feed.
- **Downloads.** Saves videos and pictures without the watermark, and lets you
  keep avatars, stickers and comments.
- **Sound.** Keeps a video's sound when its track was pulled for copyright.
- **Features.** Turns on TikTok's own features that are shipped but off for most accounts.
- **Streaks.** Optionally sends one sticker a day to keep a streak alive.
- **Badges.** Shows a mark after a name, read from `badges.json`.
- **Updates.** Offers new versions of the mod from `version.json`.
- **Plugins.** Installs DEX plugins. Plugins have full access to the app; see
  [docs/plugins.md](docs/plugins.md).
- **Diary.** Keeps a short log you can copy from the settings screen.

## Building

The apk is not in this repository. Bring your own:

1. Download the official TikTok apk: universal (not a bundle), arm64-v8a, nodpi.
2. Install a JDK and Python 3.
3. Run:

```powershell
python -m kitsunet path\to\tiktok.apk
```

On Linux or macOS, `./build.sh path/to/tiktok.apk` does the same.

Tests need no apk. CI runs them with:

```powershell
$mods = Get-ChildItem tests -Filter test_*.py | Where-Object { $_.Name -ne 'test_margyai.py' } | ForEach-Object { $_.BaseName }
$env:PYTHONPATH = 'tests'
python -m unittest @mods
```

`test_margyai.py` needs its server and is skipped.

## Before the first build

`version.json` and `badges.json` are the update feed and the badge list. Point
them at your own server, or remove the update URL, before you ship a build.

## Docs

- [docs/plugins.md](docs/plugins.md): writing plugins
- [docs/mtui.md](docs/mtui.md): the styles
- [FORK.md](FORK.md): how this fork is built and what the licence requires

## Authorship and licence

KitsuneT is based on the work of **@narezany**, and the original author's
notices are kept as the licence requires. It is GPL-3.0-or-later with the
additional terms in [ADDITIONAL-TERMS.md](ADDITIONAL-TERMS.md).
This build is modified and is not the original author's build.
