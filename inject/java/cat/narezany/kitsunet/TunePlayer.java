package cat.narezany.kitsunet;

import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

final class TunePlayer {
    private TunePlayer() {}

    interface Listener {
        void changed();
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private static MediaPlayer player;
    private static Tune current;
    private static final List<Tune> queue = new ArrayList<>();
    private static int at = -1;
    private static boolean prepared, wanted, loading, repeat;
    private static String trouble;
    private static int token;
    private static AudioFocusRequest focus;
    private static final AudioManager.OnAudioFocusChangeListener FOCUS = change -> {
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pause();
        else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK && player != null && prepared) player.setVolume(0.3f, 0.3f);
        else if (change == AudioManager.AUDIOFOCUS_GAIN && player != null && prepared) player.setVolume(1f, 1f);
    };
    private static final Runnable TICK = new Runnable() {
        @Override
        public void run() {
            if (playing()) {
                tell();
                MAIN.postDelayed(this, 500);
            }
        }
    };

    static void listen(Listener listener) {
        if (!listeners.contains(listener)) listeners.add(listener);
    }

    static void unlisten(Listener listener) {
        listeners.remove(listener);
    }

    private static void tell() {
        for (Listener listener : listeners) {
            try {
                listener.changed();
            } catch (Throwable error) {
                Diary.note("tune listener: " + error);
            }
        }
        TuneService.refresh();
    }

    static Tune current() {
        return current;
    }

    static boolean playing() {
        try {
            return player != null && prepared && player.isPlaying();
        } catch (Throwable error) {
            return false;
        }
    }

    static boolean loading() {
        return loading;
    }

    static String trouble() {
        return trouble;
    }

    static boolean repeat() {
        return repeat;
    }

    static void setRepeat(boolean value) {
        repeat = value;
        tell();
    }

    static long position() {
        try {
            return player != null && prepared ? player.getCurrentPosition() : 0;
        } catch (Throwable error) {
            return 0;
        }
    }

    static long duration() {
        try {
            if (player != null && prepared && player.getDuration() > 0) {
                long real = player.getDuration();
                if (current != null && current.duration > 0 && real < current.duration * 0.6) return current.duration;
                return real;
            }
        } catch (Throwable ignored) {
        }
        return current == null ? 0 : current.duration;
    }

    static List<Tune> queue() {
        return new ArrayList<>(queue);
    }

    static int index() {
        return at;
    }

    static void jump(int index) {
        if (index < 0 || index >= queue.size()) return;
        at = index;
        start(queue.get(at));
    }

    private static boolean shuffled;

    static boolean shuffle() {
        return shuffled;
    }

    static void setShuffle(boolean value) {
        shuffled = value;
        if (value && at >= 0 && at + 1 < queue.size()) {
            List<Tune> rest = new ArrayList<>(queue.subList(at + 1, queue.size()));
            java.util.Collections.shuffle(rest);
            while (queue.size() > at + 1) queue.remove(queue.size() - 1);
            queue.addAll(rest);
        }
        tell();
    }

    private static boolean byVideo;

    static void videoStarted() {
        if (playing() || (loading && wanted)) {
            pause();
            byVideo = true;
        }
    }

    static void videoLeft() {
        if (!byVideo || current == null) return;
        byVideo = false;
        resume();
    }

    static void screen(android.app.Activity activity) {
        if (!byVideo || activity == null) return;
        String name = activity.getClass().getName();
        if (name.endsWith(".MainActivity") || name.contains(".detail.") || name.contains("Detail") && !name.contains("music")) return;
        MAIN.postDelayed(TunePlayer::videoLeft, 350);
    }

    static boolean hasNext() {
        return at >= 0 && at + 1 < queue.size();
    }

    static boolean hasPrevious() {
        return at > 0;
    }

    static boolean isCurrent(Tune tune) {
        return tune != null && tune.same(current);
    }

    static void play(Tune tune) {
        List<Tune> one = new ArrayList<>();
        one.add(tune);
        play(one, 0);
    }

    static void play(List<Tune> list, int index) {
        if (list == null || index < 0 || index >= list.size()) return;
        queue.clear();
        queue.addAll(list);
        at = index;
        start(queue.get(at));
    }

    static void toggle(Tune tune) {
        if (isCurrent(tune)) toggle();
        else play(tune);
    }

    static void toggle() {
        if (playing()) pause();
        else resume();
    }

    private static void start(final Tune tune) {
        release();
        current = tune;
        trouble = null;
        loading = true;
        wanted = true;
        final int mine = ++token;
        tell();
        Net.away("music resolve", () -> {
            String url;
            try {
                url = Tunes.resolve(tune);
            } catch (Throwable error) {
                Diary.note("music resolve " + tune.key() + ": " + error);
                MAIN.post(() -> {
                    if (mine != token) return;
                    loading = false;
                    trouble = Local.of("Не получилось загрузить трек");
                    tell();
                });
                return;
            }
            MAIN.post(() -> {
                if (mine == token) open(tune, url, mine);
            });
        });
    }

    private static void open(final Tune tune, String url, final int mine) {
        Context context = Kitsune.context();
        if (context == null) return;
        try {
            MediaPlayer made = new MediaPlayer();
            made.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            made.setWakeMode(context.getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            if (url.startsWith("/")) made.setDataSource(url);
            else {
                java.util.Map<String, String> headers = new java.util.HashMap<>();
                headers.put("User-Agent", OnlineMusic.agentFor(tune));
                made.setDataSource(context.getApplicationContext(), Uri.parse(url), headers);
            }
            made.setOnPreparedListener(mp -> {
                if (mine != token) return;
                prepared = true;
                loading = false;
                if (tune.duration == 0 && mp.getDuration() > 0) tune.duration = mp.getDuration();
                Tunes.played(tune);
                if (wanted) resume();
                else tell();
            });
            made.setOnCompletionListener(mp -> {
                if (mine != token) return;
                if (repeat) {
                    mp.seekTo(0);
                    mp.start();
                    return;
                }
                if (hasNext()) next();
                else {
                    wanted = false;
                    mp.seekTo(0);
                    tell();
                }
            });
            made.setOnErrorListener((mp, what, extra) -> {
                if (mine != token) return true;
                Diary.note("music player error " + what + "/" + extra + " " + tune.key());
                loading = false;
                prepared = false;
                tune.stream = null;
                trouble = Local.of("Не получилось включить трек");
                tell();
                return true;
            });
            player = made;
            made.prepareAsync();
            TuneService.start(context);
        } catch (Throwable error) {
            Diary.note("music open: " + error);
            loading = false;
            trouble = Local.of("Не получилось включить трек");
            tell();
        }
    }

    private static boolean takeFocus() {
        Context context = Kitsune.context();
        if (context == null) return true;
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audio == null) return true;
        if (Build.VERSION.SDK_INT >= 26) {
            if (focus == null) {
                focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        .setOnAudioFocusChangeListener(FOCUS, MAIN).build();
            }
            return audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_FAILED;
        }
        return audio.requestAudioFocus(FOCUS, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) != AudioManager.AUDIOFOCUS_REQUEST_FAILED;
    }

    private static void dropFocus() {
        Context context = Kitsune.context();
        AudioManager audio = context == null ? null : (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audio == null) return;
        if (Build.VERSION.SDK_INT >= 26 && focus != null) audio.abandonAudioFocusRequest(focus);
        else audio.abandonAudioFocus(FOCUS);
    }

    static void resume() {
        byVideo = false;
        if (current == null) return;
        if (player == null) {
            start(current);
            return;
        }
        wanted = true;
        if (!prepared) {
            tell();
            return;
        }
        if (!takeFocus()) return;
        try {
            player.setVolume(1f, 1f);
            player.start();
        } catch (Throwable error) {
            Diary.note("music start: " + error);
        }
        Context context = Kitsune.context();
        if (context != null) TuneService.start(context);
        MAIN.removeCallbacks(TICK);
        MAIN.post(TICK);
        tell();
    }

    static void pause() {
        wanted = false;
        byVideo = false;
        try {
            if (player != null && prepared && player.isPlaying()) player.pause();
        } catch (Throwable error) {
            Diary.note("music pause: " + error);
        }
        MAIN.removeCallbacks(TICK);
        tell();
    }

    static void seek(long ms) {
        if (player == null || !prepared) return;
        long end = duration();
        if (end > 0) ms = Math.max(0, Math.min(end - 500, ms));
        try {
            player.seekTo((int) Math.max(0, ms));
        } catch (Throwable error) {
            Diary.note("music seek: " + error);
        }
        tell();
    }

    static void skip(long by) {
        seek(position() + by);
    }

    static void restart() {
        if (player != null && prepared) {
            seek(0);
            if (!playing()) resume();
        } else if (current != null) start(current);
    }

    static void next() {
        if (!hasNext()) return;
        at++;
        start(queue.get(at));
    }

    static void previous() {
        if (position() > 4000 || !hasPrevious()) {
            restart();
            return;
        }
        at--;
        start(queue.get(at));
    }

    static void stop() {
        token++;
        release();
        current = null;
        queue.clear();
        at = -1;
        loading = false;
        dropFocus();
        Context context = Kitsune.context();
        if (context != null) context.stopService(new Intent(context, TuneService.class));
        tell();
    }

    private static void release() {
        MAIN.removeCallbacks(TICK);
        prepared = false;
        MediaPlayer old = player;
        player = null;
        if (old != null) {
            try {
                old.reset();
                old.release();
            } catch (Throwable ignored) {
            }
        }
    }
}
