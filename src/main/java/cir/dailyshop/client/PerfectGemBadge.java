package cir.dailyshop.client;

import cir.dailyshop.GemTimerView;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreView;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.socket.gem.GemItem;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The server owns the countdown. Only a lock actually drawn on screen starts the visibility check. */
public final class PerfectGemBadge {
    private static final int STOCK_Y = 62;
    private StoreView shown;
    private int untilSeen;
    private int lastSeconds;
    private String time;

    public void hide() {
        shown = null;
    }

    private static boolean perfect(StoreView view) {
        if (!"daily_shop".equals(view.active()) || view.rows().isEmpty()) return false;
        var row = view.rows().getFirst();
        // A player can buy both gems before the first acknowledgement. Sold-out rows still expire.
        if (!GemTimerView.OFFER.equals(row.id()) || row.locked() || row.gacha() || row.outputs().size() != 1) return false;
        ItemStack stack = row.outputs().getFirst().icon();
        return stack.getItem() instanceof GemItem && stack.get(Apoth.Components.PURITY) == Purity.PERFECT;
    }

    // Inventory updates can replace the view every tick without changing the gem.
    private boolean sameStock(StoreView view) {
        return shown == view || (shown != null && view.seconds() <= shown.seconds()
            && ItemStack.matches(shown.rows().getFirst().outputs().getFirst().icon(),
                                 view.rows().getFirst().outputs().getFirst().icon()));
    }

    public boolean tick(StoreView view, int state) {
        if (shown == null) return false;
        if (state != GemTimerView.LOCKED || !perfect(view) || !sameStock(view)) {
            hide();
            return false;
        }
        if (--untilSeen > 0) return false;
        untilSeen = 20;
        return true;
    }

    public void draw(GuiGraphics graphics, Font font, StoreView view, int state, int left, int top) {
        if (state < 1 || state > GemTimerView.LOCKED || !perfect(view)) {
            hide();
            return;
        }
        var row = view.rows().getFirst();
        // Katheryne's first line holds the name. Use the free space on the stock line,
        // leaving room on the right for all three possible price icons and their counts.
        String status = row.remaining() < 0 ? "unlimited" : row.remaining() == 0 ? "sold_out" : "remaining";
        var stock = Component.translatable("gui.teyvatdelight.katheryne." + status, row.remaining());
        int start = 31 + font.width(stock) + 6;
        int end = Math.min(204, 239 - 27 * (Math.min(3, row.prices().size()) - 1) - 8);
        int x = left + 11, y = top + 51, right = left + end, bottom = top + STOCK_Y + 9;
        if (start >= end || x < 0 || y < 0 || right > graphics.guiWidth() || bottom > graphics.guiHeight()
                || !graphics.containsPointInScissor(x, y) || !graphics.containsPointInScissor(right - 1, bottom - 1)) {
            hide();
            return;
        }
        boolean locked = state == GemTimerView.LOCKED;
        int seconds = locked ? 600 : state;
        if (lastSeconds != seconds) {
            lastSeconds = seconds;
            time = String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
        }
        int inset = locked ? 11 : 0;
        int width = font.width(time) + inset;
        float scale = Math.min(1F, (float) (end - start) / width);
        graphics.pose().pushPose();
        graphics.pose().translate(end - width * scale, STOCK_Y, 0);
        graphics.pose().scale(scale, 1, 1);
        if (locked) drawLock(graphics);
        graphics.drawString(font, time, inset, 0, locked ? 0xFFFFD574 : 0xFF9BEBDF, false);
        graphics.pose().popPose();
        if (locked) {
            if (!sameStock(view)) untilSeen = 40;
            shown = view;
        } else {
            hide();
        }
    }

    private static void drawLock(GuiGraphics g) {
        int gold = 0xFFFFD574;
        g.fill(2, 0, 6, 1, gold);
        g.fill(1, 1, 2, 4, gold);
        g.fill(6, 1, 7, 4, gold);
        g.fill(0, 4, 8, 9, gold);
        g.fill(3, 5, 5, 8, 0xFF624022);
    }
}
