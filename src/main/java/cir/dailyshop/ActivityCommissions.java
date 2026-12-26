package cir.dailyshop;

import com.guoche.teyvatdelight.api.KatheryneApi;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = "teyvat_shop")
public final class ActivityCommissions {
    public static final String DISC = "cir_daily_shop:obtain_music_disc";
    public static final String SEEDS = "cir_daily_shop:plant_seeds";

    private ActivityCommissions() {}

    // Count copies, not occupied slots. Moving an old disc through the cursor,
    // offhand or crafting grid must not count as obtaining a new one.
    private record Discs(String token, Map<Item, Integer> owned) {}
    private static final Map<ServerPlayer, Discs> WATCHING = new WeakHashMap<>();

    private static boolean disc(ItemStack stack) {
        return !stack.isEmpty() && (stack.has(DataComponents.JUKEBOX_PLAYABLE) || stack.is(Tags.Items.MUSIC_DISCS));
    }

    private static void count(Map<Item, Integer> owned, Container inventory) {
        for (int i = 0; i < inventory.getContainerSize(); ++i) {
            ItemStack stack = inventory.getItem(i);
            if (disc(stack)) owned.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
    }

    public static void watch(ServerPlayer player, String token) {
        if (token.isEmpty()) {
            WATCHING.remove(player);
            return;
        }
        Map<Item, Integer> owned = new HashMap<>();
        count(owned, player.getInventory());
        count(owned, player.inventoryMenu.getCraftSlots());
        ItemStack cursor = player.containerMenu.getCarried();
        if (disc(cursor)) owned.merge(cursor.getItem(), cursor.getCount(), Integer::sum);
        WATCHING.put(player, new Discs(token, owned));
    }

    private static String active(ServerPlayer player, String target) {
        return KatheryneData.get(player.server).commissions.activeEventToken(player, target);
    }

    // InventoryChangeTrigger already runs for loot transfers, crafting and pickups.
    // No player tick handler or scan of unrelated inventories is needed.
    public static void inventoryChanged(ServerPlayer player, ItemStack changed) {
        if (WATCHING.isEmpty() || !disc(changed)) return;
        Discs start = WATCHING.get(player);
        if (start == null) return;
        if (!start.token.equals(active(player, DISC))) {
            WATCHING.remove(player);
            return;
        }
        Item item = changed.getItem();
        if (player.isSpectator() || player.getInventory().countItem(item) <= start.owned.getOrDefault(item, 0)) return;
        WATCHING.remove(player);
        KatheryneApi.progress(player, DISC, 1);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) watch(player, active(player, DISC));
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) watch(player, active(player, DISC));
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) WATCHING.remove(player);
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        WATCHING.clear();
    }

    private static boolean plants(ItemStack stack, Block crop) {
        return stack.getItem() instanceof BlockItem seed && seed.getBlock() == crop
            && (stack.is(Tags.Items.SEEDS) || stack.is(Items.PITCHER_POD));
    }

    // NeoForge restores the held stack during placement events, even for the last seed.
    // Only a new crop matching a seed in either hand qualifies, never a growth update.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void plant(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        Block crop = event.getPlacedBlock().getBlock();
        if (event.getBlockSnapshot().getState().is(crop)
                || !(plants(player.getMainHandItem(), crop) || plants(player.getOffhandItem(), crop))) return;
        if (!active(player, SEEDS).isEmpty()) KatheryneApi.progress(player, SEEDS, 1);
    }
}
