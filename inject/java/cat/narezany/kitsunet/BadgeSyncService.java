package cat.narezany.kitsunet;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Where Fox badges meet other people: which badge an account shows, and
 * which badges were handed out by hand. A badge granted by an admin (or won
 * in a giveaway) is believed only when {@link #fetch} says so, never because
 * the device's own storage does -- the device cannot vouch for itself.
 *
 * There is no server yet. {@link Mock} keeps the same shape on the device so
 * the screens and the rules can be built and tested against it.
 * TODO: a real implementation backed by a server.
 */
interface BadgeSyncService {

    /** A badge handed to an account by hand. */
    final class Record {
        final String uid;
        final String id;
        final FoxBadge.Source source;
        final String by;
        final long at;

        Record(String uid, String id, FoxBadge.Source source, String by, long at) {
            this.uid = uid;
            this.id = id;
            this.source = source;
            this.by = by;
            this.at = at;
        }
    }

    /** One line of the admin journal: who did what to whom, and when. */
    final class Entry {
        final String by;
        final String uid;
        final String id;
        final String action; // "grant" or "revoke"
        final FoxBadge.Source source;
        final long at;

        Entry(String by, String uid, String id, String action, FoxBadge.Source source, long at) {
            this.by = by;
            this.uid = uid;
            this.id = id;
            this.action = action;
            this.source = source;
            this.at = at;
        }
    }

    /** Tells others which badge this account shows ("" for none). */
    void publish(String uid, String shownId);

    /** Which badge another account shows, or "" if none or unknown. */
    String shownOf(String uid);

    /** The badges handed to an account by hand. */
    List<Record> fetch(String uid);

    void grant(Record record);

    void revoke(String uid, String id, String by);

    /** The admin journal, newest first. */
    List<Entry> journal();

    /** The stand-in: everything kept in the device's own preferences, nothing sent anywhere. */
    final class Mock implements BadgeSyncService {

        static final Mock INSTANCE = new Mock();
        private static final String PREFS = "kitsunet_fox_sync";

        private SharedPreferences prefs() {
            Context context = Kitsune.context();
            return context == null ? null : context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        }

        private JSONObject read(String key) {
            SharedPreferences p = prefs();
            try {
                return new JSONObject(p == null ? "{}" : p.getString(key, "{}"));
            } catch (Throwable ignored) {
                return new JSONObject();
            }
        }

        private void write(String key, JSONObject value) {
            SharedPreferences p = prefs();
            if (p != null) p.edit().putString(key, value.toString()).apply();
        }

        @Override
        public synchronized void publish(String uid, String shownId) {
            if (uid == null || uid.length() == 0) return;
            try {
                JSONObject shown = read("shown");
                shown.put(uid, shownId == null ? "" : shownId);
                write("shown", shown);
            } catch (Throwable ignored) {
            }
        }

        @Override
        public synchronized String shownOf(String uid) {
            return uid == null ? "" : read("shown").optString(uid, "");
        }

        @Override
        public synchronized List<Record> fetch(String uid) {
            List<Record> out = new ArrayList<>();
            if (uid == null || uid.length() == 0) return out;
            JSONArray list = read("grants").optJSONArray(uid);
            if (list == null) return out;
            for (int i = 0; i < list.length(); i++) {
                JSONObject one = list.optJSONObject(i);
                if (one == null) continue;
                out.add(new Record(uid, one.optString("id"), FoxBadge.Source.of(one.optString("source")),
                        one.optString("by"), one.optLong("at")));
            }
            return out;
        }

        @Override
        public synchronized void grant(Record record) {
            try {
                JSONObject grants = read("grants");
                JSONArray list = grants.optJSONArray(record.uid);
                if (list == null) list = new JSONArray();
                JSONArray kept = new JSONArray();
                for (int i = 0; i < list.length(); i++) {
                    JSONObject one = list.optJSONObject(i);
                    if (one != null && !record.id.equals(one.optString("id"))) kept.put(one);
                }
                JSONObject one = new JSONObject();
                one.put("id", record.id);
                one.put("source", record.source.id);
                one.put("by", record.by);
                one.put("at", record.at);
                kept.put(one);
                grants.put(record.uid, kept);
                write("grants", grants);
                log(new Entry(record.by, record.uid, record.id, "grant", record.source, record.at));
            } catch (Throwable error) {
                Diary.note("fox grant: " + error);
            }
        }

        @Override
        public synchronized void revoke(String uid, String id, String by) {
            try {
                JSONObject grants = read("grants");
                JSONArray list = grants.optJSONArray(uid);
                if (list == null) return;
                JSONArray kept = new JSONArray();
                FoxBadge.Source had = FoxBadge.Source.GRANTED;
                for (int i = 0; i < list.length(); i++) {
                    JSONObject one = list.optJSONObject(i);
                    if (one == null) continue;
                    if (id.equals(one.optString("id"))) had = FoxBadge.Source.of(one.optString("source"));
                    else kept.put(one);
                }
                grants.put(uid, kept);
                write("grants", grants);
                log(new Entry(by, uid, id, "revoke", had, System.currentTimeMillis()));
            } catch (Throwable error) {
                Diary.note("fox revoke: " + error);
            }
        }

        private void log(Entry entry) throws Exception {
            JSONObject root = read("journal");
            JSONArray list = root.optJSONArray("list");
            if (list == null) list = new JSONArray();
            JSONObject one = new JSONObject();
            one.put("by", entry.by);
            one.put("uid", entry.uid);
            one.put("id", entry.id);
            one.put("action", entry.action);
            one.put("source", entry.source.id);
            one.put("at", entry.at);
            list.put(one);
            root.put("list", list);
            write("journal", root);
        }

        @Override
        public synchronized List<Entry> journal() {
            List<Entry> out = new ArrayList<>();
            JSONArray list = read("journal").optJSONArray("list");
            if (list == null) return out;
            for (int i = list.length() - 1; i >= 0; i--) {
                JSONObject one = list.optJSONObject(i);
                if (one == null) continue;
                out.add(new Entry(one.optString("by"), one.optString("uid"), one.optString("id"),
                        one.optString("action"), FoxBadge.Source.of(one.optString("source")), one.optLong("at")));
            }
            return out;
        }
    }
}
