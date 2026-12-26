package cir.dailyshop.mixin;

import cir.dailyshop.DailyBoard;
import cir.dailyshop.DailyRefresh;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = CommissionBook.State.class, remap = false)
abstract class DailyBoardStateMixin implements DailyBoard.Storage {
    // Null means this saved board predates the four-slot migration. The book uses Gson.
    @Unique private List<CommissionBook.Instance> cir$heldCommissions;

    @Unique private DailyRefresh.Usage cir$dailyRerolls;

    @Override public DailyRefresh.Usage cir$usage() { return cir$dailyRerolls; }
    @Override public void cir$usage(DailyRefresh.Usage usage) { cir$dailyRerolls = usage; }
    @Override public List<CommissionBook.Instance> cir$reserve() { return cir$heldCommissions; }
    @Override public void cir$reserve(List<CommissionBook.Instance> quests) { cir$heldCommissions = quests; }
}
