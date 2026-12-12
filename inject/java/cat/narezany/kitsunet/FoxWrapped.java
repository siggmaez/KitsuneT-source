package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * The weekly Wrapped: on Sunday, a card with the week's time in the app, the
 * hour it was busiest and the badges earned, and a button to share it. Made
 * on the device from the local statistics only.
 */
final class FoxWrapped {

    private FoxWrapped() {}

    private static final int W = 1080, H = 1350;

    /** On the main screen, once each Sunday. */
    static void maybeShow(final Activity activity) {
        try {
            if (activity == null || !activity.getClass().getName().equals("com.ss.android.ugc.aweme.main.MainActivity")) return;
            if (!FoxStore.collecting()) return;
            if (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) != FoxConfig.WRAPPED_DAY) return;
            String week = FoxStore.weekKey(System.currentTimeMillis());
            android.content.SharedPreferences p = FoxStore.prefs(activity);
            if (week.equals(p.getString(FoxStore.KEY_WRAPPED_SEEN, ""))) return;
            if (FoxStore.week(activity).views == 0) return;
            p.edit().putString(FoxStore.KEY_WRAPPED_SEEN, week).apply();
            activity.getWindow().getDecorView().postDelayed(() -> show(activity), 1500);
        } catch (Throwable error) {
            Diary.note("wrapped: " + error);
        }
    }

    /** The badges earned since this week's Monday. */
    static List<FoxBadge> newThisWeek(Context context) {
        Calendar monday = Calendar.getInstance();
        int back = (monday.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        monday.add(Calendar.DAY_OF_MONTH, -back);
        monday.set(Calendar.HOUR_OF_DAY, 0);
        monday.set(Calendar.MINUTE, 0);
        monday.set(Calendar.SECOND, 0);
        monday.set(Calendar.MILLISECOND, 0);
        List<FoxBadge> out = new ArrayList<>();
        for (FoxRules.Owned one : FoxBadges.all(context).values()) {
            FoxBadge badge = FoxBadge.byId(one.id);
            if (badge != null && one.at >= monday.getTimeInMillis()) out.add(badge);
        }
        return out;
    }

    /** "2 часа 15 минут" or "40 минут". */
    static String duration(long ms) {
        long minutes = ms / 60000;
        long hours = minutes / 60;
        minutes %= 60;
        if (hours == 0) return RuPlural.of(minutes, RuPlural.MINUTES);
        if (minutes == 0) return RuPlural.of(hours, RuPlural.HOURS);
        return RuPlural.of(hours, RuPlural.HOURS) + " " + RuPlural.of(minutes, RuPlural.MINUTES);
    }

    /** "21:00–22:00", the hour most sessions began in; "—" without any. */
    static String peak(int[] hours) {
        int best = -1;
        for (int h = 0; h < 24; h++) if (hours[h] > 0 && (best < 0 || hours[h] > hours[best])) best = h;
        if (best < 0) return "—";
        return String.format(Locale.ROOT, "%02d:00–%02d:00", best, (best + 1) % 24);
    }

    static Bitmap card(Context context) {
        FoxRules.Week week = FoxStore.week(context);
        List<FoxBadge> fresh = newThisWeek(context);
        float dp = context.getResources().getDisplayMetrics().density;

        Bitmap out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint back = new Paint();
        back.setShader(new LinearGradient(0, 0, W, H, 0xFF1B1F2A, 0xFF5A2A12, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, W, H, back);

        Paint title = text(72, 0xFFFFFFFF, true);
        Paint label = text(40, 0xFFFFB27A, false);
        Paint value = text(64, 0xFFFFFFFF, true);
        Paint small = text(34, 0xCCFFFFFF, false);

        float y = 150;
        canvas.drawText("Неделя в Kitsunet", 80, y, title);
        y += 70;
        canvas.drawText(RuPlural.of(week.views, RuPlural.VIEWS) + " · " + RuPlural.of(week.sessions, RuPlural.SESSIONS), 80, y, small);

        y += 150;
        canvas.drawText("Время в приложении", 80, y, label);
        y += 85;
        canvas.drawText(duration(week.watchMs), 80, y, value);

        y += 150;
        canvas.drawText("Пик активности", 80, y, label);
        y += 85;
        canvas.drawText(peak(week.hours), 80, y, value);

        y += 150;
        canvas.drawText("Новые значки", 80, y, label);
        y += 40;
        if (fresh.isEmpty()) {
            canvas.drawText("На этой неделе без новых значков", 80, y + 60, small);
        } else {
            int size = Math.round(96 * dp);
            float x = 80;
            for (FoxBadge badge : fresh) {
                if (x + size > W - 80) break;
                Bitmap icon = FoxBadges.picture(context, badge);
                if (icon != null) canvas.drawBitmap(icon, null, new RectF(x, y, x + size, y + size), null);
                Paint name = text(28, 0xFFFFFFFF, false);
                canvas.drawText(badge.title, x, y + size + 40, name);
                x += size + 60;
            }
        }

        Paint footer = text(30, 0x99FFFFFF, false);
        canvas.drawText("Kitsunet", 80, H - 70, footer);
        return out;
    }

    private static Paint text(float size, int colour, boolean bold) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(size);
        paint.setColor(colour);
        if (bold) paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        return paint;
    }

    /** The card in a window, with "Поделиться". */
    static void show(final Activity activity) {
        try {
            final Bitmap card = card(activity);
            ImageView image = new ImageView(activity);
            image.setImageBitmap(card);
            image.setAdjustViewBounds(true);
            // the mod's own sheet, in whichever style the mod wears
            Panel.with(activity, Skin.remembered(activity), "Итоги недели")
                    .view(image)
                    .primary("Поделиться", () -> share(activity, card))
                    .quiet(Text.CLOSE, null)
                    .show();
        } catch (Throwable error) {
            Diary.note("wrapped show: " + error);
        }
    }

    static void share(Activity activity, Bitmap card) {
        try {
            File folder = new File(activity.getFilesDir(), "kitsunet");
            if (!folder.isDirectory() && !folder.mkdirs()) return;
            File file = new File(folder, "wrapped.png");
            try (FileOutputStream out = new FileOutputStream(file)) {
                card.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
            Uri uri = KitsuneProvider.share(activity, file);
            if (uri == null) return;
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("image/png");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(Intent.createChooser(send, "Поделиться"));
        } catch (Throwable error) {
            Diary.note("wrapped share: " + error);
        }
    }
}
