package cat.narezany.kitsunet;

/**
 * Every threshold and date of the Fox badges, the weekly Wrapped, the reach
 * radar and the anti-algorithm mode, in one place. Nothing here touches
 * Android, so the rules that read it can be tested on a computer.
 */
final class FoxConfig {

    private FoxConfig() {}

    // ------------------------------------------------------------ badges

    /** "Новичок" goes to anyone who first ran KitsuneT before this moment, local time. */
    static final int NOVICE_UNTIL_YEAR = 2027, NOVICE_UNTIL_MONTH = 1, NOVICE_UNTIL_DAY = 1;

    /** "Ночной лис": more than this share of the week's sessions began in [FROM, TO) hours. */
    static final int NIGHT_FROM_HOUR = 0, NIGHT_TO_HOUR = 5;
    static final double NIGHT_SHARE = 0.40;

    /** "Тихий следопыт": more than this many views in a week, likes under this share of them. */
    static final int TRACKER_MIN_VIEWS = 200;
    static final double TRACKER_MAX_LIKE_RATE = 0.02;

    /** "Хомяк-сохранятор": at least this many videos saved, all time. */
    static final int HOARDER_MIN_SAVES = 100;

    /** The day the Wrapped comes out (java.util.Calendar's numbering). */
    static final int WRAPPED_DAY = java.util.Calendar.SUNDAY;

    /**
     * The only account that may grant admin badges (creator, supporter, creator's friend).
     * The owner's numeric TikTok id; empty means nobody.
     */
    static final String OWNER_UID = "7530386370533180421";
    /** Everybody who may give badges: the owner and the owner's other accounts. */
    static final String[] ADMIN_UIDS = {OWNER_UID, "7699030301415310356"};

    static boolean admin(String uid) {
        if (uid == null) return false;
        for (String one : ADMIN_UIDS) if (one.equals(uid)) return true;
        return false;
    }

    // ------------------------------------------------------------ radar

    /** At or above this share of the baseline the video is "В норме". */
    static final double RADAR_OK = 0.70;
    /** Below this share it "Похоже на ограничение"; between the two it "Просело". */
    static final double RADAR_LOW = 0.30;
    /** The baseline is the median first-day views of this many of the latest videos. */
    static final int RADAR_BASELINE_VIDEOS = 10;
    /** With fewer earlier videos than this there is not enough to compare against. */
    static final int RADAR_MIN_VIDEOS = 5;
    /** At or above this share of views from followers, the traffic looks held back. */
    static final double RADAR_FOLLOWERS_ONLY = 0.90;
    /** Growth over the last window below this share of the first window's is a cliff. */
    static final double RADAR_CLIFF = 0.05;
    /** How many samples each window of the cliff test spans. */
    static final int RADAR_CLIFF_WINDOW = 3;
    static final long RADAR_SAMPLE_EVERY_MS = 60L * 60 * 1000;
    static final long RADAR_WATCH_MS = 48L * 60 * 60 * 1000;
    static final long RADAR_BASELINE_MS = 24L * 60 * 60 * 1000;

    // ------------------------------------------------------------ anti-algorithm

    /** While the mode is on, every N-th recommended video is left out of the feed. */
    static final int ANTI_SKIP_EVERY = 3;
    static final long ANTI_SHORT_MS = 15L * 60 * 1000;
    static final long ANTI_HOUR_MS = 60L * 60 * 1000;
}
