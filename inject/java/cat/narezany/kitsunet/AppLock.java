package cat.narezany.kitsunet;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The lock on the whole app and on the messages. A locked screen is covered by an opaque sheet
 * until the phone's own check, or the person's four digits, says otherwise.
 */
public final class AppLock {
    static final String APP = "kt_lock_app";
    static final String CHATS = "kt_lock_chats";
    private static final String METHOD = "kt_lock_method";
    private static final String SALT = "kt_lock_salt";
    private static final String HASH = "kt_lock_hash";

    /** A trip away shorter than this does not lock again: a share sheet, the camera, a glance. */
    private static final long GRACE = 30_000;
    private static final int TRIES = 5;
    private static final long PAUSE = 30_000;

    static final int SYSTEM = 0, CODE = 1;
    static final String[] METHODS = {"Отпечаток или пароль телефона", "Свой код из 4 цифр"};

    private static boolean appOpen;
    private static boolean chatsOpen;
    private static boolean asking;
    private static long leftAt;
    private static int wrong;
    private static long pausedUntil;
    private static WeakReference<Activity> front = new WeakReference<Activity>(null);
    /** Activities under the whole-app sheet, and message screens under their own. */
    private static final Map<Activity, View> sheets = new WeakHashMap<Activity, View>();
    private static final Map<Object, Guard> messages = new WeakHashMap<Object, Guard>();

    private AppLock() {}

    // ------------------------------------------------------------- the settings

    private static SharedPreferences prefs() {
        Context context = Kitsune.context();
        return context == null ? null : context.getSharedPreferences(Kitsune.PREFS, Context.MODE_PRIVATE);
    }

    private static boolean on(String key) {
        SharedPreferences prefs = prefs();
        return prefs != null && prefs.getBoolean(key, false);
    }

    static boolean app() {
        return on(APP);
    }

    static boolean chats() {
        return on(CHATS);
    }

    static int method() {
        SharedPreferences prefs = prefs();
        return prefs == null ? SYSTEM : prefs.getInt(METHOD, SYSTEM);
    }

    private static boolean hasPin() {
        SharedPreferences prefs = prefs();
        return prefs != null && prefs.getString(HASH, "").length() > 0;
    }

    static boolean usesPin() {
        return method() == CODE && hasPin();
    }

    static void setMethod(int method) {
        SharedPreferences prefs = prefs();
        if (prefs != null) prefs.edit().putInt(METHOD, method).apply();
    }

    static void clearPin() {
        SharedPreferences prefs = prefs();
        if (prefs != null) prefs.edit().remove(SALT).remove(HASH).putInt(METHOD, SYSTEM).apply();
    }

    private static void setPin(String pin) {
        SharedPreferences prefs = prefs();
        if (prefs == null) return;
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String written = hex(salt);
        prefs.edit().putString(SALT, written).putString(HASH, hash(written, pin)).putInt(METHOD, CODE).apply();
    }

    private static boolean pinMatches(String pin) {
        SharedPreferences prefs = prefs();
        return prefs != null && hasPin() && hash(prefs.getString(SALT, ""), pin).equals(prefs.getString(HASH, ""));
    }

    private static String hash(String salt, String pin) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] value = (salt + ":" + pin).getBytes("UTF-8");
            for (int i = 0; i < 20_000; i++) value = sha.digest(value);
            return hex(value);
        } catch (Exception impossible) {
            return "";
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        for (byte b : bytes) out.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
        return out.toString();
    }

    /** Whether the phone can do the check the chosen way needs. */
    static boolean possible(Context context) {
        if (Build.VERSION.SDK_INT < 29) return false;
        KeyguardManager keyguard = (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
        return keyguard != null && keyguard.isDeviceSecure();
    }

    /** Turns a lock on or off. False when it cannot be turned on, and the switch should go back. */
    static boolean set(Context context, String key, boolean wanted) {
        SharedPreferences prefs = prefs();
        if (prefs == null) return false;
        if (wanted && !usesPin() && !possible(context)) {
            Screen.say(Local.of("Сначала поставьте на телефоне блокировку экрана или выберите свой код."));
            return false;
        }
        prefs.edit().putBoolean(key, wanted).apply();
        // whoever is turning it on is already inside
        appOpen = true;
        chatsOpen = true;
        return true;
    }

    /** Asks for a new code twice and keeps it when the two agree. */
    static void choosePin(Activity activity, Runnable done) {
        final Skin skin = Skin.remembered(activity);
        final Dialog dialog = new Dialog(activity, android.R.style.Theme_DeviceDefault_NoActionBar);
        final String[] first = {null};
        final PinPad[] pad = new PinPad[1];
        pad[0] = new PinPad(activity, skin, Local.of("Придумайте код"), pin -> {
            if (first[0] == null) {
                first[0] = pin;
                pad[0].heading(Local.of("Повторите код"));
                pad[0].note("");
            } else if (first[0].equals(pin)) {
                setPin(pin);
                appOpen = true;
                chatsOpen = true;
                dialog.dismiss();
                done.run();
            } else {
                first[0] = null;
                pad[0].heading(Local.of("Придумайте код"));
                pad[0].note(Local.of("Коды не совпали, попробуйте ещё раз."));
            }
        });
        pad[0].setBackgroundColor(skin.page);
        dialog.setContentView(pad[0]);
        dialog.show();
    }

    // ------------------------------------------------------------- the life of the app

    static void start(Application application) {
        // Visits, which calls this, also reports every screen: nothing to register here
    }

    static void left() {
        if (!asking) leftAt = SystemClock.elapsedRealtime();
    }

    static void came() {
        if (leftAt != 0 && SystemClock.elapsedRealtime() - leftAt > GRACE) {
            appOpen = false;
            chatsOpen = false;
        }
        leftAt = 0;
    }

    static void resumed(Activity activity) {
        front = new WeakReference<Activity>(activity);
        if (app() && !appOpen) cover(activity);
        else uncover(activity);
        for (Guard guard : messages.values()) guard.update();
    }

    static Activity lastResumed() {
        return front.get();
    }

    static void paused(Activity activity) {
        if (front.get() == activity) front = new WeakReference<Activity>(null);
    }

    static void destroyed(Activity activity) {
        sheets.remove(activity);
    }

    // ------------------------------------------------------------- the message screens (dexpatch.py)

    public static void chat(Object fragment) {
        guard(fragment);
    }

    public static void inbox(Object fragment) {
        guard(fragment);
    }

    public static void inboxHidden(Object fragment, boolean hidden) {
        if (hidden) gone(fragment);
        else guard(fragment);
    }

    public static void gone(Object fragment) {
        Guard guard = messages.remove(fragment);
        if (guard != null) guard.remove();
    }

    private static void guard(Object fragment) {
        if (!chats() || fragment == null) return;
        try {
            View view = (View) fragment.getClass().getMethod("getView").invoke(fragment);
            Activity activity = (Activity) fragment.getClass().getMethod("getActivity").invoke(fragment);
            if (view == null || activity == null) return;
            Guard old = messages.get(fragment);
            if (old != null && old.under.get() == view) {
                old.update();
                return;
            }
            if (old != null) old.remove();
            Guard next = new Guard(activity, view);
            messages.put(fragment, next);
            next.watch();
        } catch (Throwable error) {
            Diary.note("lock: " + error);
        }
    }

    /** A sheet laid exactly over one message screen, so the tabs around it stay usable. */
    private static final class Guard implements ViewTreeObserver.OnPreDrawListener {
        final WeakReference<View> under;
        private final WeakReference<Activity> activity;
        private View sheet;

        Guard(Activity activity, View under) {
            this.activity = new WeakReference<Activity>(activity);
            this.under = new WeakReference<View>(under);
        }

        void watch() {
            View view = under.get();
            if (view != null) view.getViewTreeObserver().addOnPreDrawListener(this);
            update();
        }

        @Override
        public boolean onPreDraw() {
            update();
            return true;
        }

        void update() {
            View view = under.get();
            Activity owner = activity.get();
            if (view == null || owner == null) return;
            boolean needed = chats() && !chatsOpen && view.isShown() && view.getWidth() > 0;
            if (!needed) {
                if (sheet != null) sheet.setVisibility(View.GONE);
                return;
            }
            ViewGroup window = (ViewGroup) owner.getWindow().getDecorView();
            if (sheet == null) {
                sheet = sheet(owner);
                window.addView(sheet, new FrameLayout.LayoutParams(view.getWidth(), view.getHeight()));
                ask(owner);
            }
            int[] at = new int[2];
            view.getLocationInWindow(at);
            FrameLayout.LayoutParams place = (FrameLayout.LayoutParams) sheet.getLayoutParams();
            if (place.leftMargin != at[0] || place.topMargin != at[1] || place.width != view.getWidth() || place.height != view.getHeight()) {
                place.leftMargin = at[0];
                place.topMargin = at[1];
                place.width = view.getWidth();
                place.height = view.getHeight();
                sheet.setLayoutParams(place);
            }
            sheet.setVisibility(View.VISIBLE);
        }

        void remove() {
            View view = under.get();
            if (view != null) view.getViewTreeObserver().removeOnPreDrawListener(this);
            if (sheet != null && sheet.getParent() != null) ((ViewGroup) sheet.getParent()).removeView(sheet);
            sheet = null;
        }
    }

    // ------------------------------------------------------------- the sheet and the question

    private static void cover(Activity activity) {
        View have = sheets.get(activity);
        if (have == null) {
            have = sheet(activity);
            sheets.put(activity, have);
            ((ViewGroup) activity.getWindow().getDecorView()).addView(have, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        have.bringToFront();
        ask(activity);
    }

    private static void uncover(Activity activity) {
        View have = sheets.remove(activity);
        if (have != null && have.getParent() != null) ((ViewGroup) have.getParent()).removeView(have);
    }

    private static View sheet(final Activity activity) {
        Skin skin = Skin.remembered(activity);
        LinearLayout sheet = new LinearLayout(activity);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setGravity(Gravity.CENTER);
        sheet.setBackgroundColor(skin.page | 0xFF000000);
        sheet.setClickable(true);
        sheet.setElevation(1000);
        if (usesPin()) {
            final PinPad[] pad = new PinPad[1];
            pad[0] = new PinPad(activity, skin, Local.of("Введите код"), pin -> answered(activity, pad[0], pin));
            sheet.addView(pad[0]);
        } else {
            TextView words = new TextView(activity);
            words.setText(Local.of("Заблокировано"));
            words.setTextColor(skin.text);
            words.setTextSize(20);
            words.setGravity(Gravity.CENTER);
            sheet.addView(words);
            Button open = new Button(activity);
            open.setText(Local.of("Разблокировать"));
            open.setOnClickListener(v -> ask(activity));
            sheet.addView(open, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return sheet;
    }

    private static void answered(Activity activity, final PinPad pad, String pin) {
        long now = SystemClock.elapsedRealtime();
        if (now < pausedUntil) {
            pad.note(Local.of("Подождите немного и попробуйте снова."));
            return;
        }
        if (pinMatches(pin)) {
            wrong = 0;
            unlocked(activity);
            return;
        }
        if (++wrong >= TRIES) {
            wrong = 0;
            pausedUntil = now + PAUSE;
            pad.note(Local.of("Слишком много попыток. Подождите 30 секунд."));
            pad.close(true);
            pad.postDelayed(() -> {
                pad.close(false);
                pad.note("");
            }, PAUSE);
        } else pad.note(Local.of("Неверный код"));
    }

    /** The phone's own check. With the person's code there is nothing to start: the pad is there. */
    private static void ask(final Activity activity) {
        if (asking || usesPin() || Build.VERSION.SDK_INT < 29) return;
        // a phone whose own lock was removed since has nothing to ask with: do not shut the person out
        if (!possible(activity)) {
            unlocked(activity);
            return;
        }
        asking = true;
        try {
            BiometricPrompt.Builder prompt = new BiometricPrompt.Builder(activity).setTitle("KitsuneT");
            if (Build.VERSION.SDK_INT >= 30) prompt.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
            else prompt.setDeviceCredentialAllowed(true);
            prompt.build().authenticate(new CancellationSignal(), activity.getMainExecutor(),
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                            asking = false;
                            unlocked(activity);
                        }

                        @Override
                        public void onAuthenticationError(int code, CharSequence said) {
                            asking = false;
                        }
                    });
        } catch (Throwable error) {
            asking = false;
            Diary.note("lock: " + error);
        }
    }

    private static void unlocked(Activity activity) {
        appOpen = true;
        chatsOpen = true;
        uncover(activity);
        for (Guard guard : messages.values()) guard.update();
    }
}
