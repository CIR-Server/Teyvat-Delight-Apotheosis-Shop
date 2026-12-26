package cir.dailyshop.mixin;

import cir.dailyshop.DailyBoard;
import cir.dailyshop.DailyRefresh;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook.State;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig.Template;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CommissionBook.class, remap = false)
abstract class DailyBoardMixin implements DailyRefresh.Draw {
    @Shadow private int add(ServerPlayer player, State state, int amount, long cycle) { throw new AssertionError(); }
    @Shadow private void change(State state) { throw new AssertionError(); }

    @Shadow private static boolean eligible(ServerPlayer p, State s, Template t) { throw new AssertionError(); }
    @Shadow private static Template select(ServerPlayer p, State s, List<Template> pool) { throw new AssertionError(); }
    @Shadow private void accept(ServerPlayer p, State s, Template t, long cycle) { throw new AssertionError(); }

    @Override
    public boolean cir$replace(ServerPlayer player, State state, int index, DailyRefresh.Usage usage) {
        // Check the actual book with one free slot. Restore the row even when a condition rejects the draw.
        List<Template> pool = new ArrayList<>();
        var old = state.quests.remove(index);
        try {
            for (Template t : CommissionConfig.settings().templates()) {
                if (t.important() || t.urgent() || old.template.equals(t.id()) || usage.discarded(t.id())
                        || DailyBoard.contains(state, t.id())) continue;
                if (eligible(player, state, t)) pool.add(t);
            }
        } finally {
            state.quests.add(index, old);
        }
        if (pool.isEmpty()) return false;

        // The parent's accept() can evict rows. Draw into an isolated book, keeping normal rotation,
        // objective generation, stat baselines and weights. Commit exactly one row on success.
        State draft = new State();
        draft.lastAcceptedOrder = state.lastAcceptedOrder;
        draft.rotation.addAll(state.rotation);
        for (var e : state.targetRotation.entrySet()) draft.targetRotation.put(e.getKey(), new ArrayList<>(e.getValue()));
        Template choice = select(player, draft, pool);
        accept(player, draft, choice, state.cycle);
        state.quests.set(index, draft.quests.getFirst());
        state.lastAcceptedOrder = draft.lastAcceptedOrder;
        state.acceptedTemplates.add(choice.id());
        state.rotation = draft.rotation;
        state.targetRotation = draft.targetRotation;
        change(state);
        return true;
    }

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
