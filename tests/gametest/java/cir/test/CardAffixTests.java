package cir.test;

import cir.dailyshop.CardAffixes;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.affix.AffixRegistry;
import dev.shadowsoffire.apotheosis.affix.ItemAffixes;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apothic_attributes.api.ALObjects;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class CardAffixTests {
    private static final ResourceLocation CRIT = stat("intricate");
    private static final ResourceLocation DAMAGE = stat("lacerating");
    private static final ResourceLocation REACH = stat("lengthy");
    private static final ResourceLocation ICE = stat("glacial");
    private static final ResourceLocation FIRE = stat("infernal");
    private static final ResourceLocation ABILITY = ResourceLocation.parse("apotheosis:melee/executing");
    private static final float ORIGINAL = 0.34444F;

    private static ResourceLocation stat(String path) {
        return ResourceLocation.parse("apotheosis:melee/attribute/" + path);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static ItemStack sword(String rarity) {
        return gear(Items.DIAMOND_SWORD, rarity, CRIT);
    }

    private static ItemStack gear(Item item, String rarity, ResourceLocation original) {
        var stack = new ItemStack(item);
        AffixHelper.setRarity(stack, RarityRegistry.INSTANCE.getValue(ResourceLocation.parse("apotheosis:" + rarity)));
        AffixHelper.setAffixes(stack, ItemAffixes.EMPTY.toBuilder()
            .put(AffixRegistry.INSTANCE.holder(original), ORIGINAL).build());
        return stack;
    }

    private static Component name(ResourceLocation prefix) {
        return Component.translatable("misc.apotheosis.affix_name.three",
            AffixRegistry.INSTANCE.holder(prefix).get().getName(true), "",
            AffixRegistry.INSTANCE.holder(ICE).get().getName(false));
    }

    private static ItemStack sample() {
        var stack = sword("mythic");
        var roll = stack.get(Apoth.Components.AFFIXES);
        AffixHelper.setAffixes(stack, roll.toBuilder().put(AffixRegistry.INSTANCE.holder(ICE), 0.3F)
            .put(AffixRegistry.INSTANCE.holder(REACH), 0.5F)
            .put(AffixRegistry.INSTANCE.holder(ABILITY), 0.6F).build());
        AffixHelper.setName(stack, name(CRIT));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Unchanged"));
        stack.setDamageValue(31);
        SocketHelper.setSockets(stack, 4);
        for (var gem : GemRegistry.INSTANCE.getValues()) {
            var result = SocketHelper.socketGemInItem(stack, gem.toStack(Purity.PERFECT));
            if (!result.isEmpty()) return result;
        }
        throw new IllegalStateException("No socketable sword gem in test registry");
    }

    private static void checkCrit(ItemStack stack, double value) {
        boolean[] found = {false};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attr, modifier) -> {
            if (attr.equals(ALObjects.Attributes.CRIT_CHANCE) && Math.abs(modifier.amount() - value) < 1e-5) {
                found[0] = true;
            }
        });
        check(found[0], "Black gold card did not produce expected crit chance " + value);
    }

    private static void checkEquipmentPools() {
        var draw = ResourceLocation.parse("apotheosis:ranged/attribute/agile");
        var arrow = ResourceLocation.parse("apotheosis:ranged/attribute/elven");
        var velocity = ResourceLocation.parse("apotheosis:ranged/attribute/streamlined");
        var luck = ResourceLocation.parse("apotheosis:generic/attribute/lucky");
        var speed = ResourceLocation.parse("apotheosis:ranged/attribute/windswept");
        var bootsSpeed = ResourceLocation.parse("apotheosis:armor/attribute/windswept");
        var armor = ResourceLocation.parse("apotheosis:armor/attribute/ironforged");
        var mining = ResourceLocation.parse("apotheosis:breaker/attribute/destructive");
        var blockReach = ResourceLocation.parse("apotheosis:breaker/attribute/lengthy");

        for (var weapon : new Item[] { Items.BOW, Items.CROSSBOW }) {
            var bow = gear(weapon, "mythic", draw);
            var candidates = CardAffixes.choices(bow, draw);
            check(candidates.containsAll(Set.of(draw, arrow, velocity, CRIT, DAMAGE, stat("piercing"))),
                "Missing ranged or shared combat stats " + candidates);
            for (var unwanted : Set.of(luck, speed, bootsSpeed, armor, mining, stat("graceful"))) {
                check(!candidates.contains(unwanted) && CardAffixes.apply(bow, draw, unwanted, 75).isEmpty(),
                    "Invalid ranged replacement " + unwanted);
            }
            for (var old : Set.of(luck, speed)) {
                var legacy = gear(weapon, "mythic", old);
                check(CardAffixes.choices(legacy, old).getFirst().equals(old), "Lost original " + old);
                check(!CardAffixes.apply(legacy, old, old, 100).isEmpty(), "Locked slider for " + old);
                check(CardAffixes.percent(CardAffixes.apply(legacy, old, arrow, 75), arrow) == 75,
                    "Unable to replace legacy " + old);
            }
        }

        var trident = CardAffixes.choices(gear(Items.TRIDENT, "mythic", CRIT), CRIT);
        check(trident.contains(arrow) && trident.contains(REACH) && !trident.contains(speed)
            && !trident.contains(luck) && !trident.contains(draw), "Trident category or applicability lost");
        var melee = CardAffixes.choices(sword("mythic"), CRIT);
        check(melee.contains(stat("graceful")) && !melee.contains(luck) && !melee.contains(arrow), "Melee pool");
        var pick = CardAffixes.choices(gear(Items.DIAMOND_PICKAXE, "mythic", mining), mining);
        check(pick.contains(blockReach) && !pick.contains(luck) && !pick.contains(REACH), "Tool pool");
        var shieldArmor = ResourceLocation.parse("apotheosis:shield/attribute/ironforged");
        var shield = CardAffixes.choices(gear(Items.SHIELD, "mythic", shieldArmor), shieldArmor);
        check(shield.contains(ResourceLocation.parse("apotheosis:shield/attribute/stalwart"))
            && !shield.contains(luck) && !shield.contains(bootsSpeed), "Shield pool");
        var boots = CardAffixes.choices(gear(Items.DIAMOND_BOOTS, "mythic", armor), armor);
        var helmet = CardAffixes.choices(gear(Items.DIAMOND_HELMET, "mythic", armor), armor);
        check(boots.contains(bootsSpeed) && !helmet.contains(bootsSpeed) && !boots.contains(speed),
            "Armor must retain slot-specific modifiers");
    }

    private static void checkDiggerFallback() {
        var mining = ResourceLocation.parse("apotheosis:breaker/attribute/destructive");
        var underwater = ResourceLocation.parse("apotheosis:breaker/attribute/submerged");
        var reach = ResourceLocation.parse("apotheosis:breaker/attribute/lengthy");
        var xp = ResourceLocation.parse("apotheosis:breaker/attribute/experienced");
        var luck = ResourceLocation.parse("apotheosis:generic/attribute/lucky");
        for (var tool : new Item[]{Items.DIAMOND_SHOVEL, Items.DIAMOND_PICKAXE}) {
            var stack = gear(tool, "mythic", mining);
            var roll = stack.get(Apoth.Components.AFFIXES).toBuilder()
                .put(AffixRegistry.INSTANCE.holder(underwater), 0.43F)
                .put(AffixRegistry.INSTANCE.holder(xp), 0.40F).build();
            AffixHelper.setAffixes(stack, roll);
            check(CardAffixes.choices(stack, mining).equals(java.util.List.of(mining, reach)),
                "Reach must be offered before Luck");
            check(CardAffixes.apply(stack, mining, luck, 80).isEmpty(), "Bypassed unused tool stat");
            AffixHelper.setAffixes(stack, roll.toBuilder().put(AffixRegistry.INSTANCE.holder(reach), 0.70F).build());
            SocketHelper.setSockets(stack, 2);
            var before = stack.copy();
            for (var from : Set.of(mining, underwater, reach, xp)) {
                check(CardAffixes.choices(stack, from).equals(java.util.List.of(from, luck)), "Full tool fallback " + from);
                var result = CardAffixes.apply(stack, from, luck, 80);
                check(!result.isEmpty() && CardAffixes.percent(result, luck) == 80
                    && CardAffixes.editable(result).size() == 4 && CardAffixes.percent(result, from) == -1,
                    "Luck must replace just the selected tool stat");
                check(CardAffixes.choices(result, luck).equals(java.util.List.of(luck, from)), "Missing reverse edit");
                check(!CardAffixes.apply(stack, from, from, 100).isEmpty(), "Lost original slider");
                check(ItemStack.matches(before, stack), "Tool preview mutated original");
            }
            check(CardAffixes.apply(stack, mining, reach, 80).isEmpty(), "Duplicated block reach");
        }
        for (var weapon : new Item[]{Items.DIAMOND_SWORD, Items.DIAMOND_AXE, Items.TRIDENT, Items.BOW, Items.CROSSBOW}) {
            var stack = gear(weapon, "mythic", CRIT);
            check(!CardAffixes.choices(stack, CRIT).contains(luck)
                && CardAffixes.apply(stack, CRIT, luck, 80).isEmpty(), "Luck leaked onto weapon " + weapon);
        }
    }

    public static void run(ServerLevel level) {
        checkEquipmentPools();
        checkDiggerFallback();
        var input = sample();
        var snapshot = input.copy();
        var roll = input.get(Apoth.Components.AFFIXES);
        check(Set.copyOf(CardAffixes.editable(input)).equals(Set.of(CRIT, ICE, REACH)), "Editable stats");
        check(CardAffixes.percent(input, CRIT) == 34, "Rounded slider position");
        var choices = CardAffixes.choices(input, CRIT);
        check(choices.getFirst().equals(CRIT) && choices.contains(DAMAGE)
            && !choices.contains(FIRE) && !choices.contains(ICE) && !choices.contains(ABILITY), "Candidate filter");
        check(CardAffixes.choices(input, ICE).contains(FIRE), "Replacing an exclusive stat must release its exclusion");
        check(!CardAffixes.label(input, CRIT, -1).getString().isBlank()
            && !CardAffixes.label(input, DAMAGE, 100).getString().isBlank(), "Missing preview");

        var expected = input.copy();
        AffixHelper.setAffixes(expected, roll.toBuilder().remove(AffixRegistry.INSTANCE.holder(CRIT))
            .put(AffixRegistry.INSTANCE.holder(DAMAGE), ORIGINAL).build());
        AffixHelper.setName(expected, name(DAMAGE));
        var switched = CardAffixes.apply(input, CRIT, DAMAGE, -1);
        check(ItemStack.matches(expected, switched), "Replacement changed other components or rounded the original roll");
        var both = CardAffixes.apply(input, CRIT, DAMAGE, 75);
        check(CardAffixes.percent(both, DAMAGE) == 75, "Combined edit");
        checkCrit(CardAffixes.apply(input, CRIT, CRIT, 0), 0.25);
        checkCrit(CardAffixes.apply(input, CRIT, CRIT, 100), 0.55);

        var common = sword("common");
        checkCrit(CardAffixes.apply(common, CRIT, CRIT, 100), 0.20);
        check(CardAffixes.apply(common, CRIT, stat("giant_slaying"), 50).isEmpty(), "Wrong rarity");
        for (var invalid : Set.of(ICE, FIRE, ABILITY, ResourceLocation.parse("apotheosis:armor/attribute/winged"),
            ResourceLocation.parse("forged:missing"))) {
            check(CardAffixes.apply(input, CRIT, invalid, 25).isEmpty(), "Invalid target accepted " + invalid);
        }
        for (int value : new int[] {-2, -1, 101, Integer.MAX_VALUE}) {
            check(CardAffixes.apply(input, CRIT, CRIT, value).isEmpty(), "Invalid or unchanged roll " + value);
        }
        check(CardAffixes.apply(input, REACH, REACH, 51).isEmpty(), "Same reach step wasted a card");
        check(CardAffixes.apply(input, ABILITY, DAMAGE, 30).isEmpty(), "Ability converted to a stat");
        check(CardAffixes.apply(input, DAMAGE, CRIT, 30).isEmpty(), "Missing source");
        check(CardAffixes.apply(switched, CRIT, REACH, 60).isEmpty(), "Stale source accepted");
        check(CardAffixes.apply(input.copyWithCount(2), CRIT, DAMAGE, 50).isEmpty(), "Stacked equipment");
        var malicious = sword("mythic");
        AffixHelper.setAffixes(malicious, ItemAffixes.EMPTY.toBuilder().put(AffixRegistry.INSTANCE.holder(CRIT), 1.5F).build());
        check(CardAffixes.apply(malicious, CRIT, DAMAGE, -1).isEmpty(), "Transferred an overcharged stat");
        check(ItemStack.matches(input, snapshot), "Card edit mutated its input");
        System.out.println("[CIR test] Black gold card affix choices, precision, rarity, modifiers and safeguards passed");
    }
}
