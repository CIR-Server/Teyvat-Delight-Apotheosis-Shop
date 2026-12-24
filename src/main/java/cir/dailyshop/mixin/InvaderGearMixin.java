package cir.dailyshop.mixin;

import cir.dailyshop.InvaderGear;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.mobs.types.Invader;
import dev.shadowsoffire.apotheosis.tiers.GenContext;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Invader.class, remap = false)
abstract class InvaderGearMixin {
    // Both the GearSet path and the fallback item path join before the guaranteed slot roll.
    @Inject(method = "initBoss", slice = @Slice(from = @At(value = "INVOKE",
        target = "Ldev/shadowsoffire/apotheosis/mobs/util/BasicBossData;applyGearSet(Lnet/minecraft/world/entity/Mob;Ldev/shadowsoffire/apotheosis/tiers/GenContext;)Ldev/shadowsoffire/placebo/systems/gear/GearSet;")),
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I", ordinal = 0),
        require = 1, allow = 1)
    private void cir$equipment(Mob mob, GenContext ctx, LootRarity rarity, CallbackInfo ci) {
        InvaderGear.equip(mob, ctx.rand(), rarity);
    }

    @Inject(method = "initBoss", at = @At("TAIL"), require = 1, allow = 1)
    private void cir$curseGlassSwords(Mob mob, GenContext ctx, LootRarity rarity, CallbackInfo ci) {
        InvaderGear.curseGlassSwords(mob);
    }
}
