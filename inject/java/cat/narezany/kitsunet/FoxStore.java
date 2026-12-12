package cat.narezany.kitsunet;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Everything the Fox features keep, on the device only: the week's counts,
 * the badges earned here, which one is shown, and the reach radar's samples
 * of the person's own videos. No video ids of other people's posts, no
 * texts, nothing about anybody else. "Очистить всё" wipes all of it.
 */
final class FoxStore {

    private FoxStore() {}

    static final String PREFS = "kitsunet_fox";
    static final String KEY_COLLECT = "collect";
    static final String KEY_FIRST_RUN = "first_run";
    static final String KEY_WEEK = "week";           // this week's counts, JSON
    static final String KEY_LAST_WEEK = "last_week"; // the week before, for the Wrapped
    static final String KEY_SAVES_TOTAL = "saves_total";
    static final String KEY_OWNED = "owned";         // badges earned here: {id: {source, at}}
    static final String KEY_SHOWN = "shown";         // id shown beside the name, "" for the default
    static final String KEY_HIDE = "hide_all";
    static final String KEY_WRAPPED_SEEN = "wrapped_seen";
    static final String KEY_RADAR = "radar";         // own videos: {aid: {created, samples:[[t, views]]}}

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static SharedPreferences prefs() {
        Context context = Kitsune.context();
        return context == null ? null : prefs(context);
    }

    static boolean collecting() {
        SharedPreferences p = prefs();
        return p != null && p.getBoolean(KEY_COLLECT, true);
    }

    static void setCollecting(Context context, boolean on) {
        prefs(context).edit().putBoolean(KEY_COLLECT, on).apply();
    }

    /** When this device first ran a build with the Fox badges; set once, never moved. */
    static long firstRun(Context context) {
        SharedPreferences p = prefs(context);
        long known = p.getLong(KEY_FIRST_RUN, 0);
        if (known == 0) {
            known = System.currentTimeMillis();
            p.edit().putLong(KEY_FIRST_RUN, known).apply();
        }
        return known;
    }

    /** "2026-11-23": the local date of the Monday that starts the week a moment belongs to. */
    static String weekKey(long at) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(at);
        int back = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7; // days since Monday
        c.add(Calendar.DAY_OF_MONTH, -back);
        return c.get(Calendar.YEAR) + "-" + (c.get(Calendar.MONTH) + 1) + "-" + c.get(Calendar.DAY_OF_MONTH);
    }

    // ------------------------------------------------------------ the week's counts

    static FoxRules.Week week(Context context) {
        return readWeek(prefs(context).getString(KEY_WEEK, ""), weekKey(System.currentTimeMillis()));
    }

    static FoxRules.Week lastWeek(Context context) {
        String text = prefs(context).getString(KEY_LAST_WEEK, "");
        try {
            return readWeek(text, new JSONObject(text).optString("key"));
        } catch (Throwable ignored) {
            return new FoxRules.Week();
        }
    }

    private static FoxRules.Week readWeek(String text, String wantedKey) {
        FoxRules.Week week = new FoxRules.Week();
        try {
            JSONObject o = new JSONObject(text);
            if (!wantedKey.equals(o.optString("key"))) return week;
            week.sessions = o.optInt("sessions");
            week.nightSessions = o.optInt("night");
            week.views = o.optInt("views");
            week.likes = o.optInt("likes");
            week.saves = o.optInt("saves");
            week.watchMs = o.optLong("watch");
            JSONArray hours = o.optJSONArray("hours");
            if (hours != null) for (int i = 0; i < 24 && i < hours.length(); i++) week.hours[i] = hours.optInt(i);
        } catch (Throwable ignored) {
        }
        return week;
    }

    private static JSONObject writeWeek(FoxRules.Week week, String key) throws Exception {
        JSONObject o = new JSONObject();
        o.put("key", key);
        o.put("sessions", week.sessions);
        o.put("night", week.nightSessions);
        o.put("views", week.views);
        o.put("likes", week.likes);
        o.put("saves", week.saves);
        o.put("watch", week.watchMs);
        JSONArray hours = new JSONArray();
        for (int count : week.hours) hours.put(count);
        o.put("hours", hours);
        return o;
    }

    /** Saves this week's counts; a new week moves the old one to "last week" first. */
    static void saveWeek(Context context, FoxRules.Week week) {
        try {
            SharedPreferences p = prefs(context);
            String key = weekKey(System.currentTimeMillis());
            String stored = p.getString(KEY_WEEK, "");
            SharedPreferences.Editor edit = p.edit();
            if (stored.length() > 0) {
                String storedKey = new JSONObject(stored).optString("key");
                if (!key.equals(storedKey)) edit.putString(KEY_LAST_WEEK, stored);
            }
            edit.putString(KEY_WEEK, writeWeek(week, key).toString()).apply();
        } catch (Throwable error) {
            Diary.note("fox week: " + error);
        }
    }

    static long savesTotal(Context context) {
        return prefs(context).getLong(KEY_SAVES_TOTAL, 0);
    }

    static void addSave(Context context) {
        SharedPreferences p = prefs(context);
        p.edit().putLong(KEY_SAVES_TOTAL, p.getLong(KEY_SAVES_TOTAL, 0) + 1).apply();
    }

    // ------------------------------------------------------------ badges earned here

    static Map<String, FoxRules.Owned> owned(Context context) {
        Map<String, FoxRules.Owned> out = new LinkedHashMap<>();
        try {
            JSONObject o = new JSONObject(prefs(context).getString(KEY_OWNED, "{}"));
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
                String id = it.next();
                JSONObject one = o.getJSONObject(id);
                out.put(id, new FoxRules.Owned(id, FoxBadge.Source.of(one.optString("source")), one.optLong("at")));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** Records a badge earned on this device. Never takes one away. */
    static boolean earn(Context context, String id) {
        try {
            SharedPreferences p = prefs(context);
            JSONObject o = new JSONObject(p.getString(KEY_OWNED, "{}"));
            if (o.has(id)) return false;
            JSONObject one = new JSONObject();
            one.put("source", FoxBadge.Source.EARNED.id);
            one.put("at", System.currentTimeMillis());
            o.put(id, one);
            p.edit().putString(KEY_OWNED, o.toString()).apply();
            return true;
        } catch (Throwable error) {
            Diary.note("fox earn: " + error);
            return false;
        }
    }

    static String shown(Context context) {
        return prefs(context).getString(KEY_SHOWN, "");
    }

    static void setShown(Context context, String id) {
        prefs(context).edit().putString(KEY_SHOWN, id == null ? "" : id).putBoolean(KEY_HIDE, false).apply();
    }

    static boolean hidden(Context context) {
        return prefs(context).getBoolean(KEY_HIDE, false);
    }

    static void setHidden(Context context, boolean hide) {
        prefs(context).edit().putBoolean(KEY_HIDE, hide).apply();
    }

    /**
     * "Очистить всё": the statistics, the radar's samples and the Wrapped's
     * memory. Badges already earned stay -- a badge, once given, is not taken
     * away -- and so does the switch itself.
     */
    static void clearAll(Context context) {
        SharedPreferences p = prefs(context);
        p.edit()
                .remove(KEY_WEEK)
                .remove(KEY_LAST_WEEK)
                .remove(KEY_SAVES_TOTAL)
                .remove(KEY_RADAR)
                .remove(KEY_WRAPPED_SEEN)
                .apply();
    }
}
