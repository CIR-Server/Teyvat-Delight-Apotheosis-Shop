package cir.dailyshop.mixin;

import cir.dailyshop.DailyShopClock;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ShopDefinitions.class, remap = false)
abstract class DailyShopClockMixin {
    // Both stock and menu revision checks must use exactly the same effective cycle.
    @ModifyReturnValue(method = "cycle", at = @At("RETURN"))
    private static long cir$dailyCycle(long raw, MinecraftServer server, ShopDefinitions.Shop shop) {
        return DailyShopClock.cycle(server, shop, raw);
    }
}

@Mixin(ServerLevel.class)
abstract class ShopTimeSetMixin {
    @Inject(method = "setDayTime", at = @At("HEAD"))
    private void cir$clockRewind(long time, CallbackInfo ci) {
        DailyShopClock.beforeTimeSet((ServerLevel) (Object) this, time);
    }
}
