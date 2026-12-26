package cir.dailyshop.client;

import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreRow;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Share the 45 px trade column without covering prices or item hit boxes. */
public final class ShopLockButton extends Button {
    private static final int WIDTH = 17, GAP = 2;
    private static final Component BUY = text("buy");
    private static final Component READY = text("ready");
    private static final Component LOCKED = text("locked");
    private StoreRow bound;
    private boolean locked;

    static Component text(String key) {
        return Component.translatable("gui.cir_daily_shop.lock." + key);
    }

    public ShopLockButton(OnPress press) {
        super(0, 0, WIDTH, 19, READY, press, DEFAULT_NARRATION);
        visible = active = false;
    }

    public void bind(Button buy, StoreRow row, boolean pinned, boolean waiting) {
        if (!buy.visible || row.remaining() <= 0 || row.locked() || row.gacha() || row.outputs().isEmpty()) return;
        setX(buy.getX());
        setY(buy.getY());
        buy.setX(getX() + WIDTH + GAP);
        buy.setWidth(buy.getWidth() - WIDTH - GAP);
        buy.setMessage(BUY);

        visible = true;
        active = !pinned && !waiting;
        if (bound == null || locked != pinned) {
            locked = pinned;
            setMessage(locked ? LOCKED : READY);
            setTooltip(Tooltip.create(getMessage()));
        }
        bound = row;
    }

    public boolean canLock(StoreRow row) {
        return visible && active && bound == row;
    }

    @Override
    public void renderString(GuiGraphics g, Font font, int color) {
        int x = getX() + 3, y = getY() + 4;
        int tint = locked ? WeeklyPanel.GOLD : isHoveredOrFocused() ? 0xFFE6B5FF : color;
        // The open shackle is offset towards the right. A closed lock stays gold when disabled.
        int shackle = locked ? x + 2 : x + 5;
        g.fill(shackle + 1, y, shackle + 5, y + 1, tint);
        g.fill(shackle, y + 1, shackle + 2, y + 5, tint);
        g.fill(shackle + 4, y + 1, shackle + 6, y + (locked ? 5 : 3), tint);
        g.fill(x, y + 5, x + 10, y + 11, 0xFF32283C);
        g.fill(x, y + 4, x + 10, y + 10, tint);
        g.fill(x + 4, y + 5, x + 6, y + 8, 0xFF32283C);
        g.fill(x + 4, y + 8, x + 5, y + 9, 0xFF32283C);
    }
}
