package cat.narezany.kitsunet;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

final class TuneViews {
    private TuneViews() {}

    static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static String time(long ms) {
        long s = Math.max(0, ms / 1000);
        return s >= 3600 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
                : String.format(java.util.Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    static ImageView cover(Context context, int sizeDp, float radiusDp, int back) {
        ImageView image = new ImageView(context);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable ground = new GradientDrawable();
        ground.setColor(back);
        ground.setCornerRadius(dp(context, radiusDp));
        image.setBackground(ground);
        final float r = dp(context, radiusDp);
        image.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
            }
        });
        image.setClipToOutline(true);
        image.setLayoutParams(new LinearLayout.LayoutParams(dp(context, sizeDp), dp(context, sizeDp)));
        return image;
    }

    static TextView text(Context context, String words, int colour, float sp, boolean bold) {
        TextView view = new TextView(context);
        view.setText(words);
        view.setTextColor(colour);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        if (bold) view.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        Fonts.apply(view);
        return view;
    }

    static ImageView button(Context context, String glyph, int ink, int fill, int sizeDp, int iconDp, View.OnClickListener tap) {
        ImageView button = new ImageView(context);
        button.setImageDrawable(SettingsGlyph.make(glyph, ink));
        int pad = dp(context, (sizeDp - iconDp) / 2f);
        button.setPadding(pad, pad, pad, pad);
        float r = dp(context, sizeDp / 2f);
        button.setBackground(Expressive.tile(context, fill, (ink & 0xFFFFFF) | 0x33000000, r, r, r * 0.6f));
        button.setOnClickListener(tap);
        Motion.touch(button);
        button.setLayoutParams(new LinearLayout.LayoutParams(dp(context, sizeDp), dp(context, sizeDp)));
        return button;
    }

    static void glyph(ImageView button, String name, int ink) {
        if (!name.equals(button.getTag())) {
            button.setTag(name);
            button.setImageDrawable(SettingsGlyph.make(name, ink));
        }
    }

    static TextView pill(Context context, String words, String glyph, int ink, int fill, View.OnClickListener tap) {
        TextView pill = new TextView(context);
        pill.setText(words);
        pill.setTextColor(ink);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        pill.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        pill.setGravity(Gravity.CENTER);
        pill.setSingleLine(true);
        Fonts.apply(pill);
        int h = dp(context, 40);
        pill.setMinHeight(h);
        pill.setPadding(dp(context, glyph == null ? 20 : 14), 0, dp(context, 20), 0);
        if (glyph != null) {
            android.graphics.drawable.Drawable icon = SettingsGlyph.make(glyph, ink);
            if (icon != null) {
                icon.setBounds(0, 0, dp(context, 18), dp(context, 18));
                pill.setCompoundDrawables(icon, null, null, null);
                pill.setCompoundDrawablePadding(dp(context, 8));
            }
        }
        pill.setBackground(Expressive.tile(context, fill, (ink & 0xFFFFFF) | 0x33000000, h / 2f, h / 2f, h / 4f));
        pill.setOnClickListener(tap);
        Motion.touch(pill);
        return pill;
    }

    static final class Slider extends View {
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), done = new Paint(Paint.ANTI_ALIAS_FLAG), knob = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float value;
        private boolean held;
        private float heldValue;

        Slider(Context context, int ink, int rest) {
            super(context);
            track.setColor(rest);
            track.setStrokeCap(Paint.Cap.ROUND);
            done.setColor(ink);
            done.setStrokeCap(Paint.Cap.ROUND);
            knob.setColor(ink);
            setMinimumHeight(dp(context, 28));
        }

        void set(float fraction) {
            if (held) return;
            value = Math.max(0f, Math.min(1f, fraction));
            invalidate();
        }

        boolean held() {
            return held;
        }

        float heldValue() {
            return heldValue;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float d = getResources().getDisplayMetrics().density;
            float pad = 10 * d, y = getHeight() / 2f, w = getWidth() - pad * 2;
            float at = pad + w * (held ? heldValue : value);
            track.setStrokeWidth(4 * d);
            done.setStrokeWidth((held ? 6 : 4) * d);
            canvas.drawLine(Math.min(at + 6 * d, pad + w), y, pad + w, y, track);
            if (at > pad) canvas.drawLine(pad, y, at, y, done);
            canvas.drawRoundRect(at - 2 * d, y - (held ? 12 : 9) * d, at + 2 * d, y + (held ? 12 : 9) * d, 2 * d, 2 * d, knob);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float d = getResources().getDisplayMetrics().density;
            float pad = 10 * d, w = getWidth() - pad * 2;
            float fraction = Math.max(0f, Math.min(1f, (event.getX() - pad) / Math.max(1f, w)));
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    held = true;
                    getParent().requestDisallowInterceptTouchEvent(true);
                case MotionEvent.ACTION_MOVE:
                    heldValue = fraction;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                    heldValue = fraction;
                    held = false;
                    value = fraction;
                    long end = TunePlayer.duration();
                    if (end > 0) TunePlayer.seek((long) (end * fraction));
                    invalidate();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    held = false;
                    invalidate();
                    return true;
            }
            return true;
        }
    }

    static final class Card extends LinearLayout implements TunePlayer.Listener, Tunes.Watcher {
        private final Skin skin;
        private Tune tune;
        private final ImageView art, heart, play;
        private final TextView title, artist, now, end, trouble;
        private final Slider slider;
        private final LinearLayout extras;

        Card(Context context, Skin skin, Tune tune) {
            super(context);
            this.skin = skin;
            this.tune = tune;
            setOrientation(VERTICAL);
            int pad = dp(context, 16);
            setPadding(pad, pad, pad, dp(context, 12));
            float r = dp(context, 28);
            GradientDrawable ground = new GradientDrawable();
            ground.setColor(Design.m3SurfaceHigh(skin));
            ground.setCornerRadius(r);
            setBackground(ground);
            int ink = Design.m3OnSurface(skin), soft = Design.m3OnSurfaceVariant(skin), primary = Design.m3Primary(skin);

            LinearLayout head = new LinearLayout(context);
            head.setGravity(Gravity.CENTER_VERTICAL);
            art = cover(context, 56, 14, Design.m3SurfaceHighest(skin));
            head.addView(art);
            LinearLayout words = new LinearLayout(context);
            words.setOrientation(VERTICAL);
            title = text(context, "", ink, 16, true);
            artist = text(context, "", soft, 13, false);
            words.addView(title);
            words.addView(artist);
            LinearLayout.LayoutParams wordsAt = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            wordsAt.leftMargin = dp(context, 14);
            wordsAt.rightMargin = dp(context, 8);
            head.addView(words, wordsAt);
            heart = button(context, "favorite", ink, 0, 44, 24, v -> {
                if (this.tune != null) Tunes.toggle(this.tune);
            });
            head.addView(heart);
            addView(head);

            slider = new Slider(context, primary, (primary & 0xFFFFFF) | 0x3D000000);
            LinearLayout.LayoutParams sliderAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 32));
            sliderAt.topMargin = dp(context, 10);
            addView(slider, sliderAt);
            LinearLayout times = new LinearLayout(context);
            now = text(context, "0:00", soft, 12, false);
            end = text(context, "0:00", soft, 12, false);
            end.setGravity(Gravity.END);
            times.addView(now, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            times.addView(end, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            times.setPadding(dp(context, 8), 0, dp(context, 8), 0);
            addView(times);

            LinearLayout controls = new LinearLayout(context);
            controls.setGravity(Gravity.CENTER);
            int tonal = Design.m3TonalContainer(skin), onTonal = Design.m3OnTonalContainer(skin);
            controls.addView(button(context, "replay", ink, 0, 48, 24, v -> TunePlayer.restart()));
            controls.addView(gap(context, 8));
            controls.addView(button(context, "replay_10", ink, 0, 48, 26, v -> TunePlayer.skip(-10000)));
            controls.addView(gap(context, 10));
            play = button(context, "play_arrow", Design.m3OnPrimary(skin), primary, 68, 34, v -> press());
            controls.addView(play);
            controls.addView(gap(context, 10));
            controls.addView(button(context, "forward_10", ink, 0, 48, 26, v -> TunePlayer.skip(10000)));
            controls.addView(gap(context, 8));
            controls.addView(button(context, "skip_next_fill", ink, 0, 48, 26, v -> TunePlayer.next()));
            LinearLayout.LayoutParams controlsAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            controlsAt.topMargin = dp(context, 6);
            addView(controls, controlsAt);

            trouble = text(context, "", Design.m3Error(skin), 13, false);
            trouble.setGravity(Gravity.CENTER);
            trouble.setVisibility(GONE);
            addView(trouble, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            extras = new LinearLayout(context);
            extras.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams extrasAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            extrasAt.topMargin = dp(context, 10);
            addView(extras, extrasAt);
            extras.setVisibility(GONE);
            fill();
        }

        LinearLayout extras() {
            extras.setVisibility(VISIBLE);
            return extras;
        }

        void tune(Tune tune) {
            this.tune = tune;
            fill();
        }

        Tune tune() {
            return tune;
        }

        private void press() {
            if (tune == null) return;
            TunePlayer.toggle(tune);
        }

        private static View gap(Context context, int dp) {
            View gap = new View(context);
            gap.setLayoutParams(new LinearLayout.LayoutParams(dp(context, dp), 1));
            return gap;
        }

        private void fill() {
            if (tune == null) {
                title.setText(Local.of("Загружаю звук..."));
                artist.setText("");
                return;
            }
            Tune shown = TunePlayer.isCurrent(tune) ? TunePlayer.current() : tune;
            title.setText(shown.title == null || shown.title.isEmpty() ? Local.of("Без названия") : shown.title);
            artist.setText(shown.line());
            if (shown.cover != null && !shown.cover.equals(art.getTag(0x7e0c0a01))) Covers.into(art, shown.cover);
            boolean liked = Tunes.isLiked(tune);
            glyph(heart, liked ? "favorite_fill" : "favorite", liked ? Design.m3Primary(skin) : Design.m3OnSurface(skin));
            heart.setAlpha(Tunes.loading(tune) ? 0.5f : 1f);
            boolean mine = TunePlayer.isCurrent(tune);
            boolean playing = mine && TunePlayer.playing();
            glyph(play, playing ? "pause_fill" : "play_arrow", Design.m3OnPrimary(skin));
            play.setAlpha(mine && TunePlayer.loading() ? 0.6f : 1f);
            long length = mine ? TunePlayer.duration() : tune.duration;
            long pos = mine ? TunePlayer.position() : 0;
            if (slider.held()) pos = (long) (length * slider.heldValue());
            slider.set(length > 0 ? pos / (float) length : 0f);
            now.setText(time(pos));
            end.setText(time(length));
            String problem = mine ? TunePlayer.trouble() : null;
            trouble.setText(problem == null ? "" : problem);
            trouble.setVisibility(problem == null ? GONE : VISIBLE);
        }

        @Override
        public void changed() {
            fill();
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            TunePlayer.listen(this);
            Tunes.watch(this);
            fill();
        }

        @Override
        protected void onDetachedFromWindow() {
            TunePlayer.unlisten(this);
            Tunes.forget(this);
            super.onDetachedFromWindow();
        }
    }

    static FrameLayout.LayoutParams fill() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }
}
