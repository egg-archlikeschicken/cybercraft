package dev.cyberware.paper;

import dev.cyberware.core.Implant;

import java.util.List;

/** Beschreibung einer Faehigkeit: je Implantat zwei (Rechtsklick und Sneak+Rechtsklick). */
record AbilityDef(Implant implant, boolean sneak, String name, String desc, int energy, int cooldownSec, int humanity) {

    private static final List<AbilityDef> ALL = List.of(
            new AbilityDef(Implant.MANTIS_BLADES, false, "Lunge", "Stoss nach vorn. Alles auf der Linie nimmt 5 Schaden.", 25, 10, 0),
            new AbilityDef(Implant.MANTIS_BLADES, true, "Hemorrhage", "Dein naechster Treffer blutet 4 s lang.", 20, 15, 0),
            new AbilityDef(Implant.GORILLA_ARMS, false, "Seismic Slam", "Bodenschlag: 4 Schaden, wirft alles im Umkreis hoch.", 30, 14, 0),
            new AbilityDef(Implant.GORILLA_ARMS, true, "Hook", "Reisst ein Ziel auf bis zu 10 Bloecke zu dir.", 25, 12, 0),
            new AbilityDef(Implant.BERSERK, false, "Redline", "8 s Staerke II und Resistenz. Danach Hunger.", 35, 45, 3),
            new AbilityDef(Implant.BERSERK, true, "Purge", "Raeumt alle Debuffs ab, kurzer Speed.", 20, 25, 1),
            new AbilityDef(Implant.TITANIUM_BONES, false, "Plating", "2 Absorptionsherzen fuer 8 s.", 25, 25, 0),
            new AbilityDef(Implant.TITANIUM_BONES, true, "Repulse", "Stoesst alle im Umkreis von 4 Bloecken weg.", 30, 18, 0),
            new AbilityDef(Implant.REINFORCED_TENDONS, false, "Pounce", "Weiter Sprung, weiche Landung.", 20, 10, 0),
            new AbilityDef(Implant.REINFORCED_TENDONS, true, "Brace", "2,5 s lang nur 40% Schaden.", 25, 20, 0),
            new AbilityDef(Implant.FORTIFIED_ANKLES, false, "Hop", "5 s Sprungkraft III.", 20, 18, 0),
            new AbilityDef(Implant.FORTIFIED_ANKLES, true, "Slipstream", "7 s Speed I mit Leuchtspur.", 20, 22, 0),
            new AbilityDef(Implant.KIROSHI_OPTICS, false, "Sweep", "Scan auf 20 Bloecke: Spieler und Monster leuchten 6 s.", 20, 20, 0),
            new AbilityDef(Implant.KIROSHI_OPTICS, true, "Tag", "Markiert ein Ziel 8 s lang: deine Treffer machen +2.", 25, 18, 0),
            new AbilityDef(Implant.SANDEVISTAN, false, "Dilate", "6 s Speed II und Eile II mit Nachbildern. Danach Hunger.", 40, 45, 4),
            new AbilityDef(Implant.SANDEVISTAN, true, "Stasis", "Blase mit 5 Bloecken Radius: alle darin sind 3 s langsam.", 45, 50, 3),
            new AbilityDef(Implant.NEURO_PUMP, false, "Flush", "Raeumt Debuffs ab, Regeneration II fuer 5 s.", 25, 25, 1),
            new AbilityDef(Implant.NEURO_PUMP, true, "Overload", "Sperrt die Chips des Ziels fuer 5 s.", 35, 30, 1)
    );

    static AbilityDef of(Implant i, boolean sneak) {
        for (AbilityDef d : ALL) if (d.implant == i && d.sneak == sneak) return d;
        throw new IllegalArgumentException(i + " " + sneak);
    }

    String key() { return implant.id() + (sneak ? "_s" : "_r"); }

    String trigger() { return sneak ? "Sneak+Rechtsklick" : "Rechtsklick"; }

    static String passive(Implant i) {
        return switch (i) {
            case MANTIS_BLADES -> "+2 Angriffsschaden";
            case GORILLA_ARMS -> "+1 Schaden, +1 Rueckstoss";
            case BERSERK -> "keiner (nur aktiv)";
            case TITANIUM_BONES -> "+2 Herzen, +2 Ruestung";
            case REINFORCED_TENDONS -> "+0,4 Angriffstempo";
            case FORTIFIED_ANKLES -> "+4 Fallhoehe, hoeherer Sprung";
            case KIROSHI_OPTICS -> "Nachtsicht";
            case SANDEVISTAN -> "keiner (nur aktiv)";
            case NEURO_PUMP -> "+1 Herz pro Monster-Kill";
        };
    }
}
