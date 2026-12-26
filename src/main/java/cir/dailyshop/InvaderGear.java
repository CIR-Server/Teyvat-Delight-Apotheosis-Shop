package cir.dailyshop;

import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.enchantment.Enchantments;

/** Augment the rolled set before Apotheosis selects its guaranteed affix slot. */
public final class InvaderGear {
    private static final TagKey<Item> ARMOR = TagKey.create(Registries.ITEM, ResourceLocation.parse("cir_daily_shop:invader_armor"));
    private static final TagKey<Item> GEAR = TagKey.create(Registries.ITEM, ResourceLocation.parse("cir_daily_shop:mythic_gear"));
    private static final Set<String> TECH = Set.of("ae2", "advanced_ae", "ae2lt", "create", "create_jetpack",
        "create_things_and_misc", "aeronautics");
    private static final List<EquipmentSlot> SLOTS = List.of(
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private InvaderGear() {}

    private static boolean excluded(ResourceLocation id) {
        return DailyShop.resonarium(id) || TECH.contains(id.getNamespace()) ||
            (id.getNamespace().equals("twilightforest") && id.getPath().startsWith("travellers_"));
    }

    private static boolean netherite(ResourceLocation id) {
        return id.getNamespace().equals("minecraft") && id.getPath().startsWith("netherite_");
    }

    public static void equip(Mob mob, RandomSource random, LootRarity rarity) {
        // Only swap occupied slots. Don't turn banners, animal armor or empty slots into bonus drops.
        List<EquipmentSlot> eligible = new ArrayList<>(4);
        for (EquipmentSlot slot : SLOTS) {
            ItemStack old = mob.getItemBySlot(slot);
            if (!(old.getItem() instanceof ArmorItem armor) || armor.getEquipmentSlot() != slot) continue;
            var id = BuiltInRegistries.ITEM.getKey(armor);
            if (!old.is(ARMOR) || excluded(id)) {
                replaceArmor(mob, slot, random, true);
            } else if (!netherite(id) && !AffixHelper.hasAffixes(old)) {
                eligible.add(slot);
            }
        }
        if (!eligible.isEmpty()) replaceArmor(mob, eligible.get(random.nextInt(eligible.size())), random, false);
        boolean mythic = rarity != null && rarity == RarityRegistry.INSTANCE.getValue(DailyShop.MYTHIC);
        swapHand(mob, EquipmentSlot.MAINHAND, random, mythic);
        swapHand(mob, EquipmentSlot.OFFHAND, random, mythic);
    }

    // Apotheosis can replace the stack when rolling its guaranteed affix. Curse the final
    // stack in either hand, including glass swords supplied by a custom invader gear set.
    public static void curseGlassSwords(Mob mob) {
        for (ItemStack stack : mob.getHandSlots()) {
            if (stack.isEmpty() || !DailyShop.GLASS_SWORD.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) continue;
            var vanishing = mob.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.VANISHING_CURSE);
            stack.enchant(vanishing, 1);
        }
    }

    private static void replaceArmor(Mob mob, EquipmentSlot slot, RandomSource random, boolean required) {
        // Explicit survival items only. Registration and a creative-tab entry do not prove obtainability.
        // Keep the original Netherite rolls intact. Only the loot hook halves those drops.
        var pool = BuiltInRegistries.ITEM.getTag(ARMOR).orElse(null);
        List<Item> choices = new ArrayList<>();
        if (pool != null) for (var holder : pool) {
            if (!(holder.value() instanceof ArmorItem armor) || armor.getEquipmentSlot() != slot) continue;
            var id = BuiltInRegistries.ITEM.getKey(armor);
            if (!netherite(id) && !excluded(id)
                    && !LootCategory.forItem(armor.getDefaultInstance()).isNone()) choices.add(armor);
        }
        if (!choices.isEmpty()) {
            Item item = choices.get(random.nextInt(choices.size()));
            if (!mob.getItemBySlot(slot).is(item)) mob.setItemSlot(slot, item.getDefaultInstance());
        } else if (required) {
            mob.setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    private static void swapHand(Mob mob, EquipmentSlot slot, RandomSource random, boolean mythic) {
        Item held = mob.getItemBySlot(slot).getItem();
        if (!(held instanceof BowItem || held instanceof TieredItem || held instanceof ShieldItem)
                || held instanceof CrossbowItem || netherite(BuiltInRegistries.ITEM.getKey(held))
                || AffixHelper.hasAffixes(mob.getItemBySlot(slot)) || random.nextInt(4) != 0) return;
        var pool = BuiltInRegistries.ITEM.getTag(GEAR).orElse(null);
        if (pool == null) return;
        List<Item> choices = new ArrayList<>();
        for (var holder : pool) {
            Item item = holder.value();
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals("twilightforest")) continue;
            if (!mythic && DailyShop.GLASS_SWORD.equals(id)) continue;
            // Preserve skeleton bow AI, shield use and the original hand. A flail isn't a bow.
            boolean matches = held instanceof BowItem ? item instanceof BowItem
                : held instanceof ShieldItem ? item instanceof ShieldItem
                : item instanceof TieredItem || id.getPath().equals("block_and_chain");
            if (matches && !LootCategory.forItem(item.getDefaultInstance()).isNone()) choices.add(item);
        }
        if (!choices.isEmpty()) mob.setItemSlot(slot, choices.get(random.nextInt(choices.size())).getDefaultInstance());
    }
}
