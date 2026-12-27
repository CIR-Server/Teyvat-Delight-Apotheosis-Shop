package cir.dailyshop.client;

import cir.dailyshop.DailyRefreshView;
import cir.dailyshop.WeeklyView;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook.View;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Shared reroll arrows for daily commissions and the weekly specialty delivery. */
public final class DailyRefreshButton extends Button {
    private static final String ROOT = "gui.cir_daily_shop.daily.refresh.";
    private static final int WIDTH = 17, GAP = 2, ICON = 11;
    static final int SPACE = WIDTH + GAP;
    // Rectangles for the upper arrow. Rotate by 180 degrees for the lower one.
    private static final int[][] ARROW = {
        {3, 0, 8, 1}, {2, 1, 9, 2}, {1, 2, 3, 3}, {0, 3, 2, 5},
        {10, 0, 11, 2}, {7, 2, 11, 4}, {6, 4, 11, 5}
    };

    private String questId;
    private String status;
    private int remaining;

    public DailyRefreshButton(Button action, OnPress press) {
        super(action.getX(), action.getY(), WIDTH, action.getHeight(),
            Component.translatable(ROOT + "ready"), press, DEFAULT_NARRATION);
        visible = active = false;
    }

    public void bind(Button action, View quest, DailyRefreshView data, boolean waiting) {
        // Katheryne restores the native position and width on every update, including store switches.
        setX(action.getX());
        setY(action.getY());
        action.setX(getX() + SPACE);
        action.setWidth(action.getWidth() - SPACE);
        if (!action.active) {
            action.setMessage(Component.translatable("gui.cir_daily_shop.daily." + (quest.done() ? "done" : "todo")));
        }

        questId = quest.id();
        String next = quest.done() || quest.important() ? "locked" : data.status(questId);
        visible = action.visible;
        active = visible && !waiting && "ready".equals(next);
        if (next.equals(status) && data.remaining() == remaining) return;
        status = next;
        remaining = data.remaining();
        setTooltip(Tooltip.create(Component.empty()
            .append(Component.translatable(ROOT + status)
                .withStyle("ready".equals(status) ? ChatFormatting.GREEN : ChatFormatting.RED))
            .append("\n").append(Component.translatable(ROOT + "remaining", remaining, DailyRefreshView.LIMIT)
                .withStyle(ChatFormatting.GRAY))
            .append("\n").append(Component.translatable(ROOT + "warning").withStyle(ChatFormatting.GOLD))));
    }

    static boolean showSpecialty(WeeklyView data) {
        // A missing flag means the server predates weekly rerolls.
        return data.specialtyRerolled() != null && data.needsSubmission(WeeklyView.SPECIALTY);
    }

    public void bindSpecialty(Button submit, WeeklyView data, boolean waiting) {
        // The weekly submit button keeps its full width even when the player has no items.
        setX(submit.getX() - SPACE);
        setY(submit.getY());
        visible = showSpecialty(data);
        boolean ready = data.canRerollSpecialty();
        active = visible && ready && !waiting;
        String next = ready ? "reroll" : "reroll_unavailable";
        if (next.equals(status)) return;
        status = next;
        setMessage(WeeklyPanel.text(status));
        setTooltip(Tooltip.create(getMessage().copy()
            .withStyle(ready ? ChatFormatting.GREEN : ChatFormatting.RED)
            .append("\n").append(WeeklyPanel.text("reroll_tip").copy().withStyle(ChatFormatting.GRAY))));
    }

    public boolean canRefresh(View quest) {
        return visible && active && quest.id().equals(questId);
    }

    @Override
    public void renderString(GuiGraphics g, Font font, int color) {
        int x = getX() + (getWidth() - ICON) / 2;
        int y = getY() + (getHeight() - ICON) / 2;
        drawArrows(g, x + 1, y + 1, 0xff363636);
        drawArrows(g, x, y, active && isHoveredOrFocused() ? WeeklyPanel.GOLD : color);
    }

    private static void drawArrows(GuiGraphics g, int x, int y, int color) {
        for (int[] r : ARROW) {
            g.fill(x + r[0], y + r[1], x + r[2], y + r[3], color);
            g.fill(x + ICON - r[2], y + ICON - r[3], x + ICON - r[0], y + ICON - r[1], color);
        }
    }
}
