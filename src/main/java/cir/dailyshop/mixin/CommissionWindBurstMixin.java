package cir.dailyshop.mixin;

import cir.dailyshop.WindBurstCommissions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.TargetedConditionalEffect;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraft.world.item.enchantment.effects.ExplodeEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Enchantment.class)
abstract class CommissionWindBurstMixin {
    // Wind Burst's explosion has no source. The original method still checks all of the
    // enchantment's conditions. Neither the mace's own knockback nor a wind charge runs here.
    @WrapOperation(method = "doPostAttack(Lnet/minecraft/server/level/ServerLevel;I"
            + "Lnet/minecraft/world/item/enchantment/EnchantedItemInUse;"
            + "Lnet/minecraft/world/item/enchantment/EnchantmentTarget;"
            + "Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/Enchantment;doPostAttack("
            + "Lnet/minecraft/world/item/enchantment/TargetedConditionalEffect;"
            + "Lnet/minecraft/server/level/ServerLevel;ILnet/minecraft/world/item/enchantment/EnchantedItemInUse;"
            + "Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;)V"))
    private void cir$windBurst(TargetedConditionalEffect<EnchantmentEntityEffect> effect, ServerLevel level,
            int rank, EnchantedItemInUse item, Entity target, DamageSource source, Operation<Void> original) {
        if (effect.effect() instanceof ExplodeEffect && item.owner() instanceof ServerPlayer player
                && source.getDirectEntity() == player
                && (Object) this == level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).get(Enchantments.WIND_BURST)) {
            WindBurstCommissions.withBurst(player,
                    () -> original.call(effect, level, rank, item, target, source));
        } else {
            original.call(effect, level, rank, item, target, source);
        }
    }
}
