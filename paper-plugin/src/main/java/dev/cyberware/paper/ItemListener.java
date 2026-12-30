package dev.cyberware.paper;

import org.bukkit.Location;
import org.bukkit.block.Block;
import dev.cyberware.core.Implant;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

final class ItemListener implements Listener {
    private final CyberwarePlugin plugin;

    ItemListener(CyberwarePlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = e.getItem();
        if (item == null) return;
        Player p = e.getPlayer();

        // NPC-Spawner (nur Admins)
        String npc = ExtraItems.readSpawner(item);
        if (npc != null) {
            e.setUseInteractedBlock(Event.Result.DENY);
            e.setUseItemInHand(Event.Result.DENY);
            if (!p.hasPermission("cyberware.admin")) return;
            Block clicked = e.getClickedBlock();
            if (clicked == null) { p.sendMessage("Klicke auf einen Block."); return; }
            Location loc = clicked.getRelative(e.getBlockFace()).getLocation().add(0.5, 0, 0.5);
            loc.setYaw(p.getLocation().getYaw() + 180f);
            plugin.spawnNpc(loc, npc);
            item.setAmount(item.getAmount() - 1);
            return;
        }

        // Cyberdeck
        if (ExtraItems.isDeck(item)) {
            e.setUseInteractedBlock(Event.Result.DENY);
            e.setUseItemInHand(Event.Result.DENY);
            Deck.main(plugin, p);
            return;
        }

        // Chips: Rechtsklick = Faehigkeit 1, Sneak+Rechtsklick = Faehigkeit 2
        Implant chip = Chips.read(item);
        if (chip != null) {
            e.setUseInteractedBlock(Event.Result.DENY);
            e.setUseItemInHand(Event.Result.DENY);
            plugin.neuro().cast(p, chip, p.isSneaking());
            return;
        }

        // Duell-Extra-Items
        ExtraItems.Type t = ExtraItems.read(item);
        if (t == null) return;
        e.setUseInteractedBlock(Event.Result.DENY);
        e.setUseItemInHand(Event.Result.DENY);
        if (ExtraItems.use(p, t)) item.setAmount(item.getAmount() - 1);
    }

    @EventHandler
    public void onEntity(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        ItemStack item = p.getInventory().getItemInMainHand();
        if (Chips.isChip(item) || ExtraItems.isDeck(item)) { e.setCancelled(true); return; }
        if (ExtraItems.isChallenger(item) && e.getRightClicked() instanceof Player target) {
            e.setCancelled(true);
            plugin.duels().challenge(p, target);
        }
    }
}
