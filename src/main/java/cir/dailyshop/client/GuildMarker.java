package cir.dailyshop.client;

import cir.dailyshop.ScoutTracking;
import com.mojang.math.Axis;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaternionf;

/** The server owns updates and expiry. Keep only one private report, never the entity or level. */
@EventBusSubscriber(modid = "teyvat_shop", value = Dist.CLIENT)
public final class GuildMarker {
    private static final String ROOT = "gui.cir_daily_shop.guild.";
    private static final int GOLD = 0xffffda76;
    private static final Quaternionf DIAMOND = Axis.ZP.rotationDegrees(45);
    private static GuildMarker target;
    private static UUID pendingId;
    private static Component pendingName;
    private static long revision;
    private static String notice = "";
    private static int belowBossBars;

    private final UUID id;
    private final ResourceLocation dimension;
    private final BlockPos pos;
    private final Component name;
    private final AABB column;
    private final int color;
    private int lastDistance = -1;
    private int lastWidth;
    private String label;

    private GuildMarker(ScoutTracking.Update report, Component name, Level level) {
        id = report.id();
        color = report.color();
        dimension = report.dimension();
        pos = report.pos().immutable();
        this.name = name;
        // The beam fills the dimension vertically. Cache its culling box on update, not per frame.
        column = report.state() == 2 ? new AABB(
            pos.getX() + 0.3, level.getMinBuildHeight(), pos.getZ() + 0.3,
            pos.getX() + 0.7, level.getMaxBuildHeight(), pos.getZ() + 0.7) : null;
    }

    /** The name is a client-local translation of the selected row. It never activates a marker. */
    public static void remember(UUID id, Component name) {
        pendingId = id;
        pendingName = name;
    }

    public static void receive(ScoutTracking.Update msg) {
        Minecraft mc = Minecraft.getInstance();
        revision++;
        notice = msg.notice();
        if (msg.state() == 0) {
            target = null;
            belowBossBars = 0;
        } else if (msg.state() == 1 || msg.state() == 2) {
            if (mc.level == null || !mc.level.dimension().location().equals(msg.dimension())) {
                target = null;
            } else {
                Component name = msg.id().equals(pendingId) ? pendingName
                    : target != null && target.id.equals(msg.id()) ? target.name : Component.translatable(ROOT + "scout");
                target = new GuildMarker(msg, name, mc.level);
            }
        }
        // A rejected request leaves the previous marker and its paid status intact.
        if (pendingId != null && pendingId.equals(msg.id()) && !notice.isEmpty()) {
            pendingId = null;
            pendingName = null;
        }
        if (mc.player != null && !notice.isEmpty()) {
            mc.player.displayClientMessage(Component.translatable(ROOT + notice), true);
        }
    }

    private static GuildMarker current(Minecraft mc) {
        if (target != null && (mc.level == null || !mc.level.dimension().location().equals(target.dimension))) clear();
        return target;
    }

    public static boolean active() {
        return current(Minecraft.getInstance()) != null;
    }

    public static boolean matches(UUID id) {
        return active() && target.id.equals(id);
    }

    public static UUID id() {
        return active() ? target.id : null;
    }

    public static boolean tracking() {
        return active() && target.column != null;
    }

    public static long revision() {
        return revision;
    }

    public static String notice() {
        return notice;
    }

    public static Component name() {
        return active() ? target.name : Component.empty();
    }

    public static BlockPos position() {
        return active() ? target.pos : BlockPos.ZERO;
    }

    public static void clear() {
        revision++;
        notice = "";
        target = null;
        pendingId = null;
        pendingName = null;
        belowBossBars = 0;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) clear();
    }

    @SubscribeEvent
    public static void beam(RenderLevelStageEvent event) {
        if (target == null || target.column == null
                || event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        GuildMarker marker = current(mc);
        if (marker == null || mc.player == null || mc.options.hideGui || !event.getFrustum().isVisible(marker.column)) return;
        var camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        pose.pushPose();
        try {
            // Vanilla centers the beam at +0.5 on X/Z. Submit only its two layers, leaving the
            // shared batch and render state to LevelRenderer, just like an ordinary beacon.
            pose.translate(marker.pos.getX() - camera.x, mc.level.getMinBuildHeight() - camera.y,
                marker.pos.getZ() - camera.z);
            BeaconRenderer.renderBeaconBeam(pose, mc.renderBuffers().bufferSource(), BeaconRenderer.BEAM_LOCATION,
                event.getPartialTick().getGameTimeDeltaPartialTick(false), 1F, mc.level.getGameTime(),
                0, mc.level.getHeight(), marker.color, 0.08F, 0.10F);
        } finally {
            pose.popPose();
        }
    }

    @SubscribeEvent
    public static void bossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        if (target != null) belowBossBars = Math.max(belowBossBars, event.getY() + event.getIncrement());
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        if (target == null) return;
        int y = Math.max(12, belowBossBars + 6);
        belowBossBars = 0;
        Minecraft mc = Minecraft.getInstance();
        GuildMarker marker = current(mc);
        if (marker == null || mc.player == null || mc.screen != null || mc.getOverlay() != null
                || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) return;
        GuiGraphics gui = event.getGuiGraphics();
        if (y + 25 < gui.guiHeight() / 2) marker.draw(mc, gui, y);
    }

    private void draw(Minecraft mc, GuiGraphics gui, int y) {
        double dx = pos.getX() + 0.5 - mc.player.getX();
        double dy = pos.getY() - mc.player.getY();
        double dz = pos.getZ() + 0.5 - mc.player.getZ();
        int distance = (int) Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz));
        int width = gui.guiWidth();
        if (distance != lastDistance || width != lastWidth) {
            String suffix = "   " + pos.toShortString() + "   " + distance + " m";
            label = mc.font.plainSubstrByWidth(name.getString(), Math.max(0, width - 24 - mc.font.width(suffix))) + suffix;
            lastDistance = distance;
            lastWidth = width;
        }
        // Forward is the middle. Quarter ticks are 90° turns and either end is directly behind.
        double bearing = dx * dx + dz * dz < 0.25 ? 0
            : Mth.wrapDegrees(Math.toDegrees(Math.atan2(-dx, dz)) - mc.gameRenderer.getMainCamera().getYRot());
        int center = width / 2;
        int span = Math.min(88, center - 12);
        int x = center + (int) Math.round(span * bearing / 180);
        gui.fill(center - span, y, center + span + 1, y + 1, 0xb02a2a2a);
        for (int i = -2; i <= 2; i++) {
            int tick = center + i * span / 2;
            gui.fill(tick, y - (i == 0 ? 5 : 2), tick + 1, y + 3, i == 0 ? 0xffffffff : 0xffc6c6c6);
        }
        gui.pose().pushPose();
        gui.pose().translate(x + 0.5f, y + 0.5f, 0);
        gui.pose().mulPose(DIAMOND);
        gui.fill(-4, -4, 4, 4, 0xff171717);
        gui.fill(-3, -3, 3, 3, GOLD);
        gui.pose().popPose();
        gui.drawCenteredString(mc.font, label, center, y + 7, GOLD);
    }
}
