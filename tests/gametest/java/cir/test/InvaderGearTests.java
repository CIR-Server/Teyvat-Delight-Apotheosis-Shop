package cir.test;

import cir.dailyshop.DailyShop;
import cir.dailyshop.InvaderGear;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.mobs.registries.InvaderRegistry;
import dev.shadowsoffire.apotheosis.tiers.GenContext;
import dev.shadowsoffire.apotheosis.tiers.WorldTier;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;

final class InvaderGearTests {
    private static final TagKey<Item> ARMOR = TagKey.create(Registries.ITEM, ResourceLocation.parse("cir_daily_shop:invader_armor"));
    private static final TagKey<Item> SHOP = TagKey.create(Registries.ITEM, ResourceLocation.parse("cir_daily_shop:mythic_gear"));
    private static final ResourceLocation MYTHIC = ResourceLocation.parse("apotheosis:mythic");
    private static final Set<String> TRAVELLERS = Set.of("travellers_goggles", "travellers_vest", "travellers_gloves",
        "travellers_wings", "travellers_belt", "travellers_boots");

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    // Read the actual drop chance set by Apotheosis without adding a live mob to the test world.
    private static final class TestZombie extends Zombie {
        TestZombie(ServerLevel level) { super(level); }
        boolean guaranteed(EquipmentSlot slot) { return getEquipmentDropChance(slot) > 1.0F; }
    }

    static void run(ServerLevel level) throws Exception {
        var expected = new HashMap<String, Integer>();
        expected.put("minecraft", 25);
        if (ModList.get().isLoaded("cataclysm")) expected.put("cataclysm", 13);
        if (ModList.get().isLoaded("deeperdarker")) expected.put("deeperdarker", 4);
        boolean twilight = ModList.get().isLoaded("twilightforest");
        if (twilight) expected.put("twilightforest", 28);
        var counts = new HashMap<String, Integer>();
        for (var holder : BuiltInRegistries.ITEM.getTag(ARMOR).orElseThrow()) {
            var item = holder.value();
            var id = BuiltInRegistries.ITEM.getKey(item);
            counts.merge(id.getNamespace(), 1, Integer::sum);
            var stack = item.getDefaultInstance();
            check(item instanceof ArmorItem armor && armor.getEquipmentSlot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR
                && !LootCategory.forItem(stack).isNone(), "Invalid invader armor " + id);
        }
        for (var id : BuiltInRegistries.ITEM.keySet()) {
            if (!id.getNamespace().equals("deeperdarker") || !id.getPath().startsWith("resonarium_")) continue;
            var stack = BuiltInRegistries.ITEM.get(id).getDefaultInstance();
            check(!stack.is(ARMOR) && !stack.is(SHOP) && DailyShop.restrictedGear(id), "Resonarium in gear pool " + id);
            if (stack.getItem() instanceof ArmorItem) verifyExcluded(level, stack);
        }
        if (twilight) for (String name : TRAVELLERS) {
            var id = ResourceLocation.parse("twilightforest:" + name);
            var stack = BuiltInRegistries.ITEM.getOptional(id).orElseThrow().getDefaultInstance();
            check(!stack.is(ARMOR) && !stack.is(SHOP), "Traveller in gear pool " + id);
            verifyExcluded(level, stack);
        }
        for (String name : List.of("create:cardboard_helmet", "advanced_ae:quantum_leggings",
                "create_jetpack:jetpack", "ae2lt:phase_lock_projection_head")) {
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(name))
                .ifPresent(item -> verifyExcluded(level, item.getDefaultInstance()));
        }
        check(counts.equals(expected), "Unexpected invader armor pools " + counts + ", expected " + expected);
        checkInvaders(level, twilight);
        checkShop(level, twilight);
        System.out.println("[CIR test] Invader armor " + counts + ", Traveller set excluded");
    }

    private static void verifyExcluded(ServerLevel level, ItemStack stack) {
        var zombie = new TestZombie(level);
        var slot = ((ArmorItem) stack.getItem()).getEquipmentSlot();
        zombie.setItemSlot(slot, stack);
        InvaderGear.equip(zombie, RandomSource.create(45L), RarityRegistry.INSTANCE.getValue(MYTHIC));
        check(zombie.getItemBySlot(slot).is(ARMOR), "Disallowed armor survived on invader " + stack);
        for (EquipmentSlot other : EquipmentSlot.values()) {
            if (other != slot) check(zombie.getItemBySlot(other).isEmpty(), "Filled an empty slot " + other);
        }
    }

    private static void checkBossAffix(ItemStack stack) {
        check(stack.getOrDefault(Apoth.Components.FROM_BOSS, false) && AffixHelper.hasAffixes(stack)
            && MYTHIC.equals(AffixHelper.getRarity(stack).getId()), "Guaranteed boss affixes lost on " + stack);
    }

    private static void checkInvaders(ServerLevel level, boolean twilight) {
        var invader = InvaderRegistry.INSTANCE.getValue(ResourceLocation.parse("apotheosis:overworld/zombie"));
        var rarity = RarityRegistry.INSTANCE.getValue(MYTHIC);
        var context = GenContext.standalone(RandomSource.create(24719L), WorldTier.HAVEN, 0, level, BlockPos.ZERO);
        int changed = 0, affixedChanges = 0, twilightWeapons = 0, glassSwords = 0;
        var curse = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.VANISHING_CURSE);
        for (int i = 0; i < 128; i++) {
            var zombie = new TestZombie(level);
            zombie.getRandom().setSeed(1000L + i);
            invader.initBoss(zombie, context, rarity);
            int guaranteed = 0, replacements = 0;
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                var stack = zombie.getItemBySlot(slot);
                var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (zombie.guaranteed(slot)) {
                    guaranteed++;
                    checkBossAffix(stack);
                }
                if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
                    check(stack.is(ARMOR) && stack.getItem() instanceof ArmorItem armor && armor.getEquipmentSlot() == slot,
                        "Invalid equipped armor " + slot + " " + id);
                    // HAVEN melee sets supply only leather or chainmail before the add-on runs.
                    if (!id.getNamespace().equals("minecraft") ||
                            !(id.getPath().startsWith("leather_") || id.getPath().startsWith("chainmail_"))) {
                        check(!id.getPath().startsWith("netherite_"), "Injected Netherite into HAVEN");
                        replacements++;
                        if (zombie.guaranteed(slot)) affixedChanges++;
                    }
                    check(!id.getPath().startsWith("travellers_"), "Traveller equipped " + id);
                } else if (slot == EquipmentSlot.MAINHAND && id.getNamespace().equals("twilightforest")) {
                    check(stack.is(SHOP), "Unknown Twilight weapon " + id);
                    if (id.getPath().equals("glass_sword")) {
                        check(EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(curse) == 1,
                            "Missing Curse of Vanishing after invader affixes");
                        glassSwords++;
                    }
                    twilightWeapons++;
                }
            }
            check(guaranteed == 1 && replacements <= 1, "Guaranteed slots=" + guaranteed + ", replacements=" + replacements);
            changed += replacements;
        }
        check(changed > 0 && affixedChanges > 0, "No new armor received a guaranteed affix");
        check(twilightWeapons > 0 || !twilight, "No Twilight weapon on 128 HAVEN invaders");
        if (twilight) {
            var glass = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("twilightforest:glass_sword")).orElseThrow();
            var mob = new TestZombie(level);
            var offhand = glass.getDefaultInstance();
            var sharpness = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SHARPNESS);
            offhand.enchant(sharpness, 3);
            mob.setItemSlot(EquipmentSlot.OFFHAND, offhand);
            var ordinary = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
            mob.setItemSlot(EquipmentSlot.MAINHAND, ordinary);
            InvaderGear.curseGlassSwords(mob);
            var enchants = EnchantmentHelper.getEnchantmentsForCrafting(offhand);
            check(enchants.getLevel(curse) == 1 && enchants.getLevel(sharpness) == 3 && !ordinary.isEnchanted(),
                "Off-hand curse missing, replaced enchantments or affected unrelated weapon");
        }
        System.out.println("[CIR test] 128 invaders, armor changes=" + changed + ", guaranteed on replacements="
            + affixedChanges + ", Twilight weapons=" + twilightWeapons + ", cursed glass swords=" + glassSwords);
    }

    private static void checkShop(ServerLevel level, boolean twilight) {
        var buyer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "gear-buyer"));
        int tested = 0;
        var substituted = new java.util.ArrayList<String>();
        for (var holder : BuiltInRegistries.ITEM.getTag(SHOP).orElseThrow()) {
            var item = holder.value();
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals("twilightforest")) continue;
            check(!id.getPath().startsWith("travellers_"), "Traveller offered in the shop " + id);
            // Pick the ordinary tier so a mace, Netherite or Warden reroll cannot mask a missing item.
            var random = buyer.getRandom();
            long seed = 100L + tested;
            do random.setSeed(++seed); while (random.nextInt(200) < 84);
            random.setSeed(seed);
            var products = DailyShop.finish(List.of(item.getDefaultInstance()), buyer, "cir_mythic_gear");
            if (id.getPath().equals("glass_sword")) {
                check(products.size() == 1 && !products.getFirst().is(item), "Glass sword survived a shop draw");
                continue;
            }
            if (products.size() != 1 || !products.getFirst().is(item)) {
                substituted.add(id + " (" + LootCategory.forItem(item.getDefaultInstance()).getKey() + ")");
                continue;
            }
            var product = products.getFirst();
            var enchants = EnchantmentHelper.getEnchantmentsForCrafting(product).keySet();
            check(!enchants.isEmpty() && enchants.stream().noneMatch(e -> e.is(EnchantmentTags.CURSE))
                && AffixHelper.hasAffixes(product) && MYTHIC.equals(AffixHelper.getRarity(product).getId()),
                "Invalid Twilight sale " + id);
            tested++;
        }
        check(substituted.isEmpty(), "Shop substituted " + substituted);
        check(tested == (twilight ? 53 : 0), "Twilight shop sale count " + tested);
        System.out.println("[CIR test] Twilight shop products checked=" + tested);
    }
}
