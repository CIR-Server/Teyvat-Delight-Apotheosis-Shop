package cir.dailyshop;

import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import java.util.function.Supplier;
import java.util.function.IntSupplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.saveddata.SavedData;

/** Keep daily stock monotonic even when /time set moves the calendar back several days. */
public final class DailyShopClock extends SavedData {
    private static final Factory<DailyShopClock> FACTORY = new Factory<>(DailyShopClock::new, DailyShopClock::load);
    private static final String SHOP = "daily_shop";
    private long offset;

    private static DailyShopClock get(ServerLevel world) {
        return world.getDataStorage().computeIfAbsent(FACTORY, "cir_daily_shop_clock");
    }

    private static DailyShopClock load(CompoundTag tag, HolderLookup.Provider registries) {
        DailyShopClock clock = new DailyShopClock();
        clock.offset = tag.getLong("Offset");
        return clock;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("Offset", offset);
        return tag;
    }

    public static void beforeTimeSet(ServerLevel world, long time) {
        long before = world.getDayTime();
        if (time >= before || world != world.getServer().overworld()) return;
        var shop = ShopDefinitions.get(SHOP);
        if (shop == null) return;
        int boundary = ShopDefinitions.refreshTime(shop);
        if (boundary == -2) return;
        // Same boundary as KatheryneRules.cycle. Rewinding does not restock or reset purchase limits.
        long skipped = Math.floorDiv(before - boundary, 24000L) - Math.floorDiv(time - boundary, 24000L);
        if (skipped > 0) {
            DailyShopClock clock = get(world);
            clock.offset += skipped;
            clock.setDirty();
        }
    }

    public static long cycle(MinecraftServer server, ShopDefinitions.Shop shop, long raw) {
        if (!SHOP.equals(shop.id()) || raw == Long.MIN_VALUE) return raw;
        return raw + get(server.overworld()).offset;
    }

    // Only a validated purchase in the owning menu may finish against the previous cycle.
    public interface Checkout {
        long cir$purchaseCycle(ServerPlayer player, ShopDefinitions.Shop shop, long current);
    }

    // Reuse the parent's 1-second data slot. No per-second stock packets or client-side clock.
    public static final class StoreTimer implements ContainerData {
        private final ContainerData base;
        private final MinecraftServer server;
        private final Supplier<String> active;
        private final IntSupplier gem;
        private int received;

        public StoreTimer(ContainerData base, MinecraftServer server, Supplier<String> active, IntSupplier gem) {
            this.base = base;
            this.server = server;
            this.active = active;
            this.gem = gem;
        }

        @Override public void set(int index, int value) {
            if (index == base.getCount()) received = value;
            else base.set(index, value);
        }

        @Override public int getCount() { return base.getCount() + 1; }
        public int gemSeconds() { return server == null ? received : gem.getAsInt(); }


        @Override public int get(int index) {
            if (index == base.getCount()) return gemSeconds();
            if (server != null && index == 1 && SHOP.equals(active.get())) {
                var shop = ShopDefinitions.get(SHOP);
                if (shop != null) return ShopDefinitions.seconds(server, shop);
            }
            return base.get(index);
        }
    }
}
