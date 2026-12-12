#!/usr/bin/env python3
"""Read what was sent to the bot, formatting and pictures included.

Telegram keeps formatting beside the text as a list of entities rather than in
the text, so plain `text` loses every bold word and every link. This walks the
entities and writes the message back out as markdown, and saves any photo so it
can be looked at.

    python3 tg.py            what is waiting, marked as read
    python3 tg.py keep       the same, without marking as read
"""
import html
import json
import os
import sys
import urllib.parse
import urllib.request

TOKEN = open(os.path.join(os.path.dirname(os.path.abspath(__file__)),
                          "tg.token")).read().strip()
API = "https://api.telegram.org/bot" + TOKEN
HERE = os.path.dirname(os.path.abspath(__file__))
SEEN = os.path.join(HERE, "tg.seen")


def call(method, **args):
    url = API + "/" + method
    if args:
        url += "?" + urllib.parse.urlencode(args)
    with urllib.request.urlopen(url, timeout=70) as answer:
        said = json.load(answer)
    if not said.get("ok"):
        raise SystemExit("telegram said: %s" % said)
    return said["result"]


MARKS = {
    "bold": ("**", "**"), "italic": ("_", "_"), "code": ("`", "`"),
    "pre": ("\n```\n", "\n```\n"), "strikethrough": ("~~", "~~"),
    "underline": ("__", "__"), "spoiler": ("||", "||"),
    "blockquote": ("> ", ""),
}


def written(text, entities):
    """The message as markdown: formatting lives in entities, not in the text."""
    if not text:
        return ""
    # utf-16 offsets, which is what telegram counts in
    units = text.encode("utf-16-le")
    marks = {}
    for one in entities or []:
        at, length = one["offset"] * 2, one["length"] * 2
        kind = one["type"]
        if kind == "text_link":
            open_with, close_with = "[", "](%s)" % one["url"]
        elif kind == "custom_emoji":
            continue
        else:
            open_with, close_with = MARKS.get(kind, ("", ""))
        marks.setdefault(at, []).append(open_with)
        marks.setdefault(at + length, []).insert(0, close_with)
    out = []
    for at in range(0, len(units) + 2, 2):
        for mark in marks.get(at, []):
            out.append(mark.encode("utf-16-le"))
        if at < len(units):
            out.append(units[at:at + 2])
    return b"".join(out).decode("utf-16-le")


def picture(message, where):
    """Save the biggest copy of any photo, and say where it landed."""
    sizes = message.get("photo") or []
    file_id = None
    if sizes:
        file_id = max(sizes, key=lambda s: s.get("file_size", 0))["file_id"]
    elif message.get("document", {}).get("mime_type", "").startswith("image/"):
        file_id = message["document"]["file_id"]
    if not file_id:
        return None
    told = call("getFile", file_id=file_id)
    path = told["file_path"]
    name = os.path.join(where, "tg-%s" % os.path.basename(path))
    with urllib.request.urlopen(
            "https://api.telegram.org/file/bot%s/%s" % (TOKEN, path), timeout=120) as answer:
        open(name, "wb").write(answer.read())
    return name


def main():
    keep = len(sys.argv) > 1 and sys.argv[1] == "keep"
    last = 0
    if os.path.exists(SEEN):
        last = int(open(SEEN).read().strip() or 0)

    updates = call("getUpdates", offset=last + 1, timeout=0, limit=50)
    if not updates:
        print("ничего нового")
        return

    for one in updates:
        last = max(last, one["update_id"])
        message = (one.get("message") or one.get("channel_post")
                   or one.get("edited_message") or {})
        if not message:
            continue
        who = message.get("from", {})
        print("=" * 60)
        print("от: %s %s  chat %s" % (who.get("first_name", ""),
                                      "@" + who.get("username", "") if who.get("username") else "",
                                      message.get("chat", {}).get("id")))
        forward = message.get("forward_origin") or {}
        if forward:
            name = (forward.get("chat") or forward.get("sender_user") or {})
            print("переслано из: %s" % (name.get("title") or name.get("first_name") or "?"))
        text = message.get("text") or message.get("caption") or ""
        entities = message.get("entities") or message.get("caption_entities") or []
        if text:
            print("-" * 60)
            print(written(text, entities))
        saved = picture(message, HERE)
        if saved:
            print("-" * 60)
            print("картинка: %s" % saved)

    if not keep:
        open(SEEN, "w").write(str(last))


if __name__ == "__main__":
    main()
