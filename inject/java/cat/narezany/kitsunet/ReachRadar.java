package cat.narezany.kitsunet;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/**
 * "Радар охватов": how the person's own videos are doing against their own
 * usual numbers. Only their own videos, kept only on the device, nothing
 * sent anywhere. The samples are taken whenever the app shows one of their
 * videos (at most once an hour, for the first 48 hours), so a video that is
 * never opened in that time has fewer of them.
 */
final class ReachRadar {

    private ReachRadar() {}

    /** At most this many of the person's videos are remembered. */
    private static final int KEPT = 30;

    /** One of the person's own videos, as the radar remembers it. */
    static final class Video {
        final String aid;
        final long created;
        final List<long[]> samples = new ArrayList<>(); // {time, views}

        Video(String aid, long created) {
            this.aid = aid;
            this.created = created;
        }

        /** Views at the end of the first day: the last sample taken within it, or null. */
        Long firstDay() {
            Long best = null;
            for (long[] s : samples) if (s[0] - created <= FoxConfig.RADAR_BASELINE_MS) best = s[1];
            return best;
        }

        long latest() {
            return samples.isEmpty() ? 0 : samples.get(samples.size() - 1)[1];
        }

        boolean dayOld() {
            return System.currentTimeMillis() - created >= FoxConfig.RADAR_BASELINE_MS;
        }

        List<Long> counts() {
            List<Long> out = new ArrayList<>();
            for (long[] s : samples) out.add(s[1]);
            return out;
        }
    }

    private static boolean own(Object post) {
        String me = Account.liveId();
        if (me == null || me.length() == 0) return false;
        Object author = NativeRead.get(post, "getAuthor");
        return me.equals(NativeRead.string(NativeRead.get(author, "getUid")));
    }

    /** A video was shown: if it is the person's own and young enough, its views are noted. */
    static void seen(Context context, Object post) {
        try {
            if (!FoxStore.collecting() || !own(post)) return;
            String aid = NativeRead.aid(post);
            long created = NativeRead.number(NativeRead.get(post, "getCreateTime")) * 1000L;
            long views = NativeRead.number(NativeRead.get(NativeRead.get(post, "getStatistics"), "getPlayCount"));
            if (aid.length() == 0 || created <= 0) return;
            long now = System.currentTimeMillis();
            if (now - created > FoxConfig.RADAR_WATCH_MS) return;
            SharedPreferences p = FoxStore.prefs(context);
            JSONObject all = new JSONObject(p.getString(FoxStore.KEY_RADAR, "{}"));
            JSONObject one = all.optJSONObject(aid);
            if (one == null) {
                one = new JSONObject();
                one.put("created", created);
                one.put("samples", new JSONArray());
            }
            JSONArray samples = one.getJSONArray("samples");
            if (samples.length() > 0) {
                JSONArray last = samples.getJSONArray(samples.length() - 1);
                if (now - last.getLong(0) < FoxConfig.RADAR_SAMPLE_EVERY_MS) return;
            }
            JSONArray sample = new JSONArray();
            sample.put(now);
            sample.put(views);
            samples.put(sample);
            all.put(aid, one);
            trim(all);
            p.edit().putString(FoxStore.KEY_RADAR, all.toString()).apply();
        } catch (Throwable error) {
            Diary.note("radar: " + error);
        }
    }

    private static void trim(JSONObject all) {
        if (all.length() <= KEPT) return;
        String oldest = null;
        long when = Long.MAX_VALUE;
        for (Iterator<String> it = all.keys(); it.hasNext(); ) {
            String aid = it.next();
            long created = all.optJSONObject(aid).optLong("created");
            if (created < when) {
                when = created;
                oldest = aid;
            }
        }
        if (oldest != null) all.remove(oldest);
    }

    /** The person's videos the radar knows, oldest first. */
    static List<Video> videos(Context context) {
        List<Video> out = new ArrayList<>();
        try {
            JSONObject all = new JSONObject(FoxStore.prefs(context).getString(FoxStore.KEY_RADAR, "{}"));
            for (Iterator<String> it = all.keys(); it.hasNext(); ) {
                String aid = it.next();
                JSONObject one = all.getJSONObject(aid);
                Video video = new Video(aid, one.getLong("created"));
                JSONArray samples = one.getJSONArray("samples");
                for (int i = 0; i < samples.length(); i++) {
                    JSONArray s = samples.getJSONArray(i);
                    video.samples.add(new long[]{s.getLong(0), s.getLong(1)});
                }
                out.add(video);
            }
        } catch (Throwable ignored) {
        }
        Collections.sort(out, new Comparator<Video>() {
            @Override
            public int compare(Video a, Video b) {
                return Long.compare(a.created, b.created);
            }
        });
        return out;
    }

    /** First-day views of the videos made before [video], oldest first. */
    static List<Long> earlier(List<Video> all, Video video) {
        List<Long> out = new ArrayList<>();
        for (Video other : all) {
            if (other.created >= video.created) continue;
            Long day = other.firstDay();
            if (day != null) out.add(day);
        }
        return out;
    }

    /**
     * The verdict on one video. A video less than a day old cannot be set
     * against first-day numbers yet, so it is "Недостаточно данных" until then.
     * The app does not tell where views came from, so that test is not used.
     */
    static ReachMath.Status status(List<Video> all, Video video) {
        if (!video.dayOld()) return ReachMath.Status.UNKNOWN;
        Long day = video.firstDay();
        if (day == null) return ReachMath.Status.UNKNOWN;
        return ReachMath.status(day, earlier(all, video), null, video.counts());
    }

    static Video find(List<Video> all, String aid) {
        for (Video video : all) if (video.aid.equals(aid)) return video;
        return null;
    }
}
