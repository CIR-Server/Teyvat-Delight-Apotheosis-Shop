package cir.dailyshop;

import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot;
import com.guoche.teyvatdelight.entity.katheryne.ShopBook;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** A reservation belongs to the player's exact rolled entry, never to a global shop slot. */
public final class ShopLockView {
    public static final int ACTION = 217, RENEW = 222;
    public static final long LOCK_MS = 24L * 60 * 60 * 1000;
    public static final long RENEW_MS = 2L * 60 * 60 * 1000;
    public static final String UNTIL_KEY = "teyvatshop:lock_until";
    public static final String PAUSED_KEY = "teyvatshop:paused_gem_ticks";
    public static final String DAILY = "daily_shop";
    public static final String SAVED_KEY = "teyvatshop:locked";

    private ShopLockView() {}

    public interface Entry {
        long cir$lockedUntil();
        long cir$pausedGemTicks();
        void cir$hold(long until, long pausedGemTicks);
        default boolean cir$isHeld() { return cir$lockedUntil() > System.currentTimeMillis(); }
        boolean cir$isPerfect();
    }

    public static Set<String> held(Map<String, Object> entries) {
        return deadlines(entries, System.currentTimeMillis()).keySet();
    }

    public static boolean renewable(long remainingMs) {
        return remainingMs > 0L && remainingMs < RENEW_MS;
    }

    public static Map<String, Long> deadlines(Map<String, Object> entries, long now) {
        Map<String, Long> result = new LinkedHashMap<>();
        entries.forEach((id, entry) -> {
            long until = ((Entry) entry).cir$lockedUntil();
            if (until > now) result.put(id, until);
        });
        return result;
    }

    // StoreView.merge keeps unchanged row instances across inventory and quest patches.
    // A new roll can reuse the offer ID, so only accept the exact row the player saw.
    public static long previewRevision(KatheryneSnapshot current, int menuId, int index, KatheryneSnapshot.StoreRow row) {
        var store = current.stores();
        if (current.menuId() != menuId || !DAILY.equals(store.active()) || index < 0
                || index >= store.rows().size() || store.rows().get(index) != row) return -1;
        return current.revision();
    }

    public enum Result { SUCCESS, MISSING, STALE }

    /** Called on the server thread after the menu checks sender, frame, rules and day. */
    public static Result confirm(ServerPlayer player, ShopBook book, int index, String key, Object preview) {
        return confirm(player, book, index, key, preview, false);
    }

    public static Result confirm(ServerPlayer player, ShopBook book, int index, String key,
                                 Object preview, boolean renewal) {
        var daily = ShopDefinitions.get(DAILY);
        if (daily == null || !ShopDefinitions.available(player, daily) || preview == null) return Result.STALE;
        var visible = ShopDefinitions.visibleOffers(player, daily);
        if (index < 0 || index >= visible.size()) return Result.STALE;
        var offer = visible.get(index);
        if (!offer.id().equals(key) || offer.isGacha() || offer.limit() <= 0
                || !ShopDefinitions.available(player, daily, offer) || book.remaining(player, daily, offer) <= 0)
            return Result.STALE;

        var personal = (PerfectGemStock) (Object) book;
        // remaining() advances the cycle and expires old gems, so compare the stock after that call.
        if (personal.cir$dailyEntries(player).get(key) != preview) return Result.STALE;
        Entry entry = (Entry) preview;
        long now = System.currentTimeMillis();
        long until = entry.cir$lockedUntil();
        // Never let a stale renewal request silently buy a new lock.
        if (renewal ? !renewable(until - now) : until > now) return Result.STALE;
        var inventory = player.getInventory();
        ItemStack card = ItemStack.EMPTY;
        for (int i = 0; i < inventory.getContainerSize(); ++i) {
            var stack = inventory.getItem(i);
            if (!stack.isEmpty() && stack.is(BlackGoldCard.SHOP_LOCK.get())) {
                card = stack;
                break;
            }
        }
        if (card.isEmpty()) return Result.MISSING;
        personal.cir$reserveOffer(player, key, entry, (renewal ? until : now) + LOCK_MS);
        card.shrink(1);
        inventory.setChanged();
        ShopLockReminders.changed(player);
        return Result.SUCCESS;
    }
}
