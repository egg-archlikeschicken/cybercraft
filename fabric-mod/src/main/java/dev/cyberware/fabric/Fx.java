package dev.cyberware.fabric;

import dev.cyberware.core.AttrKey;
import dev.cyberware.core.AttrMod;
import dev.cyberware.core.EffectKey;
import dev.cyberware.core.EffectSpec;
import dev.cyberware.core.Implant;
import dev.cyberware.core.PlayerState;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Die einzige Stelle, die Core-Schlüssel auf Minecraft-Attribute und -Effekte abbildet. */
final class Fx {
    private static final Map<AttrKey, RegistryEntry<EntityAttribute>> ATTRS = new EnumMap<>(AttrKey.class);
    private static final Map<EffectKey, RegistryEntry<StatusEffect>> EFFECTS = new EnumMap<>(EffectKey.class);

    static {
        ATTRS.put(AttrKey.MAX_HEALTH, EntityAttributes.MAX_HEALTH);
        ATTRS.put(AttrKey.ARMOR, EntityAttributes.ARMOR);
        ATTRS.put(AttrKey.ATTACK_DAMAGE, EntityAttributes.ATTACK_DAMAGE);
        ATTRS.put(AttrKey.ATTACK_KNOCKBACK, EntityAttributes.ATTACK_KNOCKBACK);
        ATTRS.put(AttrKey.ATTACK_SPEED, EntityAttributes.ATTACK_SPEED);
        ATTRS.put(AttrKey.SAFE_FALL_DISTANCE, EntityAttributes.SAFE_FALL_DISTANCE);
        ATTRS.put(AttrKey.JUMP_STRENGTH, EntityAttributes.JUMP_STRENGTH);

        EFFECTS.put(EffectKey.SPEED, StatusEffects.SPEED);
        EFFECTS.put(EffectKey.SLOWNESS, StatusEffects.SLOWNESS);
        EFFECTS.put(EffectKey.HASTE, StatusEffects.HASTE);
        EFFECTS.put(EffectKey.MINING_FATIGUE, StatusEffects.MINING_FATIGUE);
        EFFECTS.put(EffectKey.STRENGTH, StatusEffects.STRENGTH);
        EFFECTS.put(EffectKey.WEAKNESS, StatusEffects.WEAKNESS);
        EFFECTS.put(EffectKey.RESISTANCE, StatusEffects.RESISTANCE);
        EFFECTS.put(EffectKey.NAUSEA, StatusEffects.NAUSEA);
        EFFECTS.put(EffectKey.BLINDNESS, StatusEffects.BLINDNESS);
        EFFECTS.put(EffectKey.HUNGER, StatusEffects.HUNGER);
        EFFECTS.put(EffectKey.NIGHT_VISION, StatusEffects.NIGHT_VISION);
        EFFECTS.put(EffectKey.GLOWING, StatusEffects.GLOWING);
    }

    private Fx() { }

    private static Identifier modId(Implant i, int index) {
        return Identifier.of("cyberware", i.id() + "_" + index);
    }

    /** Entfernt alle Cyberware-Modifier und setzt sie passend zum Zustand neu. */
    static void applyAttributes(ServerPlayerEntity player, PlayerState state) {
        for (Implant i : Implant.values()) {
            List<AttrMod> mods = i.attributes();
            for (int n = 0; n < mods.size(); n++) {
                EntityAttributeInstance inst = player.getAttributeInstance(ATTRS.get(mods.get(n).key()));
                if (inst == null) continue;
                inst.removeModifier(modId(i, n));
                if (state.has(i)) {
                    inst.addPersistentModifier(new EntityAttributeModifier(
                            modId(i, n), mods.get(n).amount(), EntityAttributeModifier.Operation.ADD_VALUE));
                }
            }
        }
        float max = player.getMaxHealth();
        if (player.getHealth() > max) player.setHealth(max);
    }

    static void addEffect(ServerPlayerEntity player, EffectSpec spec) {
        RegistryEntry<StatusEffect> effect = EFFECTS.get(spec.key());
        player.addStatusEffect(new StatusEffectInstance(effect, spec.ticks(), spec.amplifier(), false, true));
    }

    static void addQuietEffect(ServerPlayerEntity player, EffectKey key, int ticks) {
        player.addStatusEffect(new StatusEffectInstance(EFFECTS.get(key), ticks, 0, true, false));
    }
}
