package cat.narezany.kitsunet;

import java.util.Locale;

/**
 * Russian plural forms. The mod adds no Android resources (that would mean
 * rewriting TikTok's resource table), so the plural resources live here as
 * three templates each: one ("1 видео"), few ("2 видео"), many ("5 видео").
 * A number is formatted into a template, never glued onto a word.
 */
final class RuPlural {

    private RuPlural() {}

    static final String[] VIDEOS = {"%d видео", "%d видео", "%d видео"};
    static final String[] VIEWS = {"%d просмотр", "%d просмотра", "%d просмотров"};
    static final String[] MINUTES = {"%d минута", "%d минуты", "%d минут"};
    static final String[] HOURS = {"%d час", "%d часа", "%d часов"};
    static final String[] BADGES = {"%d значок", "%d значка", "%d значков"};
    static final String[] SESSIONS = {"%d сессия", "%d сессии", "%d сессий"};
    static final String[] LIKES = {"%d лайк", "%d лайка", "%d лайков"};
    static final String[] CLIPS = {"%d клип", "%d клипа", "%d клипов"};
    static final String[] PEOPLE = {"%d человек", "%d человека", "%d человек"};
    static final String[] SECONDS = {"%d секунда", "%d секунды", "%d секунд"};

    /** 0 for one, 1 for few, 2 for many. */
    static int form(long n) {
        long abs = Math.abs(n);
        long tens = abs % 100, units = abs % 10;
        if (tens >= 11 && tens <= 14) return 2;
        if (units == 1) return 0;
        if (units >= 2 && units <= 4) return 1;
        return 2;
    }

    static String of(long n, String[] templates) {
        return String.format(Locale.ROOT, templates[form(n)], n);
    }
}
