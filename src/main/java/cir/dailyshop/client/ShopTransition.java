package cir.dailyshop.client;

import cir.dailyshop.ShopLockView;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreRow;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreView;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/** Per-screen transient state only. Never replace, reorder or edit a server row. */
public final class ShopTransition {
    private static final StoreRow BLANK = new StoreRow("", " ", List.of(), List.of(), 0);
    private static final int[] DX = {0, 5, 7, 5, 0, -5, -7, -5};
    private static final int[] DY = {-7, -5, 0, 5, 7, 5, 0, -5};

    private StoreView shown;
    private Long cycle;
    private int offset;
    private long started;
    private List<StoreRow> loading;

    public void clear() {
        shown = null;
        cycle = null;
        loading = null;
        offset = 0;
    }

    /** The native tab button clears scroll before requesting the destination. */
    public int pendingOffset(String active) {
        return shown != null && shown.active().equals(active) ? offset : -1;
    }

    public void update(StoreView next, Long period, boolean bought, Set<String> locks, int scroll, long now) {
        offset = scroll;
        if (loading != null && now - started >= 1000L) loading = null;
        if (shown == next) return;

        boolean sameShop = shown != null && shown.active().equals(next.active());
        if (!sameShop) loading = null;
        boolean rollover = sameShop && cycle != null && period != null && period > cycle;
        // A subsequent patch must not start a second animation or reveal hidden items early.
        if (rollover) {
            started = now;
            loading = null;
        }
        if ((rollover && !bought) || loading != null) {
            var rows = new ArrayList<>(next.rows());
            boolean daily = ShopLockView.DAILY.equals(next.active());
            boolean keepPerfect = daily && PerfectGemBadge.perfect(shown) && PerfectGemBadge.perfect(next)
                && ItemStack.matches(shown.rows().getFirst().outputs().getFirst().icon(),
                                     next.rows().getFirst().outputs().getFirst().icon());
            boolean any = false;
            for (int i = 0; i < rows.size(); i++) {
                if (daily && ((locks != null && locks.contains(rows.get(i).id()))
                        || i == 0 && keepPerfect && !hidden(0))) continue;
                rows.set(i, BLANK);
                any = true;
            }
            loading = any ? List.copyOf(rows) : null;
        }
        cycle = period;
        shown = next;
    }

    public boolean active() { return loading != null; }

    public boolean hidden(int index) {
        return loading != null && index >= 0 && index < loading.size() && loading.get(index) == BLANK;
    }

    public List<StoreRow> rows(List<StoreRow> original) {
        return loading != null && shown.rows() == original ? loading : original;
    }

    public void draw(GuiGraphics g, int first, int visible, long now) {
        if (loading == null) return;
        // Prefer the middle. If a preserved row occupies it, move to the nearest empty row.
        int center = 49 + visible * 12;
        int y = -1;
        for (int i = 0; i < visible; i++) {
            if (!hidden(first + i)) continue;
            int middle = 61 + i * 24;
            if (y < 0 || Math.abs(middle - center) < Math.abs(y - center)) y = middle;
        }
        if (y < 0) return;
        if (visible % 2 == 0 && hidden(first + visible / 2 - 1) && hidden(first + visible / 2)) y = center;
        g.fill(150, y - 10, 171, y + 11, 0xff303030);
        int phase = (int) ((now - started) / 100L);
        for (int i = 0; i < 8; i++) {
            int index = (phase - i) & 7;
            int x = 160 + DX[index], top = y + DY[index];
            int grey = 255 - 25 * i;
            g.fill(x - 1, top - 1, x + 2, top + 2, 0xff000000 | grey * 0x010101);
        }
    }
}
