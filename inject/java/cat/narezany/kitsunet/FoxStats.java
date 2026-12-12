package cat.narezany.kitsunet;

import android.content.Context;

import java.lang.ref.WeakReference;
import java.util.Calendar;

/**
 * The local statistics behind the Fox badges and the Wrapped: when sessions
 * begin, how long videos are watched, how many were liked and saved. Counts
 * only -- no video ids, no texts, nothing about anybody else. Fed by
 * {@link PlayerTools} each time a new video starts playing.
 */
final class FoxStats {

    private FoxStats() {}

    /** A gap this long between two videos starts a new session. */
    private static final long SESSION_GAP = 30L * 60 * 1000;
    /** One video is never counted as watched for longer than this (a phone left on the table). */
    private static final long LONGEST_WATCH = 10L * 60 * 1000;

    private static WeakReference<Object> playing = new WeakReference<>(null);
    private static long startedAt;
    private static long lastPlay;
    private static int sinceCheck;

    /** A new video started playing. */
    static synchronized void played(Object post) {
        try {
            Context context = Kitsune.context();
            if (context == null || post == null) return;
            ReachRadar.seen(context, post);
            if (!FoxStore.collecting()) return;
            long now = System.currentTimeMillis();
            FoxRules.Week week = FoxStore.week(context);

            // the one before it: how long it was watched, and whether it was liked or saved meanwhile
            Object previous = playing.get();
            if (previous != null && startedAt > 0) {
                week.watchMs += Math.max(0, Math.min(LONGEST_WATCH, now - startedAt));
                if (NativeRead.number(NativeRead.get(previous, "getUserDigg")) == 1) week.likes++;
                if (NativeRead.number(NativeRead.get(previous, "getCollectStatus")) == 1) {
                    week.saves++;
                    FoxStore.addSave(context);
                }
            }

            boolean session = lastPlay == 0 || now - lastPlay > SESSION_GAP;
            if (session) {
                int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
                week.sessions++;
                week.hours[hour]++;
                if (FoxRules.isNightHour(hour)) week.nightSessions++;
            }
            week.views++;
            FoxStore.saveWeek(context, week);

            playing = new WeakReference<>(post);
            startedAt = now;
            lastPlay = now;
            if (session || ++sinceCheck >= 20) {
                sinceCheck = 0;
                FoxBadges.evaluate(context);
            }
        } catch (Throwable error) {
            Diary.note("fox stats: " + error);
        }
    }
}
