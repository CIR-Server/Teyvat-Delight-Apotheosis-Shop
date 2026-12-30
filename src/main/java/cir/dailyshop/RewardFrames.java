package cir.dailyshop;

import com.guoche.teyvatdelight.entity.katheryne.CommissionBook.Snapshot;

/** Per open menu. A packet that updates inventory or clocks need not invalidate an earned reward. */
public final class RewardFrames {
    public static final int DAILY_BONUS = 3, DAILY_ROW = 7;
    private long sent, rules, day, dailySince;
    private Snapshot daily;
    private WeeklyView weekly;
    // One slot per task plus the weekly bundle. Zero means the reward was not offered.
    private final long[] offeredSince = new long[WeeklyView.ROWS + 1];

    public void sent(long frame, long config, long cycle, Snapshot board, WeeklyView missions) {
        boolean continuous = frame == sent + 1 && rules == config;
        if (!continuous || day != cycle || daily == null || board == null
                || daily.revision() != board.revision() || daily.offset() != board.offset()) {
            dailySince = frame;
        }
        boolean sameWeek = continuous && weekly != null && missions != null
            && weekly.actionId().equals(missions.actionId()) && weekly.prize().equals(missions.prize());
        for (int i = 0; i < offeredSince.length; i++) {
            boolean ready = missions != null && (i == WeeklyView.ROWS
                ? missions.points() >= WeeklyView.REQUIRED && !missions.claimed()
                : missions.done(i) && !missions.rewardClaimed(i));
            if (!ready) offeredSince[i] = 0;
            else if (!sameWeek || offeredSince[i] == 0) offeredSince[i] = frame;
        }
        sent = frame;
        rules = config;
        day = cycle;
        daily = board;
        weekly = missions;
    }

    public boolean daily(long click, long frame, long config, long cycle, long revision, int kind, String id) {
        if (click <= 0 || click < dailySince || click >= frame || sent != frame || config != rules
                || day != cycle || daily == null || daily.revision() != revision) return false;
        if (kind == DAILY_BONUS) return daily.claimable() > 0;
        if (kind != DAILY_ROW) return false;
        for (var quest : daily.quests()) {
            if (quest.id().equals(id)) return quest.ready() && !quest.done();
        }
        return false;
    }

    public boolean weekly(long click, long frame, long config, int action, String key) {
        if (click <= 0 || click >= frame || sent != frame || config != rules
                || weekly == null || !weekly.actionId().equals(key)) return false;
        int slot;
        if (action == WeeklyView.CLAIM) slot = WeeklyView.ROWS;
        else if (action >= WeeklyView.FIRST_ROW_CLAIM && action < WeeklyView.FIRST_ROW_CLAIM + WeeklyView.ROWS)
            slot = action - WeeklyView.FIRST_ROW_CLAIM;
        else return false;
        return offeredSince[slot] > 0 && click >= offeredSince[slot];
    }
}
