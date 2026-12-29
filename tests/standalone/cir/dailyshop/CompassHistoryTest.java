package cir.dailyshop;

import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;

/** Run against the development classpath without starting a client or server. */
public final class CompassHistoryTest {
    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    public static void main(String[] args) {
        var player = new UUID(1, 0);
        var recipient = new UUID(2, 0);
        var world = ResourceLocation.parse("minecraft:overworld");
        var other = ResourceLocation.parse("minecraft:the_end");
        int successes = 0;
        for (int n = 1; n <= 5; n++) {
            check(CompassRank.afterSearch(successes, false) == successes, "Empty survey counted");
            successes = CompassRank.afterSearch(successes, true);
            check(successes == n && CompassRank.forSearches(n) == (n < 5 ? CompassRank.I : CompassRank.II),
                "Wrong rank after search " + n);
        }
        check(CompassRank.afterSearch(5, true) == 5, "Progress should cap at rank II");
        var timed = new CompassHistory();
        var visit = new CompassHistory.Coverage();
        visit.add(-1, -1);
        timed.complete(player, 1, world, visit, 10, CompassRank.I);
        timed.complete(recipient, 2, world, visit, 20, CompassRank.II);
        check(timed.remaining(recipient, 2, 20) == 6000, "II must recharge in 5 minutes");
        check(timed.remaining(recipient, 1, 30) == 11980 && timed.remaining(player, 2, 30) == 11980,
            "Switching rank should respect both deadlines");
        check(timed.remaining(recipient, 2, 6019) == 1 && timed.remaining(recipient, 2, 6020) == 0
            && timed.remaining(player, 1, 6020) == 5990, "Rank II should expire before an earlier rank I scan");
        check(timed.blocked(2, world, new ChunkPos(-1, -1)), "Upgrade reset coverage");
        timed.complete(recipient, 2, world, visit, 6021, CompassRank.ASCENDED);
        check(timed.remaining(recipient, 2, 6021) == 3000 && timed.remaining(recipient, 2, 9021) == 0,
            "Ascended recharge must last 2 minutes and 30 seconds");
        for (int x : new int[]{-65, -33, -32, -1, 0, 31, 32, 63}) {
            for (int z : new int[]{-33, -32, -1, 0, 31, 32}) {
                var history = new CompassHistory();
                var survey = new CompassHistory.Coverage();
                history.complete(player, 1, world, survey, 100, CompassRank.I);
                check(history.remaining(player, 1, 100) == 0, "No chunk read, no cooldown");
                survey.add(x, z);
                history.complete(player, 1, world, survey, 500, CompassRank.I);
                check(history.remaining(player, 1, 500) == 12000, "Cooldown starts at completion");
                check(history.remaining(player, 2, 501) == 11999, "Swapping compasses bypassed player cooldown");
                check(history.remaining(recipient, 1, 501) == 11999, "Transfer bypassed item cooldown");
                check(history.remaining(recipient, 2, 501) == 0, "Independent player and compass blocked");
                history.complete(recipient, 2, other, survey, 1000, CompassRank.I);
                check(history.remaining(player, 2, 1001) == 11999, "Later item deadline lost");
                check(history.remaining(recipient, 1, 1001) == 11999, "Later player deadline lost");
                check(history.remaining(player, 1, 12499) == 1 && history.remaining(player, 1, 12500) == 0,
                    "Cooldown boundary");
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
                history.complete(player, 1, world, more, 13000, CompassRank.I);
                var all = history.surveyed(1, world);
                check(all.contains(x, z) && all.contains(x + 5, z) && all.contains(x - 64, z + 32)
                    && !all.contains(x + 1, z), "Incorrect coverage merge");
                history.clear();
                check(history.remaining(player, 1, 13001) == 0 && history.remaining(player, 2, 13001) == 0
                    && history.surveyed(1, world) == null,
                    "Shutdown must discard time and area restrictions");
            }
        }
        System.out.println("Compass history passed: 48 region boundaries, 3888 distance checks, time, ID, dimension and shutdown.");
    }
}
