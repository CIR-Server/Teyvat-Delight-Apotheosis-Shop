package cir.dailyshop.client;

import cir.dailyshop.CompassScan;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/** Private, temporary markers. Never change a world block, scoreboard team or entity glowing flag. */
@EventBusSubscriber(modid = "teyvat_shop", value = Dist.CLIENT)
public final class CompassHighlights {
    private static final int DURATION = 20 * 60;
    private static final int CHIME_GAP = 4;
    private static final List<Section> SECTIONS = new ArrayList<>();
    private static final List<Creature> CREATURES = new ArrayList<>();
    private static boolean receiving;
    private static int delay, remaining, nextSection;

    private CompassHighlights() {}

    private record Section(SectionPos pos, BitSet blocks, AABB bounds) {
        Section(SectionPos pos, BitSet blocks) {
            this(pos, blocks, new AABB(pos.minBlockX(), pos.minBlockY(), pos.minBlockZ(),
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
                if (!chunk.getBlockState(cursor).is(CompassScan.BLOCKS)) blocks.clear(i);
            }
        }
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
                case SECTION -> SECTIONS.add(new Section(SectionPos.of(result.key()), BitSet.valueOf(result.data())));
                case CREATURE -> {
                    if (result.data().length == 1) CREATURES.add(new Creature((int) result.key(), BlockPos.of(result.data()[0])));
                }
                case CANCEL -> clear();
                case FINISH -> {
                    receiving = false;
                    chime(mc);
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
            remaining = DURATION;
        } else if (remaining > 0 && --remaining == 0) {
            clear();
            return;
        }
        if (!SECTIONS.isEmpty()) {
            if (nextSection >= SECTIONS.size()) nextSection = 0;
            SECTIONS.get(nextSection++).validate(mc.level);
        }
        CREATURES.removeIf(hit -> hit.gone(mc.level));
    }

    private static void clear() {
        SECTIONS.clear();
        CREATURES.clear();
        receiving = false;
        delay = remaining = nextSection = 0;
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
        var vertices = buffers.getBuffer(MarkerLayer.TYPE);
        // AFTER_LEVEL runs after the level renderer has popped the camera transform.
        var pose = event.getModelViewMatrix();
        var camera = event.getCamera();
        for (Section section : SECTIONS) {
            if (section.blocks.isEmpty() || !event.getFrustum().isVisible(section.bounds)) continue;
            var pos = section.pos;
            for (int i = section.blocks.nextSetBit(0); i >= 0; i = section.blocks.nextSetBit(i + 1)) {
                short local = (short) i;
                marker(vertices, pose, camera, pos.relativeToBlockX(local), pos.relativeToBlockY(local),
                    pos.relativeToBlockZ(local), 0xff55ffdf);
            }
        }
        for (Creature creature : CREATURES) {
            var p = creature.location;
            marker(vertices, pose, camera, p.getX(), p.getY(), p.getZ(), 0xffffcf55);
        }
        // NO_DEPTH_TEST alone leaves the previous layer's depth state untouched on 1.21.1.
        boolean restoreDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        try {
            RenderSystem.disableDepthTest();
            buffers.endBatch(MarkerLayer.TYPE);
        } finally {
            if (restoreDepth) RenderSystem.enableDepthTest();
        }
    }

    // Camera-facing diamonds stay legible over both bright skies and dark water.
    private static void marker(VertexConsumer out, Matrix4f pose, Camera camera, int bx, int by, int bz, int color) {
        var eye = camera.getPosition();
        float x = (float) (bx + 0.5 - eye.x), y = (float) (by + 0.5 - eye.y), z = (float) (bz + 0.5 - eye.z);
        float distance = (float) Math.sqrt(x*x + y*y + z*z);
        if (distance < 0.6F) return;
        float size = Math.max(0.095F, distance * 0.006F);
        diamond(out, pose, camera, x, y, z, size, 0xff132033);
        diamond(out, pose, camera, x, y, z, size * 0.68F, color);
    }

    private static void diamond(VertexConsumer out, Matrix4f pose, Camera camera,
                                float x, float y, float z, float size, int color) {
        var up = camera.getUpVector();
        var left = camera.getLeftVector();
        float ux = up.x * size, uy = up.y * size, uz = up.z * size;
        float lx = left.x * size * 0.72F, ly = left.y * size * 0.72F, lz = left.z * size * 0.72F;
        out.addVertex(pose, x + ux, y + uy, z + uz).setColor(color);
        out.addVertex(pose, x + lx, y + ly, z + lz).setColor(color);
        out.addVertex(pose, x - ux, y - uy, z - uz).setColor(color);
        out.addVertex(pose, x - lx, y - ly, z - lz).setColor(color);
    }

    private static final class MarkerLayer extends RenderType {
        static final RenderType TYPE = create("teyvatshop_compass", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 65536, false, false, CompositeState.builder()
                .setShaderState(POSITION_COLOR_SHADER).setDepthTestState(NO_DEPTH_TEST)
                .setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).createCompositeState(false));

        private MarkerLayer() {
            super("teyvatshop_compass", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                65536, false, false, () -> {}, () -> {});
        }
    }
}
