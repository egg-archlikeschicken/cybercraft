package dev.cyberware.core;

public enum BodyPart {
    ARMS("Arme"), SKELETON("Skelett"), BRAIN("Gehirn");

    private final String displayName;

    BodyPart(String displayName) { this.displayName = displayName; }

    public String displayName() { return displayName; }
}
