package cir.test;

import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.ShopBook;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.common.util.FakePlayer;

final class ShopRefreshTests {
    private static void check(boolean ok, String why) {
        if (!ok) throw new IllegalStateException(why);
    }

    private static ShopBook reload(ServerLevel world, ShopBook book) {
        var copy = new ShopBook(() -> {});
        copy.load(book.save(world.registryAccess()), world.registryAccess());
        return copy;
    }

    private static ItemStack buy(ShopBook book, FakePlayer buyer, ShopDefinitions.Shop shop) {
        var offer = shop.offer("cir_mythic_gear");
        var row = book.row(buyer, shop, offer);
        check(row.remaining() == 1 && row.outputs().size() == 1, "Expected one available Mythic item");
        var preview = row.outputs().getFirst().icon().copy();
        var inventory = buyer.getInventory();
        inventory.clearContent();
        for (var price : row.prices()) inventory.add(price.icon().copyWithCount(price.count()));
        check(book.buy(buyer, shop, offer).isEmpty()
                && inventory.items.stream().anyMatch(item -> ItemStack.matches(item, preview)),
            "Could not buy the previewed daily gear");
        check(book.remaining(buyer, shop, offer) == 0 && book.buy(buyer, shop, offer).endsWith("sold_out"),
            "Daily gear could be bought twice");
        return preview;
    }

    private static void sold(ShopBook book, FakePlayer buyer, ShopDefinitions.Shop shop, ItemStack expected) {
        var row = book.row(buyer, shop, shop.offer("cir_mythic_gear"));
        check(row.remaining() == 0 && ItemStack.matches(row.outputs().getFirst().icon(), expected),
            "Unexpected restock or reroll within a single period");
    }

    static void run(ServerLevel level) throws Exception {
        var world = level.getServer().overworld();
        var server = world.getServer();
        var shop = ShopDefinitions.get("daily_shop");
        var offer = shop.offer("cir_mythic_gear");
        check(ShopDefinitions.refreshTime(shop) == 22_000 && offer.limit() == 1, "Unexpected daily shop settings");
        var permanent = new ShopDefinitions.Shop(shop.id(), shop.title(), -2, shop.offers());
        var profile = new GameProfile(UUID.randomUUID(), "shop-clock");
        var buyer = new FakePlayer(world, profile);
        buyer.getRandom().setSeed(634734L);
        long original = world.getDayTime();
        try {
            world.setDayTime(3 * 24_000L + 1_000);
            long first = ShopDefinitions.cycle(server, shop);
            // A known legacy product distinguishes an actual reroll from only clearing Bought.
            var old = new ItemStack(Items.DIAMOND_SWORD);
            old.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.UNBREAKING), 2);
            old.set(DataComponents.CUSTOM_NAME, Component.literal("Previous stock"));
            var imported = Map.of(offer.id(), new KatheryneData.DailyOffer(List.of(old), false));
            var book = new ShopBook(() -> {});
            book.importDaily(profile.getId(), first, imported);
            check(ItemStack.matches(buy(book, buyer, shop), old), "Lost imported stock before reset");
            var fixed = new ShopBook(() -> {});
            fixed.importDaily(profile.getId(), ShopDefinitions.cycle(server, permanent), imported);
            buy(fixed, buyer, permanent);

            world.setDayTime(1_000);
            check(ShopDefinitions.cycle(server, shop) == first && ShopDefinitions.seconds(server, shop) == 1_050,
                "Setting time to day granted another purchase or broke the clock");
            sold(book, buyer, shop, old);
            book = reload(world, book);
            world.setDayTime(21_999);
            check(ShopDefinitions.cycle(server, shop) == first && ShopDefinitions.seconds(server, shop) == 1,
                "Refresh started before 04:00");
            sold(book, buyer, shop, old);
            world.setDayTime(22_000);
            check(ShopDefinitions.cycle(server, shop) == first + 1 && ShopDefinitions.seconds(server, shop) == 1_200,
                "Missing first refresh after /time set 1000");
            var next = book.row(buyer, shop, offer);
            var gear = next.outputs().getFirst().icon().copy();
            check(next.remaining() == 1 && AffixHelper.hasAffixes(gear) && !ItemStack.matches(gear, old),
                "Previous sold-out row survived 04:00");
            world.setDayTime(22_220);
            book = reload(world, book);
            check(ShopDefinitions.seconds(server, shop) == 1_189 && ItemStack.matches(buy(book, buyer, shop), gear),
                "Stock changed or remained unavailable at 19:49");
            book = reload(world, book);
            sold(book, buyer, shop, gear);
            world.setDayTime(46_000);
            check(book.remaining(buyer, shop, offer) == 1, "Stopped restocking on subsequent days");

            // Close the menu. Do not query any cycle or stock between the rewind and the next day.
            world.setDayTime(7 * 24_000L + 1_000);
            long last = ShopDefinitions.cycle(server, shop);
            buy(book, buyer, shop);
            var saved = book.save(world.registryAccess());
            world.setDayTime(1_000);
            world.setDayTime(22_220);
            var returning = new FakePlayer(world, profile);
            var loaded = new ShopBook(() -> {});
            loaded.load(saved, world.registryAccess());
            check(ShopDefinitions.cycle(server, shop) == last + 1 && loaded.remaining(returning, shop, offer) == 1,
                "A closed shop missed the first daily refresh after rollback");
            check(ShopDefinitions.cycle(server, permanent) == Long.MIN_VALUE
                    && ShopDefinitions.seconds(server, permanent) == -1, "Disabled shop clock changed");
            sold(reload(world, fixed), returning, permanent, old);
            System.out.println("[CIR test] Daily shop rollback, 21,999/22,000, 19:49, offline refresh, reload and -2 passed");
        } finally {
            world.setDayTime(original);
        }
    }
}
