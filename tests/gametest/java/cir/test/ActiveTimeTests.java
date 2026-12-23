package cir.test;

import cir.dailyshop.ActiveInput;
import cir.dailyshop.WeeklyTasks;
import com.mojang.authlib.GameProfile;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;

final class ActiveTimeTests {
    private static final ResourceLocation STAT = ResourceLocation.parse("cir_daily_shop:online_time");

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static java.lang.reflect.Field field(Object obj, String key) throws Exception {
        Class<?> owner = obj instanceof ActiveInput ? net.minecraft.server.network.ServerGamePacketListenerImpl.class : obj.getClass();
        var field = owner.getDeclaredField(key);
        field.setAccessible(true);
        return field;
    }

    private static Method method(Object obj, String name, Class<?>... params) throws Exception {
        var method = obj.getClass().getDeclaredMethod(name, params);
        method.setAccessible(true);
        return method;
    }

    private static ServerPlayer player(ServerLevel level, String name) {
        return new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), name),
            ClientInformation.createDefault());
    }

    private static Object tracker() throws Exception {
        var constructor = Class.forName("cir.dailyshop.ActivePlaytime").getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }

    private static Map<?, ?> queue(Object tracker) throws Exception {
        return (Map<?, ?>) field(tracker, "queue").get(tracker);
    }

    private static void scheduling(ServerLevel level) throws Exception {
        Object tracker = tracker();
        var queue = queue(tracker);
        var login = method(tracker, "login", ServerPlayer.class);
        var advance = method(tracker, "advance");
        var logout = method(tracker, "logout", ServerPlayer.class);
        login.invoke(tracker, new FakePlayer(level, new GameProfile(UUID.randomUUID(), "fake")));
        check(queue.isEmpty(), "Fake player entered time probes");
        if (ModList.get().isLoaded("neoforge_carpet")) {
            var constructor = Class.forName("neoforge_carpet.player.CarpetPlayer")
                .getDeclaredConstructor(ServerLevel.class, GameProfile.class, ClientInformation.class);
            constructor.setAccessible(true);
            var bot = (ServerPlayer) constructor.newInstance(level, new GameProfile(UUID.randomUUID(), "shadow"),
                ClientInformation.createDefault());
            login.invoke(tracker, bot);
            field(bot, "shadow").setBoolean(bot, true);
            login.invoke(tracker, bot);
            check(queue.isEmpty(), "Carpet bot or shadow entered probes");
            System.out.println("[CIR test] CarpetPlayer and shadow excluded before sampling");
        }
        var first = player(level, "active-0");
        login.invoke(tracker, first);
        var sameProfile = new ServerPlayer(level.getServer(), level, first.getGameProfile(), ClientInformation.createDefault());
        login.invoke(tracker, sameProfile);
        logout.invoke(tracker, first);
        check(queue.size() == 1, "Old logout detached the replacement");
        for (int i = 1; i < 46; i++) login.invoke(tracker, player(level, "active-" + i));
        check(queue.size() == 46, "Wrong queue size");
        var due = field(queue.values().iterator().next(), "due");
        for (int t = 1; t <= 65; t++) {
            advance.invoke(tracker);
            int count = 0;
            for (var session : queue.values()) {
                long next = due.getLong(session);
                if (t == 42) check(next > 20, "Starved queued player");
                if (next == t + 20) count++;
            }
            check(count == (t < 20 ? 0 : 2), "Probe budget mismatch " + t + " " + count);
        }
        System.out.println("[CIR test] FIFO 46 players, two probes/tick, no starvation or fake players passed");
    }

    private static int stat(ServerPlayer player) {
        return player.getStats().getValue(Stats.CUSTOM.get(net.minecraft.core.registries.BuiltInRegistries.CUSTOM_STAT.get(STAT)));
    }

    private static void timing(ServerLevel level) throws Exception {
        var player = player(level, "ActiveClock");
        player.connection = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "input")).connection;
        // Carpet checks negotiated channels when synchronizing a real player's inventory.
        // NeoForge's offline FakePlayer connection has no Netty channel of its own.
        var network = player.connection.getConnection();
        var channel = new io.netty.channel.embedded.EmbeddedChannel();
        var channelField = net.minecraft.network.Connection.class.getDeclaredField("channel");
        channelField.setAccessible(true);
        channelField.set(network, channel);
        var input = (ActiveInput) player.connection;
        check(input.cir$lastInteraction() == Long.MIN_VALUE, "Synthetic input during login");
        var criterion = ObjectiveCriteria.byName("minecraft.custom:cir_daily_shop.online_time").orElseThrow();
        check(!criterion.isReadOnly(), "Cannot seed scoreboard");
        var board = level.getScoreboard();
        var objective = board.addObjective("onlineTime", criterion, Component.literal("活跃在线榜"),
            ObjectiveCriteria.RenderType.INTEGER, false, null);
        try {
            Object tracker = tracker();
            method(tracker, "login", ServerPlayer.class).invoke(tracker, player);
            Object session = queue(tracker).get(player.getUUID());
            var probe = method(session, "probe", long.class, long.class);
            var mode = method(session, "changeMode", boolean.class, long.class, long.class);
            long now = field(session, "cursor").getLong(session);
            long week = WeeklyTasks.view(player).week();
            long wall = LocalDate.ofEpochDay(week).atTime(4, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            // The first minute belongs to last week. Tick count is deliberately unrelated to elapsed time.
            probe.invoke(session, now + 900000L, wall + 840000L);
            check(stat(player) == 600 && WeeklyTasks.view(player).minutes() == 9, "Idle limit or week clipping");
            player.setYRot(90);
            probe.invoke(session, now + 1200000L, wall + 1140000L);
            check(stat(player) == 600, "Rotation kept the session active");
            player.setPos(player.position().add(1, 0, 0));
            probe.invoke(session, now + 1500000L, wall + 1440000L);
            probe.invoke(session, now + 1501000L, wall + 1441000L);
            check(stat(player) == 601, "Motion failed to resume or credited idle time");
            mode.invoke(session, true, now + 1502000L, wall + 1442000L);
            mode.invoke(session, false, now + 5102000L, wall + 5042000L);
            probe.invoke(session, now + 5902000L, wall + 5842000L);
            check(stat(player) == 1202, "Spectator time leaked");
            ActiveInput.mark(player);
            check(input.cir$lastInteraction() != Long.MIN_VALUE, "Interaction timestamp not set");
            field(player.connection, "cir$interaction").setLong(player.connection, now + 6000000L);
            probe.invoke(session, now + 6002500L, wall + 5942500L);
            probe.invoke(session, now + 6003000L, wall + 5943000L);
            check(stat(player) == 1205, "Interaction gap or subsecond carry");
            check(board.getPlayerScoreInfo(player, objective).value() == 1205, "Wrong scoreboard seconds");
            player.getStats().save();
            var file = level.getServer().getWorldPath(LevelResource.PLAYER_STATS_DIR).resolve(player.getUUID() + ".json");
            var root = com.google.gson.JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            check(root.getAsJsonObject("stats").getAsJsonObject("minecraft:custom").get(STAT.toString()).getAsInt() == 1205,
                "Stats Helper cannot read active seconds");
            WeeklyClockTests.credit(player, 21600000L);
            probe.invoke(session, now + 6004000L, wall + 5944000L);
            check(stat(player) == 1206 && WeeklyTasks.view(player).minutes() == 360, "Lifetime capped by weekly reward");
            method(tracker, "logout", ServerPlayer.class).invoke(tracker, player);
            check(queue(tracker).isEmpty(), "Logout leaked a session");
        } finally {
            board.removeObjective(objective);
            channel.finishAndReleaseAll();
        }
        System.out.println("[CIR test] AFK, movement, interaction, spectator, weekly clipping, native stats and scoreboard passed");
    }

    static void run(ServerLevel level) throws Exception {
        scheduling(level);
        try {
            timing(level);
        } catch (Exception e) {
            e.printStackTrace();
            throw e;
        }
    }
}
