package dev.cyberware.paper;

import dev.cyberware.core.Implant;
import dev.cyberware.core.PlayerState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/** Chips: das Item zu jedem installierten Implantat. In die Hand nehmen und Rechtsklick benutzt Faehigkeiten. */
final class Chips {
    private static NamespacedKey chipKey;

    private Chips() { }

    static void init(Plugin plugin) { chipKey = new NamespacedKey(plugin, "chip"); }

    static NamedTextColor color(Implant i) {
        return switch (i.part()) {
            case ARMS -> NamedTextColor.LIGHT_PURPLE;
            case SKELETON -> NamedTextColor.AQUA;
            case BRAIN -> NamedTextColor.YELLOW;
        };
    }

    private static Material base(Implant i) {
        return switch (i) {
            case MANTIS_BLADES -> Material.IRON_NUGGET;
            case GORILLA_ARMS -> Material.NETHERITE_SCRAP;
            case BERSERK -> Material.BLAZE_POWDER;
            case TITANIUM_BONES -> Material.QUARTZ;
            case REINFORCED_TENDONS -> Material.LEATHER;
            case FORTIFIED_ANKLES -> Material.COPPER_INGOT;
            case KIROSHI_OPTICS -> Material.PHANTOM_MEMBRANE;
            case SANDEVISTAN -> Material.CLOCK;
            case NEURO_PUMP -> Material.FERMENTED_SPIDER_EYE;
        };
    }

    private static Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    static ItemStack create(Implant i) {
        ItemStack it = new ItemStack(base(i));
        ItemMeta m = it.getItemMeta();
        m.displayName(Component.text("Chip: " + i.displayName(), color(i), TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        lore.add(line("// " + i.displayName().toUpperCase() + "  ·  " + i.part().displayName().toUpperCase(), NamedTextColor.DARK_GRAY));
        lore.add(line("Passiv: " + AbilityDef.passive(i), NamedTextColor.GRAY));
        lore.add(Component.empty());
        for (boolean s : new boolean[] {false, true}) {
            AbilityDef d = AbilityDef.of(i, s);
            lore.add(line((s ? "Sneak + Rechtsklick  " : "Rechtsklick  ") + d.name(), color(i)));
            lore.add(line(d.desc(), NamedTextColor.GRAY));
            lore.add(line(d.energy() + " Energie  ·  " + d.cooldownSec() + " s" + (d.humanity() > 0 ? "  ·  -" + d.humanity() + " Menschlichkeit" : ""), NamedTextColor.DARK_GRAY));
        }
        lore.add(Component.empty());
        lore.add(line("Kapazitaet " + i.capacity() + "  ·  Einbau -" + i.humanityLoss() + " Menschlichkeit", NamedTextColor.DARK_AQUA));
        m.lore(lore);
        m.setEnchantmentGlintOverride(true);
        m.setMaxStackSize(1);
        m.getPersistentDataContainer().set(chipKey, PersistentDataType.STRING, i.name());
        Models.apply(m, "chip_" + i.id());
        it.setItemMeta(m);
        return it;
    }

    static Implant read(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        String s = it.getItemMeta().getPersistentDataContainer().get(chipKey, PersistentDataType.STRING);
        if (s == null) return null;
        try { return Implant.valueOf(s); } catch (IllegalArgumentException e) { return null; }
    }

    static boolean isChip(ItemStack it) { return read(it) != null; }

    /** Gibt fehlende Chips fuer installierte Implantate und entfernt Chips nicht installierter. */
    static void ensure(CyberwarePlugin plugin, Player p) {
        if (plugin.duels().inDuel(p)) return;
        PlayerState s = plugin.state(p);
        PlayerInventory inv = p.getInventory();
        boolean[] present = new boolean[Implant.values().length];
        ItemStack[] contents = inv.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            Implant i = read(contents[slot]);
            if (i == null) continue;
            if (!s.has(i) || present[i.ordinal()]) inv.setItem(slot, null);
            else present[i.ordinal()] = true;
        }
        for (Implant i : s.installed) {
            if (present[i.ordinal()]) continue;
            var left = inv.addItem(create(i));
            if (!left.isEmpty()) p.sendMessage(Component.text("Inventar voll: Chip " + i.displayName() + " fehlt. /ripperdoc chips", NamedTextColor.RED));
        }
    }
}
