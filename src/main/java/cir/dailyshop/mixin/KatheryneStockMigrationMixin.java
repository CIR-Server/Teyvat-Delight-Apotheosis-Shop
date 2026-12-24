package cir.dailyshop.mixin;

import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = KatheryneData.class, remap = false)
abstract class KatheryneStockMigrationMixin {
    @Unique private static final String cir$format = "cir_daily_shop:stock_format";

    // Beta-3 already wrote format 1. Reset its ledger only on the first release load.
    @Unique private static final int cir$releaseFormat = 2;

    // This world ledger contains all players, including offline ones. A fresh book lets the
    // parent mod generate commissions and stock lazily using the current game day and player.
    @Inject(method = "load", at = @At("HEAD"), cancellable = true)
    private static void cir$resetTestLedger(CompoundTag tag, HolderLookup.Provider registries,
                                             CallbackInfoReturnable<KatheryneData> result) {
        if (tag.getInt(cir$format) >= cir$releaseFormat) return;
        KatheryneData fresh = new KatheryneData();
        fresh.setDirty();
        result.setReturnValue(fresh);
    }

    @Inject(method = "save", at = @At("RETURN"))
    private void cir$markRelease(CompoundTag tag, HolderLookup.Provider registries,
                                 CallbackInfoReturnable<CompoundTag> result) {
        result.getReturnValue().putInt(cir$format, cir$releaseFormat);
    }
}
