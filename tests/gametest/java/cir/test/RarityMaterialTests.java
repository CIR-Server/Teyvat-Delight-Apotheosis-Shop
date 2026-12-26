package cir.test;

import cir.dailyshop.ShopDefaults;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.ShopBook;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;

final class RarityMaterialTests {
    static void run(ServerLevel level) {
        var shop = ShopDefinitions.get("daily_shop");
        var offer = shop.offer(ShopDefaults.RARITY_OFFER);
        if (offer == null || shop.offers().indexOf(offer) != 3 || offer.limit() != 2
                || offer.goods().drawCount() != 1 || offer.goods().count() != 8
                || !CommissionConfig.itemChoices(offer.goods().pool()).equals(List.of(
                    new CommissionConfig.Choice("apotheosis:luminous_crystal_shard", 45),
                    new CommissionConfig.Choice("apotheosis:arcane_sands", 35),
                    new CommissionConfig.Choice("apotheosis:godforged_pearl", 20))))
            throw new AssertionError("Unexpected rarity material slot, amount or weighted pool");
        verify(level, "luminous_crystal_shard", 6, 5);
        verify(level, "arcane_sands", 12, 10);
        verify(level, "godforged_pearl", 24, 20);
        System.out.println("[CIR test] Daily rarity materials, 45/35/20, both payments, reload and two eight-item batches");
    }

    private static void verify(ServerLevel level, String name, int gems, int mora) {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "rarity-buyer"));
        var neighbor = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "rarity-neighbor"));
        var inventory = player.getInventory();
        var shop = ShopDefinitions.get("daily_shop");
        var offer = shop.offer(ShopDefaults.RARITY_OFFER);
        var material = BuiltInRegistries.ITEM.get(ResourceLocation.parse("apotheosis:" + name));
        var gemItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        var moraItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:mora"));
        var stock = new ShopBook(() -> {});
        stock.importDaily(player.getUUID(), ShopDefinitions.cycle(player.server, shop),
            Map.of(offer.id(), new KatheryneData.DailyOffer(List.of(new ItemStack(material, 8)), false)));
        for (int batch = 0; batch < 2; batch++) {
            var row = stock.row(player, shop, offer);
            if (row.outputs().size() != 1 || !row.outputs().getFirst().icon().is(material)
                    || row.outputs().getFirst().count() != 8 || row.prices().size() != 2
                    || !row.prices().getFirst().icon().is(gemItem) || row.prices().getFirst().count() != gems
                    || !row.prices().getLast().icon().is(moraItem) || row.prices().getLast().count() != mora)
                throw new AssertionError("Incorrect preview for " + name);
            inventory.add(new ItemStack(gemItem, gems - batch));
            inventory.add(new ItemStack(moraItem, mora - 1 + batch));
            if (!stock.buy(player, shop, offer).endsWith("missing_payment")
                    || inventory.countItem(gemItem) != gems - batch || inventory.countItem(moraItem) != mora - 1 + batch
                    || stock.remaining(player, shop, offer) != 2 - batch)
                throw new AssertionError("Short payment consumed currency or stock for " + name);
            inventory.add(new ItemStack(batch == 0 ? moraItem : gemItem));
            if (!stock.buy(player, shop, offer).isEmpty() || inventory.countItem(gemItem) != 0
                    || inventory.countItem(moraItem) != 0 || inventory.countItem(material) != (batch + 1) * 8)
                throw new AssertionError("Wrong purchase for " + name);
            var restored = new ShopBook(() -> {});
            restored.load(stock.save(level.registryAccess()), level.registryAccess());
            stock = restored;
        }
        if (!stock.buy(player, shop, offer).endsWith("sold_out") || stock.remaining(neighbor, shop, offer) != 2)
            throw new AssertionError("Wrong personal limit for " + name);
    }
}
