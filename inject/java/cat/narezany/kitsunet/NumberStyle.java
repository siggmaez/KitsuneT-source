package cat.narezany.kitsunet;

import java.util.Locale;

/** How counts are written under videos and on profiles. */
public final class NumberStyle {

    static final String KEY = "numbers_style";

    private NumberStyle() {}

    static int style() {
        try {
            int style = AccountAppearance.prefs(Kitsune.context()).getInt(KEY, 0);
            return style < 0 || style > 2 ? 0 : style;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    static void setStyle(int style) {
        AccountAppearance.prefs(Kitsune.context()).edit().putInt(KEY, style).apply();
    }

    static String[] names() {
        return new String[]{Local.of("Коротко: 1.2K"), Local.of("Точнее: 1.23K"), Local.of("Целиком: 1 234")};
    }

    public static CharSequence LIZ(Number number, Object locale, int flags, Boolean extra, int mask) {
        return LIZ(number == null ? 0 : number.longValue());
    }

    public static String LIZIZ(long count) {
        return LIZ(count);
    }

    public static String LIZ(long count) {
        return written(count, style());
    }

    /** Cut, never rounded up: 999 999 is 999.9K and not 1000.0K. */
    static String written(long count, int style) {
        long size = Math.abs(count);
        if (style == 2) return String.format(Locale.US, "%,d", count).replace(',', ' ');
        if (size < 1000) return String.valueOf(count);
        long unit = size >= 1000000000L ? 1000000000L : size >= 1000000L ? 1000000L : 1000L;
        String letter = unit == 1000000000L ? "B" : unit == 1000000L ? "M" : "K";
        int places = style == 1 ? 2 : 1;
        String number = java.math.BigDecimal.valueOf(size)
                .divide(java.math.BigDecimal.valueOf(unit), places, java.math.RoundingMode.DOWN)
                .stripTrailingZeros().toPlainString();
        return (count < 0 ? "-" : "") + number + letter;
    }
}
