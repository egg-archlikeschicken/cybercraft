package dev.cyberware.paper;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;

/** Extra-Items fuers Duell (kein Flaechenschaden, nur Selbst-Effekte) und das Duell-Kit. */
final class ExtraItems {
    enum Type {
        STIM("Stim-Injektor", Material.AMETHYST_SHARD, 400, NamedTextColor.GREEN, "Regeneration II fuer 6 s. Abklingzeit 20 s."),
        OVERCLOCK("Overclock-Chip", Material.ECHO_SHARD, 600, NamedTextColor.AQUA, "Geschwindigkeit II fuer 5 s. Abklingzeit 30 s."),
        PHASE("Phasen-Dash", Material.PRISMARINE_SHARD, 160, NamedTextColor.LIGHT_PURPLE, "Kurzer Sprint nach vorne. Abklingzeit 8 s.");

        final String displayName;
        final Material material;
        final int cooldownTicks;
        final NamedTextColor color;
        final String description;

        Type(String displayName, Material material, int cooldownTicks, NamedTextColor color, String description) {
            this.displayName = displayName; this.material = material; this.cooldownTicks = cooldownTicks;
            this.color = color; this.description = description;
        }
    }

    private static NamespacedKey itemKey;
    private static NamespacedKey spawnerKey;
    private static NamespacedKey challengerKey;
    private static NamespacedKey deckKey;

    private ExtraItems() { }

    static void init(Plugin plugin) {
        itemKey = new NamespacedKey(plugin, "item");
        spawnerKey = new NamespacedKey(plugin, "spawner");
        challengerKey = new NamespacedKey(plugin, "challenger");
        deckKey = new NamespacedKey(plugin, "deck");
    }

    private static Component name(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    static ItemStack create(Type t, int amount) {
        ItemStack it = new ItemStack(t.material, amount);
        ItemMeta m = it.getItemMeta();
        m.displayName(name(t.displayName, t.color));
        m.lore(List.of(name(t.description, NamedTextColor.GRAY), name("Rechtsklick zum Benutzen", NamedTextColor.DARK_GRAY)));
        m.setEnchantmentGlintOverride(true);
        m.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, t.name());
        Models.apply(m, t.name().toLowerCase());
        it.setItemMeta(m);
        return it;
    }

    static Type read(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        String s = it.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        if (s == null) return null;
        try { return Type.valueOf(s); } catch (IllegalArgumentException e) { return null; }
    }

    static ItemStack spawner(String npcType) {
        ItemStack it = new ItemStack(Material.RECOVERY_COMPASS);
        ItemMeta m = it.getItemMeta();
        String label = npcType.equals(CyberwarePlugin.NPC_RIPPERDOC) ? "Ripperdoc-Spawner" : "Fixer-Spawner";
        m.displayName(name(label, NamedTextColor.GOLD));
        m.lore(List.of(name("Rechtsklick auf einen Block setzt den NPC.", NamedTextColor.GRAY)));
        m.setEnchantmentGlintOverride(true);
        m.getPersistentDataContainer().set(spawnerKey, PersistentDataType.STRING, npcType);
        Models.apply(m, "spawner");
        it.setItemMeta(m);
        return it;
    }

    static ItemStack deck() {
        ItemStack it = new ItemStack(Material.COMPASS);
        ItemMeta m = it.getItemMeta();
        m.displayName(name("Cyberdeck", NamedTextColor.AQUA));
        m.lore(List.of(name("Rechtsklick: Status, Duelle, Fixer, Handbuch.", NamedTextColor.GRAY)));
        m.setEnchantmentGlintOverride(true);
        m.setMaxStackSize(1);
        m.getPersistentDataContainer().set(deckKey, PersistentDataType.BYTE, (byte) 1);
        Models.apply(m, "deck");
        it.setItemMeta(m);
        return it;
    }

    static boolean isDeck(ItemStack it) {
        return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(deckKey, PersistentDataType.BYTE);
    }

    static boolean hasDeck(Player p) {
        for (ItemStack it : p.getInventory().getContents()) if (isDeck(it)) return true;
        return false;
    }

    static ItemStack challenger() {
        ItemStack it = new ItemStack(Material.BLAZE_ROD);
        ItemMeta m = it.getItemMeta();
        m.displayName(name("Duell-Herausforderer", NamedTextColor.RED));
        m.lore(List.of(name("Rechtsklick auf einen Spieler: 1v1 anfragen.", NamedTextColor.GRAY)));
        m.setEnchantmentGlintOverride(true);
        m.getPersistentDataContainer().set(challengerKey, PersistentDataType.BYTE, (byte) 1);
        Models.apply(m, "challenger");
        it.setItemMeta(m);
        return it;
    }

    static boolean isChallenger(ItemStack it) {
        return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(challengerKey, PersistentDataType.BYTE);
    }

    static String readSpawner(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(spawnerKey, PersistentDataType.STRING);
    }

    /** Benutzt ein Extra-Item. Gibt true zurueck, wenn es verbraucht wurde. */
    static boolean use(Player p, Type t) {
        if (p.hasCooldown(t.material)) {
            p.sendActionBar(name(t.displayName + " laedt noch ...", NamedTextColor.RED));
            return false;
        }
        switch (t) {
            case STIM -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 120, 1, false, true, true));
                p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 1.2, 0), 6, 0.4, 0.4, 0.4, 0);
                p.playSound(p.getLocation(), Sound.BLOCK_BREWING_STAND_BREW, 1f, 1.6f);
            }
            case OVERCLOCK -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 1, false, true, true));
                p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.1);
                p.playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.8f);
            }
            case PHASE -> {
                Vector dir = p.getLocation().getDirection().setY(0);
                if (dir.lengthSquared() < 1e-4) dir = new Vector(0, 0, 1);
                dir = dir.normalize().multiply(1.3).setY(0.2);
                p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 25, 0.3, 0.5, 0.3, 0.03);
                p.setVelocity(dir);
                p.playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 0.8f, 1.8f);
            }
        }
        p.setCooldown(t.material, t.cooldownTicks);
        return true;
    }

    private static ItemStack gear(Material m, Enchantment e1, int l1, Enchantment e2, int l2) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.addEnchant(e1, l1, true);
        meta.addEnchant(e2, l2, true);
        it.setItemMeta(meta);
        return it;
    }

    /** Diamond-SMP-Kit: gleiche Ausruestung fuer beide Duellanten. */
    static void giveDuelKit(Player p) {
        var inv = p.getInventory();
        inv.setHelmet(gear(Material.DIAMOND_HELMET, Enchantment.PROTECTION, 2, Enchantment.UNBREAKING, 2));
        inv.setChestplate(gear(Material.DIAMOND_CHESTPLATE, Enchantment.PROTECTION, 2, Enchantment.UNBREAKING, 2));
        inv.setLeggings(gear(Material.DIAMOND_LEGGINGS, Enchantment.PROTECTION, 2, Enchantment.UNBREAKING, 2));
        inv.setBoots(gear(Material.DIAMOND_BOOTS, Enchantment.PROTECTION, 2, Enchantment.UNBREAKING, 2));
        inv.setItem(0, gear(Material.DIAMOND_SWORD, Enchantment.SHARPNESS, 1, Enchantment.UNBREAKING, 2));
        inv.setItem(1, new ItemStack(Material.GOLDEN_APPLE, 6));
        inv.setItem(2, new ItemStack(Material.ENDER_PEARL, 2));
        inv.setItem(3, create(Type.STIM, 2));
        inv.setItem(4, create(Type.OVERCLOCK, 1));
        inv.setItem(5, create(Type.PHASE, 3));
        inv.setItem(7, deck());
        inv.setItem(8, new ItemStack(Material.COOKED_BEEF, 16));
        inv.setItemInOffHand(new ItemStack(Material.SHIELD));
    }

    static double maxHealth(Player p) {
        var a = p.getAttribute(Attribute.MAX_HEALTH);
        return a == null ? 20.0 : a.getValue();
    }
}
