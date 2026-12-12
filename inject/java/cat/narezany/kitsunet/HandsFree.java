package cat.narezany.kitsunet;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.ArrayList;

/**
 * «Управление без рук» (experimental): voice commands «дальше», «назад», «лайк», «сохранить», «стоп».
 *
 * Privacy: only Android's on-device recognizer is used. When the phone has none, listening does not
 * start at all, so speech never goes to a server. The mod keeps no sound and no text of what was
 * said: only the command is acted on. A microphone pill stays on screen the whole time, and
 * listening stops after five minutes with nothing said.
 *
 * Head gestures are not made: see headGesturesWhy().
 */
public final class HandsFree {

    private HandsFree() {}

    static final String VOICE = "handsfree_voice", HEAD = "handsfree_head";
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static SpeechRecognizer recognizer;
    private static volatile boolean listening;
    private static long lastHeardAt;

    // ------------------------------------------------------------ settings

    static boolean voiceAllowed() { return prefs().getBoolean(VOICE, false); }

    static boolean listening() { return listening; }

    /** The settings switch: on asks first, with what it does and does not do with sound. */
    static void setVoice(final Activity activity, boolean on, final Runnable refused) {
        if (!on) {
            prefs().edit().putBoolean(VOICE, false).apply();
            stop();
            return;
        }
        Panel p = Panel.with(activity, Skin.remembered(activity), Local.of("Голосовые команды"));
        p.text(Local.of("Экспериментально. Пока вы слушаете, KitsuneT использует микрофон, чтобы понять команды «дальше», "
                + "«назад», «лайк», «сохранить», «стоп»."));
        p.text(Local.of("Распознавание идёт только на телефоне. Если на телефоне нет офлайн-распознавания, команды не включатся. "
                + "Звук и текст сказанного не сохраняются и никуда не отправляются."));
        p.text(Local.of("Пока идёт прослушивание, на экране виден значок микрофона. Через 5 минут тишины оно выключится само."));
        p.primary(Local.of("Включить"), () -> {
            prefs().edit().putBoolean(VOICE, true).apply();
            Screen.say(Local.of("Запускайте через «Действия видео» → «Слушать команды»"));
        });
        p.quiet(Local.of("Отмена"), () -> { if (refused != null) refused.run(); });
        p.show();
    }

    /**
     * Why there are no head gestures. Nodding needs the head's tilt from the front camera; Android
     * has no such detector of its own (android.media.FaceDetector finds eyes on a still picture, not
     * a nod), and ML Kit cannot be added: it is a Play Services library with native parts, and the
     * mod is built into TikTok's own apk without new libraries. Guessing a nod from eye positions
     * alone would turn pages on its own.
     */
    static String headGesturesWhy() {
        return Local.of("Недоступно: для кивков нужен детектор наклона головы (например, ML Kit), а в мод нельзя добавить "
                + "такую библиотеку. Встроенный детектор Android находит только глаза на снимке, и кивки по нему "
                + "срабатывали бы сами. Пока работает только голос.");
    }

    // ------------------------------------------------------------ listening

    /** The video menu's «Слушать команды»: starts, or stops when already listening. */
    static void toggle(Activity activity) {
        if (listening) { stop(); Screen.say(Local.of("Голосовые команды выключены")); return; }
        if (!voiceAllowed()) { Screen.say(Local.of("Сначала включите «Голосовые команды» в настройках KitsuneT")); return; }
        start(activity);
    }

    static void start(Activity activity) {
        if (listening) return;
        if (Build.VERSION.SDK_INT < 31) { Screen.say(Local.of("Нужен Android 12 или новее")); return; }
        if (activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 0x4b46);
            Screen.say(Local.of("Разрешите микрофон и нажмите ещё раз"));
            return;
        }
        if (!onDeviceAvailable(activity)) {
            Screen.say(Local.of("На телефоне нет офлайн-распознавания речи. Без него команды не включаются"));
            return;
        }
        try {
            recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(activity.getApplicationContext());
        } catch (Throwable error) {
            Diary.note("voice: " + error.getClass().getSimpleName());
            Screen.say(Local.of("Не получилось включить распознавание"));
            return;
        }
        recognizer.setRecognitionListener(listener);
        listening = true;
        lastHeardAt = SystemClock.elapsedRealtime();
        listen();
        main.post(indicator);
        Screen.say(Local.of("Слушаю: дальше, назад, лайк, сохранить, стоп"));
    }

    static void stop() {
        listening = false;
        main.removeCallbacks(indicator);
        main.removeCallbacks(again);
        if (recognizer != null) {
            try { recognizer.cancel(); recognizer.destroy(); } catch (Throwable ignored) {}
            recognizer = null;
        }
        hidePill();
    }

    private static boolean onDeviceAvailable(Context context) {
        try {
            if (Build.VERSION.SDK_INT >= 33) return SpeechRecognizer.isOnDeviceRecognitionAvailable(context);
            return true; // Android 12: createOnDeviceSpeechRecognizer fails by itself when there is none
        } catch (Throwable error) {
            return false;
        }
    }

    private static void listen() {
        if (!listening || recognizer == null) return;
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                // short silences end an utterance sooner (where the recognizer honours them)
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 400L)
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 300L)
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 200L);
        fired = false;
        try { recognizer.startListening(intent); } catch (Throwable error) { main.postDelayed(again, 1000); }
    }

    private static final Runnable again = HandsFree::listen;

    /** The command already acted on in the utterance being heard: a partial result that has one is not repeated. */
    private static volatile boolean fired;

    private static final RecognitionListener listener = new RecognitionListener() {
        public void onResults(Bundle results) {
            ArrayList<String> guesses = results == null ? null
                    : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (guesses != null && !guesses.isEmpty()) lastHeardAt = SystemClock.elapsedRealtime();
            CommandPlan.Command c = CommandPlan.parseAny(guesses);
            // nothing of what was said is kept: the guesses go out of scope here
            if (c != CommandPlan.Command.NONE && !fired) run(c);
            main.postDelayed(again, 40);
        }

        public void onError(int error) {
            // no speech, timeouts and a busy recognizer are normal while waiting: listen again
            if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                    || error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED
                    || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE) {
                Diary.note("voice stopped, recognizer error " + error);
                main.post(() -> { stop(); Screen.say(Local.of("Офлайн-распознавание русского недоступно")); });
                return;
            }
            main.postDelayed(again, error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ? 500 : 60);
        }

        public void onReadyForSpeech(Bundle params) {}
        public void onBeginningOfSpeech() {}
        public void onRmsChanged(float rmsdB) {}
        public void onBufferReceived(byte[] buffer) {}   // the sound is not kept
        public void onEndOfSpeech() {}
        /**
         * A command word is acted on as soon as it shows up in what is heard so far, not when the
         * speaker has stopped and the recognizer has made up its mind: that wait was most of the delay.
         */
        public void onPartialResults(Bundle partialResults) {
            if (fired || !listening) return;
            ArrayList<String> guesses = partialResults == null ? null
                    : partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            CommandPlan.Command c = CommandPlan.parseAny(guesses);
            if (c == CommandPlan.Command.NONE) return;
            fired = true;
            lastHeardAt = SystemClock.elapsedRealtime();
            run(c);
            // the rest of this utterance is not wanted: listen to the next one at once
            main.removeCallbacks(again);
            try { recognizer.cancel(); } catch (Throwable ignored) {}
            main.postDelayed(again, 60);
        }
        public void onEvent(int eventType, Bundle params) {}
    };

    private static void run(CommandPlan.Command c) {
        switch (c) {
            case NEXT: Radio.next(); break;
            case BACK: Radio.previous(); break;
            case LIKE: like(); break;
            case SAVE: Radio.keepCurrent(); break;
            case STOP: Radio.pausePlayer(); break;
            default: return;
        }
        if (c != CommandPlan.Command.SAVE) Screen.say(Local.of(CommandPlan.said(c)));
    }

    /** A like as TikTok takes one by hand: two taps in the middle of the video. */
    private static void like() {
        Activity a = Screen.now();
        if (a == null) return;
        View root = a.getWindow().getDecorView();
        float x = root.getWidth() / 2f, y = root.getHeight() / 2f;
        long t = SystemClock.uptimeMillis();
        tap(root, t, x, y);
        tap(root, t + 120, x, y);
    }

    private static void tap(View root, long at, float x, float y) {
        MotionEvent down = MotionEvent.obtain(at, at, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(at, at + 40, MotionEvent.ACTION_UP, x, y, 0);
        root.dispatchTouchEvent(down);
        root.dispatchTouchEvent(up);
        down.recycle();
        up.recycle();
    }

    // ------------------------------------------------------------ the microphone, always visible

    private static java.lang.ref.WeakReference<TextView> pill = new java.lang.ref.WeakReference<TextView>(null);

    private static final Runnable indicator = new Runnable() {
        public void run() {
            if (!listening) return;
            long now = SystemClock.elapsedRealtime();
            if (CommandPlan.silentTooLong(lastHeardAt, now)) {
                stop();
                Screen.say(Local.of("5 минут тишины: голосовые команды выключены"));
                return;
            }
            showPill(Local.of("🎤 Слушаю") + " · " + CommandPlan.timeLeft(lastHeardAt, now));
            main.postDelayed(this, 1000);
        }
    };

    private static void showPill(String text) {
        Activity a = Screen.now();
        if (a == null) return;
        ViewGroup root = (ViewGroup) a.getWindow().getDecorView();
        TextView t = pill.get();
        if (t == null || t.getParent() != root) {
            if (t != null && t.getParent() instanceof ViewGroup) ((ViewGroup) t.getParent()).removeView(t);
            t = new TextView(a);
            t.setTextColor(Color.WHITE);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            int pad = (int) (8 * a.getResources().getDisplayMetrics().density);
            t.setPadding(pad * 2, pad, pad * 2, pad);
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(0xCCD32F2F);
            bg.setCornerRadius(pad * 3);
            t.setBackground(bg);
            t.setOnClickListener(v -> { stop(); Screen.say(Local.of("Голосовые команды выключены")); });
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
            lp.topMargin = pad * 6;
            lp.rightMargin = pad * 2;
            root.addView(t, lp);
            pill = new java.lang.ref.WeakReference<TextView>(t);
        }
        t.setText(text);
    }

    private static void hidePill() {
        TextView t = pill.get();
        if (t != null && t.getParent() instanceof ViewGroup) ((ViewGroup) t.getParent()).removeView(t);
        pill = new java.lang.ref.WeakReference<TextView>(null);
    }

    private static SharedPreferences prefs() { return AccountAppearance.prefs(Kitsune.context()); }
}
