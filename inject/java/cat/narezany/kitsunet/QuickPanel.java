package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;

final class QuickPanel {
    private QuickPanel() {}

    private static final int TAG = 0x7e0c05a1;
    private static final int TRIES = 12;
    private static final long BETWEEN = 400L;

    static void attach(Activity activity) {
        try {
            if (Version.LITE) return;
            View root = activity.getWindow().getDecorView();
            look(activity, root, 0);
        } catch (Throwable error) {
            Diary.detail("quick panel: " + error);
        }
    }

    private static void look(final Activity activity, final View root, final int attempt) {
        try {
            ViewGroup bar = NavBar.bar(root);
            View home = bar == null || bar.getChildCount() == 0 ? null : bar.getChildAt(0);
            if (home instanceof ViewGroup && home.getVisibility() == View.VISIBLE) {
                if (home.getTag(TAG) == null) {
                    home.setTag(TAG, Boolean.TRUE);
                    home.setOnLongClickListener(v -> { show(activity); return true; });
                }
            } else if (attempt < TRIES) {
                root.postDelayed(() -> look(activity, root, attempt + 1), BETWEEN);
            }
        } catch (Throwable error) {
            Diary.detail("quick panel: " + error);
        }
    }

    static void show(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        Intent intent = new Intent(activity, SettingsActivity.class);
        intent.putExtra("kitsunet_quick", true);
        activity.startActivity(intent);
    }
}
