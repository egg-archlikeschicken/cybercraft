package dev.cyberware.paper;

import dev.cyberware.core.Implant;
import dev.cyberware.core.PlayerState;
import dev.cyberware.core.Psychosis;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** Neuro-Energie, Abklingzeiten und HUD. Alles nur im Speicher (nach Neustart wieder voll). */
final class Neuro {
    static final double MAX_ENERGY = 100.0;

    static final class State {
        double energy = MAX_ENERGY;
        final Map<String, Long> cooldowns = new HashMap<>();
        long silencedUntil;
        long bleedUntil;
        long counterUntil;
        long markUntil;
        UUID mark;
        double power = 1.0;
        BossBar bar;
    }

    private final CyberwarePlugin plugin;
    private final Abilities abilities;
    private static final Random RANDOM = new Random();
    private final Map<UUID, State> states = new HashMap<>();

    Neuro(CyberwarePlugin plugin) {
        this.plugin = plugin;
        this.abilities = new Abilities(plugin, this);
    }

    Abilities abilities() { return abilities; }

    State of(Player p) { return states.computeIfAbsent(p.getUniqueId(), k -> new State()); }

    void remove(Player p) {
        State s = states.remove(p.getUniqueId());
        if (s != null && s.bar != null) p.hideBossBar(s.bar);
    }

    private static void deny(Player p, String text) {
        p.sendActionBar(Component.text(text, NamedTextColor.RED));
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.6f);
    }

    void cast(Player p, Implant i, boolean sneak) {
        PlayerState ps = plugin.state(p);
        AbilityDef def = AbilityDef.of(i, sneak);
        State s = of(p);
        long now = System.currentTimeMillis();

        if (plugin.duels().inDuel(p)) { deny(p, "Chips sind im Duell gesperrt."); return; }
        if (!ps.has(i)) { deny(p, i.displayName() + " ist nicht installiert."); return; }
        if (Psychosis.of(ps.humanity) == Psychosis.PSYCHOSIS) { deny(p, "Cyberpsychose: Chips reagieren nicht."); return; }
        if (now < s.silencedUntil) { deny(p, "KURZSCHLUSS: Chips gesperrt (" + ((s.silencedUntil - now + 999) / 1000) + " s)"); return; }
        long cd = s.cooldowns.getOrDefault(def.key(), 0L);
        if (now < cd) { deny(p, def.name() + " laedt noch " + ((cd - now + 999) / 1000) + " s"); return; }
        if (s.energy < def.energy()) { deny(p, "Zu wenig Energie (" + (int) s.energy + "/" + def.energy() + ")"); return; }

        boolean overdrive = ps.humanity < 40;
        boolean unstable = ps.humanity < 20;
        // Chrome frisst Menschlichkeit: unter 20 setzt der Chip manchmal aus
        if (unstable && RANDOM.nextInt(100) < 15) {
            s.energy -= def.energy() / 2.0;
            s.cooldowns.put(def.key(), now + 3000L);
            Anim.glitchBurst(p);
            p.sendActionBar(Component.text("GLITCH  //  Chip hat ausgesetzt", NamedTextColor.RED, TextDecoration.BOLD));
            return;
        }
        s.power = overdrive ? 1.25 : 1.0;
        s.energy -= def.energy();
        s.cooldowns.put(def.key(), now + (long) (def.cooldownSec() * 1000L * (overdrive ? 0.85 : 1.0)));
        ps.humanity = Math.max(0, ps.humanity - def.humanity());
        Anim.castScan(plugin, p, Anim.of(i));
        p.sendActionBar(Component.text(def.name().toUpperCase(), Chips.color(i), TextDecoration.BOLD));
        abilities.run(p, i, sneak, s);
    }

    /** Alle 5 Ticks: Energie laden, HUD zeigen. */
    void tick() {
        long now = System.currentTimeMillis();
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            State s = of(p);
            s.energy = Math.min(MAX_ENERGY, s.energy + 0.5);
            Implant held = Chips.read(p.getInventory().getItemInMainHand());
            if (held == null) {
                if (s.bar != null) { p.hideBossBar(s.bar); s.bar = null; }
                continue;
            }
            int hum = plugin.state(p).humanity;
            String mode = hum < 20 ? "   //  UNSTABLE" : hum < 40 ? "   //  OVERDRIVE" : "";
            Component title = Component.text("NEURO-ENERGIE  " + (int) s.energy + "/" + (int) MAX_ENERGY + mode,
                    hum < 40 ? NamedTextColor.LIGHT_PURPLE : s.energy < 25 ? NamedTextColor.RED : NamedTextColor.AQUA, TextDecoration.BOLD);
            float progress = (float) Math.max(0.0, Math.min(1.0, s.energy / MAX_ENERGY));
            if (s.bar == null) {
                s.bar = BossBar.bossBar(title, progress, BossBar.Color.BLUE, BossBar.Overlay.NOTCHED_10);
                p.showBossBar(s.bar);
            } else {
                s.bar.name(title);
                s.bar.progress(progress);
            }
            p.sendActionBar(hud(held, s, now));
        }
    }

    private Component hud(Implant i, State s, long now) {
        Component out = Component.empty();
        for (boolean sneak : new boolean[] {false, true}) {
            AbilityDef d = AbilityDef.of(i, sneak);
            long cd = s.cooldowns.getOrDefault(d.key(), 0L);
            boolean ready = now >= cd && s.energy >= d.energy();
            String label = (sneak ? "[Sneak+R] " : "[R] ") + d.name();
            if (now < cd) label += " " + ((cd - now + 999) / 1000) + "s";
            else if (s.energy < d.energy()) label += " (" + d.energy() + "E)";
            out = out.append(Component.text(label, ready ? Chips.color(i) : NamedTextColor.DARK_GRAY));
            if (!sneak) out = out.append(Component.text("   |   ", NamedTextColor.DARK_GRAY));
        }
        return out;
    }
}
