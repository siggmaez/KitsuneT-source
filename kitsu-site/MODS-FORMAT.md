# data/mods.json: how to describe a mod

The «Моды» page reads this file. Add one object per mod to `mods`; the page needs no other change.
Push (or run `npx wrangler pages deploy kitsu-site`) and the page updates.

```json
{
  "mods": [
    {
      "id": "kitsunet",
      "name": "KitsuneT",
      "tagline": "Мод TikTok: без рекламы, со своим видом и значками",
      "platforms": ["Android"],
      "version": "2.4.0",
      "icon": "assets/mods/kitsunet.png",
      "about": "Первый абзац описания.\n\nВторой абзац, после пустой строки.",
      "features": ["Без рекламы", "Свои значки", "Плагины"],
      "screens": ["assets/mods/kitsunet-1.png", "assets/mods/kitsunet-2.png"],
      "note": "Короткое важное замечание (необязательно).",
      "links": [{ "title": "История изменений", "url": "https://github.com/siggmaez/KitsuneT-releases/releases" }]
    }
  ]
}
```

| field | required | meaning |
|---|---|---|
| `id` | yes | latin letters, digits, dashes; it is the page's address (`mods.html#kitsunet`) |
| `name` | yes | the title |
| `tagline` | no | one line under the title and on the card |
| `platforms` | no | small labels: `"Android"`, `"Windows"` |
| `version` | no | shown as a label |
| `icon` | no | picture, square, 256×256 or more; without it a letter is shown |
| `about` | no | text; a blank line starts a new paragraph |
| `features` | no | bullet list |
| `screens` | no | pictures, shown under the text |
| `note` | no | highlighted box |
| `links` | no | buttons; only `https://` addresses |

Put pictures in `assets/mods/`. Do not put files made from TikTok (the mod's apk or patch) on the site: the download button
leads to the store, and links go to your own releases.

`data/site.json` holds the two download links of the «Скачать» page (`links.store_android`, `links.store_pc`)
and the store versions it prints (`version.android`, `version.pc`).
