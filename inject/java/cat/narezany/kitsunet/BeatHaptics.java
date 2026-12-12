package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.audiofx.Visualizer;
import android.os.VibrationEffect;
import android.os.Vibrator;

/**
 * The phone taps along with what is playing. The system's Visualizer gives the spectrum of the
 * output; it needs the microphone permission although no microphone is read.
 */
final class BeatHaptics {

    static final String KEY = "beat_haptics", MODE = "beat_haptics_mode", POWER = "beat_haptics_power";
    static final int BASS = 0, RHYTHM = 1;
    static final String[] MODES = {"Басы", "Ритм"};
    static final String[] POWERS = {"Слабая", "Средняя", "Сильная"};

    private static Visualizer listening;
    private static boolean camera;

    private BeatHaptics() {}

    static boolean on() {
        try {
            return AccountAppearance.prefs(Kitsune.context()).getBoolean(KEY, false);
        } catch (Throwable ignored) {
            return false;
        }
    }

    static void set(boolean on) {
        AccountAppearance.prefs(Kitsune.context()).edit().putBoolean(KEY, on).apply();
        update();
    }

    private static int number(String key, int fallback, int most) {
        try {
            return Math.max(0, Math.min(most, AccountAppearance.prefs(Kitsune.context()).getInt(key, fallback)));
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    static int mode() {
        return number(MODE, BASS, 1);
    }

    static void setMode(int mode) {
        AccountAppearance.prefs(Kitsune.context()).edit().putInt(MODE, mode).apply();
    }

    static int power() {
        return number(POWER, 1, 2);
    }

    static void setPower(int power) {
        AccountAppearance.prefs(Kitsune.context()).edit().putInt(POWER, power).apply();
    }

    static boolean allowed(Context context) {
        return context.checkSelfPermission("android.permission.RECORD_AUDIO") == PackageManager.PERMISSION_GRANTED;
    }

    /** The screen in front: while filming the phone must not shake. */
    static void screen(Activity activity) {
        String name = activity.getClass().getName().toLowerCase(java.util.Locale.ROOT);
        camera = name.contains("record") || name.contains("camera") || name.contains("shoot")
                || name.contains("live");
        update();
    }

    static synchronized void update() {
        try {
            Context context = Kitsune.context();
            boolean wanted = context != null && on() && Visits.visible() && !camera && allowed(context);
            if (wanted && listening == null) start(context);
            else if (!wanted && listening != null) stop();
        } catch (Throwable error) {
            stop();
            Diary.note("beat: " + error);
        }
    }

    private static void start(Context context) {
        final Vibrator vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator == null || !vibrator.hasVibrator()) return;
        Visualizer visualizer = new Visualizer(0);
        visualizer.setEnabled(false);
        visualizer.setCaptureSize(Visualizer.getCaptureSizeRange()[1]);
        visualizer.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
            private final byte[] before = new byte[Visualizer.getCaptureSizeRange()[1]];
            private float average;
            private long last;

            @Override public void onWaveFormDataCapture(Visualizer v, byte[] wave, int rate) {}

            @Override public void onFftDataCapture(Visualizer v, byte[] spectrum, int rate) {
                float now = mode() == BASS ? bass(spectrum, 8) : flux(spectrum, before);
                System.arraycopy(spectrum, 0, before, 0, Math.min(spectrum.length, before.length));
                long time = android.os.SystemClock.uptimeMillis();
                if (now > average * 1.45f && now > 12f && time - last > 160) {
                    last = time;
                    int[] strength = {70, 150, 255};
                    vibrator.vibrate(VibrationEffect.createOneShot(22, strength[power()]));
                }
                average = average * .9f + now * .1f;
            }
        }, Visualizer.getMaxCaptureRate(), false, true);
        visualizer.setEnabled(true);
        listening = visualizer;
    }

    private static void stop() {
        Visualizer visualizer = listening;
        listening = null;
        if (visualizer == null) return;
        try {
            visualizer.setEnabled(false);
            visualizer.release();
        } catch (Throwable ignored) {}
    }

    /** How loud the lowest bins are. The data is pairs of real and imaginary after the first two bytes. */
    static float bass(byte[] spectrum, int bins) {
        float sum = 0;
        int used = 0;
        for (int i = 2; i + 1 < spectrum.length && used < bins; i += 2, used++)
            sum += (float) Math.hypot(spectrum[i], spectrum[i + 1]);
        return used == 0 ? 0 : sum / used;
    }

    /** How much louder the whole spectrum has become since the frame before. */
    static float flux(byte[] spectrum, byte[] before) {
        float sum = 0;
        int used = 0;
        for (int i = 2; i + 1 < spectrum.length && i + 1 < before.length; i += 2, used++) {
            double rise = Math.hypot(spectrum[i], spectrum[i + 1]) - Math.hypot(before[i], before[i + 1]);
            if (rise > 0) sum += (float) rise;
        }
        return used == 0 ? 0 : sum * 8 / used;
    }
}
