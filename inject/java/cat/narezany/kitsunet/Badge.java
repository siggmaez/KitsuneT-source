package cat.narezany.kitsunet;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.PorterDuff;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ClickableSpan;
import android.text.style.ImageSpan;
import android.util.Base64;
import android.view.MotionEvent;
import android.view.View;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.ss.android.ugc.aweme.profile.model.User;
import com.ss.android.ugc.profile.platform.base.data.UserProfileInfo;

/**
 * A mark after a name, wherever that name is written.
 *
 * There is no screen to patch for this. TikTok writes an account's name in a
 * dozen places -- the profile, every comment, the line under a video -- and
 * every one of them asks the same model the same question. So the answer
 * carries the mark: `getNickname()` comes back with one invisible character on
 * the end, and every one of those places puts it on screen without knowing.
 *
 * Then the text is caught on its way into a TextView and the character is
 * swapped for a picture. Nothing about the layout changes: an ImageSpan takes
 * the place of a character, so the name is measured and wrapped exactly as the
 * app intended.
 *
 * Which badge it is comes from `Badges`, which reads it out of the repository
 * rather than out of this file -- and the character itself says which one,
 * because by the time a view has the text there is nothing left to ask.
 */
public final class Badge {

    private Badge() {}

    /** The colour of the mod's own note, when a badge names none. */
    private static final int MINT = 0xFF8DD1B0;

    private static volatile Drawable note;
    private static volatile boolean noteTried;

    // ------------------------------------------------- where the name lands

    public static String getNickname(User user) {
        if (user == null) return null;
        String name = user.getNickname();
        // the id is asked for inside the guard: this is a landing place for
        // one of TikTok's own calls, and anything thrown here is thrown at
        // TikTok rather than at the mod
        try {
            return marked(name, user.getUid(), false);
        } catch (Throwable ignored) {
            return name;
        }
    }

    /**
     * The name read straight off the account, which is how TikTok Lite reads
     * it: Lite was built with the getter folded away, so there is no call to
     * stand in for and the read itself comes here. The full app still calls
     * the getter and is given back what was there.
     */
    public static String nickname(User user) {
        if (user == null) return null;
        String name = user.nickname;
        if (!Version.LITE) return name;
        try {
            return marked(name, user.getUid(), false);
        } catch (Throwable ignored) {
            return name;
        }
    }

    /** The same name, off the model a loaded profile uses instead. */
    public static String getNickname(UserProfileInfo user) {
        if (user == null) return null;
        String name = user.getNickname();
        try {
            return marked(name, user.getUid(), true);
        } catch (Throwable ignored) {
            return name;
        }
    }

    /**
     * What a name becomes: a word in front of it, and marks after it.
     *
     * Done once and not twice. A profile is built out of the model the feed
     * already had, so by the time the profile's own model is asked for the
     * name it is handing back a name this has already been through -- and
     * marking it again gave everybody two badges and two prefixes.
     */
    private static String marked(String name, String uid, boolean fromProfile) {
        if (name == null || name.length() == 0) return name;
        // with badges off and no plugin listening, a name is somebody else's
        // text and is handed back exactly as it came
        if (!Badges.isEnabled() && !Plugins.anyRunning()) return name;
        try {
            // Cleared first, always. Whatever marks are on the way in are
            // either ones the mod put there a moment ago -- in which case
            // adding them again is what gave everybody two badges -- or ones
            // somebody typed into their own name to wear a badge they were
            // never given. Neither survives; only what the account is owed is
            // put back.
            String own = Plugins.name(uid, strip(name));
            remember(uid, own, fromProfile);
            String marks = Badges.marksFor(uid) + Looks.mark(uid);
            if (marks.length() > 0) return own + '\u2009' + marks;
            return own;
        } catch (Throwable ignored) {
            return name;
        }
    }

    // ------------------------------------------------- a name in a conversation

    /**
     * The names in the inbox and at the head of a conversation.
     *
     * They are not read off `User` at all: a conversation has models of its
     * own, and a badge that showed under every video was missing from the one
     * place people talk to each other. The models differ and what they answer
     * to does not -- a name and an account id -- so they arrive as plain
     * objects and are asked by name.
     */
    public static String getDisplayName(Object contact) {
        return chatName(contact, "getDisplayName");
    }

    public static String getNickName(Object contact) {
        return chatName(contact, "getNickName");
    }

    private static String chatName(Object contact, String method) {
        if (contact == null) return null;
        String name = null;
        try {
            Object said = contact.getClass().getMethod(method).invoke(contact);
            name = said instanceof String ? (String) said : null;
            Object uid = contact.getClass().getMethod("getUid").invoke(contact);
            if (name == null || !(uid instanceof String)) return name;
            String id = (String) uid;
            if (!Ids.uid(id)) return name;
            String shown = marked(name, id, false);
            // the folders of chats know a row by whose it is, and the row shows this name
            ChatFolders.seen(name, id);
            ChatFolders.seen(shown, id);
            return shown;
        } catch (Throwable ignored) {
            // an account whose name could not be dressed still has a name
            return name;
        }
    }

    // ------------------------------------------- the name a profile just read

    /**
     * The one name worth putting back, and only for a moment.
     *
     * A profile writes its name again when it has finished loading, by a road
     * the mod does not stand on, and the mark goes with it. The first attempt
     * at fixing that remembered every name the mod had ever seen and put the
     * mark back on any text that matched one -- which marked the word in a
     * comment, in a bio, anywhere somebody wrote a name that happened to be
     * somebody's. That is not where a badge belongs.
     *
     * So what is kept is one name, the one a profile asked for in the last few
     * seconds, and nothing older. A badge still cannot appear anywhere except
     * where TikTok asked for a nickname -- it only survives the profile
     * finishing its work.
     */
    private static volatile String lastName;
    private static volatile String lastUid;
    private static volatile long lastAt;

    private static final long RECENT = 3000;

    /**
     * Only a profile's own model counts.
     *
     * A name read off `User` is read everywhere -- under every video, beside
     * every comment -- and remembering those is what put a badge on the word
     * somebody typed into a comment. `UserProfileInfo` is asked for a name by
     * one screen and one screen only.
     */
    private static void remember(String uid, String name, boolean fromProfile) {
        if (!fromProfile || uid == null || name == null || name.length() == 0) return;
        try {
            // a gradient is reason enough to remember whose profile this is,
            // badges or not
            if (Badges.marksFor(uid).length() == 0 && Looks.of(uid) == null) {
                return;
            }
            lastName = name;
            lastUid = uid;
            lastAt = android.os.SystemClock.uptimeMillis();
        } catch (Throwable ignored) {
        }
    }

    /** Put the mark back on the profile name that was read a moment ago. */
    public static void rewrite(View root) {
        String name = lastName;
        String uid = lastUid;
        if (root == null || name == null || uid == null) return;
        if (android.os.SystemClock.uptimeMillis() - lastAt > RECENT) return;
        try {
            seen = 0;
            walk(root, 0, name, uid);
        } catch (Throwable ignored) {
        }
    }

    /**
     * How deep to go, and how much to do at once.
     *
     * A profile or the inbox is a fragment inside a pager inside a list inside
     * a coordinator, and twenty levels is not unusual -- fourteen reached a
     * comment sheet and stopped well short of those.
     */
    private static final int DEEP = 40;
    private static final int BUDGET = 4000;

    private static boolean inAList(View view) {
        String name = view.getClass().getName();
        return name.contains("RecyclerView") || name.contains("ListView")
                || name.contains("ViewPager");
    }

    private static int seen;

    private static void walk(View view, int depth, String name, String uid) {
        if (view == null || depth > DEEP || ++seen > BUDGET) return;
        // A list is where the mod has no business rewriting text: a comment,
        // a message, a search result is somebody's words, and a word that
        // happens to be a name is still their word. A profile's own name is
        // not in a list -- it is in the header above one.
        if (inAList(view)) return;
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            CharSequence showing = text.getText();
            if (showing != null && name.contentEquals(showing)) {
                String out = marked(showing.toString(), uid, false);
                if (!out.equals(showing.toString())) setText(text, out);
            }
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            int many = group.getChildCount();
            for (int i = 0; i < many; i++) walk(group.getChildAt(i), depth + 1, name, uid);
        }
    }

    /**
     * Anything being typed, cleared of the characters a badge is made of.
     *
     * A mark is invisible, so one that ends up in a box is one nobody can see
     * to delete: edit a name that has a badge on it and the mark comes with
     * it, and what gets saved is a name with somebody's badge inside it --
     * after which the mod adds its own and there are two. Every box is watched
     * as well as cleared, because text can arrive in one by being pasted.
     */
    private static CharSequence typed(TextView view, CharSequence text) {
        watch(view);
        if (text == null) return text;
        String cleaned = strip(text.toString());
        return cleaned.equals(text.toString()) ? text : cleaned;
    }

    private static void watch(TextView view) {
        if (Boolean.TRUE.equals(view.getTag(WATCHED))) return;
        try {
            view.setTag(WATCHED, Boolean.TRUE);
            view.addTextChangedListener(new android.text.TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int a, int b, int c) {
                }

                @Override
                public void onTextChanged(CharSequence s, int a, int b, int c) {
                }

                @Override
                public void afterTextChanged(android.text.Editable text) {
                    try {
                        for (int i = text.length() - 1; i >= 0; i--) {
                            if (Badges.isPrivate(text.charAt(i))) text.delete(i, i + 1);
                        }
                    } catch (Throwable ignored) {
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    // another key of its own: "Marh" + 1
    private static final int WATCHED = 0x4D61726B;

    /**
     * Every piece of text on its way into a TextView passes here.
     *
     * Which is a great many of them, so the common case is a type check and a
     * scan of a short string, and nothing else.
     */
    public static void setText(TextView view, CharSequence text) {
        long probe = Probe.start();
        Fonts.apply(view);
        if (view instanceof android.widget.EditText) {
            view.setText(typed(view, text));
            return;
        }
        CharSequence out = marked(view, text);
        Probe.stop(Probe.TEXT, probe);
        // asking for it to be kept spannable, because a TextView told to store
        // plain text copies the spans into an immutable SpannedString and the
        // tap has nothing left to find
        if (out != text) {
            view.setText(out, TextView.BufferType.SPANNABLE);
        } else {
            view.setText(out);
        }
    }

    public static void setText(TextView view, CharSequence text, TextView.BufferType type) {
        long probe = Probe.start();
        Fonts.apply(view);
        if (view instanceof android.widget.EditText) {
            view.setText(typed(view, text), type);
            return;
        }
        CharSequence out = marked(view, text);
        Probe.stop(Probe.TEXT, probe);
        view.setText(out, out != text ? TextView.BufferType.SPANNABLE : type);
    }

    public static CharSequence tux(TextView view, CharSequence text) {
        Object[] args = {text, null};
        art(view, args);
        return (CharSequence) args[0];
    }

    static void art(TextView view, Object[] args) {
        if (view == null || args == null || args.length < 2) return;
        if (!(args[0] instanceof CharSequence) && args[0] != null) return;
        CharSequence text = (CharSequence) args[0];
        Fonts.apply(view);
        if (view instanceof android.widget.EditText) {
            args[0] = typed(view, text);
            return;
        }
        CharSequence out = marked(view, text);
        if (out != text) {
            args[0] = out;
            args[1] = TextView.BufferType.SPANNABLE;
        }
    }

    private static CharSequence marked(TextView view, CharSequence text) {
        if (text == null) return text;
        // the people of the share sheet are named here too: the sheet gets the chat folders
        ShareFolders.named(view);

        Looks.clear(view);

        // Every label in the app comes through here, and nearly none of them
        // carries a mark. The marks all live in the private-use area, so one
        // comparison settles most characters before anything is asked.
        boolean any = false;
        for (int i = text.length() - 1; i >= 0 && !any; i--) {
            char c = text.charAt(i);
            if (c < '\uE000' || c > '\uF8FF') continue;
            any = Badges.isMark(c) || Looks.isMark(c);
        }
        if (!any) return text;

        try {
            // Anything that is text, not only a plain String. A profile writes
            // the name once while it loads and again when it is loaded, and
            // the second time it is rich text -- which is why the badge used
            // to appear on the way in and then vanish: the mark was still
            // there, invisible, and nothing turned it into a picture.
            //
            // Walked backwards so that dropping a mark cannot move the ones
            // not yet looked at.
            SpannableStringBuilder out = new SpannableStringBuilder(text);
            boolean drew = false;
            int[] gradient = null;
            String fontId = null;
            fold(view, out);
            for (int i = out.length() - 1; i >= 0; i--) {
                char c = out.charAt(i);
                if (Looks.isMark(c)) {
                    if (gradient == null) gradient = Looks.colours(c);
                    if (fontId == null) fontId = Looks.font(c);
                    out.delete(i, i + 1);
                    continue;
                }
                if (!Badges.isMark(c)) continue;
                if (out.getSpans(i, i + 1, Tap.class).length > 0 || out.getSpans(i, i + 1, Dots.class).length > 0) {
                    drew = true;
                    continue;
                }
                Badges.Badge badge = Badges.byMark(c);
                Drawable picture = badge == null ? null : picture(view, badge);
                if (picture == null) {
                    out.delete(i, i + 1);
                    continue;
                }
                int gap = Math.round(3f * view.getResources().getDisplayMetrics().density);
                out.setSpan(new BadgeSpan(picture, gap), i, i + 1,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new Tap(badge), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                drew = true;
            }
            boolean typed = false;
            if (fontId != null && android.os.Build.VERSION.SDK_INT >= 28) {
                android.graphics.Typeface face = NickFonts.typeface(fontId);
                if (face != null) {
                    int end = out.length();
                    while (end > 0 && (out.charAt(end - 1) == '\u2009' || out.getSpans(end - 1, end, ImageSpan.class).length > 0)) end--;
                    if (end > 0) {
                        out.setSpan(new android.text.style.TypefaceSpan(face), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        float scale = NickFonts.scale(fontId);
                        if (scale != 1f) out.setSpan(new android.text.style.RelativeSizeSpan(scale), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        typed = true;
                    }
                }
            }
            if (gradient != null) Looks.paint(view, gradient, out);
            if (!drew && !typed) return tidy(out.toString());
            if (!drew) return out;
            listen(view);
            return out;
        } catch (Throwable ignored) {
            // a name with a stray invisible character is bad; a name that
            // crashes the screen it is on is worse
            return strip(text.toString());
        }
    }

    /**
     * The name with nothing of the private-use area left in it.
     *
     * Not only the marks this run happens to use: the whole area. A name is
     * text somebody chose, and none of that text has any business being an
     * invisible character that the mod might one day draw as a picture.
     */
    private static String strip(String plain) {
        boolean any = false;
        for (int i = 0; i < plain.length() && !any; i++) {
            any = Badges.isPrivate(plain.charAt(i));
        }
        if (!any) return plain;

        StringBuilder out = new StringBuilder(plain.length());
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            if (!Badges.isPrivate(c)) out.append(c);
        }
        return tidy(out.toString());
    }

    /** No dangling separator, for a name whose marks all went away. */
    private static String tidy(String name) {
        return name.endsWith(" ") || name.endsWith(" ")
                ? name.substring(0, name.length() - 1) : name;
    }

    /** The badge at a size worth looking at, for the window it opens. */
    static final class GiftPicture extends Drawable {
        private final Badges.Badge badge;
        private final Bitmap bitmap;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG);
        private final android.graphics.RectF rect = new android.graphics.RectF();
        private final android.graphics.Rect into = new android.graphics.Rect();

        GiftPicture(Badges.Badge badge, Bitmap bitmap) {
            this.badge = badge;
            this.bitmap = bitmap;
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect b = getBounds();
            float side = Math.min(b.width(), b.height());
            float left = b.left + (b.width() - side) / 2f, top = b.top + (b.height() - side) / 2f;
            rect.set(left, top, left + side, top + side);
            paint.setShader(new android.graphics.RadialGradient(rect.centerX(), rect.top + side * 0.4f, Math.max(1f, side * 0.75f),
                    badge.giftTop, badge.giftBottom, android.graphics.Shader.TileMode.CLAMP));
            float r = side * 0.28f;
            canvas.drawRoundRect(rect, r, r, paint);
            paint.setShader(null);
            if (bitmap != null) {
                float pad = side * 0.1f;
                float bw = bitmap.getWidth(), bh = bitmap.getHeight();
                float fit = Math.min((side - pad * 2) / bw, (side - pad * 2) / bh);
                float dw = bw * fit, dh = bh * fit;
                into.set(Math.round(rect.centerX() - dw / 2), Math.round(rect.centerY() - dh / 2), Math.round(rect.centerX() + dw / 2), Math.round(rect.centerY() + dh / 2));
                canvas.drawBitmap(bitmap, null, into, paint);
            }
        }

        @Override
        public int getIntrinsicWidth() {
            return 96;
        }

        @Override
        public int getIntrinsicHeight() {
            return 96;
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter filter) {
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    static Drawable gift(android.content.Context context, Badges.Badge badge) {
        Bitmap bitmap = badge.image.length() == 0 ? null : Badges.picture(context, badge.image);
        return new GiftPicture(badge, bitmap);
    }

    static Drawable large(View view, Badges.Badge badge) {
        if (badge.gift != null) return gift(view.getContext(), badge);
        try {
            Bitmap bitmap = badge.image.length() == 0
                    ? null : Badges.picture(view.getContext(), badge.image);
            Drawable drawable;
            if (bitmap != null) {
                drawable = new BitmapDrawable(view.getResources(), bitmap);
                if (badge.colour != 0) {
                    drawable.setColorFilter(badge.colour, PorterDuff.Mode.SRC_IN);
                }
            } else {
                Drawable own = note();
                if (own == null) return null;
                drawable = own.getConstantState() == null
                        ? own : own.getConstantState().newDrawable().mutate();
                drawable.setColorFilter(badge.colour != 0 ? badge.colour : MINT,
                        PorterDuff.Mode.SRC_IN);
            }
            return drawable;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Sized to the text it sits in, so it matches whatever draws it. */
    static Drawable pictureFor(android.content.Context context, String id, float size) {
        Badges.Badge badge = Badges.byId(id);
        if (badge == null) return null;
        TextView probe = new TextView(context);
        probe.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size);
        return picture(probe, badge);
    }

    private static Drawable picture(TextView view, Badges.Badge badge) {
        Bitmap bitmap = badge.image.length() == 0
                ? null : Badges.picture(view.getContext(), badge.image);

        Drawable drawable;
        if (badge.gift != null) {
            drawable = new GiftPicture(badge, bitmap);
        } else if (bitmap != null) {
            drawable = new BitmapDrawable(bitmap);
            if (badge.colour != 0) drawable.setColorFilter(badge.colour, PorterDuff.Mode.SRC_IN);
        } else {
            Drawable own = note();
            if (own == null) return null;
            drawable = own.getConstantState() == null
                    ? own : own.getConstantState().newDrawable().mutate();
            drawable.setColorFilter(badge.colour != 0 ? badge.colour : MINT,
                    PorterDuff.Mode.SRC_IN);
        }

        int size = Math.round(view.getTextSize());
        if (size <= 0) size = Math.round(14 * view.getResources().getDisplayMetrics().density);

        // as wide as it is tall only if the drawing is. Trimming a badge to
        // its content leaves a picture of whatever shape that content is --
        // the crown makes the owner's taller than it is wide -- and forcing
        // that into a square stretches it.
        int wide = drawable.getIntrinsicWidth();
        int tall = drawable.getIntrinsicHeight();
        int across = wide > 0 && tall > 0 ? Math.round(size * (float) wide / tall) : size;
        drawable.setBounds(0, 0, Math.max(1, across), size);
        return drawable;
    }

    /** The note that ships with the mod, decoded once. */
    private static Drawable note() {
        Drawable known = note;
        if (known != null) return known;
        if (noteTried) return null;
        noteTried = true;
        try {
            byte[] png = Base64.decode(Emblem.PNG, Base64.DEFAULT);
            Bitmap bitmap = BitmapFactory.decodeByteArray(png, 0, png.length);
            if (bitmap == null) return null;
            known = new BitmapDrawable(crop(bitmap));
            note = known;
            return known;
        } catch (Throwable error) {
            Diary.note("badge: " + error);
            return null;
        }
    }

    // ------------------------------------------------------------- the tap

    private static void fold(TextView view, SpannableStringBuilder out) {
        if (out.getSpans(0, out.length(), Dots.class).length > 0) return;
        java.util.List<Integer> at = new java.util.ArrayList<>();
        java.util.List<Badges.Badge> found = new java.util.ArrayList<>();
        for (int i = 0; i < out.length(); i++) {
            char c = out.charAt(i);
            if (!Badges.isMark(c)) continue;
            Badges.Badge badge = Badges.byMark(c);
            if (badge == null) continue;
            at.add(i);
            found.add(badge);
        }
        if (found.size() < 3) return;
        java.util.List<Badges.Badge> hidden = new java.util.ArrayList<>(found.subList(1, found.size()));
        int size = Math.round(view.getTextSize());
        if (size <= 0) size = Math.round(14 * view.getResources().getDisplayMetrics().density);
        DotsPicture picture = new DotsPicture(hidden);
        picture.setBounds(0, 0, size, size);
        int keep = at.get(1);
        for (int k = at.size() - 1; k >= 2; k--) out.delete(at.get(k), at.get(k) + 1);
        int gap = Math.round(3f * view.getResources().getDisplayMetrics().density);
        out.setSpan(new BadgeSpan(picture, gap), keep, keep + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        out.setSpan(new Dots(hidden), keep, keep + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static final class DotsPicture extends Drawable {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final int[] colours;
        private int alpha = 255;

        DotsPicture(java.util.List<Badges.Badge> hidden) {
            int[] made = new int[Math.max(2, hidden.size())];
            for (int i = 0; i < made.length; i++) {
                Badges.Badge one = hidden.get(Math.min(i, hidden.size() - 1));
                made[i] = one.colour != 0 ? one.colour | 0xFF000000 : MINT;
            }
            colours = made;
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect box = getBounds();
            float side = Math.min(box.width(), box.height()) * 0.86f;
            float left = box.left + (box.width() - side) / 2f, top = box.top + (box.height() - side) / 2f;
            paint.setShader(new android.graphics.LinearGradient(left, top, left + side, top + side, colours, null,
                    android.graphics.Shader.TileMode.CLAMP));
            paint.setAlpha(alpha);
            float r = side * 0.22f, gap = side * 0.5f;
            for (int row = 0; row < 2; row++) for (int col = 0; col < 2; col++)
                canvas.drawCircle(left + side * 0.25f + col * gap, top + side * 0.25f + row * gap, r, paint);
        }

        @Override
        public void setAlpha(int value) {
            alpha = value;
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

    private static final int PAGE = 5;

    private static final class Dots extends ClickableSpan {
        private final java.util.List<Badges.Badge> hidden;

        Dots(java.util.List<Badges.Badge> hidden) {
            this.hidden = hidden;
        }

        @Override
        public void onClick(View widget) {
            final android.content.Context context = widget.getContext();
            final Skin skin = Popup.skinFor(widget);
            final boolean m3 = !Design.frosted();
            final float density = context.getResources().getDisplayMetrics().density;
            final LinearLayout box = new LinearLayout(context);
            box.setOrientation(LinearLayout.VERTICAL);
            final LinearLayout list = m3
                    ? new Expressive.Group(context, Design.m3SurfaceHighest(skin),
                            (Design.m3Primary(skin) & 0xFFFFFF) | 0x22000000)
                    : new LinearLayout(context);
            if (!m3) list.setOrientation(LinearLayout.VERTICAL);
            box.addView(list);
            final int pages = (hidden.size() + PAGE - 1) / PAGE;
            final int[] page = {0};
            final TextView where = new TextView(context);
            final Runnable[] fill = new Runnable[1];
            fill[0] = () -> {
                list.removeAllViews();
                int from = page[0] * PAGE, to = Math.min(hidden.size(), from + PAGE);
                for (int i = from; i < to; i++) {
                    if (!m3 && i > from) {
                        View line = new View(context);
                        line.setBackgroundColor((skin.text & 0xFFFFFF) | 0x1F000000);
                        LinearLayout.LayoutParams thin = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(density)));
                        thin.leftMargin = Math.round(56 * density);
                        list.addView(line, thin);
                    }
                    list.addView(row(context, widget, skin, hidden.get(i), density, m3));
                }
                where.setText((page[0] + 1) + " / " + pages);
            };
            if (pages > 1) {
                LinearLayout bar = new LinearLayout(context);
                bar.setGravity(Gravity.CENTER);
                TextView back = arrow(context, skin, "‹", m3), next = arrow(context, skin, "›", m3);
                where.setTextColor(m3 ? Design.m3OnSurfaceVariant(skin) : skin.muted());
                where.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
                where.setPadding(Math.round(16 * density), 0, Math.round(16 * density), 0);
                back.setOnClickListener(v -> { page[0] = (page[0] + pages - 1) % pages; fill[0].run(); });
                next.setOnClickListener(v -> { page[0] = (page[0] + 1) % pages; fill[0].run(); });
                bar.addView(back);
                bar.addView(where);
                bar.addView(next);
                LinearLayout.LayoutParams barAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                barAt.topMargin = Math.round((m3 ? 12 : 8) * density);
                box.addView(bar, barAt);
            }
            fill[0].run();
            Popup.custom(widget, Local.of("Значки"), Text.CLOSE, box);
        }

        private static TextView arrow(android.content.Context context, Skin skin, String glyph, boolean m3) {
            TextView arrow = new TextView(context);
            arrow.setText(glyph);
            arrow.setTextColor(m3 ? Design.m3OnTonalContainer(skin) : skin.text);
            arrow.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, m3 ? 22 : 28);
            arrow.setGravity(Gravity.CENTER);
            float density = context.getResources().getDisplayMetrics().density;
            if (m3) {
                int s = Math.round(36 * density);
                arrow.setLayoutParams(new LinearLayout.LayoutParams(s, s));
                arrow.setBackground(Expressive.tile(context, Design.m3TonalContainer(skin),
                        (Design.m3Primary(skin) & 0xFFFFFF) | 0x24000000, s / 2f, s / 2f, Math.round(10 * density)));
                Motion.touch(arrow);
            } else {
                arrow.setMinWidth(Math.round(44 * density));
                arrow.setMinHeight(Math.round(40 * density));
            }
            return arrow;
        }

        private static View row(android.content.Context context, View widget, Skin skin, Badges.Badge badge, float density, boolean m3) {
            LinearLayout row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            if (m3) {
                row.setPadding(Math.round(14 * density), Math.round(10 * density), Math.round(14 * density), Math.round(10 * density));
            } else {
                row.setPadding(0, Math.round(8 * density), 0, Math.round(8 * density));
            }
            android.widget.ImageView icon = new android.widget.ImageView(context);
            icon.setImageDrawable(large(widget, badge));
            icon.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams iconAt = new LinearLayout.LayoutParams(Math.round(40 * density), Math.round(40 * density));
            iconAt.rightMargin = Math.round(14 * density);
            row.addView(icon, iconAt);
            LinearLayout words = new LinearLayout(context);
            words.setOrientation(LinearLayout.VERTICAL);
            TextView title = new TextView(context);
            title.setText(badge.title != null && badge.title.length() > 0 ? badge.title : badge.id);
            title.setTextColor(m3 ? Design.m3OnSurface(skin) : skin.text);
            title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15);
            title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            words.addView(title);
            if (badge.text != null && badge.text.length() > 0) {
                TextView text = new TextView(context);
                text.setText(badge.text);
                text.setTextColor(m3 ? Design.m3OnSurfaceVariant(skin) : skin.muted());
                text.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
                words.addView(text);
            }
            row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            return row;
        }

        @Override
        public void updateDrawState(android.text.TextPaint paint) {
        }
    }

    private static final class Tap extends ClickableSpan {
        private final Badges.Badge badge;

        Tap(Badges.Badge badge) {
            this.badge = badge;
        }

        @Override
        public void onClick(View widget) {
            if (Version.TEST || Version.LITE) android.util.Log.i("KitsuneT", "badge: tapped, in " + widget.getContext());
            if (badge.gift != null) {
                android.app.Activity activity = null;
                for (android.content.Context c = widget.getContext(); c != null; c = c instanceof android.content.ContextWrapper ? ((android.content.ContextWrapper) c).getBaseContext() : null) {
                    if (c instanceof android.app.Activity) {
                        activity = (android.app.Activity) c;
                        break;
                    }
                    if (!(c instanceof android.content.ContextWrapper)) break;
                }
                if (activity == null) activity = Watch.here();
                if (activity != null) {
                    final android.app.Activity at = activity;
                    final Presents.One one = Presents.read(badge.gift);
                    final String me = Account.id();
                    Presents.loadKinds(false, () -> GiftSheets.details(at, one, me != null && me.equals(one.owner), null));
                    return;
                }
            }
            String head = badge.title != null && badge.title.length() > 0
                    ? badge.title : "KitsuneT";
            Popup.show(widget.getContext(), head, badge.text, badge.button,
                    large(widget, badge));
        }

        @Override
        public void updateDrawState(android.text.TextPaint paint) {
            // no underline, no colour: the picture is the whole of it
        }
    }

    /**
     * Take the badge's taps, and only the badge's.
     *
     * A movement method is the usual way and it is the wrong one here. By the
     * time TextView consults it, View.onTouchEvent has already run and already
     * decided a click happened -- so tapping the emblem fired both the emblem
     * and whatever the name does. A touch listener runs before all of that: it
     * swallows the press and the release when they land on the emblem, so the
     * view never sees a click, and answers false everywhere else, so the name
     * goes on behaving exactly as it did.
     */
    private static void listen(TextView view) {
        if (Boolean.TRUE.equals(view.getTag(LISTENING))) return;
        try {
            view.setTag(LISTENING, Boolean.TRUE);
            view.setOnTouchListener(new Touch());
        } catch (Throwable ignored) {
        }
    }

    // setTag(int, ...) wants a key that looks like a resource id: "Marg" + 1
    private static final int LISTENING = 0x4D617268;

    private static final class BadgeSpan extends ImageSpan {
        private final int gap;
        float drawnLeft = Float.NaN, drawnRight = Float.NaN;

        BadgeSpan(Drawable drawable, int gap) {
            super(drawable, ImageSpan.ALIGN_BOTTOM);
            this.gap = gap;
        }

        @Override
        public int getSize(android.graphics.Paint paint, CharSequence text, int start, int end,
                           android.graphics.Paint.FontMetricsInt fm) {
            return super.getSize(paint, text, start, end, fm) + gap;
        }

        @Override
        public void draw(android.graphics.Canvas canvas, CharSequence text, int start, int end,
                         float x, int top, int y, int bottom, android.graphics.Paint paint) {
            Drawable d = getDrawable();
            drawnLeft = x + gap;
            drawnRight = drawnLeft + (d != null ? d.getBounds().width() : 0);
            super.draw(canvas, text, start, end, x + gap, top, y, bottom, paint);
        }
    }

    private static final class Touch implements View.OnTouchListener {
        private boolean pressed;

        @Override
        public boolean onTouch(View v, MotionEvent event) {
            int action = event.getAction();
            if (action == MotionEvent.ACTION_DOWN) {
                pressed = span(v, event) != null;
                if (Version.TEST || Version.LITE) android.util.Log.i("KitsuneT", "badge: a touch on a name, on the badge: " + pressed);
                return pressed;
            }
            if (!pressed) return false;
            if (action == MotionEvent.ACTION_UP) {
                pressed = false;
                ClickableSpan tapped = span(v, event);
                if (tapped != null) tapped.onClick(v);
                return true;
            }
            if (action == MotionEvent.ACTION_CANCEL) pressed = false;
            return true;
        }

        private ClickableSpan span(View v, MotionEvent event) {
            try {
                TextView view = (TextView) v;
                CharSequence text = view.getText();
                if (!(text instanceof Spanned)) return null;
                Layout layout = view.getLayout();
                if (layout == null) return null;

                int availW = view.getWidth() - view.getTotalPaddingLeft() - view.getTotalPaddingRight();
                float hOff = 0f;
                if (layout.getWidth() < availW) {
                    int hgrav = android.view.Gravity.getAbsoluteGravity(view.getGravity(), view.getLayoutDirection())
                            & android.view.Gravity.HORIZONTAL_GRAVITY_MASK;
                    if (hgrav == android.view.Gravity.CENTER_HORIZONTAL) hOff = (availW - layout.getWidth()) / 2f;
                    else if (hgrav == android.view.Gravity.RIGHT) hOff = availW - layout.getWidth();
                }
                int availH = view.getHeight() - view.getTotalPaddingTop() - view.getTotalPaddingBottom();
                int vOff = 0;
                if (layout.getHeight() < availH) {
                    int vgrav = view.getGravity() & android.view.Gravity.VERTICAL_GRAVITY_MASK;
                    if (vgrav == android.view.Gravity.CENTER_VERTICAL) vOff = (availH - layout.getHeight()) / 2;
                    else if (vgrav == android.view.Gravity.BOTTOM) vOff = availH - layout.getHeight();
                }

                float x = event.getX() - view.getTotalPaddingLeft() - hOff + view.getScrollX();
                int y = (int) event.getY() - view.getTotalPaddingTop() - vOff + view.getScrollY();
                if (y < 0 || y > layout.getHeight()) return null;
                int line = layout.getLineForVertical(y);

                Spanned spanned = (Spanned) text;
                int start = layout.getLineStart(line), end = layout.getLineEnd(line);
                ClickableSpan[] spans = spanned.getSpans(start, end, ClickableSpan.class);
                float slop = view.getResources().getDisplayMetrics().density * 2.5f;
                ClickableSpan best = null;
                float bestMiss = Float.MAX_VALUE;
                for (ClickableSpan span : spans) {
                    int from = Math.max(start, spanned.getSpanStart(span));
                    int to = Math.min(end, spanned.getSpanEnd(span));
                    if (to <= from) continue;
                    float left, right;
                    BadgeSpan[] drawn = spanned.getSpans(from, to, BadgeSpan.class);
                    if (drawn.length > 0 && !Float.isNaN(drawn[0].drawnLeft) && !Float.isNaN(drawn[0].drawnRight)) {
                        left = drawn[0].drawnLeft;
                        right = drawn[0].drawnRight;
                    } else {
                        float a = layout.getPrimaryHorizontal(from);
                        float b = to >= end ? layout.getLineRight(line) : layout.getPrimaryHorizontal(to);
                        if (to >= end && layout.getEllipsisCount(line) == 0) {
                            ImageSpan[] pictures = spanned.getSpans(from, to, ImageSpan.class);
                            if (pictures.length > 0 && pictures[0].getDrawable() != null)
                                b = a + pictures[0].getDrawable().getBounds().width();
                        }
                        left = Math.min(a, b);
                        right = Math.max(a, b);
                    }
                    float miss = x < left ? left - x : x > right ? x - right : 0f;
                    if (miss <= slop && miss < bestMiss) { best = span; bestMiss = miss; }
                }
                return best;
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    /**
     * Cut away what is fully transparent.
     *
     * An adaptive icon's foreground is drawn small inside a large square,
     * because the launcher masks and moves it. Beside a name none of that
     * applies and the empty margin is just a smaller emblem.
     */
    static Bitmap crop(Bitmap bitmap) {
        int width = bitmap.getWidth(), height = bitmap.getHeight();
        int[] pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);

        int left = width, top = height, right = -1, bottom = -1;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if ((pixels[y * width + x] >>> 24) < 8) continue;
                if (x < left) left = x;
                if (x > right) right = x;
                if (y < top) top = y;
                if (y > bottom) bottom = y;
            }
        }
        if (right < left || bottom < top) return bitmap;
        return Bitmap.createBitmap(bitmap, left, top, right - left + 1, bottom - top + 1);
    }
}
