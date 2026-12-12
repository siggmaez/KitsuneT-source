import pathlib, shutil, subprocess, tempfile, unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "inject/java/cat/narezany/kitsunet"

HARNESS = """package cat.narezany.kitsunet;
import java.util.*;
public class RadioHarness {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    public static void main(String[] args) {
        check(!RadioPlan.ended(-1, 1000, 10000), "the middle is not the end");
        check(RadioPlan.ended(9000, 9500, 10000), "the last moments are the end");
        check(RadioPlan.ended(9300, 200, 10000), "looping back from the end is the end");
        check(!RadioPlan.ended(3000, 200, 10000), "seeking back from the middle is not");
        check(!RadioPlan.ended(0, 0, 0), "no duration, no end");
        check(RadioPlan.sleepLeft(0, 0, 999) == -1, "no timer");
        check(RadioPlan.sleepLeft(0, 15, 60_000) == 14 * 60_000L, "fourteen minutes left");
        check(RadioPlan.sleepLeft(0, 15, 16 * 60_000L) == 0, "time is up");
        check(RadioPlan.validSleep(30) && !RadioPlan.validSleep(20), "only the offered timers");
        List<String> k = RadioPlan.keep(Arrays.asList("a", "b"), "b");
        check(k.equals(Arrays.asList("b", "a")), "kept again goes to the front, once: " + k);
        check(RadioPlan.keep(null, "").isEmpty(), "nothing kept is nothing");
        List<String> many = new ArrayList<String>();
        for (int i = 0; i < 400; i++) many.add("v" + i);
        check(RadioPlan.keep(many, "x").size() == RadioPlan.KEPT_MAX, "the list has a limit");
        check(RadioPlan.sleepLabel(15).equals("15 минут"), RadioPlan.sleepLabel(15));
        check(RadioPlan.sleepLabel(0).equals("Без таймера"), "none");
        check(RuPlural.of(21, RuPlural.MINUTES).equals("21 минута") && RuPlural.of(3, RuPlural.MINUTES).equals("3 минуты"), "plural forms");
    }
}
"""


class RadioTests(unittest.TestCase):
    @unittest.skipUnless(shutil.which("javac"), "JDK required")
    def test_radio_decisions(self):
        with tempfile.TemporaryDirectory() as folder:
            room = pathlib.Path(folder)
            (room / "RadioHarness.java").write_text(HARNESS, encoding="utf-8")
            built = subprocess.run(["javac", "-encoding", "UTF-8", "-d", folder, str(SRC / "RadioPlan.java"),
                                    str(SRC / "RuPlural.java"), str(room / "RadioHarness.java")],
                                   capture_output=True, text=True)
            self.assertEqual(0, built.returncode, built.stderr)
            ran = subprocess.run(["java", "-cp", folder, "cat.narezany.kitsunet.RadioHarness"],
                                 capture_output=True, text=True)
            self.assertEqual(0, ran.returncode, ran.stderr)


if __name__ == "__main__":
    unittest.main()
