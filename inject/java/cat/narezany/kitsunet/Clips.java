package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.widget.EditText;
import java.util.List;

/**
 * «Клип»: a moment of a video, from one second to another, with a caption up to 60 characters.
 * Kept on the phone; shared through the Worker as a short code that another KitsuneT opens
 * at the same second.
 */
public final class Clips {

    private Clips() {}

    private static final String PREFS = "kitsunet_clips", LIST = "list", DEVICE = "device";
    private static final Handler main = new Handler(Looper.getMainLooper());

    // ------------------------------------------------------------ the list on the phone

    static List<ClipPlan.Clip> all() { return ClipPlan.decode(prefs().getString(LIST, "")); }

    private static void keep(List<ClipPlan.Clip> clips) { prefs().edit().putString(LIST, ClipPlan.encode(clips)).apply(); }

    static void save(ClipPlan.Clip clip) { keep(ClipPlan.add(all(), clip)); }

    static void delete(ClipPlan.Clip clip) { keep(ClipPlan.remove(all(), clip)); }

    // ------------------------------------------------------------ making one

    /** The «Клип» panel for the video now playing: start, end and a caption. */
    static void make(Activity activity, Object post) {
        final String aid = post != null ? NativeRead.aid(post) : PlayerTools.aid();
        if (aid == null || aid.isEmpty()) { Screen.say(Text.VIDEO_NOT_READY); return; }
        Object player = PlayerTools.manager();
        long now = aid.equals(PlayerTools.aid()) && player != null ? Math.max(0, PlayerTools.position(player)) : 0;
        long length = aid.equals(PlayerTools.aid()) && player != null ? PlayerTools.duration(player) : 0;
        long end = length > 0 ? Math.min(length, now + 10_000) : now + 10_000;

        Panel p = Panel.with(activity, Skin.remembered(activity), Local.of("Клип"));
        p.text(Local.of("Отметьте момент: начало и конец в секундах или как 1:05"));
        final EditText from = p.field(Local.of("Начало"));
        from.setInputType(InputType.TYPE_CLASS_TEXT);
        from.setText(ClipPlan.formatSeconds(now));
        final EditText to = p.field(Local.of("Конец"));
        to.setInputType(InputType.TYPE_CLASS_TEXT);
        to.setText(ClipPlan.formatSeconds(end));
        final EditText caption = p.field(Local.of("Подпись, до 60 символов"));
        caption.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(ClipPlan.CAPTION_MAX)});
        p.primaryKeepOpen(Local.of("Сохранить"), () -> {
            ClipPlan.Clip clip = read(aid, from, to, caption);
            if (clip == null) return;
            save(clip);
            p.close();
            Screen.say(Local.of("Клип сохранён"));
        });
        p.primaryKeepOpen(Local.of("Сохранить и поделиться"), () -> {
            ClipPlan.Clip clip = read(aid, from, to, caption);
            if (clip == null) return;
            save(clip);
            p.close();
            share(activity, clip);
        });
        p.quiet(Local.of("Отмена"), null);
        p.show();
    }

    private static ClipPlan.Clip read(String aid, EditText from, EditText to, EditText caption) {
        long start = ClipPlan.parseSeconds(from.getText().toString());
        long end = ClipPlan.parseSeconds(to.getText().toString());
        if (start < 0 || end < 0) { Screen.say(Local.of("Время пишется как 75 или 1:15")); return null; }
        String words = caption.getText().toString();
        String problem = ClipPlan.problem(aid, start, end, words);
        if (!problem.isEmpty()) { Screen.say(Local.of(problem)); return null; }
        return new ClipPlan.Clip(aid, start, end, ClipPlan.cleanCaption(words), System.currentTimeMillis());
    }

    // ------------------------------------------------------------ «Мои клипы»

    static void list(final Activity activity) {
        final List<ClipPlan.Clip> clips = all();
        Panel p = Panel.with(activity, Skin.remembered(activity), Local.of("Мои клипы"));
        p.text(RuPlural.of(clips.size(), RuPlural.CLIPS));
        p.item("link", Local.of("Открыть по коду"), Local.of("Код клипа от друга"), () -> askCode(activity));
        for (final ClipPlan.Clip c : clips) {
            String title = c.caption.isEmpty() ? Local.of("Клип") : c.caption;
            String when = android.text.format.DateFormat.format("dd.MM.yyyy", c.at).toString();
            p.item("play_circle", title, ClipPlan.range(c) + " · " + when, () -> actions(activity, c));
        }
        p.quiet(Text.CLOSE, null);
        p.show();
    }

    private static void actions(final Activity activity, final ClipPlan.Clip c) {
        String[] rows = {Local.of("Смотреть момент"), Local.of("Поделиться кодом"), Local.of("Удалить")};
        new ModDialog.Builder(activity).setItems(rows, (d, i) -> {
            if (i == 0) play(activity, c);
            else if (i == 1) share(activity, c);
            else { delete(c); Screen.say(Local.of("Клип удалён")); }
        }).show();
    }

    // ------------------------------------------------------------ playing a moment

    private static volatile ClipPlan.Clip pending;
    private static volatile boolean sought;
    private static long pendingSince;

    /** Opens the clip's video, starts it at the clip's start and pauses it at its end. */
    static void play(Context context, ClipPlan.Clip clip) {
        pending = clip;
        sought = false;
        pendingSince = System.currentTimeMillis();
        try {
            Intent open = new Intent(Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://www.tiktok.com/@_/video/" + clip.aid))
                    .setPackage(context.getPackageName()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(open);
        } catch (Throwable error) {
            Diary.note("clip open: " + error);
            Screen.say(Local.of("Не получилось открыть видео"));
            pending = null;
            return;
        }
        main.removeCallbacks(watch);
        main.postDelayed(watch, 300);
    }

    private static final Runnable watch = new Runnable() {
        public void run() {
            ClipPlan.Clip c = pending;
            if (c == null) return;
            if (System.currentTimeMillis() - pendingSince > 60_000 + (c.endMs - c.startMs)) {
                Diary.note("clip: the video never started");
                pending = null;
                return;
            }
            Object player = PlayerTools.manager();
            if (player != null && c.aid.equals(PlayerTools.aid())) {
                long duration = PlayerTools.duration(player);
                if (!sought && duration > 0) {
                    PlayerTools.seekTo(player, c.startMs, duration);
                    sought = true;
                    Diary.note("clip: started at " + c.startMs);
                } else if (sought && ClipPlan.reachedEnd(c, PlayerTools.position(player))) {
                    Radio.pausePlayer();
                    Screen.say(Local.of("Конец клипа"));
                    pending = null;
                    return;
                }
            }
            main.postDelayed(this, 200);
        }
    };

    // ------------------------------------------------------------ sharing through the Worker

    private static final String URL_BASE = CloudShown.URL_BASE;

    static void share(final Activity activity, final ClipPlan.Clip c) {
        Screen.say(Local.of("Делаю код…"));
        Net.away("clip share", () -> {
            String body = "{\"device\":\"" + device() + "\",\"aid\":\"" + c.aid + "\",\"start\":" + (c.startMs / 1000.0)
                    + ",\"end\":" + (c.endMs / 1000.0) + ",\"caption\":" + org.json.JSONObject.quote(c.caption) + "}";
            String said = Net.postResult(URL_BASE + "/clip", body);
            String code = "", error = "";
            try {
                org.json.JSONObject answer = new org.json.JSONObject(said == null ? "{}" : said);
                code = answer.optString("code");
                error = answer.optString("error");
            } catch (Throwable ignored) {}
            final String got = code, why = error;
            main.post(() -> {
                if (got.isEmpty()) {
                    Screen.say("too often".equals(why) ? Local.of("Слишком много клипов за час, попробуйте позже")
                            : Local.of("Не получилось поделиться"));
                    return;
                }
                showCode(activity, got);
            });
        });
    }

    private static void showCode(Activity activity, final String code) {
        Panel p = Panel.with(activity, Skin.remembered(activity), Local.of("Код клипа"));
        p.text(code.toUpperCase(java.util.Locale.ROOT));
        p.text(Local.of("Друг с KitsuneT откроет его в «Мои клипы» → «Открыть по коду»"));
        p.primary(Local.of("Отправить"), () -> {
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, Local.of("Клип в KitsuneT, код:") + " " + code.toUpperCase(java.util.Locale.ROOT));
            activity.startActivity(Intent.createChooser(send, null));
        });
        p.quiet(Text.CLOSE, null);
        p.show();
    }

    private static void askCode(final Activity activity) {
        Panel p = Panel.with(activity, Skin.remembered(activity), Local.of("Открыть по коду"));
        final EditText field = p.field(Local.of("Код из 7 символов"));
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        p.primaryKeepOpen(Local.of("Открыть"), () -> {
            final String code = field.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
            if (!ClipPlan.validCode(code)) { Screen.say(Local.of("Код — 7 букв и цифр")); return; }
            p.close();
            fetch(activity, code);
        });
        p.quiet(Local.of("Отмена"), null);
        p.show();
    }

    private static void fetch(final Activity activity, final String code) {
        Net.away("clip open", () -> {
            ClipPlan.Clip clip = null;
            int status = 0;
            java.net.HttpURLConnection link = null;
            try {
                link = (java.net.HttpURLConnection) new java.net.URL(URL_BASE + "/clip/" + code).openConnection();
                link.setConnectTimeout(15000);
                link.setReadTimeout(20000);
                link.setRequestProperty("User-Agent", "KitsuneT");
                link.setRequestProperty("x-kitsunet-device", device());
                status = link.getResponseCode();
                if (status == 200) {
                    java.io.InputStream in = link.getInputStream();
                    byte[] raw = new byte[8192];
                    int n = 0, got;
                    while (n < raw.length && (got = in.read(raw, n, raw.length - n)) > 0) n += got;
                    in.close();
                    org.json.JSONObject r = new org.json.JSONObject(new String(raw, 0, n, "UTF-8"));
                    long start = Math.round(r.getDouble("start") * 1000), end = Math.round(r.getDouble("end") * 1000);
                    String aid = r.getString("aid"), caption = r.optString("caption");
                    if (ClipPlan.problem(aid, start, end, caption).isEmpty())
                        clip = new ClipPlan.Clip(aid, start, end, caption, r.optLong("at", System.currentTimeMillis()));
                }
            } catch (Throwable error) {
                Diary.note("clip open: " + error);
            } finally {
                if (link != null) link.disconnect();
            }
            final ClipPlan.Clip found = clip;
            final int answer = status;
            main.post(() -> {
                if (found == null) {
                    Screen.say(answer == 404 ? Local.of("Такого клипа нет")
                            : answer == 429 ? Local.of("Слишком часто, попробуйте позже")
                            : Local.of("Не получилось открыть клип"));
                    return;
                }
                save(found);
                play(activity, found);
            });
        });
    }

    /** A random id made once on this phone; only for the Worker's hourly limits. */
    static String device() {
        SharedPreferences s = prefs();
        String id = s.getString(DEVICE, "");
        if (id.matches("[a-f0-9]{32}")) return id;
        byte[] raw = new byte[16];
        new java.security.SecureRandom().nextBytes(raw);
        StringBuilder out = new StringBuilder();
        for (byte b : raw) out.append(String.format(java.util.Locale.ROOT, "%02x", b & 0xff));
        id = out.toString();
        s.edit().putString(DEVICE, id).apply();
        return id;
    }

    private static SharedPreferences prefs() { return Kitsune.context().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
}
