package dev.cyberware.paper;

import dev.cyberware.core.Implant;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/** Die 18 Faehigkeiten. Bewusst einzelziel- oder kleinflaechig, damit PvP fair bleibt. */
final class Abilities {
    private static final List<PotionEffectType> DEBUFFS = List.of(PotionEffectType.SLOWNESS, PotionEffectType.WEAKNESS,
            PotionEffectType.NAUSEA, PotionEffectType.BLINDNESS, PotionEffectType.MINING_FATIGUE, PotionEffectType.HUNGER,
            PotionEffectType.POISON);

    private final CyberwarePlugin plugin;
    private final Neuro neuro;

    Abilities(CyberwarePlugin plugin, Neuro neuro) {
        this.plugin = plugin;
        this.neuro = neuro;
    }

    // ---------------------------------------------------------------- Zielsuche

    boolean valid(Player caster, Entity e) {
        if (!(e instanceof LivingEntity le) || e instanceof ArmorStand) return false;
        if (e.getUniqueId().equals(caster.getUniqueId())) return false;
        if (e.getPersistentDataContainer().has(plugin.npcKey(), PersistentDataType.STRING)) return false;
        if (le.isInvulnerable() || le.isDead()) return false;
        if (e instanceof Player pl && (pl.getGameMode() == GameMode.SPECTATOR || pl.getGameMode() == GameMode.CREATIVE)) return false;
        return true;
    }

    private List<LivingEntity> near(Player p, Location c, double r) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : c.getWorld().getNearbyEntities(c, r, r, r)) {
            if (valid(p, e) && e.getLocation().distanceSquared(c) <= r * r) out.add((LivingEntity) e);
        }
        return out;
    }

    private List<LivingEntity> inLine(Player p, double len, double width) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : p.getNearbyEntities(len, len, len)) {
            if (!valid(p, e)) continue;
            Vector to = e.getBoundingBox().getCenter().subtract(eye.toVector());
            double along = to.dot(dir);
            if (along < 0 || along > len) continue;
            if (to.subtract(dir.clone().multiply(along)).length() <= width) out.add((LivingEntity) e);
        }
        return out;
    }

    private LivingEntity rayTarget(Player p, double dist) {
        Location eye = p.getEyeLocation();
        RayTraceResult r = p.getWorld().rayTraceEntities(eye, eye.getDirection(), dist, 0.8, e -> valid(p, e));
        return r == null || !(r.getHitEntity() instanceof LivingEntity le) ? null : le;
    }

    private static Vector flat(Player p) {
        Vector v = p.getLocation().getDirection().setY(0);
        if (v.lengthSquared() < 1e-4) v = new Vector(0, 0, 1);
        return v.normalize();
    }

    private static void effect(Player p, PotionEffectType t, int ticks, int amp) {
        p.addPotionEffect(new PotionEffect(t, ticks, amp, false, true, true));
    }

    private static void cleanse(Player p) {
        for (PotionEffectType t : DEBUFFS) p.removePotionEffect(t);
    }

    // ---------------------------------------------------------------- Dispatcher

    void run(Player p, Implant i, boolean sneak, Neuro.State s) {
        switch (i) {
            case MANTIS_BLADES -> { if (!sneak) slash(p); else bleedBlade(p, s); }
            case GORILLA_ARMS -> { if (!sneak) slam(p); else grab(p); }
            case BERSERK -> { if (!sneak) rage(p); else adrenaline(p); }
            case TITANIUM_BONES -> { if (!sneak) titanSkin(p); else pressureWave(p); }
            case REINFORCED_TENDONS -> { if (!sneak) leap(p); else counter(p, s); }
            case FORTIFIED_ANKLES -> { if (!sneak) springBoots(p); else sprint(p); }
            case KIROSHI_OPTICS -> { if (!sneak) scan(p); else markTarget(p, s); }
            case SANDEVISTAN -> { if (!sneak) timeDilation(p); else timeBubble(p); }
            case NEURO_PUMP -> { if (!sneak) neuroBoost(p); else shortCircuit(p); }
        }
    }

    // ---------------------------------------------------------------- Arme

    private void slash(Player p) {
        Location start = p.getLocation().add(0, 1, 0);
        Vector dir = flat(p);
        for (LivingEntity e : inLine(p, 5.0, 1.3)) {
            e.damage(5.0 * neuro.of(p).power, p);
            Anim.dust(e.getLocation().add(0, 1, 0), Anim.RED, 1.5f, 15, 0.3);
        }
        Anim.crescent(plugin, p.getLocation().add(0, 1.1, 0), dir, Anim.MAGENTA);
        p.setVelocity(dir.multiply(1.6).setY(0.1));
        Anim.sound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, 0.8f, 1.5f);
        Anim.sound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.8f);
    }

    private void bleedBlade(Player p, Neuro.State s) {
        s.bleedUntil = System.currentTimeMillis() + 6000;
        Anim.ring(p.getLocation().add(0, 1, 0), 0.8, 16, Anim.RED, 1.3f);
        Anim.dust(p.getLocation().add(0, 1.2, 0), Anim.RED, 1.2f, 10, 0.4);
        Anim.sound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, 1f, 1.8f);
    }

    /** Wird vom Listener aufgerufen, wenn ein Treffer die Blutklinge ausloest. */
    void bleed(Player attacker, LivingEntity victim) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (victim.isDead() || !victim.isValid() || t >= 4) { cancel(); return; }
                victim.damage(1.0);
                Anim.dust(victim.getLocation().add(0, 1, 0), Anim.RED, 1.4f, 12, 0.3);
                t++;
            }
        }.runTaskTimer(plugin, 10L, 20L);
        Anim.sound(victim.getLocation(), Sound.ENTITY_PLAYER_HURT_SWEET_BERRY_BUSH, 1f, 0.7f);
    }

    private void slam(Player p) {
        Location c = p.getLocation();
        for (LivingEntity e : near(p, c, 3.5)) {
            e.damage(4.0 * neuro.of(p).power, p);
            Vector away = e.getLocation().toVector().subtract(c.toVector()).setY(0);
            if (away.lengthSquared() > 1e-4) away.normalize().multiply(0.6);
            e.setVelocity(away.setY(0.7));
        }
        Anim.shockwave(plugin, c.clone().add(0, 0.1, 0), 3.5, 8, Anim.MAGENTA);
        Anim.cracks(c, 3.5);
        c.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(0, 0.2, 0), 60, 1.5, 0.1, 1.5, 0.1, Material.STONE.createBlockData());
        c.getWorld().spawnParticle(Particle.EXPLOSION, c, 1);
        Anim.sound(c, Sound.ENTITY_IRON_GOLEM_ATTACK, 1f, 0.6f);
        Anim.sound(c, Sound.BLOCK_ANVIL_LAND, 0.8f, 0.5f);
    }

    private void grab(Player p) {
        LivingEntity t = rayTarget(p, 10);
        if (t == null) { p.sendActionBar(net.kyori.adventure.text.Component.text("Kein Ziel in Reichweite", net.kyori.adventure.text.format.NamedTextColor.RED)); return; }
        Location from = p.getEyeLocation().add(0, -0.3, 0);
        Location to = t.getLocation().add(0, 1, 0);
        Anim.line(from, to, Color.fromRGB(180, 180, 200), 0.3);
        Vector pull = p.getLocation().toVector().subtract(t.getLocation().toVector());
        if (pull.lengthSquared() > 1e-4) pull.normalize().multiply(1.1);
        t.setVelocity(pull.setY(0.3));
        t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20, 1));
        t.damage(1.0, p);
        Anim.sound(p.getLocation(), Sound.BLOCK_CHAIN_PLACE, 1f, 0.7f);
        Anim.sound(t.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 0.6f, 1.6f);
    }

    private void rage(Player p) {
        for (var e : Implant.BERSERK.activeEffects()) Fx.addEffect(p, e);
        Anim.helix(plugin, p, Anim.RED, 30);
        p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.05);
        Anim.shockwave(plugin, p.getLocation().add(0, 0.1, 0), 3.0, 8, Anim.RED);
        Anim.sound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 0.8f, 0.8f);
    }

    private void adrenaline(Player p) {
        cleanse(p);
        effect(p, PotionEffectType.SPEED, 60, 1);
        Anim.ring(p.getLocation().add(0, 1, 0), 0.9, 20, Anim.GREEN, 1.3f);
        p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 1.8, 0), 3, 0.3, 0.2, 0.3, 0);
        Anim.sound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.8f);
    }

    // ---------------------------------------------------------------- Skelett

    private void titanSkin(Player p) {
        effect(p, PotionEffectType.ABSORPTION, 160, 0);
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!p.isOnline()) { cancel(); return; }
                Anim.dome(p.getLocation().add(0, 0.9, 0), 1.2, Anim.CYAN, 14);
                if (++t > 10) cancel();
            }
        }.runTaskTimer(plugin, 0L, 2L);
        Anim.sound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1f, 0.6f);
        Anim.sound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.7f, 1.4f);
    }

    private void pressureWave(Player p) {
        Location c = p.getLocation();
        for (LivingEntity e : near(p, c, 4.0)) {
            Vector away = e.getLocation().toVector().subtract(c.toVector()).setY(0);
            if (away.lengthSquared() < 1e-4) away = new Vector(1, 0, 0);
            e.setVelocity(away.normalize().multiply(1.4).setY(0.35));
        }
        Anim.shockwave(plugin, c.clone().add(0, 0.2, 0), 4.0, 8, Anim.CYAN);
        c.getWorld().spawnParticle(Particle.POOF, c.clone().add(0, 1, 0), 25, 0.8, 0.4, 0.8, 0.1);
        Anim.sound(c, Sound.ENTITY_IRON_GOLEM_HURT, 1f, 0.5f);
        Anim.sound(c, Sound.BLOCK_PISTON_EXTEND, 1f, 0.6f);
    }

    private void leap(Player p) {
        Vector v = flat(p).multiply(1.1).setY(0.95);
        p.setVelocity(v);
        effect(p, PotionEffectType.SLOW_FALLING, 50, 0);
        Anim.trail(plugin, p, Anim.CYAN, 20);
        Anim.sound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 0.8f, 1.5f);
        p.getWorld().spawnParticle(Particle.POOF, p.getLocation(), 15, 0.3, 0.1, 0.3, 0.05);
    }

    private void counter(Player p, Neuro.State s) {
        s.counterUntil = System.currentTimeMillis() + 2500;
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!p.isOnline()) { cancel(); return; }
                Anim.ring(p.getLocation().add(0, 2.2, 0), 0.5, 10, Anim.CYAN, 1.2f);
                Anim.ring(p.getLocation().add(0, 0.2, 0), 0.9, 14, Anim.CYAN, 1.0f);
                if (++t > 8) cancel();
            }
        }.runTaskTimer(plugin, 0L, 6L);
        Anim.sound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1f, 1.2f);
    }

    private void springBoots(Player p) {
        effect(p, PotionEffectType.JUMP_BOOST, 100, 2);
        Anim.ring(p.getLocation().add(0, 0.1, 0), 0.7, 14, Anim.CYAN, 1.3f);
        Anim.sound(p.getLocation(), Sound.BLOCK_PISTON_EXTEND, 0.8f, 1.6f);
    }

    private void sprint(Player p) {
        effect(p, PotionEffectType.SPEED, 140, 0);
        Anim.trail(plugin, p, Anim.CYAN, 140);
        Anim.sound(p.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 0.8f, 1.6f);
    }

    // ---------------------------------------------------------------- Gehirn

    private void scan(Player p) {
        Location c = p.getLocation();
        Anim.shockwave(plugin, c.clone().add(0, 0.2, 0), 20, 14, Anim.YELLOW);
        Anim.sound(c, Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 2f);
        Anim.sound(c, Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.8f);
        for (LivingEntity e : near(p, c, 20)) {
            if (e instanceof Player || e instanceof Monster) {
                e.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 120, 0, false, false, false));
                if (e instanceof Player target) target.sendActionBar(net.kyori.adventure.text.Component.text("Du wurdest gescannt!", net.kyori.adventure.text.format.NamedTextColor.YELLOW));
            }
        }
    }

    private void markTarget(Player p, Neuro.State s) {
        LivingEntity t = rayTarget(p, 30);
        if (t == null) { p.sendActionBar(net.kyori.adventure.text.Component.text("Kein Ziel erfasst", net.kyori.adventure.text.format.NamedTextColor.RED)); return; }
        s.mark = t.getUniqueId();
        s.markUntil = System.currentTimeMillis() + 8000;
        t.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 160, 0, false, false, false));
        Anim.line(p.getEyeLocation().add(0, -0.2, 0), t.getLocation().add(0, 1, 0), Anim.YELLOW, 0.4);
        Anim.ring(t.getLocation().add(0, 1, 0), 0.8, 16, Anim.RED, 1.3f);
        Anim.sound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.5f);
    }

    private void timeDilation(Player p) {
        for (var e : Implant.SANDEVISTAN.activeEffects()) Fx.addEffect(p, e);
        Anim.afterimages(plugin, p, 120, Anim.CYAN, Anim.MAGENTA);
        Anim.shockwave(plugin, p.getLocation().add(0, 0.1, 0), 2.5, 8, Anim.CYAN);
        Anim.sound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.4f);
        Anim.sound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 1.2f);
    }

    private void timeBubble(Player p) {
        Location c = p.getLocation().add(0, 1, 0);
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!p.isOnline()) { cancel(); return; }
                Anim.dome(c, 5.0, t % 2 == 0 ? Anim.CYAN : Anim.MAGENTA, 30);
                if (t % 20 == 0) {
                    for (LivingEntity e : near(p, c, 5.0)) {
                        e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 1));
                        e.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 30, 0));
                    }
                }
                t += 4;
                if (t >= 60) cancel();
            }
        }.runTaskTimer(plugin, 0L, 4L);
        Anim.sound(c, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1f, 1.5f);
        Anim.sound(c, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.5f, 1.8f);
    }

    private void neuroBoost(Player p) {
        cleanse(p);
        effect(p, PotionEffectType.REGENERATION, 100, 1);
        Anim.helix(plugin, p, Anim.YELLOW, 24);
        p.getWorld().spawnParticle(Particle.ENCHANT, p.getLocation().add(0, 1.5, 0), 40, 0.5, 0.5, 0.5, 0.5);
        Anim.sound(p.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 1.4f);
        Anim.sound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
    }

    private void shortCircuit(Player p) {
        LivingEntity t = rayTarget(p, 12);
        if (t == null) { p.sendActionBar(net.kyori.adventure.text.Component.text("Kein Ziel in Reichweite", net.kyori.adventure.text.format.NamedTextColor.RED)); return; }
        Anim.branchLightning(p.getEyeLocation().add(0, -0.2, 0), t.getLocation().add(0, 1, 0));
        t.damage(2.0 * neuro.of(p).power, p);
        t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20, 1));
        if (t instanceof Player tp) {
            neuro.of(tp).silencedUntil = System.currentTimeMillis() + 5000;
            tp.sendActionBar(net.kyori.adventure.text.Component.text("KURZSCHLUSS! Deine Chips sind 5 s gesperrt", net.kyori.adventure.text.format.NamedTextColor.RED));
        }
        t.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, t.getLocation().add(0, 1, 0), 40, 0.4, 0.6, 0.4, 0.3);
        Anim.sound(t.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.5f, 1.8f);
        Anim.sound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1f, 1.8f);
    }
}
