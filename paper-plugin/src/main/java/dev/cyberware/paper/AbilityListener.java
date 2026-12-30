package dev.cyberware.paper;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** Treffer-Effekte der Faehigkeiten: Blutklinge, Zielerfassung, Konterhaltung. */
final class AbilityListener implements Listener {
    private final CyberwarePlugin plugin;

    AbilityListener(CyberwarePlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        long now = System.currentTimeMillis();
        Entity damager = e.getDamager();
        if (damager instanceof Projectile pr && pr.getShooter() instanceof Entity shooter) damager = shooter;
        Player attacker = damager instanceof Player a ? a : null;

        if (attacker != null && e.getEntity() instanceof LivingEntity victim) {
            Neuro.State an = plugin.neuro().of(attacker);
            if (an.bleedUntil > now && e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
                an.bleedUntil = 0;
                plugin.neuro().abilities().bleed(attacker, victim);
            }
            if (an.markUntil > now && victim.getUniqueId().equals(an.mark)) {
                e.setDamage(e.getDamage() + 2.0);
            }
        }
        if (e.getEntity() instanceof Player v) {
            Neuro.State vn = plugin.neuro().of(v);
            if (vn.counterUntil > now) {
                e.setDamage(e.getDamage() * 0.4);
                v.playSound(v.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1f, 1.4f);
                Anim.dust(v.getLocation().add(0, 1, 0), Anim.CYAN, 1.4f, 10, 0.4);
                if (attacker != null) attacker.sendActionBar(Component.text("Konter! Schaden reduziert", NamedTextColor.AQUA));
            }
        }
    }
}
