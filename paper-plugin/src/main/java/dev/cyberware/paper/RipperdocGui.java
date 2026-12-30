package dev.cyberware.paper;

import dev.cyberware.core.Implant;
import dev.cyberware.core.PlayerState;
import dev.cyberware.core.Result;
import dev.cyberware.core.Rules;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Ripperdoc-Shop: eine Zeile pro Koerperteil. Linksklick = einbauen, Rechtsklick = ausbauen. */
final class RipperdocGui implements InventoryHolder {
    private static final int INFO_SLOT = 27;
    private static final int DECK_SLOT = 29;
    private static final int THERAPY_SLOT = 31;
    private static final int CHIPS_SLOT = 33;
    private static final int BOOK_SLOT = 35;
    private final Inventory inv;

    private RipperdocGui() {
        inv = Bukkit.createInventory(this, 36, Component.text("Ripperdoc", NamedTextColor.AQUA));
    }

    @Override public Inventory getInventory() { return inv; }

    static void open(CyberwarePlugin plugin, Player p) {
        RipperdocGui gui = new RipperdocGui();
        gui.render(plugin, p);
        p.openInventory(gui.inv);
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 1.6f);
    }

    private static int slotOf(Implant i) {
        int col = 0;
        for (Implant o : Implant.values()) { if (o == i) break; if (o.part() == i.part()) col++; }
        return i.part().ordinal() * 9 + 2 + col * 2;
    }

    private static Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack named(Material m, String name, NamedTextColor color, List<Component> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(line(name, color));
        meta.lore(lore);
        it.setItemMeta(meta);
        return it;
    }

    void render(CyberwarePlugin plugin, Player p) {
        PlayerState s = plugin.state(p);
        inv.clear();
        for (Implant i : Implant.values()) {
            boolean has = s.has(i);
            ItemStack it = Chips.create(i);
            ItemMeta m = it.getItemMeta();
            List<Component> lore = new ArrayList<>(m.lore());
            lore.add(Component.empty());
            lore.add(line("Preis: " + i.price() + " Eddies", NamedTextColor.YELLOW));
            lore.add(line(has ? "Installiert. Rechtsklick: ausbauen (+" + i.refund() + " Eddies)" : "Linksklick: einbauen", has ? NamedTextColor.GREEN : NamedTextColor.WHITE));
            m.lore(lore);
            it.setItemMeta(m);
            inv.setItem(slotOf(i), it);
        }
        inv.setItem(INFO_SLOT, named(Material.PAPER, "Status", NamedTextColor.GOLD, List.of(
                line("Eddies: " + s.eddies, NamedTextColor.YELLOW),
                line("Kapazitaet: " + s.usedCapacity() + "/" + Rules.MAX_CAPACITY, NamedTextColor.YELLOW),
                line("Menschlichkeit: " + s.humanity + "/" + Rules.MAX_HUMANITY, NamedTextColor.YELLOW))));
        inv.setItem(THERAPY_SLOT, named(Material.GOLDEN_APPLE, "Therapie", NamedTextColor.LIGHT_PURPLE, List.of(
                line("+" + Rules.THERAPY_GAIN + " Menschlichkeit fuer " + Rules.THERAPY_COST + " Eddies", NamedTextColor.GRAY))));
        inv.setItem(CHIPS_SLOT, named(Material.ECHO_SHARD, "Chips ersetzen", NamedTextColor.AQUA, List.of(
                line("Gibt fehlende Chips deiner Implantate zurueck.", NamedTextColor.GRAY))));
        inv.setItem(DECK_SLOT, named(Material.COMPASS, "Cyberdeck ersetzen", NamedTextColor.AQUA, List.of(
                line("Gibt dir ein neues Cyberdeck, falls du keines hast.", NamedTextColor.GRAY))));
        inv.setItem(BOOK_SLOT, named(Material.WRITTEN_BOOK, "Handbuch", NamedTextColor.WHITE, List.of(
                line("Alles ueber Chips, Energie und Duelle.", NamedTextColor.GRAY))));
    }

    void click(CyberwarePlugin plugin, Player p, int slot, boolean rightClick) {
        PlayerState s = plugin.state(p);
        Result r = null;
        Implant changed = null;
        boolean installed = false;
        if (slot == THERAPY_SLOT) {
            r = Rules.therapy(s);
        } else if (slot == CHIPS_SLOT) {
            Chips.ensure(plugin, p);
            r = Result.ok("Chips geprueft.");
        } else if (slot == DECK_SLOT) {
            if (ExtraItems.hasDeck(p)) r = Result.fail("Du hast schon ein Cyberdeck.");
            else { p.getInventory().addItem(ExtraItems.deck()); r = Result.ok("Neues Cyberdeck erhalten."); }
        } else if (slot == BOOK_SLOT) {
            p.closeInventory();
            p.openBook(Guide.create());
            return;
        } else {
            for (Implant i : Implant.values()) {
                if (slotOf(i) != slot) continue;
                installed = !rightClick;
                r = rightClick ? Rules.remove(s, i) : Rules.install(s, i);
                if (r.ok()) changed = i;
                break;
            }
        }
        if (r == null) return;
        plugin.reply(p, r);
        plugin.refresh(p);
        Chips.ensure(plugin, p);
        if (changed != null) {
            if (installed) Anim.install(plugin, p, changed);
            else Anim.remove(plugin, p, changed);
        }
        render(plugin, p);
    }
}
