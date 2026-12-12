package cat.narezany.kitsunet;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.View;
import android.view.ViewGroup;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * «Радио»: videos change by themselves when they end, the sound goes on with the screen off,
 * and a notification has «Оставить», «Пропустить» and «Пауза». Everything stays on the phone.
 */
public final class Radio {

    private Radio() {}

    static final String PREFS = "kitsunet_radio", KEPT = "kept", SLEEP = "sleep_minutes";
    private static final String CHANNEL = "kitsunet_radio";
    private static final int NOTICE = 0x4b52;
    private static final String ACT_KEEP = "cat.narezany.kitsunet.radio.KEEP",
            ACT_SKIP = "cat.narezany.kitsunet.radio.SKIP", ACT_PAUSE = "cat.narezany.kitsunet.radio.PAUSE",
            ACT_STOP = "cat.narezany.kitsunet.radio.STOP";
    private static final String PAGER = "com.ss.android.ugc.aweme.common.widget.VerticalViewPager";

    private static final Handler main = new Handler(Looper.getMainLooper());
    private static volatile boolean on, paused;
    private static long previous = -1, startedAt;
    private static int stalls;
    private static String lastAid = "";
    private static WeakReference<Activity> feed = new WeakReference<Activity>(null);
    private static PowerManager.WakeLock lock;
    private static BroadcastReceiver receiver;

    static boolean isOn() { return on; }

    /** Set while the radio pauses the player itself, so its own pause is not skipped. */
    private static volatile boolean pausing;
    private static int held;

    /**
     * Where the build sends TikTok's pauses of the player: true skips the pause. The radio holds
     * the sound while it is on and not paused by the person.
     */
    public static boolean holding() {
        boolean hold = on && !paused && !pausing;
        if (hold && held++ % 20 == 0) Diary.note("radio: kept TikTok from pausing");
        return hold;
    }

    static int sleepMinutes() {
        int m = prefs().getInt(SLEEP, 0);
        return RadioPlan.validSleep(m) ? m : 0;
    }

    static void setSleepMinutes(int minutes) {
        if (!RadioPlan.validSleep(minutes)) return;
        prefs().edit().putInt(SLEEP, minutes).apply();
        startedAt = System.currentTimeMillis();
    }

    /** Turns the radio on from the feed. */
    static void start(Activity activity) {
        if (activity != null) feed = new WeakReference<Activity>(activity);
        if (on) return;
        on = true;
        paused = false;
        previous = -1;
        startedAt = System.currentTimeMillis();
        Context app = Kitsune.context();
        try {
            PowerManager power = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
            lock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "kitsunet:radio");
            lock.acquire(3 * 60 * 60_000L);
        } catch (Throwable error) { Diary.note("radio lock: " + error); }
        listen(app);
        notice();
        main.post(tick);
        Screen.say(Local.of("Радио включено"));
    }

    static void stop() {
        if (!on) return;
        on = false;
        main.removeCallbacks(tick);
        try { if (lock != null && lock.isHeld()) lock.release(); } catch (Throwable ignored) {}
        lock = null;
        try { Kitsune.context().unregisterReceiver(receiver); } catch (Throwable ignored) {}
        receiver = null;
        try { manager().cancel(NOTICE); } catch (Throwable ignored) {}
    }

    static void toggle(Activity activity) { if (on) stop(); else start(activity); }

    private static final Runnable tick = new Runnable() {
        public void run() {
            if (!on) return;
            try { step(); } catch (Throwable error) { Diary.note("radio: " + error); }
            main.postDelayed(this, 500);
        }
    };

    private static void step() {
        long left = RadioPlan.sleepLeft(startedAt, sleepMinutes(), System.currentTimeMillis());
        if (left == 0) { stop(); pausePlayer(); return; }
        Object player = PlayerTools.manager();
        if (player == null) return;
        String aid = PlayerTools.aid();
        if (!aid.equals(lastAid)) { lastAid = aid; previous = -1; notice(); }
        long position = PlayerTools.position(player), duration = PlayerTools.duration(player);
        if (paused) return;
        // the screen went off and TikTok paused the player: the radio plays on
        if (previous >= 0 && position == previous && duration > 0 && position < duration - RadioPlan.END_MARGIN) {
            if (++stalls == 1) Diary.note("radio: the player stopped at " + position + ", resuming");
            resumePlayer();
        } else stalls = 0;
        if (RadioPlan.ended(previous, position, duration)) { previous = -1; next(); return; }
        previous = position;
    }

    /** To the next video in the feed. */
    static void next() { turn(1); }

    /** To the previous video in the feed; also used by voice commands. */
    static void previous() { turn(-1); }

    private static void turn(int by) {
        View pager = pager();
        if (pager == null) { Diary.note("radio: no feed pager"); return; }
        try {
            int at = ((Number) pager.getClass().getMethod("getCurrentItem").invoke(pager)).intValue();
            if (at + by < 0) return;
            java.lang.reflect.Method turn;
            try { turn = pager.getClass().getMethod("setCurrentItemWithDefaultVelocity", int.class); }
            catch (NoSuchMethodException older) { turn = pager.getClass().getMethod("setCurrentItem", int.class); }
            turn.invoke(pager, at + by);
        } catch (Throwable error) {
            // TODO: if VerticalViewPager's paging methods are renamed in a build, the radio cannot turn the page
            Diary.note("radio next: " + error);
        }
    }

    /** «Оставить»: the current video goes into the radio's kept list. */
    static void keepCurrent() {
        String aid = PlayerTools.aid();
        if (aid.isEmpty()) { Screen.say(Text.VIDEO_NOT_READY); return; }
        List<String> kept = RadioPlan.keep(kept(), aid);
        prefs().edit().putString(KEPT, new org.json.JSONArray(kept).toString()).apply();
        // TODO: TikTok's own «Избранное» needs its collect request, which the mod has no hook on;
        // the video is kept in KitsuneT's list (Радио → Оставленные) instead
        Screen.say(Local.of("Видео оставлено"));
    }

    static List<String> kept() {
        List<String> out = new ArrayList<String>();
        try {
            org.json.JSONArray a = new org.json.JSONArray(prefs().getString(KEPT, "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        } catch (Throwable ignored) {}
        return out;
    }

    static void togglePause() {
        paused = !paused;
        if (paused) pausePlayer(); else resumePlayer();
        notice();
    }

    /** Pauses TikTok's player; also used by clips, so the radio's hold lets it through. */
    static void pausePlayer() {
        Object player = PlayerTools.manager();
        if (player == null) return;
        pausing = true;
        try { pauseNow(player); } finally { pausing = false; }
    }

    private static void pauseNow(Object player) {
        // "tryPausePlay 1": X/04B5.LJLZ(Z) in 47.9.3, X/0qWW.LJLJI(Z) in 47.2.41
        for (String name : new String[]{"LJLZ", "LJLJI"}) {
            try { player.getClass().getMethod(name, boolean.class).invoke(player, false); return; }
            catch (NoSuchMethodException other) { /* the next build's name */ }
            catch (Throwable error) { Diary.note("radio pause: " + error); return; }
        }
        call(player, "pause", "pausePlay");
    }

    private static void resumePlayer() {
        // TODO: if none of these names exist in this TikTok build, the player stays paused with the screen off
        // "resumePlay": X/04B5.LJIJ() in 47.9.3, X/0qWW.LJIILLIIL() in 47.2.41
        call(PlayerTools.manager(), "LJIJ", "LJIILLIIL", "resume", "resumePlay", "play");
    }

    private static void call(Object target, String... names) {
        if (target == null) return;
        for (String name : names) {
            try { target.getClass().getMethod(name).invoke(target); return; }
            catch (NoSuchMethodException tryNext) { /* the next name */ }
            catch (Throwable error) { Diary.note("radio " + name + ": " + error); return; }
        }
        Diary.note("radio: the player has none of " + java.util.Arrays.toString(names));
    }

    private static View pager() {
        // the feed the radio was started on, else the screen in front (voice commands)
        Activity activity = feed.get();
        View found = activity == null ? null : find(activity.getWindow().getDecorView(), 0);
        if (found != null) return found;
        Activity now = Screen.now();
        return now == null ? null : find(now.getWindow().getDecorView(), 0);
    }

    private static View find(View view, int depth) {
        if (view == null || depth > 40) return null;
        if (view.getClass().getName().equals(PAGER) && view.getVisibility() == View.VISIBLE) return view;
        if (view instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) { View f = find(g.getChildAt(i), depth + 1); if (f != null) return f; }
        }
        return null;
    }

    private static void listen(Context app) {
        receiver = new BroadcastReceiver() {
            public void onReceive(Context c, Intent intent) {
                String a = intent == null ? "" : String.valueOf(intent.getAction());
                if (ACT_KEEP.equals(a)) keepCurrent();
                else if (ACT_SKIP.equals(a)) next();
                else if (ACT_PAUSE.equals(a)) togglePause();
                else if (ACT_STOP.equals(a)) stop();
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(ACT_KEEP); filter.addAction(ACT_SKIP); filter.addAction(ACT_PAUSE); filter.addAction(ACT_STOP);
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else app.registerReceiver(receiver, filter);
    }

    private static PendingIntent action(String name, int code) {
        Context app = Kitsune.context();
        Intent intent = new Intent(name).setPackage(app.getPackageName());
        return PendingIntent.getBroadcast(app, code, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static NotificationManager manager() {
        return (NotificationManager) Kitsune.context().getSystemService(Context.NOTIFICATION_SERVICE);
    }

    @SuppressWarnings("deprecation")
    private static void notice() {
        if (!on) return;
        try {
            Context app = Kitsune.context();
            NotificationManager m = manager();
            if (Build.VERSION.SDK_INT >= 26 && m.getNotificationChannel(CHANNEL) == null)
                m.createNotificationChannel(new NotificationChannel(CHANNEL, "KitsuneT: Радио", NotificationManager.IMPORTANCE_LOW));
            Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(app, CHANNEL) : new Notification.Builder(app);
            int minutes = sleepMinutes();
            String text = paused ? Local.of("На паузе") : Local.of("Видео сменяются сами");
            if (minutes > 0) text += " · " + Local.of("сон через") + " " + RuPlural.of(
                    Math.max(1, RadioPlan.sleepLeft(startedAt, minutes, System.currentTimeMillis()) / 60_000L), RuPlural.MINUTES);
            b.setSmallIcon(app.getApplicationInfo().icon).setContentTitle(Local.of("Радио KitsuneT")).setContentText(text)
                    .setOngoing(true).setOnlyAlertOnce(true).setDeleteIntent(action(ACT_STOP, 4))
                    .addAction(0, Local.of("Оставить"), action(ACT_KEEP, 1))
                    .addAction(0, Local.of("Пропустить"), action(ACT_SKIP, 2))
                    .addAction(0, paused ? Local.of("Играть") : Local.of("Пауза"), action(ACT_PAUSE, 3));
            m.notify(NOTICE, b.build());
        } catch (Throwable error) { Diary.note("radio notice: " + error); }
    }

    /** The panel: on/off, the sleep timer, the kept videos. */
    static void choose(Activity activity) {
        Panel p = Panel.with(activity, Skin.remembered(activity), Local.of("Радио"));
        p.item("play_circle", on ? Local.of("Выключить радио") : Local.of("Включить радио"),
                Local.of("Видео листаются сами, звук идёт в фоне"), () -> toggle(activity));
        p.item("schedule", Local.of("Таймер сна"), RadioPlan.sleepLabel(sleepMinutes()), () -> {
            String[] names = new String[RadioPlan.SLEEP.length];
            for (int i = 0; i < names.length; i++) names[i] = RadioPlan.sleepLabel(RadioPlan.SLEEP[i]);
            new ModDialog.Builder(activity).setItems(names, (d, i) -> { setSleepMinutes(RadioPlan.SLEEP[i]); notice(); }).show();
        });
        final List<String> kept = kept();
        p.item("bookmark", Local.of("Оставленные"), RuPlural.of(kept.size(), RuPlural.VIDEOS), () -> {
            if (kept.isEmpty()) { Screen.say(Local.of("Пока ничего не оставлено")); return; }
            final String[] rows = kept.toArray(new String[0]);
            new ModDialog.Builder(activity).setItems(rows, (d, i) -> open(activity, rows[i])).show();
        });
        p.quiet(Text.CLOSE, null);
        p.show();
    }

    /** Opens a video by its id in TikTok. */
    static void open(Context context, String aid) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.tiktok.com/@/video/" + aid))
                    .setPackage(context.getPackageName()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Throwable error) { Diary.note("open video: " + error); }
    }

    private static SharedPreferences prefs() { return Kitsune.context().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
}
