package cir.dailyshop;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class BuriedCardLoot extends LootModifier {
    private static final MapCodec<BuriedCardLoot> CODEC = RecordCodecBuilder.mapCodec(
        instance -> codecStart(instance).apply(instance, BuriedCardLoot::new));

    static void register(IEventBus bus) {
        var modifiers = DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, "teyvatshop");
        modifiers.register("buried_card", () -> CODEC);
        modifiers.register("village_lock_card", () -> VillageLockCardLoot.CODEC);
        modifiers.register(bus);
    }

    private BuriedCardLoot(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        // The loot_table_id condition selects buried treasure. Roll once after all chest pools.
        var card = BlackGoldCard.CARD.get();
        for (var stack : loot) {
            if (stack.is(card)) return loot;
        }
        float chance = (10F + 2F * Mth.clamp(context.getLuck(), 0F, 20F)) / 100F;
        if (context.getRandom().nextFloat() < chance) loot.add(new ItemStack(card));
        return loot;
    }
}
