package dev.cyberware.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

/** Speichert Spielerzustände in einer einfachen .properties-Datei (keine externen Bibliotheken). */
public final class StateStore {
    private final Path file;
    private final Map<UUID, PlayerState> states = new HashMap<>();

    public StateStore(Path file) { this.file = file; }

    public synchronized PlayerState get(UUID id) {
        return states.computeIfAbsent(id, PlayerState::new);
    }

    public synchronized void load() throws IOException {
        states.clear();
        if (!Files.exists(file)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file)) { p.load(in); }
        for (String key : p.stringPropertyNames()) {
            if (!key.endsWith(".humanity")) continue;
            String uuid = key.substring(0, key.length() - ".humanity".length());
            UUID id;
            try { id = UUID.fromString(uuid); } catch (IllegalArgumentException e) { continue; }
            PlayerState s = new PlayerState(id);
            s.humanity = intOf(p, uuid + ".humanity", Rules.MAX_HUMANITY);
            s.eddies = intOf(p, uuid + ".eddies", Rules.START_EDDIES);
            s.jobActive = Boolean.parseBoolean(p.getProperty(uuid + ".jobActive", "false"));
            s.jobKills = intOf(p, uuid + ".jobKills", 0);
            s.wins = intOf(p, uuid + ".wins", 0);
            s.losses = intOf(p, uuid + ".losses", 0);
            String list = p.getProperty(uuid + ".installed", "");
            for (String part : list.split(",")) Implant.byId(part).ifPresent(s.installed::add);
            states.put(id, s);
        }
    }

    public synchronized void save() throws IOException {
        Properties p = new Properties();
        for (PlayerState s : states.values()) {
            String u = s.id.toString();
            p.setProperty(u + ".humanity", Integer.toString(s.humanity));
            p.setProperty(u + ".eddies", Integer.toString(s.eddies));
            p.setProperty(u + ".jobActive", Boolean.toString(s.jobActive));
            p.setProperty(u + ".jobKills", Integer.toString(s.jobKills));
            p.setProperty(u + ".wins", Integer.toString(s.wins));
            p.setProperty(u + ".losses", Integer.toString(s.losses));
            StringBuilder sb = new StringBuilder();
            for (Implant i : s.installed) { if (sb.length() > 0) sb.append(','); sb.append(i.id()); }
            p.setProperty(u + ".installed", sb.toString());
        }
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try (OutputStream out = Files.newOutputStream(tmp)) { p.store(out, "Cyberware player data"); }
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
    }

    private static int intOf(Properties p, String key, int def) {
        try { return Integer.parseInt(p.getProperty(key, Integer.toString(def))); }
        catch (NumberFormatException e) { return def; }
    }
}
