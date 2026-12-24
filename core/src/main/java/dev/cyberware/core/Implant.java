package dev.cyberware.core;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static dev.cyberware.core.AttrKey.*;
import static dev.cyberware.core.EffectKey.*;

/** Die 9 Implantate: 3 Körperteile mit je 3 Upgrades. Werte sind bewusst moderat (Vanilla-PvP bleibt Vanilla). */
public enum Implant {
    // ---- Arme ----
    MANTIS_BLADES(BodyPart.ARMS, "Mantis-Klingen", 4, 400, 12,
            "+2 Angriffsschaden im Nahkampf.",
            List.of(new AttrMod(ATTACK_DAMAGE, 2.0)), List.of(), 0, 0, false, false),
    GORILLA_ARMS(BodyPart.ARMS, "Gorilla-Arme", 5, 600, 15,
            "+1 Angriffsschaden und starker Rückstoß.",
            List.of(new AttrMod(ATTACK_DAMAGE, 1.0), new AttrMod(ATTACK_KNOCKBACK, 1.0)), List.of(), 0, 0, false, false),
    BERSERK(BodyPart.ARMS, "Berserk", 4, 500, 14,
            "Aktiv: 8 s Stärke II und Resistenz I, danach Hunger. Kostet 3 Menschlichkeit, 60 s Abklingzeit.",
            List.of(), List.of(new EffectSpec(STRENGTH, 160, 1), new EffectSpec(RESISTANCE, 160, 0), new EffectSpec(HUNGER, 200, 1)),
            60, 3, false, false),

    // ---- Skelett ----
    TITANIUM_BONES(BodyPart.SKELETON, "Titan-Knochen", 3, 350, 8,
            "+2 Herzen maximale Gesundheit, +2 Rüstung.",
            List.of(new AttrMod(MAX_HEALTH, 4.0), new AttrMod(ARMOR, 2.0)), List.of(), 0, 0, false, false),
    REINFORCED_TENDONS(BodyPart.SKELETON, "Verstärkte Sehnen", 3, 300, 8,
            "+0,4 Angriffsgeschwindigkeit.",
            List.of(new AttrMod(ATTACK_SPEED, 0.4)), List.of(), 0, 0, false, false),
    FORTIFIED_ANKLES(BodyPart.SKELETON, "Gepanzerte Knöchel", 2, 250, 6,
            "+4 Blöcke sichere Fallhöhe, etwas höhere Sprünge.",
            List.of(new AttrMod(SAFE_FALL_DISTANCE, 4.0), new AttrMod(JUMP_STRENGTH, 0.06)), List.of(), 0, 0, false, false),

    // ---- Gehirn ----
    KIROSHI_OPTICS(BodyPart.BRAIN, "Kiroshi-Optik", 2, 300, 5,
            "Passiv: Nachtsicht.",
            List.of(), List.of(), 0, 0, true, false),
    SANDEVISTAN(BodyPart.BRAIN, "Sandevistan", 5, 800, 20,
            "Aktiv: 6 s Geschwindigkeit II und Eile II, danach Hunger. Kostet 4 Menschlichkeit, 45 s Abklingzeit.",
            List.of(), List.of(new EffectSpec(SPEED, 120, 1), new EffectSpec(HASTE, 120, 1), new EffectSpec(HUNGER, 200, 1)),
            45, 4, false, false),
    NEURO_PUMP(BodyPart.BRAIN, "Neuro-Pumpe", 3, 450, 8,
            "Heilt 1 Herz pro getötetem Monster.",
            List.of(), List.of(), 0, 0, false, true);

    private final BodyPart part;
    private final String displayName;
    private final int capacity;
    private final int price;
    private final int humanityLoss;
    private final String description;
    private final List<AttrMod> attributes;
    private final List<EffectSpec> activeEffects;
    private final int cooldownSeconds;
    private final int activationHumanityCost;
    private final boolean nightVision;
    private final boolean healOnKill;

    Implant(BodyPart part, String displayName, int capacity, int price, int humanityLoss, String description,
            List<AttrMod> attributes, List<EffectSpec> activeEffects, int cooldownSeconds,
            int activationHumanityCost, boolean nightVision, boolean healOnKill) {
        this.part = part; this.displayName = displayName; this.capacity = capacity; this.price = price;
        this.humanityLoss = humanityLoss; this.description = description; this.attributes = attributes;
        this.activeEffects = activeEffects; this.cooldownSeconds = cooldownSeconds;
        this.activationHumanityCost = activationHumanityCost; this.nightVision = nightVision; this.healOnKill = healOnKill;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public BodyPart part() { return part; }
    public String displayName() { return displayName; }
    public int capacity() { return capacity; }
    public int price() { return price; }
    public int humanityLoss() { return humanityLoss; }
    public String description() { return description; }
    public List<AttrMod> attributes() { return attributes; }
    public List<EffectSpec> activeEffects() { return activeEffects; }
    public int cooldownSeconds() { return cooldownSeconds; }
    public int activationHumanityCost() { return activationHumanityCost; }
    public boolean nightVision() { return nightVision; }
    public boolean healOnKill() { return healOnKill; }
    public boolean isActive() { return !activeEffects.isEmpty(); }
    public int refund() { return price / 2; }

    public static Optional<Implant> byId(String id) {
        if (id == null) return Optional.empty();
        for (Implant i : values()) if (i.id().equalsIgnoreCase(id.trim())) return Optional.of(i);
        return Optional.empty();
    }
}
