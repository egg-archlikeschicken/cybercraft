package dev.cyberware.paper;

import dev.cyberware.core.Implant;
import dev.cyberware.core.PlayerState;
import dev.cyberware.core.Result;
import dev.cyberware.core.Rules;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.persistence.PersistentDataType;

final class CyberListener implements Listener {
    private final CyberwarePlugin plugin;

    CyberListener(CyberwarePlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) { plugin.refresh(e.getPlayer()); }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { plugin.save(); }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        // Ein Tick später, damit der Spieler vollständig respawnt ist
        plugin.getServer().getScheduler().runTask(plugin, () -> plugin.refresh(e.getPlayer()));
    }

    @EventHandler
    public void onKill(EntityDeathEvent e) {
        LivingEntity dead = e.getEntity();
        Player killer = dead.getKiller();
        if (killer == null || !(dead instanceof Monster)) return;
        PlayerState s = plugin.state(killer);
        if (s.has(Implant.NEURO_PUMP)) {
            double max = killer.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
            killer.setHealth(Math.min(max, killer.getHealth() + 2.0));
        }
        if (s.jobActive && s.jobKills < Rules.JOB_KILLS_REQUIRED) {
            Rules.addKill(s);
            killer.sendActionBar(Component.text("[Fixer] Job " + s.jobKills + "/" + Rules.JOB_KILLS_REQUIRED, NamedTextColor.GOLD));
        }
    }

    /** Sneak + F (Hände tauschen) aktiviert die erste bereite aktive Fähigkeit (Sandevistan, dann Berserk). */
    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!p.isSneaking()) return;
        PlayerState s = plugin.state(p);
        Implant[] order = {Implant.SANDEVISTAN, Implant.BERSERK};
        for (Implant i : order) {
            if (!s.has(i)) continue;
            e.setCancelled(true);
            plugin.reply(p, plugin.activate(p, i));
            return;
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
