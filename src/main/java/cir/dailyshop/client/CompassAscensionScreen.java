package cir.dailyshop.client;

import cir.dailyshop.BlackGoldCard;
import cir.dailyshop.CompassAscension;
import cir.dailyshop.CompassRank;
import cir.dailyshop.TreasureCompass;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CompassAscensionScreen extends Screen {
    private static final int W = 300;
    private final CompassAscension.Open request;
    private final ClientPacketListener connection;
    private final ItemStack card, compass;
    private final Component cost = text("cost");
    private List<FormattedCharSequence> warning;
    private int left, top, panelHeight, warningHeight;
    private boolean answered;

    public static void open(CompassAscension.Open msg) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.screen != null || !player.isAlive() || player.isSpectator()
                || player.containerMenu != player.inventoryMenu || !player.inventoryMenu.getCarried().isEmpty()
                || player.getInventory().selected != msg.selected()) return;
        var card = player.getMainHandItem();
        var compass = player.getOffhandItem();
        if (!card.is(BlackGoldCard.CARD.get()) || !compass.is(BlackGoldCard.COMPASS.get())
                || msg.number() <= 0 || TreasureCompass.number(compass) != msg.number()
                || TreasureCompass.rank(compass) != CompassRank.II) return;
        mc.setScreen(new CompassAscensionScreen(msg, player.connection, card.copy(), compass.copy()));
    }

    private CompassAscensionScreen(CompassAscension.Open msg, ClientPacketListener connection,
                                    ItemStack card, ItemStack compass) {
        super(text("title"));
        this.request = msg;
        this.connection = connection;
        this.card = card;
        this.compass = compass;
    }

    private static Component text(String key) {
        return Component.translatable("gui.teyvatshop.ascension." + key);
    }

    @Override public boolean isPauseScreen() { return false; }

    private boolean valid() {
        var player = minecraft.player;
        return player != null && player.connection == connection && player.isAlive() && !player.isSpectator()
            && player.containerMenu == player.inventoryMenu && player.inventoryMenu.getCarried().isEmpty()
            && player.getInventory().selected == request.selected()
            && ItemStack.matches(card, player.getMainHandItem()) && ItemStack.matches(compass, player.getOffhandItem());
    }

    @Override public void tick() {
        if (!valid()) onClose();
    }

    private void answer(boolean confirm) {
        if (answered) return;
        answered = true;
        if (minecraft.getConnection() == connection && connection.getConnection().isConnected()) {
            PacketDistributor.sendToServer(new CompassAscension.Choice(request.id(), confirm && valid()));
        }
    }

    private void finish(boolean confirm) {
        if (answered || minecraft.screen != this) return;
        answer(confirm);
        super.onClose();
    }

    @Override public void onClose() { finish(false); }

    @Override public void removed() {
        // Another screen can replace this one without calling onClose.
        answer(false);
        super.removed();
    }

    @Override protected void init() {
        warning = font.split(text("warning"), W - 36);
        warningHeight = Math.max(1, warning.size() * (font.lineHeight + 2) - 2);
        panelHeight = Math.clamp(166 + warningHeight, 196, 220);
        left = (width - W) / 2;
        top = (height - panelHeight) / 2;
        int y = top + panelHeight - 32;
        addRenderableWidget(Button.builder(text("cancel"), b -> onClose())
            .bounds(left + 12, y, 106, 20).build());
        addRenderableWidget(Button.builder(text("confirm"), b -> finish(true))
            .bounds(left + 124, y, 164, 20).build());
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0xa0000000);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(left, top, 0);
        GuildSkin.panel(g, 0, 0, W, panelHeight);
        g.drawCenteredString(font, title, W / 2, 13, GuildSkin.GOLD);
        GuildSkin.divider(g, 12, 28, W - 24);

        pose.pushPose();
        pose.translate(W / 2 - 24, 40, 0);
        pose.scale(3, 3, 1);
        GuildSkin.slot(g, 0, 0);
        g.renderItem(compass, 0, 0);
        pose.popPose();

        int available = panelHeight - 166;
        float scale = Math.min(1F, available / (float) warningHeight);
        pose.pushPose();
        pose.translate(W / 2, 99 + (int) ((available - warningHeight * scale) / 2), 0);
        pose.scale(scale, scale, 1);
        for (int i = 0; i < warning.size(); i++) {
            g.drawCenteredString(font, warning.get(i), 0, i * (font.lineHeight + 2), 0xffff9988);
        }
        pose.popPose();

        int cardX = (W - font.width(cost) - 22) / 2;
        GuildSkin.slot(g, cardX, panelHeight - 61);
        g.renderItem(card, cardX, panelHeight - 61);
        g.drawString(font, cost, cardX + 22, panelHeight - 57, GuildSkin.MUTED, false);
        GuildSkin.divider(g, 12, panelHeight - 38, W - 24);
        pose.popPose();
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        int x = mx - left, y = my - top;
        int cardX = (W - font.width(cost) - 22) / 2;
        if (x >= W / 2 - 24 && x < W / 2 + 24 && y >= 40 && y < 88) {
            g.renderTooltip(font, compass, mx, my);
        } else if (x >= cardX && x < cardX + 16 && y >= panelHeight - 61 && y < panelHeight - 45) {
            g.renderTooltip(font, card, mx, my);
        }
    }
}
