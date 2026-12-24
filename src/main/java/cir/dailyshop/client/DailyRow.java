package cir.dailyshop.client;

import com.guoche.teyvatdelight.entity.katheryne.CommissionBook.ObjectiveView;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook.View;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** Only the action column is customized. The parent renders titles, timers, descriptions and details. */
public final class DailyRow {
    public static final int ACTION_X = 251;
    private static final String ROOT = "gui.cir_daily_shop.daily.";
    private final List<Component> tooltip;

    public DailyRow(View quest, Component title, Function<ObjectiveView, Component> targetName) {
        List<Component> lines = new ArrayList<>();
        lines.add(title);
        for (var goal : quest.objectives()) {
            lines.add(label(goal, targetName).copy().append("  " + goal.progress() + "/" + goal.count())
                .withStyle(ChatFormatting.GRAY));
        }
        String state = quest.done() ? "earned" : quest.ready() ? "ready" : "earn";
        for (var reward : quest.rewards()) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(reward.item())));
            lines.add(Component.translatable(ROOT + state, reward.count(), stack.getHoverName())
                .withStyle(ChatFormatting.GOLD));
        }
        tooltip = List.copyOf(lines);
    }

    private static Component label(ObjectiveView goal, Function<ObjectiveView, Component> targetName) {
        Component name = goal.name() != null && !goal.name().isBlank()
            ? Component.translatable(goal.name()) : targetName.apply(goal);
        return switch (goal.type()) {
            case "item" -> Component.translatable("gui.cir_daily_shop.daily.submit", name);
            case "kill" -> Component.translatable("gui.cir_daily_shop.daily.defeat", name);
            default -> name;
        };
    }

    public static Component unfinished() { return Component.translatable(ROOT + "unfinished"); }

    public static boolean contains(int dx, int dy, int width, int height) {
        return dx >= 0 && dx < width && dy >= 0 && dy < height;
    }

    public List<Component> tooltip() { return tooltip; }

    public void render(GuiGraphics g, Font font, int x, int y) {
        var lines = new ArrayList<FormattedCharSequence>();
        for (var line : tooltip) lines.addAll(font.split(line, 190));
        g.renderTooltip(font, lines, x, y);
    }
}
