package dev.cyberware.core;

public enum Psychosis {
    STABLE("Stabil"), UNEASY("Unruhig"), DISTURBED("Gestört"), CRITICAL("Kritisch"), PSYCHOSIS("Cyberpsychose");

    private final String displayName;
    Psychosis(String displayName) { this.displayName = displayName; }
    public String displayName() { return displayName; }

    public static Psychosis of(int humanity) {
        if (humanity >= 60) return STABLE;
        if (humanity >= 40) return UNEASY;
        if (humanity >= 20) return DISTURBED;
        if (humanity >= 1) return CRITICAL;
        return PSYCHOSIS;
    }
}
