package dev.cyberware.paper;

import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.ItemMeta;

/** Resource-Pack-Anbindung: eigene Item-Modelle und Versand des Packs. */
final class Models {
    static boolean enabled;

    private Models() { }

    static void apply(ItemMeta meta, String name) {
        if (!enabled) return;
        NamespacedKey key = NamespacedKey.fromString("cyberware:" + name);
        if (key != null) meta.setItemModel(key);
    }

    private static byte[] hex(String s) {
        if (s == null || s.length() != 40) return null;
        byte[] out = new byte[20];
        try {
            for (int i = 0; i < 20; i++) out[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        } catch (NumberFormatException e) { return null; }
        return out;
    }

    static void send(CyberwarePlugin plugin, Player p) {
        if (!enabled) return;
        String url = plugin.getConfig().getString("resource-pack.url", "");
        String sha1 = plugin.getConfig().getString("resource-pack.sha1", "");
        boolean force = plugin.getConfig().getBoolean("resource-pack.force", false);
        p.setResourcePack(url, hex(sha1), Component.text("Cyberware: eigene Chip-Texturen"), force);
    }
}
