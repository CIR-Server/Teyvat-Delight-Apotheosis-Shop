package cir.dailyshop.mixin;

import cir.dailyshop.ActiveInput;
import net.minecraft.Util;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ActiveInputMixin implements ActiveInput {
    @Unique private long cir$interaction = Long.MIN_VALUE;

    @Override public long cir$lastInteraction() { return cir$interaction; }
    @Override public void cir$interact() { cir$interaction = Util.getMillis(); }

    // Use the main-thread action sites. Chat, rotation, idle swings and statistics requests do not count.
    @Inject(method = {"handlePlayerAction", "handleUseItemOn", "handleUseItem", "handleInteract",
        "handleContainerClick", "handlePlaceRecipe", "handleContainerButtonClick", "updateSignText"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"),
        require = 8)
    private void cir$recordInteraction(CallbackInfo ci) {
        cir$interact();
    }
}
