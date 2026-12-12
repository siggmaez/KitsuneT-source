# KitsuneT UI Studio

The interface editor of KitsuneT: change where TikTok's own elements sit, how big
they are, whether they show, and how they look, and see it in the real app.

## Audit (what was already there)

`ViewEditor` (from LotusTok, @saintcursed) already edits the real interface, not a
mock-up. It was built but held back (`EDITOR_READY = false`). What it does:

- **Pick** any view of any TikTok screen by touch, and walk to the view inside it
  or the one around it.
- **Move** it by dragging, with a **grid** that snaps (choice of grid sizes) and
  **guides** (centre and lines from the corners).
- **Scale**, **hide**, and paint the **text**, **background** and **icon** colours.
- **Reset element**, a list of everything changed, **reset all**, **undo/redo**.
- Shows the element's size and position in dp.
- Rules survive restarts and are applied again before each frame, because TikTok
  binds its views again for every video.

How an element is told apart: by its resource id where it has one, otherwise by
its class and place among its siblings, together with the same for the two views
above it. A rule therefore applies to every view that answers to it, e.g. the
like button of every video.

### How a change is applied, and why it is safe

Only drawing properties are changed: `translationX/Y`, `scaleX/Y`, `alpha`,
`rotation`, visibility, tints. TikTok's layout is never re-measured, so nothing
else on the screen moves and the feed is not slowed down. What a view had before
is kept on the view and given back when a rule goes.

## Element registry

The editor works on **any** view the touch can reach, so there is no fixed list
of supported elements. What can be changed depends on the property:

| Property | Status | Notes |
| --- | --- | --- |
| Position (X/Y) | supported | translation; the layout is not touched |
| Scale | supported | 0.3× to 3× |
| Opacity | supported (new) | 10% to 100% |
| Rotation | supported (new) | steps of 15° |
| Visibility | supported | |
| Text / background / icon colour | supported | where the view has one |
| Lock | supported (new) | a locked element is not moved by a drag |
| Width / height | **unsupported** | TikTok measures these itself; changing layout params breaks lists and pages |
| Margins / padding | **unsupported** | same reason |
| Icon size apart from scale | **unsupported** | use scale |
| Animations | **unsupported** | TikTok drives them from its own code |

TikTok's resource names are obfuscated (`bqx`, `i_a`, `k_2`, ...). The ones the
simplified feed already relies on for 47.2.41 are the For You tabs, the author's
avatar with its follow button, the sound line, the spinning record and the
caption. Each of them can be picked in the editor; confirming every one on a
device is still to do.

## What was added (phase 1)

- Opacity and rotation on every rule; a lock.
- Each rule remembers the screen (activity) it was made on; **Reset screen**.
- **Copy / paste style** (scale, opacity, rotation, visibility, colours).
- The `.ktlayout` file: **export**, **import**, **presets** kept on the phone.
- The editor's changes and presets travel with **Backup**.
- The editor is shown in the settings (Style → «Редактор интерфейса», beta).

## The .ktlayout format

```json
{
  "format": "ktlayout",
  "schema": 1,
  "mod": "KitsuneT",
  "version": "2.3.4",
  "screens": {
    "MainActivity": {
      "<element key>": {
        "lead": "<the views above it>",
        "l": "<label>",
        "dx": 0, "dy": -48,
        "s": 1.2, "a": 0.8, "r": 15,
        "h": false,
        "t": -1, "f": -16777216, "i": -1,
        "lk": true,
        "sc": "MainActivity"
      }
    }
  }
}
```

Distances are in pixels of the device the file was made on. Fields that are
at their default are left out.

## Not done yet, and why

- **A separate phone preview.** The editor works on the real screen instead: what
  you see is TikTok itself, so the preview cannot drift from the app.
- **Multi-select.** One element at a time for now.
- **Width, height, margins, padding, animations:** see the table.
- **Device check per screen.** Nothing here is claimed to work on a screen until
  it has been tried there.

## Next steps

1. ~~Try the For You feed on a device.~~ Done: works on a phone (KitsuneT 2.3.4,
   TikTok 47.2.41), reported by the owner on 2026-11-28.
2. Then the other screens one by one: Profile, Inbox, Comments, Search, and the rest.
3. Multi-select and copying a whole screen's changes.
