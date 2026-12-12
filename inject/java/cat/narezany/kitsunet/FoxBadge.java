package cat.narezany.kitsunet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One Fox badge: what it is called, how rare it is, whether only an admin
 * can hand it out, and whether the mod can award it by itself. The colour
 * and the label a badge wears come from its rarity, never from its id.
 */
final class FoxBadge {

    enum Rarity {
        COMMON("Обычный", 0xFF9E9E9E, 0),
        RARE("Редкий", 0xFF42A5F5, 1),
        LEGENDARY("Легендарный", 0xFFFFB300, 2);

        final String label;
        final int colour;
        final int rank;

        Rarity(String label, int colour, int rank) {
            this.label = label;
            this.colour = colour;
            this.rank = rank;
        }
    }

    /** How a badge came to its owner. Only a granted or giveaway badge wears a mark. */
    enum Source {
        EARNED("earned", ""),
        GRANTED("granted", "Выдан"),
        GIVEAWAY("giveaway", "Розыгрыш");

        final String id;
        final String mark;

        Source(String id, String mark) {
            this.id = id;
            this.mark = mark;
        }

        static Source of(String id) {
            for (Source one : values()) if (one.id.equals(id)) return one;
            return EARNED;
        }
    }

    final String id;
    final String title;
    final String description;
    final Rarity rarity;
    /** Only the owner hands these out, and they never count towards "Девятихвостый". */
    final boolean admin;
    /** Whether the mod can award it by itself; false for giveaway-only and admin badges. */
    final boolean auto;
    /** False while the rule behind it cannot be computed yet (see TODOs); left out of "nine". */
    final boolean available;
    /** The picture's file in assets/kitsunet/fox/, without ".png". */
    final String asset;

    FoxBadge(String id, String title, String description, Rarity rarity,
             boolean admin, boolean auto, boolean available, String asset) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.rarity = rarity;
        this.admin = admin;
        this.auto = auto;
        this.available = available;
        this.asset = asset;
    }

    static final String NOVICE = "novice", NOVICE_LEGEND = "novice_legend", NIGHT = "night",
            PIONEER = "pioneer", TRACKER = "tracker", HOARDER = "hoarder", NINE = "nine",
            CREATOR = "creator", SUPPORTER = "supporter", CREATOR_FRIEND = "creator_friend";

    /** Every badge there is. New ordinary badges added here count towards "nine" by themselves. */
    static final List<FoxBadge> CATALOG;

    static {
        List<FoxBadge> all = new ArrayList<>();
        all.add(new FoxBadge(NOVICE, "Новичок", "Выдаётся до 1 января", Rarity.COMMON,
                false, true, true, "novice"));
        all.add(new FoxBadge(NOVICE_LEGEND, "Новичок ✦", "Выдаётся в розыгрышах", Rarity.LEGENDARY,
                false, false, true, "novice_legend"));
        all.add(new FoxBadge(NIGHT, "Ночной лис", "Больше 40% сессий за неделю начаты с полуночи до 5 утра",
                Rarity.RARE, false, true, true, "night"));
        // TODO: needs a way to tell when a sound or hashtag took off; until then nobody earns it
        // and it is left out of what "Девятихвостый" asks for.
        all.add(new FoxBadge(PIONEER, "Первопроходец", "Смотрел звуки и хэштеги до того, как они взлетели",
                Rarity.RARE, false, true, false, "pioneer"));
        all.add(new FoxBadge(TRACKER, "Тихий следопыт", "Больше 200 просмотров за неделю и меньше 2% лайков",
                Rarity.COMMON, false, true, true, "tracker"));
        all.add(new FoxBadge(HOARDER, "Хомяк-сохранятор", "Сохранено 100 видео или больше",
                Rarity.COMMON, false, true, true, "hoarder"));
        all.add(new FoxBadge(NINE, "Девятихвостый", "Собраны все обычные значки",
                Rarity.LEGENDARY, false, true, true, "nine"));
        // TODO: real pictures; for now the novice picture in another colour.
        all.add(new FoxBadge(CREATOR, "Создатель", "Выдаётся вручную", Rarity.LEGENDARY,
                true, false, true, "novice"));
        all.add(new FoxBadge(SUPPORTER, "Саппортер", "Выдаётся вручную", Rarity.RARE,
                true, false, true, "novice"));
        all.add(new FoxBadge(CREATOR_FRIEND, "Друг создателя", "Выдаётся вручную", Rarity.RARE,
                true, false, true, "novice"));
        CATALOG = Collections.unmodifiableList(all);
    }

    static FoxBadge byId(String id) {
        if (id == null) return null;
        for (FoxBadge badge : CATALOG) if (badge.id.equals(id)) return badge;
        return null;
    }
}
