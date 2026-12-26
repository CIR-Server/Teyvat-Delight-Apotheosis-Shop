package cir.dailyshop.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Shared vanilla sprites. Item coordinates refer to the 16 px icon, not its slot. */
public final class GuildSkin {
    private static final ResourceLocation PANEL = ResourceLocation.withDefaultNamespace("popup/background");
    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/slot");
    public static final int TEXT = 0xfff0f0f0;
    public static final int MUTED = 0xffc4c4c4;
    public static final int GOLD = 0xffffd57d;
    public static final int GREEN = 0xff92e373;
    public static final int LINE = 0xff555555;
    private static final int SHADOW = 0xff151515, LIGHT = 0xff8b8b8b;

    private GuildSkin() {}

    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.blitSprite(PANEL, x, y, w, h);
    }

    public static void slot(GuiGraphics g, int itemX, int itemY) {
        g.blitSprite(SLOT, itemX - 1, itemY - 1, 18, 18);
    }

    public static void inset(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, LIGHT);
        g.fill(x, y, x + w - 1, y + h - 1, SHADOW);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xff222222);
    }

    public static void divider(GuiGraphics g, int x, int y, int width) {
        g.fill(x, y, x + width, y + 1, SHADOW);
        g.fill(x, y + 1, x + width, y + 2, LINE);
    }

    /** A 16 px speech bubble. Draw the question mark on the same grid in every language. */
    public static void questionBubble(GuiGraphics g, int x, int y, boolean highlighted) {
        int ink = 0xff252535;
        int face = highlighted ? 0xffffedb0 : 0xfff2f4fa;
        int shade = highlighted ? 0xffd5a545 : 0xffa5b4c9;

        // Stepped outline and lower-left tail.
        g.fill(x + 2, y, x + 14, y + 13, ink);
        g.fill(x + 1, y + 1, x + 15, y + 12, ink);
        g.fill(x, y + 2, x + 16, y + 11, ink);
        g.fill(x + 3, y + 12, x + 8, y + 14, ink);
        g.fill(x + 3, y + 14, x + 6, y + 15, ink);
        g.fill(x + 2, y + 15, x + 4, y + 16, ink);

        g.fill(x + 2, y + 1, x + 14, y + 12, shade);
        g.fill(x + 1, y + 2, x + 15, y + 11, shade);
        g.fill(x + 4, y + 11, x + 7, y + 13, shade);
        g.fill(x + 4, y + 13, x + 5, y + 14, shade);
        g.fill(x + 1, y + 2, x + 14, y + 10, face);
        g.fill(x + 2, y + 1, x + 13, y + 11, face);
        g.fill(x + 2, y + 1, x + 13, y + 2, 0xffffffff);

        g.fill(x + 6, y + 2, x + 10, y + 4, ink);
        g.fill(x + 5, y + 3, x + 7, y + 5, ink);
        g.fill(x + 9, y + 3, x + 11, y + 6, ink);
        g.fill(x + 8, y + 5, x + 10, y + 7, ink);
        g.fill(x + 7, y + 6, x + 9, y + 8, ink);
        g.fill(x + 7, y + 9, x + 9, y + 11, ink);
    }

    public static void progress(GuiGraphics g, int x, int width, int filled, boolean ready) {
        inset(g, x - 1, 7, width + 2, 13);
        if (filled <= 0) return;
        g.fill(x, 8, x + filled, 19, ready ? 0xff487625 : 0xff42688a);
        g.fill(x, 8, x + filled, 9, ready ? GREEN : 0xff89b3d8);
    }
}
