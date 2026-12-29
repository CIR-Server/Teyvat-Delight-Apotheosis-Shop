package cir.dailyshop.client;

import cir.dailyshop.CaveSearch;
import cir.dailyshop.CompassInventory;
import cir.dailyshop.TreasureCompass;
import cir.dailyshop.CompassScan;
import cir.dailyshop.CompassScan.Stage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.LidBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.lwjgl.opengl.GL11;

/** Private, temporary markers. Never change a world block, scoreboard team or entity glowing flag. */
@EventBusSubscriber(modid = "teyvat_shop", value = Dist.CLIENT)
public final class CompassHighlights {
    private static final int DURATION = 20 * 60;
    private static final int CHIME_GAP = 4;
    private static final List<Section> SECTIONS = new ArrayList<>();
    private static final Int2ObjectOpenHashMap<Creature> CREATURES = new Int2ObjectOpenHashMap<>();
    private static boolean receiving;
    private static int delay, remaining, nextSection, duration;

    private CompassHighlights() {}

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (!TreasureCompass.ascended(stack)) return;
        var player = event.getEntity();
        long until = TreasureCompass.expiresAt(stack);
        if (player == null || until <= 0 || !player.level().isClientSide()) return;
        String key = "item.teyvatshop.treasure_compass.";
        if (CompassInventory.carrying(player, stack)) {
            long hours = (Math.max(0L, until - System.currentTimeMillis()) + 3599999L) / 3600000L;
            event.getToolTip().add(Component.translatable(key + "expiry", hours / 24, hours % 24)
                .withStyle(ChatFormatting.RED));
        } else {
            event.getToolTip().add(Component.translatable(key + "stored").withStyle(ChatFormatting.GRAY));
        }
    }

    private record Section(SectionPos pos, BitSet blocks, Stage kind, AABB bounds) {
        Section(SectionPos pos, BitSet blocks, Stage kind) {
            this(pos, blocks, kind, new AABB(pos.minBlockX(), pos.minBlockY(), pos.minBlockZ(),
                pos.minBlockX() + 16, pos.minBlockY() + 16, pos.minBlockZ() + 16));
        }

        // Recheck only the hits, one section per client tick, never an entire field per frame.
        void validate(ClientLevel level) {
            var chunk = level.getChunkSource().getChunkNow(pos.x(), pos.z());
            if (chunk == null) {
                blocks.clear();
                return;
            }
            var cursor = new BlockPos.MutableBlockPos();
            for (int i = blocks.nextSetBit(0); i >= 0; i = blocks.nextSetBit(i + 1)) {
                short local = (short) i;
                cursor.set(pos.relativeToBlockX(local), pos.relativeToBlockY(local), pos.relativeToBlockZ(local));
                var state = chunk.getBlockState(cursor);
                boolean present = switch (kind) {
                    case CHEST -> CaveSearch.isChest(state)
                        && (!(chunk.getBlockEntity(cursor, LevelChunk.EntityCreationType.CHECK) instanceof LidBlockEntity lid)
                            || lid.getOpenNess(1F) == 0F);
                    case ORE -> CaveSearch.isOre(state);
                    default -> state.is(CompassScan.BLOCKS);
                };
                if (!present) blocks.clear(i);
            }
        }
    }

    /** Only affects this client's outline pass. Server status effects and teams stay intact. */
    public static boolean glowing(Entity entity) {
        return remaining > 0 && !CREATURES.isEmpty() && CREATURES.containsKey(entity.getId())
            && entity.isAlive() && entity.getType().is(CompassScan.CREATURES)
            && !Minecraft.getInstance().options.hideGui;
    }

    private static final class Creature {
        final int id;
        BlockPos location;
        boolean seen;

        Creature(int id, BlockPos location) {
            this.id = id;
            this.location = location;
        }

        boolean gone(ClientLevel level) {
            var entity = level.getEntity(id);
            if (entity == null) return seen || level.getChunkSource().getChunkNow(
                SectionPos.blockToSectionCoord(location.getX()), SectionPos.blockToSectionCoord(location.getZ())) == null;
            if (!entity.isAlive() || !entity.getType().is(CompassScan.CREATURES)) return true;
            seen = true;
            location = entity.blockPosition();
            return false;
        }
    }

    public static void receive(CompassScan.Result result) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().location().equals(result.dimension())) return;
        if (result.stage() == CompassScan.Stage.BEGIN) {
            clear();
            receiving = true;
        } else if (receiving) {
            switch (result.stage()) {
                case SECTION, CHEST, ORE -> SECTIONS.add(new Section(SectionPos.of(result.key()),
                    BitSet.valueOf(result.data()), result.stage()));
                case CREATURE -> {
                    if (result.data().length == 1) CREATURES.put((int) result.key(), new Creature((int) result.key(), BlockPos.of(result.data()[0])));
                }
                case CANCEL -> clear();
                case FINISH -> {
                    receiving = false;
                    chime(mc);
                    duration = result.data().length == 1 && result.data()[0] == 2400 ? 2400 : DURATION;
                    delay = CHIME_GAP;
                }
                default -> {}
            }
        }
    }

    private static void chime(Minecraft mc) {
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ARROW_HIT_PLAYER, 1F, 0.75F));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!receiving && delay == 0 && remaining == 0) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.player.isAlive() || mc.player.isSpectator()) {
            clear();
            return;
        }
        if (mc.isPaused()) return;
        if (delay > 0 && --delay == 0) {
            chime(mc);
            remaining = duration;
        } else if (remaining > 0 && --remaining == 0) {
            clear();
            return;
        }
        if (!SECTIONS.isEmpty()) {
            if (nextSection >= SECTIONS.size()) nextSection = 0;
            SECTIONS.get(nextSection++).validate(mc.level);
        }
        if (!CREATURES.isEmpty()) CREATURES.values().removeIf(hit -> hit.gone(mc.level));
    }

    private static void clear() {
        SECTIONS.clear();
        CREATURES.clear();
        receiving = false;
        duration = delay = remaining = nextSection = 0;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) clear();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (remaining <= 0 || event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL
                || (SECTIONS.isEmpty() && CREATURES.isEmpty())) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui) return;
        var buffers = mc.renderBuffers().bufferSource();
        // AFTER_LEVEL runs after the level renderer has popped the camera transform.
        var pose = event.getModelViewMatrix();
        var camera = event.getCamera();
        // NO_DEPTH_TEST alone leaves the previous layer's depth state untouched on 1.21.1.
        boolean restoreDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        try {
            RenderSystem.disableDepthTest();
            var stack = new PoseStack();
            stack.mulPose(pose);
            var edges = new Outline(buffers.getBuffer(MarkerLayer.OUTLINE), stack.last());
            var cursor = new BlockPos.MutableBlockPos();
            var eye = camera.getPosition();
            for (Section section : SECTIONS) {
                if (section.blocks.isEmpty() || !event.getFrustum().isVisible(section.bounds)) continue;
                var pos = section.pos;
                var chunk = mc.level.getChunkSource().getChunkNow(pos.x(), pos.z());
                if (chunk == null) continue;
                edges.color = section.kind == Stage.CHEST ? 0xffffcf55 : 0xff55ffdf;
                for (int i = section.blocks.nextSetBit(0); i >= 0; i = section.blocks.nextSetBit(i + 1)) {
                    short local = (short) i;
                    cursor.set(pos.relativeToBlockX(local), pos.relativeToBlockY(local), pos.relativeToBlockZ(local));
                    var state = chunk.getBlockState(cursor);
                    if (state.isAir()) continue;
                    var shape = state.getShape(chunk, cursor);
                    edges.x = cursor.getX() - eye.x;
                    edges.y = cursor.getY() - eye.y;
                    edges.z = cursor.getZ() - eye.z;
                    (shape.isEmpty() ? Shapes.block() : shape).forAllEdges(edges);
                }
            }
            // A sent chunk may extend beyond entity tracking or render distance. Outline the
            // last known block only until vanilla can draw the creature's actual silhouette.
            if (!CREATURES.isEmpty()) {
                edges.color = 0xffffff55;
                for (var creature : CREATURES.values()) {
                    var entity = mc.level.getEntity(creature.id);
                    if (entity != null && entity.shouldRender(eye.x, eye.y, eye.z)) continue;
                    var at = creature.location;
                    if (!event.getFrustum().isVisible(new AABB(at))) continue;
                    edges.x = at.getX() - eye.x;
                    edges.y = at.getY() - eye.y;
                    edges.z = at.getZ() - eye.z;
                    Shapes.block().forAllEdges(edges);
                }
            }
            buffers.endBatch(MarkerLayer.OUTLINE);
        } finally {
            if (restoreDepth) RenderSystem.enableDepthTest();
        }
    }

    // Reuse one consumer per frame. The selection shape follows the real chest lid and crop bounds.
    private static final class Outline implements Shapes.DoubleLineConsumer {
        final VertexConsumer out;
        final PoseStack.Pose pose;
        double x, y, z;
        int color;

        Outline(VertexConsumer out, PoseStack.Pose pose) {
            this.out = out;
            this.pose = pose;
        }

        @Override public void consume(double x0, double y0, double z0, double x1, double y1, double z1) {
            // Voxel edges are axis-aligned. The line shader expects the unit tangent as a normal.
            float dx = (float) Math.signum(x1 - x0);
            float dy = (float) Math.signum(y1 - y0);
            float dz = (float) Math.signum(z1 - z0);
            out.addVertex(pose, (float) (x + x0), (float) (y + y0), (float) (z + z0))
                .setColor(color).setNormal(pose, dx, dy, dz);
            out.addVertex(pose, (float) (x + x1), (float) (y + y1), (float) (z + z1))
                .setColor(color).setNormal(pose, dx, dy, dz);
        }
    }

    private static final class MarkerLayer extends RenderType {
        static final RenderType OUTLINE = create("teyvatshop_compass_outline", DefaultVertexFormat.POSITION_COLOR_NORMAL,
            VertexFormat.Mode.LINES, 65536, false, false, CompositeState.builder()
                .setShaderState(RENDERTYPE_LINES_SHADER).setLineState(new LineStateShard(OptionalDouble.of(2.5)))
                .setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                .setCullState(NO_CULL).createCompositeState(false));
        private MarkerLayer() {
            super("teyvatshop_compass", DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES,
                65536, false, false, () -> {}, () -> {});
        }
    }
}
