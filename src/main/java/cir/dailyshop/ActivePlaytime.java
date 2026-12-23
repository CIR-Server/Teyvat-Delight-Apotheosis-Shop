package cir.dailyshop;

import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Server-owned round robin. The tick clock only schedules probes, never measures playtime. */
final class ActivePlaytime {
    private static final long IDLE_MS = 600_000L;
    private static final int INTERVAL = 20, BUDGET = 2;
    private static final String PARTIAL = "cir_daily_shop:active_ms_remainder";
    private final LinkedHashMap<UUID, Session> queue = new LinkedHashMap<>();
    private long tick;

    static boolean human(ServerPlayer player) {
        // Both /player bots and shadow replacements use CarpetPlayer, with the real account's UUID for shadow.
        return !player.isFakePlayer() && !player.getClass().getName().equals("neoforge_carpet.player.CarpetPlayer");
    }

    void login(ServerPlayer player) {
        if (human(player)) queue.putLast(player.getUUID(), new Session(player, Util.getMillis(), tick + INTERVAL));
    }

    void respawn(ServerPlayer player) {
        if (!human(player)) return;
        Session session = queue.get(player.getUUID());
        if (session == null) {
            login(player);
            return;
        }
        session.player = player;
        session.position = player.position();
        session.changeMode(player.isSpectator(), Util.getMillis(), System.currentTimeMillis());
    }

    void changedMode(ServerPlayer player) {
        Session session = queue.get(player.getUUID());
        if (session != null && session.player == player) {
            session.changeMode(player.isSpectator(), Util.getMillis(), System.currentTimeMillis());
        }
    }

    void logout(ServerPlayer player) {
        Session session = queue.get(player.getUUID());
        if (session == null || session.player != player) return;
        queue.remove(player.getUUID());
        session.finish(Util.getMillis(), System.currentTimeMillis());
        player.getPersistentData().putInt(PARTIAL, session.remainder);
    }

    void advance() {
        tick++;
        for (int i = 0; i < BUDGET; i++) {
            var first = queue.firstEntry();
            if (first == null || first.getValue().due > tick) return;
            Session session = first.getValue();
            queue.putLast(first.getKey(), session);
            session.due = tick + INTERVAL;
            session.probe(Util.getMillis(), System.currentTimeMillis());
        }
    }

    private static final class Session {
        ServerPlayer player;
        Vec3 position;
        long due, cursor, activeUntil;
        boolean spectator;
        int remainder;

        Session(ServerPlayer player, long now, long due) {
            this.player = player;
            this.due = due;
            position = player.position();
            spectator = player.isSpectator();
            cursor = now;
            activeUntil = now + IDLE_MS;
            remainder = Math.clamp(player.getPersistentData().getInt(PARTIAL), 0, 999);
        }

        void changeMode(boolean next, long now, long wall) {
            if (next == spectator) return;
            finish(now, wall);
            spectator = next;
            cursor = now;
            activeUntil = now + IDLE_MS;
        }

        void probe(long now, long wall) {
            boolean watching = player.isSpectator();
            if (watching != spectator) {
                // An external mod changed modes without setGameMode. Discard the uncertain interval.
                spectator = watching;
                cursor = now;
                activeUntil = now + IDLE_MS;
            }
            if (spectator) return;
            Vec3 next = player.position();
            boolean moved = player.isPassenger() ? player.xxa != 0 || player.zza != 0
                : position.distanceToSqr(next) > 1.0E-6;
            position = next;
            finish(now, wall);
            if (moved) activeUntil = now + IDLE_MS;
        }

        void finish(long now, long wall) {
            if (spectator || now <= cursor) return;
            // Clip at the idle boundary, even if a lag spike or a long queue spans that boundary.
            long interaction = player.connection instanceof ActiveInput input
                ? input.cir$lastInteraction() : Long.MIN_VALUE;
            long end = Math.min(now, activeUntil);
            if (end > cursor) credit(cursor, end, now, wall);
            if (interaction > cursor && interaction <= now) {
                activeUntil = interaction + IDLE_MS;
                long start = Math.max(interaction, end);
                long resumed = Math.min(now, activeUntil);
                if (resumed > start) credit(start, resumed, now, wall);
            }
            cursor = now;
        }

        private void credit(long start, long end, long now, long wall) {
            long elapsed = end - start;
            long total = elapsed + remainder;
            remainder = (int) (total % 1000L);
            WeeklyStats.activeSeconds(player, (int) (total / 1000L));
            WeeklyTasks.active(player, wall, now - end, elapsed);
        }
    }
}
