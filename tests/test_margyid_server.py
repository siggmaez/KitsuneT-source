import json
import os
import sqlite3
import sys
import tempfile
import threading
import unittest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "server"))
import coins
import margyid


class MargyIdServerTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.db = sqlite3.connect(os.path.join(self.tmp.name, "badges.db"))
        self.db.executescript("""
            CREATE TABLE badge (
                id TEXT PRIMARY KEY, colour TEXT, image TEXT, title TEXT, text TEXT,
                text_ru TEXT, text_uk TEXT, button TEXT, claimable INTEGER, title_ru TEXT, title_uk TEXT
            );
            CREATE TABLE held (uid TEXT, badge TEXT, shown INTEGER DEFAULT 1, place INTEGER DEFAULT 0, given_at INTEGER, PRIMARY KEY (uid, badge));
            CREATE TABLE owner (uid TEXT PRIMARY KEY, token TEXT, claimed INTEGER, written INTEGER, proved INTEGER, proved_at INTEGER, name TEXT);
        """)
        coins.prepare(self.db)
        margyid.prepare(self.db)
        self.db.execute("INSERT INTO badge (id, colour, image, title, title_ru) VALUES ('supporter', 'FF6FA5', 'supporter.png', 'Supporter', 'Поддержал')")
        self.db.execute("INSERT INTO badge (id, colour, image, title, title_ru) VALUES ('old', '40E0D0', 'note.png', 'Early', 'Старожил')")
        self.db.execute("INSERT INTO owner VALUES ('777', 'tok', 1, 1, 1, 1, 'demo_tt')")
        self.db.execute("INSERT INTO owner VALUES ('888', 'tok2', 1, 1, 1, 1, 'new_tt')")
        coins.add(self.db, "777", 320, "test")
        self.db.commit()
        os.environ["MARGYT_ID_KEY_VALUE"] = "secret_test_key"

        seen = self.seen = []

        class FakeId(BaseHTTPRequestHandler):
            def log_message(self, fmt, *args):
                return

            def do_POST(self):
                n = int(self.headers.get("Content-Length") or 0)
                body = json.loads(self.rfile.read(n) or b"{}")
                seen.append((self.path, self.headers.get("X-Internal-Key"), body))
                raw = json.dumps({"url": "https://id.narez.xyz/?ticket=abc&app=margyt", "linked": False, "account": None}).encode()
                self.send_response(200)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(raw)))
                self.end_headers()
                self.wfile.write(raw)

        self.srv = ThreadingHTTPServer(("127.0.0.1", 0), FakeId)
        margyid.ID_URL = "http://127.0.0.1:%d" % self.srv.server_address[1]
        threading.Thread(target=self.srv.serve_forever, daemon=True).start()

    def tearDown(self):
        self.srv.shutdown()
        self.srv.server_close()
        self.db.close()
        os.environ.pop("MARGYT_ID_KEY_VALUE", None)
        self.tmp.cleanup()

    def test_badge_prepare_grant_revoke_and_info(self):
        row = self.db.execute("SELECT id, image, colour FROM badge WHERE id = 'margyid'").fetchone()
        self.assertEqual(row, ("margyid", "margyid.png", "2EC476"))

        code, _ = margyid.internal_grant(self.db, {"uid": "777"}, "wrong")
        self.assertEqual(code, 403)

        code, _ = margyid.internal_grant(self.db, {"uid": "777"}, "secret_test_key")
        self.assertEqual(code, 200)

        code, info = margyid.internal_tt_info(self.db, {"uids": ["777"]}, "secret_test_key")
        self.assertEqual(code, 200)
        self.assertEqual(info["accounts"]["777"]["coins"], 320)
        self.assertTrue(info["accounts"]["777"]["has_margyid_badge"])
        self.assertEqual(info["accounts"]["777"]["handle"], "demo_tt")

        code, tick = margyid.ticket(self.db, "777", {"nickname": "Demo"})
        self.assertEqual(code, 200)
        self.assertIn("https://id.narez.xyz/?ticket=abc", tick["url"])
        self.assertEqual(self.seen[-1][2]["coins"], 320)

        code, _ = margyid.internal_revoke(self.db, {"uid": "777"}, "secret_test_key")
        self.assertEqual(code, 200)
        code, info2 = margyid.internal_tt_info(self.db, {"uids": ["777"]}, "secret_test_key")
        self.assertFalse(info2["accounts"]["777"]["has_margyid_badge"])

    def test_transfer_badges_moves_all_except_margyid(self):
        margyid.internal_grant(self.db, {"uid": "777"}, "secret_test_key")
        margyid.internal_grant(self.db, {"uid": "888"}, "secret_test_key")
        self.db.execute("INSERT INTO held (uid, badge, shown, place, given_at) VALUES ('777', 'supporter', 1, 1, 10)")
        self.db.execute("INSERT INTO held (uid, badge, shown, place, given_at) VALUES ('777', 'old', 1, 2, 20)")
        self.db.commit()

        code, info = margyid.internal_tt_info(self.db, {"uids": ["777"]}, "secret_test_key")
        self.assertEqual(code, 200)
        self.assertEqual(info["accounts"]["777"]["transferable_badges_count"], 2)

        code, res = margyid.internal_transfer_badges(self.db, {"from_uid": "777", "to_uid": "888"}, "secret_test_key")
        self.assertEqual(code, 200)
        self.assertEqual(set(res["moved"]), {"supporter", "old"})

        left_777 = {r[0] for r in self.db.execute("SELECT badge FROM held WHERE uid = '777'")}
        got_888 = {r[0] for r in self.db.execute("SELECT badge FROM held WHERE uid = '888'")}
        self.assertEqual(left_777, {"margyid"})
        self.assertEqual(got_888, {"margyid", "supporter", "old"})

    def test_selective_transfer_of_badges_frames_fonts(self):
        import fonts
        fonts.prepare(self.db)
        self.db.executescript("""
            CREATE TABLE frame (id TEXT PRIMARY KEY, image TEXT, scale REAL, dy REAL, badge TEXT, place INTEGER,
                title TEXT, title_ru TEXT, title_uk TEXT, text TEXT, text_ru TEXT, text_uk TEXT);
            CREATE TABLE frame_given (uid TEXT, frame TEXT, given_at INTEGER, PRIMARY KEY (uid, frame));
            CREATE TABLE worn (uid TEXT PRIMARY KEY, frame TEXT, changed INTEGER);
            CREATE TABLE perk (uid TEXT, perk TEXT);
        """)
        self.db.execute("INSERT INTO frame (id, image, badge, place, title_ru) VALUES ('supporter', 'frame_supporter.png', 'supporter', 1, 'Ангельское свечение')")
        self.db.execute("INSERT INTO frame (id, image, badge, place, title_ru) VALUES ('tilcayo', 'frame_tilcayo.png', '', 2, 'Толстый тилкайо')")
        self.db.execute("INSERT INTO held (uid, badge, shown, place, given_at) VALUES ('777', 'supporter', 1, 1, 10)")
        self.db.execute("INSERT INTO held (uid, badge, shown, place, given_at) VALUES ('777', 'old', 0, 2, 20)")
        self.db.execute("INSERT INTO frame_given VALUES ('777', 'tilcayo', 30)")
        self.db.execute("INSERT INTO worn VALUES ('777', 'tilcayo', 0)")
        self.db.execute("INSERT INTO nick_font_given VALUES ('777', 'lobster', 40)")
        self.db.execute("INSERT INTO nick_font_given VALUES ('777', 'hand', 41)")
        self.db.execute("INSERT INTO nick_font_worn VALUES ('777', 'lobster')")
        self.db.commit()

        code, info = margyid.internal_tt_info(self.db, {"uids": ["777"]}, "secret_test_key")
        acc = info["accounts"]["777"]
        shown = {b["id"]: b["shown"] for b in acc["all_badges"]}
        self.assertEqual(shown, {"supporter": True, "old": False})
        frames = {f["id"]: f for f in acc["frames"]}
        self.assertTrue(frames["tilcayo"]["direct"] and frames["tilcayo"]["worn"])
        self.assertEqual(frames["supporter"]["via_badge"], "supporter")
        font_ids = {f["id"]: f for f in acc["fonts"]}
        self.assertTrue(font_ids["lobster"]["worn"])
        self.assertEqual(font_ids["poster"]["via"], "badge:supporter")

        code, err = margyid.internal_transfer_badges(
            self.db, {"from_uid": "777", "to_uid": "888", "badges": [], "frames": [], "fonts": []}, "secret_test_key")
        self.assertEqual(code, 400)
        code, err = margyid.internal_transfer_badges(
            self.db, {"from_uid": "777", "to_uid": "888", "fonts": ["poster"]}, "secret_test_key")
        self.assertEqual(code, 400)

        code, res = margyid.internal_transfer_badges(
            self.db, {"from_uid": "777", "to_uid": "888", "badges": ["old"], "frames": ["tilcayo"], "fonts": ["lobster"]},
            "secret_test_key")
        self.assertEqual(code, 200)
        self.assertEqual(res["count"], 3)
        self.assertEqual({r[0] for r in self.db.execute("SELECT badge FROM held WHERE uid = '777'")}, {"supporter"})
        self.assertEqual({r[0] for r in self.db.execute("SELECT badge FROM held WHERE uid = '888'")}, {"old"})
        self.assertEqual({r[0] for r in self.db.execute("SELECT frame FROM frame_given WHERE uid = '888'")}, {"tilcayo"})
        self.assertEqual({r[0] for r in self.db.execute("SELECT font FROM nick_font_given WHERE uid = '777'")}, {"hand"})
        self.assertEqual({r[0] for r in self.db.execute("SELECT font FROM nick_font_given WHERE uid = '888'")}, {"lobster"})
        self.assertIsNone(self.db.execute("SELECT frame FROM worn WHERE uid = '777'").fetchone())
        self.assertIsNone(self.db.execute("SELECT font FROM nick_font_worn WHERE uid = '777'").fetchone())

    def test_coins_adjust_atomic(self):
        code, res = margyid.internal_coins_adjust(self.db, {"uid": "777", "delta": -400}, "secret_test_key")
        self.assertEqual(code, 400)
        self.assertEqual(res["balance"], 320)

        code, res = margyid.internal_coins_adjust(self.db, {"uid": "777", "delta": -120, "note": "topup"}, "secret_test_key")
        self.assertEqual(code, 200)
        self.assertEqual(res["balance"], 200)

        code, res = margyid.internal_coins_adjust(self.db, {"uid": "777", "delta": 50, "note": "grant"}, "secret_test_key")
        self.assertEqual(code, 200)
        self.assertEqual(res["balance"], 250)


if __name__ == "__main__":
    unittest.main()
