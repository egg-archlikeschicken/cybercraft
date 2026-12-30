package dev.cyberware.paper;

import dev.cyberware.core.EffectKey;
import dev.cyberware.core.EffectSpec;
import dev.cyberware.core.Implant;
import dev.cyberware.core.PlayerState;
import dev.cyberware.core.Result;
import dev.cyberware.core.Rules;
import dev.cyberware.core.StateStore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.Random;

public final class CyberwarePlugin extends JavaPlugin {
    static final String NPC_RIPPERDOC = "ripperdoc";
    static final String NPC_FIXER = "fixer";

    private final Random random = new Random();
    private StateStore store;
    private NamespacedKey npcKey;
    private DuelManager duels;
    private Neuro neuro;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        store = new StateStore(getDataFolder().toPath().resolve("players.properties"));
        try { store.load(); } catch (IOException e) { getLogger().severe("Konnte Spielerdaten nicht laden: " + e); }
        npcKey = new NamespacedKey(this, "npc");
        Models.enabled = !getConfig().getString("resource-pack.url", "").isEmpty();
        ExtraItems.init(this);
        Chips.init(this);
        Guide.init(this);

        String arenaWorld = getConfig().getString("arena.world", "");
        if (arenaWorld != null && !arenaWorld.isEmpty()) ArenaBuilder.ensureWorld(arenaWorld);

        duels = new DuelManager(this);
        neuro = new Neuro(this);

        CyberCommands cmds = new CyberCommands(this);
        for (String name : new String[] {"cyber", "ripperdoc", "fixer", "cyberware", "guide"}) {
            var cmd = getCommand(name);
            if (cmd != null) { cmd.setExecutor(cmds); cmd.setTabCompleter(cmds); }
        }
        DuelCommands duelCmds = new DuelCommands(this, duels);
        var duelCmd = getCommand("duel");
        if (duelCmd != null) { duelCmd.setExecutor(duelCmds); duelCmd.setTabCompleter(duelCmds); }

        getServer().getPluginManager().registerEvents(new CyberListener(this), this);
        getServer().getPluginManager().registerEvents(new DuelListener(this, duels), this);
        getServer().getPluginManager().registerEvents(new ItemListener(this), this);
        getServer().getPluginManager().registerEvents(new AbilityListener(this), this);
        getServer().getPluginManager().registerEvents(new MenuListener(), this);
        getServer().getScheduler().runTask(this, this::autoSetup);
        getServer().getScheduler().runTaskTimer(this, neuro::tick, 5L, 5L);

        // Alle 5 s: Nachtsicht + Cyberpsychose
        getServer().getScheduler().runTaskTimer(this, () -> {
            for (Player p : getServer().getOnlinePlayers()) {
                PlayerState s = state(p);
                if (s.has(Implant.KIROSHI_OPTICS)) Fx.addQuietEffect(p, EffectKey.NIGHT_VISION, 400);
                if (duels.inDuel(p)) continue; // im Duell keine Zufallseffekte
                for (EffectSpec e : Rules.psychosisPulse(s, random)) Fx.addEffect(p, e);
            }
        }, 100L, 100L);
        // Menschlichkeit regeneriert alle 2 Minuten
        getServer().getScheduler().runTaskTimer(this, () -> {
            for (Player p : getServer().getOnlinePlayers()) Rules.regen(state(p));
        }, Rules.REGEN_INTERVAL_TICKS, Rules.REGEN_INTERVAL_TICKS);
        // Tab-Leiste alle 2 s
        getServer().getScheduler().runTaskTimer(this, this::updateTab, 40L, 40L);
        // Speichern jede Minute
        getServer().getScheduler().runTaskTimer(this, this::save, 1200L, 1200L);
    }

    @Override
    public void onDisable() {
        if (duels != null) duels.shutdown();
        save();
    }

    PlayerState state(Player p) { return store.get(p.getUniqueId()); }

    NamespacedKey npcKey() { return npcKey; }

    void refresh(Player p) { Fx.applyAttributes(this, p, state(p)); }

    void save() {
        try { store.save(); } catch (IOException e) { getLogger().severe("Konnte Spielerdaten nicht speichern: " + e); }
    }

    void reply(Player p, Result r) {
        p.sendMessage(Component.text(r.message(), r.ok() ? NamedTextColor.GREEN : NamedTextColor.RED));
    }

    DuelManager duels() { return duels; }

    Neuro neuro() { return neuro; }

    /** Aktiviert eine aktive Faehigkeit und wendet ihre Effekte an. */
    Result activate(Player p, Implant i) {
        Result r = Rules.activate(state(p), i, System.currentTimeMillis());
        if (r.ok()) i.activeEffects().forEach(e -> Fx.addEffect(p, e));
        return r;
    }

    // ---------------------------------------------------------------- Einrichtung

    /** Baut beim ersten Start Arena und NPCs automatisch (abschaltbar in config.yml). */
    private void autoSetup() {
        if (getConfig().getBoolean("auto-setup.arena", true) && getConfig().getString("arena.world", "").isEmpty()) {
            Location c = ArenaBuilder.build("cyberware_arena");
            if (c != null) {
                saveArena(c);
                getLogger().info("Duell-Arena automatisch gebaut.");
            }
        }
        if (getConfig().getBoolean("auto-setup.npcs", true) && !getConfig().getBoolean("npc.spawned", false)) {
            World w = getServer().getWorlds().get(0);
            Location s = w.getSpawnLocation();
            for (int side : new int[] {3, -3}) {
                int x = s.getBlockX() + side, z = s.getBlockZ();
                Location l = new Location(w, x + 0.5, w.getHighestBlockYAt(x, z) + 1.0, z + 0.5);
                l.setYaw(side > 0 ? 90f : -90f);
                spawnNpc(l, side > 0 ? NPC_RIPPERDOC : NPC_FIXER);
            }
            getConfig().set("npc.spawned", true);
            saveConfig();
            getLogger().info("Ripperdoc und Fixer am Spawn gesetzt.");
        }
    }

    private void saveArena(Location c) {
        getConfig().set("arena.world", c.getWorld().getName());
        getConfig().set("arena.x", c.getX());
        getConfig().set("arena.y", c.getY());
        getConfig().set("arena.z", c.getZ());
        saveConfig();
    }

    void buildArena(Player p) {
        Location c = ArenaBuilder.build("cyberware_arena");
        if (c == null) { p.sendMessage(Component.text("Welt konnte nicht erstellt werden.", NamedTextColor.RED)); return; }
        saveArena(c);
        p.setGameMode(GameMode.CREATIVE);
        p.teleport(c);
        p.sendMessage(Component.text("Arena fertig. Du bist im Creative-Modus. Zurueck ueber das Cyberdeck (Admin).", NamedTextColor.GREEN));
    }

    // ---------------------------------------------------------------- NPCs

    Villager spawnNpc(Location loc, String type) {
        return loc.getWorld().spawn(loc, Villager.class, v -> {
            boolean rip = type.equals(NPC_RIPPERDOC);
            v.customName(Component.text(rip ? "Ripperdoc" : "Fixer", NamedTextColor.AQUA));
            v.setCustomNameVisible(true);
            v.setAI(false);
            v.setInvulnerable(true);
            v.setPersistent(true);
            v.setSilent(true);
            v.getPersistentDataContainer().set(npcKey, PersistentDataType.STRING, type);
        });
    }

    int removeNearbyNpcs(Player p) {
        int n = 0;
        for (Entity e : p.getNearbyEntities(6, 6, 6)) {
            if (e instanceof Villager && e.getPersistentDataContainer().has(npcKey, PersistentDataType.STRING)) {
                e.remove();
                n++;
            }
        }
        return n;
    }

    // ---------------------------------------------------------------- Tab-Leiste

    private static Component kv(String key, String value, NamedTextColor color) {
        return Component.text(key + " ", NamedTextColor.GRAY).append(Component.text(value, color));
    }

    private void updateTab() {
        int online = getServer().getOnlinePlayers().size();
        Component header = Component.text()
                .append(Component.text("CYBER", NamedTextColor.AQUA, TextDecoration.BOLD))
                .append(Component.text("WARE", NamedTextColor.LIGHT_PURPLE, TextDecoration.BOLD))
                .append(Component.newline())
                .append(Component.text("Chrome kostet.", NamedTextColor.DARK_GRAY))
                .append(Component.newline())
                .build();
        for (Player p : getServer().getOnlinePlayers()) {
            PlayerState s = state(p);
            Component line1 = Component.text()
                    .append(kv("Eddies", String.valueOf(s.eddies), NamedTextColor.YELLOW))
                    .append(Component.text("  |  ", NamedTextColor.DARK_GRAY))
                    .append(kv("Menschlichkeit", s.humanity + "/" + Rules.MAX_HUMANITY + (s.humanity < 20 ? " UNSTABLE" : s.humanity < 40 ? " OVERDRIVE" : ""), s.humanity < 40 ? NamedTextColor.LIGHT_PURPLE : NamedTextColor.GREEN))
                    .append(Component.text("  |  ", NamedTextColor.DARK_GRAY))
                    .append(kv("Kapazitaet", s.usedCapacity() + "/" + Rules.MAX_CAPACITY, NamedTextColor.AQUA))
                    .build();
            Component line2 = Component.text()
                    .append(kv("Duelle", s.wins + " S / " + s.losses + " N", NamedTextColor.GOLD))
                    .append(Component.text("  |  ", NamedTextColor.DARK_GRAY))
                    .append(kv("Ping", p.getPing() + " ms", NamedTextColor.WHITE))
                    .append(Component.text("  |  ", NamedTextColor.DARK_GRAY))
                    .append(kv("Online", String.valueOf(online), NamedTextColor.WHITE))
                    .build();
            Component line3 = duels.inDuel(p)
                    ? Component.text("Im Duell", NamedTextColor.RED, TextDecoration.BOLD)
                    : Component.text("Cyberdeck (Kompass) fuer Duelle & mehr", NamedTextColor.DARK_GRAY);
            Component footer = Component.text()
                    .append(Component.newline()).append(line1)
                    .append(Component.newline()).append(line2)
                    .append(Component.newline()).append(line3)
                    .append(Component.newline())
                    .build();
            p.sendPlayerListHeaderAndFooter(header, footer);
        }
    }
}
