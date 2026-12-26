package cir.dailyshop.mixin;

import cir.dailyshop.ShopLockView;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = "com.guoche.teyvatdelight.entity.katheryne.ShopBook$Entry", remap = false)
abstract class ShopEntryMixin implements ShopLockView.Entry {
    @Shadow List<ItemStack> rolled;
    @Unique private boolean cir$held;

    @Override public boolean cir$isHeld() { return cir$held; }
    @Override public void cir$hold(boolean value) { cir$held = value; }
    @Override public boolean cir$isPerfect() {
        return rolled != null && rolled.size() == 1 && rolled.getFirst().get(Apoth.Components.PURITY) == Purity.PERFECT;
    }
}
