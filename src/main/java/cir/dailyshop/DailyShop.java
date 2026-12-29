package cir.dailyshop;

import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.loot.LootController;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.tiers.GenContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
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

@Mod("teyvat_shop")
public final class DailyShop {
    private static final Logger LOG = LoggerFactory.getLogger("CIR Daily Shop");
    private static final ResourceLocation MACE = ResourceLocation.withDefaultNamespace("mace");
    static final ResourceLocation GLASS_SWORD = ResourceLocation.parse("twilightforest:glass_sword");
    static final ResourceLocation MYTHIC = ResourceLocation.parse("apotheosis:mythic");
    private static final TagKey<Item> GEAR = TagKey.create(Registries.ITEM, ResourceLocation.parse("cir_daily_shop:mythic_gear"));
    private static final Set<String> GEAR_MODS = Set.of("minecraft", "deeperdarker", "twilightforest", "farmersdelight", "apothic_compats");
    private static final List<String> PARTS = List.of("helmet", "chestplate", "leggings", "boots", "sword", "axe", "pickaxe", "shovel");
    private static final List<ResourceLocation> NETHERITE = PARTS.stream()
        .map(part -> ResourceLocation.withDefaultNamespace("netherite_" + part)).toList();
    private static final List<ResourceLocation> WARDEN = PARTS.stream()
        .map(part -> ResourceLocation.parse("deeperdarker:warden_" + part)).toList();
    private static boolean premium(ResourceLocation id) {
        return NETHERITE.contains(id) || WARDEN.contains(id);
    }

    private static final TagKey<Item> DIAMONDS = TagKey.create(Registries.ITEM, ResourceLocation.parse("cir_daily_shop:diamond_gear"));
    private static final List<ResourceLocation> DIAMOND_RARITIES = List.of(
        ResourceLocation.parse("apotheosis:common"), ResourceLocation.parse("apotheosis:uncommon"),
        ResourceLocation.parse("apotheosis:rare"), ResourceLocation.parse("apotheosis:epic"));

    public DailyShop(IEventBus bus) {
        WeeklyStats.register(bus);
        BlackGoldCard.register(bus);
        bus.addListener(ScoutTracking::register);
        bus.addListener(CompassScan::register);
    }

    public static boolean manages(String id) {
        return id.equals("cir_apotheosis_gem") || id.equals("cir_mythic_gear")
            || id.equals("cir_diamond_gear") || id.equals("cir_certus_or_reinforced")
            || id.equals(ShopDefaults.RARITY_OFFER);
    }

    public static List<ItemStack> finish(List<ItemStack> rolled, ServerPlayer player, String id) {
        if (!manages(id)) return rolled;
        try {
            if (rolled.size() != 1 || rolled.getFirst().isEmpty()) {
                throw new IllegalStateException("Expected one daily product");
            }
            ItemStack base = rolled.getFirst();
            return List.of(switch (id) {
                case "cir_apotheosis_gem" -> gem(player.getRandom());
                case "cir_mythic_gear" -> mythicGear(base, player, player.getRandom());
                case "cir_diamond_gear" -> gear(player, base,
                    DIAMOND_RARITIES.get(player.getRandom().nextInt(DIAMOND_RARITIES.size())), DIAMONDS, false);
                case ShopDefaults.RARITY_OFFER -> {
                    if (ShopDefaults.rarityMaterial(BuiltInRegistries.ITEM.getKey(base.getItem()).toString()) == null)
                        throw new IllegalStateException("Unexpected Apotheosis rarity material");
                    yield base.copyWithCount(ShopDefaults.RARITY_BATCH);
                }
                default -> material(base);
            });
        } catch (RuntimeException problem) {
            // ShopBook rejects empty products before taking any currency.
            LOG.error("Could not generate daily offer {}", id, problem);
            return List.of();
        }
    }

    private static ItemStack gem(RandomSource random) {
        // Choose purity before the type. A minimum-purity restriction must not skew the 49/49/2 split.
        int roll = random.nextInt(100);
        Purity purity = roll < 49 ? Purity.NORMAL : roll < 98 ? Purity.FLAWLESS : Purity.PERFECT;
        List<Gem> pool = new ArrayList<>();
        for (Gem gem : GemRegistry.INSTANCE.getValues()) {
            Purity min = gem.getMinPurity();
            if (!purity.isAtLeast(min)) continue;
            pool.add(gem);
            if (min != Purity.CRACKED) pool.add(gem);
        }
        if (pool.isEmpty()) throw new IllegalStateException("No eligible Apotheosis gem types");
        Gem gem = pool.get(random.nextInt(pool.size()));
        return gem.toStack(purity);
    }

    static boolean resonarium(ResourceLocation id) {
        return "deeperdarker".equals(id.getNamespace()) && id.getPath().startsWith("resonarium_");
    }

    // The gear tag also supplies invader weapons. Restrict shop rolls and saved offers only.
    public static boolean restrictedGear(ResourceLocation id) {
        String path = id.getPath();
        return resonarium(id) || GLASS_SWORD.equals(id) || path.contains("creative") || path.contains("command");
    }

    private static boolean allowed(ItemStack base) {
        Item item = base.getItem();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (restrictedGear(id)) return false;
        // Older packs already include Warden equipment in the ordinary Mythic tag.
        if (MACE.equals(id) || !GEAR_MODS.contains(id.getNamespace()) || premium(id) || id.getPath().contains("netherite")) return false;
        if ("twilightforest".equals(id.getNamespace()) && id.getPath().startsWith("travellers_")) return false;
        if (item instanceof TieredItem tool && tool.getTier() == Tiers.NETHERITE) return false;
        if (item instanceof ArmorItem armor && armor.getMaterial().is(ArmorMaterials.NETHERITE)) return false;
        return !LootCategory.forItem(base).isNone();
    }

    private static ItemStack mythicGear(ItemStack base, ServerPlayer player, RandomSource random) {
        // One draw across all stock. A retry never rolls another price tier.
        // Out of 200 slots: 4 maces, 15 Netherite, 5 Warden, 60 ordinary four-socket and 116 standard.
        int band = random.nextInt(200);
        if (band < 4) {
            ItemStack mace = MythicMace.roll(player);
            if (!mace.isEmpty()) return mace;
            // A pack may remove a required mace affix. Never sell an incomplete special.
            band = 199;
        }
        boolean four = band < 84;
        ItemStack result = null;
        if (band < 24) {
            List<ItemStack> candidates = new ArrayList<>();
            // A missing optional set falls back to ordinary four-socket gear within this roll.
            for (ResourceLocation id : band < 19 ? NETHERITE : WARDEN) {
                BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new)
                    .filter(stack -> !LootCategory.forItem(stack).isNone()).ifPresent(candidates::add);
            }
            LootRarity rarity = RarityRegistry.INSTANCE.getValue(MYTHIC);
            if (rarity == null) throw new IllegalStateException("Missing Mythic rarity");
            while (result == null && !candidates.isEmpty()) {
                result = generate(candidates.remove(random.nextInt(candidates.size())), player, rarity, MYTHIC, true);
            }
        }
        if (result == null) result = gear(player, base, MYTHIC, GEAR, true);

        // Apotheosis can roll four sockets itself. Keep its 1–3 results in the ordinary tier.
        int count = SocketHelper.getSockets(result);
        int target = four ? 4 : (count >= 1 && count <= 3 ? count : 1 + random.nextInt(3));
        if (count != target) SocketHelper.setSockets(result, target);
        if (SocketHelper.getSockets(result) != target) throw new IllegalStateException("Incompatible socket override");
        return result;
    }

    private static ItemStack gear(ServerPlayer player, ItemStack base, ResourceLocation tier, TagKey<Item> pool, boolean enchant) {
        LootRarity rarity = RarityRegistry.INSTANCE.getValue(tier);
        if (rarity == null) throw new IllegalStateException("Missing loot rarity " + tier);
        for (int attempt = 0; attempt < 16; attempt++) {
            if (attempt > 0) {
                base = new ItemStack(BuiltInRegistries.ITEM.getTag(pool).orElseThrow().getRandomElement(player.getRandom())
                    .orElseThrow().value());
            }
            if (!base.is(pool) || !allowed(base)) continue;
            ItemStack result = generate(base, player, rarity, tier, enchant);
            if (result != null) return result;
        }
        throw new IllegalStateException("No valid affix gear after sixteen attempts");
    }

    private static ItemStack generate(ItemStack base, ServerPlayer player, LootRarity rarity, ResourceLocation tier, boolean enchant) {
        ItemStack stack = base.copyWithCount(1);
        if (enchant) {
            stack = ShopEnchanting.enchant(stack, player);
            if (stack.isEmpty() || stack.getItem() != base.getItem()) return null;
        }
        ItemStack result = LootController.createLootItem(stack, rarity, GenContext.forPlayer(player));
        if (!AffixHelper.hasAffixes(result) || !tier.equals(AffixHelper.getRarity(result).getId())) return null;
        return !enchant || ShopEnchanting.finish(result) ? result : null;
    }

    public static int mythicPrice(ItemStack stack) {
        if (MACE.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return 64;
        if (SocketHelper.getSockets(stack) != 4) return 16;
        return premium(BuiltInRegistries.ITEM.getKey(stack.getItem())) ? 48 : 24;
    }

    private static ItemStack material(ItemStack base) {
        int count = switch (BuiltInRegistries.ITEM.getKey(base.getItem()).toString()) {
            case ShopDefaults.CERTUS -> 1;
            case ShopDefaults.REINFORCED, ShopDefaults.DEGENERATION -> 16;
            case ShopDefaults.GHAST_TEAR, ShopDefaults.DEBRIS_DUST, ShopDefaults.NETHERITE_SCRAP -> 8;
            default -> throw new IllegalStateException("Unexpected CIR daily material");
        };
        return base.copyWithCount(count);
    }
}
