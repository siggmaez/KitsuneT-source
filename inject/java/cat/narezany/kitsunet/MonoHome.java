package cat.narezany.kitsunet;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The home page of the settings in black and white: translucent cards with a thin outline and one
 * blob inside each. Nothing here is blurred and nothing animates, so it costs as little to draw as
 * a list. This class only draws; what a press does is handed in by the settings screen.
 */
final class MonoHome {

    static final int PAGE = 0xFF0A0A0B;
    private static final int CARD = 0xFF1A1A1D;
    private static final int EDGE = 0x1FFFFFFF;
    private static final int BLOB = 0x12FFFFFF;
    private static final int INK = 0xFFF2F2F4;
    /** 8:1 on a card. */
    private static final int SOFT = 0xFFB9B9C0;
    private static final int RIPPLE = 0x33FFFFFF;

    private final Context context;
    final LinearLayout root;
    private LinearLayout pair;

    MonoHome(Context context) {
        this.context = context;
        root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(8), dp(16), dp(8));
    }

    private int dp(float value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + .5f);
    }

    /** With a large system font two tiles no longer fit side by side. */
    private boolean narrow() {
        android.content.res.Configuration now = context.getResources().getConfiguration();
        return now.fontScale > 1.15f || now.screenWidthDp < 340;
    }

    // ------------------------------------------------------------- the header

    void header(Runnable back, Runnable search) {
        LinearLayout bar = new LinearLayout(context);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(round("back", Local.of("Назад"), back), new LinearLayout.LayoutParams(dp(48), dp(48)));
        bar.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1f));
        bar.addView(round("search", Text.SEARCH, search), new LinearLayout.LayoutParams(dp(48), dp(48)));
        root.addView(bar, wide(0));

        LinearLayout hero = new LinearLayout(context);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout words = new LinearLayout(context);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView name = text("KitsuneT", 34, INK, true);
        name.setMaxLines(1);
        if (Build.VERSION.SDK_INT >= 26) name.setAutoSizeTextTypeUniformWithConfiguration(20, 36, 1, TypedValue.COMPLEX_UNIT_SP);
        words.addView(name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        words.addView(text(Local.of("Твоя кастомизация TikTok") + " ✦", 14, SOFT, false), wide(0));
        hero.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        View fox = new View(context);
        fox.setBackground(new Fox());
        fox.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        hero.addView(fox, new LinearLayout.LayoutParams(dp(132), dp(108)));
        root.addView(hero, wide(8));
    }

    private View round(String mark, String said, final Runnable run) {
        View button = new View(context);
        Drawable disc = plate(CARD, 24, EDGE);
        button.setBackground(new android.graphics.drawable.LayerDrawable(new Drawable[] {disc, new Sign(mark)}));
        button.setContentDescription(said);
        button.setOnClickListener(v -> run.run());
        return button;
    }

    // ------------------------------------------------------------- the pieces

    void version(String number, boolean newer, Runnable check) {
        LinearLayout card = new LinearLayout(context);
        final boolean stacked = narrow() || context.getResources().getConfiguration().screenWidthDp < 380;
        card.setOrientation(stacked ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(18), dp(14), dp(14), dp(14));
        card.setBackground(plate(CARD, 26, EDGE));

        LinearLayout words = new LinearLayout(context);
        words.setGravity(Gravity.CENTER_VERTICAL);
        words.addView(glyph("info"), new LinearLayout.LayoutParams(dp(26), dp(26)));
        LinearLayout lines = new LinearLayout(context);
        lines.setOrientation(LinearLayout.VERTICAL);
        lines.setPadding(dp(12), 0, dp(6), 0);
        lines.addView(text(Local.of("Версия мода"), 15, INK, true));
        lines.addView(text("v" + number, 13, SOFT, false));
        words.addView(lines, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (stacked) card.addView(words, wide(0));
        else card.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // a newer version is told by the fill and the words, not by a colour
        TextView chip = text((newer ? "↑ " : "✓ ") + Local.of(newer ? "Есть обновление" : "Актуальная версия"), 12, newer ? PAGE : INK, true);
        chip.setGravity(Gravity.CENTER);
        chip.setMinHeight(dp(40));
        chip.setPadding(dp(11), dp(6), dp(11), dp(6));
        chip.setBackground(plate(newer ? INK : 0xFF2A2A2E, 20, newer ? 0 : EDGE));
        card.addView(chip, stacked ? wide(10) : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.setOnClickListener(v -> check.run());
        root.addView(card, wide(12));
    }

    void section(String mark, String title) {
        LinearLayout chip = new LinearLayout(context);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setPadding(dp(16), dp(8), dp(18), dp(8));
        chip.setBackground(plate(CARD, 22, 0));
        chip.addView(glyph(mark), new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView name = text(title, 15, INK, true);
        name.setPadding(dp(10), 0, 0, 0);
        chip.addView(name);
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        at.topMargin = dp(18);
        root.addView(chip, at);
        pair = null;
    }

    /** One tile of the grid; two make a row, or one does when the font is large. */
    void tile(String mark, String title, String note, final Runnable run) {
        LinearLayout tile = new LinearLayout(context);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(18), dp(16), dp(12), dp(14));
        tile.setMinimumHeight(dp(124));
        tile.setBackground(ripple(new Blobbed(26), 26));
        tile.addView(glyph(mark), new LinearLayout.LayoutParams(dp(30), dp(30)));
        tile.addView(new View(context), new LinearLayout.LayoutParams(1, 0, 1f));
        TextView name = text(title, 15.5f, INK, true);
        // one long word must shrink rather than be cut or broken in the middle
        name.setMaxLines(1);
        name.setGravity(Gravity.CENTER_VERTICAL);
        if (Build.VERSION.SDK_INT >= 26) name.setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, TypedValue.COMPLEX_UNIT_SP);
        int high = dp(24 * Math.max(1f, context.getResources().getConfiguration().fontScale));
        LinearLayout.LayoutParams nameAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, high);
        nameAt.topMargin = dp(12);
        tile.addView(name, nameAt);
        LinearLayout foot = new LinearLayout(context);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        foot.addView(text(note, 12.5f, SOFT, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        foot.addView(text("›", 24, INK, false));
        tile.addView(foot, wide(0));
        tile.setContentDescription(title + ". " + note);
        tile.setOnClickListener(v -> run.run());

        if (narrow()) { root.addView(tile, wide(10)); return; }
        if (pair == null || pair.getChildCount() == 2) {
            pair = new LinearLayout(context);
            pair.setBaselineAligned(false);
            root.addView(pair, wide(10));
        }
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        if (pair.getChildCount() == 1) at.leftMargin = dp(10);
        pair.addView(tile, at);
    }

    void row(String mark, String title, String note, final Runnable run) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(12), dp(16), dp(12));
        row.setMinimumHeight(dp(66));
        row.setBackground(ripple(plate(CARD, 28, EDGE), 28));
        row.addView(glyph(mark), new LinearLayout.LayoutParams(dp(26), dp(26)));
        LinearLayout lines = new LinearLayout(context);
        lines.setOrientation(LinearLayout.VERTICAL);
        lines.setPadding(dp(18), 0, dp(10), 0);
        lines.addView(text(title, 15.5f, INK, true));
        if (note != null) lines.addView(text(note, 12.5f, SOFT, false));
        row.addView(lines, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(text("›", 24, INK, false));
        row.setContentDescription(note == null ? title : title + ". " + note);
        row.setOnClickListener(v -> run.run());
        root.addView(row, wide(8));
        pair = null;
    }

    void outline(String title, final Runnable run) {
        LinearLayout button = new LinearLayout(context);
        button.setGravity(Gravity.CENTER);
        button.setMinimumHeight(dp(56));
        button.setPadding(dp(16), dp(10), dp(16), dp(10));
        button.setBackground(ripple(plate(Color.TRANSPARENT, 28, 0x80FFFFFF), 28));
        button.addView(glyph("restore"), new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView name = text(title, 15, INK, true);
        name.setPadding(dp(10), 0, 0, 0);
        button.addView(name);
        button.setContentDescription(title);
        button.setOnClickListener(v -> run.run());
        root.addView(button, wide(14));
    }

    // ------------------------------------------------------------- the sheets

    /** «Сбросить настройки?» as a sheet over a darkened screen, clear of the navigation bar. */
    void askReset(final Runnable yes) {
        final Dialog dialog = new Dialog(context);
        LinearLayout sheet = sheet();
        LinearLayout head = new LinearLayout(context);
        head.addView(glyph("warning"), new LinearLayout.LayoutParams(dp(30), dp(30)));
        LinearLayout lines = new LinearLayout(context);
        lines.setOrientation(LinearLayout.VERTICAL);
        lines.setPadding(dp(16), 0, 0, 0);
        lines.addView(text(Local.of("Сбросить настройки?"), 18, INK, true));
        lines.addView(text(Local.of("Все ваши настройки будут сброшены на значения по умолчанию."), 14, SOFT, false), wide(4));
        head.addView(lines, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sheet.addView(head, wide(0));

        LinearLayout buttons = new LinearLayout(context);
        buttons.setOrientation(narrow() ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        TextView no = button(Text.CANCEL, false, dialog::dismiss);
        TextView go = button(Local.of("Сбросить"), true, () -> { dialog.dismiss(); yes.run(); });
        if (narrow()) {
            buttons.addView(go, wide(0));
            buttons.addView(no, wide(8));
        } else {
            buttons.addView(no, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            at.leftMargin = dp(12);
            buttons.addView(go, at);
        }
        sheet.addView(buttons, wide(18));
        show(dialog, sheet);
    }

    interface Switched {
        void to(boolean on);
    }

    /** A sheet with one switch: the performance mode that the settings already have. */
    void askSwitch(String title, String note, boolean now, final Switched changed) {
        final Dialog dialog = new Dialog(context);
        LinearLayout sheet = sheet();
        LinearLayout line = new LinearLayout(context);
        line.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout lines = new LinearLayout(context);
        lines.setOrientation(LinearLayout.VERTICAL);
        lines.setPadding(0, 0, dp(14), 0);
        lines.addView(text(title, 17, INK, true));
        lines.addView(text(note, 13.5f, SOFT, false), wide(4));
        line.addView(lines, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final Switch knob = new Switch(now);
        final View toggle = new View(context);
        toggle.setBackground(knob);
        line.addView(toggle, new LinearLayout.LayoutParams(dp(56), dp(32)));
        line.setContentDescription(title + ": " + Local.of(now ? "включено" : "выключено"));
        line.setOnClickListener(v -> {
            knob.on = !knob.on;
            knob.invalidateSelf();
            line.setContentDescription(title + ": " + Local.of(knob.on ? "включено" : "выключено"));
            changed.to(knob.on);
        });
        sheet.addView(line, wide(0));
        sheet.addView(button(Local.of("Готово"), true, dialog::dismiss), wide(18));
        show(dialog, sheet);
    }

    private LinearLayout sheet() {
        LinearLayout sheet = new LinearLayout(context);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(20), dp(20), dp(20), dp(20));
        sheet.setBackground(plate(0xFF1D1D21, 28, 0x33FFFFFF));
        return sheet;
    }

    private void show(Dialog dialog, LinearLayout sheet) {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        final FrameLayout around = new FrameLayout(context);
        around.setPadding(dp(14), dp(14), dp(14), dp(14));
        ScrollView scroll = new ScrollView(context);
        scroll.addView(sheet);
        around.addView(scroll);
        dialog.setContentView(around);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(.66f);
            window.setGravity(Gravity.BOTTOM);
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private TextView button(String title, boolean filled, final Runnable run) {
        TextView button = text(title, 15, filled ? PAGE : INK, true);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(50));
        button.setPadding(dp(12), dp(8), dp(12), dp(8));
        button.setBackground(ripple(plate(filled ? 0xFFF5F5F7 : Color.TRANSPARENT, 25, filled ? 0 : 0x80FFFFFF), 25));
        button.setOnClickListener(v -> run.run());
        return button;
    }

    // ------------------------------------------------------------- the drawing

    private LinearLayout.LayoutParams wide(int top) {
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        at.topMargin = dp(top);
        return at;
    }

    private TextView text(String words, float size, int ink, boolean bold) {
        TextView view = new TextView(context);
        view.setText(words);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTextColor(ink);
        view.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return view;
    }

    private ImageView glyph(String name) {
        ImageView view = new ImageView(context);
        if ("warning".equals(name) || "back".equals(name)) view.setImageDrawable(new Sign(name));
        else view.setImageDrawable(SettingsGlyph.make(name, INK));
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
    }

    private Drawable plate(int fill, int radius, int edge) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(radius));
        if (edge != 0) shape.setStroke(Math.max(1, dp(1)), edge);
        return shape;
    }

    private Drawable ripple(Drawable under, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(RIPPLE), under, plate(Color.WHITE, radius, 0));
    }

    /** A card with a soft shape in its far corner, clipped to the card so it never reaches a neighbour. */
    private final class Blobbed extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip = new Path();
        private final int radius;

        Blobbed(int radius) { this.radius = radius; }

        @Override public void draw(Canvas canvas) {
            RectF box = new RectF(getBounds());
            float r = dp(radius);
            clip.reset();
            clip.addRoundRect(box, r, r, Path.Direction.CW);
            int saved = canvas.save();
            canvas.clipPath(clip);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(CARD);
            canvas.drawRect(box, paint);
            paint.setColor(BLOB);
            canvas.drawCircle(box.right - dp(14), box.top + dp(6), dp(52), paint);
            canvas.restoreToCount(saved);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, dp(1)));
            paint.setColor(EDGE);
            box.inset(dp(.5f), dp(.5f));
            canvas.drawRoundRect(box, r, r, paint);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** The arrow, the magnifier and the warning triangle, drawn so they need no picture. */
    private final class Sign extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String which;

        Sign(String which) { this.which = which; }

        @Override public void draw(Canvas canvas) {
            android.graphics.Rect box = getBounds();
            float side = Math.min(box.width(), box.height());
            float u = ("warning".equals(which) ? side : side * .5f) / 24f;
            canvas.save();
            canvas.translate(box.exactCenterX() - 12 * u, box.exactCenterY() - 12 * u);
            canvas.scale(u, u);
            paint.setColor(INK);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.3f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            Path path = new Path();
            if ("back".equals(which)) {
                path.moveTo(20, 12); path.lineTo(4, 12);
                path.moveTo(11, 5); path.lineTo(4, 12); path.lineTo(11, 19);
            } else if ("search".equals(which)) {
                path.addCircle(10, 10, 6.5f, Path.Direction.CW);
                path.moveTo(15, 15); path.lineTo(21, 21);
            } else {
                path.moveTo(12, 3); path.lineTo(22, 20); path.lineTo(2, 20); path.close();
                path.moveTo(12, 10); path.lineTo(12, 14);
                path.moveTo(12, 17.2f); path.lineTo(12, 17.3f);
            }
            canvas.drawPath(path, paint);
            canvas.restore();
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** On: a white track with a dark knob at the right. Off: a dark outlined track with a light knob at the left. */
    private final class Switch extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean on;

        Switch(boolean on) { this.on = on; }

        @Override public void draw(Canvas canvas) {
            RectF box = new RectF(getBounds());
            box.inset(dp(1), dp(1));
            float r = box.height() / 2;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(on ? 0xFFF5F5F7 : 0xFF151518);
            canvas.drawRoundRect(box, r, r, paint);
            if (!on) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.5f));
                paint.setColor(0x80FFFFFF);
                canvas.drawRoundRect(box, r, r, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(on ? 0xFF111114 : 0xFFE4E4E8);
            canvas.drawCircle(on ? box.right - r : box.left + r, box.centerY(), r - dp(4), paint);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** A white fox head on a tilted orbit with two sparkles, in a box of 132 by 108. */
    private static final class Fox extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        @Override public void draw(Canvas canvas) {
            android.graphics.Rect box = getBounds();
            canvas.save();
            canvas.translate(box.left, box.top);
            canvas.scale(box.width() / 132f, box.height() / 108f);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.6f);
            paint.setColor(0x66FFFFFF);
            canvas.save();
            canvas.rotate(-22, 66, 58);
            canvas.drawOval(new RectF(4, 36, 128, 82), paint);
            canvas.restore();

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFF2F2F4);
            Path head = new Path();
            head.moveTo(48, 20);
            head.lineTo(62, 37);
            head.quadTo(72, 34, 80, 38);
            head.lineTo(96, 24);
            head.lineTo(95, 50);
            head.quadTo(100, 62, 100, 68);
            head.quadTo(82, 72, 68, 77);
            head.quadTo(60, 86, 46, 84);
            head.quadTo(52, 75, 49, 66);
            head.quadTo(46, 58, 50, 47);
            head.close();
            canvas.drawPath(head, paint);

            paint.setColor(PAGE);
            Path dark = new Path();
            dark.moveTo(51, 26); dark.lineTo(59, 38); dark.lineTo(53, 43); dark.close();
            dark.moveTo(92, 31); dark.lineTo(91, 46); dark.lineTo(83, 40); dark.close();
            dark.moveTo(62, 60); dark.quadTo(70, 52, 80, 55); dark.quadTo(73, 64, 62, 60); dark.close();
            canvas.drawPath(dark, paint);

            paint.setColor(0xFFF2F2F4);
            sparkle(canvas, 22, 14, 7);
            sparkle(canvas, 118, 86, 5);
            canvas.restore();
        }

        private void sparkle(Canvas canvas, float x, float y, float r) {
            Path star = new Path();
            star.moveTo(x, y - r);
            star.quadTo(x, y, x + r, y);
            star.quadTo(x, y, x, y + r);
            star.quadTo(x, y, x - r, y);
            star.quadTo(x, y, x, y - r);
            canvas.drawPath(star, paint);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
}
