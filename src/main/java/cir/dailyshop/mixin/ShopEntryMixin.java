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
    @Unique private long cir$untilMs;
    @Unique private long cir$gemTicks;

    @Override public long cir$lockedUntil() { return cir$untilMs; }
    @Override public long cir$pausedGemTicks() { return cir$gemTicks; }
    @Override public void cir$hold(long until, long pausedGemTicks) {
        cir$untilMs = until;
        cir$gemTicks = pausedGemTicks;
    }
    @Override public boolean cir$isPerfect() {
        return rolled != null && rolled.size() == 1 && rolled.getFirst().get(Apoth.Components.PURITY) == Purity.PERFECT;
    }
}
