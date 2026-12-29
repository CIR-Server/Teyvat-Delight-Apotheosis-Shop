package cir.dailyshop;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Run on the development classpath alongside CompassHistoryTest. */
public final class CaveSearchTest {
    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static List<BlockPos> results(CaveSearch job) {
        var list = new ArrayList<BlockPos>();
        job.forEachTarget(list::add);
        return list;
    }

    public static void main(String[] args) {
        for (String key : new String[]{"minecraft:diamond_ore", "minecraft:deepslate_diamond_ore",
                "example:deep/diamond_ore_cluster"}) {
            check(CaveSearch.isDiamondId(ResourceLocation.parse(key)), key);
        }
        for (String key : new String[]{"minecraft:diamond_block", "example:diamond_mining_ore", "minecraft:coal_ore"}) {
            check(!CaveSearch.isDiamondId(ResourceLocation.parse(key)), key);
        }
        var origin = new Vec3(-8.5, 62, 8.5);
        var closeOre = new BlockPos(-9, 62, 10);
        var highOre = new BlockPos(-9, 74, 8);
        var closeChest = new BlockPos(-9, 62, 20);
        var highChest = new BlockPos(-9, 92, 8);
        var cursor = new BlockPos.MutableBlockPos();
        for (boolean reverse : new boolean[]{false, true}) {
            var job = new CaveSearch(origin);
            check(job.target() == null && results(job).isEmpty(), "Expected no result");
            job.consider(cursor.set(reverse ? highOre : closeOre), false);
            job.consider(cursor.set(reverse ? closeOre : highOre), false);
            check(!job.chest() && closeOre.equals(job.target()), "Nearest ore must use 3D distance");
            check(results(job).equals(List.of(closeOre)), "Lower ranks must mark one ore");
            job.consider(cursor.set(reverse ? highChest : closeChest), true);
            job.consider(cursor.set(reverse ? closeChest : highChest), true);
            job.consider(cursor.set(closeOre), false);
            check(job.chest() && closeChest.equals(job.target()), "Only nearest chest should win, even over a closer ore");
            check(results(job).equals(List.of(closeChest)), "Lower ranks must mark one chest");
        }

        // The winning chunk includes ore encountered before and after the closest block.
        var previous = new BlockPos(-17, 62, 8);
        var before = new BlockPos(-11, 34, 8);
        var after = new BlockPos(-1, -45, 14);
        var last = new BlockPos(0, 62, 8);
        for (boolean reverse : new boolean[]{false, true}) {
            var job = new CaveSearch(origin, true);
            check(results(job).isEmpty(), "No cave targets");
            for (var pos : List.of(reverse ? last : previous, before, closeOre, highOre, after, reverse ? previous : last))
                job.consider(cursor.set(pos), false);
            check(job.target().equals(closeOre) && results(job).equals(List.of(before, closeOre, highOre, after)),
                "Only ores in the closest ore's chunk, including other sections");
            job.consider(cursor.set(highChest), true);
            job.consider(cursor.set(closeOre), false);
            check(results(job).equals(List.of(highChest)), "One unopened chest rules out every ore");
            job.consider(cursor.set(closeChest), true);
            job.consider(cursor.set(new BlockPos(-9, 82, 8)), true);
            check(results(job).equals(List.of(closeChest, new BlockPos(-9, 82, 8))), "Nearest two distinct chests");
        }

        // Both halves of a double chest qualify but must use a single slot, even across a chunk edge.
        var left = new BlockPos(-16, 62, 8);
        var right = new BlockPos(-17, 62, 8);
        var between = new BlockPos(-9, 62, 16);
        for (boolean reverse : new boolean[]{false, true}) {
            var job = new CaveSearch(origin, true);
            job.considerChest(cursor.set(reverse ? left : right), left.asLong());
            job.consider(cursor.set(between), true);
            job.considerChest(cursor.set(reverse ? right : left), left.asLong());
            check(results(job).equals(List.of(left, between)), "Keep nearest half and a separate chest");
            job.consider(cursor.set(closeOre), true);
            check(results(job).equals(List.of(closeOre, left)), "Replace the more distant chest");
        }

        var pair = new CaveSearch(origin, true);
        pair.considerChest(right, left.asLong());
        pair.considerChest(left, left.asLong());
        check(results(pair).equals(List.of(left)), "Double chest alone must count once");
        System.out.println("Cave compass priority, 3D distance, ore batches, double chests and IDs passed.");
    }
}
