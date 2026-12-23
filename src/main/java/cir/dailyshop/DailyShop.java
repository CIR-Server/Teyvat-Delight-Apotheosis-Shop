package cir.dailyshop;

import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.loot.LootController;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.tiers.GenContext;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod("cir_daily_shop")
public final class DailyShop {
    private static final Logger LOG = LoggerFactory.getLogger("CIR Daily Shop");
    private static final ResourceLocation MYTHIC = ResourceLocation.parse("apotheosis:mythic");
    private static final TagKey<Item> GEAR = TagKey.create(Registries.ITEM, ResourceLocation.parse("cir_daily_shop:mythic_gear"));

    private static final TagKey<Item> DIAMONDS = TagKey.create(Registries.ITEM, ResourceLocation.parse("cir_daily_shop:diamond_gear"));
    private static final List<ResourceLocation> DIAMOND_RARITIES = List.of(
        ResourceLocation.parse("apotheosis:common"), ResourceLocation.parse("apotheosis:uncommon"),
        ResourceLocation.parse("apotheosis:rare"), ResourceLocation.parse("apotheosis:epic"));

    public DailyShop(IEventBus bus) {
        WeeklyStats.register(bus);
    }

    public static List<ItemStack> finish(List<ItemStack> rolled, ServerPlayer player, String id) {
        if (!id.equals("cir_apotheosis_gem") && !id.equals("cir_mythic_gear")
                && !id.equals("cir_diamond_gear") && !id.equals("cir_certus_or_reinforced")) {
            return rolled;
        }
        try {
            if (rolled.size() != 1 || rolled.getFirst().isEmpty()) {
                throw new IllegalStateException("Expected one daily product");
            }
            ItemStack base = rolled.getFirst();
            return List.of(switch (id) {
                case "cir_apotheosis_gem" -> gem(player.getRandom());
                case "cir_mythic_gear" -> gear(player, base, MYTHIC, GEAR);
                case "cir_diamond_gear" -> gear(player, base,
                    DIAMOND_RARITIES.get(player.getRandom().nextInt(DIAMOND_RARITIES.size())), DIAMONDS);
                default -> material(base);
            });
        } catch (RuntimeException problem) {
            // ShopBook rejects empty products before taking any currency.
            LOG.error("Could not generate daily offer {}", id, problem);
            return List.of();
        }
    }

    private static ItemStack gem(RandomSource random) {
        // Only sell legal purities. Weight each eligible gem type, independently of its world drop rate.
        List<Gem> pool = new ArrayList<>();
        for (Gem gem : GemRegistry.INSTANCE.getValues()) {
            Purity min = gem.getMinPurity();
            if (!Purity.FLAWLESS.isAtLeast(min)) continue;
            pool.add(gem);
            if (min != Purity.CRACKED) pool.add(gem);
        }
        if (pool.isEmpty()) throw new IllegalStateException("No eligible Apotheosis gem types");
        Gem gem = pool.get(random.nextInt(pool.size()));
        boolean normal = Purity.NORMAL.isAtLeast(gem.getMinPurity()) && random.nextBoolean();
        return gem.toStack(normal ? Purity.NORMAL : Purity.FLAWLESS);
    }

    private static boolean allowed(ItemStack base) {
        Item item = base.getItem();
        if (BuiltInRegistries.ITEM.getKey(item).getPath().contains("netherite")) return false;
        if (item instanceof TieredItem tool && tool.getTier() == Tiers.NETHERITE) return false;
        if (item instanceof ArmorItem armor && armor.getMaterial().is(ArmorMaterials.NETHERITE)) return false;
        return !LootCategory.forItem(base).isNone();
    }

    private static ItemStack gear(ServerPlayer player, ItemStack base, ResourceLocation tier, TagKey<Item> pool) {
        LootRarity rarity = RarityRegistry.INSTANCE.getValue(tier);
        if (rarity == null) throw new IllegalStateException("Missing loot rarity " + tier);
        GenContext context = GenContext.forPlayer(player);
        // Reroll from the same tag if another datapack invalidates a category or affix pool.
        for (int attempt = 0; attempt < 8; attempt++) {
            if (attempt > 0) {
                base = new ItemStack(BuiltInRegistries.ITEM.getTag(pool).orElseThrow().getRandomElement(player.getRandom())
                    .orElseThrow().value());
            }
            if (!base.is(pool) || !allowed(base)) continue;
            ItemStack result = LootController.createLootItem(base.copyWithCount(1), rarity, context);
            if (AffixHelper.hasAffixes(result) && tier.equals(AffixHelper.getRarity(result).getId())) {
                return result;
            }
        }
        throw new IllegalStateException("No valid affix gear after eight attempts");
    }

    private static ItemStack material(ItemStack base) {
        int count = switch (BuiltInRegistries.ITEM.getKey(base.getItem()).toString()) {
            case ShopDefaults.CERTUS -> 1;
            case ShopDefaults.REINFORCED -> 16;
            default -> throw new IllegalStateException("Unexpected CIR daily material");
        };
        return base.copyWithCount(count);
    }
}
