package cir.dailyshop.client;

import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StackAmount;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreRow;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A client-only view of the second daily offer. Never modify the menu's server snapshot. */
public final class MythicReveal {
    public static final int INDEX = 1;
    private static final int DURATION = 40;
    private static final Component NAME = Component.literal("##############").withStyle(ChatFormatting.OBFUSCATED);
    private static final String PRICE = ChatFormatting.OBFUSCATED + "00" + ChatFormatting.RESET;
    private static final int[] QUESTION = {0b01110, 0b10001, 0b00001, 0b00010, 0b00100, 0, 0b00100};

    private StoreView source;
    private List<StoreRow> masked;
    private int ticks;

    public void show(StoreView view) {
        if (view == source) return;
        if (view == null || !"daily_shop".equals(view.active()) || view.rows().size() <= INDEX) {
            source = null;
            masked = null;
            return;
        }
        StoreRow row = view.rows().get(INDEX);
        if (!"cir_mythic_gear".equals(row.id()) || row.locked() || row.gacha()
                || row.outputs().size() != 1 || row.prices().isEmpty() || row.prices().size() > 2) {
            source = null;
            masked = null;
            return;
        }

        // Inventory changes, purchases and resyncs can all replace the entire snapshot.
        // Only a new tab, a daily timer rollover or an actual reroll starts the animation.
        if (source == null || (source.seconds() >= 0 && view.seconds() > source.seconds())
                || !sameOffer(source.rows().get(INDEX), row)) {
            ticks = 0;
        }
        source = view;
        if (ticks >= DURATION) return;
        // The parent reads output[0] even for named offers. EMPTY is ignored by its item hit map.
        var rows = new ArrayList<>(view.rows());
        // Use a distinct empty list so tooltip suppression cannot match a different free offer.
        rows.set(INDEX, new StoreRow(row.id(), " ", List.of(new StackAmount(ItemStack.EMPTY, 1)),
            Collections.unmodifiableList(new ArrayList<>(0)), row.remaining()));
        masked = List.copyOf(rows);
    }

    private static boolean sameOffer(StoreRow a, StoreRow b) {
        if (a == b) return true;
        if (a.prices().size() != b.prices().size()
                || !ItemStack.matches(a.outputs().getFirst().icon(), b.outputs().getFirst().icon())) return false;
        for (int i = 0; i < a.prices().size(); i++) {
            StackAmount old = a.prices().get(i);
            StackAmount next = b.prices().get(i);
            if (old.count() != next.count() || !ItemStack.matches(old.icon(), next.icon())) return false;
        }
        return true;
    }

    public void tick() {
        if (hidden() && ++ticks == DURATION) masked = null;
    }

    public boolean hidden() {
        return masked != null;
    }

    public boolean bright() {
        return hidden() && ticks / 10 % 2 == 0;
    }

    public List<StoreRow> rows(List<StoreRow> original) {
        return hidden() && source.rows() == original ? masked : original;
    }

    public boolean conceals(List<StackAmount> items) {
        if (!hidden()) return false;
        StoreRow placeholder = masked.get(INDEX);
        return items == placeholder.outputs() || items == placeholder.prices();
    }

    public void draw(GuiGraphics graphics, Font font, int scroll) {
        if (!hidden() || scroll > INDEX) return;
        int y = 51 + 24 * (INDEX - scroll);
        int color = bright() ? 0xFFFFDB76 : 0xFF987544;
        for (int line = 0; line < QUESTION.length; line++) {
            for (int bit = 0; bit < 5; bit++) {
                if ((QUESTION[line] & (16 >> bit)) == 0) continue;
                int x = 14 + 2 * bit;
                int top = y + 2 + 2 * line;
                graphics.fill(x, top, x + 2, top + 2, color);
            }
        }
        graphics.drawString(font, NAME, 31, y, 0xFFFFDB76, false);
        // The first payment is always Primogems. Showing the optional Heavy Core would identify a mace.
        ItemStack currency = source.rows().get(INDEX).prices().getFirst().icon();
        graphics.renderItem(currency, 239, y);
        graphics.renderItemDecorations(font, currency, 239, y, PRICE);
    }
}
