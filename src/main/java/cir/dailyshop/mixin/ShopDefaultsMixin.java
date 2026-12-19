package cir.dailyshop.mixin;

import cir.dailyshop.ShopDefaults;
import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.guoche.teyvatdelight.entity.katheryne.KatheryneContentFormat", remap = false)
public abstract class ShopDefaultsMixin {
    @ModifyReturnValue(method = "checked", at = @At("RETURN"), remap = false)
    private static JsonObject cir$adaptStock(JsonObject canonical, String category, Map.Entry<String, JsonObject> entry) {
        return "shops".equals(category) ? ShopDefaults.prepare(entry.getKey(), canonical) : canonical;
    }
}
