import html
import os
import re
import time

HERE = os.path.dirname(os.path.abspath(__file__))
FOLDER = os.path.join(HERE, "patches")
NAMED = re.compile(r"^[A-Za-z0-9][A-Za-z0-9._-]{0,79}$")
use = {}


def prepare(db):
    db.executescript("""
        CREATE TABLE IF NOT EXISTS patch (
            id      TEXT PRIMARY KEY,
            version TEXT NOT NULL DEFAULT '',
            mod     TEXT NOT NULL DEFAULT '',
            sha256  TEXT NOT NULL DEFAULT '',
            sig     TEXT NOT NULL DEFAULT '',
            file    TEXT NOT NULL DEFAULT '',
            note    TEXT NOT NULL DEFAULT '',
            live    INTEGER NOT NULL DEFAULT 1,
            made    INTEGER NOT NULL DEFAULT 0
        );
    """)
    db.commit()
    os.makedirs(FOLDER, exist_ok=True)


def listing(db, mod, base):
    rows = db.execute("SELECT id, version, mod, sha256, sig, file FROM patch WHERE live = 1 AND mod = ? ORDER BY id",
                      (mod,)).fetchall()
    return {"patches": [{"id": r[0], "version": r[1], "mod": r[2], "sha256": r[3], "sig": r[4],
                         "url": "%s/patchfile/%s" % (base, r[5])} for r in rows if r[5]]}


def file_of(name):
    name = os.path.basename(name)
    if not name.endswith(".mtp") or not NAMED.match(name):
        return None
    path = os.path.join(FOLDER, name)
    return path if os.path.isfile(path) else None


def toggle(db, which):
    db.execute("UPDATE patch SET live = 1 - live WHERE id = ?", (which,))
    db.commit()


def drop(db, which):
    row = db.execute("SELECT file FROM patch WHERE id = ?", (which,)).fetchone()
    db.execute("DELETE FROM patch WHERE id = ?", (which,))
    db.commit()
    if row and row[0]:
        path = file_of(row[0])
        if path:
            os.remove(path)


def page_body(db):
    rows = db.execute("SELECT id, version, mod, note, live, made FROM patch ORDER BY made DESC").fetchall()
    items = []
    for r in rows:
        items.append(
            "<div class=item%s><div class=main><div class=title>%s</div><div><span class=chip>v%s</span>"
            "<span class=chip>MargyT %s</span>%s</div>%s</div><div class=side>"
            "<form method=post action='/admin/patches/toggle'><input type=hidden name=id value='%s'>"
            "<button class='icon quiet' title='%s'><span class=ms>%s</span></button></form>"
            "<form method=post action='/admin/patches/drop' onsubmit=\"return confirm('Удалить заплатку у всех?')\">"
            "<input type=hidden name=id value='%s'><button class='icon quiet' title='Удалить у всех'>"
            "<span class=ms>delete</span></button></form></div></div>"
            % ("" if r[4] else " style='opacity:.5'", html.escape(r[0]), html.escape(r[1]), html.escape(r[2]),
               "" if r[4] else "<span class='chip bad'>выключена</span>",
               ("<div class=dim>%s</div>" % html.escape(r[3])) if r[3] else "",
               html.escape(r[0]), "Включить" if not r[4] else "Выключить", "toggle_off" if not r[4] else "toggle_on",
               html.escape(r[0])))
    listed = ("<div class=list>%s</div>" % "".join(items)) if items else "<div class=empty>заплаток нет</div>"
    return """
        <h1>Заплатки</h1>
        <p class=dim>Заплатка это плагин, который MargyT ставит сам и не даёт выключить. Выключенная или удалённая
        здесь заплатка удаляется с телефонов при следующей проверке. Новые подписываются ключом на компьютере
        и выкладываются скриптом tools/patch.py.</p>
        %s
    """ % listed
