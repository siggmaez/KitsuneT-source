package cat.narezany.mybadge;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import cat.narezany.kitsunet.Account;
import cat.narezany.kitsunet.Badges;
import cat.narezany.kitsunet.plugin.KitsunePlugin;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A photo of one's own as a badge, on one's own phone only.
 *
 * The badge is added to the mod's list in memory, next to the ones it ships
 * with, so it is drawn wherever those are. Nothing is uploaded and no server
 * list is touched. The mod reloads its list every couple of minutes, which is
 * why the badge is put back on a timer.
 */
public final class MyBadge extends KitsunePlugin {
    private static final String ID = "local_mybadge";
    private static final int SIDE = 128;
    /** The mod numbers its own badges in a space of sixteen. */
    private static final int ROOM = 16;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Object badge;
    private String key;
    private boolean stopped, told;

    private final Runnable keep = new Runnable() {
        @Override
        public void run() {
            if (stopped) return;
            put();
            handler.postDelayed(this, 1500);
        }
    };

    @Override
    public void onStart(Context context) {
        stopped = false;
        kitsunet().addSettingsRow("Выбрать фото для значка", "Значок видишь только ты", this::pick);
        kitsunet().addSettingsRow("Круглый / квадратный", "Переключить форму значка", () -> {
            kitsunet().prefs().edit().putBoolean("square", !kitsunet().getBoolean("square", false)).apply();
            load();
        });
        kitsunet().addSettingsRow("Убрать значок", "Удалить выбранное фото", () -> {
            file().delete();
            take();
            badge = null;
            say("Значок убран. Открой экран заново.");
        });
        load();
        handler.post(keep);
    }

    @Override
    public void onStop() {
        stopped = true;
        handler.removeCallbacks(keep);
        take();
    }

    @Override
    public void onAccountChanged(String uid) {
        take();
        put();
    }

    private File file() {
        return new File(kitsunet().context().getFilesDir(), "kitsunet/mybadge.png");
    }

    private void pick() {
        Activity activity = kitsunet().screen();
        if (activity == null) return;
        Picker.open(activity, this);
    }

    void failed(Throwable error) {
        kitsunet().log("picker: " + error);
        say("Не получилось открыть фото.");
    }

    private void say(String what) {
        kitsunet().showWindow("Свой значок", what);
    }

    /** The middle square of the photo, small, kept as a file of the mod's own. */
    void take(final Uri source) {
        final Context context = kitsunet().context();
        kitsunet().away("photo", () -> {
            try {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                try (InputStream in = context.getContentResolver().openInputStream(source)) {
                    BitmapFactory.decodeStream(in, null, bounds);
                }
                BitmapFactory.Options decode = new BitmapFactory.Options();
                decode.inSampleSize = 1;
                while (Math.min(bounds.outWidth, bounds.outHeight) / (decode.inSampleSize * 2) >= SIDE) {
                    decode.inSampleSize *= 2;
                }
                Bitmap whole;
                try (InputStream in = context.getContentResolver().openInputStream(source)) {
                    whole = BitmapFactory.decodeStream(in, null, decode);
                }
                int side = Math.min(whole.getWidth(), whole.getHeight());
                Bitmap square = Bitmap.createBitmap(whole, (whole.getWidth() - side) / 2,
                        (whole.getHeight() - side) / 2, side, side);
                Bitmap small = Bitmap.createScaledBitmap(square, SIDE, SIDE, true);
                file().getParentFile().mkdirs();
                try (FileOutputStream out = new FileOutputStream(file())) {
                    small.compress(Bitmap.CompressFormat.PNG, 100, out);
                }
                kitsunet().onUiThread(() -> {
                    load();
                    say(Badges.isEnabled() ? "Готово. Открой свой профиль заново."
                            : "Фото сохранено. Включи значки в настройках KitsuneT.");
                });
            } catch (Throwable error) {
                failed(error);
            }
        });
    }

    private static Field field(String name) throws Exception {
        Field field = Badges.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    /** Make the badge out of the saved photo and show it to the mod. */
    @SuppressWarnings("unchecked")
    private void load() {
        take();
        badge = null;
        if (!file().isFile()) return;
        try {
            Bitmap photo = BitmapFactory.decodeFile(file().getPath());
            if (photo == null) return;
            if (!kitsunet().getBoolean("square", false)) photo = round(photo);
            key = "mybadge:" + System.nanoTime();
            Map<String, Bitmap> pictures = (Map<String, Bitmap>) field("pictures").get(null);
            synchronized (pictures) {
                pictures.put(key, photo);
            }
            Constructor<Badges.Badge> make = Badges.Badge.class.getDeclaredConstructor(String.class,
                    String.class, int.class, String.class, String.class, String.class);
            make.setAccessible(true);
            badge = make.newInstance(ID, key, 0, "Свой значок", "Этот значок видишь только ты.", "Закрыть");
            put();
        } catch (Throwable error) {
            kitsunet().log("badge: " + error);
        }
    }

    private static Bitmap round(Bitmap photo) {
        Bitmap out = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        BitmapShader shader = new BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix fit = new Matrix();
        fit.setScale((float) SIDE / photo.getWidth(), (float) SIDE / photo.getHeight());
        shader.setLocalMatrix(fit);
        paint.setShader(shader);
        new Canvas(out).drawOval(new RectF(0, 0, SIDE, SIDE), paint);
        return out;
    }

    private String me() {
        String uid = kitsunet().accountId();
        return uid != null ? uid : Account.id();
    }

    /** Add the badge to this account, if the mod's list does not hold it now. */
    @SuppressWarnings("unchecked")
    private void put() {
        String uid = me();
        if (badge == null || uid == null) return;
        try {
            Object[] numbered = (Object[]) field("localNumbered").get(null);
            Map<String, Object> known = (Map<String, Object>) field("localKnown").get(null);
            Object held = known.get(uid);
            List<Object> mine = new ArrayList<>();
            if (held != null) mine.addAll(Arrays.asList((Object[]) held));
            boolean listed = Arrays.asList(numbered).contains(badge);
            if (listed && mine.contains(badge)) return;

            if (!listed) {
                if (numbered.length >= ROOM) {
                    if (!told) kitsunet().log("no room for another badge");
                    told = true;
                    return;
                }
                Object[] more = Arrays.copyOf(numbered, numbered.length + 1);
                more[numbered.length] = badge;
                field("localNumbered").set(null, more);
            }
            if (!mine.contains(badge)) mine.add(badge);
            Map<String, Object> copy = new HashMap<>(known);
            copy.put(uid, mine.toArray((Object[]) Array.newInstance(Badges.Badge.class, 0)));
            field("localKnown").set(null, copy);
        } catch (Throwable error) {
            if (!told) kitsunet().log("badge: " + error);
            told = true;
        }
    }

    /** Take every badge of this plugin's back out of the mod's list. */
    @SuppressWarnings("unchecked")
    private void take() {
        try {
            Object[] numbered = (Object[]) field("localNumbered").get(null);
            List<Object> rest = new ArrayList<>();
            for (Object one : numbered) if (!ID.equals(((Badges.Badge) one).id)) rest.add(one);
            field("localNumbered").set(null, rest.toArray((Object[]) Array.newInstance(Badges.Badge.class, 0)));
            Map<String, Object> known = (Map<String, Object>) field("localKnown").get(null);
            Map<String, Object> copy = new HashMap<>();
            for (Map.Entry<String, Object> entry : known.entrySet()) {
                List<Object> list = new ArrayList<>();
                for (Object one : (Object[]) entry.getValue()) {
                    if (!ID.equals(((Badges.Badge) one).id)) list.add(one);
                }
                if (!list.isEmpty()) {
                    copy.put(entry.getKey(), list.toArray((Object[]) Array.newInstance(Badges.Badge.class, 0)));
                }
            }
            field("localKnown").set(null, copy);
        } catch (Throwable error) {
            kitsunet().log("badge: " + error);
        }
    }
}
