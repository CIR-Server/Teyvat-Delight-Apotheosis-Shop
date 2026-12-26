package cir.test;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;

public final class BuriedCardTests {
    private static final ResourceLocation TREASURE = BuiltInLootTables.BURIED_TREASURE.location();
    private static final ResourceLocation SHIPWRECK = BuiltInLootTables.SHIPWRECK_TREASURE.location();

    private static final class Roll extends LegacyRandomSource {
        private final float value;
        private int calls;

        Roll(float value) {
            super(1L);
            this.value = value;
        }

        @Override
        public float nextFloat() {
            calls++;
            return value;
        }
    }

    private static LootParams chest(ServerLevel level, float luck) {
        return new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, new Vec3(0, 64, 0))
            .withLuck(luck).create(LootContextParamSets.CHEST);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static IGlobalLootModifier decode(ServerLevel level, String name) {
        var resource = ResourceLocation.parse("teyvatshop:loot_modifiers/" + name + ".json");
        try (var reader = level.getServer().getResourceManager().openAsReader(resource)) {
            return IGlobalLootModifier.DIRECT_CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void village(ServerLevel level) {
        var card = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("teyvatshop:shop_lock_card")).orElseThrow();
        var modifier = decode(level, "village_lock_card");
        var house = BuiltInLootTables.VILLAGE_PLAINS_HOUSE.location();
        for (float[] pair : new float[][] {{-2F, .005F}, {0F, .005F}, {1F, .006F}, {2.5F, .0075F}, {20F, .025F}, {100F, .025F}}) {
            float chance = pair[1];
            for (float value : new float[] {Math.nextDown(chance), chance}) {
                var rng = new Roll(value);
                var context = new LootContext.Builder(chest(level, pair[0])).withQueriedLootTableId(house)
                    .withOptionalRandomSource(rng).create(Optional.empty());
                var loot = new ObjectArrayList<ItemStack>();
                loot.add(new ItemStack(Items.EMERALD, 2));
                var result = modifier.apply(loot, context);
                check(rng.calls == 1 && result.size() == (value < chance ? 2 : 1)
                    && result.getFirst().is(Items.EMERALD) && result.getFirst().getCount() == 2,
                    "Incorrect lock card roll for luck " + pair[0] + " at " + value);
                if (value < chance) {
                    check(result.get(1).is(card) && result.get(1).getCount() == 1, "Expected one lock card");
                    check(modifier.apply(result, context).size() == 2 && rng.calls == 1, "Rerolled an existing lock card");
                }
            }
        }

        var tables = new java.util.HashSet<ResourceLocation>();
        for (var key : BuiltInLootTables.all()) tables.add(key.location());
        tables.add(ResourceLocation.parse("other:chests/village/village_armorer"));
        tables.add(ResourceLocation.parse("minecraft:chests/village_extra/village_armorer"));
        for (var table : tables) {
            var rng = new Roll(0F);
            var context = new LootContext.Builder(chest(level, 0F)).withQueriedLootTableId(table)
                .withOptionalRandomSource(rng).create(Optional.empty());
            var result = modifier.apply(new ObjectArrayList<>(), context);
            boolean village = table.toString().startsWith("minecraft:chests/village/");
            check(result.size() == (village ? 1 : 0) && rng.calls == result.size(),
                "Unexpected lock card scope or random draw in " + table);
        }
    }

    public static void run(ServerLevel level) {
        village(level);
        Item card = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("teyvatshop:dawei_black_gold_card"))
            .orElseThrow();
        // Decode the actual modifier and its table condition independently of other mods' random draws.
        IGlobalLootModifier modifier = decode(level, "buried_card");
        for (float[] pair : new float[][] {{-5F, .10F}, {0F, .10F}, {1F, .12F}, {2.5F, .15F}, {20F, .50F}, {90F, .50F}}) {
            float luck = pair[0], chance = pair[1];
            for (float value : new float[] {Math.nextDown(chance), chance}) {
                var rng = new Roll(value);
                var context = new LootContext.Builder(chest(level, luck)).withQueriedLootTableId(TREASURE)
                    .withOptionalRandomSource(rng).create(Optional.empty());
                var loot = new ObjectArrayList<ItemStack>();
                loot.add(new ItemStack(Items.HEART_OF_THE_SEA));
                loot.add(new ItemStack(Items.GOLD_INGOT, 5));
                var result = modifier.apply(loot, context);
                check(rng.calls == 1 && result.size() == (value < chance ? 3 : 2)
                    && result.get(0).is(Items.HEART_OF_THE_SEA) && result.get(1).getCount() == 5,
                    "Incorrect buried treasure roll for luck " + luck + " at " + value);
                if (value < chance) {
                    check(result.get(2).is(card) && result.get(2).getCount() == 1, "Expected a single black gold card");
                    check(modifier.apply(result, context).size() == 3 && rng.calls == 1, "Rerolled an existing card");
                }
            }
        }
        var rng = new Roll(0F);
        var shipwreck = new LootContext.Builder(chest(level, 100F)).withQueriedLootTableId(SHIPWRECK)
            .withOptionalRandomSource(rng).create(Optional.empty());
        check(modifier.apply(new ObjectArrayList<>(), shipwreck).isEmpty() && rng.calls == 0,
            "Black gold card modifier touched a shipwreck");

        // Confirm the global list actually installs the modifier on the vanilla table.
        var table = level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.BURIED_TREASURE);
        var params = chest(level, 20F);
        for (int i = 1; i <= 32; i++) {
            var loot = table.getRandomItems(params, i * 72619L);
            int count = loot.stream().filter(stack -> stack.is(card)).mapToInt(ItemStack::getCount).sum();
            check(count <= 1, "Duplicate cards in vanilla buried treasure");
            if (count == 1) return;
        }
        throw new IllegalStateException("Black gold card not found in vanilla buried treasure");
    }
}
