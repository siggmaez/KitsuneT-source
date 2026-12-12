package cat.narezany.kitsunet;

import org.json.JSONObject;

final class Tune {
    static final String TIKTOK = "tt", SOUNDCLOUD = "sc", YOUTUBE = "yt";

    final String source;
    final String id;
    String title;
    String artist;
    String cover;
    long duration;
    String stream;
    long streamAt;
    String file;
    String extra;
    String agent;
    boolean hls;

    Tune(String source, String id) {
        this.source = source;
        this.id = id;
    }

    String key() {
        return source + ":" + id;
    }

    String sourceName() {
        if (YOUTUBE.equals(source)) return "YouTube Music";
        if (SOUNDCLOUD.equals(source)) return "SoundCloud";
        return "TikTok";
    }

    boolean offline() {
        return file != null && new java.io.File(file).length() > 0;
    }

    String line() {
        String who = artist == null ? "" : artist.trim();
        return who.length() > 0 ? who : sourceName();
    }

    JSONObject json() {
        JSONObject out = new JSONObject();
        try {
            out.put("s", source).put("id", id).put("t", title == null ? "" : title).put("a", artist == null ? "" : artist)
                    .put("c", cover == null ? "" : cover).put("d", duration);
            if (file != null) out.put("f", file);
            if (extra != null) out.put("x", extra);
        } catch (Throwable ignored) {
        }
        return out;
    }

    static Tune from(JSONObject in) {
        if (in == null) return null;
        String source = in.optString("s"), id = in.optString("id");
        if (source.isEmpty() || id.isEmpty()) return null;
        Tune tune = new Tune(source, id);
        tune.title = in.optString("t");
        tune.artist = in.optString("a");
        tune.cover = in.optString("c");
        tune.duration = in.optLong("d");
        tune.file = in.optString("f", null);
        tune.extra = in.optString("x", null);
        return tune;
    }

    boolean same(Tune other) {
        return other != null && key().equals(other.key());
    }
}
