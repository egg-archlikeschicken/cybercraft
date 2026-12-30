package dev.cyberware.core;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import java.util.UUID;

public class SelfTest {
    static int checks = 0;
    static void check(boolean c, String m) { checks++; if (!c) throw new AssertionError(m); }

    public static void main(String[] a) throws Exception {
        PlayerState s = new PlayerState(UUID.randomUUID());
        check(Rules.install(s, Implant.TITANIUM_BONES).ok(), "install bones");
        check(s.eddies == 150 && s.humanity == 92, "costs applied");
        check(!Rules.install(s, Implant.TITANIUM_BONES).ok(), "no duplicate");
        check(!Rules.install(s, Implant.SANDEVISTAN).ok(), "not enough eddies");
        s.eddies = 10_000;
        check(Rules.install(s, Implant.SANDEVISTAN).ok(), "sandevistan"); // cap 3+5=8
        check(Rules.install(s, Implant.MANTIS_BLADES).ok(), "mantis");    // cap 12
        check(!Rules.install(s, Implant.KIROSHI_OPTICS).ok(), "capacity limit");
        check(s.usedCapacity() == 12, "capacity 12");
        long now = 1_000_000L;
        check(Rules.activate(s, Implant.SANDEVISTAN, now).ok(), "activate");
        check(!Rules.activate(s, Implant.SANDEVISTAN, now + 1000).ok(), "cooldown");
        check(Rules.activate(s, Implant.SANDEVISTAN, now + 46_000).ok(), "after cooldown");
        check(!Rules.activate(s, Implant.MANTIS_BLADES, now).ok(), "passive cannot activate");
        int e = s.eddies;
        check(Rules.remove(s, Implant.MANTIS_BLADES).ok() && s.eddies == e + 200, "refund");
        // therapy + regen
        s.humanity = 10;
        check(Rules.therapy(s).ok() && s.humanity == 35, "therapy");
        // psychosis
        s.humanity = 0;
        check(!Rules.activate(s, Implant.SANDEVISTAN, now + 999_999).ok(), "psychosis blocks");
        check(!Rules.psychosisPulse(s, new Random(1)).isEmpty(), "pulse at psychosis");
        check(Psychosis.of(100) == Psychosis.STABLE && Psychosis.of(39) == Psychosis.DISTURBED, "stages");
        // job
        PlayerState j = new PlayerState(UUID.randomUUID());
        check(!Rules.completeJob(j).ok(), "no job");
        check(Rules.acceptJob(j).ok(), "accept");
        for (int i = 0; i < 20; i++) Rules.addKill(j);
        check(j.jobKills == Rules.JOB_KILLS_REQUIRED, "kill cap");
        check(Rules.completeJob(j).ok() && j.eddies == 620, "reward");
        // persistence
        Path f = Files.createTempFile("cw", ".properties");
        StateStore st = new StateStore(f);
        PlayerState p = st.get(s.id);
        p.installed.addAll(s.installed); p.humanity = 33; p.eddies = 777; p.jobActive = true; p.jobKills = 3; p.wins = 5; p.losses = 2;
        st.save();
        StateStore st2 = new StateStore(f); st2.load();
        PlayerState q = st2.get(s.id);
        check(q.humanity == 33 && q.eddies == 777 && q.jobKills == 3 && q.wins == 5 && q.losses == 2 && q.jobActive && q.installed.equals(p.installed), "roundtrip");
        check(Implant.byId("SANDEVISTAN").isPresent() && Implant.byId("nope").isEmpty(), "byId");
        System.out.println("OK: " + checks + " checks passed");
    }
}
