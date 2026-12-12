import pathlib, shutil, subprocess, tempfile, unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "inject/java/cat/narezany/kitsunet"

HARNESS = """package cat.narezany.kitsunet;
import java.util.*;
public class HandsFreeHarness {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    static void is(String phrase, CommandPlan.Command c) {
        check(CommandPlan.parse(phrase) == c, "'" + phrase + "' -> " + CommandPlan.parse(phrase) + ", wanted " + c);
    }
    public static void main(String[] args) {
        is("дальше", CommandPlan.Command.NEXT);
        is("Дальше!", CommandPlan.Command.NEXT);
        is("следующее видео", CommandPlan.Command.NEXT);
        is("вперёд", CommandPlan.Command.NEXT);
        is("назад", CommandPlan.Command.BACK);
        is("предыдущее", CommandPlan.Command.BACK);
        is("лайк", CommandPlan.Command.LIKE);
        is("поставь лайк", CommandPlan.Command.LIKE);
        is("мне нравится", CommandPlan.Command.LIKE);
        is("сохранить", CommandPlan.Command.SAVE);
        is("сохрани это", CommandPlan.Command.SAVE);
        is("стоп", CommandPlan.Command.STOP);
        is("пауза", CommandPlan.Command.STOP);
        is("", CommandPlan.Command.NONE);
        is(null, CommandPlan.Command.NONE);
        is("привет как дела", CommandPlan.Command.NONE);
        is("стоимость", CommandPlan.Command.NONE);   // 'сто...' is not 'стоп'
        is("заднего", CommandPlan.Command.NONE);     // 'назад' must start the word
        check(CommandPlan.parseAny(Arrays.asList("привет", "дальше")) == CommandPlan.Command.NEXT, "a later guess");
        check(CommandPlan.parseAny(null) == CommandPlan.Command.NONE, "no guesses");

        long five = CommandPlan.SILENCE_MS;
        check(five == 300_000L, "five minutes");
        check(!CommandPlan.silentTooLong(0, five - 1) && CommandPlan.silentTooLong(0, five), "silence ends listening");
        check(CommandPlan.timeLeft(0, 0).equals("5 минут"), CommandPlan.timeLeft(0, 0));
        check(CommandPlan.timeLeft(0, 60_000).equals("4 минуты"), CommandPlan.timeLeft(0, 60_000));
        check(CommandPlan.timeLeft(0, 290_000).equals("1 минута"), CommandPlan.timeLeft(0, 290_000));
        check(CommandPlan.said(CommandPlan.Command.SAVE).equals("Сохранено"), "said");
    }
}
"""


class HandsFreeTests(unittest.TestCase):
    @unittest.skipUnless(shutil.which("javac"), "JDK required")
    def test_commands(self):
        with tempfile.TemporaryDirectory() as folder:
            room = pathlib.Path(folder)
            (room / "HandsFreeHarness.java").write_text(HARNESS, encoding="utf-8")
            built = subprocess.run(["javac", "-encoding", "UTF-8", "-d", folder, str(SRC / "CommandPlan.java"),
                                    str(SRC / "RuPlural.java"), str(room / "HandsFreeHarness.java")],
                                   capture_output=True, text=True)
            self.assertEqual(0, built.returncode, built.stderr)
            ran = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", folder, "cat.narezany.kitsunet.HandsFreeHarness"],
                                 capture_output=True, text=True, encoding="utf-8")
            self.assertEqual(0, ran.returncode, ran.stderr)

    def test_nothing_is_saved_or_sent(self):
        """The hands-free code never writes audio or images to disk and never touches the network."""
        text = (SRC / "HandsFree.java").read_text(encoding="utf-8")
        for banned in ("FileOutputStream", "MediaRecorder", "AudioRecord", "Net.", "HttpURLConnection",
                       "openFileOutput", "EXTRA_AUDIO", "getExternalFilesDir", "Diary.note(\"heard"):
            self.assertNotIn(banned, text, banned)


if __name__ == "__main__":
    unittest.main()
