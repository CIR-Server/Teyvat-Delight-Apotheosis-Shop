package cir.test;

import cir.dailyshop.PerfectGemStock;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.guoche.teyvatdelight.entity.katheryne.ShopBook;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Exercise the real menu, including both packet orderings at the daily stock boundary. */
final class ShopTurnoverTests {
    private static final String STORE = "daily_shop", GEAR = "cir_mythic_gear";

    private record Visit(FakePlayer buyer, KatheryneMenu menu, ShopBook book, Object stock,
                         int slot, long revision, ItemStack item, Item currency, int price, int cores) {
        Object currentStock() {
            // Reading a row would itself advance stock, masking a missed broadcast.
            return ((PerfectGemStock) (Object) book).cir$stockIdentity(buyer, STORE);
        }

        void click() {
            menu.handleAction(buyer, 5, slot, revision, GEAR);
        }

        void verifyInventory(GameTestHelper h, int purchases) {
            var inv = buyer.getInventory();
            h.assertTrue(inv.countItem(currency) == 128 - purchases * price
                    && inv.countItem(Items.HEAVY_CORE) == 2 - purchases * cores
                    && book.tradeCount(buyer) == purchases
                    && inv.items.stream().filter(s -> ItemStack.matches(s, item)).count() == purchases,
                "Incorrect charge, gear or trade count for " + buyer.getScoreboardName());
        }

        void verifyRefresh(GameTestHelper h) {
            h.assertTrue(currentStock() != null && currentStock() != stock, "Menu did not roll new stock");
            var shop = ShopDefinitions.get(STORE);
            var fresh = book.row(buyer, shop, shop.offer(GEAR));
            h.assertTrue(fresh.remaining() == 1 && fresh.outputs().size() == 1
                    && !ItemStack.matches(item, fresh.outputs().getFirst().icon()),
                "Purchase used the new day's allowance or retained yesterday's item");
        }
    }

    private static Visit open(GameTestHelper h, ServerLevel world, String name, Item gear, Field frame)
            throws Exception {
        var player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), name));
        var npc = (KatheryneEntity) BuiltInRegistries.ENTITY_TYPE
            .get(ResourceLocation.parse("teyvatdelight:katheryne")).create(world);
        npc.setPos(player.position());
        var shop = ShopDefinitions.get(STORE);
        var book = KatheryneData.get(player.server).stores;
        var item = new ItemStack(gear);
        item.set(DataComponents.CUSTOM_NAME, Component.literal("Previous stock " + name));
        item.enchant(world.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
            .getHolderOrThrow(Enchantments.UNBREAKING), 2);
        SocketHelper.setSockets(item, 4);
        book.importDaily(player.getUUID(), ShopDefinitions.cycle(player.server, shop),
            Map.of(GEAR, new KatheryneData.DailyOffer(List.of(item.copy()), false)));

        // Leave enough currency to detect a duplicate debit even on the most expensive new roll.
        var gem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        var inv = player.getInventory();
        inv.setItem(0, new ItemStack(gem, 64));
        inv.setItem(1, new ItemStack(gem, 64));
        inv.setItem(2, new ItemStack(Items.HEAVY_CORE, 2));
        var menu = new KatheryneMenu(1, inv, player, npc);
        player.containerMenu = menu;
        menu.sendSnapshot();
        menu.handleAction(player, 6, 0, frame.getLong(menu), STORE);
        var offer = shop.offer(GEAR);
        int index = ShopDefinitions.visibleOffers(player, shop).indexOf(offer);
        var row = book.row(player, shop, offer);
        var stock = ((PerfectGemStock) (Object) book).cir$stockIdentity(player, STORE);
        boolean mace = gear == Items.MACE;
        h.assertTrue(stock != null && index >= 0 && row.remaining() == 1
                && ItemStack.matches(item, row.outputs().getFirst().icon())
                && row.prices().size() == (mace ? 2 : 1) && row.prices().getFirst().icon().is(gem)
                && row.prices().getFirst().count() == (mace ? 64 : 24)
                && (!mace || row.prices().getLast().icon().is(Items.HEAVY_CORE)
                    && row.prices().getLast().count() == 1),
            "Unexpected turnover fixture for " + name);
        return new Visit(player, menu, book, stock, index, frame.getLong(menu), item,
            gem, row.prices().getFirst().count(), mace ? 1 : 0);
    }

    // Call last: this test owns completion after the next real server tick.
    static void run(GameTestHelper h) throws Exception {
        var world = h.getLevel().getServer().overworld();
        var frame = KatheryneMenu.class.getDeclaredField("frame");
        frame.setAccessible(true);
        long original = world.getDayTime();
        int reset = ShopDefinitions.refreshTime(ShopDefinitions.get(STORE));
        long boundary = (Math.floorDiv(original - reset, 24_000L) + 1) * 24_000L + reset;
        boolean scheduled = false;
        try {
            world.setDayTime(boundary - 1);
            var after = open(h, world, "after-broadcast", Items.MACE, frame);
            var before = open(h, world, "before-broadcast", Items.DIAMOND_SWORD, frame);
            var idle = open(h, world, "no-click", Items.DIAMOND_SWORD, frame);
            world.setDayTime(boundary);
            int tick = world.getServer().getTickCount();

            after.menu.broadcastChanges();
            idle.menu.broadcastChanges();
            h.assertTrue(after.currentStock() == after.stock && idle.currentStock() == idle.stock
                    && frame.getLong(after.menu) == after.revision && frame.getLong(idle.menu) == idle.revision,
                "Broadcast replaced the open offer before the end of the turnover tick");
            after.click();
            before.click();
            before.menu.broadcastChanges();
            for (var visit : List.of(after, before)) {
                visit.verifyInventory(h, 1);
                visit.verifyRefresh(h);
                visit.click();
                visit.verifyInventory(h, 1);
                visit.verifyRefresh(h);
                visit.buyer.containerMenu = visit.buyer.inventoryMenu;
            }

            h.runAfterDelay(1, () -> {
                try {
                    h.assertTrue(world.getServer().getTickCount() == tick + 1, "Expected next server tick");
                    idle.menu.broadcastChanges();
                    idle.verifyRefresh(h);
                    idle.click();
                    idle.verifyInventory(h, 0);
                    idle.verifyRefresh(h);
                } finally {
                    idle.buyer.containerMenu = idle.buyer.inventoryMenu;
                    world.setDayTime(original);
                }
                System.out.println("[CIR test] Shop turnover, both click orders, exact old prices, replay and next-tick restock passed");
                h.succeed();
            });
            scheduled = true;
        } finally {
            if (!scheduled) world.setDayTime(original);
        }
    }
}
