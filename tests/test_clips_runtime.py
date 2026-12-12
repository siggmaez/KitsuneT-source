import pathlib, shutil, subprocess, tempfile, unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "inject/java/cat/narezany/kitsunet"

HARNESS = """package cat.narezany.kitsunet;
import java.util.*;
public class ClipsHarness {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    static final String AID = "7441234567890123456";
    public static void main(String[] args) {
        // reading times
        check(ClipPlan.parseSeconds("75") == 75_000, "plain seconds");
        check(ClipPlan.parseSeconds("75,5") == 75_500 && ClipPlan.parseSeconds("75.5") == 75_500, "a fraction");
        check(ClipPlan.parseSeconds("1:15") == 75_000, "minutes and seconds");
        check(ClipPlan.parseSeconds("1:01:15") == 3_675_000, "hours");
        check(ClipPlan.parseSeconds("1:75") == -1, "seconds past 59 after a colon");
        check(ClipPlan.parseSeconds("") == -1 && ClipPlan.parseSeconds("abc") == -1 && ClipPlan.parseSeconds(null) == -1, "not a time");
        check(ClipPlan.parseSeconds("-5") == -1, "no negative time");
        // writing times
        check(ClipPlan.formatSeconds(75_000).equals("1:15"), ClipPlan.formatSeconds(75_000));
        check(ClipPlan.formatSeconds(65_500).equals("1:05.5"), ClipPlan.formatSeconds(65_500));
        check(ClipPlan.formatSeconds(3_675_000).equals("1:01:15"), ClipPlan.formatSeconds(3_675_000));
        check(ClipPlan.parseSeconds(ClipPlan.formatSeconds(123_400)) == 123_400, "written and read back");
        // what is accepted: the same rules as the Worker
        check(ClipPlan.problem(AID, 1000, 5000, "ok").isEmpty(), "a good clip");
        check(!ClipPlan.problem("abc", 1000, 5000, "").isEmpty(), "a bad video id");
        check(!ClipPlan.problem(AID, 5000, 5000, "").isEmpty(), "an empty moment");
        check(!ClipPlan.problem(AID, 5000, 1000, "").isEmpty(), "the end before the start");
        check(!ClipPlan.problem(AID, 0, 600_001, "").isEmpty(), "longer than ten minutes");
        StringBuilder sixty = new StringBuilder(), more = new StringBuilder();
        for (int i = 0; i < 60; i++) sixty.append("я");
        more.append(sixty).append("я");
        check(ClipPlan.problem(AID, 0, 1000, sixty.toString()).isEmpty(), "sixty characters fit");
        check(!ClipPlan.problem(AID, 0, 1000, more.toString()).isEmpty(), "sixty-one do not");
        check(ClipPlan.cleanCaption(" a\\tb\\n ").equals("a b"), "control characters become spaces");
        // the end of a moment
        ClipPlan.Clip c = new ClipPlan.Clip(AID, 10_000, 20_000, "x", 1);
        check(!ClipPlan.reachedEnd(c, 15_000) && ClipPlan.reachedEnd(c, 19_900) && ClipPlan.reachedEnd(c, 25_000), "end reached");
        // codes
        check(ClipPlan.validCode("abc2345") && ClipPlan.validCode(" ABC2345 "), "a code, any case");
        check(!ClipPlan.validCode("abc0345") && !ClipPlan.validCode("abc234") && !ClipPlan.validCode(null), "not codes");
        // the list
        ClipPlan.Clip a = new ClipPlan.Clip(AID, 0, 1000, "first\\twith tab", 5);
        ClipPlan.Clip b = new ClipPlan.Clip("7441234567890123457", 2000, 3000, "", 6);
        List<ClipPlan.Clip> list = ClipPlan.add(ClipPlan.add(new ArrayList<ClipPlan.Clip>(), a), b);
        check(list.size() == 2 && list.get(0).same(b), "newest first");
        list = ClipPlan.add(list, new ClipPlan.Clip(AID, 0, 1000, "again", 7));
        check(list.size() == 2 && list.get(0).caption.equals("again"), "the same moment is replaced");
        List<ClipPlan.Clip> back = ClipPlan.decode(ClipPlan.encode(list));
        check(back.size() == 2 && back.get(1).same(b) && back.get(0).caption.equals("again"), "kept as text and read back");
        check(ClipPlan.decode("garbage\\n1\\t2\\n").isEmpty(), "damaged lines are left out");
        check(ClipPlan.remove(list, b).size() == 1, "removed");
        check(RuPlural.of(1, RuPlural.CLIPS).equals("1 клип") && RuPlural.of(3, RuPlural.CLIPS).equals("3 клипа")
              && RuPlural.of(11, RuPlural.CLIPS).equals("11 клипов"), "plural forms");
    }
}
"""


class ClipsTests(unittest.TestCase):
    @unittest.skipUnless(shutil.which("javac"), "JDK required")
    def test_clip_logic(self):
        with tempfile.TemporaryDirectory() as folder:
            room = pathlib.Path(folder)
            (room / "ClipsHarness.java").write_text(HARNESS, encoding="utf-8")
            built = subprocess.run(["javac", "-encoding", "UTF-8", "-d", folder, str(SRC / "ClipPlan.java"),
                                    str(SRC / "RuPlural.java"), str(room / "ClipsHarness.java")],
                                   capture_output=True, text=True)
            self.assertEqual(0, built.returncode, built.stderr)
            ran = subprocess.run(["java", "-cp", folder, "cat.narezany.kitsunet.ClipsHarness"],
                                 capture_output=True, text=True)
            self.assertEqual(0, ran.returncode, ran.stderr)

    @unittest.skipUnless(shutil.which("node"), "node required")
    def test_worker_clips(self):
        ran = subprocess.run(["node", "--test", str(ROOT / "server/cloudflare/clips.test.mjs")],
                             capture_output=True, text=True)
        self.assertEqual(0, ran.returncode, ran.stdout[-2000:] + ran.stderr[-2000:])


if __name__ == "__main__":
    unittest.main()
