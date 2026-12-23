package cir.dailyshop;

import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apothic_enchanting.table.ApothEnchantmentHelper;
import dev.shadowsoffire.apothic_enchanting.table.EnchantmentTableStats;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.neoforged.fml.ModList;

final class ShopEnchanting {
    private ShopEnchanting() {}

    static ItemStack enchant(ItemStack stack, ServerPlayer player) {
        if (stack.getEnchantmentValue() <= 0) return ItemStack.EMPTY;
        var registry = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var random = player.getRandom();
        // Use one table roll on the final equipment type. No experience, lapis or player seed changes.
        List<EnchantmentInstance> choices = ModList.get().isLoaded("apothic_enchanting")
            ? ApothTable.roll(stack, registry, random)
            : EnchantmentHelper.selectEnchantment(random, stack, 30, registry.listElements()
                .filter(e -> e.is(EnchantmentTags.IN_ENCHANTING_TABLE) || e.is(EnchantmentTags.TREASURE))
                .filter(e -> !e.is(EnchantmentTags.CURSE)).map(e -> e));
        choices = choices.stream().filter(e -> !e.enchantment.is(EnchantmentTags.CURSE)).toList();
        if (choices.isEmpty()) return ItemStack.EMPTY;
        return stack.getItem().applyEnchantments(stack, choices);
    }

    static boolean valid(ItemStack result) {
        // Modded loot rules can insert components of their own. Sell empty sockets only.
        result.remove(Apoth.Components.SOCKETED_GEMS);
        var enchants = EnchantmentHelper.getEnchantmentsForCrafting(result).keySet();
        return !enchants.isEmpty() && enchants.stream().noneMatch(h -> h.is(EnchantmentTags.CURSE));
    }

    // Apotheosis can be installed on its own. Only load the table API when its mod is present.
    private static final class ApothTable {
        static List<EnchantmentInstance> roll(ItemStack stack, HolderLookup.RegistryLookup<Enchantment> registry,
                                               RandomSource random) {
            var curses = new HashSet<Holder<Enchantment>>();
            registry.get(EnchantmentTags.CURSE).ifPresent(tag -> tag.forEach(curses::add));
            // Full stable setup. 100% unstable quanta can drop to power 1 and leave a mace
            // with no eligible enchantments. Stable quanta still randomizes the roll (100–200).
            var table = new EnchantmentTableStats(100F, 100F, 100F, 1, curses, true, true);
            int level = ApothEnchantmentHelper.getEnchantmentCost(random, 2, table.tableEterna(), stack);
            return ApothEnchantmentHelper.selectEnchantment(random, stack, level, table, registry);
        }
    }
}
