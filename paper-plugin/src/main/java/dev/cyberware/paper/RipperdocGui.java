package dev.cyberware.paper;

import dev.cyberware.core.BodyPart;
import dev.cyberware.core.Implant;
import dev.cyberware.core.PlayerState;
import dev.cyberware.core.Result;
import dev.cyberware.core.Rules;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Shop-Oberfläche: Zeile pro Körperteil, Linksklick = installieren, Rechtsklick = ausbauen. */
final class RipperdocGui implements InventoryHolder {
    private static final int THERAPY_SLOT = 31;
    private static final int INFO_SLOT = 27;
    private final Inventory inv;

    private RipperdocGui() {
        inv = Bukkit.createInventory(this, 36, Component.text("Ripperdoc"));
    }

    @Override public Inventory getInventory() { return inv; }

    static void open(CyberwarePlugin plugin, Player p) {
        RipperdocGui gui = new RipperdocGui();
        gui.render(plugin, p);
        p.openInventory(gui.inv);
    }

    private static int slotOf(Implant i) {
        int row = i.part().ordinal();
        int col = 0;
        for (Implant o : Implant.values()) { if (o == i) break; if (o.part() == i.part()) col++; }
        return row * 9 + 2 + col * 2;
    }

    private static Material icon(Implant i) {
        return switch (i) {
            case MANTIS_BLADES -> Material.IRON_SWORD;
            case GORILLA_ARMS -> Material.IRON_BLOCK;
            case BERSERK -> Material.REDSTONE;
            case TITANIUM_BONES -> Material.BONE;
            case REINFORCED_TENDONS -> Material.STRING;
            case FORTIFIED_ANKLES -> Material.IRON_BOOTS;
            case KIROSHI_OPTICS -> Material.SPYGLASS;
            case SANDEVISTAN -> Material.CLOCK;
            case NEURO_PUMP -> Material.GLISTERING_MELON_SLICE;
        };
    }

    private static Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    void render(CyberwarePlugin plugin, Player p) {
        PlayerState s = plugin.state(p);
        inv.clear();
        for (Implant i : Implant.values()) {
            boolean has = s.has(i);
            ItemStack it = new ItemStack(icon(i));
            ItemMeta m = it.getItemMeta();
            m.displayName(line((has ? "✔ " : "") + i.displayName(), has ? NamedTextColor.GREEN : NamedTextColor.AQUA));
            List<Component> lore = new ArrayList<>();
            lore.add(line(i.part().displayName(), NamedTextColor.DARK_GRAY));
            lore.add(line(i.description(), NamedTextColor.GRAY));
            lore.add(line("Preis: " + i.price() + " Eddies | Kapazität: " + i.capacity()
                    + " | -" + i.humanityLoss() + " Menschlichkeit", NamedTextColor.YELLOW));
            lore.add(line(has ? "Rechtsklick: ausbauen (+" + i.refund() + " Eddies)" : "Linksklick: installieren", NamedTextColor.WHITE));
            m.lore(lore);
            it.setItemMeta(m);
            inv.setItem(slotOf(i), it);
        }
        ItemStack info = new ItemStack(Material.PAPER);
        ItemMeta im = info.getItemMeta();
        im.displayName(line("Status", NamedTextColor.GOLD));
        im.lore(List.of(
                line("Eddies: " + s.eddies, NamedTextColor.YELLOW),
                line("Kapazität: " + s.usedCapacity() + "/" + Rules.MAX_CAPACITY, NamedTextColor.YELLOW),
                line("Menschlichkeit: " + s.humanity + "/" + Rules.MAX_HUMANITY, NamedTextColor.YELLOW)));
        info.setItemMeta(im);
        inv.setItem(INFO_SLOT, info);

        ItemStack therapy = new ItemStack(Material.GOLDEN_APPLE);
        ItemMeta tm = therapy.getItemMeta();
        tm.displayName(line("Therapie", NamedTextColor.LIGHT_PURPLE));
        tm.lore(List.of(line("+" + Rules.THERAPY_GAIN + " Menschlichkeit für " + Rules.THERAPY_COST + " Eddies", NamedTextColor.GRAY)));
        therapy.setItemMeta(tm);
        inv.setItem(THERAPY_SLOT, therapy);
    }

    void click(CyberwarePlugin plugin, Player p, int slot, boolean rightClick) {
        PlayerState s = plugin.state(p);
        Result r = null;
        if (slot == THERAPY_SLOT) {
            r = Rules.therapy(s);
        } else {
            for (Implant i : Implant.values()) {
                if (slotOf(i) != slot) continue;
                r = rightClick ? Rules.remove(s, i) : Rules.install(s, i);
                break;
            }
        }
        if (r == null) return;
        plugin.reply(p, r);
        plugin.refresh(p);
        render(plugin, p);
    }
}
