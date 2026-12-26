package cir.dailyshop.mixin;

import cir.dailyshop.ScoutTracking;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
abstract class ScoutDespawnMixin {
    // NeoForge returns here when MobDespawnEvent has a non-default result. Only ALLOW
    // discards the entity (including Apotheosis's distant golem invaders).
    @Inject(method = "checkDespawn", at = @At(value = "RETURN", ordinal = 0),
        slice = @Slice(from = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/event/EventHooks;checkMobDespawn(Lnet/minecraft/world/entity/Mob;)Z",
            remap = false)), require = 1)
    private void cir$eventDespawn(CallbackInfo ci) {
        Mob mob = (Mob) (Object) this;
        if (mob.isRemoved()) ScoutTracking.despawned(mob);
    }

    // Restrict detection to hard-distance and idle-distance discards. The earlier
    // peaceful-difficulty discard, ordinary discard(), /kill and unload are excluded.
    @Inject(method = "checkDespawn", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Mob;discard()V", shift = At.Shift.AFTER),
        slice = @Slice(from = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Mob;removeWhenFarAway(D)Z")), require = 2)
    private void cir$distanceDespawn(CallbackInfo ci) {
        ScoutTracking.despawned((Mob) (Object) this);
    }
}
