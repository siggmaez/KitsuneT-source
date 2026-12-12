package cat.narezany.kitsunet;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class TuneRecs {
    private TuneRecs() {}

    private static final long FRESH = 4 * 3600_000L;
    private static final String PREFS = "kitsunet_music_recs";
    private static volatile List<Tune> held;
    private static volatile long heldAt;
    private static volatile boolean busy;
    private static volatile String trouble;

    static List<Tune> list() {
        if (held == null) restore();
        return held == null ? null : new ArrayList<>(held);
    }

    static boolean busy() {
        return busy;
    }

    static String trouble() {
        return trouble;
    }

    private static void restore() {
        Context context = Kitsune.context();
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            String raw = prefs.getString("list", null);
            if (raw == null) return;
            JSONArray array = new JSONArray(raw);
            List<Tune> out = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                Tune tune = Tune.from(array.optJSONObject(i));
                if (tune != null) out.add(tune);
            }
            held = out;
            heldAt = prefs.getLong("at", 0);
        } catch (Throwable error) {
            Diary.note("music recs restore: " + error);
        }
    }

    static void refresh(boolean force) {
        if (busy) return;
        if (!force && held != null && System.currentTimeMillis() - heldAt < FRESH) return;
        busy = true;
        trouble = null;
        Tunes.tell();
        Net.away("music recs", () -> {
            try {
                List<Tune> made = build();
                if (!made.isEmpty()) {
                    held = made;
                    heldAt = System.currentTimeMillis();
                    JSONArray array = new JSONArray();
                    for (Tune tune : made) array.put(tune.json());
                    Context context = Kitsune.context();
                    if (context != null) context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                            .putString("list", array.toString()).putLong("at", heldAt).apply();
                } else if (held == null) trouble = Local.of("Пока нечего посоветовать");
            } catch (Throwable error) {
                Diary.note("music recs: " + error);
                if (held == null) trouble = Local.of("Не получилось собрать подборку");
            } finally {
                busy = false;
                Tunes.tell();
            }
        });
    }

    private static List<Tune> build() throws Exception {
        List<Tune> seeds = new ArrayList<>(Tunes.liked());
        for (Tune one : Tunes.recent()) {
            boolean had = false;
            for (Tune seed : seeds) if (seed.same(one)) had = true;
            if (!had) seeds.add(one);
        }
        Collections.shuffle(seeds);
        Set<String> skip = new HashSet<>();
        for (Tune one : Tunes.liked()) skip.add(norm(one));
        List<Tune> pool = new ArrayList<>();
        int used = 0;
        for (Tune seed : seeds) {
            if (used >= 3) break;
            String video = null;
            if (Tune.YOUTUBE.equals(seed.source)) video = seed.id;
            else {
                String words = ((seed.artist == null ? "" : seed.artist) + " " + (seed.title == null ? "" : seed.title)).trim();
                if (words.isEmpty() || words.toLowerCase(java.util.Locale.ROOT).contains("original sound") || words.toLowerCase(java.util.Locale.ROOT).contains("оригинальный звук")) continue;
                try {
                    List<Tune> found = OnlineMusic.youtube(words);
                    if (!found.isEmpty()) video = found.get(0).id;
                } catch (Throwable error) {
                    Diary.note("music recs seed: " + error);
                }
            }
            if (video == null) continue;
            try {
                List<Tune> radio = OnlineMusic.radio(video);
                if (!radio.isEmpty()) radio.remove(0);
                pool.addAll(radio);
                used++;
            } catch (Throwable error) {
                Diary.note("music recs radio: " + error);
            }
        }
        if (pool.isEmpty()) {
            String language = java.util.Locale.getDefault().getLanguage();
            pool.addAll(OnlineMusic.youtube("ru".equals(language) ? "популярные песни" : "uk".equals(language) ? "популярні пісні" : "top songs"));
        }
        Collections.shuffle(pool);
        List<Tune> out = new ArrayList<>();
        Set<String> seen = new HashSet<>(skip);
        for (Tune one : pool) {
            if (!seen.add(norm(one))) continue;
            out.add(one);
            if (out.size() >= 24) break;
        }
        return out;
    }

    private static String norm(Tune tune) {
        return ((tune.title == null ? "" : tune.title) + "|" + (tune.artist == null ? "" : tune.artist)).toLowerCase(java.util.Locale.ROOT).replaceAll("[^\\p{L}\\p{N}|]", "");
    }
}
