package cat.narezany.kitsunet;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

import com.bytedance.tux.icon.TuxIconView;

public final class ArtColours {
    private ArtColours() {
    }

    private static boolean[] enter() {
        boolean[] inside = ArtHooks.inside();
        if (inside[0]) return null;
        inside[0] = true;
        return inside;
    }

    private static void leave(boolean[] inside) {
        if (inside != null) inside[0] = false;
    }

    public static void setBackgroundResource(View view, int id) {
        boolean[] inside = enter();
        try { Accent.setBackgroundResource(view, id); } finally { leave(inside); }
    }

    public static Drawable getDrawable(Context context, int id) {
        boolean[] inside = enter();
        try { return Accent.getDrawable(context, id); } finally { leave(inside); }
    }

    public static void setColor(GradientDrawable shape, int colour) {
        boolean[] inside = enter();
        try { Accent.setColor(shape, colour); } finally { leave(inside); }
    }

    public static void setTextColor(TextView view, int colour) {
        boolean[] inside = enter();
        try { Accent.setTextColor(view, colour); } finally { leave(inside); }
    }

    public static void setBackgroundColor(View view, int colour) {
        boolean[] inside = enter();
        try { Accent.setBackgroundColor(view, colour); } finally { leave(inside); }
    }

    public static void setTextColorRes(TextView view, int resource) {
        boolean[] inside = enter();
        try { Accent.setTextColorRes(view, resource); } finally { leave(inside); }
    }

    public static void setTintColorRes(TuxIconView view, int resource) {
        boolean[] inside = enter();
        try { Accent.setTintColorRes(view, resource); } finally { leave(inside); }
    }

    public static void setTintColor(TuxIconView view, int colour) {
        boolean[] inside = enter();
        try { Accent.setTintColor(view, colour); } finally { leave(inside); }
    }
}
