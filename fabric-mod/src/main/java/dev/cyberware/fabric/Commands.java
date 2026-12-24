package dev.cyberware.fabric;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.cyberware.core.BodyPart;
import dev.cyberware.core.Implant;
import dev.cyberware.core.PlayerState;
import dev.cyberware.core.Psychosis;
import dev.cyberware.core.Result;
import dev.cyberware.core.Rules;
import net.minecraft.command.CommandSource;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Arrays;
import java.util.function.Function;

final class Commands {
    private Commands() { }

    static void register(CommandDispatcher<ServerCommandSource> d) {
        d.register(CommandManager.literal("cyber")
                .then(CommandManager.literal("status").executes(c -> run(c.getSource(), Commands::status)))
                .then(CommandManager.literal("activate")
                        .then(CommandManager.argument("implant", StringArgumentType.word())
                                .suggests((c, b) -> CommandSource.suggestMatching(
                                        Arrays.stream(Implant.values()).filter(Implant::isActive).map(Implant::id), b))
                                .executes(c -> run(c.getSource(), p -> activate(p, StringArgumentType.getString(c, "implant"))))))
                .executes(c -> run(c.getSource(), Commands::status)));

        d.register(CommandManager.literal("ripperdoc")
                .then(CommandManager.literal("list").executes(c -> run(c.getSource(), p -> { sendShop(p); return null; })))
                .then(CommandManager.literal("buy")
                        .then(CommandManager.argument("implant", StringArgumentType.word())
                                .suggests((c, b) -> CommandSource.suggestMatching(
                                        Arrays.stream(Implant.values()).map(Implant::id), b))
                                .executes(c -> run(c.getSource(), p -> buy(p, StringArgumentType.getString(c, "implant"), true)))))
                .then(CommandManager.literal("remove")
                        .then(CommandManager.argument("implant", StringArgumentType.word())
                                .suggests((c, b) -> CommandSource.suggestMatching(
                                        Arrays.stream(Implant.values()).map(Implant::id), b))
                                .executes(c -> run(c.getSource(), p -> buy(p, StringArgumentType.getString(c, "implant"), false)))))
                .then(CommandManager.literal("therapy").executes(c -> run(c.getSource(), p -> Rules.therapy(CyberwareMod.store.get(p.getUuid())))))
                .executes(c -> run(c.getSource(), p -> { sendShop(p); return null; })));

        d.register(CommandManager.literal("fixer")
                .then(CommandManager.literal("accept").executes(c -> run(c.getSource(), p -> Rules.acceptJob(CyberwareMod.store.get(p.getUuid())))))
                .then(CommandManager.literal("complete").executes(c -> run(c.getSource(), p -> Rules.completeJob(CyberwareMod.store.get(p.getUuid())))))
                .executes(c -> run(c.getSource(), p -> { fixerInteract(p); return null; })));
    }

    /** Führt eine Aktion für den Spieler aus; Ergebnisse werden gemeldet, Attribute danach neu gesetzt. */
    private static int run(ServerCommandSource src, Function<ServerPlayerEntity, Result> action) {
        ServerPlayerEntity p = src.getPlayer();
        if (p == null) { src.sendError(Text.literal("Nur für Spieler.")); return 0; }
        Result r = action.apply(p);
        if (r != null) CyberwareMod.reply(p, r);
        Fx.applyAttributes(p, CyberwareMod.store.get(p.getUuid()));
        return r == null || r.ok() ? 1 : 0;
    }

    private static Result status(ServerPlayerEntity p) {
        PlayerState s = CyberwareMod.store.get(p.getUuid());
        StringBuilder sb = new StringBuilder("§b=== Cyberware ===§r\n");
        sb.append("Eddies: ").append(s.eddies).append("  Menschlichkeit: ").append(s.humanity).append("/")
          .append(Rules.MAX_HUMANITY).append(" (").append(Psychosis.of(s.humanity).displayName()).append(")\n")
          .append("Kapazität: ").append(s.usedCapacity()).append("/").append(Rules.MAX_CAPACITY).append("\n");
        for (BodyPart part : BodyPart.values()) {
            sb.append("§7").append(part.displayName()).append(":§r ");
            boolean any = false;
            for (Implant i : s.installed) if (i.part() == part) { sb.append(i.displayName()).append("  "); any = true; }
            if (!any) sb.append("-");
            sb.append("\n");
        }
        p.sendMessage(Text.literal(sb.toString().trim()), false);
        return null;
    }

    static void sendShop(ServerPlayerEntity p) {
        PlayerState s = CyberwareMod.store.get(p.getUuid());
        StringBuilder sb = new StringBuilder("§b=== Ripperdoc ===§r  Eddies: " + s.eddies + "  Kapazität: "
                + s.usedCapacity() + "/" + Rules.MAX_CAPACITY + "\n");
        for (BodyPart part : BodyPart.values()) {
            sb.append("§7").append(part.displayName()).append("§r\n");
            for (Implant i : Implant.values()) {
                if (i.part() != part) continue;
                sb.append(s.has(i) ? "§a✔ " : "  ").append("§f").append(i.id()).append("§7 - ").append(i.displayName())
                  .append(" | ").append(i.price()).append(" Eddies | Kap. ").append(i.capacity())
                  .append(" | -").append(i.humanityLoss()).append(" Menschl.\n    ").append(i.description()).append("\n");
            }
        }
        sb.append("§7/ripperdoc buy <id>, /ripperdoc remove <id>, /ripperdoc therapy (").append(Rules.THERAPY_COST).append(" Eddies)");
        p.sendMessage(Text.literal(sb.toString()), false);
    }

    static void fixerInteract(ServerPlayerEntity p) {
        PlayerState s = CyberwareMod.store.get(p.getUuid());
        if (!s.jobActive) {
            CyberwareMod.reply(p, Rules.acceptJob(s));
        } else {
            Result r = Rules.completeJob(s);
            CyberwareMod.reply(p, r);
        }
    }

    private static Result activate(ServerPlayerEntity p, String id) {
        var opt = Implant.byId(id);
        if (opt.isEmpty()) return Result.fail("Unbekanntes Implantat: " + id);
        PlayerState s = CyberwareMod.store.get(p.getUuid());
        Result r = Rules.activate(s, opt.get(), System.currentTimeMillis());
        if (r.ok()) opt.get().activeEffects().forEach(e -> Fx.addEffect(p, e));
        return r;
    }

    private static Result buy(ServerPlayerEntity p, String id, boolean install) {
        var opt = Implant.byId(id);
        if (opt.isEmpty()) return Result.fail("Unbekanntes Implantat: " + id);
        PlayerState s = CyberwareMod.store.get(p.getUuid());
        return install ? Rules.install(s, opt.get()) : Rules.remove(s, opt.get());
    }
}
