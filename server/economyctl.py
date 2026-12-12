"""KitsuneT's coins and gifts on the Cloudflare Worker, for the owner.

    python server/economyctl.py seed                        make the gift kinds, with their pictures
    python server/economyctl.py kinds                       the kinds and how many are made
    python server/economyctl.py toggle <kind> on|off        put a kind on sale or take it off
    python server/economyctl.py adjust <uid> <+/-coins> [note]
    python server/economyctl.py give <kind> <uid> [caption] hand a numbered gift to somebody
    python server/economyctl.py code coins=100 presents=fox_tail,fox_mask badges=x uses=1 count=3 [note=...]
    python server/economyctl.py codeoff <CODE>              switch a code off
    python server/economyctl.py offer <badge id> <price>    sell a badge for coins
    python server/economyctl.py offers                      what the shop sells now

The owner's key is read from ~/.kitsunet-admin-key (the Worker's ADMIN_KEY secret); it never goes
into the repository.
"""
import base64
import json
import os
import sys
import urllib.error
import urllib.request

BASE = "https://kitsunet-badges.sonic-nurali.workers.dev"
HERE = os.path.dirname(os.path.abspath(__file__))
ART = os.path.join(HERE, "..", "icons", "gifts")

# id, Russian name, English name, colour, how many exist (0: no limit), price in coins, collectible
KINDS = [
    ("fox_card", "Лисье сердечко", "Fox heart", "D93B2B", 0, 50, False),
    ("fox_onigiri", "Онигири", "Onigiri", "FFF1E2", 0, 40, False),
    ("fox_lantern", "Бумажный фонарик", "Paper lantern", "D93B2B", 500, 120, True),
    ("fox_tail", "Лисий хвост", "Fox tail", "FF8A3D", 300, 200, True),
    ("fox_mask", "Маска кицунэ", "Kitsune mask", "FFF1E2", 150, 400, True),
    ("fox_torii", "Тории", "Torii gate", "D93B2B", 100, 600, True),
    ("fox_orb", "Лисий огонь", "Fox fire", "5EE0D0", 60, 800, True),
    ("fox_crown", "Корона", "Crown", "FFC83D", 25, 1500, True),
    ("fox_nine", "Девятихвостая", "Nine-tailed fox", "FF8A3D", 9, 3000, True),
]


def key():
    with open(os.path.join(os.path.expanduser("~"), ".kitsunet-admin-key"), encoding="utf-8") as handle:
        return handle.read().strip()


def call(method, path, body=None, admin=True):
    headers = {"user-agent": "KitsuneT-economyctl", "content-type": "application/json"}
    if admin:
        headers["x-admin-key"] = key()
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(BASE + path, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return r.status, json.loads(r.read() or b"{}")
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read() or b"{}")
        except ValueError:
            return e.code, {}


def seed():
    for kid, ru, en, colour, total, price, collectible in KINDS:
        with open(os.path.join(ART, kid + ".png"), "rb") as handle:
            png = base64.b64encode(handle.read()).decode()
        status, out = call("POST", "/admin/present/kind", {
            "id": kid, "title": en, "title_ru": ru, "title_uk": ru, "colour": colour, "total": total, "price": price,
            "collectible": collectible, "png_b64": png,
        })
        print(f"{kid:12} {status} {out}")


def kinds():
    status, out = call("GET", "/presents/kinds", admin=False)
    for k in out.get("kinds", []):
        left = "no limit" if k["left"] < 0 else f"{k['left']} left"
        print(f"{k['id']:12} {k['title_ru']:20} {k['price']:5} coins  made {k['made']:4}  {left}  {'on sale' if k['live'] else 'off'}")


def fields(args):
    out = {}
    for a in args:
        k, _, v = a.partition("=")
        out[k] = v
    return out


def main(args):
    if not args or args[0] in ("-h", "--help", "help"):
        print(__doc__)
        return
    what = args[0]
    if what == "seed":
        seed()
    elif what == "kinds":
        kinds()
    elif what == "toggle":
        print(call("POST", "/admin/present/toggle", {"id": args[1], "live": args[2] == "on"}))
    elif what == "adjust":
        print(call("POST", "/admin/coins/adjust", {"uid": args[1], "delta": int(args[2]), "note": " ".join(args[3:])}))
    elif what == "give":
        print(call("POST", "/admin/present/give", {"kind": args[1], "to": args[2], "caption": " ".join(args[3:])}))
    elif what == "code":
        f = fields(args[1:])
        body = {"coins": int(f.get("coins", 0)), "uses": int(f.get("uses", 1)), "count": int(f.get("count", 1)), "note": f.get("note", "")}
        body["presents"] = [x for x in f.get("presents", "").split(",") if x]
        body["badges"] = [x for x in f.get("badges", "").split(",") if x]
        status, out = call("POST", "/admin/gift/make", body)
        print(status)
        for code in out.get("codes", []):
            print(code)
        if not out.get("codes"):
            print(out)
    elif what == "codeoff":
        print(call("POST", "/admin/gift/toggle", {"code": args[1], "off": True}))
    elif what == "offer":
        print(call("POST", "/admin/coins/offer", {"type": "badge", "item": args[1], "price": int(args[2])}))
    elif what == "offers":
        print(call("POST", "/coins/state", {"uid": "0"}, admin=False)[1].get("shop", "needs a proved account"))
    else:
        print(__doc__)


if __name__ == "__main__":
    main(sys.argv[1:])
