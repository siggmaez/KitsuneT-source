package cat.narezany.kitsunet;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

final class Tunes {
    private Tunes() {}

    interface Watcher {
        void changed();
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final List<Watcher> watchers = new CopyOnWriteArrayList<>();
    private static final List<Tune> liked = new ArrayList<>();
    private static final List<Tune> recent = new ArrayList<>();
    private static final java.util.Set<String> loading = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    private static boolean read;
    private static final int RECENT = 30;

    static void watch(Watcher watcher) {
        if (!watchers.contains(watcher)) watchers.add(watcher);
    }

    static void forget(Watcher watcher) {
        watchers.remove(watcher);
    }

    static void tell() {
        MAIN.post(() -> {
            for (Watcher watcher : watchers) {
                try {
                    watcher.changed();
                } catch (Throwable error) {
                    Diary.note("tunes watcher: " + error);
                }
            }
        });
    }

    private static File home() {
        Context context = Kitsune.context();
        File folder = new File(context.getFilesDir(), "kitsunet_music");
        if (!folder.isDirectory()) folder.mkdirs();
        return folder;
    }

    private static synchronized void load() {
        if (read) return;
        read = true;
        try {
            byte[] raw = Net.read(new File(home(), "library.json"));
            if (raw == null) return;
            JSONObject all = new JSONObject(new String(raw, "UTF-8"));
            fill(all.optJSONArray("liked"), liked);
            fill(all.optJSONArray("recent"), recent);
        } catch (Throwable error) {
            Diary.note("tunes load: " + error);
        }
    }

    private static void fill(JSONArray list, List<Tune> into) {
        for (int i = 0; list != null && i < list.length(); i++) {
            Tune tune = Tune.from(list.optJSONObject(i));
            if (tune != null) into.add(tune);
        }
    }

    private static synchronized void save() {
        try {
            JSONArray a = new JSONArray(), b = new JSONArray();
            for (Tune tune : liked) a.put(tune.json());
            for (Tune tune : recent) b.put(tune.json());
            JSONObject all = new JSONObject().put("liked", a).put("recent", b);
            Net.save(new File(home(), "library.json"), all.toString().getBytes("UTF-8"));
        } catch (Throwable error) {
            Diary.note("tunes save: " + error);
        }
    }

    static synchronized List<Tune> liked() {
        load();
        return new ArrayList<>(liked);
    }

    static synchronized List<Tune> recent() {
        load();
        return new ArrayList<>(recent);
    }

    static synchronized Tune kept(Tune tune) {
        load();
        for (Tune one : liked) if (one.same(tune)) return one;
        return null;
    }

    static boolean isLiked(Tune tune) {
        return kept(tune) != null;
    }

    static boolean loading(Tune tune) {
        return loading.contains(tune.key());
    }

    static void like(final Tune tune) {
        synchronized (Tunes.class) {
            load();
            if (kept(tune) != null) return;
            liked.add(0, copy(tune));
            save();
        }
        tell();
        download(tune);
    }

    static void unlike(Tune tune) {
        Tune had;
        synchronized (Tunes.class) {
            load();
            had = kept(tune);
            if (had == null) return;
            liked.remove(had);
            save();
        }
        if (had.file != null) new File(had.file).delete();
        tell();
    }

    static void toggle(Tune tune) {
        if (isLiked(tune)) unlike(tune);
        else like(tune);
    }

    static void played(Tune tune) {
        synchronized (Tunes.class) {
            load();
            for (int i = recent.size() - 1; i >= 0; i--) if (recent.get(i).same(tune)) recent.remove(i);
            recent.add(0, copy(tune));
            while (recent.size() > RECENT) recent.remove(recent.size() - 1);
            save();
        }
        tell();
    }

    static synchronized void move(int from, int to) {
        load();
        if (from < 0 || to < 0 || from >= liked.size() || to >= liked.size()) return;
        liked.add(to, liked.remove(from));
        save();
    }

    private static Tune copy(Tune tune) {
        Tune out = Tune.from(tune.json());
        return out == null ? tune : out;
    }

    static String resolve(Tune tune) throws Exception {
        Tune local = kept(tune);
        if (local != null && local.offline()) return settled(local.file);
        if (tune.offline()) return settled(tune.file);
        File assembled = assembled(tune);
        if (assembled.length() > 1024) return assembled.getPath();
        if (tune.stream != null && System.currentTimeMillis() - tune.streamAt < 20 * 60000L) return tune.stream;
        String url;
        if (Tune.SOUNDCLOUD.equals(tune.source)) url = OnlineMusic.soundcloudStream(tune);
        else if (Tune.YOUTUBE.equals(tune.source)) {
            url = OnlineMusic.youtubeStream(tune);
        } else {
            Tune fresh = TikMusic.detail(tune.id);
            if (tune.title == null || tune.title.isEmpty()) tune.title = fresh.title;
            if (tune.artist == null || tune.artist.isEmpty()) tune.artist = fresh.artist;
            if (tune.cover == null || tune.cover.isEmpty()) tune.cover = fresh.cover;
            if (tune.duration == 0) tune.duration = fresh.duration;
            url = fresh.stream;
        }
        if (url == null) throw new IllegalStateException("no stream");
        if (tune.hls) {
            File part = new File(assembled.getPath() + ".part");
            File whole = new File(assembled.getPath() + ".mp4");
            hls(url, part, tune);
            if (part.length() < 1024) throw new IllegalStateException("empty stream");
            assembled.delete();
            if (remux(part, whole) && whole.length() > 1024) {
                part.delete();
                if (!whole.renameTo(assembled)) throw new IllegalStateException("rename");
            } else {
                whole.delete();
                if (!part.renameTo(assembled)) throw new IllegalStateException("rename");
            }
            return assembled.getPath();
        }
        tune.stream = url;
        tune.streamAt = System.currentTimeMillis();
        return url;
    }

    private static String settled(String path) {
        File file = new File(path), mark = new File(path + ".ok");
        if (mark.exists()) return path;
        File out = new File(path + ".mp4");
        if (remux(file, out) && out.length() > 1024) {
            file.delete();
            out.renameTo(file);
        } else out.delete();
        try {
            mark.createNewFile();
        } catch (Throwable ignored) {
        }
        return path;
    }

    static boolean remux(File from, File to) {
        android.media.MediaExtractor extractor = new android.media.MediaExtractor();
        android.media.MediaMuxer muxer = null;
        try {
            extractor.setDataSource(from.getPath());
            int track = -1;
            android.media.MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                android.media.MediaFormat one = extractor.getTrackFormat(i);
                String mime = one.getString(android.media.MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    track = i;
                    format = one;
                    break;
                }
            }
            if (track < 0) return false;
            extractor.selectTrack(track);
            muxer = new android.media.MediaMuxer(to.getPath(), android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int out = muxer.addTrack(format);
            muxer.start();
            java.nio.ByteBuffer buffer = java.nio.ByteBuffer.allocate(1 << 20);
            android.media.MediaCodec.BufferInfo info = new android.media.MediaCodec.BufferInfo();
            long first = -1;
            while (true) {
                int size = extractor.readSampleData(buffer, 0);
                if (size < 0) break;
                long time = extractor.getSampleTime();
                if (first < 0) first = time;
                info.set(0, size, Math.max(0, time - first), (extractor.getSampleFlags() & android.media.MediaExtractor.SAMPLE_FLAG_SYNC) != 0 ? android.media.MediaCodec.BUFFER_FLAG_KEY_FRAME : 0);
                muxer.writeSampleData(out, buffer, info);
                extractor.advance();
            }
            muxer.stop();
            return true;
        } catch (Throwable error) {
            Diary.note("music remux: " + error);
            return false;
        } finally {
            extractor.release();
            if (muxer != null) {
                try {
                    muxer.release();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static File assembled(Tune tune) {
        Context context = Kitsune.context();
        File folder = new File(context.getCacheDir(), "kitsunet_music_streams2");
        if (!folder.isDirectory()) folder.mkdirs();
        File[] old = folder.listFiles();
        if (old != null && old.length > 12) {
            java.util.Arrays.sort(old, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
            for (int i = 0; i < old.length - 12; i++) old[i].delete();
        }
        return new File(folder, tune.source + "_" + tune.id.replaceAll("[^A-Za-z0-9_-]", "_") + ".audio");
    }


    static void download(final Tune tune) {
        if (!loading.add(tune.key())) return;
        tell();
        Net.away("music download", () -> {
            File into = new File(home(), tune.source + "_" + tune.id.replaceAll("[^A-Za-z0-9_-]", "_") + ".audio");
            File part = new File(into.getPath() + ".part");
            try {
                String url = resolve(tune);
                if (url.startsWith("/")) {
                    if (url.equals(into.getPath())) return;
                    try (java.io.FileInputStream in = new java.io.FileInputStream(url); FileOutputStream out = new FileOutputStream(part)) {
                        byte[] buffer = new byte[65536];
                        for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
                    }
                } else
                if (url.contains(".m3u8")) hls(url, part, tune);
                else copy(url, part, tune);
                if (part.length() < 1024) throw new IllegalStateException("empty");
                into.delete();
                if (!part.renameTo(into)) throw new IllegalStateException("rename");
                synchronized (Tunes.class) {
                    Tune held = kept(tune);
                    if (held == null) {
                        into.delete();
                        return;
                    }
                    held.file = into.getPath();
                    if (held.duration == 0) held.duration = tune.duration;
                    if ((held.cover == null || held.cover.isEmpty()) && tune.cover != null) held.cover = tune.cover;
                    save();
                }
            } catch (Throwable error) {
                Diary.note("music download " + tune.key() + ": " + error);
                part.delete();
            } finally {
                loading.remove(tune.key());
                tell();
            }
        });
    }

    private static void copy(String url, File into, Tune tune) throws Exception {
        long done = 0, total = -1;
        boolean ranged = Tune.YOUTUBE.equals(tune.source);
        try (FileOutputStream out = new FileOutputStream(into)) {
            while (true) {
                HttpURLConnection link = (HttpURLConnection) new URL(url).openConnection();
                link.setConnectTimeout(15000);
                link.setReadTimeout(30000);
                link.setRequestProperty("User-Agent", OnlineMusic.agentFor(tune));
                if (ranged) link.setRequestProperty("Range", "bytes=" + done + "-" + (done + 4 * 1024 * 1024 - 1));
                int code = link.getResponseCode();
                if (code != 200 && code != 206) throw new IllegalStateException("HTTP " + code);
                if (ranged && code == 206) {
                    String range = link.getHeaderField("Content-Range");
                    if (range != null && range.contains("/")) {
                        try {
                            total = Long.parseLong(range.substring(range.lastIndexOf('/') + 1).trim());
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
                long got = 0;
                try (InputStream in = link.getInputStream()) {
                    byte[] buffer = new byte[32768];
                    for (int n; (n = in.read(buffer)) > 0; ) {
                        out.write(buffer, 0, n);
                        got += n;
                    }
                } finally {
                    link.disconnect();
                }
                done += got;
                if (!ranged || code == 200 || total < 0 || done >= total || got == 0) break;
            }
        }
    }

    private static void hls(String url, File into, Tune tune) throws Exception {
        String list = OnlineMusic.get(url, OnlineMusic.agentFor(tune));
        try (FileOutputStream out = new FileOutputStream(into)) {
            for (String line : list.split("\n")) {
                line = line.trim();
                if (line.startsWith("#EXT-X-MAP:")) {
                    java.util.regex.Matcher uri = java.util.regex.Pattern.compile("URI=\"([^\"]+)\"").matcher(line);
                    if (uri.find()) {
                        String init = uri.group(1).startsWith("http") ? uri.group(1) : new URL(new URL(url), uri.group(1)).toString();
                        out.write(OnlineMusic.fetch(init, OnlineMusic.agentFor(tune), null, null));
                    }
                    continue;
                }
                if (line.isEmpty() || line.startsWith("#")) continue;
                String part = line.startsWith("http") ? line : new URL(new URL(url), line).toString();
                out.write(OnlineMusic.fetch(part, OnlineMusic.agentFor(tune), null, null));
            }
        }
    }

    static List<Tune> search(String source, String words) throws Exception {
        if (Tune.SOUNDCLOUD.equals(source)) return OnlineMusic.soundcloud(words);
        if (Tune.YOUTUBE.equals(source)) return OnlineMusic.youtube(words);
        return TikMusic.search(words);
    }
}
