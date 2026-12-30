package dev.cyberware.paper;

import dev.cyberware.core.PlayerState;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 1v1-Duelle in einer Arena. Keine Ultimates, kein Flaechenschaden: gewonnen hat, wer den anderen besiegt. */
final class DuelManager {
    enum Phase { COUNTDOWN, FIGHTING, ENDED }

    private static final int COUNTDOWN_TICKS = 60;

    record Challenge(UUID from, long expiresAt) { }

    static final class Duel {
        final Player a;
        final Player b;
        Phase phase = Phase.COUNTDOWN;
        int ticks;
        final BossBar bar = BossBar.bossBar(Component.text("Duell"), 1f, BossBar.Color.RED, BossBar.Overlay.PROGRESS);
        BukkitTask task;

        Duel(Player a, Player b) { this.a = a; this.b = b; }

        Player opponent(Player p) { return p.getUniqueId().equals(a.getUniqueId()) ? b : a; }
    }

    private final CyberwarePlugin plugin;
    private final Map<UUID, Duel> byPlayer = new HashMap<>();
    private final Map<UUID, Challenge> challenges = new HashMap<>();
    private final File backupDir;
    private Duel active;

    DuelManager(CyberwarePlugin plugin) {
        this.plugin = plugin;
        this.backupDir = new File(plugin.getDataFolder(), "duel-backups");
        backupDir.mkdirs();
    }

    // ---------------------------------------------------------------- Zugriff

    Duel of(Player p) { return byPlayer.get(p.getUniqueId()); }

    boolean inDuel(Player p) { return byPlayer.containsKey(p.getUniqueId()); }

    boolean hasBackup(UUID id) { return backupFile(id).exists(); }

    private File backupFile(UUID id) { return new File(backupDir, id + ".yml"); }

    Location center() {
        String wn = plugin.getConfig().getString("arena.world", "");
        if (wn == null || wn.isEmpty()) return null;
        World w = Bukkit.getWorld(wn);
        if (w == null) return null;
        return new Location(w, plugin.getConfig().getDouble("arena.x", 0.5),
                plugin.getConfig().getDouble("arena.y", 65.0), plugin.getConfig().getDouble("arena.z", 0.5));
    }

    private Location spawn(Location c, int side) {
        Location l = c.clone().add(side == 1 ? -12 : 12, 0, 0);
        l.setYaw(side == 1 ? -90f : 90f);
        l.setPitch(0f);
        return l;
    }

    private static void msg(Player p, String text, NamedTextColor color) {
        p.sendMessage(Component.text(text, color));
    }

    // ---------------------------------------------------------------- Herausforderung

    void challenge(Player from, Player to) {
        if (center() == null) { msg(from, "Es gibt noch keine Arena. Ein Admin baut sie ueber das Cyberdeck (Admin).", NamedTextColor.RED); return; }
        if (from.getUniqueId().equals(to.getUniqueId())) { msg(from, "Du kannst dich nicht selbst herausfordern.", NamedTextColor.RED); return; }
        if (inDuel(from) || inDuel(to)) { msg(from, "Einer von euch ist schon im Duell.", NamedTextColor.RED); return; }
        if (active != null) { msg(from, "Die Arena ist gerade belegt. Versuch es gleich nochmal.", NamedTextColor.RED); return; }
        int expire = plugin.getConfig().getInt("duel.challenge-expire-seconds", 30);
        challenges.put(to.getUniqueId(), new Challenge(from.getUniqueId(), System.currentTimeMillis() + expire * 1000L));
        msg(from, "Duell-Anfrage an " + to.getName() + " gesendet.", NamedTextColor.GREEN);
        to.sendMessage(Component.text(from.getName() + " fordert dich zum 1v1 heraus! ", NamedTextColor.AQUA)
                .append(Component.text("[ANNEHMEN]", NamedTextColor.GREEN, TextDecoration.BOLD).clickEvent(ClickEvent.runCommand("/duel accept")))
                .append(Component.text(" "))
                .append(Component.text("[ABLEHNEN]", NamedTextColor.RED, TextDecoration.BOLD).clickEvent(ClickEvent.runCommand("/duel decline"))));
        Deck.challenge(plugin, to, from);
    }

    /** Wer hat dich gerade herausgefordert? (null = niemand) */
    Player pendingFrom(Player to) {
        Challenge c = challenges.get(to.getUniqueId());
        if (c == null || System.currentTimeMillis() > c.expiresAt()) return null;
        return Bukkit.getPlayer(c.from());
    }

    void accept(Player to) {
        Challenge c = challenges.remove(to.getUniqueId());
        if (c == null || System.currentTimeMillis() > c.expiresAt()) { msg(to, "Keine offene Duell-Anfrage.", NamedTextColor.RED); return; }
        Player from = Bukkit.getPlayer(c.from());
        if (from == null) { msg(to, "Der Herausforderer ist nicht mehr online.", NamedTextColor.RED); return; }
        if (active != null || inDuel(from) || inDuel(to) || center() == null) { msg(to, "Das Duell kann gerade nicht starten.", NamedTextColor.RED); return; }
        start(from, to);
    }

    void decline(Player to) {
        Challenge c = challenges.remove(to.getUniqueId());
        if (c == null) { msg(to, "Keine offene Duell-Anfrage.", NamedTextColor.RED); return; }
        Player from = Bukkit.getPlayer(c.from());
        if (from != null) msg(from, to.getName() + " hat dein Duell abgelehnt.", NamedTextColor.RED);
        msg(to, "Anfrage abgelehnt.", NamedTextColor.GRAY);
    }

    // ---------------------------------------------------------------- Start

    private boolean backup(Player p) {
        YamlConfiguration y = new YamlConfiguration();
        y.set("inventory", new ArrayList<>(Arrays.asList(p.getInventory().getContents())));
        y.set("location", p.getLocation());
        y.set("gamemode", p.getGameMode().name());
        y.set("health", p.getHealth());
        y.set("food", p.getFoodLevel());
        y.set("saturation", (double) p.getSaturation());
        y.set("level", p.getLevel());
        y.set("exp", (double) p.getExp());
        y.set("effects", new ArrayList<>(p.getActivePotionEffects()));
        try {
            y.save(backupFile(p.getUniqueId()));
            return true;
        } catch (IOException e) {
            plugin.getLogger().severe("Backup fehlgeschlagen fuer " + p.getName() + ": " + e);
            return false;
        }
    }

    private void prepare(Player p) {
        p.setFlying(false);
        p.setAllowFlight(false);
        p.setGameMode(GameMode.SURVIVAL);
        p.getInventory().clear();
        for (PotionEffect e : new ArrayList<>(p.getActivePotionEffects())) p.removePotionEffect(e.getType());
        plugin.refresh(p);
        p.setHealth(ExtraItems.maxHealth(p));
        p.setFoodLevel(20);
        p.setSaturation(20f);
        p.setLevel(0);
        p.setExp(0f);
        p.setFireTicks(0);
        p.setFallDistance(0f);
        p.setInvulnerable(false);
        ExtraItems.giveDuelKit(p);
    }

    private void start(Player a, Player b) {
        Location c = center();
        if (!backup(a) || !backup(b)) {
            backupFile(a.getUniqueId()).delete();
            backupFile(b.getUniqueId()).delete();
            msg(a, "Duell abgebrochen: Backup nicht moeglich.", NamedTextColor.RED);
            msg(b, "Duell abgebrochen: Backup nicht moeglich.", NamedTextColor.RED);
            return;
        }
        Duel d = new Duel(a, b);
        active = d;
        byPlayer.put(a.getUniqueId(), d);
        byPlayer.put(b.getUniqueId(), d);
        challenges.remove(a.getUniqueId());
        challenges.remove(b.getUniqueId());

        prepare(a);
        prepare(b);
        a.teleport(spawn(c, 1));
        b.teleport(spawn(c, 2));
        a.showBossBar(d.bar);
        b.showBossBar(d.bar);
        d.bar.name(Component.text(a.getName() + "  vs  " + b.getName(), NamedTextColor.AQUA));
        d.task = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> tick(d), 1L, 1L);
    }

    // ---------------------------------------------------------------- Ablauf

    private void title(Player p, Component main, Component sub, int fadeInMs, int stayMs, int fadeOutMs) {
        p.showTitle(Title.title(main, sub, Title.Times.times(
                Duration.ofMillis(fadeInMs), Duration.ofMillis(stayMs), Duration.ofMillis(fadeOutMs))));
    }

    private void ring(Duel d, Player p) {
        Location l = p.getLocation();
        double y = ((d.ticks % 40) / 40.0) * 2.0;
        for (int i = 0; i < 12; i++) {
            double ang = i * Math.PI / 6 + d.ticks * 0.15;
            p.getWorld().spawnParticle(Particle.END_ROD, l.getX() + Math.cos(ang) * 1.2, l.getY() + y,
                    l.getZ() + Math.sin(ang) * 1.2, 1, 0, 0, 0, 0);
        }
    }

    private static String clock(int ticks) {
        int s = Math.max(0, ticks / 20);
        return String.format("%d:%02d", s / 60, s % 60);
    }

    private void tick(Duel d) {
        if (d.phase == Phase.ENDED) return;
        if (!d.a.isOnline() || !d.b.isOnline()) return; // Quit-Event beendet das Duell
        d.ticks++;
        Location c = center();
        if (c == null) { end(d, null); return; }

        if (d.phase == Phase.COUNTDOWN) {
            if (d.ticks % 2 == 0) { ring(d, d.a); ring(d, d.b); }
            if (d.ticks == 1 || d.ticks == 21 || d.ticks == 41) {
                int number = 3 - (d.ticks / 20);
                for (Player p : new Player[] {d.a, d.b}) {
                    title(p, Component.text(String.valueOf(number), NamedTextColor.GOLD, TextDecoration.BOLD),
                            Component.text("Mach dich bereit", NamedTextColor.GRAY), 0, 900, 100);
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 0.8f + 0.3f * (3 - number));
                }
            }
            if (d.ticks >= COUNTDOWN_TICKS) {
                d.phase = Phase.FIGHTING;
                d.ticks = 0;
                for (Player p : new Player[] {d.a, d.b}) {
                    title(p, Component.text("FIGHT!", NamedTextColor.RED, TextDecoration.BOLD),
                            Component.text(d.opponent(p).getName(), NamedTextColor.AQUA), 0, 700, 300);
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 2f);
                    p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.3f, 1.4f);
                    p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.2);
                }
            }
            return;
        }

        int limit = plugin.getConfig().getInt("duel.time-limit-seconds", 300) * 20;
        if (d.ticks % 20 == 0) {
            d.bar.progress((float) Math.max(0.0, Math.min(1.0, 1.0 - (double) d.ticks / limit)));
            d.bar.name(Component.text(d.a.getName() + "  vs  " + d.b.getName() + "   " + clock(limit - d.ticks), NamedTextColor.AQUA));
        }
        if (d.ticks % 10 == 0) {
            keepInside(d.a, c, 1);
            keepInside(d.b, c, 2);
        }
        if (d.ticks >= limit) end(d, null);
    }

    private void keepInside(Player p, Location c, int side) {
        Location l = p.getLocation();
        boolean out = l.getWorld() != c.getWorld()
                || Math.abs(l.getX() - c.getX()) > ArenaBuilder.R + 1
                || Math.abs(l.getZ() - c.getZ()) > ArenaBuilder.R + 1
                || l.getY() < c.getY() - 5 || l.getY() > c.getY() + 12;
        if (out) p.teleport(spawn(c, side));
    }

    // ---------------------------------------------------------------- Ende

    /** winner == null bedeutet Unentschieden. */
    void end(Duel d, Player winner) {
        if (d.phase == Phase.ENDED) return;
        d.phase = Phase.ENDED;
        if (d.task != null) d.task.cancel();
        Player loser = winner == null ? null : d.opponent(winner);

        if (winner != null) {
            PlayerState ws = plugin.state(winner);
            PlayerState ls = plugin.state(loser);
            ws.wins++;
            ls.losses++;
            Bukkit.broadcast(Component.text("[Duell] ", NamedTextColor.DARK_AQUA)
                    .append(Component.text(winner.getName() + " besiegt " + loser.getName() + " (" + ws.wins + " Siege)", NamedTextColor.WHITE)));
        } else {
            Bukkit.broadcast(Component.text("[Duell] " + d.a.getName() + " und " + d.b.getName() + " trennen sich unentschieden.", NamedTextColor.GRAY));
        }

        for (Player p : new Player[] {d.a, d.b}) {
            if (!p.isOnline()) continue;
            p.hideBossBar(d.bar);
            p.setInvulnerable(true);
            if (!p.isDead()) {
                p.setHealth(ExtraItems.maxHealth(p));
                for (PotionEffect e : new ArrayList<>(p.getActivePotionEffects())) p.removePotionEffect(e.getType());
                p.setFireTicks(0);
            } else {
                plugin.getServer().getScheduler().runTask(plugin, () -> { if (p.isDead()) p.spigot().respawn(); });
            }
            if (winner == null) {
                title(p, Component.text("UNENTSCHIEDEN", NamedTextColor.GRAY, TextDecoration.BOLD), Component.text("Zeit abgelaufen", NamedTextColor.DARK_GRAY), 200, 2500, 500);
            } else if (p.getUniqueId().equals(winner.getUniqueId())) {
                title(p, Component.text("SIEG", NamedTextColor.GOLD, TextDecoration.BOLD), Component.text("gegen " + loser.getName(), NamedTextColor.YELLOW), 200, 3000, 800);
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
                fireworks(p.getLocation());
            } else {
                title(p, Component.text("NIEDERLAGE", NamedTextColor.RED, TextDecoration.BOLD), Component.text(winner.getName() + " war staerker", NamedTextColor.GRAY), 200, 3000, 800);
                p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_DEATH, 0.8f, 0.7f);
            }
        }

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            for (UUID id : new UUID[] {d.a.getUniqueId(), d.b.getUniqueId()}) {
                restore(id);
                byPlayer.remove(id);
            }
            if (active == d) active = null;
        }, 100L);
    }

    private void fireworks(Location l) {
        for (int i = 0; i < 3; i++) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                Firework fw = l.getWorld().spawn(l.clone().add(0, 1, 0), Firework.class, f -> {
                    FireworkMeta m = f.getFireworkMeta();
                    m.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE)
                            .withColor(Color.AQUA, Color.FUCHSIA).withFade(Color.WHITE).trail(true).build());
                    m.setPower(0);
                    f.setFireworkMeta(m);
                });
                plugin.getServer().getScheduler().runTaskLater(plugin, fw::detonate, 2L);
            }, i * 15L);
        }
    }

    /** Stellt Inventar, Ort, Modus usw. aus dem Backup wieder her. */
    void restore(UUID id) {
        File f = backupFile(id);
        Player p = Bukkit.getPlayer(id);
        if (p == null || !f.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);

        p.getInventory().clear();
        List<?> list = y.getList("inventory");
        if (list != null) {
            ItemStack[] arr = new ItemStack[list.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = list.get(i) instanceof ItemStack s ? s : null;
            p.getInventory().setContents(arr);
        }
        Location loc = y.getLocation("location");
        if (loc != null && loc.getWorld() != null) p.teleport(loc);
        try { p.setGameMode(GameMode.valueOf(y.getString("gamemode", "SURVIVAL"))); }
        catch (IllegalArgumentException e) { p.setGameMode(GameMode.SURVIVAL); }
        for (PotionEffect e : new ArrayList<>(p.getActivePotionEffects())) p.removePotionEffect(e.getType());
        List<?> effects = y.getList("effects");
        if (effects != null) for (Object o : effects) if (o instanceof PotionEffect pe) p.addPotionEffect(pe);

        plugin.refresh(p);
        double max = ExtraItems.maxHealth(p);
        p.setHealth(Math.max(1.0, Math.min(y.getDouble("health", 20.0), max)));
        p.setFoodLevel(y.getInt("food", 20));
        p.setSaturation((float) y.getDouble("saturation", 5.0));
        p.setLevel(y.getInt("level", 0));
        p.setExp((float) y.getDouble("exp", 0.0));
        p.setInvulnerable(false);
        p.setFireTicks(0);
        p.setFallDistance(0f);
        f.delete();
    }

    // ---------------------------------------------------------------- Ereignisse

    void forfeit(Player p) {
        Duel d = of(p);
        if (d == null || d.phase == Phase.ENDED) return;
        end(d, d.opponent(p));
    }

    void onQuit(Player p) {
        challenges.remove(p.getUniqueId());
        forfeit(p);
    }

    void shutdown() {
        Set<Duel> duels = new HashSet<>(byPlayer.values());
        for (Duel d : duels) {
            if (d.task != null) d.task.cancel();
            d.a.hideBossBar(d.bar);
            d.b.hideBossBar(d.bar);
        }
        for (UUID id : new ArrayList<>(byPlayer.keySet())) restore(id);
        byPlayer.clear();
        active = null;
    }
}
