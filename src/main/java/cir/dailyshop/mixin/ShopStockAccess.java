package cir.dailyshop.mixin;

import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "com.guoche.teyvatdelight.entity.katheryne.ShopBook$Stock", remap = false)
public interface ShopStockAccess {
    @Accessor("entries") Map<String, Object> cir$entries();
}
