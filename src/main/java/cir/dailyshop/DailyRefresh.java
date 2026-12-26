package cir.dailyshop;

import com.guoche.teyvatdelight.entity.katheryne.CommissionBook.Instance;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook.State;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

public final class DailyRefresh {
    private DailyRefresh() {}

    public enum Result { SUCCESS, STALE, EMPTY }

    public interface Draw {
        boolean cir$replace(ServerPlayer player, State state, int index, Usage usage);
    }

    // Stored with the player's book. A row's UUID follows it through sorting and settlement.
    public record Swap(String discardedTemplate, String replacementId) {}
    public record Usage(long cycle, List<Swap> swaps) {
        public boolean discarded(String template) {
            for (var swap : swaps) if (template.equals(swap.discardedTemplate())) return true;
            return false;
        }

        private String status(Instance quest) {
            if (quest.done || quest.important || quest.urgent || quest.submitted || quest.protectedProgress()) return "locked";
            for (var swap : swaps) if (quest.id.equals(swap.replacementId())) return "used";
            return swaps.size() >= DailyRefreshView.LIMIT ? "limit" : "ready";
        }
    }

    public static long cycle(ServerPlayer player) {
        var shop = ShopDefinitions.get("daily_shop");
        return shop == null ? Long.MIN_VALUE : ShopDefinitions.cycle(player.server, shop);
    }

    private static Usage usage(State state, long day) {
        Usage saved = ((DailyBoard.Storage) (Object) state).cir$usage();
        return saved == null || day > saved.cycle() ? new Usage(day, List.of()) : saved;
    }

    public static DailyRefreshView view(ServerPlayer player) {
        if (!CommissionConfig.runtimeValid) return null;
        var state = KatheryneData.get(player.server).commissions.conditionState(player);
        return state == null ? null : view(state, cycle(player));
    }

    static DailyRefreshView view(State state, long day) {
        if (day == Long.MIN_VALUE) return null;
        Usage usage = usage(state, day);
        var rows = new LinkedHashMap<String, String>();
        for (var q : state.quests) rows.put(q.id, usage.status(q));
        return new DailyRefreshView(day, Math.max(0, DailyRefreshView.LIMIT - usage.swaps().size()), rows);
    }

    public static Result reroll(ServerPlayer player, String id, long revision, long expectedDay) {
        if (!CommissionConfig.runtimeValid || expectedDay == Long.MIN_VALUE || cycle(player) != expectedDay) return Result.STALE;
        var data = KatheryneData.get(player.server);
        var state = data.commissionState(player);
        return apply(player, state, id, revision, expectedDay, (Draw) (Object) data.commissions);
    }

    static Result apply(ServerPlayer player, State state, String id, long revision, long day, Draw draw) {
        if (state.revision != revision) return Result.STALE;
        Usage usage = usage(state, day);
        for (int i = 0; i < state.quests.size(); i++) {
            Instance q = state.quests.get(i);
            if (!q.id.equals(id)) continue;
            if (!"ready".equals(usage.status(q))) return Result.STALE;
            if (!draw.cir$replace(player, state, i, usage)) return Result.EMPTY;
            var swaps = new ArrayList<>(usage.swaps());
            swaps.add(new Swap(q.template, state.quests.get(i).id));
            ((DailyBoard.Storage) (Object) state).cir$usage(new Usage(usage.cycle(), swaps));
            return Result.SUCCESS;
        }
        return Result.STALE;
    }
}
