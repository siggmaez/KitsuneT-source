package cat.narezany.kitsunet;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.InputFilter;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

final class GiftSheets {
    private GiftSheets() {}

    static final class Colours {
        final boolean dark;
        final int ground, surface, surface2, ink, soft, primary, onPrimary, tonal, onTonal;

        Colours(Context context) {
            Skin skin = Skin.remembered(context);
            dark = skin.dark();
            ground = Design.m3SurfaceLow(skin);
            surface = Design.m3SurfaceHighest(skin);
            surface2 = Expressive.mix(surface, Design.m3OnSurface(skin), 0.1f);
            ink = Design.m3OnSurface(skin);
            soft = Design.m3OnSurfaceVariant(skin);
            primary = Design.m3Primary(skin);
            onPrimary = Design.m3OnPrimary(skin);
            tonal = Design.m3TonalContainer(skin);
            onTonal = Design.m3OnTonalContainer(skin);
        }
    }

    static int dp(Context context, float v) {
        return TuneParts.dp(context, v);
    }

    static LinearLayout.LayoutParams lp(Context c, int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w == -1 ? ViewGroup.LayoutParams.MATCH_PARENT : w == -2 ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(c, w),
                h == -1 ? ViewGroup.LayoutParams.MATCH_PARENT : h == -2 ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(c, h));
        p.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return p;
    }

    static TextView text(Context c, String words, int colour, float sp, boolean bold) {
        TextView view = TuneViews.text(c, words, colour, sp, bold);
        if (bold) view.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
        return view;
    }

    static ImageView coin(Context c, int sizeDp) {
        ImageView coin = new ImageView(c);
        coin.setImageDrawable(new CoinGlyph());
        coin.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return coin;
    }

    static LinearLayout price(Context c, int amount, int fill, int ink, float sp, int coinDp) {
        LinearLayout pill = new LinearLayout(c);
        pill.setGravity(Gravity.CENTER);
        pill.setPadding(dp(c, 10), dp(c, 5), dp(c, 12), dp(c, 5));
        GradientDrawable back = new GradientDrawable();
        back.setColor(fill);
        back.setCornerRadius(dp(c, 14));
        pill.setBackground(back);
        pill.addView(coin(c, coinDp));
        TextView number = text(c, number(amount), ink, sp, true);
        pill.addView(number, lp(c, -2, -2, 5, 0, 0, 0));
        return pill;
    }

    static String counted(long n, String ru1, String ru2, String ru5, String uk1, String uk2, String uk5, String en1, String en5) {
        int language = Text.language3();
        long tail = Math.abs(n) % 100, last = tail % 10;
        int form = tail >= 11 && tail <= 14 ? 2 : last == 1 ? 0 : last >= 2 && last <= 4 ? 1 : 2;
        String word = language == 2 ? (n == 1 ? en1 : en5) : language == 1 ? (form == 0 ? uk1 : form == 1 ? uk2 : uk5) : (form == 0 ? ru1 : form == 1 ? ru2 : ru5);
        return number(n) + " " + word;
    }

    static String presentsCount(long n) {
        return counted(n, "подарок", "подарка", "подарков", "подарунок", "подарунки", "подарунків", "gift", "gifts");
    }

    static String coinsCount(long n) {
        return counted(n, "китсу-коин", "китсу-коина", "китсу-коинов", "китсу-коїн", "китсу-коїни", "китсу-коїнів", "Kitsu coin", "Kitsu coins");
    }

    static LinearLayout anonRow(Context c, Colours k, boolean[] state) {
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(c, 16), dp(c, 8), dp(c, 12), dp(c, 8));
        row.setMinimumHeight(dp(c, 52));
        GradientDrawable back = new GradientDrawable();
        back.setColor(k.surface);
        back.setCornerRadius(dp(c, 20));
        row.setBackground(back);
        ImageView mask = new ImageView(c);
        mask.setImageDrawable(SettingsGlyph.make("visibility_off", k.primary));
        row.addView(mask, lp(c, 22, 22, 0, 0, 12, 0));
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(text(c, Local.of("Анонимно"), k.ink, 15, true));
        TextView hint = text(c, Local.of("Твоего имени не будет в отправителе"), k.soft, 12, false);
        hint.setSingleLine(false);
        words.addView(hint);
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        M3Switch toggle = new M3Switch(c);
        toggle.colours(k.primary, k.soft, k.surface);
        toggle.setChecked(state[0], false);
        toggle.setOnChanged(checked -> state[0] = checked);
        row.addView(toggle, lp(c, 52, 32, 10, 0, 0, 0));
        row.setOnClickListener(v -> toggle.setChecked(!state[0], true));
        return row;
    }

    static String number(long value) {
        return String.format(java.util.Locale.ROOT, "%,d", value).replace(',', ' ');
    }

    static final class Sheet {
        final Dialog dialog;
        final LinearLayout body;
        final Colours colours;
        private final LinearLayout card;

        Sheet(Activity activity) {
            colours = new Colours(activity);
            dialog = new Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar);
            FrameLayout root = new FrameLayout(activity);
            root.setBackgroundColor(0x8C000000);
            root.setAlpha(0f);
            root.setOnClickListener(v -> close());
            final ScrollView[] scrollHolder = new ScrollView[1];
            final float slop = android.view.ViewConfiguration.get(activity).getScaledTouchSlop();
            card = new LinearLayout(activity) {
                private float downY, lastY;
                private boolean dragging, fromGrab;
                private android.view.VelocityTracker speed;

                @Override
                public boolean onInterceptTouchEvent(android.view.MotionEvent event) {
                    switch (event.getActionMasked()) {
                        case android.view.MotionEvent.ACTION_DOWN:
                            downY = lastY = event.getRawY();
                            dragging = false;
                            fromGrab = event.getY() < dp(activity, 30);
                            if (speed != null) speed.recycle();
                            speed = android.view.VelocityTracker.obtain();
                            speed.addMovement(event);
                            return false;
                        case android.view.MotionEvent.ACTION_MOVE:
                            float dy = event.getRawY() - downY;
                            boolean top = scrollHolder[0] == null || scrollHolder[0].getScrollY() <= 0;
                            if (dy > slop && (fromGrab || top)) {
                                dragging = true;
                                lastY = event.getRawY();
                                return true;
                            }
                            return false;
                        default:
                            return false;
                    }
                }

                @Override
                public boolean onTouchEvent(android.view.MotionEvent event) {
                    if (speed != null) speed.addMovement(event);
                    switch (event.getActionMasked()) {
                        case android.view.MotionEvent.ACTION_DOWN:
                            downY = lastY = event.getRawY();
                            fromGrab = event.getY() < dp(activity, 30);
                            dragging = fromGrab;
                            if (speed != null) speed.recycle();
                            speed = android.view.VelocityTracker.obtain();
                            speed.addMovement(event);
                            return true;
                        case android.view.MotionEvent.ACTION_MOVE:
                            if (!dragging) {
                                if (event.getRawY() - downY > slop) dragging = true;
                                else return true;
                            }
                            float moved = Math.max(0f, getTranslationY() + event.getRawY() - lastY);
                            lastY = event.getRawY();
                            setTranslationY(moved);
                            if (getParent() instanceof View) ((View) getParent()).setAlpha(Math.max(0.35f, 1f - moved / Math.max(1f, getHeight())));
                            return true;
                        case android.view.MotionEvent.ACTION_UP:
                        case android.view.MotionEvent.ACTION_CANCEL:
                            float fling = 0f;
                            if (speed != null) {
                                speed.computeCurrentVelocity(1000);
                                fling = speed.getYVelocity();
                                speed.recycle();
                                speed = null;
                            }
                            if (dragging && (getTranslationY() > getHeight() * 0.25f || fling > dp(activity, 900))) close();
                            else {
                                animate().translationY(0).setDuration(220).setInterpolator(new DecelerateInterpolator(2f)).start();
                                if (getParent() instanceof View) ((View) getParent()).animate().alpha(1f).setDuration(220).start();
                            }
                            dragging = false;
                            return true;
                        default:
                            return true;
                    }
                }
            };
            card.setOrientation(LinearLayout.VERTICAL);
            card.setClickable(true);
            GradientDrawable back = new GradientDrawable();
            float r = dp(activity, 28);
            back.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
            back.setColor(colours.ground);
            card.setBackground(back);
            View grab = new View(activity);
            GradientDrawable grabShape = new GradientDrawable();
            grabShape.setColor(colours.dark ? 0xFF5A5A5A : 0xFFBDBDBD);
            grabShape.setCornerRadius(dp(activity, 2));
            grab.setBackground(grabShape);
            LinearLayout.LayoutParams grabAt = lp(activity, 36, 4, 0, 10, 0, 12);
            grabAt.gravity = Gravity.CENTER_HORIZONTAL;
            card.addView(grab, grabAt);
            ScrollView scroll = new ScrollView(activity);
            scrollHolder[0] = scroll;
            scroll.setVerticalScrollBarEnabled(false);
            body = new LinearLayout(activity);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(activity, 16), 0, dp(activity, 16), dp(activity, 20));
            scroll.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            card.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            FrameLayout.LayoutParams cardAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
            cardAt.topMargin = dp(activity, 48);
            root.addView(card, cardAt);
            final int cardBottom = card.getPaddingBottom();
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                int ime = 0, nav = 0;
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    ime = insets.getInsets(android.view.WindowInsets.Type.ime()).bottom;
                    nav = insets.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom;
                } else {
                    nav = insets.getSystemWindowInsetBottom();
                }
                view.setPadding(0, 0, 0, ime > nav ? ime : 0);
                card.setPadding(card.getPaddingLeft(), card.getPaddingTop(), card.getPaddingRight(), cardBottom + (ime > nav ? 0 : nav));
                return insets;
            });
            dialog.setContentView(root);
            dialog.setOnShowListener(d -> {
                root.animate().alpha(1f).setDuration(200).start();
                card.setTranslationY(card.getHeight() > 0 ? card.getHeight() : dp(activity, 600));
                card.animate().translationY(0).setDuration(320).setInterpolator(new DecelerateInterpolator(2.2f)).start();
            });
            Window window = dialog.getWindow();
            if (window != null) {
                window.setBackgroundDrawable(new ColorDrawable(0));
                window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                window.setNavigationBarColor(colours.ground);
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
                if (android.os.Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false);
                window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            }
            dialog.setCancelable(true);
        }

        void show() {
            dialog.show();
        }

        void close() {
            card.animate().translationY(card.getHeight()).setDuration(220).setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> {
                        try {
                            dialog.dismiss();
                        } catch (Throwable ignored) {
                        }
                    }).start();
        }
    }

    static FrameLayout hero(Context c, Presents.One one, Presents.Kind kind, Colours colours, int heightDp, int pictureDp) {
        FrameLayout hero = new FrameLayout(c);
        Presents.One shown = one;
        if (shown == null) {
            shown = new Presents.One();
            shown.kind = kind == null ? "" : kind.id;
        }
        hero.setBackground(new PresentsTab.Art(shown, kind, colours.surface, colours.primary, true));
        final float r = dp(c, 24);
        hero.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
            }
        });
        hero.setClipToOutline(true);
        ImageView picture = new ImageView(c);
        picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (kind != null && kind.picture() != null) Covers.into(picture, kind.picture());
        else picture.setImageDrawable(SettingsGlyph.make("redeem_fill", colours.primary));
        hero.addView(picture, new FrameLayout.LayoutParams(dp(c, pictureDp), dp(c, pictureDp), Gravity.CENTER));
        hero.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, heightDp)));
        return hero;
    }

    private static Drawable tileBack(int tint, int surface) {
        GradientDrawable back = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Expressive.mix(surface, tint, 0.32f), surface});
        back.setCornerRadius(1f);
        return back;
    }

    static int tint(Presents.Kind kind, int fallback) {
        return kind != null && kind.colour != null && kind.colour.matches("[0-9A-Fa-f]{6}") ? 0xFF000000 | Integer.parseInt(kind.colour, 16) : fallback;
    }

    interface Bought {
        void bought();
    }

    static void shop(final Activity activity, final String to, final Bought then) {
        Presents.loadKinds(true, () -> {
            final Sheet sheet = new Sheet(activity);
            Colours k = sheet.colours;
            TextView title = text(activity, to == null ? Local.of("Магазин подарков") : Local.of("Подарить подарок"), k.ink, 22, true);
            title.setGravity(Gravity.CENTER);
            sheet.body.addView(title, lp(activity, -1, -2, 0, 0, 0, 0));
            final FrameLayout balanceBox = new FrameLayout(activity);
            final Runnable showBalance = () -> {
                balanceBox.removeAllViews();
                int have = Coins.balance();
                if (have >= 0) balanceBox.addView(price(activity, have, k.surface, k.ink, 16, 22));
                else {
                    TuneParts.Spinner wait = new TuneParts.Spinner(activity);
                    wait.colour(k.primary);
                    balanceBox.addView(wait, new FrameLayout.LayoutParams(dp(activity, 32), dp(activity, 32)));
                }
            };
            showBalance.run();
            Coins.state((answer, trouble) -> showBalance.run());
            LinearLayout.LayoutParams balanceAt = lp(activity, -2, -2, 0, 12, 0, 16);
            balanceAt.gravity = Gravity.CENTER_HORIZONTAL;
            sheet.body.addView(balanceBox, balanceAt);
            final LinearLayout content = new LinearLayout(activity);
            content.setOrientation(LinearLayout.VERTICAL);
            final GiftMarket.Filters filters = new GiftMarket.Filters();
            final LinearLayout[] bar = new LinearLayout[1];
            filters.to = to;
            final String[] labels = to == null ? new String[]{Local.of("Магазин"), Local.of("Маркет")} : new String[]{Local.of("Магазин"), Local.of("Маркет"), Local.of("Мои")};
            final String[] glyphs = to == null ? new String[]{"storefront", "sell"} : new String[]{"storefront", "sell", "send"};
            final GiftMarket.Pick[] pick = new GiftMarket.Pick[1];
            pick[0] = index -> {
                int at = sheet.body.indexOfChild(bar[0]);
                sheet.body.removeView(bar[0]);
                bar[0] = GiftMarket.tabs(activity, k, labels, glyphs, index, pick[0]);
                sheet.body.addView(bar[0], at, lp(activity, -1, -2, 0, 0, 0, 12));
                if (index == 0) shopTiles(activity, sheet, content, to, then);
                else if (index == 1) GiftMarket.fillMarket(activity, sheet, content, filters, then);
                else GiftMarket.fillMine(activity, sheet, content, to, then);
            };
            bar[0] = GiftMarket.tabs(activity, k, labels, glyphs, 0, pick[0]);
            sheet.body.addView(bar[0], lp(activity, -1, -2, 0, 0, 0, 12));
            sheet.body.addView(content, lp(activity, -1, -2, 0, 0, 0, 0));
            shopTiles(activity, sheet, content, to, then);
            sheet.show();
        });
    }

    static void shopTiles(final Activity activity, final Sheet sheet, final LinearLayout content, final String to, final Bought then) {
        Colours k = sheet.colours;
        content.removeAllViews();
        List<Presents.Kind> all = Presents.catalogue();
        if (all.isEmpty()) {
            TextView none = text(activity, Local.of("Подарков пока не выпускали"), k.soft, 15, false);
            none.setGravity(Gravity.CENTER);
            content.addView(none, lp(activity, -1, -2, 0, 24, 0, 24));
        }
        LinearLayout row = null;
        for (int i = 0; i < all.size(); i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(activity);
                content.addView(row, lp(activity, -1, -2, 0, 0, 0, 8));
            }
            final Presents.Kind kind = all.get(i);
            boolean gone = kind.total > 0 && kind.left == 0;
            boolean sale = kind.price > 0 && !gone;
            LinearLayout tile = new LinearLayout(activity);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setPadding(dp(activity, 8), dp(activity, 10), dp(activity, 8), dp(activity, 10));
            GradientDrawable back = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{Expressive.mix(k.surface, tint(kind, k.primary), 0.32f), k.surface});
            back.setCornerRadius(dp(activity, 22));
            tile.setBackground(back);
            ImageView picture = new ImageView(activity);
            picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (kind.picture() != null) Covers.into(picture, kind.picture());
            tile.addView(picture, lp(activity, 84, 84, 0, 4, 0, 0));
            TextView name = text(activity, kind.title, k.ink, 13, true);
            name.setGravity(Gravity.CENTER);
            name.setSingleLine(false);
            name.setLines(2);
            tile.addView(name, lp(activity, -1, -2, 0, 4, 0, 0));
            String left = kind.total > 0 ? (gone ? Local.of("закончились") : kind.left + " " + Local.of("из") + " " + kind.total) : Local.of("без лимита");
            TextView count = text(activity, left, k.soft, 11, false);
            count.setGravity(Gravity.CENTER);
            tile.addView(count, lp(activity, -1, -2, 0, 0, 0, 0));
            View tag;
            if (sale) tag = price(activity, kind.price, k.primary, k.onPrimary, 14, 18);
            else {
                TextView only = text(activity, gone ? "0 " + Local.of("из") + " " + kind.total : Local.of("промокод"), k.soft, 13, true);
                only.setPadding(dp(activity, 12), dp(activity, 5), dp(activity, 12), dp(activity, 5));
                GradientDrawable shape = new GradientDrawable();
                shape.setColor(k.surface2);
                shape.setCornerRadius(dp(activity, 14));
                only.setBackground(shape);
                tag = only;
            }
            tile.addView(tag, lp(activity, -2, -2, 0, 8, 0, 0));
            if (!sale) tile.setAlpha(gone ? 0.45f : 0.75f);
            else {
                tile.setOnClickListener(v -> {
                    sheet.close();
                    checkout(activity, kind, to, then);
                });
                Motion.touch(tile);
            }
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            at.leftMargin = i % 3 == 0 ? 0 : dp(activity, 4);
            at.rightMargin = i % 3 == 2 ? 0 : dp(activity, 4);
            row.addView(tile, at);
        }
        if (row != null) for (int i = 0; i < (3 - all.size() % 3) % 3; i++) row.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1f));
    }

    static TextView button(Context c, String words, int fill, int ink, View.OnClickListener tap) {
        TextView button = text(c, words, ink, 16, true);
        button.setGravity(Gravity.CENTER);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(c, 26));
        button.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(TuneParts.alpha(ink, 0.18f)), shape, null));
        button.setOnClickListener(tap);
        Motion.touch(button);
        return button;
    }

    static LinearLayout coinButton(Context c, String words, int amount, int fill, int ink, View.OnClickListener tap) {
        LinearLayout button = new LinearLayout(c);
        button.setGravity(Gravity.CENTER);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(c, 26));
        button.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(TuneParts.alpha(ink, 0.18f)), shape, null));
        button.addView(text(c, words, ink, 16, true));
        button.addView(coin(c, 22), lp(c, 22, 22, 8, 0, 4, 0));
        button.addView(text(c, number(amount), ink, 16, true));
        button.setOnClickListener(tap);
        Motion.touch(button);
        return button;
    }

    static void checkout(final Activity activity, final Presents.Kind kind, final String to, final Bought then) {
        final Sheet sheet = new Sheet(activity);
        Colours k = sheet.colours;
        sheet.body.addView(hero(activity, null, kind, k, 220, 150));
        TextView title = text(activity, kind.title, k.ink, 24, true);
        title.setGravity(Gravity.CENTER);
        sheet.body.addView(title, lp(activity, -1, -2, 0, 14, 0, 0));
        String sub = kind.total > 0 ? Local.of("Коллекционный подарок") + " · " + kind.left + " " + Local.of("из") + " " + kind.total : Local.of("Подарок");
        TextView line = text(activity, sub, k.soft, 14, false);
        line.setGravity(Gravity.CENTER);
        sheet.body.addView(line, lp(activity, -1, -2, 0, 2, 0, 16));
        final EditText caption = new EditText(activity);
        caption.setHint(Local.of("Подпись (необязательно)"));
        caption.setHintTextColor(k.soft);
        caption.setTextColor(k.ink);
        caption.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        caption.setFilters(new InputFilter[]{new InputFilter.LengthFilter(60)});
        caption.setPadding(dp(activity, 16), dp(activity, 14), dp(activity, 16), dp(activity, 14));
        GradientDrawable field = new GradientDrawable();
        field.setColor(k.surface);
        field.setCornerRadius(dp(activity, 20));
        caption.setBackground(field);
        Fonts.apply(caption);
        caption.setOnFocusChangeListener((v, focused) -> {
            if (focused) v.postDelayed(() -> {
                View up = v;
                while (up.getParent() instanceof View && !(up.getParent() instanceof ScrollView)) up = (View) up.getParent();
                if (up.getParent() instanceof ScrollView) ((ScrollView) up.getParent()).smoothScrollTo(0, v.getBottom() + dp(activity, 140));
            }, 350);
        });
        sheet.body.addView(caption, lp(activity, -1, -2, 0, 0, 0, 0));
        TextView note = text(activity, to == null ? Local.of("Подпись нельзя будет поменять после покупки.")
                : Local.of("Подарок сразу уйдёт в этот профиль. Подпись поменять будет нельзя."), k.soft, 13, false);
        note.setSingleLine(false);
        sheet.body.addView(note, lp(activity, -1, -2, 8, 8, 8, 0));
        final boolean[] anon = {false};
        sheet.body.addView(anonRow(activity, k, anon), lp(activity, -1, -2, 0, 12, 0, 0));
        final boolean[] busy = {false};
        LinearLayout buy = coinButton(activity, to == null ? Local.of("Купить за") : Local.of("Подарить за"), kind.price, k.primary, k.onPrimary, null);
        buy.setOnClickListener(v -> {
            if (busy[0]) return;
            busy[0] = true;
            buy.setAlpha(0.6f);
            Presents.buy(kind.id, caption.getText().toString().trim(), to, anon[0], (present, trouble) -> {
                busy[0] = false;
                buy.setAlpha(1f);
                if (present != null) {
                    sheet.close();
                    Screen.say(to == null ? kind.title + (kind.collectible ? " №" + present.num : "") + " " + Local.of("теперь твой") : Local.of("Подарок отправлен"));
                    if (then != null) then.bought();
                    return;
                }
                if (Mine.PROVE.equals(trouble)) {
                    sheet.close();
                    ProfileTrack.prove(activity, () -> checkout(activity, kind, to, then));
                } else Screen.say(trouble);
            });
        });
        sheet.body.addView(buy, lp(activity, -1, 52, 0, 16, 0, 0));
        sheet.show();
    }

    static LinearLayout tableRow(Context c, Colours k, String key, View value, int index, int count) {
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(c, 44));
        row.setPadding(dp(c, 16), dp(c, 9), dp(c, 16), dp(c, 9));
        GradientDrawable back = new GradientDrawable();
        float big = dp(c, 20), small = dp(c, 4);
        float top = index == 0 ? big : small, bottom = index == count - 1 ? big : small;
        back.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
        back.setColor(k.surface);
        row.setBackground(back);
        TextView name = text(c, key, k.soft, 14, false);
        row.addView(name, new LinearLayout.LayoutParams(dp(c, 92), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(value, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    static LinearLayout valueLine(Context c) {
        LinearLayout line = new LinearLayout(c);
        line.setGravity(Gravity.CENTER_VERTICAL);
        return line;
    }

    static TextView chip(Context c, Colours k, String words) {
        TextView chip = text(c, words, k.soft, 12, false);
        chip.setPadding(dp(c, 8), dp(c, 3), dp(c, 8), dp(c, 3));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(k.surface2);
        shape.setCornerRadius(dp(c, 10));
        chip.setBackground(shape);
        return chip;
    }

    static void details(final Activity activity, final Presents.One one, final boolean own, final Bought changed) {
        final Sheet sheet = new Sheet(activity);
        Colours k = sheet.colours;
        Presents.Kind kind = Presents.kind(one.kind);
        FrameLayout top = hero(activity, one, kind, k, 180, 120);
        if (own) {
            FrameLayout eye = new FrameLayout(activity);
            GradientDrawable round = new GradientDrawable();
            round.setShape(GradientDrawable.OVAL);
            round.setColor(0x4D000000);
            eye.setBackground(round);
            ImageView glyph = new ImageView(activity);
            glyph.setImageDrawable(SettingsGlyph.make(one.hidden ? "visibility_off" : "visibility", 0xFFFFFFFF));
            eye.addView(glyph, new FrameLayout.LayoutParams(dp(activity, 20), dp(activity, 20), Gravity.CENTER));
            FrameLayout.LayoutParams eyeAt = new FrameLayout.LayoutParams(dp(activity, 36), dp(activity, 36), Gravity.TOP | Gravity.END);
            eyeAt.topMargin = dp(activity, 10);
            eyeAt.rightMargin = dp(activity, 10);
            top.addView(eye, eyeAt);
            eye.setOnClickListener(v -> {
                eye.setAlpha(0.6f);
                Presents.hide(one.id, !one.hidden, (answer, trouble) -> {
                    eye.setAlpha(1f);
                    if (answer != null) {
                        sheet.close();
                        Screen.say(one.hidden ? Local.of("Подарок снова виден всем") : Local.of("Подарок скрыт из профиля"));
                        if (changed != null) changed.bought();
                    } else if (Mine.PROVE.equals(trouble)) {
                        sheet.close();
                        ProfileTrack.prove(activity, () -> details(activity, one, own, changed));
                    } else Screen.say(trouble);
                });
            });
            Motion.touch(eye);
        }
        sheet.body.addView(top);
        TextView title = text(activity, kind == null ? one.kind : kind.title, k.ink, 22, true);
        title.setGravity(Gravity.CENTER);
        title.setSingleLine(false);
        sheet.body.addView(title, lp(activity, -1, -2, 0, 10, 0, 0));
        String sub = !one.collectible() ? Local.of("Подарок")
                : (kind != null && kind.total > 0 ? Local.of("Коллекционный подарок") : Local.of("Подарок")) + " · №" + one.shown()
                + (kind != null && kind.total > 0 ? " " + Local.of("из") + " " + kind.total : "");
        TextView subtitle = text(activity, sub, k.soft, 13, false);
        subtitle.setGravity(Gravity.CENTER);
        sheet.body.addView(subtitle, lp(activity, -1, -2, 0, 1, 0, 12));
        final boolean market = one.seller != null && !one.seller.isEmpty() && one.sale > 0;
        if (own) sheet.body.addView(GiftMarket.actions(activity, sheet, one, changed), lp(activity, -1, -2, 0, 0, 0, 12));
        java.util.List<Object[]> rows = new java.util.ArrayList<>();
        if (market && !own) {
            LinearLayout who = valueLine(activity);
            ImageView face = TuneViews.cover(activity, 28, 14, k.surface2);
            if (one.sellerAvatar != null && !one.sellerAvatar.isEmpty()) Covers.into(face, one.sellerAvatar);
            who.addView(face);
            String name = one.sellerName != null && !one.sellerName.isEmpty() ? one.sellerName
                    : one.sellerHandle != null && !one.sellerHandle.isEmpty() ? "@" + one.sellerHandle : Local.of("Профиль");
            who.addView(text(activity, name, k.primary, 15, true), lp(activity, -2, -2, 8, 0, 0, 0));
            who.setOnClickListener(v -> openProfile(activity, one.seller));
            rows.add(new Object[]{Local.of("Продаёт"), who});
        }
        if ((one.fromName == null || one.fromName.isEmpty()) && one.from != null && one.from.equals(Account.id())) {
            one.fromName = Account.profileName();
            one.fromHandle = Account.profileHandle();
            one.fromAvatar = Account.profileAvatar();
        }
        if (one.from == null || one.from.isEmpty()) {
            String origin = "code".equals(one.origin) ? Local.of("Промокод") : "admin".equals(one.origin) ? "KitsuneT" : null;
            if (origin != null) rows.add(new Object[]{Local.of("От"), text(activity, origin, k.ink, 15, true)});
        }
        if (one.anon) {
            LinearLayout who = valueLine(activity);
            ImageView mask = new ImageView(activity);
            mask.setImageDrawable(SettingsGlyph.make("visibility_off", k.soft));
            who.addView(mask, lp(activity, 22, 22, 0, 0, 8, 0));
            who.addView(text(activity, Local.of("Аноним"), k.ink, 15, true));
            rows.add(new Object[]{Local.of("От"), who});
        }
        if (one.from != null && !one.from.isEmpty()) {
            LinearLayout who = valueLine(activity);
            ImageView face = TuneViews.cover(activity, 28, 14, k.surface2);
            if (one.fromAvatar != null && !one.fromAvatar.isEmpty()) Covers.into(face, one.fromAvatar);
            who.addView(face);
            String name = one.fromName != null && !one.fromName.isEmpty() ? one.fromName
                    : one.fromHandle != null && !one.fromHandle.isEmpty() ? "@" + one.fromHandle : Local.of("Профиль");
            who.addView(text(activity, name, k.primary, 15, true), lp(activity, -2, -2, 8, 0, 0, 0));
            who.setOnClickListener(v -> openProfile(activity, one.from));
            rows.add(new Object[]{Local.of("От"), who});
        }
        if (one.caption != null && !one.caption.isEmpty()) {
            TextView words = text(activity, one.caption, k.ink, 15, false);
            words.setSingleLine(false);
            words.setEllipsize(null);
            rows.add(new Object[]{Local.of("Подпись"), words});
        }
        Presents.Look backdrop = Presents.backdrop(one.backdrop), pattern = Presents.pattern(one.pattern);
        if (backdrop != null) {
            LinearLayout line = valueLine(activity);
            View swatch = new View(activity);
            GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{backdrop.top, backdrop.bottom});
            shape.setCornerRadius(dp(activity, 6));
            swatch.setBackground(shape);
            line.addView(swatch, lp(activity, 18, 18, 0, 0, 8, 0));
            line.addView(text(activity, backdrop.name, k.ink, 15, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            line.addView(chip(activity, k, percent(backdrop.chance)));
            rows.add(new Object[]{Local.of("Фон"), line});
        }
        if (pattern != null) {
            LinearLayout line = valueLine(activity);
            ImageView mark = new ImageView(activity);
            mark.setImageDrawable(SettingsGlyph.make(pattern.id, k.primary));
            line.addView(mark, lp(activity, 18, 18, 0, 0, 8, 0));
            line.addView(text(activity, pattern.name, k.ink, 15, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            line.addView(chip(activity, k, percent(pattern.chance)));
            rows.add(new Object[]{Local.of("Узор"), line});
        }
        if (one.value > 0) {
            LinearLayout line = valueLine(activity);
            line.addView(coin(activity, 20));
            line.addView(text(activity, "≈ " + number(one.value), k.ink, 15, true), lp(activity, -2, -2, 6, 0, 0, 0));
            rows.add(new Object[]{Local.of("Цена"), line});
        }
        if (one.sold > 0) {
            LinearLayout line = valueLine(activity);
            line.addView(coin(activity, 20));
            line.addView(text(activity, number(one.sold), k.ink, 15, false), lp(activity, -2, -2, 6, 0, 0, 0));
            rows.add(new Object[]{Local.of("Продан за"), line});
        }
        if (one.owners > 1) rows.add(new Object[]{Local.of("Владельцы"), text(activity, String.valueOf(one.owners), k.ink, 15, false)});
        if (one.got > 0 && !market) rows.add(new Object[]{Local.of("Получен"), text(activity,
                new java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale.getDefault()).format(new java.util.Date(one.got * 1000L)), k.ink, 15, false)});
        LinearLayout table = new LinearLayout(activity);
        table.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < rows.size(); i++) {
            LinearLayout row = tableRow(activity, k, (String) rows.get(i)[0], (View) rows.get(i)[1], i, rows.size());
            LinearLayout.LayoutParams at = lp(activity, -1, -2, 0, i == 0 ? 0 : 2, 0, 0);
            table.addView(row, at);
        }
        sheet.body.addView(table);
        if (own && one.collectible() && (one.backdrop == null || one.backdrop.isEmpty())) {
            final boolean[] busy = {false};
            LinearLayout upgrade = coinButton(activity, Local.of("Улучшить за"), Presents.upgradeCost(), k.primary, k.onPrimary, null);
            upgrade.setOnClickListener(v -> {
                if (busy[0]) return;
                busy[0] = true;
                upgrade.setAlpha(0.6f);
                Presents.upgrade(one.id, (answer, trouble) -> {
                    busy[0] = false;
                    upgrade.setAlpha(1f);
                    if (answer != null) {
                        sheet.close();
                        if (changed != null) changed.bought();
                    } else if (Mine.PROVE.equals(trouble)) {
                        sheet.close();
                        ProfileTrack.prove(activity, () -> details(activity, one, own, changed));
                    } else Screen.say(trouble);
                });
            });
            sheet.body.addView(upgrade, lp(activity, -1, 48, 0, 12, 0, 0));
        }
        if (market && !own) {
            final boolean[] busy = {false};
            final LinearLayout buy = coinButton(activity, Local.of("Купить за"), one.sale, k.primary, k.onPrimary, null);
            buy.setOnClickListener(v -> {
                if (busy[0]) return;
                if (Coins.balance() >= 0 && Coins.balance() < one.sale) {
                    Screen.say(Local.of("Не хватает китсу-коинов"));
                    return;
                }
                busy[0] = true;
                buy.setAlpha(0.6f);
                Presents.purchase(one, (answer, trouble) -> {
                    busy[0] = false;
                    buy.setAlpha(1f);
                    if (answer != null) {
                        sheet.close();
                        Screen.say((kind == null ? one.kind : kind.title) + " №" + one.shown() + " " + Local.of("теперь твой"));
                        if (changed != null) changed.bought();
                    } else if (Mine.PROVE.equals(trouble)) {
                        sheet.close();
                        ProfileTrack.prove(activity, () -> details(activity, one, own, changed));
                    } else Screen.say(trouble);
                });
            });
            sheet.body.addView(buy, lp(activity, -1, 48, 0, 12, 0, 0));
        }
        if (!Goodies.on() && !Version.LITE) {
            LinearLayout note = new LinearLayout(activity);
            note.setGravity(Gravity.CENTER_VERTICAL);
            note.setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 12), dp(activity, 12));
            GradientDrawable noteBack = new GradientDrawable();
            noteBack.setColor(k.tonal);
            noteBack.setCornerRadius(dp(activity, 18));
            note.setBackground(noteBack);
            ImageView gift = new ImageView(activity);
            gift.setImageDrawable(SettingsGlyph.make("redeem", k.onTonal));
            note.addView(gift, lp(activity, 22, 22, 0, 0, 10, 0));
            TextView words = text(activity, Local.of("Подарки и китсу-коины включаются в «Смешнявках». Хочешь такие же? Включи"), k.onTonal, 13, false);
            words.setSingleLine(false);
            note.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView turn = text(activity, Local.of("Включить"), k.onPrimary, 13, true);
            turn.setGravity(Gravity.CENTER);
            turn.setPadding(dp(activity, 14), 0, dp(activity, 14), 0);
            GradientDrawable turnBack = new GradientDrawable();
            turnBack.setColor(k.primary);
            turnBack.setCornerRadius(dp(activity, 17));
            turn.setBackground(turnBack);
            turn.setOnClickListener(v -> {
                Goodies.set(true);
                sheet.close();
                Screen.say(Local.of("Подарки и китсу-коины включены"));
            });
            Motion.touch(turn);
            note.addView(turn, lp(activity, -2, 34, 10, 0, 0, 0));
            sheet.body.addView(note, lp(activity, -1, -2, 0, 10, 0, 0));
        }
        if (own && one.refund > 0) {
            final boolean[] sure = {false};
            long days = Math.max(1, (one.refundLeft + 86399) / 86400);
            final LinearLayout swap = coinButton(activity, Local.of("Обменять на"), one.refund, k.primary, k.onPrimary, null);
            final TextView left = text(activity, " · " + Local.of("ещё") + " " + days + " " + Local.of("дн."), k.onPrimary, 15, true);
            swap.addView(left);
            swap.setOnClickListener(v -> {
                if (!sure[0]) {
                    sure[0] = true;
                    left.setText(" · " + Local.of("нажми ещё раз"));
                    return;
                }
                swap.setAlpha(0.6f);
                Presents.refund(one.id, (answer, trouble) -> {
                    swap.setAlpha(1f);
                    if (answer != null) {
                        sheet.close();
                        Screen.say("+" + coinsCount(answer.optInt("coins")));
                        if (changed != null) changed.bought();
                    } else if (Mine.PROVE.equals(trouble)) {
                        sheet.close();
                        ProfileTrack.prove(activity, () -> details(activity, one, own, changed));
                    } else Screen.say(trouble);
                });
            });
            sheet.body.addView(swap, lp(activity, -1, 48, 0, 12, 0, 0));
        }
        sheet.show();
    }

    static String percent(double chance) {
        return (chance == Math.floor(chance) ? String.valueOf((int) chance) : String.valueOf(chance)).replace('.', ',') + "%";
    }

    static void openProfile(Activity activity, String uid) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("snssdk1233://user/profile/" + uid));
            intent.setPackage(activity.getPackageName());
            activity.startActivity(intent);
        } catch (Throwable error) {
            Diary.note("gift sender profile: " + error);
        }
    }
}
