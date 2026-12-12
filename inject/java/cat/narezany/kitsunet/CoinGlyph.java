package cat.narezany.kitsunet;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.Base64;

final class CoinGlyph extends Drawable {
    /** The fox of the app's icon, in this glyph's 108-unit box: the head with its crown as one outline, the eyes and nose as holes. */
    private static final String NOTE = "M31.32,24.07 L43.50,37.51 L47.28,37.93 L47.28,27.85 L50.64,32.05 L54.00,24.91 L57.36,32.05 L60.72,27.85 L60.72,37.93 L64.50,37.51 L76.68,24.07 L79.20,52.21 L78.95,54.76 L78.19,57.35 L76.93,60.00 L75.17,62.69 L72.90,65.44 L70.13,68.24 L66.85,71.08 L63.07,73.98 L58.79,76.93 L54.00,79.93 L49.21,76.93 L44.93,73.98 L41.15,71.08 L37.87,68.24 L35.10,65.44 L32.83,62.69 L31.07,60.00 L29.81,57.35 L29.05,54.76 L28.80,52.21 Z M42.24,54.31 L48.12,56.41 L45.18,58.93 Z M65.76,54.31 L59.88,56.41 L62.82,58.93 Z M56.31,71.95 L56.00,73.11 L55.16,73.95 L54.00,74.26 L52.84,73.95 L52.00,73.11 L51.69,71.95 L52.00,70.80 L52.84,69.95 L54.00,69.64 L55.16,69.95 L56.00,70.80 Z";
    /** The back of the coin: the app's own icon, 128 px, as PNG. */
    private static final String TILCAYO = "iVBORw0KGgoAAAANSUhEUgAAAIAAAACACAYAAADDPmHLAAAP4UlEQVR42u1daVNcx9V+um/fZWZYBrEPAgTaDMa2BNZixUpJqYqisitx7Hq/vr"
            + "8pP+KtlCqVb3EqUhJXrLLikhcZLaYsDJIFI1aJZRCzz7233w93YUCAmIV7Z+lDqSTB0DO3++lzTj9nafKnB3/jEFK3QsUUCAAIEQAQIgAgRABA"
            + "iACAEAEAIQIAQgQAhAgACBEAECIAIEQAQIgAgBABACECAEIEAIQIAAgRABAiACBEAKBUISB1vwB+z4GvANC5AQ74NgXE5/fm9hzUHQC4jfz3O0"
            + "6AgsAE93whCACDcxjc9OW9TXBQew4ICHg9AYAAMLmJcx0ncK3vDDKG7uleJAB000RYDaFVa0TONDwGAUHG0HGt7wzOdZyA6QMIfdYAHLLEYJgm"
            + "hlqO4mrPCFJ6BpR4Mw2EEGTMHM53nsSH3UMWADx6b0oIUnoGV3tGMNRyFIZpQpYYuE86gPpi+ziHQhkU+8EvdJ7Cxa7TSJQRBGTf3W+gVWvEye"
            + "ZuHGvqREeg2dYCpKCxiln8hJ7Bxa7TuNB5ChwcisSgUAbOuS9agPphAEzOoUkKFImB2P+/0jOCM60DSJYJBHvZdkIIsoaBd1uPQZVkSITiTPsA"
            + "cqaO3d6W2GOVY/GTegZnWgdwpWcEJucgIFAkBk1SYHJ/3GHqhwNggkNjsu38cBBi/f27vrM42RxBUs9CKgEEhBA0KUHo3HxtVxumiSYlgPfajr"
            + "nfe/tIH1qUBujm9tcTEOjcRJMSLMlESIQgqWdxsjmC3/Wd3fbMBAQak2GC+3Ik8c0EaJL8moqlhOAPA+fQ29CGlJ4rShMQEOQMHZcjw+gJtSJt"
            + "ZN1xKCHImDpGWvsQZCpMzm1tJOOd1n5k87QAJQRpI4ueUCsuR4aRM/SizuyWzc+ht6ENfxg4536W/JE0Sa4nE2AdA4NMtf7NtxaOg0OmDJ8OXk"
            + "Cr1oiMoRcOAmKp7ICk4KP+MQQkBYa9sw3TRJCpONM2YGsKuAv+btsxNMjattduG4ObBe9QSixvv1VrxKeDFyBT5u76/GcPMrW+joHgHCFZ23X3"
            + "cs4RZCo+O34RDbKGnFG4h05AkDFyaFICuN4/ipxpuLt/+MhRNClBe8cR9z0bZA3DLb3ImBbocqaB6/2jaFICyBi5gnc/IQQ5w0CDrOGz4xetRe"
            + "Z813FCsraFhroAACEIMGXPiePgaFEb8OngRTAqubuysN1HwQGcCkdwOTKMeC6NIFMw2jb4umtv/3u0fRAhpiKeS+NyZBinwhFwe6xCAWiYJhiV"
            + "8OngRbSoDa7d300CTAEIqQ8AcAAUBAHbBJA9JtDkHF3BMD4ZPA9ufxW8C20P/oOu0zje3IX+xnYc0RpfG8sxP2E1hP7Gdhxv7sIHXaeLYgmdsT"
            + "g4Phk8j65g2PX49zpeBpgK6hMbyPxwACghCO2hAfLtp8k5jjV24KP+MXz+7HuoEiuaD/i4fww509jnZG9979eRtyFTqYTzP0fW0PH7gXM41tgB"
            + "k/M3+jEhpliv4XUAAA4OiVKokvJGlsUBwVDLUaT0LP71/D4CkloQa+bsvHyfg+wDlLAaKjpSR0CQMjK41nsWQy1H37z49o9USYFEqS9sIPWFBi"
            + "bSgXezA4LR9kFc7h4umijiONgGO+jr9iJ6LncPY7R98EA73xFVYpCJVPsAcGlgSYZq8wAH2WUOCH7VPYSxjuM2ZUwPJfRbTIiYEoqEnsFYx3H8"
            + "qnvowIvvPLsqyVB84gKo5zQwYPHfBdpzSqzj2rXeMxhu6bU1gf8JTZRQJPUMhlt6ca33DHgBO98RZz7MskYeKtUEcBOaJBeXCWMfET/uH8NAY4"
            + "enEcT9InsDjR34uH/MUuFFspcWG2jWuA9ALL7DOQIWavOcqWVUwieD59EZDCNj5CARCkrItj+kzKZr5/gSocgYOXTaR1VW5MnBmYMAU+FHPIj6"
            + "kQmzkwYu5pytSQo+G7yIZiWEV7kUUnoWSedPLgO9jLtJ5yaSuYw7fkrP4lUuhWYlhM8GL0KTlKJ4ip10sB+ZUd7zAA7zVWIiJeccTUoQ/3PiEq"
            + "Zji5ApdXeQYZroCDS7zGIpUUUA6Ag043r/KCRK4Wj5nGniZLh7i1Yu0RSVOifVBQBJKUtWDwdwRG3Ahc6Th/p5w2oI5/d4D14iyMo5J1UBALKD"
            + "lCk9s5bvakpIGf0Abh9fd/FJy5bWHZI1X8LBzOMgICihrrojZcqrP+yDACnTLt/PsQ0wxQpg8Rp2Ajk4JEK3kkFEXYg7B5qdnuY1G+g5AGQq5T"
            + "k8AgHOHASYAplKtQsAYpsAmTIoLg0shLhsoGxlDHmcGki9fFQObgU+bNJEyJbI1AqQcY+L5Tw1ASbn0JgCiYiiZLyWOUyhMSc9vBY1ALHKwRz7"
            + "zyFuqnmdDlZgFpF8WjU+gOPtuodrIdvmQvPBN6K+pYOLZd+5/r6kh1OvH7VcLGAtijU3vJajgcQ3zrsaJCApnncMoZ6mgxO6bzp4vXMBAaa69Q"
            + "y1pwG4RQMHmSJIwD0QEHSOyB4eBT0DgAmAUeomgwrBLtnBMhilMGvSBHBu08BMxAH2UAGKxGw6uMY0AHFpYBkqFXGAvXwAlVrp8sWml1W8BlAl"
            + "ZqVVCdlVrIqpGtQAblcQSREk0BvIIE1SPO0WQr2sCHJYQL9q4SsbAXyLDfSwQsjjaKB5KEGUSgjkVOocVQQAnMzZjJEr6wHAcZRMzj0FAwd3w7"
            + "akfA8DAFY3EuJdrwDqWU8AEKRsAJRj0kzOsZLedEu0nJOGBYbDAbEDNALilqStpDfLEsN35iRl5EDhXa8A5tWeoYRiM5tCWs9CY0pJeS9OAeYv"
            + "G0v4fOY7vNc6gMGmToTVkJshzLlVwUHK4ZzZhR9OZnAsk8Avr5bxcPUZ3m7pQ1vnyZKKQ5y5SOtZbGZTdtErrx0AcLtXXkJPYy2TQIQpeY9dfF"
            + "HI+x0n8NP6c/xj9h7CSgN6Go7gVDiCgabOLYezHJrZrv1/9moZU7EFzMfXEMvGcbShDe93nChDcYg1F2uZBBJ6GszDeADzri+U1TXreXwFkVAL"
            + "OC+1L5KlBa73jeLG9FfQuYHp2CKmYgtoVkLoCobx68iw3ROomKJN63fW0pv4auEnLCVj2Mgm3O6eIVnD9b5Rq2y9xDw+Zy6ex1eQMw3ITPKMC/"
            + "A0GigRiqcbi/t2zCq0PrArGMbZ9uNIGzkEZRVBpmItswkQlGRqnH7+GlMAAqxlNhFkKoKyirSRw9n24+gKhvds/Va4RuN4urFo1wbUaCxAoQwL"
            + "iXUsJtZdbqDUdnMcHJc6T6M90ISUnkXKyOJKzwj+OHABQaaWtDTEPpf/ceACrvSMIGVYlcHtgSZc6jxddD+AnfNCACwm1rGQWHcbR9dmQggBDG"
            + "7g4cpMWRhBYg+iSAxXIiMArG5gl7reKuuxkIPjUtdb+Lh/DABwJTJiBbXKQNg5n/LhygwMbnjeLpD86cHffGFT/vf0FbTu0rOvlJ20nkngiNZw"
            + "KMEUZ8y1dBwtaqgstYLOmKvpTfzfz7dRF40iqU0I3V36uazZwYSQQ1v8/IjmEa2hfIWi9rPfXfoZGSPnS7sbzwHg3BXweH0Oc/FVEGLdGVTOXX"
            + "rYYe3yJMhYjvBcfBWP1+fy7gyoi17Blu38cn7CasfKq+cKtnK9B+FWG9sv5ydsrgF1dGcQt65KmY+v4O7SpKUF6ihCaNqs4d2lSczHV6yrc+qq"
            + "W7g9CQGm4JulKUQ3V9w+gKj5qK9FYEU3V/DN0pRdDsbr9epYi1+/Gf0BST3jaRTMt/sSbVr5ZvQH25ms45tDnYYRsUwSN2fHaz9ZxH62m7PjiG"
            + "WSvjSEqLjLoy1TIGN6YwG35ydq1h9w7P7t+QlMbywgwOSKeE5aKZMTYCq+WZ7C+MundnNos4YW3wQlBOMvn+Kb5SkE7AurIK6P3+4cBSQFX8w9"
            + "wsRqFJTQmtAEVudwionVKL6Ye4SApFSUs0srzU1SKMOt6Dgm1+fcNvHVvfgEk+tzuBUdh0JZxeVE04rzkmE1g/585h4erc5ULQicxX+0OoPPZ+"
            + "6BUckNMQsAHAAEMpVwK3ofD1aeHRoInMudDmvxH6w8w63ofcgVuvgVCYAtEBCoVMY/o/fx7fK0m3nDy5jK7dwbWK70bm6PQwnBt8vT+Gf0PlTq"
            + "XJFbmcJQ4Y2TNEnB7fkfkdTTuNrzTlmCPs7vvkxtAADaA80lc/xbn4ngy/kf8d3ytNtGvpKFAZXfQSvAFHy7PIWNTBIf9Y+53HmhYdn8mP6t6D"
            + "iWkjEAQFcwjOt9o0WHk53PkjV0/GP2B0zG5ty7iStdaLU4VEGmYjI2j788+Rob2WSRhBGBbhr4++z3mN18CYlQSIRidvMl/j77PXTTKJiadQie"
            + "jWwSf3nyNSZj81Wz+FUDgC0QKFhMruHG9B1E4ysF+QVO7t18Yg1LiRhCsuY6gSFZw1IihvnE2oFzFfPtfTS+ghvTd7CYXEPQ5+BOzQJgK5lERi"
            + "KXxl+ffI17L566btybFs35adopT9sGG77tZ/yAYCIguPfiKf765Gskcmloklx1R1YGVN/5mtmXLH4x9xBLyXX8tvc9qPbk75VW5Xw7EmqBxhTo"
            + "pg5GrcfXTR0aUxAJtWx77X5HvIyRw7+fP8TEWtS9Ba0a+Qpaza1Vg0zBxFoUN6bvYDm54S7+bkbBqSNolAO42jMCg3Mk9QySegYG57jaM4JGOb"
            + "Bnnr8zJiUEy8kN3Ji+g4m1qNv0qlpb3/qWFVzOJNOsoUOmEj7oesu922cvbeAQTcvJGKZiCwCsK+Y7g+E9i0jyx/pueRp3lyaRMw3rsscqj1dU"
            + "PQDcyhrOkTayONbYid/2vuemnO+Wx7fbUW+v7zm/v5rexL+fP8TM5jI0SXHfs9qF1kqaldNdIxp/iT9PfYVHKzMu07dzl+aXkueXfL92vLO/Hq"
            + "3M4M9TXyEaf5l352Ft5CwwoLaSLjRJhmEauBkdx8zmC1zpeQdNSuA1bbDXZVP5tv5VNoXb8z/i8focFMqq0suvKwDk2+sAs2oPnsdXcTkyhHdb"
            + "j+3rG+z82aPVGdxZeIx4LoUAs2L4tZipVHMAyL/nL8AUZIwcbs6OYzq2iN8cfQctasO2pg9bu97q+rGeieM/cz/iycYiZMp8z9oVAChRG0iEgD"
            + "EFTzeWsJBYw4fdQzjbPmhVFjt9fmwg3H/5C/67+BgpPVvTu75uAJCvDTQmQ+cG/vX8ASZj8/iwewi9DW0ALHr4zsJPmNl8AVVi0JhcN4UqNXEM"
            + "LPQGUKtbGcFo+yAooRh/8RQGTGiSDM7r6zYjhjrrxmmVpVkLfe/FEwB2l24i1VV5Wl0CYCdvoDEFxGn/VqfdS+sSAPlAqPemtaJ1twCAEAEAIQ"
            + "IAQgQAhAgACBEAECIAIEQAQIgAgBABACECAEIEAIQIAAgRABAiACBEAECIAIAQAQAhAgBCBACE1ID8P+YD6w71yh2VAAAAAElFTkSuQmCC";
    private static Path note;
    private static Bitmap tilcayo;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF oval = new RectF();
    private final boolean outline;
    private boolean back;
    private float squash = 1f;
    private int alpha = 255;

    CoinGlyph() {
        this(true);
    }

    CoinGlyph(boolean outline) {
        this.outline = outline;
    }

    void back(boolean value) {
        back = value;
        invalidateSelf();
    }

    void squash(float value) {
        squash = Math.max(0.02f, Math.min(1f, value));
        invalidateSelf();
    }

    private static Path note() {
        if (note != null) return note;
        Path made = new Path();
        made.setFillType(Path.FillType.EVEN_ODD);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[MLZ]|-?[0-9]+(?:\\.[0-9]+)?").matcher(NOTE);
        java.util.List<String> tokens = new java.util.ArrayList<>();
        while (m.find()) tokens.add(m.group());
        for (int i = 0; i < tokens.size(); ) {
            String command = tokens.get(i++);
            if (command.equals("Z")) {
                made.close();
                continue;
            }
            float x = Float.parseFloat(tokens.get(i++)), y = Float.parseFloat(tokens.get(i++));
            if (command.equals("M")) made.moveTo(x, y);
            else made.lineTo(x, y);
        }
        note = made;
        return made;
    }

    private static Bitmap tilcayo() {
        if (tilcayo != null) return tilcayo;
        try {
            byte[] raw = Base64.decode(TILCAYO, Base64.DEFAULT);
            tilcayo = BitmapFactory.decodeByteArray(raw, 0, raw.length);
        } catch (Throwable ignored) {
        }
        return tilcayo;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        float side = Math.min(b.width(), b.height());
        if (side <= 0) return;
        int save = canvas.save();
        canvas.translate(b.exactCenterX() - side / 2f, b.exactCenterY() - side / 2f);
        canvas.scale(side / 108f, side / 108f);
        canvas.scale(squash, 1f, 54f, 54f);
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        if (outline) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3f);
            paint.setColor(0x8C0E2A1E);
            paint.setAlpha(alpha * 0x8C / 255);
            oval.set(1f, 8f, 107f, 106f);
            canvas.drawOval(oval, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        paint.setColor(0xFFB5441B);
        paint.setAlpha(alpha);
        oval.set(4f, 18f, 104f, 106f);
        canvas.drawOval(oval, paint);
        paint.setShader(new LinearGradient(0, 8f, 0, 96f, 0xFFFFC08A, 0xFFFF8A3D, Shader.TileMode.CLAMP));
        paint.setAlpha(alpha);
        oval.set(4f, 8f, 104f, 96f);
        canvas.drawOval(oval, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(0x80FFFFFF);
        paint.setAlpha(alpha * 0x80 / 255);
        oval.set(14f, 17f, 94f, 87f);
        canvas.drawOval(oval, paint);
        paint.setStyle(Paint.Style.FILL);
        if (back) {
            Bitmap face = tilcayo();
            if (face != null) {
                canvas.save();
                Path clip = new Path();
                clip.addOval(new RectF(17f, 20f, 91f, 84f), Path.Direction.CW);
                canvas.clipPath(clip);
                paint.setAlpha(alpha);
                canvas.drawBitmap(face, null, new RectF(31f, 25f, 77f, 71f), paint);
                canvas.restore();
            }
        } else {
            canvas.save();
            canvas.translate(54f, 52f);
            canvas.scale(0.55f, 0.5f);
            canvas.translate(-54f, -54f);
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha(alpha);
            canvas.drawPath(note(), paint);
            canvas.restore();
        }
        canvas.restoreToCount(save);
    }

    @Override
    public void setAlpha(int value) {
        alpha = value;
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
