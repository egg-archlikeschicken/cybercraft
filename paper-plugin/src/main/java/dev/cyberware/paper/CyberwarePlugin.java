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
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.Random;

public final class CyberwarePlugin extends JavaPlugin {
    static final String NPC_RIPPERDOC = "ripperdoc";
    static final String NPC_FIXER = "fixer";

    private final Random random = new Random();
    private StateStore store;
    private NamespacedKey npcKey;

    @Override
    public void onEnable() {
        store = new StateStore(getDataFolder().toPath().resolve("players.properties"));
        try { store.load(); } catch (IOException e) { getLogger().severe("Konnte Spielerdaten nicht laden: " + e); }
        npcKey = new NamespacedKey(this, "npc");

        CyberCommands cmds = new CyberCommands(this);
        for (String name : new String[] {"cyber", "ripperdoc", "fixer", "cyberware"}) {
            var cmd = getCommand(name);
            if (cmd != null) { cmd.setExecutor(cmds); cmd.setTabCompleter(cmds); }
        }
        getServer().getPluginManager().registerEvents(new CyberListener(this), this);

        // Alle 5 s: Nachtsicht + Cyberpsychose; jede Minute speichern; Menschlichkeit regeneriert alle 2 min
        getServer().getScheduler().runTaskTimer(this, () -> {
            for (Player p : getServer().getOnlinePlayers()) {
                PlayerState s = state(p);
                if (s.has(Implant.KIROSHI_OPTICS)) Fx.addQuietEffect(p, EffectKey.NIGHT_VISION, 400);
                for (EffectSpec e : Rules.psychosisPulse(s, random)) Fx.addEffect(p, e);
            }
        }, 100L, 100L);
        getServer().getScheduler().runTaskTimer(this, () -> {
            for (Player p : getServer().getOnlinePlayers()) Rules.regen(state(p));
        }, Rules.REGEN_INTERVAL_TICKS, Rules.REGEN_INTERVAL_TICKS);
        getServer().getScheduler().runTaskTimer(this, this::save, 1200L, 1200L);
    }

    @Override
    public void onDisable() { save(); }

    PlayerState state(Player p) { return store.get(p.getUniqueId()); }

    NamespacedKey npcKey() { return npcKey; }

    void refresh(Player p) { Fx.applyAttributes(this, p, state(p)); }

    void save() {
        try { store.save(); } catch (IOException e) { getLogger().severe("Konnte Spielerdaten nicht speichern: " + e); }
    }

    void reply(Player p, Result r) {
        p.sendMessage(Component.text(r.message(), r.ok() ? NamedTextColor.GREEN : NamedTextColor.RED));
    }

    /** Aktiviert eine aktive Fähigkeit und wendet ihre Effekte an. */
    Result activate(Player p, Implant i) {
        Result r = Rules.activate(state(p), i, System.currentTimeMillis());
        if (r.ok()) i.activeEffects().forEach(e -> Fx.addEffect(p, e));
        return r;
    }
}
