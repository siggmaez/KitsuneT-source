package cat.narezany.kitsunet;

import android.content.Context;
import android.graphics.Typeface;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class NickFonts {
    private NickFonts() {}

    static final class Font {
        final String id, title, file;
        final float scale;

        Font(String id, String title, String file, float scale) {
            this.id = id;
            this.title = title;
            this.file = file;
            this.scale = scale;
        }
    }

    private static volatile Map<String, Font> fonts = new LinkedHashMap<>();
    private static volatile Map<String, String> worn = new HashMap<>();
    private static final Map<String, Typeface> faces = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> fetching = new ConcurrentHashMap<>();
    private static volatile List<String> mine = new ArrayList<>();
    private static volatile String mineWorn = "", questFont = "mono";
    private static volatile int quests, questsGoal = 50;
    private static volatile boolean loaded;
    private static volatile String ownUid, ownChoice;
    private static volatile long ownUntil;

    static void learn(JSONObject root) {
        try {
            JSONArray list = root.optJSONArray("fonts");
            if (list != null) {
                Map<String, Font> built = new LinkedHashMap<>();
                for (int i = 0; i < list.length(); i++) {
                    JSONObject one = list.optJSONObject(i);
                    if (one == null) continue;
                    String id = one.optString("id", "");
                    if (id.isEmpty()) continue;
                    built.put(id, new Font(id, localised(one), one.optString("file", ""), (float) one.optDouble("scale", 1.0)));
                }
                fonts = built;
            }
            JSONObject who = root.optJSONObject("nick_fonts");
            Map<String, String> said = new HashMap<>();
            if (who != null) {
                java.util.Iterator<String> keys = who.keys();
                while (keys.hasNext()) {
                    String uid = keys.next();
                    said.put(uid, who.optString(uid, ""));
                }
            }
            worn = said;
            for (Font font : fonts.values()) if (!font.file.isEmpty()) fetch(font);
        } catch (Throwable error) {
            Diary.note("nick fonts: " + error);
        }
    }

    private static String localised(JSONObject one) {
        int language = Text.language3();
        String wanted = language == 0 ? one.optString("title_ru", "") : language == 1 ? one.optString("title_uk", "") : one.optString("title", "");
        if (!wanted.isEmpty()) return wanted;
        String ru = one.optString("title_ru", "");
        return ru.isEmpty() ? one.optString("title", one.optString("id", "")) : ru;
    }

    static List<Font> all() {
        return new ArrayList<>(fonts.values());
    }

    static Font byId(String id) {
        return id == null || id.isEmpty() ? null : fonts.get(id);
    }

    static String of(String uid) {
        if (uid == null) return null;
        if (uid.equals(ownUid) && android.os.SystemClock.elapsedRealtime() < ownUntil) {
            return ownChoice == null || ownChoice.isEmpty() ? null : ownChoice;
        }
        String id = worn.get(uid);
        return id == null || id.isEmpty() || !fonts.containsKey(id) ? null : id;
    }

    static float scale(String id) {
        Font font = byId(id);
        return font == null ? 1f : font.scale;
    }

    static Typeface typeface(String id) {
        if (id == null) return null;
        Typeface have = faces.get(id);
        if (have != null) return have;
        Font font = fonts.get(id);
        Context context = Kitsune.context();
        if (font == null || context == null) return null;
        try {
            Typeface made;
            if (font.file.isEmpty()) {
                String asset = "hand".equals(id) ? "kitsunet/fonts/caveat.ttf" : "kitsunet/fonts/nick_" + id + ".ttf";
                made = Typeface.createFromAsset(context.getAssets(), asset);
            } else {
                File file = cached(context, font);
                if (!file.isFile()) {
                    fetch(font);
                    return null;
                }
                made = Typeface.createFromFile(file);
            }
            if (made != null) faces.put(id, made);
            return made;
        } catch (Throwable error) {
            Diary.note("nick font " + id + ": " + error);
            return null;
        }
    }

    private static File cached(Context context, Font font) {
        File dir = new File(context.getFilesDir(), "kitsunet_nick_fonts");
        String name = font.file.replaceAll("[^A-Za-z0-9._-]", "_");
        return new File(dir, name);
    }

    private static void fetch(final Font font) {
        final Context context = Kitsune.context();
        if (context == null || fetching.containsKey(font.id)) return;
        final File file = cached(context, font);
        if (file.isFile()) return;
        fetching.put(font.id, Boolean.TRUE);
        Net.away("nick font", () -> {
            try {
                String bare = font.file.contains("?") ? font.file.substring(0, font.file.indexOf('?')) : font.file;
                byte[] raw = Net.bytes(Badges.SERVER + "/font/" + bare);
                if (raw != null && raw.length > 1000) {
                    File dir = file.getParentFile();
                    if (dir != null) dir.mkdirs();
                    File part = new File(file.getPath() + ".part");
                    try (FileOutputStream out = new FileOutputStream(part)) {
                        out.write(raw);
                    }
                    if (part.renameTo(file)) Badges.refresh();
                }
            } catch (Throwable error) {
                Diary.note("nick font fetch " + font.id + ": " + error);
            } finally {
                fetching.remove(font.id);
            }
        });
    }

    static void readMine(JSONObject answer) {
        JSONArray list = answer.optJSONArray("fonts");
        if (list == null) return;
        List<String> built = new ArrayList<>();
        for (int i = 0; i < list.length(); i++) built.add(list.optString(i, ""));
        mine = built;
        mineWorn = answer.optString("font", "");
        quests = answer.optInt("font_quests", quests);
        questsGoal = answer.optInt("font_quests_goal", questsGoal);
        questFont = answer.optString("font_quest_id", questFont);
        loaded = true;
    }

    static boolean loaded() {
        return loaded && !fonts.isEmpty();
    }

    static String questFont() {
        return questFont;
    }

    static int quests() {
        return quests;
    }

    static int questsGoal() {
        return questsGoal;
    }

    static List<String> mine() {
        return new ArrayList<>(mine);
    }

    static String mineWorn() {
        return mineWorn;
    }

    private static volatile String wanted;
    private static boolean saving;

    static void wear(final String id, final Mine.Said then) {
        mineWorn = id;
        wanted = id;
        ownUid = Account.id();
        ownChoice = id;
        ownUntil = android.os.SystemClock.elapsedRealtime() + 5 * 60 * 1000L;
        Badges.tellNow();
        if (saving) return;
        saving = true;
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> send(then), 800);
    }

    private static void send(final Mine.Said then) {
        final String uid = Account.id();
        final String token = Mine.token();
        final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        if (uid == null || token.length() == 0) {
            saving = false;
            if (then != null) then.said(false, Mine.PROVE);
            return;
        }
        final String id = wanted;
        Net.away("nick font: wear", () -> {
            boolean ok = false;
            String trouble = "";
            try {
                Net.Said said = Net.talk(Badges.SERVER + "/font",
                        new JSONObject().put("uid", uid).put("token", token).put("font", id).toString());
                if (said.code == 429) {
                    int wait = new JSONObject(said.body).optInt("wait", 5);
                    main.postDelayed(() -> send(then), (wait + 1) * 1000L);
                    return;
                }
                if (said.ok()) {
                    ok = true;
                    if (id.equals(wanted)) {
                        readMine(new JSONObject(said.body));
                        Badges.refresh();
                    }
                } else if (Mine.asksForProof(said)) {
                    trouble = Mine.PROVE;
                }
            } catch (Throwable error) {
                trouble = String.valueOf(error);
                Diary.note("nick font: wear -- " + error);
            }
            final boolean done = ok;
            final String why = trouble;
            main.post(() -> {
                if (done && !id.equals(wanted)) {
                    send(then);
                    return;
                }
                saving = false;
                if (then != null) then.said(done, why);
            });
        });
    }
}
