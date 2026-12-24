package dev.cyberware.paper;

import dev.cyberware.core.AttrKey;
import dev.cyberware.core.AttrMod;
import dev.cyberware.core.EffectKey;
import dev.cyberware.core.EffectSpec;
import dev.cyberware.core.Implant;
import dev.cyberware.core.PlayerState;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Bildet Core-Schlüssel auf Paper-Attribute und -Effekte ab. */
final class Fx {
    private static final Map<AttrKey, Attribute> ATTRS = new EnumMap<>(AttrKey.class);
    private static final Map<EffectKey, PotionEffectType> EFFECTS = new EnumMap<>(EffectKey.class);

    static {
        ATTRS.put(AttrKey.MAX_HEALTH, Attribute.MAX_HEALTH);
        ATTRS.put(AttrKey.ARMOR, Attribute.ARMOR);
        ATTRS.put(AttrKey.ATTACK_DAMAGE, Attribute.ATTACK_DAMAGE);
        ATTRS.put(AttrKey.ATTACK_KNOCKBACK, Attribute.ATTACK_KNOCKBACK);
        ATTRS.put(AttrKey.ATTACK_SPEED, Attribute.ATTACK_SPEED);
        ATTRS.put(AttrKey.SAFE_FALL_DISTANCE, Attribute.SAFE_FALL_DISTANCE);
        ATTRS.put(AttrKey.JUMP_STRENGTH, Attribute.JUMP_STRENGTH);

        EFFECTS.put(EffectKey.SPEED, PotionEffectType.SPEED);
        EFFECTS.put(EffectKey.SLOWNESS, PotionEffectType.SLOWNESS);
        EFFECTS.put(EffectKey.HASTE, PotionEffectType.HASTE);
        EFFECTS.put(EffectKey.MINING_FATIGUE, PotionEffectType.MINING_FATIGUE);
        EFFECTS.put(EffectKey.STRENGTH, PotionEffectType.STRENGTH);
        EFFECTS.put(EffectKey.WEAKNESS, PotionEffectType.WEAKNESS);
        EFFECTS.put(EffectKey.RESISTANCE, PotionEffectType.RESISTANCE);
        EFFECTS.put(EffectKey.NAUSEA, PotionEffectType.NAUSEA);
        EFFECTS.put(EffectKey.BLINDNESS, PotionEffectType.BLINDNESS);
        EFFECTS.put(EffectKey.HUNGER, PotionEffectType.HUNGER);
        EFFECTS.put(EffectKey.NIGHT_VISION, PotionEffectType.NIGHT_VISION);
        EFFECTS.put(EffectKey.GLOWING, PotionEffectType.GLOWING);
    }

    private Fx() { }

    static void applyAttributes(Plugin plugin, Player player, PlayerState state) {
        // Alle eigenen Modifier entfernen
        for (Attribute a : ATTRS.values()) {
            AttributeInstance inst = player.getAttribute(a);
            if (inst == null) continue;
            for (AttributeModifier m : List.copyOf(inst.getModifiers())) {
                if (m.getKey().getNamespace().equals(plugin.getName().toLowerCase())) inst.removeModifier(m);
            }
        }
        // Passend zum Zustand setzen
        for (Implant i : state.installed) {
            List<AttrMod> mods = i.attributes();
            for (int n = 0; n < mods.size(); n++) {
                AttributeInstance inst = player.getAttribute(ATTRS.get(mods.get(n).key()));
                if (inst == null) continue;
                NamespacedKey key = new NamespacedKey(plugin, i.id() + "_" + n);
                inst.addModifier(new AttributeModifier(key, mods.get(n).amount(),
                        AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
            }
        }
        double max = player.getAttribute(Attribute.MAX_HEALTH).getValue();
        if (player.getHealth() > max) player.setHealth(max);
    }

    static void addEffect(Player player, EffectSpec spec) {
        player.addPotionEffect(new PotionEffect(EFFECTS.get(spec.key()), spec.ticks(), spec.amplifier(), false, true, true));
    }

    static void addQuietEffect(Player player, EffectKey key, int ticks) {
        player.addPotionEffect(new PotionEffect(EFFECTS.get(key), ticks, 0, true, false, false));
    }
}
