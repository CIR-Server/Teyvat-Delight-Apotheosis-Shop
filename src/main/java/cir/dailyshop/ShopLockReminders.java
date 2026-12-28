package cir.dailyshop;

import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntConsumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Transient, server-thread-only reminders. Never roll shop stock just to read a lock. */
public final class ShopLockReminders {
    private static final long LOGIN_DELAY = 10_000L;
    private static final long MINUTE = 60_000L;
    private static final long INTERVAL = 15 * MINUTE;
    private final Map<UUID, Schedule> pending = new HashMap<>();
    private long nextCheck = Long.MAX_VALUE;

    void login(UUID player, long now) {
        long first = now + LOGIN_DELAY;
        pending.put(player, new Schedule(first));
        nextCheck = Math.min(nextCheck, first);
    }

    void logout(UUID player) {
        pending.remove(player);
    }

    public static void changed(ServerPlayer player) {
        if (!ActivePlaytime.human(player)) return;
        WeeklyTasks.lockReminders(player.server).reschedule(player.getUUID(), System.currentTimeMillis());
    }

    private void reschedule(UUID player, long now) {
        var schedule = pending.computeIfAbsent(player, ignored -> new Schedule(now));
        schedule.due = Math.max(now, schedule.firstCheck);
        nextCheck = Math.min(nextCheck, schedule.due);
    }

    void tick(MinecraftServer server, long now) {
        if (now < nextCheck) return;
        nextCheck = Long.MAX_VALUE;
        var iterator = pending.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            var schedule = entry.getValue();
            if (schedule.due <= now) {
                var player = server.getPlayerList().getPlayer(entry.getKey());
                if (player == null || !ActivePlaytime.human(player)) {
                    iterator.remove();
                    continue;
                }
                var stock = (PerfectGemStock) (Object) KatheryneData.get(server).stores;
                var locks = ShopLockView.deadlines(stock.cir$dailyEntries(player), now);
                schedule.update(locks.values(), now, minutes -> player.sendSystemMessage(
                    Component.translatable("gui.cir_daily_shop.lock.reminder", minutes)));
                if (schedule.due == Long.MAX_VALUE) {
                    iterator.remove();
                    continue;
                }
            }
            nextCheck = Math.min(nextCheck, schedule.due);
        }
    }

    static final class Schedule {
        final long firstCheck;
        long due;
        private Map<Long, Long> repeats = Map.of();
        private final Map<Integer, Long> announced = new HashMap<>();

        Schedule(long firstCheck) {
            this.firstCheck = this.due = firstCheck;
        }

        void update(Collection<Long> deadlines, long now, IntConsumer notify) {
            due = Long.MAX_VALUE;
            var next = new HashMap<Long, Long>();
            // Locks bought seconds apart can enter the same displayed minute on different ticks.
            announced.values().removeIf(time -> time <= now - MINUTE);
            for (long until : deadlines) {
                if (until <= now) continue;
                long remaining = until - now;
                if (!ShopLockView.renewable(remaining)) {
                    due = Math.min(due, until - ShopLockView.RENEW_MS + 1);
                    continue;
                }
                long reminder = repeats.getOrDefault(until, now);
                if (reminder <= now) {
                    int minutes = (int) Math.ceilDiv(remaining, MINUTE);
                    if (announced.putIfAbsent(minutes, now) == null) notify.accept(minutes);
                    reminder = now + INTERVAL;
                }
                // Keep the last interval until expiry. Changing a different lock must not repeat it.
                next.put(until, reminder);
                due = Math.min(due, Math.min(reminder, until));
            }
            repeats = next;
        }
    }
}
