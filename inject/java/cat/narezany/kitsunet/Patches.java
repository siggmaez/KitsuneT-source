package cat.narezany.kitsunet;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class Patches {
    private Patches() {}

    private static final String KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEZbO8iD9xBEP83HjqO0o6znJCVqji4mOMpq53dMBBZmf5QuO8fUFcntYDkILJgSrIi3SwQJmLuqfKG4jYJM49Yw==";
    private static final String PREFS = "kitsunet_patches";
    private static final long EVERY = 30 * 60_000L;
    private static final String SWITCH = "patches_on";
    private static volatile long last;
    private static volatile boolean busy;

    static boolean on() {
        Context context = Kitsune.context();
        return context == null || context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(SWITCH, true);
    }

    static void set(Context context, boolean value) {
        final Context app = context.getApplicationContext();
        SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(SWITCH, value).apply();
        if (value) {
            last = 0;
            sync(app);
            return;
        }
        Net.away("patches off", () -> {
            for (String id : new java.util.ArrayList<>(prefs.getAll().keySet())) {
                if (id.equals(SWITCH)) continue;
                Plugins.removePatch(app, id);
                prefs.edit().remove(id).apply();
            }
            File[] left = Plugins.patchHome(app).listFiles();
            if (left != null) for (File folder : left) Plugins.removePatch(app, folder.getName());
        });
    }

    static void sync(final Context context) {
        long now = System.currentTimeMillis();
        if (context == null || busy || now - last < EVERY || !on()) return;
        busy = true;
        last = now;
        final Context app = context.getApplicationContext();
        Net.away("patches", () -> {
            try {
                run(app);
            } catch (Throwable error) {
                HookStatus.failed("patches", "sync", error);
                Diary.note("patches: " + error);
            } finally {
                busy = false;
            }
        });
    }

    private static void run(Context app) throws Exception {
        String said = Net.text(Badges.SERVER + "/patches?mod=" + android.net.Uri.encode(Version.MOD));
        if (said == null) return;
        JSONArray list = new JSONObject(said).optJSONArray("patches");
        if (list == null) return;
        SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> wanted = new HashSet<>();
        for (int i = 0; i < list.length(); i++) {
            JSONObject one = list.optJSONObject(i);
            if (one == null) continue;
            String id = one.optString("id"), version = one.optString("version"), mod = one.optString("mod"),
                    sha = one.optString("sha256").toLowerCase(java.util.Locale.ROOT), sig = one.optString("sig"),
                    url = one.optString("url");
            if (!id.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,79}") || !mod.equals(Version.MOD)) continue;
            if (!signed(id + "\n" + version + "\n" + mod + "\n" + sha, sig)) {
                HookStatus.missing("patches", id, "bad signature");
                continue;
            }
            wanted.add(id);
            if ((version + "|" + sha).equals(prefs.getString(id, ""))) continue;
            File into = new File(app.getCacheDir(), "patch-" + id + ".mtp");
            try {
                if (!Net.download(url, into, null)) continue;
                byte[] raw = Net.read(into);
                if (raw == null || !PluginAudit.sha256(raw).equalsIgnoreCase(sha)) {
                    HookStatus.missing("patches", id, "file does not match");
                    continue;
                }
                Plugins.installPatch(app, into, id);
                prefs.edit().putString(id, version + "|" + sha).apply();
                HookStatus.bound("patches", id + " " + version);
            } finally {
                into.delete();
            }
        }
        for (Map.Entry<String, ?> held : prefs.getAll().entrySet()) {
            if (held.getKey().equals(SWITCH) || wanted.contains(held.getKey())) continue;
            Plugins.removePatch(app, held.getKey());
            prefs.edit().remove(held.getKey()).apply();
            Diary.note("patch removed: " + held.getKey());
        }
        File[] left = Plugins.patchHome(app).listFiles();
        if (left != null) for (File folder : left) {
            if (!prefs.contains(folder.getName()) || folder.getName().equals(SWITCH)) Plugins.removePatch(app, folder.getName());
        }
    }

    private static boolean signed(String message, String signature) {
        try {
            PublicKey key = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(Base64.decode(KEY, Base64.DEFAULT)));
            Signature check = Signature.getInstance("SHA256withECDSA");
            check.initVerify(key);
            check.update(message.getBytes("UTF-8"));
            return check.verify(Base64.decode(signature, Base64.DEFAULT));
        } catch (Throwable error) {
            return false;
        }
    }
}
