package cir.dailyshop;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.Map;
import java.util.Set;

/** A player-specific extension of the existing Katheryne commission snapshot. */
public record WeeklyView(long week, int bonusClaims, int pots, boolean materialPaid, boolean specialtyPaid,
                         int invaders, int minutes, String specialty, String material, int materialCount, int specialtyCount,
                         boolean claimed, int hoursLeft, String prize, Integer earnedMask, long cycleWeek,
                         Boolean specialtyRerolled, long weekEndsAt) {
    public static final String TAB = "cir_daily_shop:weekly";
    public static final int ACTION = 214;
    public static final int BONUS = 0, MATERIAL = 2, SPECIALTY = 3, INVADERS = 4, TWO_HOURS = 5, SIX_HOURS = 6;
    public static final int ROWS = 7, CLAIM = 7, REQUIRED = 10;
    public static final int FIRST_ROW_CLAIM = CLAIM + 1;
    public static final int REROLL_SPECIALTY = FIRST_ROW_CLAIM + ROWS;
    public static final int GEMS_PER_POINT = 10;
    public static final int WEEKLY_GEMS = 160, WEEKLY_MORA = 100, WEEKLY_SPECIALTIES = 10, WEEKLY_CARDS = 1;
    private static final Gson JSON = new Gson();

    // A reset previews next week's missions without changing the calendar deadline.
    // Neither a pre-reset click nor a click from the future calendar week may be reused.
    public String actionId() {
        String cycle = cycleWeek > week ? week + "/" + cycleWeek : Long.toString(week);
        // Reject a queued submission for the previous item even if the player owns both.
        return Boolean.TRUE.equals(specialtyRerolled) ? cycle + "/r" : cycle;
    }

    public boolean canRerollSpecialty() {
        // Servers predating this action omit the flag from the weekly snapshot.
        return !specialtyPaid && Boolean.FALSE.equals(specialtyRerolled);
    }

    public int target(int row) {
        return switch (row) {
            case BONUS, SPECIALTY, INVADERS -> 5;
            case 1 -> 10;
            case MATERIAL -> 16;
            case TWO_HOURS -> 120;
            case SIX_HOURS -> 360;
            default -> throw new IllegalArgumentException();
        };
    }

    public int progress(int row) {
        return switch (row) {
            case BONUS -> bonusClaims;
            case 1 -> pots;
            case MATERIAL -> materialPaid ? target(row) : materialCount;
            case SPECIALTY -> specialtyPaid ? target(row) : specialtyCount;
            case INVADERS -> invaders;
            case TWO_HOURS, SIX_HOURS -> Math.min(minutes, target(row));
            default -> throw new IllegalArgumentException();
        };
    }

    public static int award(int row) {
        return switch (row) {
            case BONUS, TWO_HOURS -> 3;
            case SIX_HOURS -> 5;
            case 1, MATERIAL -> 1;
            case SPECIALTY, INVADERS -> 2;
            default -> throw new IllegalArgumentException();
        };
    }

    public static int shopRefreshCards(int row) {
        return switch (row) {
            case BONUS -> 5;
            case TWO_HOURS -> 1;
            case SIX_HOURS -> 4;
            default -> 0;
        };
    }

    public boolean done(int row) {
        return switch (row) {
            case MATERIAL -> materialPaid;
            case SPECIALTY -> specialtyPaid;
            default -> progress(row) >= target(row);
        };
    }

    public static int claimAction(int row) {
        if (row < 0 || row >= ROWS) throw new IllegalArgumentException("Invalid mission");
        return FIRST_ROW_CLAIM + row;
    }

    public boolean rewardClaimed(int row) {
        // A beta.1 server sends no mask and has already paid every completed mission.
        return done(row) && (earnedMask == null || (earnedMask & (1 << row)) != 0);
    }

    public boolean needsSubmission(int row) {
        return (row == MATERIAL || row == SPECIALTY) && !done(row);
    }

    public int points() {
        int result = 0;
        for (int row = 0; row < ROWS; row++) if (done(row)) result += award(row);
        return result;
    }

    public record Envelope(WeeklyView cirWeekly, String cirWeeklyNotice, DailyRefreshView cirDailyRefresh,
                           Set<String> cirShopLocks, GuildView cirGuild, Long cirShopCycle, boolean cirClosingSale,
                           Map<String, Long> cirLockDeadlines, long cirLockTime) {}

    public String attach(Gson gson, Object commissions, String notice, DailyRefreshView refresh,
                         Set<String> locks) {
        return attach(gson, commissions, notice, refresh, locks, null);
    }

    public String attach(Gson gson, Object commissions, String notice, DailyRefreshView refresh,
                         Set<String> locks, GuildView guild) {
        return attach(gson, commissions, notice, refresh, locks, guild, null, false, Map.of(), 0L);
    }

    public String attach(Gson gson, Object commissions, String notice, DailyRefreshView refresh,
                         Set<String> locks, GuildView guild, Long shopCycle, boolean closingSale,
                         Map<String, Long> deadlines, long lockTime) {
        JsonObject root = gson.toJsonTree(commissions).getAsJsonObject();
        if (shopCycle != null) root.addProperty("cirShopCycle", shopCycle);
        if (closingSale) root.addProperty("cirClosingSale", true);
        if (guild != null) root.add("cirGuild", JSON.toJsonTree(guild));
        root.add("cirWeekly", JSON.toJsonTree(this));
        root.add("cirShopLocks", JSON.toJsonTree(locks));
        if (!deadlines.isEmpty()) root.add("cirLockDeadlines", JSON.toJsonTree(deadlines));
        // Share the clock sampled on send with the weekly timer, even when no offer is locked.
        if (lockTime > 0) root.addProperty("cirLockTime", lockTime);
        if (refresh != null) root.add("cirDailyRefresh", JSON.toJsonTree(refresh));
        if (!notice.isEmpty()) root.addProperty("cirWeeklyNotice", notice);
        return gson.toJson(root);
    }

    public static Envelope read(String commissions) {
        if (commissions == null || commissions.isEmpty()) return null;
        try {
            Envelope value = JSON.fromJson(commissions, Envelope.class);
            return value == null || value.cirWeekly() == null ? null : value;
        } catch (JsonParseException ignored) {
            return null;
        }
    }
}
