package cat.narezany.kitsunet;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/**
 * The Fox badges on the device: awarding the ones the rules allow, putting
 * the chosen one beside the name through {@link Badges}, and their pictures.
 */
final class FoxBadges {

    private FoxBadges() {}

    /** A badge picture's path: "fox:night" is assets/kitsunet/fox/night.png. */
    static final String SCHEME = "fox:";

    /** fox.json in the free badge repository on GitHub; the on-device mock only if none is set up. */
    static BadgeSyncService sync() {
        // the KitsuneT Worker on Cloudflare: read by everybody, written by the owner with their proof's key
        return CloudBadgeSync.INSTANCE;
    }

    /**
     * Every badge this account has: the ones earned on this device, and the
     * ones handed out by hand as the fetched record has them (never as the
     * device's own storage would claim).
     */
    static Map<String, FoxRules.Owned> all(Context context) {
        Map<String, FoxRules.Owned> out = new LinkedHashMap<>();
        for (FoxRules.Owned one : FoxStore.owned(context).values()) {
            FoxBadge badge = FoxBadge.byId(one.id);
            if (badge != null && !badge.admin && one.source == FoxBadge.Source.EARNED) out.put(one.id, one);
        }
        String uid = Account.liveId();
        Set<String> fetched = new HashSet<>();
        List<BadgeSyncService.Record> records = sync().fetch(uid);
        for (BadgeSyncService.Record record : records) fetched.add(record.id);
        for (BadgeSyncService.Record record : records) {
            FoxRules.Owned one = new FoxRules.Owned(record.id, record.source, record.at);
            if (FoxRules.trusted(one, fetched) && !out.containsKey(record.id)) out.put(record.id, one);
        }
        return out;
    }

    /** Awards what the rules allow right now. Returns the badges that are new. */
    static List<String> evaluate(Context context) {
        List<String> fresh = new ArrayList<>();
        try {
            FoxRules.Week week = FoxStore.week(context);
            long saves = FoxStore.savesTotal(context);
            long firstRun = FoxStore.firstRun(context);
            for (String id : FoxRules.autoEarned(week, saves, firstRun, TimeZone.getDefault())) {
                if (FoxStore.earn(context, id)) fresh.add(id);
            }
            if (FoxRules.nine(FoxStore.owned(context), FoxBadge.CATALOG)) {
                if (FoxStore.earn(context, FoxBadge.NINE)) fresh.add(FoxBadge.NINE);
            }
            if (!fresh.isEmpty()) {
                Diary.note("fox badges earned: " + fresh);
                republish(context);
            }
        } catch (Throwable error) {
            Diary.note("fox evaluate: " + error);
        }
        return fresh;
    }

    /** The badge beside the name: the one chosen if still owned, else the rarest; null if hidden. */
    static String shownId(Context context) {
        if (FoxStore.hidden(context)) return null;
        Map<String, FoxRules.Owned> owned = all(context);
        String chosen = FoxStore.shown(context);
        if (chosen.length() > 0 && owned.containsKey(chosen)) return chosen;
        return FoxRules.defaultShown(owned.values());
    }

    /** Tells the sync service and the name drawing that the shown badge changed. */
    static void republish(Context context) {
        try {
            String uid = Account.liveId();
            String shown = shownId(context);
            if (uid != null && uid.length() > 0) {
                sync().publish(uid, shown == null ? "" : shown);
                CloudShown.publish(uid, shown == null ? "" : shown);
            }
            Badges.refresh();
        } catch (Throwable error) {
            Diary.note("fox publish: " + error);
        }
    }

    /**
     * KitsuneT's local badge list with the Fox badges added: the one this
     * account shows, and the ones other accounts show as the sync service
     * reports them. Called by {@link Badges} whenever it reads the local list.
     */
    static byte[] withFox(byte[] json) {
        try {
            Context context = Kitsune.context();
            if (context == null) return json;
            JSONObject root = new JSONObject(new String(json, "UTF-8"));
            JSONArray list = root.optJSONArray("badges");
            if (list == null) return json;
            Map<String, List<String>> wearers = new HashMap<>();
            String me = Account.liveId();
            String mine = shownId(context);
            if (me != null && me.length() > 0 && mine != null) add(wearers, mine, me);
            // other accounts, as fox.json has them; a hand-given or admin badge only with its grant behind it
            Map<String, List<BadgeSyncService.Record>> given = CloudBadgeSync.INSTANCE.all();
            Set<String> placed = new HashSet<>();
            // everybody else's own choice, as the Worker has it; a hand-given badge only with its grant behind it
            for (Map.Entry<String, String> one : CloudShown.all().entrySet()) {
                String uid = one.getKey();
                if (uid.equals(me)) continue;
                FoxBadge badge = FoxBadge.byId(one.getValue());
                if (badge == null) continue;
                if (badge.admin || !badge.auto) {
                    boolean granted = false;
                    List<BadgeSyncService.Record> theirGrants = given.get(uid);
                    if (theirGrants != null) for (BadgeSyncService.Record r : theirGrants) if (r.id.equals(badge.id)) granted = true;
                    if (!granted) continue;
                }
                add(wearers, badge.id, uid);
                placed.add(uid);
            }
            // those given a badge by hand who have not chosen one: the rarest they were given
            for (Map.Entry<String, List<BadgeSyncService.Record>> one : given.entrySet()) {
                String uid = one.getKey();
                if (uid.equals(me) || placed.contains(uid)) continue;
                List<FoxRules.Owned> theirs = new ArrayList<>();
                for (BadgeSyncService.Record r : one.getValue()) theirs.add(new FoxRules.Owned(r.id, r.source, r.at));
                String best = FoxRules.defaultShown(theirs);
                if (best != null) add(wearers, best, uid);
            }
            for (Map.Entry<String, List<String>> one : wearers.entrySet()) {
                FoxBadge badge = FoxBadge.byId(one.getKey());
                if (badge == null) continue;
                JSONObject entry = new JSONObject();
                entry.put("id", "fox_" + badge.id);
                entry.put("image", SCHEME + badge.asset);
                // the admin badges' pictures are stand-ins, painted in their rarity's colour;
                // every other Fox badge keeps its own colours
                if (badge.admin) entry.put("colour", String.format("#%06X", badge.rarity.colour & 0xFFFFFF));
                entry.put("title_ru", badge.title);
                entry.put("title", badge.title);
                entry.put("text_ru", badge.description);
                entry.put("text", badge.description);
                entry.put("button_ru", "Понятно");
                entry.put("button", "Понятно");
                JSONArray users = new JSONArray();
                for (String uid : one.getValue()) users.put(uid);
                entry.put("users", users);
                list.put(entry);
            }
            return root.toString().getBytes("UTF-8");
        } catch (Throwable error) {
            Diary.note("fox badges into the list: " + error);
            return json;
        }
    }

    private static void add(Map<String, List<String>> wearers, String badge, String uid) {
        List<String> list = wearers.get(badge);
        if (list == null) {
            list = new ArrayList<>();
            wearers.put(badge, list);
        }
        if (!list.contains(uid)) list.add(uid);
    }

    // ------------------------------------------------------------ pictures

    private static final Map<String, Bitmap> pictures = new HashMap<>();

    /** A Fox badge's picture out of the apk's own assets: nothing is fetched. */
    static Bitmap picture(Context context, String path) {
        if (path == null || !path.startsWith(SCHEME) || context == null) return null;
        synchronized (pictures) {
            Bitmap known = pictures.get(path);
            if (known != null) return known;
        }
        String name = path.substring(SCHEME.length());
        if (!name.matches("[a-z_]+")) return null;
        try (InputStream in = context.getAssets().open("kitsunet/fox/" + name + ".png")) {
            Bitmap drawn = BitmapFactory.decodeStream(in);
            if (drawn != null) synchronized (pictures) {
                pictures.put(path, drawn);
            }
            return drawn;
        } catch (Throwable error) {
            Diary.note("fox picture " + name + ": " + error);
            return null;
        }
    }

    static Bitmap picture(Context context, FoxBadge badge) {
        return badge == null ? null : picture(context, SCHEME + badge.asset);
    }
}
