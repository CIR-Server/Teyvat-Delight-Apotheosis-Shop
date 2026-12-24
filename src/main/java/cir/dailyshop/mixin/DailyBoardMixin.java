package cir.dailyshop.mixin;

import cir.dailyshop.DailyBoard;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook.State;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig.Template;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CommissionBook.class, remap = false)
abstract class DailyBoardMixin {
    @Shadow private int add(ServerPlayer player, State state, int amount, long cycle) { throw new AssertionError(); }
    @Shadow private void change(State state) { throw new AssertionError(); }

    // Run after the parent's expiration checks and before it evaluates urgent assignments.
    @WrapOperation(method = "state(Lnet/minecraft/server/level/ServerPlayer;Lcom/guoche/teyvatdelight/entity/katheryne/KatheryneData$Quest;Ljava/util/List;)Lcom/guoche/teyvatdelight/entity/katheryne/CommissionBook$State;", at = @At(value = "INVOKE",
        target = "Lcom/guoche/teyvatdelight/entity/katheryne/CommissionBook;dispatchUrgent(Lnet/minecraft/server/level/ServerPlayer;Lcom/guoche/teyvatdelight/entity/katheryne/CommissionBook$State;J)I"),
        require = 1, allow = 1)
    private int cir$prepare(CommissionBook book, ServerPlayer player, State s, long cycle, Operation<Integer> original) {
        boolean refresh = s.cycle == Long.MIN_VALUE || cycle > s.cycle;
        boolean changed = DailyBoard.enabled() && DailyBoard.prepare(s, refresh);
        int issued = original.call(book, player, s, cycle);
        if (changed && !refresh) {
            // On a new day state() already draws. A repaired same-day board needs its vacant slots filled.
            if (s.quests.size() < DailyBoard.SIZE) add(player, s, DailyBoard.SIZE - s.quests.size(), cycle);
            change(s);
        }
        return issued;
    }

    @Inject(method = "refresh", at = @At("HEAD"))
    private void cir$manualRefresh(ServerPlayer player, State s, CallbackInfoReturnable<Integer> callback) {
        if (DailyBoard.enabled()) DailyBoard.prepare(s, true);
    }

    @Inject(method = "eligible", at = @At("HEAD"), cancellable = true)
    private static void cir$distinctSlots(ServerPlayer player, State s, Template t, CallbackInfoReturnable<Boolean> callback) {
        if (!DailyBoard.enabled()) return;
        if (DailyBoard.contains(s, t.id()) || (s.quests.size() >= DailyBoard.SIZE
                && (!t.urgent() || DailyBoard.replaceable(s) == null))) callback.setReturnValue(false);
    }

    @Inject(method = "accept", at = @At("HEAD"))
    private void cir$urgentSlot(ServerPlayer player, State s, Template t, long cycle, CallbackInfo callback) {
        if (t.urgent() && s.quests.size() == DailyBoard.SIZE && DailyBoard.enabled()) {
            s.quests.remove(DailyBoard.replaceable(s));
        }
    }

    // Completed rows stay visible and occupy slots until the next game day.
    @Inject(method = "cleanCompleted", at = @At("HEAD"), cancellable = true)
    private static void cir$keepSettled(State s, int remaining, CallbackInfo callback) {
        if (DailyBoard.enabled()) callback.cancel();
    }
}
