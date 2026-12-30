package dev.cyberware.paper;

import dev.cyberware.core.BodyPart;
import dev.cyberware.core.Implant;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/** Partikel- und Sound-Animationen im Cyberpunk-Stil (Neon: Magenta, Cyan, Gelb). */
final class Anim {
    static final Color MAGENTA = Color.fromRGB(255, 40, 190);
    static final Color CYAN = Color.fromRGB(0, 229, 255);
    static final Color YELLOW = Color.fromRGB(255, 225, 40);
    static final Color RED = Color.fromRGB(255, 60, 60);
    static final Color GREEN = Color.fromRGB(60, 255, 130);
    static final Color WHITE = Color.fromRGB(235, 245, 255);
    private static final Random RND = new Random();

    private Anim() { }

    static Color of(Implant i) {
        BodyPart part = i.part();
        return part == BodyPart.ARMS ? MAGENTA : part == BodyPart.SKELETON ? CYAN : YELLOW;
    }

    static void dust(Location l, Color c, float size, int count, double spread) {
        l.getWorld().spawnParticle(Particle.DUST, l, count, spread, spread, spread, 0, new Particle.DustOptions(c, size));
    }

    private static Color complement(Color c) { return c.equals(MAGENTA) ? CYAN : MAGENTA; }

    /** Chromatic Split: zwei versetzte Farbkopien wie ein Bildfehler. */
    static void glitch(Location l, double offset, int count) {
        dust(l.clone().add(offset, 0, 0), CYAN, 1.2f, count, 0.15);
        dust(l.clone().add(-offset, 0, 0), MAGENTA, 1.2f, count, 0.15);
        l.getWorld().spawnParticle(Particle.END_ROD, l, 1, 0.1, 0.1, 0.1, 0);
    }

    static void glitchBurst(Player p) {
        Location c = p.getLocation().add(0, 1, 0);
        for (int i = 0; i < 6; i++) glitch(c.clone().add((RND.nextDouble() - 0.5) * 1.2, (RND.nextDouble() - 0.5) * 1.6, (RND.nextDouble() - 0.5) * 1.2), 0.25, 3);
        c.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, c, 20, 0.4, 0.7, 0.4, 0.2);
        sound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
        sound(p.getLocation(), Sound.ENTITY_ENDERMAN_HURT, 0.6f, 0.5f);
    }

    /** Abzugs-Effekt bei jedem Cast: Scanline wandert von den Fuessen zum Kopf. */
    static void castScan(Plugin plugin, Player p, Color c) {
        sound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.9f, 0.6f);
        sound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.7f);
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!p.isOnline()) { cancel(); return; }
                Location l = p.getLocation().add(0, t * 0.36, 0);
                ring(l, 0.75, 14, c, 1.1f);
                ring(l.clone().add(0, 0.06, 0), 0.7, 10, complement(c), 0.9f);
                if (++t > 5) cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Mondsichel-Schnitt vor dem Spieler. */
    static void crescent(Plugin plugin, Location origin, Vector dir, Color c) {
        Vector d = dir.clone().normalize();
        double base = Math.atan2(d.getZ(), d.getX());
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                double sweep = Math.toRadians(-70 + 140.0 * t / 5);
                for (double r = 1.6; r <= 2.4; r += 0.4) {
                    for (int k = 0; k < 4; k++) {
                        double a = base + sweep - Math.toRadians(k * 7);
                        Location at = origin.clone().add(Math.cos(a) * r, 0.1 * k, Math.sin(a) * r);
                        dust(at, k < 2 ? c : complement(c), 1.5f - k * 0.2f, 1, 0);
                    }
                }
                origin.getWorld().spawnParticle(Particle.SWEEP_ATTACK, origin.clone().add(Math.cos(base + sweep) * 2.0, 0, Math.sin(base + sweep) * 2.0), 1, 0, 0, 0, 0);
                if (++t > 5) cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Risse im Boden, strahlenfoermig. */
    static void cracks(Location c, double r) {
        for (int k = 0; k < 9; k++) {
            double a = k * 2 * Math.PI / 9 + RND.nextDouble() * 0.3;
            double wobble = 0;
            for (double d = 0.6; d <= r; d += 0.35) {
                wobble += (RND.nextDouble() - 0.5) * 0.25;
                Location at = c.clone().add(Math.cos(a) * d - Math.sin(a) * wobble, 0.1, Math.sin(a) * d + Math.cos(a) * wobble);
                dust(at, Color.fromRGB(40, 40, 55), 1.2f, 1, 0);
                if (RND.nextInt(3) == 0) at.getWorld().spawnParticle(Particle.CRIT, at, 1, 0.05, 0.05, 0.05, 0.02);
            }
        }
    }

    /** Hauptblitz mit zwei Abzweigungen. */
    static void branchLightning(Location a, Location b) {
        lightning(a, b);
        Vector dir = b.toVector().subtract(a.toVector());
        for (int k = 0; k < 2; k++) {
            Location mid = a.clone().add(dir.clone().multiply(0.35 + 0.3 * k));
            Location end = mid.clone().add((RND.nextDouble() - 0.5) * 2.2, (RND.nextDouble() - 0.2) * 1.4, (RND.nextDouble() - 0.5) * 2.2);
            lightning(mid, end);
        }
    }

    static void ring(Location center, double r, int points, Color c, float size) {
        for (int i = 0; i < points; i++) {
            double a = i * 2 * Math.PI / points;
            dust(center.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r), c, size, 1, 0);
        }
    }

    /** Sich ausbreitender Ring (Schockwelle). */
    static void shockwave(Plugin plugin, Location center, double maxR, int ticks, Color c) {
        Location base = center.clone();
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                t++;
                double r = maxR * t / ticks;
                ring(base, r, (int) Math.max(12, r * 10), c, 1.3f);
                ring(base.clone().add(0, 0.08, 0), r * 0.93, (int) Math.max(10, r * 8), complement(c), 1.0f);
                if (t % 2 == 0) base.getWorld().spawnParticle(Particle.END_ROD, base.clone().add(0, 0.1, 0), 3, r * 0.4, 0, r * 0.4, 0.01);
                if (t >= ticks) cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    static void line(Location a, Location b, Color c, double step) {
        Vector dir = b.toVector().subtract(a.toVector());
        double len = dir.length();
        if (len < 0.01) return;
        dir.normalize().multiply(step);
        Location cur = a.clone();
        for (double d = 0; d < len; d += step) {
            dust(cur, c, 1.1f, 1, 0);
            cur.add(dir);
        }
    }

    static void lightning(Location a, Location b) {
        Vector dir = b.toVector().subtract(a.toVector());
        double len = dir.length();
        if (len < 0.1) return;
        dir.normalize();
        Location cur = a.clone();
        for (double d = 0; d < len; d += 0.4) {
            cur.add(dir.clone().multiply(0.4)).add((RND.nextDouble() - 0.5) * 0.35, (RND.nextDouble() - 0.5) * 0.35, (RND.nextDouble() - 0.5) * 0.35);
            cur.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, cur, 2, 0.05, 0.05, 0.05, 0.02);
            dust(cur, CYAN, 0.9f, 1, 0);
        }
    }

    static void dome(Location center, double r, Color c, int count) {
        for (int i = 0; i < count; i++) {
            double theta = RND.nextDouble() * 2 * Math.PI;
            double phi = Math.acos(RND.nextDouble());
            dust(center.clone().add(r * Math.sin(phi) * Math.cos(theta), r * Math.cos(phi), r * Math.sin(phi) * Math.sin(theta)), c, 1.0f, 1, 0);
        }
    }

    static void helix(Plugin plugin, Player p, Color c, int ticks) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!p.isOnline()) { cancel(); return; }
                double y = 2.0 * t / ticks;
                for (int strand = 0; strand < 2; strand++) {
                    double a = t * 0.5 + strand * Math.PI;
                    dust(p.getLocation().add(Math.cos(a) * 0.9, y, Math.sin(a) * 0.9), c, 1.2f, 1, 0);
                }
                if (++t > ticks) cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Nachbilder: Silhouetten bleiben an frueheren Positionen stehen. */
    static void afterimages(Plugin plugin, Player p, int ticks, Color a, Color b) {
        Deque<Location> trail = new ArrayDeque<>();
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!p.isOnline() || p.isDead()) { cancel(); return; }
                trail.addLast(p.getLocation());
                if (trail.size() > 5) {
                    Location old = trail.removeFirst();
                    Color c = (t / 4) % 2 == 0 ? a : b;
                    for (double y = 0; y <= 1.8; y += 0.3) dust(old.clone().add(0, y, 0), c, 1.3f, 2, 0.12);
                }
                t += 2;
                if (t > ticks) cancel();
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    static void trail(Plugin plugin, Player p, Color c, int ticks) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!p.isOnline()) { cancel(); return; }
                dust(p.getLocation().add(0, 0.2, 0), c, 1.4f, 4, 0.2);
                p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 0.5, 0), 1, 0.2, 0.3, 0.2, 0);
                if (++t > ticks) cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    static void sound(Location l, Sound s, float vol, float pitch) {
        l.getWorld().playSound(l, s, vol, pitch);
    }

    static void title(Player p, Component main, Component sub) {
        p.showTitle(Title.title(main, sub, Title.Times.times(Duration.ofMillis(150), Duration.ofMillis(1800), Duration.ofMillis(500))));
    }

    /** Operations-Animation nach dem Einbau eines Implantats. */
    static void install(Plugin plugin, Player p, Implant i) {
        Color c = of(i);
        title(p, Component.text("IMPLANTAT INSTALLIERT", NamedTextColor.AQUA, TextDecoration.BOLD),
                Component.text(i.displayName(), Chips.color(i)));
        helix(plugin, p, c, 40);
        sound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 1.6f);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> sound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 0.6f), 10L);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> sound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.9f), 20L);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 50, 0.4, 0.8, 0.4, 0.15);
            shockwave(plugin, p.getLocation().add(0, 0.1, 0), 3.0, 10, c);
            sound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 0.7f, 1.8f);
        }, 40L);
    }

    static void remove(Plugin plugin, Player p, Implant i) {
        title(p, Component.text("IMPLANTAT AUSGEBAUT", NamedTextColor.GRAY, TextDecoration.BOLD), Component.text(i.displayName(), NamedTextColor.DARK_GRAY));
        sound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.8f, 1.2f);
        dust(p.getLocation().add(0, 1, 0), of(i), 1.4f, 30, 0.5);
    }
}
