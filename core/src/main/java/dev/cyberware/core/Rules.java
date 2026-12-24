package dev.cyberware.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Alle Spielregeln, ohne Abhängigkeit von Minecraft. */
public final class Rules {
    public static final int MAX_CAPACITY = 12;
    public static final int MAX_HUMANITY = 100;
    public static final int START_EDDIES = 500;

    public static final int THERAPY_COST = 150;
    public static final int THERAPY_GAIN = 25;
    /** Natürliche Erholung: +1 Menschlichkeit pro 2 Minuten (2400 Ticks). */
    public static final int REGEN_INTERVAL_TICKS = 2400;

    public static final int JOB_KILLS_REQUIRED = 8;
    public static final int JOB_REWARD = 120;

    private Rules() { }

    public static Result install(PlayerState s, Implant i) {
        if (s.has(i)) return Result.fail(i.displayName() + " ist bereits installiert.");
        if (s.usedCapacity() + i.capacity() > MAX_CAPACITY)
            return Result.fail("Kapazitätslimit: " + s.usedCapacity() + "/" + MAX_CAPACITY + " belegt, "
                    + i.displayName() + " braucht " + i.capacity() + ".");
        if (s.eddies < i.price())
            return Result.fail("Zu wenig Eddies: " + i.price() + " nötig, du hast " + s.eddies + ".");
        if (s.humanity - i.humanityLoss() < 0)
            return Result.fail("Zu wenig Menschlichkeit für diese Operation (" + s.humanity + " übrig).");
        s.eddies -= i.price();
        s.humanity -= i.humanityLoss();
        s.installed.add(i);
        return Result.ok(i.displayName() + " installiert (-" + i.price() + " Eddies, -" + i.humanityLoss() + " Menschlichkeit).");
    }

    public static Result remove(PlayerState s, Implant i) {
        if (!s.has(i)) return Result.fail(i.displayName() + " ist nicht installiert.");
        s.installed.remove(i);
        s.eddies += i.refund();
        s.cooldownEnd.remove(i);
        return Result.ok(i.displayName() + " ausgebaut (+" + i.refund() + " Eddies).");
    }

    public static Result therapy(PlayerState s) {
        if (s.humanity >= MAX_HUMANITY) return Result.fail("Deine Menschlichkeit ist bereits voll.");
        if (s.eddies < THERAPY_COST) return Result.fail("Therapie kostet " + THERAPY_COST + " Eddies.");
        s.eddies -= THERAPY_COST;
        s.humanity = Math.min(MAX_HUMANITY, s.humanity + THERAPY_GAIN);
        return Result.ok("Therapie abgeschlossen (+" + THERAPY_GAIN + " Menschlichkeit).");
    }

    /** Prüft und verbucht Aktivierung (Abklingzeit, Menschlichkeitskosten). Effekte wendet die Plattform an. */
    public static Result activate(PlayerState s, Implant i, long nowMillis) {
        if (!i.isActive()) return Result.fail(i.displayName() + " hat keine aktive Fähigkeit.");
        if (!s.has(i)) return Result.fail(i.displayName() + " ist nicht installiert.");
        if (Psychosis.of(s.humanity) == Psychosis.PSYCHOSIS)
            return Result.fail("Cyberpsychose: Deine Implantate reagieren nicht mehr. Geh zur Therapie.");
        long end = s.cooldownEnd.getOrDefault(i, 0L);
        if (nowMillis < end)
            return Result.fail(i.displayName() + " lädt noch " + ((end - nowMillis + 999) / 1000) + " s.");
        s.humanity = Math.max(0, s.humanity - i.activationHumanityCost());
        s.cooldownEnd.put(i, nowMillis + i.cooldownSeconds() * 1000L);
        return Result.ok(i.displayName() + " aktiviert.");
    }

    /** Zufällige Cyberpsychose-Effekte; alle 100 Ticks pro Spieler aufrufen. */
    public static List<EffectSpec> psychosisPulse(PlayerState s, Random rnd) {
        List<EffectSpec> out = new ArrayList<>();
        if (s.installed.isEmpty()) return out;
        switch (Psychosis.of(s.humanity)) {
            case UNEASY -> { if (rnd.nextInt(10) == 0) out.add(new EffectSpec(EffectKey.NAUSEA, 60, 0)); }
            case DISTURBED -> {
                if (rnd.nextInt(4) == 0) out.add(new EffectSpec(EffectKey.NAUSEA, 100, 0));
            }
            case CRITICAL -> {
                if (rnd.nextInt(5) < 2) out.add(new EffectSpec(EffectKey.WEAKNESS, 200, 0));
                if (rnd.nextInt(5) == 0) out.add(new EffectSpec(EffectKey.BLINDNESS, 60, 0));
            }
            case PSYCHOSIS -> {
                out.add(new EffectSpec(EffectKey.SLOWNESS, 100, 0));
                if (rnd.nextBoolean()) out.add(new EffectSpec(EffectKey.BLINDNESS, 60, 0));
            }
            default -> { }
        }
        return out;
    }

    public static void regen(PlayerState s) {
        if (s.humanity < MAX_HUMANITY) s.humanity++;
    }

    // ---- Fixer ----
    public static Result acceptJob(PlayerState s) {
        if (s.jobActive) return Result.fail("Du hast schon einen Job: " + s.jobKills + "/" + JOB_KILLS_REQUIRED + " Monster.");
        s.jobActive = true;
        s.jobKills = 0;
        return Result.ok("Job angenommen: Töte " + JOB_KILLS_REQUIRED + " feindliche Monster. Belohnung: " + JOB_REWARD + " Eddies.");
    }

    public static void addKill(PlayerState s) {
        if (s.jobActive && s.jobKills < JOB_KILLS_REQUIRED) s.jobKills++;
    }

    public static Result completeJob(PlayerState s) {
        if (!s.jobActive) return Result.fail("Du hast keinen aktiven Job.");
        if (s.jobKills < JOB_KILLS_REQUIRED)
            return Result.fail("Noch nicht fertig: " + s.jobKills + "/" + JOB_KILLS_REQUIRED + " Monster.");
        s.jobActive = false;
        s.jobKills = 0;
        s.eddies += JOB_REWARD;
        return Result.ok("Job erledigt! +" + JOB_REWARD + " Eddies.");
    }
}
