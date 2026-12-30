package dev.cyberware.paper;

import dev.cyberware.core.Implant;
import dev.cyberware.core.PlayerState;
import dev.cyberware.core.Result;
import dev.cyberware.core.Rules;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.persistence.PersistentDataType;

final class CyberListener implements Listener {
    private final CyberwarePlugin plugin;
    private final NamespacedKey welcomeKey;
    private final NamespacedKey deckKey;

    CyberListener(CyberwarePlugin plugin) {
        this.plugin = plugin;
        this.welcomeKey = new NamespacedKey(plugin, "welcome");
        this.deckKey = new NamespacedKey(plugin, "welcome_deck");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.refresh(p);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            Models.send(plugin, p);
            Chips.ensure(plugin, p);
            if (!p.getPersistentDataContainer().has(deckKey, PersistentDataType.BYTE)) {
                p.getPersistentDataContainer().set(deckKey, PersistentDataType.BYTE, (byte) 1);
                if (!ExtraItems.hasDeck(p)) p.getInventory().addItem(ExtraItems.deck());
            }
            if (!p.getPersistentDataContainer().has(welcomeKey, PersistentDataType.BYTE)) {
                p.getPersistentDataContainer().set(welcomeKey, PersistentDataType.BYTE, (byte) 1);
                p.getInventory().addItem(Guide.create(), ExtraItems.challenger());
                p.sendMessage(Component.text("Willkommen bei Cyberware! Dein Cyberdeck (Kompass) oeffnet alles per Rechtsklick.", NamedTextColor.AQUA));
            }
        }, 40L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.neuro().remove(e.getPlayer());
        plugin.save();
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            plugin.refresh(p);
            Chips.ensure(plugin, p);
            if (!plugin.duels().inDuel(p) && !ExtraItems.hasDeck(p)) p.getInventory().addItem(ExtraItems.deck());
        });
    }

    /** Chips bleiben beim Tod beim Spieler (kommen am Respawn zurueck) und koennen nicht gedroppt werden. */
    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        if (plugin.duels().inDuel(e.getEntity())) return;
        e.getDrops().removeIf(it -> Chips.isChip(it) || ExtraItems.isDeck(it));
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        if (Chips.isChip(e.getItemDrop().getItemStack()) || ExtraItems.isDeck(e.getItemDrop().getItemStack())) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(Component.text("Chips und Cyberdeck sind an dich gebunden.", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onKill(EntityDeathEvent e) {
        LivingEntity dead = e.getEntity();
        Player killer = dead.getKiller();
        if (killer == null || !(dead instanceof Monster)) return;
        PlayerState s = plugin.state(killer);
        if (s.has(Implant.NEURO_PUMP)) {
            double max = ExtraItems.maxHealth(killer);
            killer.setHealth(Math.min(max, killer.getHealth() + 2.0));
        }
        if (s.jobActive && s.jobKills < Rules.JOB_KILLS_REQUIRED) {
            Rules.addKill(s);
            killer.sendActionBar(Component.text("[Fixer] Job " + s.jobKills + "/" + Rules.JOB_KILLS_REQUIRED, NamedTextColor.GOLD));
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent e) {
        Entity entity = e.getRightClicked();
        String npc = entity.getPersistentDataContainer().get(plugin.npcKey(), PersistentDataType.STRING);
        if (npc == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (npc.equals(CyberwarePlugin.NPC_RIPPERDOC)) {
            RipperdocGui.open(plugin, p);
        } else {
            PlayerState s = plugin.state(p);
            Result r = s.jobActive ? Rules.completeJob(s) : Rules.acceptJob(s);
            plugin.reply(p, r);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof RipperdocGui gui)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getInventory()) return;
        gui.click(plugin, p, e.getSlot(), e.isRightClick());
    }
}
