package cat.narezany.kitsunet;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class OnlineMusic {
    private OnlineMusic() {}

    private static final String BROWSER = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";
    private static final String DESKTOP = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private static final String VISION_AGENT = "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15";
    private static final String IOS_AGENT = "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)";
    private static final String PREFS = "kitsunet_music_online";
    private static volatile String scClient;

    static String get(String address, String agent) throws Exception {
        return new String(fetch(address, agent, null, null), "UTF-8");
    }

    static byte[] fetch(String address, String agent, String json, String[] headers) throws Exception {
        HttpURLConnection link = (HttpURLConnection) new URL(address).openConnection();
        link.setConnectTimeout(15000);
        link.setReadTimeout(20000);
        link.setRequestProperty("User-Agent", agent == null ? BROWSER : agent);
        link.setRequestProperty("Accept-Language", java.util.Locale.getDefault().toLanguageTag());
        if (headers != null) for (int i = 0; i + 1 < headers.length; i += 2) link.setRequestProperty(headers[i], headers[i + 1]);
        if (json != null) {
            link.setRequestMethod("POST");
            link.setDoOutput(true);
            link.setRequestProperty("Content-Type", "application/json");
            try (OutputStream out = link.getOutputStream()) {
                out.write(json.getBytes("UTF-8"));
            }
        }
        int code = link.getResponseCode();
        if (code < 200 || code >= 300) {
            link.disconnect();
            throw new IllegalStateException("HTTP " + code);
        }
        try (InputStream in = link.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[16384];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            return out.toByteArray();
        } finally {
            link.disconnect();
        }
    }

    private static String enc(String words) throws Exception {
        return URLEncoder.encode(words, "UTF-8");
    }

    private static SharedPreferences prefs() {
        Context context = Kitsune.context();
        return context == null ? null : context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static synchronized String scClient(boolean fresh) throws Exception {
        if (!fresh && scClient != null) return scClient;
        SharedPreferences prefs = prefs();
        if (!fresh && prefs != null) {
            String kept = prefs.getString("sc_client", null);
            if (kept != null && System.currentTimeMillis() - prefs.getLong("sc_client_at", 0) < 3 * 86400000L) {
                scClient = kept;
                return kept;
            }
        }
        String page = get("https://soundcloud.com/", DESKTOP);
        Matcher scripts = Pattern.compile("<script[^>]+src=\"(https://a-v2\\.sndcdn\\.com/assets/[^\"]+\\.js)\"").matcher(page);
        List<String> found = new ArrayList<>();
        while (scripts.find()) found.add(scripts.group(1));
        java.util.Collections.reverse(found);
        Pattern id = Pattern.compile("client_id\\s*[:=]\\s*\"([0-9a-zA-Z]{32})\"");
        for (String script : found) {
            Matcher match = id.matcher(get(script, DESKTOP));
            if (match.find()) {
                scClient = match.group(1);
                if (prefs != null) prefs.edit().putString("sc_client", scClient).putLong("sc_client_at", System.currentTimeMillis()).apply();
                return scClient;
            }
        }
        throw new IllegalStateException("SoundCloud key not found");
    }

    private static String scGet(String path) throws Exception {
        String join = path.contains("?") ? "&" : "?";
        try {
            return get("https://api-v2.soundcloud.com" + path + join + "client_id=" + scClient(false), DESKTOP);
        } catch (IllegalStateException failed) {
            if (!String.valueOf(failed.getMessage()).contains("401") && !String.valueOf(failed.getMessage()).contains("403")) throw failed;
            return get("https://api-v2.soundcloud.com" + path + join + "client_id=" + scClient(true), DESKTOP);
        }
    }

    static List<Tune> soundcloud(String words) throws Exception {
        JSONObject answer = new JSONObject(scGet("/search/tracks?q=" + enc(words) + "&limit=25&linked_partitioning=1"));
        JSONArray list = answer.optJSONArray("collection");
        List<Tune> out = new ArrayList<>();
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject one = list.optJSONObject(i);
            if (one == null || !"track".equals(one.optString("kind", "track"))) continue;
            if ("SNIP".equals(one.optString("policy"))) continue;
            Tune tune = new Tune(Tune.SOUNDCLOUD, Long.toString(one.optLong("id")));
            tune.title = one.optString("title");
            JSONObject user = one.optJSONObject("user");
            JSONObject meta = one.optJSONObject("publisher_metadata");
            tune.artist = meta != null && meta.optString("artist").length() > 0 ? meta.optString("artist") : user == null ? "" : user.optString("username");
            String art = one.optString("artwork_url", "");
            if ((art.isEmpty() || "null".equals(art)) && user != null) art = user.optString("avatar_url", "");
            tune.cover = art.isEmpty() || "null".equals(art) ? null : art.replace("-large.", "-t500x500.");
            tune.duration = one.optLong("full_duration", one.optLong("duration"));
            tune.extra = transcoding(one);
            if (tune.extra != null) out.add(tune);
        }
        return out;
    }

    private static String transcoding(JSONObject track) {
        JSONObject media = track.optJSONObject("media");
        JSONArray list = media == null ? null : media.optJSONArray("transcodings");
        String progressive = null, aac = null, mp3 = null;
        int aacRank = -1;
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject one = list.optJSONObject(i);
            if (one == null || one.optBoolean("snipped")) continue;
            JSONObject format = one.optJSONObject("format");
            String protocol = format == null ? "" : format.optString("protocol");
            String mime = format == null ? "" : format.optString("mime_type");
            String url = one.optString("url");
            if ("progressive".equals(protocol) && progressive == null) progressive = url;
            else if ("hls".equals(protocol) && mime.startsWith("audio/mp4")) {
                java.util.regex.Matcher rate = Pattern.compile("(\\d+)k").matcher(one.optString("preset"));
                int rank = rate.find() ? Integer.parseInt(rate.group(1)) : 0;
                if (rank > aacRank) {
                    aacRank = rank;
                    aac = url;
                }
            } else if ("hls".equals(protocol) && "audio/mpeg".equals(mime) && mp3 == null) mp3 = url;
        }
        if (progressive != null) return "p " + progressive;
        if (aac != null) return "h " + aac;
        if (mp3 != null) return "h " + mp3;
        return null;
    }

    static String soundcloudStream(Tune tune) throws Exception {
        String base = tune.extra;
        if (base == null || base.isEmpty() || base.charAt(1) != ' ') {
            JSONObject track = new JSONObject(scGet("/tracks/" + tune.id));
            base = transcoding(track);
            tune.extra = base;
        }
        if (base == null) throw new IllegalStateException("no stream");
        tune.hls = base.startsWith("h ");
        base = base.substring(2);
        String join = base.contains("?") ? "&" : "?";
        String said;
        try {
            said = get(base + join + "client_id=" + scClient(false), DESKTOP);
        } catch (IllegalStateException failed) {
            said = get(base + join + "client_id=" + scClient(true), DESKTOP);
        }
        return new JSONObject(said).getString("url");
    }

    private static volatile String visitor;
    private static volatile long visitorAt;

    private static String visitor() {
        if (visitor != null && System.currentTimeMillis() - visitorAt < 6 * 3600_000L) return visitor;
        try {
            String said = get("https://www.youtube.com/sw.js_data", DESKTOP);
            Matcher match = Pattern.compile("\"(Cg[A-Za-z0-9_%-]{10,}={0,2})\"").matcher(said);
            if (match.find()) {
                visitor = java.net.URLDecoder.decode(match.group(1), "UTF-8");
                visitorAt = System.currentTimeMillis();
            }
        } catch (Throwable error) {
            Diary.note("youtube visitor: " + error);
        }
        return visitor;
    }

    private static JSONObject ytContext(String name, String version) throws Exception {
        JSONObject client = new JSONObject().put("clientName", name).put("clientVersion", version)
                .put("hl", java.util.Locale.getDefault().getLanguage()).put("gl", java.util.Locale.getDefault().getCountry().isEmpty() ? "US" : java.util.Locale.getDefault().getCountry());
        if ("VISIONOS".equals(name)) {
            client.put("deviceMake", "Apple").put("deviceModel", "RealityDevice17,1").put("osName", "visionOS").put("osVersion", "26.5.23O471").put("userAgent", VISION_AGENT);
        } else if ("IOS".equals(name)) {
            client.put("deviceMake", "Apple").put("deviceModel", "iPhone16,2").put("osName", "iPhone").put("osVersion", "18.3.2.22D82").put("userAgent", IOS_AGENT);
        }
        String seen = visitor();
        if (seen != null) client.put("visitorData", seen);
        return new JSONObject().put("client", client);
    }

    static List<Tune> youtube(String words) throws Exception {
        JSONObject body = new JSONObject().put("context", ytContext("WEB_REMIX", "1.20241127.01.00"))
                .put("query", words).put("params", "EgWKAQIIAWoKEAkQBRAKEAMQBA==");
        String raw = new String(fetch("https://music.youtube.com/youtubei/v1/search?prettyPrint=false", BROWSER, body.toString(),
                new String[]{"Origin", "https://music.youtube.com", "X-Goog-Api-Format-Version", "1"}), "UTF-8");
        List<Tune> out = new ArrayList<>();
        walk(new JSONObject(raw), out, 0);
        return out;
    }

    private static void walk(Object node, List<Tune> out, int depth) {
        if (depth > 30 || out.size() >= 25) return;
        if (node instanceof JSONObject) {
            JSONObject one = (JSONObject) node;
            JSONObject item = one.optJSONObject("musicResponsiveListItemRenderer");
            if (item != null) {
                Tune tune = ytItem(item);
                if (tune != null) out.add(tune);
                return;
            }
            JSONArray names = one.names();
            for (int i = 0; names != null && i < names.length(); i++) walk(one.opt(names.optString(i)), out, depth + 1);
        } else if (node instanceof JSONArray) {
            JSONArray list = (JSONArray) node;
            for (int i = 0; i < list.length(); i++) walk(list.opt(i), out, depth + 1);
        }
    }

    private static Tune ytItem(JSONObject item) {
        String id = null;
        JSONObject data = item.optJSONObject("playlistItemData");
        if (data != null) id = data.optString("videoId", null);
        if (id == null) {
            Matcher match = Pattern.compile("\"videoId\":\"([A-Za-z0-9_-]{11})\"").matcher(item.toString());
            if (match.find()) id = match.group(1);
        }
        if (id == null) return null;
        JSONArray columns = item.optJSONArray("flexColumns");
        if (columns == null || columns.length() == 0) return null;
        Tune tune = new Tune(Tune.YOUTUBE, id);
        tune.title = runs(columns.optJSONObject(0));
        String second = columns.length() > 1 ? runsList(columns.optJSONObject(1)) : "";
        String[] parts = second.split(" • ");
        tune.artist = parts.length > 0 ? parts[0] : "";
        for (String part : parts) {
            Matcher time = Pattern.compile("^(\\d+):(\\d{2})(?::(\\d{2}))?$").matcher(part.trim());
            if (time.find()) {
                long a = Long.parseLong(time.group(1)), b = Long.parseLong(time.group(2));
                tune.duration = (time.group(3) == null ? a * 60 + b : (a * 3600 + b * 60 + Long.parseLong(time.group(3)))) * 1000L;
            }
        }
        JSONArray thumbs = null;
        try {
            thumbs = item.getJSONObject("thumbnail").getJSONObject("musicThumbnailRenderer").getJSONObject("thumbnail").getJSONArray("thumbnails");
        } catch (Throwable ignored) {
        }
        if (thumbs != null && thumbs.length() > 0) {
            String best = thumbs.optJSONObject(thumbs.length() - 1).optString("url");
            tune.cover = best.replaceAll("=w\\d+-h\\d+", "=w544-h544");
        } else {
            tune.cover = "https://i.ytimg.com/vi/" + id + "/hqdefault.jpg";
        }
        return tune.title == null || tune.title.isEmpty() ? null : tune;
    }

    private static String runs(JSONObject column) {
        try {
            JSONArray list = column.getJSONObject("musicResponsiveListItemFlexColumnRenderer").getJSONObject("text").getJSONArray("runs");
            return list.optJSONObject(0).optString("text");
        } catch (Throwable error) {
            return "";
        }
    }

    private static String runsList(JSONObject column) {
        try {
            JSONArray list = column.getJSONObject("musicResponsiveListItemFlexColumnRenderer").getJSONObject("text").getJSONArray("runs");
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < list.length(); i++) out.append(list.optJSONObject(i).optString("text"));
            return out.toString();
        } catch (Throwable error) {
            return "";
        }
    }

    private static JSONObject ytPlayer(String id, String name, String version, String number, String agent) throws Exception {
        JSONObject body = new JSONObject().put("context", ytContext(name, version)).put("videoId", id)
                .put("contentCheckOk", true).put("racyCheckOk", true);
        String raw = new String(fetch("https://www.youtube.com/youtubei/v1/player?prettyPrint=false", agent, body.toString(),
                new String[]{"X-YouTube-Client-Name", number, "X-YouTube-Client-Version", version, "Origin", "https://www.youtube.com",
                        "X-Goog-Visitor-Id", visitor() == null ? "" : visitor()}), "UTF-8");
        JSONObject answer = new JSONObject(raw);
        JSONObject status = answer.optJSONObject("playabilityStatus");
        if (status != null && !"OK".equals(status.optString("status"))) throw new IllegalStateException(name + ": " + status.optString("reason", status.optString("status")));
        return answer;
    }

    private static String bestAudio(JSONObject answer) {
        JSONObject streaming = answer.optJSONObject("streamingData");
        JSONArray formats = streaming == null ? null : streaming.optJSONArray("adaptiveFormats");
        String best = null;
        int bestRate = -1;
        for (int i = 0; formats != null && i < formats.length(); i++) {
            JSONObject one = formats.optJSONObject(i);
            if (one == null || !one.has("url") || !one.optString("mimeType").startsWith("audio/")) continue;
            int rate = one.optInt("bitrate") + (one.optString("mimeType").startsWith("audio/mp4") ? 1000000 : 0);
            if (rate > bestRate) {
                bestRate = rate;
                best = one.optString("url");
            }
        }
        return best;
    }

    private static String hlsAudio(String master, String agent) throws Exception {
        String list = get(master, agent);
        String best = null;
        int bestRank = -1;
        Matcher media = Pattern.compile("#EXT-X-MEDIA:([^\\n]*TYPE=AUDIO[^\\n]*)").matcher(list);
        while (media.find()) {
            String line = media.group(1);
            Matcher uri = Pattern.compile("URI=\"([^\"]+)\"").matcher(line);
            if (!uri.find()) continue;
            Matcher group = Pattern.compile("GROUP-ID=\"(\\d+)\"").matcher(line);
            int rank = group.find() ? Integer.parseInt(group.group(1)) : 0;
            if (rank > bestRank) {
                bestRank = rank;
                best = uri.group(1);
            }
        }
        if (best == null) {
            long lowest = Long.MAX_VALUE;
            String[] lines = list.split("\n");
            for (int i = 0; i + 1 < lines.length; i++) {
                if (!lines[i].startsWith("#EXT-X-STREAM-INF")) continue;
                Matcher band = Pattern.compile("BANDWIDTH=(\\d+)").matcher(lines[i]);
                long value = band.find() ? Long.parseLong(band.group(1)) : Long.MAX_VALUE - 1;
                if (value < lowest && !lines[i + 1].startsWith("#")) {
                    lowest = value;
                    best = lines[i + 1].trim();
                }
            }
        }
        if (best == null) return master;
        return best.startsWith("http") ? best : new URL(new URL(master), best).toString();
    }

    static String youtubeStream(Tune tune) throws Exception {
        Throwable last = null;
        try {
            JSONObject answer = ytPlayer(tune.id, "VISIONOS", "1.02", "101", VISION_AGENT);
            String url = bestAudio(answer);
            if (url != null) {
                tune.agent = VISION_AGENT;
                lengthFrom(answer, tune);
                return url;
            }
        } catch (Throwable error) {
            last = error;
            Diary.note("youtube visionos: " + error);
        }
        try {
            JSONObject answer = ytPlayer(tune.id, "IOS", "21.26.4", "5", IOS_AGENT);
            JSONObject streaming = answer.optJSONObject("streamingData");
            String master = streaming == null ? null : streaming.optString("hlsManifestUrl", null);
            if (master != null) {
                tune.agent = IOS_AGENT;
                tune.hls = true;
                lengthFrom(answer, tune);
                return hlsAudio(master, IOS_AGENT);
            }
        } catch (Throwable error) {
            last = error;
            Diary.note("youtube ios: " + error);
        }
        throw new IllegalStateException("no audio", last);
    }

    private static void lengthFrom(JSONObject answer, Tune tune) {
        JSONObject details = answer.optJSONObject("videoDetails");
        if (details != null && tune.duration == 0) tune.duration = details.optLong("lengthSeconds") * 1000L;
    }

    static List<Tune> radio(String videoId) throws Exception {
        JSONObject body = new JSONObject().put("context", ytContext("WEB_REMIX", "1.20241127.01.00"))
                .put("videoId", videoId).put("playlistId", "RDAMVM" + videoId).put("isAudioOnly", true);
        String raw = new String(fetch("https://music.youtube.com/youtubei/v1/next?prettyPrint=false", BROWSER, body.toString(),
                new String[]{"Origin", "https://music.youtube.com", "X-Goog-Api-Format-Version", "1"}), "UTF-8");
        List<Tune> out = new ArrayList<>();
        panel(new JSONObject(raw), out, 0);
        return out;
    }

    private static void panel(Object node, List<Tune> out, int depth) {
        if (depth > 40 || out.size() >= 30) return;
        if (node instanceof JSONObject) {
            JSONObject one = (JSONObject) node;
            JSONObject item = one.optJSONObject("playlistPanelVideoRenderer");
            if (item != null) {
                String id = item.optString("videoId", "");
                if (id.length() == 11) {
                    Tune tune = new Tune(Tune.YOUTUBE, id);
                    tune.title = runText(item.optJSONObject("title"), false);
                    String by = runText(item.optJSONObject("longBylineText"), true);
                    tune.artist = by.split(" • ")[0];
                    String length = runText(item.optJSONObject("lengthText"), false);
                    Matcher time = Pattern.compile("^(\\d+):(\\d{2})$").matcher(length.trim());
                    if (time.find()) tune.duration = (Long.parseLong(time.group(1)) * 60 + Long.parseLong(time.group(2))) * 1000L;
                    try {
                        JSONArray thumbs = item.getJSONObject("thumbnail").getJSONArray("thumbnails");
                        tune.cover = thumbs.optJSONObject(thumbs.length() - 1).optString("url").replaceAll("=w\\d+-h\\d+", "=w544-h544");
                    } catch (Throwable ignored) {
                        tune.cover = "https://i.ytimg.com/vi/" + id + "/hqdefault.jpg";
                    }
                    if (tune.title != null && !tune.title.isEmpty()) out.add(tune);
                }
                return;
            }
            JSONArray names = one.names();
            for (int i = 0; names != null && i < names.length(); i++) panel(one.opt(names.optString(i)), out, depth + 1);
        } else if (node instanceof JSONArray) {
            JSONArray list = (JSONArray) node;
            for (int i = 0; i < list.length(); i++) panel(list.opt(i), out, depth + 1);
        }
    }

    private static String runText(JSONObject text, boolean all) {
        if (text == null) return "";
        if (text.has("simpleText")) return text.optString("simpleText");
        JSONArray runs = text.optJSONArray("runs");
        if (runs == null || runs.length() == 0) return "";
        if (!all) return runs.optJSONObject(0).optString("text");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < runs.length(); i++) out.append(runs.optJSONObject(i).optString("text"));
        return out.toString();
    }

    static String agentFor(Tune tune) {
        if (tune.agent != null) return tune.agent;
        return Tune.SOUNDCLOUD.equals(tune.source) ? DESKTOP : BROWSER;
    }
}
