package cat.narezany.kitsunet;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Which Fox badge each account shows, shared through the KitsuneT Worker on
 * Cloudflare (server/cloudflare). Every account may say which of its own
 * earned badges it shows; the Worker accepts only ordinary, earnable badges,
 * so a hand-given or admin badge can never come from here -- those are in
 * fox.json on GitHub. Only the account id and the badge's id are sent.
 */
final class CloudShown {

    private CloudShown() {}

    static final String URL_BASE = "https://kitsunet-badges.sonic-nurali.workers.dev";
    private static final String PREFS = "kitsunet_fox_cloud";
    private static final String KEY_CACHE = "shown";
    private static final String KEY_READ_AT = "read_at";
    private static final String KEY_SENT = "sent";
    private static final long EVERY = 15L * 1000;

    private static SharedPreferences prefs() {
        Context context = Kitsune.context();
        return context == null ? null : context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Tells the Worker which badge this account shows ("" for none), once per change. */
    static void publish(final String uid, final String badge) {
        final SharedPreferences p = prefs();
        if (p == null || uid == null || uid.length() == 0) return;
        final String value = badge == null ? "" : badge;
        FoxBadge known = FoxBadge.byId(value);
        if (value.length() > 0 && known == null) return;
        // a hand-given badge is sent only when the Worker's own list says this account was given it
        if (value.length() > 0 && (known.admin || !known.auto)) {
            boolean granted = false;
            for (BadgeSyncService.Record record : CloudBadgeSync.INSTANCE.fetch(uid)) if (record.id.equals(value)) granted = true;
            if (!granted) return;
        }
        // the Worker takes a badge only from a proved account, signed with its key
        final String token = Mine.token();
        if (token == null || token.length() == 0) return;
        final String sent = uid + ":" + value;
        if (sent.equals(p.getString(KEY_SENT, ""))) return;
        Net.away("fox publish", () -> {
            try {
                JSONObject body = new JSONObject();
                body.put("uid", uid);
                body.put("badge", value);
                body.put("token", token);
                HttpURLConnection link = (HttpURLConnection) new URL(URL_BASE + "/publish").openConnection();
                link.setRequestMethod("POST");
                link.setDoOutput(true);
                link.setConnectTimeout(15000);
                link.setReadTimeout(15000);
                link.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream out = link.getOutputStream()) {
                    out.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
                int code = link.getResponseCode();
                if (code / 100 == 2) p.edit().putString(KEY_SENT, sent).apply();
                else Diary.note("fox publish: Worker said " + code);
                link.disconnect();
            } catch (Throwable error) {
                Diary.note("fox publish: " + error);
            }
        });
    }

    /** Every account's shown badge as last read; asks again in the background when old. */
    static Map<String, String> all() {
        Map<String, String> out = new LinkedHashMap<>();
        SharedPreferences p = prefs();
        if (p == null) return out;
        try {
            JSONObject shown = new JSONObject(p.getString(KEY_CACHE, "{}"));
            for (Iterator<String> it = shown.keys(); it.hasNext(); ) {
                String uid = it.next();
                out.put(uid, shown.optString(uid, ""));
            }
        } catch (Throwable ignored) {
        }
        if (System.currentTimeMillis() - p.getLong(KEY_READ_AT, 0) > EVERY) refresh(p);
        return out;
    }

    private static void refresh(final SharedPreferences p) {
        p.edit().putLong(KEY_READ_AT, System.currentTimeMillis()).apply();
        Net.away("fox shown", () -> {
            byte[] body = Net.bytes(URL_BASE + "/shown");
            if (body == null) return;
            try {
                JSONObject root = new JSONObject(new String(body, StandardCharsets.UTF_8));
                JSONObject shown = root.optJSONObject("shown");
                if (shown == null) return;
                p.edit().putString(KEY_CACHE, shown.toString()).apply();
                Badges.refresh();
            } catch (Throwable error) {
                Diary.note("fox shown unreadable: " + error);
            }
        });
    }
}
