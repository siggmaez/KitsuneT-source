"""KitsuneT plugins on the Cloudflare Worker, for the owner.

    python server/pluginctl.py list                       reviewed and unreviewed plugins
    python server/pluginctl.py send plugin.mtp            upload a plugin (a new version arrives unreviewed)
    python server/pluginctl.py verify <id> <version>      mark that version reviewed
    python server/pluginctl.py unverify <id> <version>    take the mark away
    python server/pluginctl.py delete <id> [version]      delete a version, or the whole plugin
    python server/pluginctl.py import-mod-catalog         copy the mod's current catalogue here, reviewed

The owner's key is read from ~/.kitsunet-admin-key (the Worker's ADMIN_KEY secret). It never goes
into the repository.
"""
import hashlib
import json
import os
import sys
import urllib.error
import urllib.request

BASE = "https://kitsunet-badges.sonic-nurali.workers.dev"
MOD_CATALOG = "https://margy.narez.xyz/api/plugins"
MOD_SERVER = "https://margy.narez.xyz/api"


def key():
    path = os.path.join(os.path.expanduser("~"), ".kitsunet-admin-key")
    with open(path, encoding="utf-8") as handle:
        return handle.read().strip()


def call(method, path, body=None, raw=None, admin=True):
    headers = {"user-agent": "KitsuneT-pluginctl"}
    if admin:
        headers["x-admin-key"] = key()
    data = raw
    if body is not None:
        data = json.dumps(body).encode()
        headers["content-type"] = "application/json"
    if raw is not None:
        headers["content-type"] = "application/octet-stream"
    req = urllib.request.Request(BASE + path, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return r.status, json.loads(r.read() or b"{}")
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read() or b"{}")
        except ValueError:
            return e.code, {}


def fetch(url):
    req = urllib.request.Request(url, headers={"user-agent": "KitsuneT-pluginctl"})
    with urllib.request.urlopen(req, timeout=30) as r:
        return r.read()


def show():
    for verified in (True, False):
        _, out = call("GET", "/plugins?verified=" + ("1" if verified else "0"), admin=False)
        print("reviewed:" if verified else "\nnot reviewed yet:")
        for p in out.get("plugins", []):
            print(f"  {p['id']} {p['version']}  {p['name']} by {p['author'] or '?'}  ({p['size']} bytes)")
        if not out.get("plugins"):
            print("  -")


def main(args):
    if not args or args[0] in ("-h", "--help", "help"):
        print(__doc__)
        return
    what = args[0]
    if what == "list":
        show()
    elif what == "send":
        with open(args[1], "rb") as handle:
            print(call("POST", "/plugins", raw=handle.read()))
    elif what in ("verify", "unverify"):
        print(call("POST", "/admin/plugins/verify", {"id": args[1], "version": args[2], "verified": what == "verify"}))
    elif what == "delete":
        body = {"id": args[1]}
        if len(args) > 2:
            body["version"] = args[2]
        print(call("POST", "/admin/plugins/delete", body))
    elif what == "import-mod-catalog":
        catalog = json.loads(fetch(MOD_CATALOG))
        for p in catalog.get("plugins", []):
            raw = fetch(MOD_SERVER + p["url"] if p["url"].startswith("/") else p["url"])
            if hashlib.sha256(raw).hexdigest() != p.get("sha256"):
                print("skipped, the file does not match its hash:", p["id"])
                continue
            status, out = call("POST", "/plugins", raw=raw)
            if status == 200 or status == 409:
                version = out.get("version") or p.get("version")
                v = call("POST", "/admin/plugins/verify", {"id": out.get("id") or p["id"], "version": version})
                print(p["id"], version, "kept and reviewed" if v[0] == 200 else v)
            else:
                print(p["id"], "refused:", status, out)
        show()
    else:
        print(__doc__)


if __name__ == "__main__":
    main(sys.argv[1:])
