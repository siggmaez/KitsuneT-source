"""A second person in a KitsuneT room, from the computer: for testing watching together with one phone.

    python server/room_friend.py ABC234          join the room the phone created
    python server/room_friend.py                 create a room; enter its code on the phone

Then type:
    v <video id or tiktok link>   turn the room to that video (the phone should open it)
    p <seconds>                   move the room's video to that second
    r <1-6>                       send a reaction: 1 ❤️  2 😂  3 😮  4 🔥  5 👍  6 😢
    m                             (creator only) toggle "only the creator turns the page"
    q                             leave the room
Every change the phone makes (video, position, reactions) is printed as it arrives.
"""
import json
import re
import secrets
import sys
import threading
import time
import urllib.error
import urllib.request

BASE = "https://kitsunet-badges.sonic-nurali.workers.dev"
EMOJI = ["❤️", "😂", "😮", "🔥", "👍", "😢"]
DEVICE = secrets.token_hex(16)


def call(method, path, body=None):
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(BASE + path, data=data, method=method,
                                 headers={"content-type": "application/json", "user-agent": "KitsuneT-room-friend"})
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            return r.status, json.loads(r.read() or b"{}")
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read() or b"{}")
        except ValueError:
            return e.code, {}


def main():
    if len(sys.argv) > 1:
        status, room = call("POST", "/room/join", {"device": DEVICE, "code": sys.argv[1].strip().lower()})
    else:
        status, room = call("POST", "/room", {"device": DEVICE})
    if status != 200:
        print("could not get in:", status, room)
        return
    code, member = room["code"], room["member"]
    print(f"in room {code.upper()} as {'its creator' if room.get('owner') else 'a guest'}")
    if not room.get("owner"):
        print("the phone's moves will show here")
    else:
        print(f"on the phone: «Смотреть вместе» → «Войти по коду» → {code.upper()}")

    stop = threading.Event()
    shown = set()

    def poll():
        last = None
        while not stop.is_set():
            status, r = call("GET", f"/room/{code}?member={member}")
            if status == 404:
                print("\nthe room is gone")
                stop.set()
                return
            if status == 200:
                now = (r["aid"], r["version"], r["leaderOnly"], r["members"])
                if now != last:
                    where = r["position"] + max(0, r["now"] - r["at"])
                    print(f"\nroom: video {r['aid'] or '-'} at {where / 1000:.1f} s, "
                          f"{r['members']} in the room, version {r['version']}"
                          + (", only the creator turns the page" if r["leaderOnly"] else ""))
                    last = now
                for x in r["reactions"]:
                    if x["id"] not in shown:
                        shown.add(x["id"])
                        print(f"\nreaction: {x['emoji']}")
            time.sleep(1.5)

    threading.Thread(target=poll, daemon=True).start()
    position_of = {}
    while not stop.is_set():
        try:
            line = input("> ").strip()
        except (EOFError, KeyboardInterrupt):
            line = "q"
        if not line:
            continue
        cmd, _, arg = line.partition(" ")
        if cmd == "q":
            call("POST", f"/room/{code}/leave", {"member": member})
            stop.set()
            print("left")
        elif cmd == "v":
            found = re.search(r"(\d{15,25})", arg)
            if not found:
                print("a video id is 19 digits, or paste a tiktok link with /video/<id>")
                continue
            aid = found.group(1)
            position_of["aid"] = aid
            print(call("POST", f"/room/{code}/state", {"member": member, "aid": aid, "position": 0}))
        elif cmd == "p":
            status, r = call("GET", f"/room/{code}?member={member}")
            aid = r.get("aid") or position_of.get("aid")
            if not aid:
                print("no video in the room yet: use v first")
                continue
            print(call("POST", f"/room/{code}/state", {"member": member, "aid": aid, "position": float(arg) * 1000}))
        elif cmd == "r":
            i = int(arg or "1") - 1
            print(call("POST", f"/room/{code}/react", {"member": member, "emoji": EMOJI[max(0, min(5, i))]}))
        elif cmd == "m":
            status, r = call("GET", f"/room/{code}?member={member}")
            print(call("POST", f"/room/{code}/mode", {"member": member, "leaderOnly": not r.get("leaderOnly")}))
        else:
            print(__doc__)


if __name__ == "__main__":
    main()
