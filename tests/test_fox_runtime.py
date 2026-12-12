"""The Fox badges, the reach radar and Russian plurals: the rules themselves, compiled and run."""
import pathlib, shutil, subprocess, tempfile, unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / 'inject/java/cat/narezany/kitsunet'
FILES = ['FoxConfig.java', 'FoxBadge.java', 'FoxRules.java', 'RuPlural.java', 'ReachMath.java']

HARNESS = r'''package cat.narezany.kitsunet;
import java.util.*;
public class Test {
  static int failures = 0;
  static void check(boolean ok, String what) { if (!ok) { failures++; System.out.println("FAIL: " + what); } }
  static FoxRules.Owned earned(String id) { return new FoxRules.Owned(id, FoxBadge.Source.EARNED, 1); }
  static Map<String, FoxRules.Owned> owning(String... ids) {
    Map<String, FoxRules.Owned> out = new HashMap<>();
    for (String id : ids) out.put(id, earned(id));
    return out;
  }
  static long at(TimeZone zone, int y, int m, int d, int h, int min) {
    Calendar c = Calendar.getInstance(zone); c.clear(); c.set(y, m - 1, d, h, min, 0); return c.getTimeInMillis();
  }
  static List<Long> longs(long... v) { List<Long> out = new ArrayList<>(); for (long x : v) out.add(x); return out; }

  public static void main(String[] args) {
    // ---- thresholds
    FoxRules.Week w = new FoxRules.Week();
    w.sessions = 10; w.nightSessions = 4;
    check(!FoxRules.night(w), "40% exactly is not more than 40%");
    w.nightSessions = 5;
    check(FoxRules.night(w), "50% of sessions at night is a night fox");
    check(!FoxRules.night(new FoxRules.Week()), "no sessions, no night fox");
    check(FoxRules.isNightHour(0) && FoxRules.isNightHour(4) && !FoxRules.isNightHour(5) && !FoxRules.isNightHour(23),
          "night is 00:00 to 05:00");

    FoxRules.Week t = new FoxRules.Week();
    t.views = 200; t.likes = 0;
    check(!FoxRules.tracker(t), "200 views is not more than 200");
    t.views = 201; t.likes = 4;
    check(FoxRules.tracker(t), "201 views, 4 likes (under 2%) is a tracker");
    t.views = 300; t.likes = 6;
    check(!FoxRules.tracker(t), "6 likes of 300 is exactly 2%, not under it");

    check(!FoxRules.hoarder(99), "99 saves is not a hoarder");
    check(FoxRules.hoarder(100), "100 saves is a hoarder");

    // ---- the 1 January boundary, local time
    TimeZone msk = TimeZone.getTimeZone("Europe/Moscow");
    check(FoxRules.novice(at(msk, 2026, 12, 31, 23, 59), msk), "31 December 23:59 still gives Новичок");
    check(!FoxRules.novice(at(msk, 2027, 1, 1, 0, 0), msk), "1 January 00:00 no longer gives Новичок");
    TimeZone tokyo = TimeZone.getTimeZone("Asia/Tokyo");
    check(!FoxRules.novice(at(tokyo, 2027, 1, 1, 0, 30), tokyo), "the boundary follows the device's own zone");
    check(!FoxRules.novice(0, msk), "never ran, no badge");

    // ---- novice_legend is never automatic, neither are admin badges
    FoxRules.Week all = new FoxRules.Week();
    all.sessions = 10; all.nightSessions = 10; all.views = 500; all.likes = 0;
    Set<String> auto = FoxRules.autoEarned(all, 1000, at(msk, 2026, 6, 1, 12, 0), msk);
    check(!auto.contains(FoxBadge.NOVICE_LEGEND), "novice_legend is not awarded automatically");
    check(!auto.contains(FoxBadge.CREATOR) && !auto.contains(FoxBadge.SUPPORTER) && !auto.contains(FoxBadge.CREATOR_FRIEND),
          "admin badges are not awarded automatically");
    check(auto.contains(FoxBadge.NOVICE) && auto.contains(FoxBadge.NIGHT) && auto.contains(FoxBadge.TRACKER)
          && auto.contains(FoxBadge.HOARDER), "every rule that holds awards its badge");
    check(!auto.contains(FoxBadge.PIONEER), "pioneer is a stub and is never awarded yet");

    // ---- nine, read from the catalogue
    List<FoxBadge> cat = FoxBadge.CATALOG;
    List<String> need = new ArrayList<>();
    for (FoxBadge b : FoxRules.required(cat)) need.add(b.id);
    check(need.contains(FoxBadge.NOVICE), "novice counts towards nine");
    check(!need.contains(FoxBadge.NOVICE_LEGEND), "novice_legend does not count towards nine");
    check(!need.contains(FoxBadge.NINE), "nine does not ask for itself");
    check(!need.contains(FoxBadge.CREATOR), "admin badges do not count towards nine");
    check(!need.contains(FoxBadge.PIONEER), "an unfinished badge is left out until it can be earned");

    check(FoxRules.nine(owning("novice", "night", "tracker", "hoarder"), cat), "all ordinary badges give nine");
    check(!FoxRules.nine(owning("night", "tracker", "hoarder"), cat), "without novice there is no nine");
    check(!FoxRules.nine(owning("novice_legend", "night", "tracker", "hoarder"), cat),
          "novice_legend does not stand in for novice");
    Map<String, FoxRules.Owned> granted = owning("night", "tracker", "hoarder");
    granted.put("novice", new FoxRules.Owned("novice", FoxBadge.Source.GRANTED, 1));
    check(!FoxRules.nine(granted, cat), "a badge granted by hand does not count towards nine");
    int[] progress = FoxRules.nineProgress(owning("novice", "night"), cat);
    check(progress[0] == 2 && progress[1] == 4, "progress reads 2 of 4, got " + progress[0] + " of " + progress[1]);

    List<FoxBadge> bigger = new ArrayList<>(cat);
    bigger.add(new FoxBadge("fresh", "Новый", "Тест", FoxBadge.Rarity.COMMON, false, true, true, "novice"));
    check(!FoxRules.nine(owning("novice", "night", "tracker", "hoarder"), bigger),
          "a new ordinary badge joins what nine asks for");
    check(FoxRules.nine(owning("novice", "night", "tracker", "hoarder", "fresh"), bigger),
          "and owning it too gives nine again");
    List<FoxBadge> withAdmin = new ArrayList<>(cat);
    withAdmin.add(new FoxBadge("boss", "Босс", "Тест", FoxBadge.Rarity.LEGENDARY, true, false, true, "novice"));
    check(FoxRules.nine(owning("novice", "night", "tracker", "hoarder"), withAdmin),
          "a new admin badge does not change what nine asks for");

    // ---- admin and granted badges need the fetched record
    Set<String> fetched = new HashSet<>();
    check(!FoxRules.trusted(earned(FoxBadge.CREATOR), fetched), "an admin badge without a fetched record is refused");
    check(!FoxRules.trusted(new FoxRules.Owned("novice_legend", FoxBadge.Source.GIVEAWAY, 1), fetched),
          "a giveaway badge without a fetched record is refused");
    fetched.add(FoxBadge.CREATOR);
    check(FoxRules.trusted(earned(FoxBadge.CREATOR), fetched), "with the fetched record it is shown");
    check(FoxRules.trusted(earned(FoxBadge.NIGHT), new HashSet<String>()), "an earned ordinary badge needs no record");

    // ---- the rarest is shown by default
    List<FoxRules.Owned> two = Arrays.asList(earned("novice"), new FoxRules.Owned("novice_legend", FoxBadge.Source.GIVEAWAY, 2));
    check("novice_legend".equals(FoxRules.defaultShown(two)), "the rarer novice is shown by default");

    // ---- radar
    check(ReachMath.median(longs(5, 1, 3)) == 3, "median of an odd count");
    check(ReachMath.median(longs(4, 1, 3, 2)) == 2.5, "median of an even count");
    check(ReachMath.baseline(longs(1000, 1000, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10)) == 5.5,
          "baseline reads only the latest ten videos");
    List<Long> earlier = longs(100, 100, 100, 100, 100);
    check(ReachMath.status(70, earlier, null, null) == ReachMath.Status.OK, "70% of the baseline is В норме");
    check(ReachMath.status(69, earlier, null, null) == ReachMath.Status.DOWN, "69% is Просело");
    check(ReachMath.status(30, earlier, null, null) == ReachMath.Status.DOWN, "30% is still Просело");
    check(ReachMath.status(29, earlier, null, null) == ReachMath.Status.LIMITED, "29% looks like a limit");
    check(ReachMath.status(500, longs(100, 100, 100, 100), null, null) == ReachMath.Status.UNKNOWN,
          "with four earlier videos there is not enough data");
    check(ReachMath.status(100, earlier, 0.95, null) == ReachMath.Status.LIMITED,
          "views almost only from followers look like a limit");
    check(ReachMath.status(100, earlier, null, longs(0, 50, 100, 150, 150, 150, 150)) == ReachMath.Status.LIMITED,
          "growth that stops dead looks like a limit");
    check(ReachMath.status(100, earlier, null, longs(0, 50, 100, 150, 200, 250, 300)) == ReachMath.Status.OK,
          "steady growth is no cliff");

    // ---- Russian plurals
    check(RuPlural.of(1, RuPlural.VIEWS).equals("1 просмотр"), "1 просмотр");
    check(RuPlural.of(2, RuPlural.VIEWS).equals("2 просмотра"), "2 просмотра");
    check(RuPlural.of(5, RuPlural.VIEWS).equals("5 просмотров"), "5 просмотров");
    check(RuPlural.of(11, RuPlural.VIEWS).equals("11 просмотров"), "11 просмотров");
    check(RuPlural.of(21, RuPlural.VIEWS).equals("21 просмотр"), "21 просмотр");
    check(RuPlural.of(22, RuPlural.BADGES).equals("22 значка"), "22 значка");
    check(RuPlural.of(112, RuPlural.BADGES).equals("112 значков"), "112 значков");

    if (failures > 0) { System.out.println(failures + " failed"); System.exit(1); }
    System.out.println("ok");
  }
}
'''


class FoxTests(unittest.TestCase):
    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'JDK required')
    def test_badges_radar_and_plurals(self):
        with tempfile.TemporaryDirectory() as directory:
            work = pathlib.Path(directory)
            pkg = work / 'cat/narezany/kitsunet'
            pkg.mkdir(parents=True)
            for name in FILES:
                (pkg / name).write_text((SRC / name).read_text(encoding='utf-8'), encoding='utf-8')
            (pkg / 'Test.java').write_text(HARNESS, encoding='utf-8')
            sources = [str(p) for p in pkg.glob('*.java')]
            result = subprocess.run(['javac', '-encoding', 'UTF-8', '-source', '8', '-target', '8',
                                     '-d', str(work)] + sources, capture_output=True, text=True)
            self.assertEqual(0, result.returncode, result.stderr)
            result = subprocess.run(['java', '-Dfile.encoding=UTF-8', '-cp', str(work), 'cat.narezany.kitsunet.Test'],
                                    capture_output=True, text=True, encoding='utf-8')
            self.assertEqual(0, result.returncode, result.stdout + result.stderr)


if __name__ == '__main__':
    unittest.main()
