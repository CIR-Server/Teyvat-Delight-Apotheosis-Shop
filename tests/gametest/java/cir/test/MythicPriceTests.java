package cir.test;

import cir.dailyshop.DailyShop;
import cir.dailyshop.ShopEnchanting;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.ShopBook;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.common.util.FakePlayer;

final class MythicPriceTests {
    static void run(ServerLevel level) {
        RarityMaterialTests.run(level);
        verify(level, Items.DIAMOND_SWORD, 3, 16);
        verify(level, Items.DIAMOND_CHESTPLATE, 4, 24);
        verify(level, Items.NETHERITE_HELMET, 4, 48);
        verify(level, Items.MACE, 4, 64);
        var warden = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("deeperdarker:warden_chestplate"));
        warden.ifPresent(item -> verify(level, item, 4, 48));
        verifyRestricted(level, new ItemStack(Items.COMMAND_BLOCK));
        BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("deeperdarker:resonarium_chestplate"))
            .ifPresent(item -> verifyRestricted(level, new ItemStack(item)));
        var wrong = new ItemStack(Items.DIAMOND_CHESTPLATE);
        wrong.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.LOYALTY), 3);
        verifyRestricted(level, wrong);
        BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("twilightforest:glass_sword"))
            .ifPresent(item -> verifyRestricted(level, new ItemStack(item)));
        System.out.println("[CIR test] Preview, reload, underpayment, exact deduction and sold-out 16/24/48/64+core, Warden=" + warden.isPresent());
    }

    private static void verifyRestricted(ServerLevel level, ItemStack forbidden) {
        var shop = ShopDefinitions.get("daily_shop");
        var gear = shop.offer("cir_mythic_gear");
        var gem = shop.offer("cir_apotheosis_gem");
        for (boolean bought : List.of(false, true)) {
            var buyer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "legacy-buyer"));
            var old = new ShopBook(() -> {});
            old.importDaily(buyer.getUUID(), ShopDefinitions.cycle(buyer.server, shop),
                Map.of(gear.id(), new KatheryneData.DailyOffer(List.of(forbidden.copy()), bought)));
            var previousGem = old.products(buyer, shop, gem).getFirst().icon().copy();
            var loaded = new ShopBook(() -> {});
            loaded.load(old.save(level.registryAccess()), level.registryAccess());
            var row = loaded.row(buyer, shop, gear);
            var replacement = row.outputs().getFirst().icon();
            if (replacement.isEmpty() || ItemStack.matches(replacement, forbidden) || !ShopEnchanting.valid(replacement)
                    || DailyShop.restrictedGear(BuiltInRegistries.ITEM.getKey(replacement.getItem()))
                    || row.remaining() != (bought ? 0 : 1))
                throw new AssertionError("Invalid replacement or lost purchase count for " + forbidden);
            var saved = new ShopBook(() -> {});
            saved.load(loaded.save(level.registryAccess()), level.registryAccess());
            if (!ItemStack.matches(replacement, saved.products(buyer, shop, gear).getFirst().icon())
                    || !ItemStack.matches(previousGem, saved.products(buyer, shop, gem).getFirst().icon())
                    || saved.remaining(buyer, shop, gear) != row.remaining())
                throw new AssertionError("Changed neighboring stock or rerolled gear after reload");
        }
    }

    private static void verify(ServerLevel level, Item item, int sockets, int cost) {
        var buyer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "price-buyer"));
        var shop = ShopDefinitions.get("daily_shop");
        var offer = shop.offer("cir_mythic_gear");
        var stock = new ShopBook(() -> {});
        boolean mace = item == Items.MACE;
        var stack = new ItemStack(item);
        stack.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.UNBREAKING), 2);
        SocketHelper.setSockets(stack, sockets);
        stock.importDaily(buyer.getUUID(), ShopDefinitions.cycle(buyer.server, shop),
            Map.of(offer.id(), new KatheryneData.DailyOffer(List.of(stack), false)));
        var currency = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        var restored = new ShopBook(() -> {});
        restored.load(stock.save(level.registryAccess()), level.registryAccess());
        var inventory = buyer.getInventory();
        for (var book : List.of(stock, restored)) {
            var row = book.row(buyer, shop, offer);
            if (row.prices().size() != (mace ? 2 : 1)
                    || (mace && (!row.prices().getLast().icon().is(Items.HEAVY_CORE) || row.prices().getLast().count() != 1))
                    || !row.prices().getFirst().icon().is(currency)
                    || row.prices().getFirst().count() != cost || !ItemStack.matches(stack, row.outputs().getFirst().icon()))
                throw new AssertionError("Wrong preview for " + item + " at " + cost);
            buyer.getRandom().setSeed(8L); // Non-premium gem for the independent price check.
            var gemPrices = book.row(buyer, shop, shop.offer("cir_apotheosis_gem")).prices();
            if (gemPrices.size() != 2 || gemPrices.getFirst().count() != 32)
                throw new AssertionError("Equipment price leaked to gem offer");
        }
        inventory.add(new ItemStack(currency, cost - 1));
        if (!restored.buy(buyer, shop, offer).endsWith("missing_payment")
                || inventory.countItem(currency) != cost - 1 || restored.remaining(buyer, shop, offer) != 1)
            throw new AssertionError("Underpayment changed stock or money at " + cost);
        inventory.add(new ItemStack(currency));
        if (mace) {
            if (!restored.buy(buyer, shop, offer).endsWith("missing_payment")
                    || inventory.countItem(currency) != 64 || restored.remaining(buyer, shop, offer) != 1)
                throw new AssertionError("No core must keep all 64 Primogems and the stock");
            inventory.add(new ItemStack(Items.HEAVY_CORE, 2));
        }
        if (!restored.buy(buyer, shop, offer).isEmpty() || inventory.countItem(currency) != 0
                || (mace && inventory.countItem(Items.HEAVY_CORE) != 1)
                || inventory.items.stream().noneMatch(actual -> ItemStack.matches(stack, actual))
                || !restored.buy(buyer, shop, offer).endsWith("sold_out"))
            throw new AssertionError("Incorrect final sale at " + cost);
    }
}
