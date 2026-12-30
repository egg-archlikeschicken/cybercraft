package dev.cyberware.core;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class PlayerState {
    public final UUID id;
    public final Set<Implant> installed = EnumSet.noneOf(Implant.class);
    public int humanity = Rules.MAX_HUMANITY;
    public int eddies = Rules.START_EDDIES;
    public boolean jobActive;
    public int jobKills;
    public int wins;
    public int losses;
    /** Nicht persistiert: Ende der Abklingzeit in Millisekunden. */
    public final Map<Implant, Long> cooldownEnd = new EnumMap<>(Implant.class);

    public PlayerState(UUID id) { this.id = id; }

    public boolean has(Implant i) { return installed.contains(i); }

    public int usedCapacity() {
        int sum = 0;
        for (Implant i : installed) sum += i.capacity();
        return sum;
    }
}
