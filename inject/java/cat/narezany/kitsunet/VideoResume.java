package cat.narezany.kitsunet;

/**
 * Continuing a video where it was left: TikTok has this itself, behind its own experiment.
 * The hooks in the patcher ask here, and with the switch on they are told yes.
 */
public final class VideoResume {

    static final String KEY = "resume_video";

    private VideoResume() {}

    public static boolean on() {
        try {
            return AccountAppearance.prefs(Kitsune.context()).getBoolean(KEY, false);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static Boolean enabledBox() {
        return on();
    }

    static void set(boolean on) {
        AccountAppearance.prefs(Kitsune.context()).edit().putBoolean(KEY, on).apply();
    }
}
