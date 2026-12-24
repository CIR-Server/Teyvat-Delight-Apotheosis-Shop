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

    public static void run(ServerLevel level) {
        Item card = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("teyvatshop:dawei_black_gold_card"))
            .orElseThrow();
        // Decode the actual modifier and its table condition independently of other mods' random draws.
        IGlobalLootModifier modifier;
        var resource = ResourceLocation.parse("teyvatshop:loot_modifiers/buried_card.json");
        try (var reader = level.getServer().getResourceManager().openAsReader(resource)) {
            modifier = IGlobalLootModifier.DIRECT_CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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
