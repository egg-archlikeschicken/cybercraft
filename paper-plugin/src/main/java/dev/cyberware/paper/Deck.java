package dev.cyberware.paper;

import dev.cyberware.core.BodyPart;
import dev.cyberware.core.Implant;
import dev.cyberware.core.PlayerState;
import dev.cyberware.core.Psychosis;
import dev.cyberware.core.Result;
import dev.cyberware.core.Rules;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;

/** Das Cyberdeck: ein Item, das alle Funktionen als Menue bietet. Kein Befehl noetig. */
final class Deck {
    private Deck() { }

    private static Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    static ItemStack icon(Material m, String name, NamedTextColor color, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(line(name, color));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(line(s, NamedTextColor.GRAY));
        meta.lore(l);
        it.setItemMeta(meta);
        return it;
    }

    private static void click(Player p) { p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.4f); }

    // ---------------------------------------------------------------- Hauptmenue

    static void main(CyberwarePlugin plugin, Player p) {
        PlayerState s = plugin.state(p);
        DuelManager duels = plugin.duels();
        Menu m = new Menu(36, Component.text("Cyberdeck", NamedTextColor.AQUA));

        List<String> status = new ArrayList<>();
        status.add("Eddies: " + s.eddies);
        status.add("Menschlichkeit: " + s.humanity + "/" + Rules.MAX_HUMANITY + " (" + Psychosis.of(s.humanity).displayName() + ")");
        status.add("Kapazitaet: " + s.usedCapacity() + "/" + Rules.MAX_CAPACITY);
        for (BodyPart part : BodyPart.values()) {
            StringBuilder sb = new StringBuilder(part.displayName() + ": ");
            boolean any = false;
            for (Implant i : s.installed) if (i.part() == part) { sb.append(i.displayName()).append(", "); any = true; }
            status.add(any ? sb.substring(0, sb.length() - 2) : sb + "-");
        }
        status.add("Duelle: " + s.wins + " Siege, " + s.losses + " Niederlagen");
        m.button(10, icon(Material.PAPER, "Status", NamedTextColor.GOLD, status.toArray(new String[0])), null);

        if (duels.inDuel(p)) {
            m.button(13, icon(Material.BARRIER, "Duell aufgeben", NamedTextColor.RED, "Du verlierst das Duell."), e -> {
                p.closeInventory();
                duels.forfeit(p);
            });
            m.open(p);
            return;
        }

        Player pending = duels.pendingFrom(p);
        if (pending != null) {
            m.button(4, icon(Material.LIME_CONCRETE, "Duell von " + pending.getName() + " annehmen", NamedTextColor.GREEN, "Klicken zum Annehmen."), e -> {
                p.closeInventory();
                duels.accept(p);
            });
        }
        m.button(12, icon(Material.DIAMOND_SWORD, "Duell herausfordern", NamedTextColor.RED, "Waehle einen Spieler fuer ein faires 1v1."), e -> { click(p); players(plugin, p); });
        m.button(14, icon(Material.WRITTEN_BOOK, "Handbuch", NamedTextColor.WHITE, "Chips, Energie, Overdrive, Duelle."), e -> { p.closeInventory(); p.openBook(Guide.create()); });
        m.button(16, icon(Material.ECHO_SHARD, "Chips ersetzen", NamedTextColor.AQUA, "Gibt fehlende Chips deiner Implantate zurueck."), e -> {
            Chips.ensure(plugin, p);
            p.sendActionBar(Component.text("Chips geprueft.", NamedTextColor.GREEN));
            click(p);
        });

        String fixerState = !s.jobActive ? "Kein Job. Klicken zum Annehmen."
                : s.jobKills >= Rules.JOB_KILLS_REQUIRED ? "Fertig! Klicken zum Abholen (" + Rules.JOB_REWARD + " Eddies)."
                : "Fortschritt: " + s.jobKills + "/" + Rules.JOB_KILLS_REQUIRED + " Monster.";
        m.button(20, icon(Material.GOLD_INGOT, "Fixer-Job", NamedTextColor.GOLD,
                Rules.JOB_KILLS_REQUIRED + " Monster toeten = " + Rules.JOB_REWARD + " Eddies.", fixerState), e -> {
            Result r = s.jobActive ? Rules.completeJob(s) : Rules.acceptJob(s);
            plugin.reply(p, r);
            click(p);
            main(plugin, p);
        });
        m.button(22, icon(Material.EMERALD, "Ripperdoc", NamedTextColor.LIGHT_PURPLE, "Implantate kaufen und Therapie.", "Oder rechtsklicke den Ripperdoc-NPC."), e -> { click(p); RipperdocGui.open(plugin, p); });

        if (p.hasPermission("cyberware.admin")) {
            m.button(35, icon(Material.COMMAND_BLOCK, "Admin", NamedTextColor.DARK_RED, "Arena, NPCs, Eddies."), e -> { click(p); admin(plugin, p); });
        }
        m.open(p);
    }

    // ---------------------------------------------------------------- Spielerauswahl

    static void players(CyberwarePlugin plugin, Player p) {
        Menu m = new Menu(54, Component.text("Wen herausfordern?", NamedTextColor.RED));
        int slot = 0;
        for (Player other : plugin.getServer().getOnlinePlayers()) {
            if (other.getUniqueId().equals(p.getUniqueId()) || plugin.duels().inDuel(other) || slot >= 45) continue;
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(other);
            PlayerState os = plugin.state(other);
            meta.displayName(line(other.getName(), NamedTextColor.AQUA));
            meta.lore(List.of(line(os.wins + " Siege, " + os.losses + " Niederlagen", NamedTextColor.GRAY), line("Klicken zum Herausfordern", NamedTextColor.WHITE)));
            head.setItemMeta(meta);
            m.button(slot++, head, e -> { p.closeInventory(); plugin.duels().challenge(p, other); });
        }
        if (slot == 0) m.button(22, icon(Material.BARRIER, "Niemand online", NamedTextColor.GRAY, "Es ist kein anderer Spieler verfuegbar."), null);
        m.button(49, icon(Material.ARROW, "Zurueck", NamedTextColor.WHITE), e -> { click(p); main(plugin, p); });
        m.open(p);
    }

    // ---------------------------------------------------------------- Anfrage

    static void challenge(CyberwarePlugin plugin, Player to, Player from) {
        Menu m = new Menu(9, Component.text("Duell-Anfrage", NamedTextColor.RED));
        m.button(2, icon(Material.LIME_CONCRETE, "Annehmen", NamedTextColor.GREEN, "1v1 gegen " + from.getName()), e -> { to.closeInventory(); plugin.duels().accept(to); });
        m.button(4, icon(Material.DIAMOND_SWORD, from.getName() + " fordert dich heraus", NamedTextColor.AQUA, "Gleiches Kit, keine Chips."), null);
        m.button(6, icon(Material.RED_CONCRETE, "Ablehnen", NamedTextColor.RED), e -> { to.closeInventory(); plugin.duels().decline(to); });
        m.open(to);
        to.playSound(to.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.5f);
    }

    // ---------------------------------------------------------------- Admin

    static void admin(CyberwarePlugin plugin, Player p) {
        Menu m = new Menu(36, Component.text("Cyberdeck: Admin", NamedTextColor.DARK_RED));
        m.button(10, icon(Material.GRASS_BLOCK, "Arena (neu) bauen", NamedTextColor.GREEN, "Baut die Duell-Arena neu und bringt dich hin."), e -> { p.closeInventory(); plugin.buildArena(p); });
        m.button(12, icon(Material.ENDER_PEARL, "Zur Arena (Creative)", NamedTextColor.AQUA, "Zum Umbauen."), e -> {
            Location c = plugin.duels().center();
            p.closeInventory();
            if (c == null) { p.sendMessage(Component.text("Noch keine Arena. Erst bauen.", NamedTextColor.RED)); return; }
            p.setGameMode(GameMode.CREATIVE);
            p.teleport(c);
        });
        m.button(14, icon(Material.RED_BED, "Zurueck zum Spawn (Survival)", NamedTextColor.WHITE), e -> {
            p.closeInventory();
            p.teleport(plugin.getServer().getWorlds().get(0).getSpawnLocation());
            p.setGameMode(GameMode.SURVIVAL);
        });
        m.button(16, icon(Material.EMERALD, "+1000 Eddies fuer dich", NamedTextColor.YELLOW), e -> {
            plugin.state(p).eddies += 1000;
            click(p);
            p.sendActionBar(Component.text("+1000 Eddies", NamedTextColor.YELLOW));
        });
        m.button(19, icon(Material.VILLAGER_SPAWN_EGG, "Ripperdoc-Spawner", NamedTextColor.LIGHT_PURPLE, "Gibt dir ein Item: Rechtsklick auf Block setzt den NPC."), e -> {
            p.getInventory().addItem(ExtraItems.spawner(CyberwarePlugin.NPC_RIPPERDOC));
            click(p);
        });
        m.button(21, icon(Material.VILLAGER_SPAWN_EGG, "Fixer-Spawner", NamedTextColor.GOLD, "Gibt dir ein Item: Rechtsklick auf Block setzt den NPC."), e -> {
            p.getInventory().addItem(ExtraItems.spawner(CyberwarePlugin.NPC_FIXER));
            click(p);
        });
        m.button(23, icon(Material.TNT, "NPCs in der Naehe entfernen", NamedTextColor.RED, "Entfernt Ripperdoc und Fixer im Umkreis von 6 Bloecken."), e -> {
            int n = plugin.removeNearbyNpcs(p);
            p.sendActionBar(Component.text(n + " NPC(s) entfernt.", NamedTextColor.GREEN));
            click(p);
        });
        m.button(31, icon(Material.ARROW, "Zurueck", NamedTextColor.WHITE), e -> { click(p); main(plugin, p); });
        m.open(p);
    }
}
