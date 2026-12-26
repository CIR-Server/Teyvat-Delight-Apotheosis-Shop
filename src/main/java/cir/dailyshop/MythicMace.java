package cir.dailyshop;

import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.Affix;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.affix.AffixRegistry;
import dev.shadowsoffire.apotheosis.affix.AffixType;
import dev.shadowsoffire.apotheosis.affix.ItemAffixes;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.loot.LootController;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.tiers.GenContext;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class MythicMace {
    private static final ResourceLocation MYTHIC = ResourceLocation.parse("apotheosis:mythic");
    private static final List<ResourceLocation> REQUIRED = List.of(
        ResourceLocation.parse("apotheosis:melee/attribute/intricate"),
        ResourceLocation.parse("apotheosis:melee/attribute/lacerating"),
        ResourceLocation.parse("apotheosis:melee/attribute/lengthy"));

    private MythicMace() {}

    public static ItemStack roll(ServerPlayer player) {
        LootRarity rarity = RarityRegistry.INSTANCE.getValue(MYTHIC);
        if (rarity == null) return ItemStack.EMPTY;
        ItemStack enchanted = ShopEnchanting.enchant(new ItemStack(Items.MACE), player);
        if (!enchanted.is(Items.MACE)) return ItemStack.EMPTY;
        LootCategory category = LootCategory.forItem(enchanted);
        if (category.isNone()) return ItemStack.EMPTY;
        GenContext context = GenContext.forPlayer(player);
        // A retry for an incomplete affix roll never rerolls the enchantments.
        for (int attempt = 0; attempt < 4; attempt++) {
            ItemStack result = LootController.createLootItem(enchanted.copy(), category, rarity, context);
            if (!result.is(Items.MACE) || !MYTHIC.equals(AffixHelper.getRarity(result).getId())) continue;
            if (!ensureStats(result, category, rarity, player.getRandom())) continue;
            SocketHelper.setSockets(result, 4);
            if (ShopEnchanting.finish(result) && SocketHelper.getSockets(result) == 4) return result;
        }
        return ItemStack.EMPTY;
    }

    private static boolean ensureStats(ItemStack stack, LootCategory category, LootRarity rarity, RandomSource random) {
        ItemAffixes rolled = stack.getOrDefault(Apoth.Components.AFFIXES, ItemAffixes.EMPTY);
        List<DynamicHolder<Affix>> missing = new ArrayList<>();
        for (ResourceLocation id : REQUIRED) {
            var holder = AffixRegistry.INSTANCE.holder(id);
            if (!holder.isBound() || !holder.get().canApplyTo(stack, category, rarity)) return false;
            if (!rolled.keySet().contains(holder)) missing.add(holder);
        }
        if (missing.isEmpty()) return true;

        // Spend existing stat slots only. Keep the remaining stats, effects and abilities from the loot roll.
        List<DynamicHolder<Affix>> available = new ArrayList<>();
        for (var holder : rolled.keySet()) {
            if (holder.isBound() && holder.get().definition().type() == AffixType.STAT && !REQUIRED.contains(holder.getId())) {
                available.add(holder);
            }
        }
        if (available.size() < missing.size()) return false;
        var builder = rolled.toBuilder();
        for (var holder : missing) {
            builder.remove(available.remove(random.nextInt(available.size())));
            // Apotheosis maps each normalized level through the affix's Mythic value table.
            builder.put(holder, random.nextFloat());
        }
        ItemAffixes finalRoll = builder.build();
        AffixHelper.setAffixes(stack, finalRoll);

        // The original generated name may still describe a removed stat.
        var names = new ArrayList<>(finalRoll.keySet());
        var prefix = names.remove(random.nextInt(names.size())).get().getName(true);
        var suffix = names.get(random.nextInt(names.size())).get().getName(false);
        AffixHelper.setName(stack, Component.translatable("misc.apotheosis.affix_name.three", prefix, "", suffix)
            .withStyle(Style.EMPTY.withColor(rarity.color()).withItalic(false)));
        return true;
    }
}
