package cir.dailyshop.client;

import cir.dailyshop.BlackGoldCard;
import cir.dailyshop.WeeklyView;
import com.guoche.teyvatdelight.client.katheryne.KatheryneItemHitMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

public final class WeeklyPanel {
    private static final String ROOT = "gui.cir_daily_shop.weekly.";
    private static final ResourceLocation PORTRAIT = ResourceLocation.parse("teyvatdelight:textures/gui/katheryne_portrait.png");
    static final int TEXT = 0xffe9e8e5, BORDER = 0xff779693, MUTED = 0xffafc8c6;
    static final int GOLD = 0xffffd57d, GREEN = 0xff84e7af;
    private static final int[] COUNTS = {WeeklyView.WEEKLY_GEMS, WeeklyView.WEEKLY_MORA,
        WeeklyView.WEEKLY_SPECIALTIES, WeeklyView.WEEKLY_CARDS};
    private static final int PRIZE_X = 173, PRIZE_STEP = 38;
    private static final int ROW_TOP = 49;
    public static final int ROW_HEIGHT = 19;
    private final WeeklyView data;
    private final String notice;
    private final ItemStack[] icons;
    private final ItemStack[] rewards;
    private final ItemStack resetCard = new ItemStack(BlackGoldCard.RESET.get());
    private final Component[] titles;

    public WeeklyPanel(WeeklyView.Envelope value) {
        data = value.cirWeekly();
        notice = value.cirWeeklyNotice();
        icons = new ItemStack[]{item("minecraft:writable_book"), item("farmersdelight:cooking_pot"),
            item("teyvatdelight:" + data.material()), item("teyvatdelight:" + data.specialty()), item("minecraft:iron_sword"),
            item("minecraft:clock"), item("minecraft:clock")};
        rewards = new ItemStack[]{item("teyvatdelight:primogem"), item("teyvatdelight:mora"), item(data.prize()),
            new ItemStack(BlackGoldCard.CARD.get())};
        titles = new Component[]{text("bonus"), text("pots"), text("materials", text("item." + data.material())),
            text("specialty", text("item." + data.specialty())), text("invaders"),
            text("online", data.target(WeeklyView.TWO_HOURS) / 60), text("online", data.target(WeeklyView.SIX_HOURS) / 60)};
    }

    public WeeklyView view() { return data; }

    public static Component text(String key, Object... args) {
        return Component.translatable(ROOT + key, args);
    }

    private static ItemStack item(String name) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(name)));
    }

    public static int y(int row) {
        return ROW_TOP + row * ROW_HEIGHT;
    }

    public static void background(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 320, y + 2, BORDER);
        g.fill(x, y + 208, x + 320, y + 210, BORDER);
        g.fill(x, y + 2, x + 2, y + 208, BORDER);
        g.fill(x + 318, y + 2, x + 320, y + 208, BORDER);
        g.fill(x + 2, y + 2, x + 318, y + 208, 0xe21c2b2d);
        g.fill(x + 8, y + 47, x + 312, y + 48, BORDER);
        for (int i = 1; i <= WeeklyView.ROWS; i++) g.fill(x + 10, y + y(i) - 1, x + 310, y + y(i), 0xff3a5252);
    }

    public void draw(GuiGraphics g, Font font, Component name, KatheryneItemHitMap hits, int left, int screenTop) {
        g.blit(PORTRAIT, 9, 5, 16, 16, 16f, 14f, 32, 32, 64, 64);
        g.drawString(font, font.plainSubstrByWidth(name.getString(), 49), 29, 9, TEXT, false);
        int points = data.points();
        Component label = text("rewards");
        int labelX = PRIZE_X - 3 - font.width(label);
        int barEnd = labelX - 5;
        g.fill(82, 8, barEnd, 19, 0xff334d50);
        g.fill(82, 8, 82 + (barEnd - 82) * Math.min(WeeklyView.REQUIRED, points) / WeeklyView.REQUIRED, 19,
            points >= WeeklyView.REQUIRED ? 0xff338867 : 0xff30778a);
        g.drawCenteredString(font, points + "/" + WeeklyView.REQUIRED, (82 + barEnd) / 2, 9, TEXT);
        g.drawString(font, label, labelX, 9, TEXT, false);
        for (int i = 0; i < rewards.length; i++) {
            int x = PRIZE_X + i * PRIZE_STEP;
            g.renderItem(rewards[i], x, 5);
            hits.add(rewards[i], left + x, screenTop + 5);
            g.drawString(font, Integer.toString(COUNTS[i]), x + 17, 9, GOLD, false);
        }
        for (int row = 0; row < WeeklyView.ROWS; row++) {
            int top = y(row);
            boolean done = data.done(row);
            boolean claimed = data.rewardClaimed(row);
            g.renderItem(icons[row], 11, top + 1);
            hits.add(icons[row], left + 11, screenTop + top + 1);
            var title = Component.literal(font.plainSubstrByWidth(titles[row].getString(), 121));
            if (claimed) title.withStyle(ChatFormatting.STRIKETHROUGH);
            g.drawString(font, title, 33, top + 5, claimed ? MUTED : row == WeeklyView.MATERIAL ? GOLD : TEXT, false);
            g.drawString(font, "+" + WeeklyView.award(row), 160, top + 5, GOLD, false);
            if (row == WeeklyView.INVADERS) {
                g.renderItem(resetCard, 181, top + 1);
                hits.add(resetCard, left + 181, screenTop + top + 1);
                g.drawString(font, "1", 198, top + 5, GOLD, false);
            }
            String progress = data.progress(row) + "/" + data.target(row);
            if (row == WeeklyView.TWO_HOURS || row == WeeklyView.SIX_HOURS) progress += " min";
            g.drawString(font, progress, 239 - font.width(progress), top + 5, done ? GREEN : MUTED, false);
            if (claimed || !done && !data.needsSubmission(row)) {
                g.drawCenteredString(font, text(claimed ? "claimed" : "in_progress"), 277, top + 5, done ? GREEN : MUTED);
            }
        }
        boolean message = notice != null && !notice.isEmpty();
        Component line = message ? text(notice) : text("reset", data.hoursLeft() / 24, data.hoursLeft() % 24);
        g.drawString(font, font.plainSubstrByWidth(line.getString(), 204), 12, 190,
            message ? ("success".equals(notice) ? GREEN : 0xffff9485) : MUTED, false);
    }

    public void tooltip(GuiGraphics g, Font font, int mouseX, int mouseY, int left, int top) {
        int x = mouseX - left, y = mouseY - top;
        if (x < 8 || x >= 312) return;
        List<FormattedCharSequence> lines = new ArrayList<>();
        boolean header = y >= 4 && y < 23 && x >= 82;
        if (header || x >= 219 && x < 310 && y >= 185 && y < 204) {
            if (header && x >= PRIZE_X) {
                int index = (x - PRIZE_X) / PRIZE_STEP;
                if (index < rewards.length) lines.add(rewards[index].getHoverName().getVisualOrderText());
            }
            lines.addAll(font.split(text("points_tip", WeeklyView.REQUIRED, WeeklyView.WEEKLY_GEMS,
                WeeklyView.WEEKLY_MORA, WeeklyView.WEEKLY_SPECIALTIES, WeeklyView.WEEKLY_CARDS,
                rewards[3].getHoverName()), 190));
        } else if (y >= ROW_TOP && y < y(WeeklyView.ROWS)) {
            int row = (y - ROW_TOP) / ROW_HEIGHT;
            lines.add(titles[row].getVisualOrderText());
            Component detail = switch (row) {
                case 0 -> text("bonus_tip");
                case 1 -> text("pots_tip");
                case WeeklyView.MATERIAL -> text("material_tip." + data.material(), data.target(row));
                case WeeklyView.TWO_HOURS, WeeklyView.SIX_HOURS -> text("online_tip", data.target(row));
                default -> null;
            };
            if (detail != null) lines.addAll(font.split(detail.copy().withStyle(ChatFormatting.GRAY), 190));
            var reward = text(data.rewardClaimed(row) ? "earned" : data.done(row) ? "ready" : "earn",
                WeeklyView.award(row) * WeeklyView.GEMS_PER_POINT).copy().withStyle(ChatFormatting.GOLD);
            if (row == WeeklyView.INVADERS) reward.append(" + ").append(resetCard.getHoverName()).append(" ×1");
            lines.addAll(font.split(reward, 190));
        }
        if (!lines.isEmpty()) g.renderTooltip(font, lines, mouseX, mouseY);
    }
}
