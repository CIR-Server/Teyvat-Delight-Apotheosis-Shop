package cir.dailyshop.client;

import cir.dailyshop.ShopLockView;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreRow;
import java.util.List;
import java.util.function.LongConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** A NeoForge GUI layer keeps Katheryne's menu open and consumes input above the shop. */
public final class ShopLockDialog extends Screen {
    private static final Component COST = ShopLockButton.text("cost");
    private final Component explanation;
    private final boolean renew;
    private static final Component STALE = ShopLockButton.text("stale");
    private final KatheryneMenu menu;
    private final int index;
    private final StoreRow row;
    private final Component offer;
    private final LongConsumer confirm;
    private Button accept;
    private List<FormattedCharSequence> name, cost, warning, stale;
    private int left, top, panelWidth, panelHeight;

    public ShopLockDialog(KatheryneMenu menu, int index, StoreRow row, boolean renew, LongConsumer confirm) {
        super(ShopLockButton.text(renew ? "renew_title" : "title"));
        this.renew = renew;
        this.explanation = ShopLockButton.text(renew ? "renew_notice" : "warning");
        this.menu = menu;
        this.index = index;
        this.row = row;
        this.confirm = confirm;
        offer = row.name().isEmpty() ? row.outputs().getFirst().icon().getHoverName() : Component.translatable(row.name());
    }

    @Override
    protected void init() {
        panelWidth = Math.min(236, width - 12);
        int wrap = panelWidth - 20;
        name = font.split(offer, wrap);
        cost = font.split(COST, wrap);
        warning = font.split(explanation, wrap);
        stale = font.split(STALE, wrap);
        panelHeight = 84 + (name.size() + Math.max(cost.size() + warning.size(), stale.size())) * (font.lineHeight + 1);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        int half = (panelWidth - 26) / 2, y = top + panelHeight - 28;
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
            .bounds(left + 10, y, half, 19).build());
        accept = addRenderableWidget(Button.builder(ShopLockButton.text(renew ? "renew_confirm" : "confirm"), b -> {
            long revision = currentRevision();
            if (revision >= 0) {
                confirm.accept(revision);
                onClose();
            }
        }).bounds(left + panelWidth - 10 - half, y, half, 19).build());
    }

    private long currentRevision() {
        if (minecraft.player == null || minecraft.player.containerMenu != menu) return -1;
        return ShopLockView.previewRevision(menu.snapshot(), menu.containerId, index, row);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public Component getNarrationMessage() {
        return title.copy().append(" ").append(offer).append(" ").append(COST).append(" ").append(explanation);
    }

    @Override
    public void renderBackground(GuiGraphics g, int x, int y, float partial) {
        g.fill(0, 0, width, height, 0x98000000);
        GuildSkin.panel(g, left, top, panelWidth, panelHeight);
        g.drawCenteredString(font, title, width / 2, top + 9, GuildSkin.TEXT);

        int icons = Math.min(3, row.outputs().size());
        for (int i = 0; i < icons; i++) {
            var stack = row.outputs().get(i);
            int iconX = width / 2 + i * 21 - (icons - 1) * 21 / 2 - 8;
            GuildSkin.slot(g, iconX, top + 23);
            g.renderItem(stack.icon(), iconX, top + 23);
            if (stack.count() > 1) g.renderItemDecorations(font, stack.icon(), iconX, top + 23, Integer.toString(stack.count()));
        }
        int line = centered(g, name, top + 43, GuildSkin.GOLD);
        GuildSkin.divider(g, left + 10, line + 2, panelWidth - 20);
        accept.active = currentRevision() >= 0;
        if (accept.active) {
            line = centered(g, cost, line + 8, 0xFFE6B5FF);
            centered(g, warning, line + 1, GuildSkin.TEXT);
        } else {
            centered(g, stale, line + 8, 0xFFFFA699);
        }
    }

    private int centered(GuiGraphics g, List<FormattedCharSequence> lines, int y, int color) {
        for (var text : lines) {
            g.drawCenteredString(font, text, width / 2, y, color);
            y += font.lineHeight + 1;
        }
        return y;
    }
}
