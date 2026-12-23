package cir.dailyshop.mixin;

import cir.dailyshop.NetheriteLoot;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.shadowsoffire.apotheosis.loot.entry.AffixLootPoolEntry;
import dev.shadowsoffire.apotheosis.loot.modifiers.AffixLootModifier;
import dev.shadowsoffire.apotheosis.tiers.GenContext;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.function.Consumer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Mob.class)
abstract class NetheriteDropMixin {
    // The mob fights in its original gear. Only adjust the stack that actually drops.
    @ModifyArg(method = "dropCustomDeathLoot", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Mob;spawnAtLocation(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/entity/item/ItemEntity;"),
        index = 0, require = 1, allow = 1)
    private ItemStack cir$equipmentDrop(ItemStack stack) {
        return NetheriteLoot.mobDrop((Mob) (Object) this, stack);
    }
}

@Mixin(value = AffixLootModifier.class, remap = false)
abstract class NetheriteChestMixin {
    @ModifyExpressionValue(method = "doApply", at = @At(value = "INVOKE",
        target = "Ldev/shadowsoffire/apotheosis/loot/LootController;createLootItem(Lnet/minecraft/world/item/ItemStack;Ldev/shadowsoffire/apotheosis/loot/LootRarity;Ldev/shadowsoffire/apotheosis/tiers/GenContext;)Lnet/minecraft/world/item/ItemStack;"),
        require = 1, allow = 1)
    private ItemStack cir$chestBonus(ItemStack stack, ObjectArrayList<ItemStack> existing, LootContext loot, GenContext ctx) {
        return NetheriteLoot.adjust(stack, loot.getRandom());
    }
}

@Mixin(value = AffixLootPoolEntry.class, remap = false)
abstract class NetheritePoolMixin {
    @ModifyExpressionValue(method = "createItemStack", at = @At(value = "INVOKE",
        target = "Ldev/shadowsoffire/apotheosis/loot/LootController;createAffixItemFromPools(Ljava/util/Set;Ljava/util/Set;Ldev/shadowsoffire/apotheosis/tiers/GenContext;)Lnet/minecraft/world/item/ItemStack;"),
        require = 1, allow = 1)
    private ItemStack cir$poolBonus(ItemStack stack, Consumer<ItemStack> sink, LootContext loot, GenContext ctx) {
        return NetheriteLoot.adjust(stack, loot.getRandom());
    }
}
