package cat.narezany.kitsunet;
// Из LotusTok (автор pikmis / @saintcursed, GPL-форк KitsuneT): палитра Material 3 и формы, нужные MD3-чату.

import android.graphics.Outline;
import android.graphics.Path;
import android.view.View;
import android.view.ViewOutlineProvider;

/** The Material 3 roles of a page and the shapes the MD3 chat cuts things to (the part of LotusTok's ProfileM3 it uses). */
final class ProfileM3 {
    private ProfileM3() {}

    static final class Roles {
        int ground, ink, primary, onPrimary, container, high, secondary, onSecondary, variant, outline;
        int tertiaryContainer, error, primaryContainer;
        boolean dark;
    }

    static Roles roles(View view) {
        return rolesFor(Md3.behind(view) | 0xFF000000);
    }

    static Roles rolesFor(int ground) {
        Roles r = new Roles();
        r.ground = ground | 0xFF000000;
        r.dark = NavBar.bright(r.ground) < 0.5f;
        r.ink = Design.m3OnSurface(r.dark);
        r.primary = Design.m3Primary(r.dark);
        r.onPrimary = Design.m3OnPrimary(r.dark);
        r.container = Design.m3SurfaceContainer(r.dark);
        r.high = Design.m3SurfaceHigh(r.dark);
        r.secondary = Design.m3TonalContainer(r.dark);
        r.primaryContainer = Design.m3PrimaryContainer(r.dark);
        r.onSecondary = Design.m3OnTonalContainer(r.dark);
        r.variant = Design.m3OnSurfaceVariant(r.dark);
        r.outline = Design.m3OutlineVariant(r.dark);
        r.tertiaryContainer = Design.m3TertiaryContainer(r.dark);
        r.error = Design.m3Error(r.dark);
        return r;
    }

    static ViewOutlineProvider polar(final int waves, final double depth, final double turn) {
        return new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                int w = view.getWidth(), h = view.getHeight();
                if (w <= 0 || h <= 0) return;
                Path path = polarPath(waves, depth, turn, w, h);
                if (android.os.Build.VERSION.SDK_INT >= 30) outline.setPath(path);
                else outline.setOval(0, 0, w, h);
            }
        };
    }

    static Path polarPath(int waves, double depth, double turn, int w, int h) {
        Path path = new Path();
        for (int i = 0; i <= 240; i++) {
            double t = i * 2 * Math.PI / 240;
            double r = 0.5 * (1 + depth * Math.cos(waves * (t + turn))) / (1 + depth);
            float x = (float) (w * (0.5 + r * Math.cos(t))), y = (float) (h * (0.5 + r * Math.sin(t)));
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();
        return path;
    }

    static final ViewOutlineProvider AVATAR = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            int w = view.getWidth(), h = view.getHeight();
            if (w <= 0 || h <= 0) return;
            android.graphics.Matrix fit = new android.graphics.Matrix();
            fit.setScale(w / 2f, h / 2f);
            fit.postTranslate(w / 2f, h / 2f);
            Path path = new Path();
            AvatarShape.chosenUnit().transform(fit, path);
            if (android.os.Build.VERSION.SDK_INT >= 30) outline.setPath(path);
            else outline.setOval(0, 0, w, h);
        }
    };

    private static final int SHAPE_OF = 0x7e0c033e;

    static void avatarShape(View photo) {
        if (photo.getOutlineProvider() != AVATAR) {
            photo.setOutlineProvider(AVATAR);
            photo.setClipToOutline(true);
        }
        String now = AvatarShape.chosen();
        if (!now.equals(photo.getTag(SHAPE_OF))) {
            photo.setTag(SHAPE_OF, now);
            photo.invalidateOutline();
        }
    }

    static final ViewOutlineProvider SUNNY = polar(8, 0.045, 0);
}
