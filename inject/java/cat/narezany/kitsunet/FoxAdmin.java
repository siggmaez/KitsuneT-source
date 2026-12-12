package cat.narezany.kitsunet;

import android.app.Activity;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.List;

/**
 * "Админка KitsuneT": the one admin panel. Any Fox badge to any account by its
 * TikTok username, as "Выдан" or as "Розыгрыш", with a journal and a way to
 * take one back. No GitHub token and no account id: the KitsuneT Worker finds
 * the account by its username on TikTok's own page, and knows the owner by the
 * key their own account proof earned.
 *
 * Drawn as the mod's own {@link Panel}, so it wears Material 3, Liquid Glass
 * or Fluent like every other window.
 */
final class FoxAdmin {

    private FoxAdmin() {}

    static boolean owner() {
        if (FoxConfig.OWNER_UID.length() == 0) return false;
        // either way of knowing the account: the live one, and the one read at sign-in
        return FoxConfig.admin(Account.liveId()) || FoxConfig.admin(Account.id());
    }

    static boolean allowed() {
        return owner() || KitsuneAdmin.isAdmin();
    }

    /** The username last typed in, so going from one badge to the next does not ask again. */
    private static String lastName = "";

    static void open(final Activity activity) {
        if (!allowed()) {
            Screen.say("Админка доступна только владельцу");
            return;
        }
        // the journal is read again each time the panel opens, then shown on the next opening
        CloudBadgeSync.INSTANCE.readJournal(null);

        final Panel panel = Panel.with(activity, Skin.remembered(activity), "Админка KitsuneT");
        boolean proved = Mine.token() != null && Mine.token().length() > 0;
        panel.subtitle(proved
                ? "Введите юзернейм TikTok и выберите значок."
                : "Сначала подтвердите свой аккаунт: Значки → «Подтвердить аккаунт». Это нужно один раз.");

        final EditText name = panel.field("Юзернейм, например @gdnurbek555");
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        name.setText(lastName);

        panel.section("Значки");
        for (final FoxBadge badge : FoxBadge.CATALOG) {
            if (badge.admin && !owner()) continue;
            panel.item("verified", badge.title, badge.rarity.label + (badge.admin ? " · админский" : ""), () -> {
                String who = Proof.clean(name.getText().toString());
                if (who.length() == 0) {
                    Screen.say("Укажите юзернейм");
                    return;
                }
                lastName = who;
                act(activity, badge, who);
            });
        }

        if (owner()) AdminShop.entries(activity, panel);

        panel.section("Журнал");
        LinearLayout column = FoxScreen.column(activity);
        List<BadgeSyncService.Entry> journal = FoxBadges.sync().journal();
        int muted = Skin.remembered(activity).muted();
        if (journal.isEmpty()) column.addView(FoxScreen.text(activity, "Пока пусто", 13, muted));
        int shown = 0;
        for (BadgeSyncService.Entry entry : journal) {
            if (++shown > 30) break;
            FoxBadge badge = FoxBadge.byId(entry.id);
            String when = android.text.format.DateFormat.format("d MMM yyyy, HH:mm", entry.at).toString();
            boolean took = "revoke".equals(entry.action);
            String what = (took ? "Забран" : "Выдан") + " «" + (badge == null ? entry.id : badge.title) + "»"
                    + (took ? " у " : " ") + entry.uid
                    + (entry.source == FoxBadge.Source.GIVEAWAY && !took ? " · Розыгрыш" : "");
            column.addView(FoxScreen.text(activity, when + "\n" + what, 13, muted));
        }
        panel.view(column);
        panel.quiet(Text.CLOSE, null).show();
    }

    /** One badge, one account: give it as "Выдан" or "Розыгрыш", or take it back. */
    private static void act(final Activity activity, final FoxBadge badge, final String who) {
        if (badge.admin && !owner()) {
            Screen.say("Админские значки выдаёт только владелец");
            return;
        }
        final CloudBadgeSync.Done told = (ok, said) -> {
            Screen.say(said);
            if (ok) FoxBadges.republish(activity);
        };
        Panel.with(activity, Skin.remembered(activity), "«" + badge.title + "» · @" + who)
                .subtitle(badge.description)
                .option("Выдать · Выдан", false, false,
                        () -> CloudBadgeSync.INSTANCE.grantByName(who, badge.id, FoxBadge.Source.GRANTED, told))
                .option("Выдать · Розыгрыш", false, false,
                        () -> CloudBadgeSync.INSTANCE.grantByName(who, badge.id, FoxBadge.Source.GIVEAWAY, told))
                .danger("block", "Забрать значок", null,
                        () -> CloudBadgeSync.INSTANCE.revokeByName(who, badge.id, told))
                .quiet(Text.CANCEL, null)
                .show();
    }
}
