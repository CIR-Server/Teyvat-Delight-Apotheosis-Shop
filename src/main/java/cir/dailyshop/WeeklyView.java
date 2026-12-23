package cir.dailyshop;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

/** A player-specific extension of the existing Katheryne commission snapshot. */
public record WeeklyView(long week, int bonusClaims, int pots, boolean materialPaid, boolean specialtyPaid,
                         int invaders, int minutes, String specialty, String material, int materialCount, int specialtyCount,
                         boolean claimed, int hoursLeft, String prize, Integer earnedMask) {
    public static final String TAB = "cir_daily_shop:weekly";
    public static final int ACTION = 214;
    public static final int MATERIAL = 2, SPECIALTY = 3, TWO_HOURS = 5, SIX_HOURS = 6;
    public static final int ROWS = 7, CLAIM = 7, REQUIRED = 10;
    public static final int FIRST_ROW_CLAIM = CLAIM + 1;
    public static final int GEMS_PER_POINT = 10;
    public static final int WEEKLY_GEMS = 160, WEEKLY_MORA = 100, WEEKLY_SPECIALTIES = 10;
    private static final Gson JSON = new Gson();

    public int target(int row) {
        return switch (row) {
            case 0, SPECIALTY, 4 -> 5;
            case 1 -> 10;
            case MATERIAL -> 16;
            case TWO_HOURS -> 120;
            case SIX_HOURS -> 360;
            default -> throw new IllegalArgumentException();
        };
    }

    public int progress(int row) {
        return switch (row) {
            case 0 -> bonusClaims;
            case 1 -> pots;
            case MATERIAL -> materialPaid ? target(row) : materialCount;
            case SPECIALTY -> specialtyPaid ? target(row) : specialtyCount;
            case 4 -> invaders;
            case TWO_HOURS, SIX_HOURS -> Math.min(minutes, target(row));
            default -> throw new IllegalArgumentException();
        };
    }

    public static int award(int row) {
        return switch (row) {
            case 0, TWO_HOURS -> 3;
            case SIX_HOURS -> 5;
            case 1, MATERIAL -> 1;
            case SPECIALTY, 4 -> 2;
            default -> throw new IllegalArgumentException();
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

    public record Envelope(WeeklyView cirWeekly, String cirWeeklyNotice) {}

    public String attach(Gson gson, Object commissions, String notice) {
        JsonObject root = gson.toJsonTree(commissions).getAsJsonObject();
        root.add("cirWeekly", JSON.toJsonTree(this));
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
