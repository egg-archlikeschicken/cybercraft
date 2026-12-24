package dev.cyberware.fabric;

import dev.cyberware.core.EffectKey;
import dev.cyberware.core.EffectSpec;
import dev.cyberware.core.Implant;
import dev.cyberware.core.PlayerState;
import dev.cyberware.core.Result;
import dev.cyberware.core.Rules;
import dev.cyberware.core.StateStore;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Random;

public class CyberwareMod implements ModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("cyberware");
    private static final Random RANDOM = new Random();
    static StateStore store;

    @Override
    public void onInitialize() {
        store = new StateStore(FabricLoader.getInstance().getConfigDir().resolve("cyberware").resolve("players.properties"));
        try { store.load(); } catch (IOException e) { LOGGER.error("Konnte Spielerdaten nicht laden", e); }

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> Commands.register(dispatcher));

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                Fx.applyAttributes(handler.getPlayer(), store.get(handler.getPlayer().getUuid())));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> save());
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
                Fx.applyAttributes(newPlayer, store.get(newPlayer.getUuid())));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> save());

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(source.getAttacker() instanceof ServerPlayerEntity killer)) return;
            if (!(entity instanceof HostileEntity)) return;
            PlayerState s = store.get(killer.getUuid());
            if (s.has(Implant.NEURO_PUMP)) killer.heal(2.0f);
            if (s.jobActive && s.jobKills < Rules.JOB_KILLS_REQUIRED) {
                Rules.addKill(s);
                killer.sendMessage(Text.literal("[Fixer] Job " + s.jobKills + "/" + Rules.JOB_KILLS_REQUIRED), true);
            }
        });

        // NPCs: Villager mit Namensschild "Ripperdoc" oder "Fixer"
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() || !(player instanceof ServerPlayerEntity sp)) return ActionResult.PASS;
            String npc = npcType(entity);
            if (npc == null) return ActionResult.PASS;
            if (npc.equals("ripperdoc")) Commands.sendShop(sp);
            else Commands.fixerInteract(sp);
            return ActionResult.SUCCESS;
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            int t = server.getTicks();
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                PlayerState s = store.get(p.getUuid());
                if (t % 100 == 0) {
                    if (s.has(Implant.KIROSHI_OPTICS)) Fx.addQuietEffect(p, EffectKey.NIGHT_VISION, 400);
                    for (EffectSpec e : Rules.psychosisPulse(s, RANDOM)) Fx.addEffect(p, e);
                }
                if (t % Rules.REGEN_INTERVAL_TICKS == 0) Rules.regen(s);
            }
            if (t % 6000 == 0) save();
        });
    }

    private static String npcType(Entity e) {
        if (!(e instanceof VillagerEntity) || !e.hasCustomName()) return null;
        String n = e.getCustomName().getString().trim().toLowerCase();
        return n.equals("ripperdoc") || n.equals("fixer") ? n : null;
    }

    static void save() {
        try { store.save(); } catch (IOException e) { LOGGER.error("Konnte Spielerdaten nicht speichern", e); }
    }

    static void reply(ServerPlayerEntity p, Result r) {
        p.sendMessage(Text.literal((r.ok() ? "§a" : "§c") + r.message()), false);
    }
}
