package cir.dailyshop;

import java.util.Map;

/** A capability sent only by servers supporting individual daily rerolls. */
public record DailyRefreshView(long cycle, int remaining, Map<String, String> rows) {
    public static final int ACTION = 216, LIMIT = 2;

    public String status(String questId) {
        return rows.getOrDefault(questId, "locked");
    }
}
