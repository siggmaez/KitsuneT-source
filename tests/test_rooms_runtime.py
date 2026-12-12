import pathlib, shutil, subprocess, tempfile, unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "inject/java/cat/narezany/kitsunet"

HARNESS = """package cat.narezany.kitsunet;
import java.util.*;
public class RoomsHarness {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    static final String A = "7441234567890123456", B = "7441234567890123457";
    static RoomPlan.Remote room(String aid, long pos, long at, long now, long version, boolean leaderOnly, boolean owner) {
        return new RoomPlan.Remote(aid, pos, at, now, version, leaderOnly, owner, 2);
    }
    public static void main(String[] args) {
        check(RoomPlan.validCode("abc234") && RoomPlan.validCode(" ABC234 "), "codes");
        check(!RoomPlan.validCode("abc23") && !RoomPlan.validCode("abc0234") && !RoomPlan.validCode("abc2o4"), "not codes");
        check(RoomPlan.CODE_LENGTH >= 6, "at least six characters");
        check(RoomPlan.EMOJI.length == 6 && RoomPlan.validEmoji("🔥") && !RoomPlan.validEmoji("💩"), "six emoji");

        // where the room is now: the position plus the time since it was set
        check(room(A, 4000, 1000, 3500, 1, false, false).expectedPosition() == 6500, "extrapolated");

        // a new video in the room is opened here
        RoomPlan.Step s = RoomPlan.follow(room(B, 0, 1000, 1000, 2, false, false), A, 5000, 1);
        check(s.kind == RoomPlan.Kind.OPEN && s.aid.equals(B), "opens the room's video");
        // nothing new: nothing done, even when here is another video (it is being sent)
        check(RoomPlan.follow(room(B, 0, 1000, 1000, 2, false, false), A, 5000, 2).kind == RoomPlan.Kind.NONE, "old news");
        // the same video, too far: put back
        s = RoomPlan.follow(room(A, 10_000, 1000, 1000, 3, false, false), A, 2000, 2);
        check(s.kind == RoomPlan.Kind.SEEK && s.position == 10_000, "drift is corrected");
        // the same video, close enough: left alone
        check(RoomPlan.follow(room(A, 10_000, 1000, 1000, 3, false, false), A, 9000, 2).kind == RoomPlan.Kind.NONE, "small drift");
        // an empty room says nothing
        check(RoomPlan.follow(room("", 0, 0, 0, 0, false, false), A, 0, -1).kind == RoomPlan.Kind.NONE, "empty room");

        // telling the room about a page turned here
        RoomPlan.Remote r = room(A, 0, 0, 0, 1, false, false);
        check(RoomPlan.shouldSend(r, B, "", ""), "a new video here is sent");
        check(!RoomPlan.shouldSend(r, A, "", ""), "the room's own video is not");
        check(!RoomPlan.shouldSend(r, B, B, ""), "not twice");
        check(!RoomPlan.shouldSend(r, B, "", A), "not while opening what the room asked for");
        check(!RoomPlan.shouldSend(room(A, 0, 0, 0, 1, true, false), B, "", ""), "only the creator, and this is not");
        check(RoomPlan.shouldSend(room(A, 0, 0, 0, 1, true, true), B, "", ""), "only the creator, and this is");
        check(!RoomPlan.shouldSend(r, "", "", ""), "nothing playing");

        // reactions: each shown once, and only while fresh
        Set<Long> shown = new HashSet<Long>();
        List<long[]> ids = Arrays.asList(new long[]{1, 1000}, new long[]{2, 1500}, new long[]{3, -1000});
        List<String> emoji = Arrays.asList("❤️", "💩", "🔥");
        List<String> got = RoomPlan.fresh(ids, emoji, shown, 2000);
        check(got.equals(Arrays.asList("❤️")), "fresh and allowed only: " + got);
        check(RoomPlan.fresh(ids, emoji, shown, 2000).isEmpty(), "never twice");

        check(RoomPlan.membersText(1).equals("1 человек в комнате"), RoomPlan.membersText(1));
        check(RoomPlan.membersText(2).equals("2 человека в комнате"), RoomPlan.membersText(2));
        check(RoomPlan.membersText(4).equals("4 человека в комнате"), RoomPlan.membersText(4));
    }
}
"""


class RoomsTests(unittest.TestCase):
    @unittest.skipUnless(shutil.which("javac"), "JDK required")
    def test_room_logic(self):
        with tempfile.TemporaryDirectory() as folder:
            room = pathlib.Path(folder)
            (room / "RoomsHarness.java").write_text(HARNESS, encoding="utf-8")
            built = subprocess.run(["javac", "-encoding", "UTF-8", "-d", folder, str(SRC / "RoomPlan.java"),
                                    str(SRC / "RuPlural.java"), str(room / "RoomsHarness.java")],
                                   capture_output=True, text=True)
            self.assertEqual(0, built.returncode, built.stderr)
            ran = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", folder, "cat.narezany.kitsunet.RoomsHarness"],
                                 capture_output=True, text=True, encoding="utf-8")
            self.assertEqual(0, ran.returncode, ran.stderr)

    @unittest.skipUnless(shutil.which("node"), "node required")
    def test_worker_rooms(self):
        ran = subprocess.run(["node", "--test", str(ROOT / "server/cloudflare/rooms.test.mjs")],
                             capture_output=True, text=True, encoding="utf-8")
        self.assertEqual(0, ran.returncode, ran.stdout[-2000:] + ran.stderr[-2000:])


if __name__ == "__main__":
    unittest.main()
