package cir.dailyshop.api;

import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Additional component checks for named Katheryne item goals, after the normal ID check. */
public final class CommissionItems {
    private CommissionItems() {}

    public static boolean matches(String objective, ItemStack stack) {
        if ("commission.cir_daily_shop.enchanting.book".equals(objective)) return isSingleVanillaBook(stack);
        return true;
    }

    // A data pack can register new enchantments under minecraft, so check the 1.21.1 keys.
    private static final Set<ResourceKey<Enchantment>> VANILLA = Set.of(
        Enchantments.PROTECTION, Enchantments.FIRE_PROTECTION, Enchantments.FEATHER_FALLING,
        Enchantments.BLAST_PROTECTION, Enchantments.PROJECTILE_PROTECTION, Enchantments.RESPIRATION,
        Enchantments.AQUA_AFFINITY, Enchantments.THORNS, Enchantments.DEPTH_STRIDER,
        Enchantments.FROST_WALKER, Enchantments.BINDING_CURSE, Enchantments.SOUL_SPEED,
        Enchantments.SWIFT_SNEAK, Enchantments.SHARPNESS, Enchantments.SMITE,
        Enchantments.BANE_OF_ARTHROPODS, Enchantments.KNOCKBACK, Enchantments.FIRE_ASPECT,
        Enchantments.LOOTING, Enchantments.SWEEPING_EDGE, Enchantments.EFFICIENCY,
        Enchantments.SILK_TOUCH, Enchantments.UNBREAKING, Enchantments.FORTUNE,
        Enchantments.POWER, Enchantments.PUNCH, Enchantments.FLAME, Enchantments.INFINITY,
        Enchantments.LUCK_OF_THE_SEA, Enchantments.LURE, Enchantments.LOYALTY,
        Enchantments.IMPALING, Enchantments.RIPTIDE, Enchantments.CHANNELING,
        Enchantments.MULTISHOT, Enchantments.QUICK_CHARGE, Enchantments.PIERCING,
        Enchantments.DENSITY, Enchantments.BREACH, Enchantments.WIND_BURST,
        Enchantments.MENDING, Enchantments.VANISHING_CURSE
    );

    public static boolean isSingleVanillaBook(ItemStack stack) {
        if (!stack.is(Items.ENCHANTED_BOOK)
                || !stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty()) return false;
        var stored = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (stored.size() != 1) return false;
        var entry = stored.entrySet().iterator().next();
        return entry.getIntValue() > 0 && entry.getKey().unwrapKey().filter(VANILLA::contains).isPresent();
    }
}
