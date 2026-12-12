package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.lang.ref.WeakReference;

final class MusicTab {
    private MusicTab() {}

    static final String KEY = "music_tab";
    private static final int MARK = 0x7e0c0a30;
    private static WeakReference<ViewGroup> tabRef = new WeakReference<>(null);
    private static WeakReference<ViewGroup> barRef = new WeakReference<>(null);
    private static WeakReference<View> underRef = new WeakReference<>(null);
    private static WeakReference<Activity> owner = new WeakReference<>(null);
    private static WeakReference<MusicPage> pageRef = new WeakReference<>(null);
    private static volatile Boolean enabled;
    private static boolean pressing;
    private static long openedAt;
    private static WeakReference<View> touched;

    static boolean on() {
        if (Version.LITE) return false;
        Boolean known = enabled;
        if (known != null) return known;
        SharedPreferences prefs = prefs();
        boolean value = prefs == null || prefs.getBoolean(KEY, true);
        enabled = value;
        return value;
    }

    static void set(boolean value) {
        enabled = value;
        SharedPreferences prefs = prefs();
        if (prefs != null) prefs.edit().putBoolean(KEY, value).apply();
        if (!value) close();
    }

    private static SharedPreferences prefs() {
        android.content.Context context = Kitsune.context();
        return context == null ? null : context.getSharedPreferences(Kitsune.PREFS, android.content.Context.MODE_PRIVATE);
    }

    static boolean isTab(View view) {
        if (!on() || view == null) return false;
        if (view == tabRef.get()) return true;
        ViewGroup bar = barRef.get();
        if (bar == null || view.getParent() != bar) return false;
        int visible = 0;
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || !(child instanceof ViewGroup)) continue;
            if (child == view) return visible == 1;
            visible++;
        }
        return false;
    }

    static boolean showing() {
        MusicPage page = pageRef.get();
        return page != null && page.isAttachedToWindow() && page.getVisibility() == View.VISIBLE;
    }

    static boolean chosen(View tab) {
        if (showing()) return isTab(tab);
        return tab.isSelected();
    }

    static void attach(final Activity activity) {
        if (!on() || activity == null || !activity.getClass().getName().endsWith(".MainActivity")) return;
        owner = new WeakReference<>(activity);
        look(activity, 0);
    }

    private static void look(final Activity activity, final int attempt) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        View root = activity.getWindow().getDecorView();
        ViewGroup bar = NavBar.bar(root);
        if (bar == null) {
            if (attempt < 20) root.postDelayed(() -> look(activity, attempt + 1), 600);
            return;
        }
        int visible = 0;
        ViewGroup second = null;
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || !(child instanceof ViewGroup)) continue;
            if (visible == 1) second = (ViewGroup) child;
            visible++;
        }
        if (second == null || visible < 4) return;
        barRef = new WeakReference<>(bar);
        tabRef = new WeakReference<>(second);
        dress(second);
        if (second.getTag(MARK) == null) {
            second.setTag(MARK, Boolean.TRUE);
            final ViewGroup tab = second;
            ViewTreeObserver.OnPreDrawListener keep = () -> {
                if (tab == tabRef.get() && on()) dress(tab);
                View under = underRef.get();
                if (showing() && under != null && !under.isSelected() && android.os.SystemClock.uptimeMillis() - openedAt > 1200) tab.post(MusicTab::close);
                return true;
            };
            tab.getViewTreeObserver().addOnPreDrawListener(keep);
        }
    }

    private static final View.OnClickListener CLICK = v -> {
        if (!on()) return;
        if (showing()) {
            MusicPage page = pageRef.get();
            if (page != null) page.top();
        } else open();
    };

    private static void dress(ViewGroup tab) {
        if (tab.getTag(MARK + 1) == null) {
            tab.setTag(MARK + 1, Boolean.TRUE);
            tab.setOnClickListener(CLICK);
            tab.setOnLongClickListener(v -> true);
        }
        TextView name = null;
        ImageView icon = null;
        for (int i = 0; i < tab.getChildCount(); i++) {
            View child = tab.getChildAt(i);
            if (child instanceof TextView && name == null) {
                CharSequence text = ((TextView) child).getText();
                if (text != null && text.length() > 0 && TabCount.of(text) == 0) name = (TextView) child;
            } else if (child instanceof ImageView && icon == null && child.getWidth() > 0 && child.getWidth() > TuneViews.dp(tab.getContext(), 16)) {
                icon = (ImageView) child;
            } else if (child instanceof ViewGroup && icon == null) {
                ViewGroup inner = (ViewGroup) child;
                for (int j = 0; j < inner.getChildCount(); j++) {
                    if (inner.getChildAt(j) instanceof ImageView && inner.getChildAt(j).getWidth() > TuneViews.dp(tab.getContext(), 16)) {
                        icon = (ImageView) inner.getChildAt(j);
                        break;
                    }
                }
            }
        }
        String word = Local.of("Музыка");
        if (name != null && !word.contentEquals(name.getText())) name.setText(word);
        if (icon != null) {
            int ink = name != null ? name.getCurrentTextColor() : 0xFFFFFFFF;
            String glyph = showing() ? "library_music_fill" : "library_music";
            Object had = icon.getTag(MARK);
            String want = glyph + ink;
            if (!want.equals(had) || !(icon.getDrawable() instanceof SettingsGlyph)) {
                icon.setTag(MARK, want);
                icon.setImageDrawable(SettingsGlyph.make(glyph, ink));
            }
        }
        for (int i = 0; i < tab.getChildCount(); i++) {
            View child = tab.getChildAt(i);
            if (child instanceof TextView && child != name && TabCount.of(((TextView) child).getText()) > 0 && child.getVisibility() == View.VISIBLE) child.setVisibility(View.INVISIBLE);
        }
    }

    private static boolean inside(View view, MotionEvent event) {
        if (view == null || !view.isAttachedToWindow()) return false;
        Rect box = new Rect();
        if (!view.getGlobalVisibleRect(box)) return false;
        int[] at = new int[2];
        view.getLocationOnScreen(at);
        float x = event.getRawX(), y = event.getRawY();
        return x >= at[0] && x < at[0] + view.getWidth() && y >= at[1] && y < at[1] + view.getHeight();
    }

    private static boolean covered(View view, MotionEvent event) {
        View child = view;
        android.view.ViewParent parent = view.getParent();
        while (parent instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) parent;
            int index = group.indexOfChild(child);
            for (int i = index + 1; i < group.getChildCount(); i++) {
                if (hits(group.getChildAt(i), event, 0)) return true;
            }
            child = group;
            parent = group.getParent();
        }
        return false;
    }

    private static boolean hits(View view, MotionEvent event, int depth) {
        if (view == null || depth > 12 || view.getVisibility() != View.VISIBLE || view.getAlpha() < 0.05f
                || view.getWidth() == 0 || view.getHeight() == 0 || !inside(view, event)) return false;
        android.graphics.drawable.Drawable back = view.getBackground();
        boolean solid = back != null && !(back instanceof android.graphics.drawable.ColorDrawable
                && android.graphics.Color.alpha(((android.graphics.drawable.ColorDrawable) back).getColor()) < 10);
        if (solid || view.isClickable()) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) if (hits(group.getChildAt(i), event, depth + 1)) return true;
        }
        return false;
    }

    static boolean touch(Activity activity, MotionEvent event) {
        if (!on() || activity != owner.get()) return false;
        ViewGroup tab = tabRef.get();
        ViewGroup bar = barRef.get();
        if (tab == null || bar == null || !bar.isShown()) {
            pressing = false;
            return false;
        }
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (inside(bar, event) && covered(bar, event)) {
                pressing = false;
                touched = null;
                return false;
            }
            pressing = inside(tab, event);
            touched = null;
            if (!pressing && showing() && inside(bar, event)) {
                for (int i = 0; i < bar.getChildCount(); i++) {
                    View other = bar.getChildAt(i);
                    if (other != tab && other.getVisibility() == View.VISIBLE && inside(other, event)) {
                        touched = new WeakReference<>(other);
                        break;
                    }
                }
            }
            return pressing;
        }
        if (!pressing) {
            View other = touched == null ? null : touched.get();
            if (other != null && action == MotionEvent.ACTION_UP) {
                touched = null;
                if (inside(other, event) && other == underRef.get() && showing()) tab.post(MusicTab::close);
            } else if (action == MotionEvent.ACTION_CANCEL) touched = null;
            return false;
        }
        if (action == MotionEvent.ACTION_UP) {
            pressing = false;
            if (inside(tab, event)) click(tab);
        } else if (action == MotionEvent.ACTION_CANCEL) {
            pressing = false;
        }
        return true;
    }

    static void click(View tab) {
        if (isTab(tab)) {
            if (showing()) {
                MusicPage page = pageRef.get();
                if (page != null) page.top();
            } else open();
            return;
        }
        boolean was = showing();
        tab.performClick();
        if (was && tab == underRef.get()) close();
    }

    private static View tabAt(ViewGroup bar, boolean last) {
        View found = null;
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || !(child instanceof ViewGroup)) continue;
            if (!last) return child;
            found = child;
        }
        return found;
    }

    static boolean back(Activity activity, KeyEvent key) {
        if (!showing() || activity != owner.get()) return false;
        MusicPage page = pageRef.get();
        if (key.getAction() == KeyEvent.ACTION_UP && page != null && !page.back()) {
            close();
            ViewGroup bar = barRef.get();
            View home = bar == null ? null : tabAt(bar, false);
            if (home != null && !home.isSelected()) home.performClick();
        }
        return true;
    }

    static void open() {
        Activity activity = owner.get();
        ViewGroup bar = barRef.get();
        if (activity == null || bar == null) return;
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null) return;
        openedAt = android.os.SystemClock.uptimeMillis();
        View under = Account.id() != null ? tabAt(bar, true) : tabRef.get();
        underRef = new WeakReference<>(under);
        if (under != null && !under.isSelected()) {
            try {
                under.performClick();
            } catch (Throwable error) {
                Diary.note("music tab under: " + error);
            }
        }
        MusicPage page = pageRef.get();
        if (page == null || page.getContext() != activity) {
            page = new MusicPage(activity);
            pageRef = new WeakReference<>(page);
        }
        int[] barAt = new int[2], hostAt = new int[2];
        bar.getLocationOnScreen(barAt);
        ViewGroup host = null;
        View branch = null;
        View up = bar;
        while (up.getParent() instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) up.getParent();
            if (parent instanceof FrameLayout && parent.getHeight() >= content.getHeight() * 0.9f
                    && up.getHeight() < content.getHeight() * 0.5f && !(up instanceof MusicPage)) {
                host = parent;
                branch = up;
                break;
            }
            if (parent == content) break;
            up = parent;
        }
        FrameLayout.LayoutParams where = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        if (page.getParent() instanceof ViewGroup) ((ViewGroup) page.getParent()).removeView(page);
        page.setElevation(0);
        page.setTranslationZ(0);
        if (host != null) {
            host.getLocationOnScreen(hostAt);
            page.bottomRoom(Math.max(0, host.getHeight() - (barAt[1] - hostAt[1])));
            int index = host.indexOfChild(branch);
            host.addView(page, Math.max(0, index), where);
            if (branch.getZ() < page.getZ()) branch.setTranslationZ(page.getZ() + 1 - branch.getElevation());
        } else {
            int[] contentAt = new int[2];
            content.getLocationOnScreen(contentAt);
            where.bottomMargin = Math.max(0, content.getHeight() - (barAt[1] - contentAt[1]));
            page.bottomRoom(0);
            content.addView(page, where);
        }
        page.setVisibility(View.VISIBLE);
        page.shown();
        page.postDelayed(TunePlayer::videoLeft, 400);
        bar.invalidate();
        ViewGroup tab = tabRef.get();
        if (tab != null) dress(tab);
    }

    private static void raiseBar(ViewGroup bar, ViewGroup content) {
        View up = bar;
        while (up.getParent() instanceof View && up.getParent() != content) up = (View) up.getParent();
        if (up.getParent() == content && up != pageRef.get()) {
            float z = 0;
            MusicPage page = pageRef.get();
            if (page != null) z = page.getZ();
            if (up.getZ() <= z) up.setTranslationZ(z + 1 - up.getElevation());
        }
    }

    static void close() {
        MusicPage page = pageRef.get();
        if (page == null || page.getVisibility() != View.VISIBLE) return;
        page.setVisibility(View.GONE);
        if (page.getParent() instanceof ViewGroup) ((ViewGroup) page.getParent()).removeView(page);
        ViewGroup bar = barRef.get();
        if (bar != null) bar.invalidate();
        ViewGroup tab = tabRef.get();
        if (tab != null) dress(tab);
    }
}
