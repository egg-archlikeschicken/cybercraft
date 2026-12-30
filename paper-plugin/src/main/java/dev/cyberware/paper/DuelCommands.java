package dev.cyberware.paper;

import dev.cyberware.core.PlayerState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class DuelCommands implements CommandExecutor, TabCompleter {
    private final CyberwarePlugin plugin;
    private final DuelManager duels;

    DuelCommands(CyberwarePlugin plugin, DuelManager duels) {
        this.plugin = plugin;
        this.duels = duels;
    }

    private static void msg(CommandSender s, String text, NamedTextColor c) { s.sendMessage(Component.text(text, c)); }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Nur fuer Spieler."); return true; }
        if (args.length == 0) {
            msg(p, "/duel <Spieler> | accept | decline | leave | stats [Spieler]", NamedTextColor.AQUA);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "item" -> {
                p.getInventory().addItem(ExtraItems.challenger());
                msg(p, "Duell-Herausforderer erhalten. Rechtsklick auf einen Spieler.", NamedTextColor.GREEN);
            }
            case "accept" -> duels.accept(p);
            case "decline" -> duels.decline(p);
            case "leave" -> {
                if (!duels.inDuel(p)) msg(p, "Du bist in keinem Duell.", NamedTextColor.RED);
                else duels.forfeit(p);
            }
            case "stats" -> {
                Player target = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : p;
                if (target == null) { msg(p, "Spieler nicht online.", NamedTextColor.RED); return true; }
                PlayerState s = plugin.state(target);
                msg(p, target.getName() + ": " + s.wins + " Siege, " + s.losses + " Niederlagen", NamedTextColor.GOLD);
            }
            case "arena" -> arena(p, args);
            default -> {
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) { msg(p, "Spieler nicht online: " + args[0], NamedTextColor.RED); return true; }
                duels.challenge(p, target);
            }
        }
        return true;
    }

    private void arena(Player p, String[] args) {
        if (!p.hasPermission("cyberware.admin")) { msg(p, "Keine Berechtigung.", NamedTextColor.RED); return; }
        String sub = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
        switch (sub) {
            case "create" -> {
                if (duels.inDuel(p)) { msg(p, "Nicht im Duell.", NamedTextColor.RED); return; }
                plugin.buildArena(p);
            }
            case "tp" -> {
                Location c = duels.center();
                if (c == null) { msg(p, "Noch keine Arena. /duel arena create", NamedTextColor.RED); return; }
                p.setGameMode(GameMode.CREATIVE);
                p.teleport(c);
            }
            case "back" -> {
                p.teleport(Bukkit.getWorlds().get(0).getSpawnLocation());
                p.setGameMode(GameMode.SURVIVAL);
            }
            default -> msg(p, "/duel arena create | tp | back", NamedTextColor.AQUA);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(List.of("accept", "decline", "leave", "stats", "item"));
            if (sender.hasPermission("cyberware.admin")) out.add("arena");
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        } else if (args.length == 2 && args[0].equalsIgnoreCase("arena") && sender.hasPermission("cyberware.admin")) {
            out.addAll(List.of("create", "tp", "back"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("stats")) {
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        }
        return out.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(last)).toList();
    }
}
