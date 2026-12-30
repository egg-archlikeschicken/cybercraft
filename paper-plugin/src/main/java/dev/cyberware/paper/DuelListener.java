package dev.cyberware.paper;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

final class DuelListener implements Listener {
    private final CyberwarePlugin plugin;
    private final DuelManager duels;

    DuelListener(CyberwarePlugin plugin, DuelManager duels) {
        this.plugin = plugin;
        this.duels = duels;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        DuelManager.Duel d = duels.of(p);
        if (d == null) return;
        if (d.phase != DuelManager.Phase.FIGHTING) { e.setCancelled(true); return; }
        // Toedlicher Schlag: kein Todesbildschirm, Duell endet sauber
        if (p.getHealth() - e.getFinalDamage() <= 0) {
            e.setCancelled(true);
            duels.end(d, d.opponent(p));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        Entity damager = e.getDamager();
        if (damager instanceof Projectile pr && pr.getShooter() instanceof Entity shooter) damager = shooter;
        Player attacker = damager instanceof Player a ? a : null;
        Player victim = e.getEntity() instanceof Player v ? v : null;
        boolean attackerIn = attacker != null && duels.inDuel(attacker);
        boolean victimIn = victim != null && duels.inDuel(victim);
        if (!attackerIn && !victimIn) return;
        // Nur der Gegner im selben Duell darf treffen
        if (attacker == null || victim == null || duels.of(attacker) != duels.of(victim)) e.setCancelled(true);
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        DuelManager.Duel d = duels.of(e.getPlayer());
        if (d == null || d.phase != DuelManager.Phase.COUNTDOWN) return;
        Location from = e.getFrom();
        Location to = e.getTo();
        if (to == null) return;
        if (from.getX() != to.getX() || from.getZ() != to.getZ()) {
            Location t = from.clone();
            t.setYaw(to.getYaw());
            t.setPitch(to.getPitch());
            e.setTo(t);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) { if (duels.inDuel(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) { if (duels.inDuel(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) { if (duels.inDuel(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && duels.inDuel(p)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        if (!duels.inDuel(e.getPlayer())) return;
        String m = e.getMessage().toLowerCase();
        if (!m.startsWith("/duel")) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("Im Duell geht nur /duel leave.");
        }
    }

    /** Sicherheitsnetz, falls ein Spieler doch stirbt (z. B. /kill). */
    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        DuelManager.Duel d = duels.of(p);
        if (d == null) return;
        e.setKeepInventory(true);
        e.getDrops().clear();
        e.setKeepLevel(true);
        e.setDroppedExp(0);
        e.deathMessage(null);
        duels.end(d, d.opponent(p));
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        if (duels.inDuel(e.getPlayer()) && duels.center() != null) e.setRespawnLocation(duels.center());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { duels.onQuit(e.getPlayer()); }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        // Nach Absturz oder Quit mitten im Duell: Inventar zurueckgeben
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && !duels.inDuel(p) && duels.hasBackup(p.getUniqueId())) {
                duels.restore(p.getUniqueId());
                p.sendMessage("Dein Inventar wurde nach dem Duell wiederhergestellt.");
            }
        }, 5L);
    }

    @EventHandler
    public void onSpawn(CreatureSpawnEvent e) {
        Location c = duels.center();
        if (c != null && e.getLocation().getWorld() == c.getWorld()
                && e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) e.setCancelled(true);
    }
}
