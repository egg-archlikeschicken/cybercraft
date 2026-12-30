package dev.cyberware.paper;

import dev.cyberware.core.Implant;
import dev.cyberware.core.Rules;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/** Das Cyberware-Handbuch als Buch-Item. */
final class Guide {
    private static NamespacedKey key;

    private Guide() { }

    static void init(Plugin plugin) { key = new NamespacedKey(plugin, "guide"); }

    private static Component page(String title, NamedTextColor color, String... lines) {
        Component c = Component.text(title, color, TextDecoration.BOLD).append(Component.newline()).append(Component.newline());
        for (String l : lines) c = c.append(Component.text(l, NamedTextColor.BLACK)).append(Component.newline());
        return c;
    }

    static ItemStack create() {
        ItemStack it = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta m = (BookMeta) it.getItemMeta();
        m.title(Component.text("Cyberware Handbuch"));
        m.author(Component.text("Ripperdoc"));

        List<Component> pages = new ArrayList<>();
        pages.add(page("CYBERWARE", NamedTextColor.DARK_AQUA,
                "Ripperdoc-Handbuch", "", "Chrome kostet.", "Eddies, Kapazitaet", "und Menschlichkeit.", "", "Wer zu viel einbaut,", "verliert sich selbst."));
        pages.add(page("Die Regeln", NamedTextColor.DARK_PURPLE,
                "Eddies: Geld.", "Kapazitaet: max. " + Rules.MAX_CAPACITY + ".", "Menschlichkeit: " + Rules.MAX_HUMANITY + ".", "",
                "Jeder Einbau und", "starke Faehigkeiten", "kosten Menschlichkeit.", "Sie kehrt nur langsam", "zurueck."));
        pages.add(page("Chips", NamedTextColor.DARK_AQUA,
                "Chip in die Hand:", "", "Rechtsklick", "= Faehigkeit 1", "", "Sneak + Rechtsklick", "= Faehigkeit 2", "", "Chips sind an dich", "gebunden."));
        pages.add(page("Energie", NamedTextColor.DARK_AQUA,
                "100 Energie, +2/s.", "Jede Faehigkeit", "kostet Energie und", "hat Cooldown.", "", "Alles trifft Einzelziele", "oder kleine Zonen.", "Kein Ultimate, das", "alle toetet."));
        pages.add(page("Overdrive", NamedTextColor.DARK_RED,
                "Menschlichkeit", "unter 40:", "OVERDRIVE.", "+25% Schaden,", "-15% Cooldown.", "", "unter 20: UNSTABLE.", "15% der Casts setzen", "aus (Glitch).", "Bei 0: Chips tot."));
        for (Implant i : Implant.values()) {
            AbilityDef r = AbilityDef.of(i, false);
            AbilityDef s = AbilityDef.of(i, true);
            Component p = Component.text(i.displayName(), Chips.color(i) == NamedTextColor.YELLOW ? NamedTextColor.GOLD : NamedTextColor.DARK_PURPLE, TextDecoration.BOLD)
                    .append(Component.newline())
                    .append(Component.text(i.part().displayName() + " | " + i.price() + " Eddies | Kap. " + i.capacity(), NamedTextColor.DARK_GRAY))
                    .append(Component.newline())
                    .append(Component.text("Passiv: " + AbilityDef.passive(i), NamedTextColor.BLACK))
                    .append(Component.newline()).append(Component.newline())
                    .append(Component.text("R: " + r.name(), NamedTextColor.DARK_AQUA)).append(Component.newline())
                    .append(Component.text(r.desc(), NamedTextColor.BLACK)).append(Component.newline())
                    .append(Component.text(r.energy() + " Energie, " + r.cooldownSec() + " s", NamedTextColor.DARK_GRAY)).append(Component.newline())
                    .append(Component.text("Sneak+R: " + s.name(), NamedTextColor.DARK_AQUA)).append(Component.newline())
                    .append(Component.text(s.desc(), NamedTextColor.BLACK)).append(Component.newline())
                    .append(Component.text(s.energy() + " Energie, " + s.cooldownSec() + " s", NamedTextColor.DARK_GRAY));
            pages.add(p);
        }
        pages.add(page("Ripperdoc", NamedTextColor.DARK_PURPLE,
                "Rechtsklick auf den", "Ripperdoc.", "Linksklick: einbauen.", "Rechtsklick: ausbauen", "(50% Eddies zurueck).", "",
                "Chip weg? Dort", "ersetzen.", "Therapie: +" + Rules.THERAPY_GAIN, "fuer " + Rules.THERAPY_COST + " Eddies."));
        pages.add(page("Fixer", NamedTextColor.GOLD,
                "Der Fixer gibt Jobs.", "", "Annehmen, dann", Rules.JOB_KILLS_REQUIRED + " Monster", "erledigen, nochmal", "klicken:", "+" + Rules.JOB_REWARD + " Eddies."));
        pages.add(page("Duelle", NamedTextColor.DARK_AQUA,
                "Cyberdeck: Duell", "herausfordern, oder", "Herausforderer-Item", "auf einen Spieler.", "", "Gleiches Kit, Chips", "aus, Extra-Items", "erlaubt.", "Siege: Tab-Liste."));
        pages.add(page("Cyberdeck", NamedTextColor.DARK_AQUA,
                "Das Kompass-Item.", "Rechtsklick:", "Status, Duelle,", "Fixer, Ripperdoc,", "Handbuch.", "", "Alles ohne Befehle."));
        m.addPages(pages.toArray(new Component[0]));
        m.setEnchantmentGlintOverride(false);
        m.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        Models.apply(m, "guide_book");
        it.setItemMeta(m);
        return it;
    }
}
