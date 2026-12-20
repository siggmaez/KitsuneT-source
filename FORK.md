# KitsuneT: fork notes

KitsuneT is based on the work of @narezany and is licensed GPL-3.0-or-later with
the additional terms in `ADDITIONAL-TERMS.md`:

- keep the author's section in the app's settings, with its links working;
- say in that section that this build is modified and not the author's;
- do not use the original project's names or icon as this build's own name and face.

`icons/kitsunet/` holds the KitsuneT icon source.

## GitHub Actions

- `tests` runs on every push. It needs no apk.
- `build apk` is run by hand: Actions → build apk → Run workflow, with a direct
  https link to a universal TikTok apk (type APK, arm64-v8a, nodpi, the version
  the mod targets). The apk is never committed.

Secrets (Settings → Secrets and variables → Actions), all optional but
recommended, otherwise the apk is signed with a debug key and the next update
will need an uninstall first:

| secret | what |
| --- | --- |
| `KEYSTORE_BASE64` | `base64 -w0 release.jks` |
| `KEYSTORE_PASSWORD` | keystore password |
| `KEY_ALIAS` | key alias |
| `KEY_PASSWORD` | key password |

Do not commit or publish the built apk here: it contains TikTok's proprietary code.

## Before the first build

`version.json` and `badges.json` are the update feed and the badge list. Change
them to your own, or the mod will offer updates from somewhere else.


## Prompt for an AI assistant

Paste this into an AI assistant that can read your repository (Claude Code,
Cursor, Copilot Chat or similar), then add what you want changed at the end.

````text
You are helping me work on my own fork of KitsuneT, a mod for an Android app
that is built by patching an apk.

How the project is laid out:
- `kitsunet/` is the Python builder. `python -m kitsunet <path-to-apk>` unpacks
  the base apk, injects the mod, patches the dex, recolours resources, signs and
  writes the result. Useful modules: `build.py` (the pipeline), `dexpatch.py`
  (adds call sites to the host app's dex), `accent.py` and `palette.py`
  (colours), `manifest.py` and `axml.py` (the Android manifest), `arsc.py`
  (resources), `plugin.py` (builds `.mtp` plugins), `delta.py` (update patches).
- `inject/java/` is the Java code that is compiled and added to the app: the
  settings screen, the features, badges, the plugin loader.
- `icons/` holds the icon sources, `branding/` the badge and app artwork.
- `version.json` and `badges.json` are the update feed and the badge list the
  app reads at start. `VERSION`, `VERSION-NAME` and `VERSION-LITE` are the
  version of the build.
- `tests/` has unit tests that need no apk: `PYTHONPATH=tests python -m unittest`.
- `store/` is the app store (Android in `store/app`, desktop in `store/pc`),
  `server/cloudflare` is the backend, `kitsu-site/` is the website.

What to keep in a fork:
- the original author's notices and the section in the settings screen with
  working links;
- a line there saying this build is modified and is not the author's;
- your own name and icon for the app, not the original project's.

How I work:
- Make small changes, one purpose per commit.
- After every change run the tests, and say which command you ran and what it printed.
- Do not guess names of classes or methods in the host app. Search the
  decompiled dex or the existing patches in `kitsunet/dexpatch.py` first, and
  tell me when something has to be checked on a real phone.
- When you add a setting, add its Russian and English text next to the existing ones.

What I want to change:
<describe it here>
````

Good first requests: change the app's name and icon, point `version.json` at your
own server, add a switch to the settings screen, add a hook for plugins.
