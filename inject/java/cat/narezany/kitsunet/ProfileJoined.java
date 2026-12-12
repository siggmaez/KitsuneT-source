package cat.narezany.kitsunet;

import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class ProfileJoined {
    private ProfileJoined() {}

    private static final int TAG = 0x7e0c0341;

    static long since(String uid) {
        if (uid == null || uid.isEmpty() || uid.length() > 20) return 0;
        try {
            long seconds = Long.parseUnsignedLong(uid) >>> 32;
            long ms = seconds * 1000L;
            if (ms < 1388534400000L || ms > System.currentTimeMillis() + 86400000L) return 0;
            return ms;
        } catch (NumberFormatException error) {
            return 0;
        }
    }

    static String words(long ms) {
        String language = Locale.getDefault().getLanguage();
        String date = new SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(new Date(ms));
        if ("ru".equals(language) || "be".equals(language)) return "В TikTok с " + date;
        if ("uk".equals(language)) return "У TikTok з " + date;
        return "On TikTok since " + date;
    }

    static void show(LinearLayout block, String uid, int ink) {
        View had = null;
        for (int i = 0; i < block.getChildCount(); i++) if (block.getChildAt(i).getTag(TAG) != null) had = block.getChildAt(i);
        long ms = since(uid);
        if (ms == 0) {
            if (had != null) block.removeView(had);
            return;
        }
        String text = words(ms);
        int colour = (ink & 0xFFFFFF) | 0x99000000;
        if (had instanceof TextView) {
            TextView line = (TextView) had;
            if (!text.contentEquals(line.getText())) line.setText(text);
            if (line.getCurrentTextColor() != colour) line.setTextColor(colour);
            int at = block.indexOfChild(had), last = block.getChildCount() - 1;
            if (at != last && !(at == last - 1 && ProfileTrack.pill(block.getChildAt(last)))) {
                block.removeView(had);
                block.addView(had);
            }
            return;
        }
        TextView line = new TextView(block.getContext());
        line.setTag(TAG, uid);
        line.setText(text);
        line.setTextColor(colour);
        line.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        line.setSingleLine(true);
        Fonts.apply(line);
        float d = block.getResources().getDisplayMetrics().density;
        LinearLayout.LayoutParams where = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        where.setMargins(Math.round(16 * d), Math.round(6 * d), Math.round(16 * d), Math.round(4 * d));
        block.addView(line, where);
    }
}
