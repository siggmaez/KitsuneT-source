package cat.narezany.kitsunet;

import java.util.ArrayList;
import java.util.List;

/**
 * The radio's decisions, with nothing of Android in them so they can be tested: when a video
 * has ended, how long the sleep timer has left, and the list of videos the person kept.
 */
final class RadioPlan {

    private RadioPlan() {}

    /** Sleep timers offered, in minutes; 0 is none. */
    static final int[] SLEEP = {0, 15, 30, 60};

    /** How close to its end a video counts as finished, in milliseconds. */
    static final long END_MARGIN = 600;

    /** How many kept videos are remembered. */
    static final int KEPT_MAX = 300;

    /**
     * Whether the video has ended since the last look: it reached its last moments, or TikTok
     * looped it back to the start after being near the end.
     */
    static boolean ended(long previous, long position, long duration) {
        if (duration <= 0 || position < 0) return false;
        if (position >= duration - END_MARGIN) return true;
        return previous >= duration - 2000 && position < previous && position < 1500;
    }

    /** Milliseconds left on the sleep timer, 0 when it is up, -1 when there is none. */
    static long sleepLeft(long startedAt, int minutes, long now) {
        if (minutes <= 0) return -1;
        return Math.max(0, startedAt + minutes * 60_000L - now);
    }

    static boolean validSleep(int minutes) {
        for (int m : SLEEP) if (m == minutes) return true;
        return false;
    }

    /** The kept list with one more video at its front; no duplicates, at most KEPT_MAX. */
    static List<String> keep(List<String> kept, String aid) {
        List<String> out = new ArrayList<String>();
        if (aid == null || aid.isEmpty()) return kept == null ? out : new ArrayList<String>(kept);
        out.add(aid);
        if (kept != null) for (String a : kept) if (!aid.equals(a) && out.size() < KEPT_MAX) out.add(a);
        return out;
    }

    /** "15 минут"-style text for a sleep choice. */
    static String sleepLabel(int minutes) {
        return minutes <= 0 ? "Без таймера" : RuPlural.of(minutes, RuPlural.MINUTES);
    }
}
