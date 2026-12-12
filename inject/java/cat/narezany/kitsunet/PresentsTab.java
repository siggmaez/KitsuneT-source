package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

final class PresentsTab {
    private PresentsTab() {}

    private static final String KEY = "presents_tab";
    static final int PAGE_ID = 9900;
    private static int holderId = -1;

    static boolean on() {
        return Goodies.on();
    }

    static void set(boolean value) {
        Context context = Kitsune.context();
        if (context != null) context.getSharedPreferences(Kitsune.PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply();
    }

    static boolean touch(Activity activity, MotionEvent event) {
        return false;
    }

    private static View find(View root, View near) {
        View up = near;
        while (up != null) {
            View found = up.findViewById(holderId);
            if (found != null && found.isShown()) return found;
            up = up.getParent() instanceof View ? (View) up.getParent() : null;
        }
        return root.findViewById(holderId);
    }

    private static Field field(Object owner, String name) {
        for (Class<?> k = owner.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
            }
        }
        return null;
    }

    private static Method method(Object owner, String name, Class<?>... types) {
        for (Class<?> k = owner.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
            try {
                Method m = k.getDeclaredMethod(name, types);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static final int FITTING = 0x7e0c0f21;

    private static void fit(final ViewGroup holder, final ViewGroup strip) {
        if (strip.getTag(FITTING) == null) {
            strip.setTag(FITTING, Boolean.TRUE);
            strip.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> v.post(() -> share(holder, strip)));
        }
        strip.post(() -> share(holder, strip));
    }

    private static void share(ViewGroup holder, ViewGroup strip) {
        int count = strip.getChildCount();
        int room = holder.getWidth() - holder.getPaddingLeft() - holder.getPaddingRight();
        if (count < 2 || room <= 0) return;
        View last = strip.getChildAt(count - 1);
        int narrow = Integer.MAX_VALUE, wide = 0;
        for (int i = 0; i < count; i++) {
            int w = strip.getChildAt(i).getWidth();
            narrow = Math.min(narrow, w);
            wide = Math.max(wide, w);
        }
        if (wide - narrow <= 2 && last.getRight() <= room + 1 && strip.getWidth() <= room + 1) return;
        int each = room / count;
        for (int i = 0; i < count; i++) {
            View tab = strip.getChildAt(i);
            ViewGroup.LayoutParams params = tab.getLayoutParams();
            if (params == null) continue;
            params.width = each;
            if (params instanceof android.widget.LinearLayout.LayoutParams) ((android.widget.LinearLayout.LayoutParams) params).weight = 0f;
            tab.setLayoutParams(params);
        }
        strip.requestLayout();
    }

    static void attach(View block, final String uid, final int ink) {
        if (!on() || uid == null || uid.isEmpty()) return;
        try {
            View root = block.getRootView();
            if (holderId == -1) holderId = root.getResources().getIdentifier("zmq", "id", root.getContext().getPackageName());
            if (holderId == 0) return;
            View found = find(root, block);
            if (!(found instanceof ViewGroup)) return;
            ViewGroup holder = (ViewGroup) found;
            if (holder.getChildCount() != 1 || !(holder.getChildAt(0) instanceof ViewGroup)) return;
            ViewGroup strip = (ViewGroup) holder.getChildAt(0);
            Field pagerField = field(holder, "viewPager");
            if (pagerField == null) return;
            Object pager = pagerField.get(holder);
            if (pager == null) return;
            Object adapter = pager.getClass().getMethod("getAdapter").invoke(pager);
            if (adapter == null) return;
            List<Object> fragments = null, ids = null;
            Field fragmentsField = null, idsField = null;
            for (Class<?> k = adapter.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
                for (Field f : k.getDeclaredFields()) {
                    if (!List.class.isAssignableFrom(f.getType())) continue;
                    f.setAccessible(true);
                    Object value = f.get(adapter);
                    if (!(value instanceof List) || ((List<?>) value).isEmpty()) continue;
                    Object first = ((List<?>) value).get(0);
                    if (first instanceof androidx.fragment.app.Fragment && fragments == null) {
                        fragments = (List<Object>) value;
                        fragmentsField = f;
                    } else if (first instanceof Integer && ids == null) {
                        ids = (List<Object>) value;
                        idsField = f;
                    }
                }
            }
            if (fragments == null || ids == null || fragments.size() != ids.size()) return;
            int at = -1;
            for (int i = 0; i < fragments.size(); i++) if (fragments.get(i) instanceof GiftsFragment) at = i;
            if (at < 0) {
                GiftsFragment page = new GiftsFragment();
                page.uid = uid;
                try {
                    fragments.add(page);
                    ids.add(PAGE_ID);
                } catch (UnsupportedOperationException fixed) {
                    List<Object> f2 = new java.util.ArrayList<>(fragments), i2 = new java.util.ArrayList<>(ids);
                    f2.add(page);
                    i2.add(PAGE_ID);
                    fragmentsField.set(adapter, f2);
                    idsField.set(adapter, i2);
                    fragments = f2;
                }
                at = fragments.size() - 1;
                List<Object> owners = new java.util.ArrayList<>();
                owners.add(adapter);
                for (Class<?> k = pager.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
                    for (Field f : k.getDeclaredFields()) {
                        if (f.getType().isPrimitive() || !f.getType().isAssignableFrom(adapter.getClass()) && !"androidx.viewpager.widget.PagerAdapter".equals(f.getType().getName())) continue;
                        if (f.getType() == Object.class) continue;
                        f.setAccessible(true);
                        Object value = f.get(pager);
                        if (value != null && !owners.contains(value)) owners.add(value);
                    }
                }
                for (Object owner : owners) {
                    Field observer = field(owner, "mViewPagerObserver");
                    Object watcher = observer == null ? null : observer.get(owner);
                    if (watcher instanceof android.database.DataSetObserver) ((android.database.DataSetObserver) watcher).onChanged();
                }
            } else ((GiftsFragment) fragments.get(at)).uid = uid;
            Field tabsField = field(holder, "tabs");
            List<?> tabs = tabsField == null ? null : (List<?>) tabsField.get(holder);
            if (tabs == null) return;
            Object tab;
            if (tabs.size() <= at) {
                tab = holder.getClass().getMethod("newTab").invoke(holder);
                Method add = method(holder, "addTab", tab.getClass(), boolean.class);
                if (add == null) return;
                add.invoke(holder, tab, false);
                tabs = (List<?>) tabsField.get(holder);
                if (tabs.size() <= at) return;
            }
            tab = tabs.get(at);
            fit(holder, strip);
            View custom = null;
            for (Field f : tab.getClass().getFields()) {
                if (f.getType() == View.class) custom = (View) f.get(tab);
            }
            if (!(custom instanceof Icon)) {
                Icon icon = new Icon(holder.getContext(), strip, ink);
                for (Method m : tab.getClass().getMethods()) {
                    if (m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == View.class && m.getReturnType() == void.class) {
                        m.invoke(tab, icon);
                        break;
                    }
                }
            } else ((Icon) custom).refresh();
        } catch (Throwable error) {
            Diary.note("presents tab: " + (error.getCause() != null ? error.getCause() : error));
        }
    }

    private static int sample(View view) {
        try {
            if (view.getWidth() <= 0 || view.getHeight() <= 0) return 0;
            Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            view.draw(new Canvas(bitmap));
            int best = 0, bestAlpha = 0;
            for (int y = 0; y < bitmap.getHeight(); y += 2) for (int x = 0; x < bitmap.getWidth(); x += 2) {
                int c = bitmap.getPixel(x, y);
                int a = c >>> 24;
                if (a > bestAlpha) {
                    bestAlpha = a;
                    best = c;
                }
            }
            bitmap.recycle();
            return best;
        } catch (Throwable error) {
            return 0;
        }
    }

    private static ImageView iconIn(View view) {
        if (view instanceof ImageView) return (ImageView) view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                ImageView found = iconIn(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    static final class Icon extends ImageView {
        private final ViewGroup strip;
        private final int ink;
        private int calm, bright;

        Icon(Context context, ViewGroup strip, int ink) {
            super(context);
            this.strip = strip;
            this.ink = ink;
            int side = TuneParts.dp(context, 24);
            setLayoutParams(new LinearLayout.LayoutParams(side, side));
            refresh();
        }

        void refresh() {
            if (calm == 0 || bright == 0) {
                for (int i = 0; i < strip.getChildCount(); i++) {
                    View tab = strip.getChildAt(i);
                    ImageView image = iconIn(tab);
                    if (image == null || image == this) continue;
                    int colour = sample(image);
                    if (colour == 0) continue;
                    if (tab.isSelected() && bright == 0) bright = colour | 0xFF000000;
                    else if (!tab.isSelected() && calm == 0) calm = colour;
                }
            }
            boolean on = isSelected();
            int colour = on ? (bright != 0 ? bright : ink | 0xFF000000) : (calm != 0 ? calm : (ink & 0xFFFFFF) | 0x80000000);
            setImageDrawable(SettingsGlyph.make(on ? "redeem_fill" : "redeem", colour));
        }

        @Override
        public void setSelected(boolean selected) {
            boolean changed = selected != isSelected();
            super.setSelected(selected);
            if (changed) refresh();
        }
    }

    static final class Page extends FrameLayout {
        private final Activity activity;
        private final String uid;
        private final boolean own, dark;
        private final int ground, ink, soft, primary, surface, tonal, onTonal;
        private final LinearLayout list;
        ScrollView scroller;

        void top() {
            if (scroller != null) scroller.smoothScrollTo(0, 0);
        }

        Page(Activity activity, String uid, View anchor) {
            super(activity);
            this.activity = activity;
            this.uid = uid == null ? "" : uid;
            own = this.uid.equals(Account.id());
            int under = Md3.behind(anchor);
            Skin skin = Skin.onPage(activity, under);
            dark = skin.dark();
            ground = under | 0xFF000000;
            ink = dark ? 0xFFF2F2F2 : 0xFF151515;
            soft = dark ? 0xFFA9A9A9 : 0xFF606060;
            primary = Design.m3Primary(skin);
            surface = dark ? 0xFF1E1E1F : 0xFFF0F0F2;
            tonal = Design.m3TonalContainer(skin);
            onTonal = Design.m3OnTonalContainer(skin);
            setBackgroundColor(ground);
            setClickable(true);
            ScrollView scroll = new ScrollView(activity);
            scroller = scroll;
            scroll.setVerticalScrollBarEnabled(false);
            scroll.setNestedScrollingEnabled(true);
            scroll.setOverScrollMode(OVER_SCROLL_NEVER);
            list = new LinearLayout(activity);
            list.setOrientation(LinearLayout.VERTICAL);
            list.setPadding(dp(10), dp(10), dp(10), dp(96));
            scroll.addView(list, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addView(scroll, TuneViews.fill());
            load(false);
        }

        private int dp(float v) {
            return TuneParts.dp(activity, v);
        }

        private LinearLayout.LayoutParams lp(int w, int h, int l, int t, int r, int b) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w == -1 ? ViewGroup.LayoutParams.MATCH_PARENT : w == -2 ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(w),
                    h == -1 ? ViewGroup.LayoutParams.MATCH_PARENT : h == -2 ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(h));
            p.setMargins(dp(l), dp(t), dp(r), dp(b));
            return p;
        }

        void load(boolean force) {
            list.removeAllViews();
            TuneParts.Spinner spinner = new TuneParts.Spinner(activity);
            spinner.colour(primary);
            LinearLayout.LayoutParams at = lp(44, 44, 0, 32, 0, 0);
            at.gravity = Gravity.CENTER_HORIZONTAL;
            list.addView(spinner, at);
            Presents.load(uid, force, (presents, trouble) -> {
                if (!isAttachedToWindow()) return;
                fill(presents, trouble);
            });
        }

        private void fill(List<Presents.One> presents, String trouble) {
            list.removeAllViews();
            int count = presents == null ? 0 : presents.size();
            LinearLayout head = new LinearLayout(activity);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.addView(TuneViews.text(activity, count > 0 ? GiftSheets.presentsCount(count) : Local.of("Подарки"), soft, 14, true));
            int worth = Presents.total(uid);
            if (count > 0 && worth > 0) {
                LinearLayout chip = new LinearLayout(activity);
                chip.setGravity(Gravity.CENTER_VERTICAL);
                chip.setPadding(dp(8), dp(4), dp(10), dp(4));
                GradientDrawable shape = new GradientDrawable();
                shape.setColor(surface);
                shape.setCornerRadius(dp(12));
                chip.setBackground(shape);
                chip.addView(GiftSheets.coin(activity, 16));
                chip.addView(TuneViews.text(activity, "≈ " + GiftSheets.number(worth), ink, 13, true), lp(-2, -2, 5, 0, 0, 0));
                head.addView(chip, lp(-2, -2, 8, 0, 0, 0));
            }
            head.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1f));
            if (Account.id() != null) {
                head.addView(TuneViews.pill(activity, own ? Local.of("Магазин") : Local.of("Подарить"), own ? "storefront" : "redeem",
                        onTonal, tonal, v -> GiftSheets.shop(activity, own ? null : uid, () -> load(true))));
            }
            list.addView(head, lp(-1, -2, 4, 0, 4, 10));
            if (trouble != null) {
                note(trouble);
                return;
            }
            if (count == 0) {
                note(own ? Local.of("Подарков пока нет. Их покупают за китсу-коины, дарят друзья или дают промокоды") : Local.of("Подарков пока нет. Подари первый!"));
                return;
            }
            LinearLayout row = null;
            for (int i = 0; i < count; i++) {
                if (i % 3 == 0) {
                    row = new LinearLayout(activity);
                    list.addView(row, lp(-1, -2, 0, 0, 0, 8));
                }
                View card = card(presents.get(i), false);
                LinearLayout.LayoutParams cardAt = new LinearLayout.LayoutParams(0, dp(160), 1f);
                cardAt.leftMargin = i % 3 == 0 ? 0 : dp(4);
                cardAt.rightMargin = i % 3 == 2 ? 0 : dp(4);
                row.addView(card, cardAt);
            }
            int rest = (3 - count % 3) % 3;
            for (int i = 0; i < rest; i++) row.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1f));
        }

        private View marker(String glyph) {
            FrameLayout round = new FrameLayout(activity);
            GradientDrawable shape = new GradientDrawable();
            shape.setShape(GradientDrawable.OVAL);
            shape.setColor(0x59000000);
            round.setBackground(shape);
            ImageView icon = new ImageView(activity);
            icon.setImageDrawable(SettingsGlyph.make(glyph, 0xFFFFFFFF));
            round.addView(icon, new FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER));
            return round;
        }

        private FrameLayout.LayoutParams corner(int leftDp, int gravity) {
            FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(dp(24), dp(24), gravity);
            at.topMargin = dp(8);
            at.leftMargin = dp(leftDp);
            return at;
        }

        private void note(String words) {
            TextView line = TuneViews.text(activity, words, soft, 15, false);
            line.setSingleLine(false);
            line.setGravity(Gravity.CENTER);
            list.addView(line, lp(-1, -2, 16, 24, 16, 24));
        }

        private View card(final Presents.One one, boolean big) {
            Presents.Kind kind = Presents.kind(one.kind);
            FrameLayout card = new FrameLayout(activity);
            card.setBackground(new Art(one, kind, surface, primary, big));
            LinearLayout words = new LinearLayout(activity);
            words.setOrientation(LinearLayout.VERTICAL);
            words.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView picture = new ImageView(activity);
            picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (kind != null && kind.picture() != null) Covers.into(picture, kind.picture());
            else picture.setImageDrawable(SettingsGlyph.make("redeem_fill", primary));
            int side = dp(big ? 150 : 72);
            words.addView(picture, new LinearLayout.LayoutParams(side, side));
            boolean upgraded = one.backdrop != null && !one.backdrop.isEmpty();
            int text = upgraded ? 0xFFFFFFFF : ink;
            if (!big) {
                TextView name = TuneViews.text(activity, kind == null ? one.kind : kind.title, text, 13, true);
                name.setGravity(Gravity.CENTER);
                name.setSingleLine(false);
                name.setMaxLines(2);
                name.setLineSpacing(0, 0.92f);
                words.addView(name, lp(-1, -2, 4, 6, 4, 0));
                TextView number = TuneViews.text(activity, one.collectible() ? "№" + one.shown() : "", upgraded ? 0xCCFFFFFF : soft, 12, false);
                number.setGravity(Gravity.CENTER);
                if (one.collectible()) words.addView(number, lp(-1, -2, 0, 0, 0, 0));
                if (one.sale > 0) {
                    LinearLayout tag = new LinearLayout(activity);
                    tag.setGravity(Gravity.CENTER_VERTICAL);
                    tag.setPadding(dp(4), dp(2), dp(7), dp(2));
                    GradientDrawable shape = new GradientDrawable();
                    shape.setColor(0x66000000);
                    shape.setCornerRadius(dp(10));
                    tag.setBackground(shape);
                    tag.addView(GiftSheets.coin(activity, 13));
                    tag.addView(TuneViews.text(activity, GiftSheets.number(one.sale), 0xFFFFFFFF, 11, true), lp(-2, -2, 3, 0, 0, 0));
                    LinearLayout.LayoutParams tagAt = lp(-2, -2, 0, 4, 0, 0);
                    tagAt.gravity = Gravity.CENTER_HORIZONTAL;
                    words.addView(tag, tagAt);
                }
            }
            card.addView(words, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            if (!big) {
                int left = 8;
                if (one.pinned) {
                    card.addView(marker("push_pin"), corner(left, Gravity.TOP | Gravity.START));
                    left += 28;
                }
                if (one.worn) {
                    card.addView(marker("badge"), corner(left, Gravity.TOP | Gravity.START));
                    left += 28;
                }
                if (one.hidden) card.addView(marker("visibility_off"), corner(left, Gravity.TOP | Gravity.START));
                String avatar = one.fromAvatar;
                if ((avatar == null || avatar.isEmpty()) && one.from != null && one.from.equals(Account.id())) avatar = Account.profileAvatar();
                if (one.anon || (one.from != null && !one.from.isEmpty())) {
                    ImageView face = TuneViews.cover(activity, 22, 11, 0x59000000);
                    if (one.anon) {
                        face.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                        face.setPadding(dp(4), dp(4), dp(4), dp(4));
                        face.setImageDrawable(SettingsGlyph.make("visibility_off", 0xFFFFFFFF));
                    } else if (avatar != null && !avatar.isEmpty()) Covers.into(face, avatar);
                    else {
                        face.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                        face.setImageDrawable(SettingsGlyph.make("account_circle", 0xFFFFFFFF));
                    }
                    GradientDrawable ring = new GradientDrawable();
                    ring.setShape(GradientDrawable.OVAL);
                    ring.setStroke(dp(1.5f), 0xCCFFFFFF);
                    face.setForeground(ring);
                    FrameLayout.LayoutParams faceAt = new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.TOP | Gravity.END);
                    faceAt.topMargin = dp(9);
                    faceAt.rightMargin = dp(9);
                    card.addView(face, faceAt);
                }
                card.setOnClickListener(v -> GiftSheets.details(activity, one, own, () -> load(true)));
                Motion.touch(card);
            }
            return card;
        }

    }

    static final class Art extends Drawable {
        private final Presents.One one;
        private final Presents.Kind kind;
        private final int surface, primary;
        private final boolean big;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        Art(Presents.One one, Presents.Kind kind, int surface, int primary, boolean big) {
            this.one = one;
            this.kind = kind;
            this.surface = surface;
            this.primary = primary;
            this.big = big;
        }

        @Override
        public void draw(Canvas canvas) {
            android.graphics.Rect b = getBounds();
            rect.set(b);
            float r = Math.min(b.width(), b.height()) * (big ? 0.12f : 0.14f);
            Presents.Look backdrop = Presents.backdrop(one.backdrop);
            int tint = kind != null && kind.colour != null && kind.colour.matches("[0-9A-Fa-f]{6}") ? 0xFF000000 | Integer.parseInt(kind.colour, 16) : primary;
            if (backdrop != null) {
                paint.setShader(new android.graphics.RadialGradient(b.exactCenterX(), b.exactCenterY() - b.height() * 0.1f, Math.max(1f, Math.max(b.width(), b.height()) * 0.75f),
                        backdrop.top, backdrop.bottom, Shader.TileMode.CLAMP));
            } else {
                paint.setShader(new LinearGradient(0, b.top, 0, Math.max(b.top + 1, b.bottom), Expressive.mix(surface, tint, 0.22f), surface, Shader.TileMode.CLAMP));
            }
            canvas.drawRoundRect(rect, r, r, paint);
            paint.setShader(null);
            Presents.Look pattern = Presents.pattern(one.pattern);
            if (pattern != null) {
                Drawable mark = SettingsGlyph.make(pattern.id, 0xFFFFFFFF);
                if (mark != null) {
                    float cx = b.exactCenterX(), cy = b.exactCenterY() - b.height() * 0.06f;
                    float unit = Math.min(b.width(), b.height());
                    int[] rings = {6, 10};
                    float[] radius = {unit * 0.34f, unit * 0.47f};
                    float[] size = {unit * 0.09f, unit * 0.07f};
                    for (int ring = 0; ring < rings.length; ring++) {
                        for (int i = 0; i < rings[ring]; i++) {
                            double angle = 2 * Math.PI * i / rings[ring] + ring * 0.3;
                            float x = cx + (float) Math.cos(angle) * radius[ring], y = cy + (float) Math.sin(angle) * radius[ring];
                            int half = Math.round(size[ring] / 2);
                            mark.setBounds(Math.round(x) - half, Math.round(y) - half, Math.round(x) + half, Math.round(y) + half);
                            mark.setAlpha(ring == 0 ? 70 : 40);
                            mark.draw(canvas);
                        }
                    }
                }
            }
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter filter) {
            paint.setColorFilter(filter);
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }
}
