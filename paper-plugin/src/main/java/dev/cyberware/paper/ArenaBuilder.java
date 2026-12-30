package dev.cyberware.paper;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.generator.ChunkGenerator;

import java.util.Random;

/** Baut die Duell-Arena in einer eigenen, leeren Welt (Void). */
final class ArenaBuilder {
    static final int R = 20;      // Halbe Kantenlaenge: Arena ist 41 x 41
    static final int FLOOR_Y = 64;

    private ArenaBuilder() { }

    static final class VoidGenerator extends ChunkGenerator {
        @Override
        public Location getFixedSpawnLocation(World world, Random random) {
            return new Location(world, 0.5, FLOOR_Y + 1, 0.5);
        }
    }

    static World ensureWorld(String name) {
        World w = Bukkit.getWorld(name);
        if (w == null) {
            w = new WorldCreator(name).generator(new VoidGenerator()).generateStructures(false).createWorld();
        }
        return w;
    }

    private static void set(World w, int x, int y, int z, Material m) {
        w.getBlockAt(x, y, z).setType(m, false);
    }

    /** Baut die Arena um (0, 64, 0) und gibt die Spielfeld-Mitte zurueck. */
    static Location build(String worldName) {
        World w = ensureWorld(worldName);
        if (w == null) return null;

        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                boolean border = Math.abs(x) == R || Math.abs(z) == R;
                double dist = Math.sqrt(x * x + z * z);
                double padA = Math.sqrt((x + 12) * (x + 12) + z * z);
                double padB = Math.sqrt((x - 12) * (x - 12) + z * z);

                Material floor;
                if (border) floor = Material.LIGHT_BLUE_CONCRETE;
                else if (Math.round(dist) == 6) floor = Material.SEA_LANTERN;
                else if (padA <= 2.5 || padB <= 2.5) floor = Material.LIGHT_BLUE_CONCRETE;
                else if (x == 0 || z == 0) floor = Material.MAGENTA_CONCRETE;
                else floor = ((x + z) & 1) == 0 ? Material.BLACK_CONCRETE : Material.POLISHED_BLACKSTONE;
                set(w, x, FLOOR_Y, z, floor);
                set(w, x, FLOOR_Y - 1, z, Material.BLACK_CONCRETE);

                // Luft freiraeumen (beim Neubau), danach Waende
                for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 12; y++) set(w, x, y, z, Material.AIR);
                if (border) {
                    boolean pillar = (Math.abs(x) == R && Math.floorMod(z, 10) == 0) || (Math.abs(z) == R && Math.floorMod(x, 10) == 0);
                    for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 11; y++) {
                        set(w, x, y, z, pillar ? Material.POLISHED_BLACKSTONE_BRICKS : Material.BLACK_STAINED_GLASS);
                    }
                    if (pillar) set(w, x, FLOOR_Y + 12, z, Material.SEA_LANTERN);
                }
                // Unsichtbare Decke: haelt Ender-Perlen und Fliegen in der Arena
                set(w, x, FLOOR_Y + 13, z, Material.BARRIER);
            }
        }
        w.setTime(18000);
        w.setSpawnLocation(0, FLOOR_Y + 1, 0);
        return new Location(w, 0.5, FLOOR_Y + 1, 0.5);
    }
}
