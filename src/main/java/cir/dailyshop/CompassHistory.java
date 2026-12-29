package cir.dailyshop;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;

/** Session-only survey results. Neither deadlines nor coverage are written to a world or item. */
final class CompassHistory {
    static final int COOLDOWN_TICKS = 10 * 60 * 20;
    private static final int MIN_DISTANCE = 3;
    private final Long2ObjectOpenHashMap<Usage> byNumber = new Long2ObjectOpenHashMap<>();

    private static final class Usage {
        long readyAt;
        final Map<ResourceLocation, Coverage> dimensions = new HashMap<>();
    }

    // One bit per surveyed chunk, grouped by 32x32 region. No level or chunk references.
    static final class Coverage {
        private final Long2ObjectOpenHashMap<BitSet> regions = new Long2ObjectOpenHashMap<>();

        void add(int x, int z) {
            long region = ChunkPos.asLong(x >> 5, z >> 5);
            BitSet bits = regions.get(region);
            if (bits == null) {
                bits = new BitSet(1024);
                regions.put(region, bits);
            }
            bits.set((x & 31) + ((z & 31) << 5));
        }

        boolean contains(int x, int z) {
            var bits = regions.get(ChunkPos.asLong(x >> 5, z >> 5));
            return bits != null && bits.get((x & 31) + ((z & 31) << 5));
        }

        boolean isEmpty() {
            return regions.isEmpty();
        }

        private void merge(Coverage other) {
            for (var entry : other.regions.long2ObjectEntrySet()) {
                var previous = regions.putIfAbsent(entry.getLongKey(), entry.getValue());
                if (previous != null) previous.or(entry.getValue());
            }
        }
    }

    long remaining(long number, long now) {
        Usage usage = byNumber.get(number);
        return usage == null ? 0 : Math.max(0, usage.readyAt - now);
    }

    Coverage surveyed(long number, ResourceLocation dimension) {
        Usage usage = byNumber.get(number);
        return usage == null ? null : usage.dimensions.get(dimension);
    }

    boolean blocked(long number, ResourceLocation dimension, ChunkPos center) {
        var coverage = surveyed(number, dimension);
        if (coverage == null) return false;
        // Exactly 13 possible neighbors, independent of total explored area.
        for (int dx = 1 - MIN_DISTANCE; dx < MIN_DISTANCE; dx++) {
            int reach = MIN_DISTANCE - 1 - Math.abs(dx);
            for (int dz = -reach; dz <= reach; dz++) {
                if (coverage.contains(center.x + dx, center.z + dz)) return true;
            }
        }
        return false;
    }

    void complete(long number, ResourceLocation dimension, Coverage scanned, long now) {
        if (scanned.isEmpty()) return;
        Usage usage = byNumber.get(number);
        if (usage == null) {
            usage = new Usage();
            byNumber.put(number, usage);
        }
        usage.readyAt = now + COOLDOWN_TICKS;
        var previous = usage.dimensions.putIfAbsent(dimension, scanned);
        if (previous != null) previous.merge(scanned);
    }

    void clear() {
        byNumber.clear();
    }
}
