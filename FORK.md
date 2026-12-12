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
