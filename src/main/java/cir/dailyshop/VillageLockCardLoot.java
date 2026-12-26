package cir.dailyshop;

import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;

final class VillageLockCardLoot implements IGlobalLootModifier {
    static final MapCodec<VillageLockCardLoot> CODEC = MapCodec.unit(new VillageLockCardLoot());

    @Override public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }

    @Override public ObjectArrayList<ItemStack> apply(ObjectArrayList<ItemStack> loot, LootContext context) {
        // Reject unrelated rolls before resolving items, walking a loot list or touching its RNG.
        var table = context.getQueriedLootTableId();
        if (!table.getNamespace().equals("minecraft") || !table.getPath().startsWith("chests/village/")) return loot;

        var card = BlackGoldCard.SHOP_LOCK.get();
        for (var stack : loot) if (stack.is(card)) return loot;

        // One draw per chest. Luck changes only the odds, from 5 to 25 per thousand.
        float chance = (5F + Mth.clamp(context.getLuck(), 0F, 20F)) / 1000F;
        if (context.getRandom().nextFloat() < chance) loot.add(new ItemStack(card));
        return loot;
    }
}
