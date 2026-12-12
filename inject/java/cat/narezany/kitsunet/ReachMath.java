package cat.narezany.kitsunet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The arithmetic of the reach radar: a baseline from the latest videos and a
 * verdict for a new one. An estimate from the person's own numbers, never a
 * diagnosis; the screen says so.
 */
final class ReachMath {

    private ReachMath() {}

    enum Status {
        OK("В норме"),
        DOWN("Просело"),
        LIMITED("Похоже на ограничение"),
        UNKNOWN("Недостаточно данных");

        final String label;

        Status(String label) {
            this.label = label;
        }
    }

    static double median(List<Long> values) {
        if (values == null || values.isEmpty()) return 0;
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int n = sorted.size();
        if (n % 2 == 1) return sorted.get(n / 2);
        return (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2.0;
    }

    /** Median first-day views of the latest {@link FoxConfig#RADAR_BASELINE_VIDEOS}, newest last. */
    static double baseline(List<Long> firstDayViews) {
        if (firstDayViews == null) return 0;
        int from = Math.max(0, firstDayViews.size() - FoxConfig.RADAR_BASELINE_VIDEOS);
        return median(firstDayViews.subList(from, firstDayViews.size()));
    }

    /**
     * Whether growth stopped dead: the views gained over the last window of
     * samples are tiny beside those gained over the first.
     */
    static boolean cliff(List<Long> samples) {
        int w = FoxConfig.RADAR_CLIFF_WINDOW;
        if (samples == null || samples.size() < 2 * w + 1) return false;
        long first = samples.get(w) - samples.get(0);
        int n = samples.size();
        long last = samples.get(n - 1) - samples.get(n - 1 - w);
        return first > 0 && last <= FoxConfig.RADAR_CLIFF * first;
    }

    /**
     * @param views         the new video's views over its first day (or so far)
     * @param earlier       first-day views of the earlier videos, oldest first
     * @param followerShare share of its views from followers, or null if the app does not show it
     * @param samples       its view counts over time, for the cliff test (may be null)
     */
    static Status status(long views, List<Long> earlier, Double followerShare, List<Long> samples) {
        if (earlier == null || earlier.size() < FoxConfig.RADAR_MIN_VIDEOS) return Status.UNKNOWN;
        double base = baseline(earlier);
        if (base <= 0) return Status.UNKNOWN;
        if (followerShare != null && followerShare >= FoxConfig.RADAR_FOLLOWERS_ONLY) return Status.LIMITED;
        if (cliff(samples)) return Status.LIMITED;
        double ratio = views / base;
        if (ratio >= FoxConfig.RADAR_OK) return Status.OK;
        if (ratio >= FoxConfig.RADAR_LOW) return Status.DOWN;
        return Status.LIMITED;
    }
}
