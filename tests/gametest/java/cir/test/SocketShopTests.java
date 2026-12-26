package cir.test;

import cir.dailyshop.DailyShop;
import cir.dailyshop.ShopEnchanting;
import com.guoche.teyvatdelight.entity.katheryne.ShopBook;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cir_daily_test")
@PrefixGameTestTemplate(false)
public final class SocketShopTests {
    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    // Control only the shop tier and candidate choice. The table and affixes use real loot RNG.
    private static final class Roll extends LegacyRandomSource {
        final int band;
        final boolean last;
        int calls;

        Roll(int band, boolean last) {
            super(0L);
            this.band = band;
            this.last = last;
        }

        @Override public int nextInt(int bound) {
            if (calls++ == 0) {
                check(bound == 200, "Expected one 200-way equipment roll");
                return band;
            }
            if (band >= 4 && band < 24) return last ? bound - 1 : 0;
            check(bound == 3 && band >= 84, "Unexpected tier reroll");
            return 1;
        }
    }

    private static void checkEnchantmentRules(ServerPlayer player) {
        var registry = player.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
        chest.enchant(registry.getHolderOrThrow(Enchantments.PROTECTION), 4);
        var original = chest.copy();
        check(ShopEnchanting.valid(chest) && ItemStack.matches(chest, original), "Rejected or changed legal chestplate");
        for (String key : new String[]{"minecraft:swift_sneak", "minecraft:loyalty", "minecraft:binding_curse",
                "apothic_enchanting:miners_fervor", "apothic_enchanting:endless_quiver"}) {
            var holder = registry.getHolder(ResourceLocation.parse(key));
            if (holder.isEmpty() && key.startsWith("apothic_enchanting:")) continue;
            var wrong = chest.copy();
            wrong.enchant(holder.orElseThrow(), 1);
            check(!ShopEnchanting.valid(wrong), "Incompatible chestplate enchantment " + key);
        }
        // Both are main-hand weapons. Checking only the active slot would miss this case.
        var bow = new ItemStack(Items.BOW);
        bow.enchant(registry.getHolderOrThrow(Enchantments.POWER), 5);
        check(ShopEnchanting.valid(bow), "Legal bow enchantment rejected");
        bow.enchant(registry.getHolderOrThrow(Enchantments.LOYALTY), 3);
        check(!ShopEnchanting.valid(bow), "Bow accepted a trident enchantment");
        BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("deeperdarker:resonarium_chestplate"))
            .ifPresent(item -> {
                var chestplate = new ItemStack(item);
                chestplate.enchant(registry.getHolderOrThrow(Enchantments.LOYALTY), 3);
                check(!ShopEnchanting.valid(chestplate), "Permissive Resonarium hook bypassed the enchantment's own rules");
            });
        var leggings = new ItemStack(Items.DIAMOND_LEGGINGS);
        leggings.enchant(registry.getHolderOrThrow(Enchantments.SWIFT_SNEAK), 3);
        check(ShopEnchanting.valid(leggings), "Valid treasure enchantment on leggings was lost");
        var pick = new ItemStack(Items.DIAMOND_PICKAXE);
        var silk = registry.getHolderOrThrow(Enchantments.SILK_TOUCH);
        var fortune = registry.getHolderOrThrow(Enchantments.FORTUNE);
        pick.enchant(silk, 1);
        pick.enchant(fortune, 3);
        check(ShopEnchanting.valid(pick) == Enchantment.areCompatible(silk, fortune), "Exclusive set ignored");
    }

    private static boolean checkEquipment(ServerPlayer player, ItemStack stack) {
        check(ShopEnchanting.valid(stack), "Shop sold incompatible enchantments on " + stack);
        var enchants = EnchantmentHelper.getEnchantmentsForCrafting(stack).keySet();
        check(!enchants.isEmpty() && enchants.stream().noneMatch(h -> h.is(EnchantmentTags.CURSE)),
            "Expected a nonempty, curse-free enchantment roll");
        for (var enchantment : enchants) {
            check(enchantment.value().definition().supportedItems().contains(stack.getItemHolder())
                    && enchantment.value().matchingSlot(player.getEquipmentSlotForItem(stack)),
                "Bad item or equipment slot for " + enchantment + " on " + stack);
        }
        check(AffixHelper.hasAffixes(stack) && AffixHelper.getRarity(stack).getId().toString().equals("apotheosis:mythic"),
            "Missing Mythic affixes");
        check(SocketHelper.getGems(stack).size() == SocketHelper.getSockets(stack)
                && SocketHelper.getGems(stack).streamValidGems().findAny().isEmpty(), "Sockets already filled");
        return enchants.stream().anyMatch(h -> h.is(EnchantmentTags.TREASURE));
    }

    private static void checkOdds(ServerPlayer player) throws Exception {
        var generate = DailyShop.class.getDeclaredMethod("mythicGear", ItemStack.class, ServerPlayer.class, RandomSource.class);
        generate.setAccessible(true);
        boolean warden = BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse("deeperdarker:warden_helmet"));
        int treasure = 0;
        int seed = player.getEnchantmentSeed();
        int xp = player.totalExperience;
        for (int i = 0; i < 2; ++i) {
            for (int band = 0; band < 200; ++band) {
                var roll = new Roll(band, i % 2 == 1);
                ItemStack base = new ItemStack(i % 2 == 0 ? Items.DIAMOND_SWORD : Items.DIAMOND_CHESTPLATE);
                var result = (ItemStack) generate.invoke(null, base, player, roll);
                check(!base.isEnchanted() && !AffixHelper.hasAffixes(base), "Modified the original item");
                if (checkEquipment(player, result)) treasure++;
                int count = SocketHelper.getSockets(result);
                check(band < 84 ? count == 4 : count >= 1 && count <= 3, "Incorrect socket band");
                int price = band < 4 ? 64 : band < 19 || (band < 24 && warden) ? 48 : band < 84 ? 24 : 16;
                check(DailyShop.mythicPrice(result) == price, "Incorrect price at band " + band);
                check(result.is(Items.MACE) == (band < 4), "Mace outside its 2% band");
                if (price == 48) {
                    String id = BuiltInRegistries.ITEM.getKey(result.getItem()).toString();
                    check(id.startsWith(band >= 19 ? "deeperdarker:warden_" : "minecraft:netherite_"),
                        "Unexpected premium item " + id);
                }
            }
        }
        check(seed == player.getEnchantmentSeed() && xp == player.totalExperience, "Shop changed player enchanting state");
        System.out.println("[CIR test] 400 real enchanted Mythic items, 58/30/7.5/2.5/2 bands, treasure=" + treasure + ", Warden=" + warden);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void mythicSockets(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "socket-buyer"));
        checkEnchantmentRules(player);
        var shop = ShopDefinitions.get("daily_shop");
        var offer = shop.offer("cir_mythic_gear");
        var book = new ShopBook(() -> {});
        var preview = book.products(player, shop, offer).getFirst().icon().copy();
        check(AffixHelper.hasAffixes(preview) &&
            AffixHelper.getRarity(preview).getId().toString().equals("apotheosis:mythic"), "Missing Mythic gear");
        checkEquipment(player, preview);
        checkOdds(player);
        check(ItemStack.matches(preview, book.products(player, shop, offer).getFirst().icon()), "Reopened stock changed");
        var restored = new ShopBook(() -> {});
        restored.load(book.save(level.registryAccess()), level.registryAccess());
        check(ItemStack.matches(preview, restored.products(player, shop, offer).getFirst().icon()), "Reloaded stock changed");
        var primogem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        player.getInventory().add(new ItemStack(primogem, DailyShop.mythicPrice(preview)));
        if (preview.is(Items.MACE)) player.getInventory().add(new ItemStack(Items.HEAVY_CORE));
        check(restored.buy(player, shop, offer).isEmpty() && restored.remaining(player, shop, offer) == 0 &&
            player.getInventory().items.stream().anyMatch(item -> ItemStack.matches(preview, item)),
            "Purchased gear did not match preview");
        System.out.println("[CIR test] Mythic sockets 2/5, Netherite 15/200, Warden 5/200, mace 1/50, 16/24/48/64+core, saved stock and purchase passed");
        helper.succeed();
    }
}
