package cir.dailyshop;

import com.guoche.teyvatdelight.entity.katheryne.CommissionBook.Instance;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook.State;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** One four-slot board per game day. Lifetime statistics and earned bonuses are independent. */
public final class DailyBoard {
    public static final int SIZE = 4;
    private DailyBoard() {}

    // Persist already-earned overflow from old worlds in the same per-player book.
    public interface Storage {
        List<Instance> cir$reserve();
        void cir$reserve(List<Instance> quests);
        DailyRefresh.Usage cir$usage();
        void cir$usage(DailyRefresh.Usage usage);
    }

    public static boolean enabled() {
        var cfg = CommissionConfig.settings();
        return cfg.dailyCount() == SIZE && cfg.limit() == SIZE && cfg.milestoneEvery() == SIZE
            && cfg.refreshTime() > 0 && cfg.durationTicks() == -1;
    }

    public static Instance replaceable(State s) {
        for (var q : s.quests) {
            if (!q.important && !q.urgent && !q.done && !q.submitted && !q.protectedProgress()
                    && q.objectives.stream().noneMatch(o -> o.progress > 0)) return q;
        }
        return null;
    }

    public static boolean contains(State s, String template) {
        for (var q : s.quests) if (q.template.equals(template)) return true;
        return false;
    }

    private static boolean malformed(List<Instance> quests) {
        if (quests.size() > SIZE) return true;
        for (int i = 1; i < quests.size(); i++) {
            for (int k = 0; k < i; k++) {
                if (quests.get(i).template.equals(quests.get(k).template)) return true;
            }
        }
        return false;
    }

    private static int priority(Instance q) {
        if (q.done) return 5;
        if (q.submitted || q.protectedProgress()) return 4;
        if (q.important || q.urgent) return 3;
        return 1;
    }

    private static double progress(Instance q) {
        double completed = 0;
        for (var o : q.objectives) completed += (double) o.progress / Math.max(1, o.count);
        return completed;
    }

    public static boolean prepare(State s, boolean refresh) {
        Storage storage = (Storage) (Object) s;
        var reserve = storage.cir$reserve();
        if (!refresh && reserve != null && !malformed(s.quests)) return false;
        if (reserve == null) {
            reserve = new ArrayList<>();
            storage.cir$reserve(reserve);
        }
        // Ordinary expired entries have already been removed by the parent on a natural rollover.
        if (refresh) {
            if (s.cycle == Long.MIN_VALUE) reserve.clear(); // reset card or first visit
            s.quests.removeIf(q -> q.done || (!q.important && !q.submitted && !q.protectedProgress()));
            s.quests.addAll(reserve);
            reserve.clear();
        }
        // Four previous settlements already generated a bonus, even if two were from
        // the same template. Don't use the repaired display count to issue a second one.
        boolean alreadySettled = s.quests.stream().filter(q -> q.done).count() >= SIZE;
        if (malformed(s.quests)) {
            var candidates = new ArrayList<>(s.quests);
            candidates.sort(Comparator.comparingInt(DailyBoard::priority)
                .thenComparingDouble(DailyBoard::progress).reversed());
            s.quests.clear();
            for (var q : candidates) {
                if (contains(s, q.template)) {
                    // Distinct item turn-ins cost the player items. Do not pay twice for a
                    // single combat event or for two copies of the very same serialized row.
                    if (!q.done && q.submitted && s.quests.stream().noneMatch(kept -> kept.id.equals(q.id))
                            && reserve.stream().noneMatch(held -> held.id.equals(q.id))) reserve.add(q);
                    continue;
                }
                if (s.quests.size() < SIZE) s.quests.add(q);
                else if (!q.done && (q.submitted || q.protectedProgress())) reserve.add(q);
            }
        }
        if (s.milestoneEvery == SIZE) {
            s.remainder = alreadySettled ? 0 : (int) s.quests.stream().filter(q -> q.done).count();
        }
        return true;
    }
}
