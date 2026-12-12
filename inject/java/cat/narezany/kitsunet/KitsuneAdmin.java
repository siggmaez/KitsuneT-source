package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * KitsuneT's own admin panel: who can grant a badge, and how.
 *
 * There is no server of ours running anywhere -- granting a badge edits a
 * small, public, free file (a GitHub repository, read by everybody's app and
 * written only by whoever holds the token typed in here). The account that
 * sees this row is fixed in {@link #UID}; the token that can write to the
 * file is typed in once on that account's own phone and kept in its own
 * preferences, never compiled into the app anybody else downloads.
 */
final class KitsuneAdmin {

    private KitsuneAdmin() {}

    /**
     * The account id that is offered this row. A uid, not an @handle --
     * open KitsuneT's own settings, Diagnostics, while signed in on the
     * account that should hold it, and paste what it says here.
     */
    static final String UID = "7530386370533180421";

    /**
     * Where the free badge feed lives: "owner/repo" of a small, public
     * repository holding nothing but a badges.json. Create it once on
     * GitHub, public, with that one file, and put its path here.
     */
    static final String REPO = "siggmaez/KitsuneT-badges";

    /** The branch the feed is read from and written to. */
    static final String BRANCH = "main";

    /** The file inside that repository. */
    static final String PATH = "badges.json";

    private static final String PREFS = "kitsunet_admin";
    private static final String KEY_TOKEN = "github_token";

    static boolean isAdmin() {
        if (UID.length() == 0) return false;
        String mine = Account.id();
        return mine != null && (mine.equals(UID) || FoxConfig.admin(mine));
    }

    static boolean configured() {
        return REPO.length() > 0 && REPO.indexOf('/') > 0;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String token(Context context) {
        return prefs(context).getString(KEY_TOKEN, "");
    }

    static void setToken(Context context, String token) {
        prefs(context).edit().putString(KEY_TOKEN, token.trim()).apply();
    }

    // ---------------------------------------------------------------- panel

    /** The one admin panel there is now: {@link FoxAdmin}, which also writes the badges this file holds. */
    static void open(final Activity activity) {
        FoxAdmin.open(activity);
    }

    /** Which of this file's badges a Fox admin badge is, or null. */
    static String legacyId(String foxId) {
        if (FoxBadge.CREATOR.equals(foxId)) return "creator";
        if (FoxBadge.SUPPORTER.equals(foxId)) return "supporter";
        if (FoxBadge.CREATOR_FRIEND.equals(foxId)) return "friend";
        return null;
    }

    /**
     * Gives or takes one of this file's badges, with the token kept on the phone,
     * off the main thread; for the unified panel, which has its own window.
     */
    static void legacy(Context context, final String foxId, final String uid, final boolean grant) {
        final String id = legacyId(foxId);
        final String token = token(context);
        if (id == null || token.length() == 0 || !configured()) return;
        Net.away("kitsunet admin", () -> {
            try {
                Current file = get(token);
                JSONObject root = file.body.length() == 0 ? new JSONObject().put("badges", new JSONArray())
                        : new JSONObject(file.body);
                JSONArray badges = root.optJSONArray("badges");
                if (badges == null) { badges = new JSONArray(); root.put("badges", badges); }
                edit(badges, id, uid, grant);
                put(token, root.toString(2), file.sha);
                Badges.refresh();
            } catch (Throwable error) {
                Diary.note("kitsunet admin: " + error);
                Screen.say("badges.json: не вышло — " + error.getMessage());
            }
        });
    }

    @SuppressWarnings("unused")
    private static void openOld(final Activity activity) {
        final Skin skin = Skin.remembered(activity);
        final Panel panel = Panel.with(activity, skin, "KitsuneT: админка")
                .subtitle("Значки KitsuneT (создатель, саппортер, друг), в свободном, публичном файле. "
                        + "Токен хранится только на этом телефоне.");

        final android.widget.EditText tokenField = panel.field("Токен GitHub (contents: read & write)");
        tokenField.setText(token(activity));

        final android.widget.EditText uidField = panel.field("UID аккаунта");

        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER);
        String[] ids = {"creator", "supporter", "friend"};
        String[] names = {"Создатель", "Саппортер", "Друг"};
        final String[] chosen = {ids[0]};
        final TextView[] labels = new TextView[ids.length];
        for (int i = 0; i < ids.length; i++) {
            final int at = i;
            TextView label = new TextView(activity);
            label.setText(names[i]);
            label.setTextColor(at == 0 ? Accent.colour() : skin.text);
            label.setPadding(dp(activity, 14), dp(activity, 10), dp(activity, 14), dp(activity, 10));
            label.setOnClickListener(v -> {
                chosen[0] = ids[at];
                for (int j = 0; j < labels.length; j++) labels[j].setTextColor(j == at ? Accent.colour() : skin.text);
            });
            labels[i] = label;
            row.addView(label);
        }
        panel.view(row);

        panel.primary("Выдать", () -> act(activity, tokenField, uidField, chosen[0], true));
        panel.quiet("Забрать", () -> act(activity, tokenField, uidField, chosen[0], false));
        panel.quiet(Text.CANCEL, null).show();
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static void act(Activity activity, android.widget.EditText tokenField,
                             android.widget.EditText uidField, String badgeId, boolean grant) {
        final String token = tokenField.getText().toString().trim();
        final String uid = uidField.getText().toString().trim();
        if (token.length() == 0 || uid.length() == 0) {
            Screen.say("Нужны токен и UID");
            return;
        }
        setToken(activity, token);
        final Context application = activity.getApplicationContext();
        Net.away("kitsunet admin", () -> {
            try {
                Current file = get(token);
                JSONObject root = file.body.length() == 0 ? new JSONObject().put("badges", new JSONArray())
                        : new JSONObject(file.body);
                JSONArray badges = root.optJSONArray("badges");
                if (badges == null) { badges = new JSONArray(); root.put("badges", badges); }
                edit(badges, badgeId, uid, grant);
                put(token, root.toString(2), file.sha);
                Screen.say(grant ? "Выдано" : "Забрано");
                Badges.refresh();
            } catch (Throwable error) {
                Diary.note("kitsunet admin: " + error);
                Screen.say("Не вышло: " + error.getMessage());
            }
        });
    }

    /** Add or remove one uid from the one badge with this id, making the badge if it is missing. */
    private static void edit(JSONArray badges, String id, String uid, boolean grant) throws Exception {
        JSONObject found = null;
        for (int i = 0; i < badges.length(); i++) {
            JSONObject one = badges.optJSONObject(i);
            if (one != null && id.equals(one.optString("id", ""))) { found = one; break; }
        }
        if (found == null) {
            if (!grant) return;
            found = new JSONObject().put("id", id).put("users", new JSONArray());
            badges.put(found);
        }
        JSONArray users = found.optJSONArray("users");
        if (users == null) { users = new JSONArray(); found.put("users", users); }
        boolean has = false;
        JSONArray kept = new JSONArray();
        for (int i = 0; i < users.length(); i++) {
            String one = users.optString(i, "");
            if (one.equals(uid)) { has = true; if (grant) kept.put(one); continue; }
            kept.put(one);
        }
        if (grant && !has) kept.put(uid);
        found.put("users", kept);
    }

    // ----------------------------------------------------------- the file

    private static final class Current {
        final String body;
        final String sha;
        Current(String body, String sha) { this.body = body; this.sha = sha; }
    }

    private static String api(String path) {
        return "https://api.github.com/repos/" + REPO + "/contents/" + path + "?ref=" + BRANCH;
    }

    private static Current get(String token) throws IOException {
        if (!configured()) throw new IOException("KitsuneAdmin.REPO is not set up yet");
        try {
            HttpURLConnection connection = (HttpURLConnection) new URL(api(PATH)).openConnection();
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(15000);
            int code = connection.getResponseCode();
            if (code == 404) return new Current("", null);
            if (code / 100 != 2) throw new IOException("GitHub said " + code);
            JSONObject said = new JSONObject(read(connection.getInputStream()));
            String content = said.optString("content", "");
            String body = content.length() == 0 ? "" :
                    new String(Base64.decode(content.replace("\n", ""), Base64.DEFAULT), StandardCharsets.UTF_8);
            return new Current(body, said.optString("sha", null));
        } catch (org.json.JSONException malformed) {
            throw new IOException(malformed);
        }
    }

    private static void put(String token, String body, String sha) throws IOException {
        JSONObject payload = new JSONObject();
        try {
            payload.put("message", "KitsuneT admin: update badges.json");
            payload.put("branch", BRANCH);
            payload.put("content", Base64.encodeToString(body.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP));
            if (sha != null) payload.put("sha", sha);
        } catch (Exception impossible) {
            throw new IOException(impossible);
        }
        HttpURLConnection connection = (HttpURLConnection) new URL(api(PATH)).openConnection();
        connection.setRequestProperty("Authorization", "Bearer " + token);
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        connection.setRequestMethod("PUT");
        connection.setDoOutput(true);
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(15000);
        byte[] raw = payload.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream out = connection.getOutputStream()) {
            out.write(raw);
        }
        int code = connection.getResponseCode();
        if (code / 100 != 2) throw new IOException("GitHub said " + code + ": " + read(connection.getErrorStream()));
    }

    private static String read(InputStream in) throws IOException {
        if (in == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int got;
        while ((got = in.read(buffer)) != -1) out.write(buffer, 0, got);
        return out.toString("UTF-8");
    }
}
