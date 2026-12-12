package cat.narezany.kitsunet;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A heading, four dots and a keypad. It only collects the digits; what they mean is the caller's. */
final class PinPad extends LinearLayout {
    static final int LENGTH = 4;

    interface Listener {
        void typed(String pin);
    }

    private final Listener listener;
    private final StringBuilder digits = new StringBuilder();
    private final TextView heading;
    private final TextView note;
    private final View dots;
    private final float density;
    private boolean closed;

    PinPad(Context context, Skin skin, String title, Listener listener) {
        super(context);
        this.listener = listener;
        density = context.getResources().getDisplayMetrics().density;
        final int ink = skin.text;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);

        heading = words(context, 20, ink);
        heading.setText(title);
        addView(heading);

        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dots = new View(context) {
            @Override
            protected void onDraw(Canvas canvas) {
                paint.setColor(ink);
                paint.setStrokeWidth(dp(1.5f));
                for (int i = 0; i < LENGTH; i++) {
                    paint.setStyle(i < digits.length() ? Paint.Style.FILL : Paint.Style.STROKE);
                    canvas.drawCircle(getWidth() / 2f + (i - (LENGTH - 1) / 2f) * dp(30), getHeight() / 2f, dp(7), paint);
                }
            }
        };
        addView(dots, new LayoutParams(dp(160), dp(48)));

        note = words(context, 14, ink);
        note.setMinLines(2);
        addView(note);

        for (String row : new String[]{"123", "456", "789", " 0<"}) {
            LinearLayout line = new LinearLayout(context);
            for (int i = 0; i < row.length(); i++) line.addView(key(context, row.charAt(i), ink), keySize());
            addView(line, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private int dp(float value) {
        return (int) (value * density + .5f);
    }

    private LayoutParams keySize() {
        LayoutParams size = new LayoutParams(dp(72), dp(64));
        size.setMargins(dp(8), dp(6), dp(8), dp(6));
        return size;
    }

    private TextView words(Context context, int size, int ink) {
        TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTextColor(ink);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(24), 0, dp(24), 0);
        return view;
    }

    private View key(Context context, final char which, int ink) {
        TextView key = words(context, 26, ink);
        key.setPadding(0, 0, 0, 0);
        if (which == ' ') return key;
        key.setText(which == '<' ? "⌫" : String.valueOf(which));
        key.setContentDescription(which == '<' ? Local.of("Стереть") : String.valueOf(which));
        GradientDrawable round = new GradientDrawable();
        round.setCornerRadius(dp(32));
        round.setColor(Color.argb(28, Color.red(ink), Color.green(ink), Color.blue(ink)));
        key.setBackground(round);
        key.setOnClickListener(v -> press(which));
        return key;
    }

    private void press(char which) {
        if (closed) return;
        if (which == '<') {
            if (digits.length() > 0) digits.setLength(digits.length() - 1);
        } else if (digits.length() < LENGTH) digits.append(which);
        dots.invalidate();
        if (digits.length() == LENGTH) {
            final String pin = digits.toString();
            // the fourth dot is seen before anything happens
            postDelayed(() -> {
                clear();
                listener.typed(pin);
            }, 120);
        }
    }

    void heading(String text) {
        heading.setText(text);
    }

    void note(String text) {
        note.setText(text);
    }

    /** While closed, presses are ignored. */
    void close(boolean shut) {
        closed = shut;
        setAlpha(shut ? .6f : 1f);
    }

    void clear() {
        digits.setLength(0);
        dots.invalidate();
    }
}
