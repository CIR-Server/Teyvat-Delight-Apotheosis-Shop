package cir.test;

import cir.dailyshop.RegionalShop;
import cir.dailyshop.RegionalShop.Region;
import com.guoche.teyvatdelight.entity.katheryne.ShopBook;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.common.util.FakePlayer;

final class RegionalShopTests {
    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    static void run(ServerLevel level) {
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        check(RegionalShop.climate(0.149F) == Region.COLD && RegionalShop.climate(0.15F) == Region.TEMPERATE
            && RegionalShop.climate(0.999F) == Region.TEMPERATE && RegionalShop.climate(1F) == Region.HOT,
            "Climate boundaries changed");
        check(RegionalShop.region(biomes.getHolderOrThrow(Biomes.FROZEN_PEAKS)) == Region.HIGHLANDS
            && RegionalShop.region(biomes.getHolderOrThrow(Biomes.SAVANNA_PLATEAU)) == Region.HIGHLANDS,
            "Mountains and plateaus should take precedence over temperature");
        var regular = ShopDefinitions.get("shop");
        var daily = ShopDefinitions.get("daily_shop");
        var buyer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "region-buyer"));
        var book = new ShopBook(() -> {});
        var mora = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:mora"));
        for (var region : Region.values()) {
            var shop = region.appendTo(regular);
            int n = regular.offers().size();
            check(region.appendTo(daily) == daily && shop.offers().size() == n + 4
                && shop.offers().subList(0, n).equals(regular.offers()), "Regional offers replaced existing stock");
            var title = shop.offers().get(n);
            check(title.id().equals(RegionalShop.HEADER) && title.name().equals(RegionalShop.TITLE)
                && title.limit() == 0 && !region.sells(title)
                && book.buy(buyer, shop, title).endsWith("stale"), "Purchasable regional heading");
            int[] expected = switch (region) {
                case COLD -> new int[]{16, 1, 10, 4, 3, 10, 2, 2, 10};
                case TEMPERATE -> new int[]{2, 2, 10, 2, 1, 10, 2, 2, 10};
                case HOT -> new int[]{16, 1, 10, 8, 2, 10, 2, 1, 10};
                case HIGHLANDS -> new int[]{16, 2, 10, 1, 5, 1, 1, 2, 2};
            };
            for (int i = 0; i < 3; i++) {
                var product = shop.offers().get(n + 1 + i);
                var row = book.row(buyer, shop, product);
                var result = row.outputs().getFirst();
                check(region.sells(product) && result.count() == expected[i * 3]
                    && row.prices().size() == 1 && row.prices().getFirst().icon().is(mora)
                    && row.prices().getFirst().count() == expected[i * 3 + 1]
                    && row.remaining() == expected[i * 3 + 2], "Wrong quantity, price or limit for " + product.id());
                check(book.buy(buyer, shop, product).endsWith("stale"), "Bought outside a regional menu");
                if (region == Region.HOT && i == 1) {
                    check(product.goods().pool().stream().distinct().count() == 16
                        && BuiltInRegistries.ITEM.getKey(result.icon().getItem()).getPath().endsWith("_glazed_terracotta"),
                        "Invalid glazed terracotta pool");
                }
                if (region == Region.HIGHLANDS && i == 1)
                    check(result.icon().is(Items.GOAT_HORN) && result.icon().has(DataComponents.INSTRUMENT),
                        "Goat horn missing its sound");
                if (!product.goods().fixed()) {
                    var copy = new ShopBook(() -> {});
                    copy.load(book.save(level.registryAccess()), level.registryAccess());
                    check(ItemStack.matches(result.icon(), copy.row(buyer, shop, product).outputs().getFirst().icon()),
                        "Regional roll changed on reload");
                }
            }
        }
        System.out.println("[CIR test] Four regions, title, stock, prices, reload and invalid purchase checks passed");
    }
}
