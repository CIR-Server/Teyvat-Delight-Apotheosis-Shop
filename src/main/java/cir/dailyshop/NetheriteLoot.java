package cir.dailyshop;

import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.mobs.types.Elite;
import dev.shadowsoffire.apotheosis.mobs.types.Invader;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/** Only called for newly generated Apotheosis loot, never for shop generation or reforging. */
public final class NetheriteLoot {
    private NetheriteLoot() {}

    private static final Map<ResourceLocation, ResourceLocation> DIAMOND = Map.ofEntries(
        pair("helmet"), pair("chestplate"), pair("leggings"), pair("boots"), pair("sword"),
        pair("axe"), pair("pickaxe"), pair("shovel"), pair("hoe"),
        Map.entry(ResourceLocation.parse("farmersdelight:netherite_knife"),
                  ResourceLocation.parse("farmersdelight:diamond_knife")));

    private static Map.Entry<ResourceLocation, ResourceLocation> pair(String part) {
        return Map.entry(ResourceLocation.withDefaultNamespace("netherite_" + part),
            ResourceLocation.withDefaultNamespace("diamond_" + part));
    }

    public static ItemStack mobDrop(Mob mob, ItemStack stack) {
        if (stack.getOrDefault(Apoth.Components.FROM_CHEST, false)) return stack;
        if (!stack.getOrDefault(Apoth.Components.FROM_MOB, false)) {
            if (!stack.getOrDefault(Apoth.Components.FROM_BOSS, false)) return stack;
            var data = mob.getPersistentData();
            if (!data.getBoolean(Invader.BOSS_KEY) && !data.getBoolean(Elite.MINIBOSS_KEY)) return stack;
        }
        return adjust(stack, mob.getRandom());
    }

    public static ItemStack adjust(ItemStack stack, RandomSource random) {
        if (stack.isEmpty()) return stack;
        ResourceLocation id = DIAMOND.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (id == null || stack.getOrDefault(Apoth.Components.FROM_TRADER, false)
                || !AffixHelper.hasAffixes(stack)) return stack;
        var diamond = BuiltInRegistries.ITEM.getOptional(id);
        if (diamond.isEmpty() || !random.nextBoolean()) return stack;
        // Component patch only. Retain affixes, gems and enchantments but use diamond material defaults.
        ItemStack result = stack.transmuteCopy(diamond.get());
        if (result.isDamageableItem() && result.getDamageValue() >= result.getMaxDamage()) {
            result.setDamageValue(Math.max(0, result.getMaxDamage() - 1));
        }
        return result;
    }
}
