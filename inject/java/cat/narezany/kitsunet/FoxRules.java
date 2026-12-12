package cat.narezany.kitsunet;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/**
 * Who has earned which Fox badge. Pure arithmetic over local counts: no
 * Android, no network, so every threshold here is covered by a test.
 */
final class FoxRules {

    private FoxRules() {}

    /** One week of what was watched, as the statistics keep it. */
    static final class Week {
        int sessions;
        int nightSessions;
        int views;
        int likes;
        int saves;
        long watchMs;
        /** How many sessions began in each hour of the day. */
        final int[] hours = new int[24];
    }

    /** A badge somebody has, and how it came to them. */
    static final class Owned {
        final String id;
        final FoxBadge.Source source;
        final long at;

        Owned(String id, FoxBadge.Source source, long at) {
            this.id = id;
            this.source = source;
            this.at = at;
        }
    }

    static boolean isNightHour(int hour) {
        return hour >= FoxConfig.NIGHT_FROM_HOUR && hour < FoxConfig.NIGHT_TO_HOUR;
    }

    /** The local moment after which "Новичок" is no longer given. */
    static long noviceDeadline(TimeZone zone) {
        Calendar at = Calendar.getInstance(zone);
        at.clear();
        at.set(FoxConfig.NOVICE_UNTIL_YEAR, FoxConfig.NOVICE_UNTIL_MONTH - 1, FoxConfig.NOVICE_UNTIL_DAY, 0, 0, 0);
        return at.getTimeInMillis();
    }

    static boolean novice(long firstRun, TimeZone zone) {
        return firstRun > 0 && firstRun < noviceDeadline(zone);
    }

    static boolean night(Week week) {
        return week.sessions > 0 && week.nightSessions > FoxConfig.NIGHT_SHARE * week.sessions;
    }

    static boolean tracker(Week week) {
        return week.views > FoxConfig.TRACKER_MIN_VIEWS
                && week.likes < FoxConfig.TRACKER_MAX_LIKE_RATE * week.views;
    }

    static boolean hoarder(long savedAllTime) {
        return savedAllTime >= FoxConfig.HOARDER_MIN_SAVES;
    }

    /** TODO: a trend source to compare against; until then nobody is a pioneer. */
    static boolean pioneer() {
        return false;
    }

    /**
     * The ordinary badges the mod awards by itself, as of now. Never the giveaway
     * novice, never an admin badge, never "nine" (see {@link #nine}).
     */
    static Set<String> autoEarned(Week week, long savedAllTime, long firstRun, TimeZone zone) {
        Set<String> out = new LinkedHashSet<>();
        if (novice(firstRun, zone)) out.add(FoxBadge.NOVICE);
        if (night(week)) out.add(FoxBadge.NIGHT);
        if (pioneer()) out.add(FoxBadge.PIONEER);
        if (tracker(week)) out.add(FoxBadge.TRACKER);
        if (hoarder(savedAllTime)) out.add(FoxBadge.HOARDER);
        return out;
    }

    /**
     * What "Девятихвостый" asks for, read from the catalogue each time: every
     * ordinary badge the mod can award, except itself and the unfinished ones.
     */
    static List<FoxBadge> required() {
        return required(FoxBadge.CATALOG);
    }

    static List<FoxBadge> required(Collection<FoxBadge> catalog) {
        List<FoxBadge> out = new ArrayList<>();
        for (FoxBadge badge : catalog) {
            if (!badge.admin && badge.auto && badge.available && !FoxBadge.NINE.equals(badge.id)) out.add(badge);
        }
        return out;
    }

    /** {collected, needed} for "Собрано N из M"; only badges earned on the device count. */
    static int[] nineProgress(Map<String, Owned> owned, Collection<FoxBadge> catalog) {
        List<FoxBadge> need = required(catalog);
        int have = 0;
        for (FoxBadge badge : need) {
            Owned one = owned.get(badge.id);
            if (one != null && one.source == FoxBadge.Source.EARNED) have++;
        }
        return new int[]{have, need.size()};
    }

    static boolean nine(Map<String, Owned> owned, Collection<FoxBadge> catalog) {
        int[] progress = nineProgress(owned, catalog);
        return progress[1] > 0 && progress[0] == progress[1];
    }

    /**
     * Whether a badge may be shown as owned. An admin badge, or one granted by
     * hand, counts only if the fetched record says so: the device cannot vouch
     * for itself.
     */
    static boolean trusted(Owned owned, Set<String> fetchedIds) {
        FoxBadge badge = FoxBadge.byId(owned.id);
        if (badge == null) return false;
        if (badge.admin || owned.source != FoxBadge.Source.EARNED) return fetchedIds.contains(owned.id);
        return true;
    }

    /** The badge shown by default: the rarest of those owned, the earliest of equals. */
    static String defaultShown(Collection<Owned> owned) {
        Owned best = null;
        for (Owned one : owned) {
            FoxBadge badge = FoxBadge.byId(one.id);
            if (badge == null) continue;
            if (best == null) {
                best = one;
                continue;
            }
            int rank = badge.rarity.rank, bestRank = FoxBadge.byId(best.id).rarity.rank;
            if (rank > bestRank || (rank == bestRank && one.at < best.at)) best = one;
        }
        return best == null ? null : best.id;
    }
}
