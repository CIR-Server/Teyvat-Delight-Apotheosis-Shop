package cir.dailyshop;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/** Single-pass cave survey. Only the final selection is sent to the player. */
public final class CaveSearch {
    static final int RADIUS = 2;
    private static final Pattern DIAMOND_ORE = Pattern.compile("diamond_ore");
    private final Vec3 origin;
    private final boolean ascended;
    private Hit first, second;
    private boolean chest;
    // Each chunk is visited once. Keep only the current ore batch and the best so far.
    private long currentChunk;
    private LongArrayList currentOres, bestOres;

    private record Hit(BlockPos pos, double distance, long chestKey) {}

    CaveSearch(Vec3 origin) {
        this(origin, false);
    }

    CaveSearch(Vec3 origin, boolean ascended) {
        this.origin = origin;
        this.ascended = ascended;
    }

    static boolean underground(ServerPlayer player) {
        var level = player.serverLevel();
        if (!Level.OVERWORLD.equals(level.dimension()) || player.getY() < 63) return true;
        var chunk = level.getChunkSource().getChunkNow(player.chunkPosition().x, player.chunkPosition().z);
        if (chunk == null) return false;
        int x = player.getBlockX(), z = player.getBlockZ();
        int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
        var cursor = new BlockPos.MutableBlockPos();
        // Ignore the whole canopy, but keep looking for a roof above it.
        for (int y = BlockPos.containing(player.getEyePosition()).getY() + 1; y <= top; y++) {
            cursor.set(x, y, z);
            var state = chunk.getBlockState(cursor);
            if (!state.isAir() && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)
                    && !state.getCollisionShape(chunk, cursor).isEmpty()) return true;
        }
        return false;
    }

    public static boolean isChest(BlockState state) {
        return state.getBlock() instanceof ChestBlock || state.is(Tags.Blocks.CHESTS)
            || state.getBlock().builtInRegistryHolder().key().location().getPath().endsWith("_chest");
    }

    // Resolve the regular expression once, after block registration, not for every block in a section.
    private static final class Ores {
        static final Set<Block> DIAMONDS = BuiltInRegistries.BLOCK.keySet().stream()
            .filter(CaveSearch::isDiamondId)
            .map(BuiltInRegistries.BLOCK::get)
            .collect(Collectors.toUnmodifiableSet());
    }

    static boolean isDiamondId(ResourceLocation id) {
        return DIAMOND_ORE.matcher(id.getPath()).find();
    }

    public static boolean isOre(BlockState state) {
        return state.is(Blocks.ANCIENT_DEBRIS) || Ores.DIAMONDS.contains(state.getBlock());
    }

    void visit(LevelChunk chunk) {
        // Include pending block entities. Checking the loot-table key never rolls or opens a chest.
        for (var pos : chunk.getBlockEntitiesPos()) {
            var state = chunk.getBlockState(pos);
            if (!isChest(state)) continue;
            if (chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK) instanceof RandomizableContainer box
                    && box.getLootTable() != null) {
                // Identify both halves by the left position without reading an adjacent chunk.
                long key = state.hasProperty(ChestBlock.TYPE) && state.hasProperty(ChestBlock.FACING)
                        && state.getValue(ChestBlock.TYPE) == ChestType.RIGHT
                    ? pos.relative(ChestBlock.getConnectedDirection(state)).asLong() : pos.asLong();
                considerChest(pos, key);
            }
        }
        if (!chest) chunk.findBlocks(CaveSearch::isOre, (pos, state) -> consider(pos, false));
    }

    private static boolean closer(BlockPos pos, double distance, Hit other) {
        return other == null || distance < other.distance
            || (distance == other.distance && pos.compareTo(other.pos) < 0);
    }

    void consider(BlockPos pos, boolean isChest) {
        if (isChest) {
            considerChest(pos, pos.asLong());
            return;
        }
        if (chest) return;
        if (ascended) {
            long chunk = ChunkPos.asLong(pos);
            if (currentOres == null || currentChunk != chunk) {
                currentChunk = chunk;
                currentOres = new LongArrayList();
            }
            currentOres.add(pos.asLong());
        }
        double distance = pos.distToCenterSqr(origin);
        if (closer(pos, distance, first)) {
            first = new Hit(pos.immutable(), distance, 0);
            bestOres = currentOres;
        }
    }

    void considerChest(BlockPos pos, long key) {
        if (!chest) {
            chest = true;
            first = null;
            currentOres = bestOres = null;
        }
        double distance = pos.distToCenterSqr(origin);
        if (closer(pos, distance, first)) {
            if (ascended && first != null && first.chestKey != key) second = first;
            first = new Hit(pos.immutable(), distance, key);
        } else if (ascended && first.chestKey != key && closer(pos, distance, second)) {
            second = new Hit(pos.immutable(), distance, key);
        }
    }

    BlockPos target() { return first == null ? null : first.pos; }
    boolean chest() { return chest; }

    void forEachTarget(Consumer<BlockPos> visitor) {
        if (first == null) return;
        if (bestOres != null) {
            for (int i = 0; i < bestOres.size(); i++) visitor.accept(BlockPos.of(bestOres.getLong(i)));
        } else {
            visitor.accept(first.pos);
            if (second != null) visitor.accept(second.pos);
        }
    }
}
