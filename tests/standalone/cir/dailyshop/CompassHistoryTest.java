package cir.dailyshop;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;

/** Run against the development classpath without starting a client or server. */
public final class CompassHistoryTest {
    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    public static void main(String[] args) {
        var world = ResourceLocation.parse("minecraft:overworld");
        var other = ResourceLocation.parse("minecraft:the_end");
        for (int x : new int[]{-65, -33, -32, -1, 0, 31, 32, 63}) {
            for (int z : new int[]{-33, -32, -1, 0, 31, 32}) {
                var history = new CompassHistory();
                var survey = new CompassHistory.Coverage();
                history.complete(1, world, survey, 100);
                check(history.remaining(1, 100) == 0, "No chunk read, no cooldown");
                survey.add(x, z);
                history.complete(1, world, survey, 500);
                check(history.remaining(1, 500) == 12000 && history.remaining(1, 12499) == 1
                    && history.remaining(1, 12500) == 0, "Cooldown boundary");
                check(history.remaining(2, 501) == 0, "Cooldown shared between compasses");
                for (int dx = -4; dx <= 4; dx++) {
                    for (int dz = -4; dz <= 4; dz++) {
                        var pos = new ChunkPos(x + dx, z + dz);
                        boolean blocked = Math.abs(dx) + Math.abs(dz) < 3;
                        check(history.blocked(1, world, pos) == blocked, "Wrong Manhattan distance");
                        check(!history.blocked(1, other, pos), "Coordinates shared across dimensions");
                        check(!history.blocked(2, world, pos), "Coordinates shared across compasses");
                    }
                }
                var more = new CompassHistory.Coverage();
                more.add(x + 5, z);
                more.add(x - 64, z + 32);
                history.complete(1, world, more, 13000);
                var all = history.surveyed(1, world);
                check(all.contains(x, z) && all.contains(x + 5, z) && all.contains(x - 64, z + 32)
                    && !all.contains(x + 1, z), "Incorrect coverage merge");
                history.clear();
                check(history.remaining(1, 13001) == 0 && history.surveyed(1, world) == null,
                    "Shutdown must discard time and area restrictions");
            }
        }
        System.out.println("Compass history passed: 48 region boundaries, 3888 distance checks, time, ID, dimension and shutdown.");
    }
}
