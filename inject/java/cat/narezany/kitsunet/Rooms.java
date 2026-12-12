package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * «Совместный просмотр»: up to four people in a room see the same video at the same place.
 * Any member turns the page and the others follow, unless only the creator may. Reactions are
 * six emoji shown over the video for two seconds. The phone asks the Worker every 1.5 seconds.
 */
public final class Rooms {

    private Rooms() {}

    private static final String URL_BASE = CloudShown.URL_BASE;
    private static final Handler main = new Handler(Looper.getMainLooper());

    private static volatile String code = "", member = "";
    private static volatile boolean owner;
    private static volatile RoomPlan.Remote last;
    private static volatile long lastVersion = -1;
    private static volatile String lastSent = "", opening = "";
    private static volatile long openingPosition, openingSince;
    private static final Set<Long> shownReactions = new HashSet<Long>();
    private static Thread loop;

    static boolean inRoom() { return !code.isEmpty(); }

    // ------------------------------------------------------------ the panel

    static void choose(final Activity activity) {
        Panel p = Panel.with(activity, Skin.remembered(activity), Local.of("Совместный просмотр"));
        if (!inRoom()) {
            p.text(Local.of("Смотрите одно видео вместе: до 4 человек, листаете вместе, реакции видны всем"));
            p.item("group", Local.of("Создать комнату"), Local.of("Получите код и отправьте его друзьям"), () -> create(activity));
            p.item("link", Local.of("Войти по коду"), Local.of("Код из 6 символов от друга"), () -> askCode(activity));
        } else {
            RoomPlan.Remote r = last;
            p.text(Local.of("Комната") + " " + code.toUpperCase(Locale.ROOT)
                    + (r == null ? "" : " · " + RoomPlan.membersText(r.members)));
            p.item("favorite_border", Local.of("Реакция"), Local.of("Видна всем в комнате 2 секунды"), () -> react(activity));
            p.item("share", Local.of("Пригласить"), Local.of("Отправить код комнаты"), () -> invite(activity));
            if (owner) {
                final boolean only = r != null && r.leaderOnly;
                p.item("lock", Local.of("Листает только создатель"), only ? Local.of("Включено") : Local.of("Выключено"),
                        () -> setLeaderOnly(!only));
            }
            p.item("close", Local.of("Выйти из комнаты"), null, Rooms::leave);
        }
        p.quiet(Text.CLOSE, null);
        p.show();
    }

    private static void askCode(final Activity activity) {
        Panel p = Panel.with(activity, Skin.remembered(activity), Local.of("Войти по коду"));
        final EditText field = p.field(Local.of("Код комнаты"));
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        p.primaryKeepOpen(Local.of("Войти"), () -> {
            String c = field.getText().toString().trim().toLowerCase(Locale.ROOT);
            if (!RoomPlan.validCode(c)) { Screen.say(Local.of("Код — 6 букв и цифр")); return; }
            p.close();
            join(c);
        });
        p.quiet(Local.of("Отмена"), null);
        p.show();
    }

    private static void invite(Activity activity) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                Local.of("Смотрим вместе в KitsuneT, код комнаты:") + " " + code.toUpperCase(Locale.ROOT));
        activity.startActivity(Intent.createChooser(send, null));
    }

    private static void react(Activity activity) {
        new ModDialog.Builder(activity).setItems(RoomPlan.EMOJI, (d, i) -> sendReaction(RoomPlan.EMOJI[i])).show();
    }

    // ------------------------------------------------------------ talking to the Worker

    private static void create(final Activity activity) {
        Net.away("room create", () -> {
            org.json.JSONObject r = post("/room", "{\"device\":\"" + Clips.device() + "\"}");
            main.post(() -> {
                if (r == null || r.optString("code").isEmpty()) { Screen.say(why(r, Local.of("Не получилось создать комнату"))); return; }
                enter(r.optString("code"), r.optString("member"), true);
                invite(activity);
            });
        });
    }

    private static void join(final String c) {
        Net.away("room join", () -> {
            org.json.JSONObject r = post("/room/join", "{\"device\":\"" + Clips.device() + "\",\"code\":\"" + c + "\"}");
            main.post(() -> {
                if (r == null || r.optString("member").isEmpty()) { Screen.say(why(r, Local.of("Не получилось войти"))); return; }
                enter(r.optString("code"), r.optString("member"), false);
            });
        });
    }

    private static String why(org.json.JSONObject r, String otherwise) {
        String e = r == null ? "" : r.optString("error");
        if (e.equals("the room is full")) return Local.of("В комнате уже 4 человека");
        if (e.equals("no such room")) return Local.of("Такой комнаты нет");
        if (e.equals("too many rooms")) return Local.of("У вас уже 2 комнаты, выйдите из одной");
        if (e.equals("too often")) return Local.of("Слишком часто, попробуйте позже");
        return otherwise;
    }

    private static void enter(String c, String m, boolean creator) {
        code = c;
        member = m;
        owner = creator;
        last = null;
        lastVersion = -1;
        lastSent = "";
        opening = "";
        watchedAid = "";
        shownReactions.clear();
        Screen.say(Local.of("Вы в комнате") + " " + c.toUpperCase(Locale.ROOT));
        Diary.note("room: in " + c + (creator ? " as its creator" : ""));
        start();
    }

    static void leave() {
        final String c = code, m = member;
        code = "";
        member = "";
        stopBadge();
        if (c.isEmpty()) return;
        Net.away("room leave", () -> post("/room/" + c + "/leave", "{\"member\":\"" + m + "\"}"));
        Screen.say(Local.of("Вы вышли из комнаты"));
    }

    private static void setLeaderOnly(final boolean on) {
        final String c = code, m = member;
        Net.away("room mode", () -> post("/room/" + c + "/mode", "{\"member\":\"" + m + "\",\"leaderOnly\":" + on + "}"));
        Screen.say(on ? Local.of("Листает только создатель") : Local.of("Листают все"));
    }

    private static void sendReaction(final String emoji) {
        final String c = code, m = member;
        if (c.isEmpty()) return;
        Net.away("room react", () -> post("/room/" + c + "/react",
                "{\"member\":\"" + m + "\",\"emoji\":" + org.json.JSONObject.quote(emoji) + "}"));
    }

    private static void sendState(final String aid, final long position) {
        final String c = code, m = member;
        lastSent = aid;
        Net.away("room state", () -> {
            org.json.JSONObject r = post("/room/" + c + "/state",
                    "{\"member\":\"" + m + "\",\"aid\":\"" + aid + "\",\"position\":" + Math.max(0, position) + "}");
            if (r != null && r.has("version")) lastVersion = Math.max(lastVersion, r.optLong("version"));
            else if (r != null && r.optString("error").startsWith("only the creator"))
                main.post(() -> Screen.say(Local.of("Листает только создатель комнаты")));
        });
    }

    private static org.json.JSONObject post(String path, String body) {
        String said = Net.postResult(URL_BASE + path, body);
        try { return said == null ? null : new org.json.JSONObject(said); } catch (Throwable error) { return null; }
    }

    // ------------------------------------------------------------ following the room

    private static void start() {
        if (loop != null && loop.isAlive()) return;
        loop = new Thread(() -> {
            while (inRoom()) {
                try { poll(); } catch (Throwable error) { Diary.note("room poll: " + error); }
                try { Thread.sleep(RoomPlan.POLL_MS); } catch (InterruptedException stop) { return; }
            }
        }, "kitsunet-room");
        loop.setDaemon(true);
        loop.start();
        main.post(badge);
        main.removeCallbacks(local);
        main.post(local);
    }

    /**
     * A page turned here is told to the room at once: the poll comes round every 0.7 s and the
     * others see it only a poll after that, so waiting for it doubled the delay.
     */
    private static volatile String watchedAid = "";
    private static final Runnable local = new Runnable() {
        public void run() {
            if (!inRoom()) return;
            try {
                String here = PlayerTools.aid();
                if (here != null && !here.isEmpty() && !here.equals(watchedAid)) {
                    watchedAid = here;
                    Object player = PlayerTools.manager();
                    long position = player == null ? 0 : PlayerTools.position(player);
                    if (RoomPlan.shouldSend(last, here, lastSent, opening)) sendState(here, position);
                }
            } catch (Throwable error) {
                Diary.note("room watch: " + error);
            }
            main.postDelayed(this, 200);
        }
    };

    private static void poll() {
        final String c = code, m = member;
        if (c.isEmpty()) return;
        java.net.HttpURLConnection link = null;
        int status;
        String text = "";
        try {
            link = (java.net.HttpURLConnection) new java.net.URL(URL_BASE + "/room/" + c + "?member=" + m).openConnection();
            link.setConnectTimeout(8000);
            link.setReadTimeout(8000);
            link.setRequestProperty("User-Agent", "KitsuneT");
            status = link.getResponseCode();
            java.io.InputStream in = status >= 400 ? link.getErrorStream() : link.getInputStream();
            if (in != null) {
                java.io.ByteArrayOutputStream read = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int got;
                while ((got = in.read(buf)) > 0 && read.size() < 65536) read.write(buf, 0, got);
                in.close();
                text = read.toString("UTF-8");
            }
        } catch (Throwable error) {
            return; // no network for a moment: the next poll tries again
        } finally {
            if (link != null) link.disconnect();
        }
        if (status == 404 || status == 403) {
            Diary.note("room: " + c + " is gone (" + status + ")");
            main.post(() -> { if (c.equals(code)) { code = ""; stopBadge(); Screen.say(Local.of("Комната закрыта")); } });
            return;
        }
        if (status != 200) return;
        try {
            org.json.JSONObject j = new org.json.JSONObject(text);
            final RoomPlan.Remote r = new RoomPlan.Remote(j.optString("aid"), j.optLong("position"), j.optLong("at"),
                    j.optLong("now"), j.optLong("version"), j.optBoolean("leaderOnly"), j.optBoolean("owner"), j.optInt("members", 1));
            org.json.JSONArray list = j.optJSONArray("reactions");
            final List<long[]> ids = new ArrayList<long[]>();
            final List<String> emoji = new ArrayList<String>();
            if (list != null) for (int i = 0; i < list.length(); i++) {
                org.json.JSONObject x = list.getJSONObject(i);
                ids.add(new long[]{x.optLong("id"), x.optLong("at")});
                emoji.add(x.optString("emoji"));
            }
            main.post(() -> apply(r, ids, emoji));
        } catch (Throwable error) {
            Diary.note("room answer: " + error);
        }
    }

    /** On the main thread: follow the room, tell it about a page turned here, show reactions. */
    private static void apply(RoomPlan.Remote r, List<long[]> ids, List<String> emoji) {
        if (!inRoom()) return;
        last = r;
        owner = r.owner;
        Object player = PlayerTools.manager();
        String here = PlayerTools.aid();
        long position = player == null ? -1 : PlayerTools.position(player);

        // on the way to a video the room asked for: seek once it plays, give up after 20 seconds
        if (!opening.isEmpty()) {
            if (opening.equals(here) && player != null && PlayerTools.duration(player) > 0) {
                long late = System.currentTimeMillis() - openingSince;
                PlayerTools.seekTo(player, openingPosition + late, PlayerTools.duration(player));
                opening = "";
            } else if (System.currentTimeMillis() - openingSince > 20_000) {
                Diary.note("room: " + opening + " never started here");
                opening = "";
            }
        }

        if (RoomPlan.shouldSend(r, here, lastSent, opening)) {
            sendState(here, position);
        } else {
            RoomPlan.Step step = RoomPlan.follow(r, here, position, lastVersion);
            if (step.kind == RoomPlan.Kind.OPEN) open(step.aid, step.position);
            else if (step.kind == RoomPlan.Kind.SEEK && player != null) PlayerTools.seekTo(player, step.position, PlayerTools.duration(player));
            if (step.kind != RoomPlan.Kind.NONE) lastSent = step.aid;
        }
        lastVersion = Math.max(lastVersion, r.version);

        for (String e : RoomPlan.fresh(ids, emoji, shownReactions, r.serverNow)) showReaction(e);
        refreshBadge(r);
    }

    private static void open(String aid, long position) {
        Activity a = Screen.now();
        if (a == null) return;
        opening = aid;
        openingPosition = position;
        openingSince = System.currentTimeMillis();
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.tiktok.com/@_/video/" + aid))
                    .setPackage(a.getPackageName()));
        } catch (Throwable error) {
            Diary.note("room open: " + error);
            opening = "";
        }
    }

    // ------------------------------------------------------------ over the video

    private static java.lang.ref.WeakReference<TextView> pill = new java.lang.ref.WeakReference<TextView>(null);

    private static final Runnable badge = new Runnable() {
        public void run() {
            if (!inRoom()) { stopBadge(); return; }
            refreshBadge(last);
            main.postDelayed(this, 2000);
        }
    };

    private static void refreshBadge(RoomPlan.Remote r) {
        Activity a = Screen.now();
        if (a == null) return;
        TextView t = pill.get();
        ViewGroup root = (ViewGroup) a.getWindow().getDecorView();
        if (t == null || t.getParent() != root) {
            if (t != null && t.getParent() instanceof ViewGroup) ((ViewGroup) t.getParent()).removeView(t);
            t = new TextView(a);
            t.setTextColor(Color.WHITE);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            int pad = (int) (8 * a.getResources().getDisplayMetrics().density);
            t.setPadding(pad * 2, pad, pad * 2, pad);
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(0xAA000000);
            bg.setCornerRadius(pad * 3);
            t.setBackground(bg);
            final Activity host = a;
            t.setOnClickListener(v -> choose(host));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            lp.topMargin = pad * 12;
            root.addView(t, lp);
            pill = new java.lang.ref.WeakReference<TextView>(t);
        }
        t.setText("👥 " + code.toUpperCase(Locale.ROOT) + (r == null ? "" : " · " + r.members));
    }

    private static void stopBadge() {
        main.removeCallbacks(badge);
        TextView t = pill.get();
        if (t != null && t.getParent() instanceof ViewGroup) ((ViewGroup) t.getParent()).removeView(t);
        pill = new java.lang.ref.WeakReference<TextView>(null);
    }

    private static void showReaction(String emoji) {
        Activity a = Screen.now();
        if (a == null) return;
        final ViewGroup root = (ViewGroup) a.getWindow().getDecorView();
        final TextView t = new TextView(a);
        t.setText(emoji);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 64);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(t, lp);
        t.setScaleX(0.4f);
        t.setScaleY(0.4f);
        t.animate().scaleX(1f).scaleY(1f).translationY(-root.getHeight() / 8f).setDuration(300).start();
        main.postDelayed(() -> t.animate().alpha(0f).setDuration(300).withEndAction(() -> root.removeView(t)).start(),
                RoomPlan.REACTION_SHOWN_MS - 300);
    }
}
