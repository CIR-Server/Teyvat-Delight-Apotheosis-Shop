package cir.dailyshop.client;

import cir.dailyshop.BlackGoldCard;
import cir.dailyshop.CardAffixes;
import cir.dailyshop.CardEditing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CardScreen extends Screen {
    private static final int W = 300, H = 220;
    private static final int GOLD = 0xffffda83, INK = 0xff15161b, LINE = 0xff856b3d;
    private static final int WHITE = 0xfff3eddf, MUTED = 0xffc5bda9, DARK = 0xff29282b;
    private final CardSelection choice;
    private final int cardSlot;
    private final ItemStack gear, card;
    private int left, top, original;
    private ItemStack preview;
    private Component before, after;
    private Button confirm, reset, minus, plus, adjust, replace, cycle;
    private RollSlider slider;

    public static void open(CardEditing.Open message) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || !player.isAlive() || player.isSpectator() || player.containerMenu != player.inventoryMenu
            || player.getInventory().selected != message.selected() || mc.screen != null
            || !player.inventoryMenu.getCarried().isEmpty() || message.rolls().isEmpty()) return;
        var card = player.getMainHandItem();
        var gear = player.getOffhandItem();
        if (!card.is(BlackGoldCard.CARD.get()) || !CardAffixes.editable(gear).equals(
                message.rolls().stream().map(CardEditing.Roll::source).toList())) return;
        mc.setScreen(new CardScreen(message, card.copy(), gear.copy()));
    }

    private CardScreen(CardEditing.Open request, ItemStack card, ItemStack gear) {
        super(card.getHoverName());
        this.choice = new CardSelection(request);
        this.cardSlot = request.selected();
        this.card = card;
        this.gear = gear;
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.teyvatshop.card." + key, args);
    }

    private int position() { return choice.percent() < 0 ? original : choice.percent(); }

    @Override public boolean isPauseScreen() { return false; }

    private boolean valid() {
        var player = minecraft.player;
        return player != null && player.isAlive() && !player.isSpectator() && player.containerMenu == player.inventoryMenu
            && player.getInventory().selected == cardSlot && player.inventoryMenu.getCarried().isEmpty()
            && ItemStack.matches(gear, player.getOffhandItem()) && ItemStack.matches(card, player.getMainHandItem());
    }

    @Override public void tick() {
        if (!valid()) onClose();
    }

    @Override protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        for (int delta : new int[]{-1, 1}) {
            var arrow = button(delta < 0 ? 12 : 266, 73, 22, Component.literal(delta < 0 ? "<" : ">"), () -> {
                choice.selectSource(delta);
                refresh();
            });
            arrow.active = choice.sourceCount() > 1;
        }
        adjust = button(12, 99, 135, text("adjust"), () -> setMode(false));
        replace = button(153, 99, 135, text("replace"), () -> setMode(true));
        cycle = button(12, 158, 276, text("cycle"), () -> {
            choice.cycle();
            refresh();
        });
        cycle.setTooltip(Tooltip.create(text("cycle_tip")));
        minus = button(12, 158, 18, Component.literal("-"), () -> setPercent(position() - 1));
        slider = addRenderableWidget(new RollSlider());
        plus = button(210, 158, 18, Component.literal("+"), () -> setPercent(position() + 1));
        reset = button(234, 158, 54, text("original"), () -> setPercent(-1));
        reset.setTooltip(Tooltip.create(text("original_tip")));
        button(12, 188, 106, Component.translatable("gui.cancel"), this::onClose);
        confirm = button(124, 188, 164, text("confirm"), () -> {
            if (!confirm.active || minecraft.screen != this || !valid()) return;
            confirm.active = false;
            PacketDistributor.sendToServer(choice.edit());
            onClose();
        });
        refresh();
    }

    private void setMode(boolean replacing) {
        choice.setReplacing(replacing);
        refresh();
    }

    private void setPercent(int next) {
        if (choice.replacing() || next == choice.percent()) return;
        choice.adjust(next);
        refresh();
    }

    private void refresh() {
        boolean replacing = choice.replacing();
        original = CardAffixes.percent(gear, choice.source());
        preview = CardAffixes.apply(gear, choice.source(), choice.target(), choice.percent());
        before = CardAffixes.label(gear, choice.source(), -1);
        after = preview.isEmpty() ? before : CardAffixes.label(preview, choice.target(), -1);
        confirm.active = !preview.isEmpty();
        confirm.setMessage(text(confirm.active ? "confirm" : "unchanged"));
        adjust.active = replacing;
        replace.active = !replacing;
        cycle.visible = replacing;
        cycle.active = replacing && choice.alternatives() > 0;
        cycle.setMessage(text(choice.alternatives() == 0 ? "no_options"
            : choice.option() == choice.alternatives() ? "restore" : "cycle"));
        reset.visible = minus.visible = plus.visible = slider.visible = !replacing;
        reset.active = !replacing && choice.percent() >= 0;
        minus.active = !replacing && position() > 0;
        plus.active = !replacing && position() < 100;
        slider.active = !replacing;
        if (!replacing) slider.sync(position());
    }

    private Button button(int x, int y, int w, Component title, Runnable action) {
        var builder = Button.builder(title, b -> action.run()).bounds(left + x, top + y, w, 20);
        return addRenderableWidget(new Button(builder) {
            @Override protected void renderWidget(GuiGraphics g, int mx, int my, float delta) {
                boolean hover = active && isHoveredOrFocused();
                boolean selected = !active && (this == adjust || this == replace);
                boolean primary = selected || this == confirm && active;
                int fill = primary ? hover ? 0xffffe6ac : GOLD : hover ? 0xff453824 : DARK;
                int edge = selected ? GOLD : !active ? 0xff383839 : hover ? WHITE : primary ? GOLD : LINE;
                int color = selected ? INK : !active ? 0xff97938b : primary ? INK : hover ? GOLD : WHITE;
                g.fill(getX(), getY(), getRight(), getBottom(), fill);
                g.renderOutline(getX(), getY(), getWidth(), getHeight(), edge);
                centered(g, getMessage(), getX() + getWidth() / 2, getY() + 10, getWidth() - 6, color);
            }
        });
    }

    private final class RollSlider extends AbstractSliderButton {
        RollSlider() {
            super(left + 34, top + 158, 172, 20, Component.empty(), 0);
        }

        void sync(int n) {
            value = n / 100D;
            updateMessage();
        }

        @Override protected void updateMessage() {
            setMessage(text("roll", Math.round(value * 100) + "%"));
        }

        @Override protected void applyValue() { setPercent(Mth.clamp((int)Math.round(value * 100), 0, 100)); }

        @Override public void renderWidget(GuiGraphics g, int mx, int my, float delta) {
            int x = getX() + 4, y = getY() + 10, end = getRight() - 4;
            int handle = x + (int)Math.round(value * (end - x));
            g.fill(x, y - 2, end, y + 2, 0xff4a4030);
            g.fill(x, y - 2, handle, y + 2, GOLD);
            g.fill(handle - 3, y - 7, handle + 3, y + 7, isHoveredOrFocused() ? WHITE : GOLD);
            g.fill(handle - 1, y - 4, handle + 1, y + 4, LINE);
        }
    }

    private void centered(GuiGraphics g, Component line, int x, int y, int max, int color) {
        int pixels = font.width(line);
        float scale = Math.min(1F, max / (float)Math.max(1, pixels));
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, line, -pixels / 2, -font.lineHeight / 2, color, false);
        g.pose().popPose();
    }

    private void right(GuiGraphics g, Component line, int y) {
        g.drawString(font, line, 288 - font.width(line), y, MUTED, false);
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0xa0000000);
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.fill(0, 0, W, H, INK);
        g.renderOutline(0, 0, W, H, LINE);
        g.fill(1, 1, W - 1, 29, 0xff342c20);
        g.fill(1, 1, W - 1, 2, GOLD);
        g.renderItem(card, 12, 7);
        int titleSpace = Math.min(166, font.width(title));
        centered(g, title, 35 + titleSpace / 2, 15, 166, GOLD);
        right(g, text("cost"), 11);
        g.fill(12, 32, 288, 54, DARK);
        g.renderItem(gear, 15, 35);
        centered(g, gear.getHoverName(), 145, 43, 211, WHITE);
        if (!preview.isEmpty()) {
            g.drawString(font, ">", 257, 39, GOLD, false);
            g.renderItem(preview, 269, 35);
        }
        g.drawString(font, text("source", choice.sourceIndex() + 1, choice.sourceCount()), 12, 60, GOLD, false);
        right(g, text("roll", original + "%"), 60);
        centered(g, before, 150, 83, 222, WHITE);
        centered(g, after, 150, 129, 270, WHITE);
        g.fill(12, 138, 288, 139, 0xff433a2c);
        if (choice.replacing()) {
            boolean originalStat = choice.option() == 0;
            Component label = originalStat ? text("original_stat") : text("target", choice.option(), choice.alternatives());
            g.drawString(font, label, 12, 145, WHITE, false);
            right(g, text(originalStat ? "roll" : "fixed", position() + "%"), 145);
        } else {
            g.drawString(font, text("level"), 12, 145, WHITE, false);
            right(g, choice.percent() < 0 ? text("original") : Component.literal(choice.percent() + "%"), 145);
        }
        g.fill(12, 182, 288, 183, 0xff433a2c);
        g.pose().popPose();
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        int x = mx - left, y = my - top;
        if (x < 12 || x >= 288) return;
        if (y >= 5 && y < 26) g.renderTooltip(font, card, mx, my);
        else if (y >= 32 && y < 54) g.renderTooltip(font, x >= 256 && !preview.isEmpty() ? preview : gear, mx, my);
        else if (x >= 36 && x < 264 && y >= 73 && y < 93 && font.width(before) > 222) {
            g.renderTooltip(font, font.split(before, 220), mx, my);
        } else if (y >= 120 && y < 138 && font.width(after) > 270) {
            g.renderTooltip(font, font.split(after, 220), mx, my);
        }
    }
}
