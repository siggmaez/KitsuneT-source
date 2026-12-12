package cat.narezany.kitsunet;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

final class MargyId {
    private MargyId() {}

    interface TicketDone {
        void done(String url, String trouble);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String KEY_UID = "margyid_uid";
    private static final String KEY_LINKED = "margyid_linked";
    private static final String KEY_USER = "margyid_user";
    private static final String KEY_NAME = "margyid_name";
    private static final String KEY_STATUS = "margyid_status";

    private static volatile String cachedUid = "";
    private static volatile boolean cachedLinked;
    private static volatile String cachedUsername = "";
    private static volatile String cachedDisplay = "";
    private static volatile String cachedStatus = "active";
    private static volatile boolean loaded;

    private static SharedPreferences prefs() {
        Context c = Kitsune.context();
        return c == null ? null : c.getSharedPreferences(Kitsune.PREFS, Context.MODE_PRIVATE);
    }

    private static void load() {
        String uid = Account.id();
        if (uid == null || uid.length() == 0) {
            cachedUid = "";
            cachedLinked = false;
            cachedUsername = "";
            cachedDisplay = "";
            cachedStatus = "active";
            return;
        }
        if (loaded && uid.equals(cachedUid)) return;
        SharedPreferences p = prefs();
        if (p != null && uid.equals(p.getString(KEY_UID, ""))) {
            cachedUid = uid;
            cachedLinked = p.getBoolean(KEY_LINKED, false);
            cachedUsername = p.getString(KEY_USER, "");
            cachedDisplay = p.getString(KEY_NAME, "");
            cachedStatus = p.getString(KEY_STATUS, "active");
        } else {
            cachedUid = uid;
            cachedLinked = false;
            cachedUsername = "";
            cachedDisplay = "";
            cachedStatus = "active";
        }
        loaded = true;
    }

    private static void save(String uid, boolean linked, JSONObject acc) {
        cachedUid = uid;
        cachedLinked = linked;
        cachedUsername = linked && acc != null ? acc.optString("username", "") : "";
        cachedDisplay = linked && acc != null ? acc.optString("display_name", "") : "";
        cachedStatus = linked && acc != null ? acc.optString("status", "active") : "active";
        loaded = true;
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit()
                    .putString(KEY_UID, uid)
                    .putBoolean(KEY_LINKED, cachedLinked)
                    .putString(KEY_USER, cachedUsername)
                    .putString(KEY_NAME, cachedDisplay)
                    .putString(KEY_STATUS, cachedStatus)
                    .apply();
        }
    }

    static boolean linked() {
        load();
        return cachedLinked;
    }

    static String username() {
        load();
        return cachedUsername;
    }

    static String displayName() {
        load();
        return cachedDisplay;
    }

    static boolean deactivated() {
        load();
        return cachedLinked && !"active".equals(cachedStatus);
    }

    static void clear() {
        cachedLinked = false;
        cachedUsername = "";
        cachedDisplay = "";
        cachedStatus = "active";
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit()
                    .remove(KEY_UID)
                    .remove(KEY_LINKED)
                    .remove(KEY_USER)
                    .remove(KEY_NAME)
                    .remove(KEY_STATUS)
                    .apply();
        }
    }

    static void ask(final Runnable then) {
        final String uid = Account.id();
        final String token = Mine.token();
        if (uid == null || uid.length() == 0 || token.length() == 0) {
            if (then != null) MAIN.post(then);
            return;
        }
        Net.away("margyid status", () -> {
            try {
                Net.Said said = Net.talk(Badges.SERVER + "/margyid/status",
                        new JSONObject().put("uid", uid).put("token", token).toString());
                if (said.ok()) {
                    JSONObject body = new JSONObject(said.body);
                    save(uid, body.optBoolean("linked", false), body.optJSONObject("account"));
                } else {
                    Mine.asksForProof(said);
                }
            } catch (Throwable error) {
                Diary.note("margyid status: " + error);
            }
            if (then != null) MAIN.post(then);
        });
    }

    static void ticket(final TicketDone done) {
        final String uid = Account.id();
        final String token = Mine.token();
        if (uid == null || uid.length() == 0 || token.length() == 0) {
            MAIN.post(() -> done.done(null, Mine.PROVE));
            return;
        }
        final String handle = Account.profileHandle();
        final String nickname = Account.profileName();
        final String avatar = Account.profileAvatar();
        Net.away("margyid ticket", () -> {
            String url = null;
            String trouble = Local.of("Не получилось связаться с Margy ID. Попробуй позже.");
            try {
                JSONObject req = new JSONObject()
                        .put("uid", uid)
                        .put("token", token);
                if (handle != null && handle.length() > 0) req.put("handle", handle);
                if (nickname != null && nickname.length() > 0) req.put("nickname", nickname);
                if (avatar != null && avatar.length() > 0) req.put("avatar", avatar);
                Net.Said said = Net.talk(Badges.SERVER + "/margyid/ticket", req.toString());
                if (said.ok()) {
                    JSONObject body = new JSONObject(said.body);
                    url = body.optString("url", "");
                    save(uid, body.optBoolean("linked", false), body.optJSONObject("account"));
                    if (url.length() > 0) trouble = null;
                } else if (Mine.asksForProof(said)) {
                    trouble = Mine.PROVE;
                }
            } catch (Throwable error) {
                Diary.note("margyid ticket: " + error);
            }
            final String open = url;
            final String why = trouble;
            MAIN.post(() -> done.done(open, why));
        });
    }
}
