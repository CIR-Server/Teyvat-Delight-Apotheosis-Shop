package cir.test;

import cir.dailyshop.GuildScout;
import cir.dailyshop.GuildView;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

final class GuildScoutTests {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    static void run(ServerLevel level) throws Exception {
        var advance = GuildScout.class.getDeclaredMethod("advance", ServerLevel.class);
        advance.setAccessible(true);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "scout-lower"));
        var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "scout-upper"));
        // Vertical separation tests dimension-wide scouting without loading another chunk.
        Vec3 origin = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 220).getCenter();
        player.setPos(origin);
        other.setPos(origin.add(0, 200, 0));
        var mobs = new ArrayList<Mob>();
        try {
            var boss = spawn(level, mobs, EntityType.WITHER, origin, 22.75, false);
            boss.setCustomName(Component.literal("§cTrial\nBoss"));
            var distant = spawn(level, mobs, EntityType.ZOMBIE, origin, 180.25, true);
            var targets = new ArrayList<UUID>();
            targets.add(boss.getUUID());
            for (int i = 1; i <= 25; ++i) {
                targets.add(spawn(level, mobs, EntityType.ZOMBIE, origin, 40 + i * 3, true).getUUID());
            }
            targets.add(distant.getUUID());

            spawn(level, mobs, EntityType.ZOMBIE, origin, 1, false);
            spawn(level, mobs, EntityType.ZOMBIE, origin, 2, false).getPersistentData().putBoolean("apoth.boss", false);
            spawn(level, mobs, EntityType.COW, origin, 3, true); // Marker alone cannot add an unregistered species.
            var dead = spawn(level, mobs, EntityType.ZOMBIE, origin, 4, true);
            var removed = spawn(level, mobs, EntityType.ZOMBIE, origin, 5, true);

            int loaded = level.getChunkSource().getLoadedChunksCount();
            long now = level.getGameTime();
            check(GuildScout.status(player).equals(GuildView.Report.IDLE), "Fresh viewer had a cached scan");
            check(GuildScout.request(player, 0).scanning() && GuildScout.status(player).until() == 0
                && GuildScout.completed(player) == null, "Scanning started with a result or an early cooldown");
            check(GuildScout.status(other).equals(GuildView.Report.IDLE) && GuildScout.request(other, 0).scanning(),
                "Scouting leaked the first player's state");
            advance.invoke(null, level);
            // Change the entity index after the initial snapshot and repeat the pending request.
            dead.setHealth(0);
            removed.discard();
            check(GuildScout.request(player, 24).scanning() && GuildScout.status(player).scanning()
                && GuildScout.completed(player) == null, "Repeated request interrupted a pending scan");
            for (int step = 0; step < 128 && (GuildScout.completed(player) == null
                    || GuildScout.completed(other) == null); ++step) {
                advance.invoke(null, level);
            }
            var lower = GuildScout.completed(player);
            var upper = GuildScout.completed(other);
            check(lower != null && upper != null, "Shared scan did not complete within 128 steps");
            check(level.getGameTime() == now && level.getChunkSource().getLoadedChunksCount() == loaded,
                "Scouting advanced time or loaded extra chunks");

            var rows = pages(player, lower, now);
            var reverse = pages(other, upper, now);
            check(rows.stream().map(GuildView.Threat::id).toList().equals(targets),
                "Wrong targets or lower player order: " + rows);
            check(reverse.stream().map(GuildView.Threat::id).toList().equals(targets.reversed()),
                "Wrong targets or upper player order: " + reverse);
            var hit = rows.getFirst();
            var pos = boss.blockPosition();
            check(hit.type().equals("minecraft:wither") && !hit.invader() && hit.distance() == 23
                    && hit.name().equals("Trial Boss"), "Boss name sanitization or distance rounding failed");
            check(hit.x() == pos.getX() && hit.y() == pos.getY() && hit.z() == pos.getZ(),
                "Scout marker must use the mob's block position");
            check(rows.getLast().invader() && rows.getLast().distance() == 180 && reverse.getFirst().distance() == 20
                && reverse.getLast().distance() == 177, "Distant invader or boss missing from viewer-specific results");

            // Reopen with the same UUID after the target moves. No rescan or cooldown extension.
            distant.moveTo(origin.add(0, 8, 0));
            var reopened = new FakePlayer(level, player.getGameProfile());
            reopened.setPos(other.position());
            check(GuildScout.request(reopened, 0).equals(lower)
                && GuildScout.request(reopened, 24).rows().getLast().distance() == 180
                && GuildScout.status(reopened).until() == now + 6000,
                "Reopening during cooldown lost the saved report or replaced it with a new scan");
            var nether = level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
            if (nether != null && nether != level) {
                var away = new FakePlayer(nether, player.getGameProfile());
                check(GuildScout.status(away).equals(GuildView.Report.IDLE),
                    "Cooldown or target list crossed dimensions");
            }
            // Use a synthetic request timestamp, without changing the level clock.
            var request = GuildScout.class.getDeclaredMethod("request", net.minecraft.server.level.ServerPlayer.class,
                int.class, long.class);
            request.setAccessible(true);
            check(request.invoke(null, player, 0, now + 5999).equals(lower), "Cooldown ended one tick early");
            check(request.invoke(null, player, 0, now + 6000).equals(GuildView.Report.BUSY),
                "Cooldown did not expire at 6000 ticks");
            for (int step = 0; step < 128 && GuildScout.completed(player) == null; ++step) advance.invoke(null, level);
            check(GuildScout.completed(player) != null && GuildScout.completed(player).rows().getFirst().id().equals(distant.getUUID())
                && GuildScout.request(other, 0).equals(upper), "Expired viewer did not get a new independent scan");
            System.out.println("[CIR test] Dimension-wide scouting, filters, two viewers, paging and 6000-tick cooldown passed");
        } finally {
            mobs.forEach(Mob::discard);
        }
    }

    private static List<GuildView.Threat> pages(FakePlayer viewer, GuildView.Report first, long now) {
        var status = GuildScout.status(viewer);
        check(!status.scanning() && status.until() == now + 6000 && status.rows().isEmpty()
            && status.total() == 27, "Invalid cooldown or unexpected targets: " + status);
        check(!first.scanning() && first.until() == status.until() && first.start() == 0
            && first.total() == 27 && first.rows().size() == 24, "First scout page: " + first);
        var rest = GuildScout.request(viewer, 24);
        check(!rest.scanning() && rest.until() == first.until() && rest.total() == first.total()
            && rest.start() == 24 && rest.rows().size() == 3, "Second scout page: " + rest);
        var rows = new ArrayList<>(first.rows());
        rows.addAll(rest.rows());
        return rows;
    }

    private static Mob spawn(ServerLevel level, List<Mob> mobs, EntityType<? extends Mob> type, Vec3 origin,
                             double height, boolean invader) {
        Mob mob = type.create(level);
        check(mob != null, "Could not create " + type);
        mobs.add(mob);
        mob.moveTo(origin.add(0, height, 0));
        mob.setNoAi(true);
        mob.setNoGravity(true);
        check(level.addFreshEntity(mob), "Could not spawn " + type);
        if (invader) mob.getPersistentData().putBoolean("apoth.boss", true);
        return mob;
    }
}
