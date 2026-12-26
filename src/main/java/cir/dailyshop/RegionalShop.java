package cir.dailyshop;

import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneShopConfig.DailyEntry;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneShopConfig.RawStack;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions.Offer;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions.Shop;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.Tags;

/** Regional stock is attached to one open Katheryne menu, never to the global offer list. */
public final class RegionalShop {
    public static final String HEADER = "cir_region_header";
    public static final String TITLE = "gui.cir_daily_shop.regional.header";
    public static final String HORN = "cir_region_goat_horn";
    private static final String PREFIX = "cir_region_";
    private static final int LIMIT = 10;

    private RegionalShop() {}

    public interface Menu {
        boolean cir$allowsRegional(ServerPlayer player, Shop shop, Offer offer);
    }

    // The parent packet requires a nonempty output. The client draws a divider in this slot.
    private static final Offer HEADING = new Offer(HEADER, TITLE,
        new DailyEntry(HEADER, TITLE, true, List.of(new RawStack("minecraft:paper", 1)),
            List.of(), 1, 1, false, List.of()), 0);

    public enum Region {
        COLD(fixed("snow_block", 16, 1), fixed("blue_ice", 4, 3), fixed("campfire", 2, 2)),
        TEMPERATE(fixed("raw_iron", 2, 2), fixed("coal", 2, 1), fixed("raw_gold", 2, 2)),
        HOT(fixed("smooth_sandstone", 16, 1),
            random("glazed_terracotta", Arrays.stream(DyeColor.values())
                .map(color -> "minecraft:" + color.getName() + "_glazed_terracotta").toList(), 8, 2, LIMIT),
            fixed("dead_bush", 2, 1)),
        HIGHLANDS(fixed("emerald", 16, 2), random("goat_horn", List.of("minecraft:goat_horn"), 1, 5, 1),
            fixed("powder_snow_bucket", 1, 2, 2));

        private final List<Offer> products;

        Region(Offer... products) {
            this.products = List.of(products);
        }

        public boolean sells(Offer offer) {
            return products.contains(offer);
        }

        public Shop appendTo(Shop base) {
            if (!"shop".equals(base.id())) return base;
            var rows = new ArrayList<>(base.offers());
            rows.add(HEADING);
            rows.addAll(products);
            return new Shop(base.id(), base.title(), base.refreshTime(), rows, base.conditions(), base.lockedDisplay());
        }
    }

    public static boolean regional(Offer offer) {
        return offer.id().startsWith(PREFIX);
    }

    public static Region at(KatheryneEntity npc) {
        return region(npc.level().getBiome(npc.blockPosition()));
    }

    public static Region region(Holder<Biome> biome) {
        if (biome.is(Tags.Biomes.IS_MOUNTAIN) || biome.is(Tags.Biomes.IS_PLATEAU)) return Region.HIGHLANDS;
        return climate(biome.value().getBaseTemperature());
    }

    public static Region climate(float temperature) {
        if (temperature < 0.15F) return Region.COLD;
        return temperature >= 1.0F ? Region.HOT : Region.TEMPERATE;
    }

    private static Offer fixed(String item, int count, int price) {
        return fixed(item, count, price, LIMIT);
    }

    private static Offer fixed(String item, int count, int price, int limit) {
        String id = PREFIX + item;
        return new Offer(id, "", new DailyEntry(id, "", true,
            List.of(new RawStack("minecraft:" + item, count)), List.of(), 1, count, false,
            List.of(new RawStack("teyvatdelight:mora", price))), limit);
    }

    private static Offer random(String key, List<String> pool, int count, int price, int limit) {
        String id = PREFIX + key;
        return new Offer(id, "", new DailyEntry(id, "", false, List.of(), pool, 1, count, false,
            List.of(new RawStack("teyvatdelight:mora", price))), limit);
    }
}
