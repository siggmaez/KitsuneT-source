package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The Fox windows: badges, the reach radar, clearing the data. Each is a
 * {@link Panel}, the mod's own sheet, so it is drawn in whichever style the
 * mod wears -- Material 3, Liquid Glass or Fluent -- like every other window.
 * Their rows in the settings are in SettingsActivity, each in its own section.
 */
final class FoxScreen {

    private FoxScreen() {}

    /** The settings page itself: every Fox section is there now. */
    static void open(final Activity activity) {
        Panel panel = Panel.with(activity, Skin.remembered(activity), "Kitsunet");
        panel.item("verified", "Значки Лиса", null, () -> badges(activity));
        panel.item("flare", "Итоги недели", null, () -> FoxWrapped.show(activity));
        panel.item("timeline", "Радар охватов", null, () -> radar(activity));
        panel.item("swap_vert", "Анти-алгоритм", AntiAlgo.active() ? "Включён · " + AntiAlgo.remaining() : null,
                () -> AntiAlgo.choose(activity));
        if (FoxAdmin.allowed()) panel.item("verified_user", "Админка KitsuneT", null, () -> FoxAdmin.open(activity));
        panel.quiet(Text.CLOSE, null).show();
    }

    // ------------------------------------------------------------ helpers

    static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context context, CharSequence value, float sp, int colour) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(colour != 0 ? colour : Skin.remembered(context).text);
        return view;
    }

    static LinearLayout column(Context context) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(context, 16);
        column.setPadding(pad, dp(context, 4), pad, dp(context, 4));
        return column;
    }

    static ScrollView scroll(LinearLayout column) {
        ScrollView scroll = new ScrollView(column.getContext());
        scroll.addView(column);
        return scroll;
    }

    private static int muted(Context context) {
        return Skin.remembered(context).muted();
    }

    // ------------------------------------------------------------ badges

    static void badges(final Activity activity) {
        final Panel panel = Panel.with(activity, Skin.remembered(activity), "Значки Лиса");
        Map<String, FoxRules.Owned> owned = FoxBadges.all(activity);
        String shown = FoxBadges.shownId(activity);
        int[] progress = FoxRules.nineProgress(FoxStore.owned(activity), FoxBadge.CATALOG);
        panel.subtitle(String.format(Locale.ROOT, "Девятихвостый: собрано %d из %d", progress[0], progress[1])
                + (FoxStore.hidden(activity) ? " · значки скрыты"
                : shown == null ? "" : " · у ника «" + FoxBadge.byId(shown).title + "»"));

        LinearLayout column = column(activity);
        for (final FoxBadge badge : FoxBadge.CATALOG) {
            final FoxRules.Owned have = owned.get(badge.id);
            // an admin badge is listed only to those it was given to
            if (badge.admin && have == null) continue;
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(activity, 8), 0, dp(activity, 8));

            ImageView icon = new ImageView(activity);
            Bitmap picture = FoxBadges.picture(activity, badge);
            if (picture != null) icon.setImageBitmap(picture);
            if (badge.admin) icon.setColorFilter(badge.rarity.colour, PorterDuff.Mode.SRC_IN);
            if (have == null) icon.setAlpha(0.35f);
            int size = dp(activity, 40);
            row.addView(icon, new LinearLayout.LayoutParams(size, size));

            LinearLayout words = new LinearLayout(activity);
            words.setOrientation(LinearLayout.VERTICAL);
            words.setPadding(dp(activity, 12), 0, 0, 0);
            words.addView(text(activity, badge.title, 16, 0));
            words.addView(text(activity, badge.rarity.label, 12, badge.rarity.colour));
            words.addView(text(activity, badge.description, 13, muted(activity)));
            String state = have == null ? "Не получен"
                    : have.source.mark.length() > 0 ? "Получен · " + have.source.mark : "Получен";
            if (badge.id.equals(shown) && !FoxStore.hidden(activity)) state += " · у ника";
            words.addView(text(activity, state, 12, have == null ? muted(activity) : Accent.colour()));
            row.addView(words, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            if (have != null) {
                row.setOnClickListener(v -> {
                    FoxStore.setShown(activity, badge.id);
                    FoxBadges.republish(activity);
                    Screen.say("У ника теперь «" + badge.title + "»");
                    badges(activity);
                });
            }
            column.addView(row);
        }
        panel.view(column);
        panel.primary(FoxStore.hidden(activity) ? "Показывать значок" : "Скрыть все значки", () -> {
            FoxStore.setHidden(activity, !FoxStore.hidden(activity));
            FoxBadges.republish(activity);
        });
        panel.quiet("Показывать самый редкий", () -> {
            FoxStore.setShown(activity, "");
            FoxBadges.republish(activity);
        });
        panel.quiet(Text.CLOSE, null).show();
    }

    // ------------------------------------------------------------ radar

    static final String RADAR_NOTE = "Это оценка по вашим просмотрам, а не официальный статус. "
            + "Причиной может быть и обычное падение интереса к теме.";

    static void radar(Activity activity) {
        Panel panel = Panel.with(activity, Skin.remembered(activity), "Радар охватов");
        panel.subtitle(RADAR_NOTE);
        LinearLayout column = column(activity);
        List<ReachRadar.Video> all = ReachRadar.videos(activity);
        List<ReachRadar.Video> newest = new ArrayList<>(all);
        Collections.reverse(newest);
        int withDay = 0;
        for (ReachRadar.Video video : all) if (video.firstDay() != null) withDay++;
        if (withDay < FoxConfig.RADAR_MIN_VIDEOS) {
            column.addView(text(activity, "Недостаточно данных", 16, 0));
            column.addView(text(activity, "Нужно хотя бы " + RuPlural.of(FoxConfig.RADAR_MIN_VIDEOS, RuPlural.VIDEOS)
                    + " с просмотрами за первые сутки, сейчас " + RuPlural.of(withDay, RuPlural.VIDEOS)
                    + ". Данные копятся, когда вы открываете свои видео в первые 48 часов.", 13, muted(activity)));
        }
        for (ReachRadar.Video video : newest) column.addView(card(activity, all, video));
        panel.view(column);
        panel.quiet(Text.CLOSE, null).show();
    }

    /** One video's card: its status, its first-day views against the baseline, and its growth. */
    static View card(Context context, List<ReachRadar.Video> all, ReachRadar.Video video) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(context, 12), 0, dp(context, 6));
        ReachMath.Status status = ReachRadar.status(all, video);
        int colour = status == ReachMath.Status.OK ? 0xFF43A047
                : status == ReachMath.Status.DOWN ? 0xFFFB8C00
                : status == ReachMath.Status.LIMITED ? 0xFFE53935 : muted(context);
        String when = android.text.format.DateFormat.format("d MMM, HH:mm", video.created).toString();
        box.addView(text(context, "Видео от " + when, 14, 0));
        box.addView(text(context, status.label, 16, colour));
        double base = ReachMath.baseline(ReachRadar.earlier(all, video));
        Long day = video.firstDay();
        String numbers = (day != null ? RuPlural.of(day, RuPlural.VIEWS) + " за первые сутки"
                : RuPlural.of(video.latest(), RuPlural.VIEWS) + " пока")
                + (base > 0 ? ", обычно " + RuPlural.of(Math.round(base), RuPlural.VIEWS) : "");
        box.addView(text(context, numbers, 13, muted(context)));
        box.addView(new Graph(context, video, base), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 90)));
        return box;
    }

    /** Views over time, with the baseline as a dashed level. */
    static final class Graph extends View {
        private final ReachRadar.Video video;
        private final double base;
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint level = new Paint(Paint.ANTI_ALIAS_FLAG);

        Graph(Context context, ReachRadar.Video video, double base) {
            super(context);
            this.video = video;
            this.base = base;
            line.setColor(Accent.colour());
            line.setStrokeWidth(dp(context, 2));
            level.setColor(Skin.remembered(context).muted());
            level.setStrokeWidth(dp(context, 1));
            level.setPathEffect(new android.graphics.DashPathEffect(new float[]{12, 8}, 0));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (video.samples.isEmpty() || w == 0) return;
            double top = Math.max(base, 1);
            for (long[] s : video.samples) top = Math.max(top, s[1]);
            float span = FoxConfig.RADAR_WATCH_MS;
            float px = 0, py = 0;
            boolean first = true;
            for (long[] s : video.samples) {
                float x = Math.min(1f, (s[0] - video.created) / span) * w;
                float y = (float) (h - s[1] / top * h);
                if (!first) canvas.drawLine(px, py, x, y, line);
                px = x;
                py = y;
                first = false;
            }
            if (base > 0) {
                float y = (float) (h - base / top * h);
                canvas.drawLine(0, y, w, y, level);
            }
        }
    }

    // ------------------------------------------------------------ data

    /** "Очистить всё", asked once more before anything is wiped. */
    static void clear(final Activity activity) {
        Panel.with(activity, Skin.remembered(activity), "Очистить всё?")
                .subtitle("Статистика, данные радара и итоги недели будут удалены. Полученные значки останутся.")
                .danger("block", "Очистить", null, () -> {
                    FoxStore.clearAll(activity);
                    Screen.say("Данные Kitsunet очищены");
                })
                .quiet(Text.CANCEL, null)
                .show();
    }
}
