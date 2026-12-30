package dev.cyberware.paper;

import dev.cyberware.core.BodyPart;
import dev.cyberware.core.Implant;
import dev.cyberware.core.PlayerState;
import dev.cyberware.core.Psychosis;
import dev.cyberware.core.Result;
import dev.cyberware.core.Rules;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

final class CyberCommands implements CommandExecutor, TabCompleter {
    private final CyberwarePlugin plugin;

    CyberCommands(CyberwarePlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String name = cmd.getName().toLowerCase(Locale.ROOT);
        if (name.equals("cyberware")) return admin(sender, args);
        if (!(sender instanceof Player p)) { sender.sendMessage("Nur für Spieler."); return true; }
        switch (name) {
            case "cyber" -> cyber(p, args);
            case "ripperdoc" -> ripperdoc(p, args);
            case "fixer" -> fixer(p, args);
            case "guide" -> guide(p, args);
            default -> { return false; }
        }
        return true;
    }

    private void cyber(Player p, String[] args) {
        if (args.length >= 2 && args[0].equalsIgnoreCase("activate")) {
            var opt = Implant.byId(args[1]);
            if (opt.isEmpty()) { plugin.reply(p, Result.fail("Unbekanntes Implantat: " + args[1])); return; }
            plugin.neuro().cast(p, opt.get(), args.length > 2 && args[2].equalsIgnoreCase("sneak"));
            return;
        }
        PlayerState s = plugin.state(p);
        p.sendMessage(Component.text("=== Cyberware ===", NamedTextColor.AQUA));
        p.sendMessage(Component.text("Eddies: " + s.eddies + "  Menschlichkeit: " + s.humanity + "/" + Rules.MAX_HUMANITY
                + " (" + Psychosis.of(s.humanity).displayName() + ")  Kapazität: " + s.usedCapacity() + "/" + Rules.MAX_CAPACITY));
        for (BodyPart part : BodyPart.values()) {
            StringBuilder sb = new StringBuilder(part.displayName() + ": ");
            boolean any = false;
            for (Implant i : s.installed) if (i.part() == part) { sb.append(i.displayName()).append("  "); any = true; }
            if (!any) sb.append("-");
            p.sendMessage(Component.text(sb.toString(), NamedTextColor.GRAY));
        }
        p.sendMessage(Component.text("Aktivieren: Sneak + F oder /cyber activate <id>", NamedTextColor.DARK_GRAY));
    }

    private void ripperdoc(Player p, String[] args) {
        if (args.length == 0) { RipperdocGui.open(plugin, p); return; }
        PlayerState s = plugin.state(p);
        Result r;
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "therapy" -> r = Rules.therapy(s);
            case "chips" -> { Chips.ensure(plugin, p); r = Result.ok("Chips geprueft."); }
            case "buy", "remove" -> {
                var opt = args.length > 1 ? Implant.byId(args[1]) : java.util.Optional.<Implant>empty();
                if (opt.isEmpty()) { plugin.reply(p, Result.fail("Implantat angeben, z. B. /ripperdoc buy sandevistan")); return; }
                r = args[0].equalsIgnoreCase("buy") ? Rules.install(s, opt.get()) : Rules.remove(s, opt.get());
            }
            default -> { RipperdocGui.open(plugin, p); return; }
        }
        plugin.reply(p, r);
        plugin.refresh(p);
    }

    private void guide(Player p, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("get")) {
            p.getInventory().addItem(Guide.create());
            p.sendMessage(Component.text("Handbuch im Inventar.", NamedTextColor.GREEN));
        } else {
            p.openBook(Guide.create());
        }
    }

    private void fixer(Player p, String[] args) {
        PlayerState s = plugin.state(p);
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        Result r = switch (sub) {
            case "accept" -> Rules.acceptJob(s);
            case "complete" -> Rules.completeJob(s);
            default -> s.jobActive ? Result.ok("Aktueller Job: " + s.jobKills + "/" + Rules.JOB_KILLS_REQUIRED + " Monster.")
                    : Result.ok("Kein Job aktiv. /fixer accept: " + Rules.JOB_KILLS_REQUIRED + " Monster töten, " + Rules.JOB_REWARD + " Eddies.");
        };
        plugin.reply(p, r);
    }

    private boolean admin(CommandSender sender, String[] args) {
        if (args.length >= 2 && args[0].equalsIgnoreCase("npc") && sender instanceof Player p) {
            String type = args[1].toLowerCase(Locale.ROOT);
            if (type.equals("remove")) {
                p.sendMessage(Component.text(plugin.removeNearbyNpcs(p) + " NPC(s) entfernt.", NamedTextColor.GREEN));
                return true;
            }
            if (!type.equals(CyberwarePlugin.NPC_RIPPERDOC) && !type.equals(CyberwarePlugin.NPC_FIXER)) return false;
            plugin.spawnNpc(p.getLocation(), type);
            p.sendMessage(Component.text("NPC erstellt: " + type, NamedTextColor.GREEN));
            return true;
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("spawner") && sender instanceof Player p) {
            String type = args[1].toLowerCase(Locale.ROOT);
            if (!type.equals(CyberwarePlugin.NPC_RIPPERDOC) && !type.equals(CyberwarePlugin.NPC_FIXER)) return false;
            p.getInventory().addItem(ExtraItems.spawner(type));
            p.sendMessage(Component.text("Spawner erhalten. Rechtsklick auf einen Block setzt den NPC.", NamedTextColor.GREEN));
            return true;
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            Player target = plugin.getServer().getPlayerExact(args[1]);
            if (target == null) { sender.sendMessage("Spieler nicht online."); return true; }
            try { plugin.state(target).eddies += Integer.parseInt(args[2]); }
            catch (NumberFormatException e) { sender.sendMessage("Ungueltige Zahl."); return true; }
            sender.sendMessage("Eddies vergeben.");
            return true;
        }
        return false;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        String name = cmd.getName().toLowerCase(Locale.ROOT);
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> options = List.of();
        if (args.length == 1) {
            options = switch (name) {
                case "cyber" -> List.of("status", "activate");
                case "ripperdoc" -> List.of("buy", "remove", "therapy", "chips");
                case "fixer" -> List.of("accept", "complete");
                case "cyberware" -> List.of("npc", "spawner", "give");
                default -> List.of();
            };
        } else if (args.length == 2) {
            if (name.equals("cyberware") && args[0].equalsIgnoreCase("npc")) options = List.of("ripperdoc", "fixer", "remove");
            else if (name.equals("cyberware") && args[0].equalsIgnoreCase("spawner")) options = List.of("ripperdoc", "fixer");
            else if (name.equals("cyber") || name.equals("ripperdoc"))
                options = Arrays.stream(Implant.values()).map(Implant::id).toList();
        }
        return options.stream().filter(o -> o.startsWith(last)).toList();
    }
}
