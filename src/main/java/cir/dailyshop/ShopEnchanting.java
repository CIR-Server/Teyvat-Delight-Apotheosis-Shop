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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.neoforged.fml.ModList;

public final class ShopEnchanting {
    private ShopEnchanting() {}

    static ItemStack enchant(ItemStack stack, ServerPlayer player) {
        if (!stack.isEnchantable() || stack.getEnchantmentValue() <= 0) return ItemStack.EMPTY;
        var registry = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var random = player.getRandom();
        var slot = slot(stack);
        // Use one table roll on the final equipment type. No experience, lapis or player seed changes.
        List<EnchantmentInstance> choices = ModList.get().isLoaded("apothic_enchanting")
            ? ApothTable.roll(stack, slot, registry, random)
            : EnchantmentHelper.selectEnchantment(random, stack, 30, registry.listElements()
                .filter(e -> e.is(EnchantmentTags.IN_ENCHANTING_TABLE) || e.is(EnchantmentTags.TREASURE))
                .filter(e -> allowed(stack, slot, e)).map(e -> e));
        if (choices.isEmpty()) return ItemStack.EMPTY;
        return stack.getItem().applyEnchantments(stack, choices);
    }

    private static EquipmentSlot slot(ItemStack stack) {
        EquipmentSlot override = stack.getEquipmentSlot();
        if (override != null) return override;
        Equipable equipable = Equipable.get(stack);
        return equipable == null ? EquipmentSlot.MAINHAND : equipable.getEquipmentSlot();
    }

    private static boolean allowed(ItemStack stack, EquipmentSlot slot, Holder<Enchantment> enchantment) {
        // A mod can implement supportsEnchantment as a blacklist. Require the enchantment's
        // own item set and active slot as well, even if the item accepts arbitrary books.
        return !enchantment.is(EnchantmentTags.CURSE) && enchantment.value().matchingSlot(slot)
            && stack.is(enchantment.value().definition().supportedItems()) && stack.supportsEnchantment(enchantment);
    }

    static boolean finish(ItemStack result) {
        // Strip prefilled gems only on freshly generated loot. Saved stock checks are read-only.
        result.remove(Apoth.Components.SOCKETED_GEMS);
        return valid(result);
    }

    public static boolean valid(ItemStack result) {
        var enchants = EnchantmentHelper.getEnchantmentsForCrafting(result).keySet();
        if (enchants.isEmpty()) return false;
        var slot = slot(result);
        for (var enchantment : enchants) {
            if (!allowed(result, slot, enchantment)) return false;
            for (var other : enchants) {
                if (other.equals(enchantment)) break;
                if (!Enchantment.areCompatible(enchantment, other)) return false;
            }
        }
        return true;
    }

    // Apotheosis can be installed on its own. Only load the table API when its mod is present.
    private static final class ApothTable {
        static List<EnchantmentInstance> roll(ItemStack stack, EquipmentSlot slot,
                                               HolderLookup.RegistryLookup<Enchantment> registry, RandomSource random) {
            // Filter before the weighted draw so unusable entries cannot consume Arcana picks.
            var excluded = new HashSet<Holder<Enchantment>>();
            registry.listElements().filter(h -> !allowed(stack, slot, h)).forEach(excluded::add);
            // Full stable setup. 100% unstable quanta can drop to power 1 and leave a mace
            // with no eligible enchantments. Stable quanta still randomizes the roll (100–200).
            var table = new EnchantmentTableStats(100F, 100F, 100F, 1, excluded, true, true);
            int level = ApothEnchantmentHelper.getEnchantmentCost(random, 2, table.tableEterna(), stack);
            return ApothEnchantmentHelper.selectEnchantment(random, stack, level, table, registry);
        }
    }
}
