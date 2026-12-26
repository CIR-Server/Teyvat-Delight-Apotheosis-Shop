package cir.test;

import cir.dailyshop.DailyBoard;
import cir.dailyshop.DailyRefresh;
import cir.dailyshop.DailyRefreshView;
import cir.dailyshop.WeeklyTasks;
import cir.dailyshop.WeeklyView;
import com.google.gson.Gson;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.neoforged.neoforge.common.util.FakePlayer;

final class DailyBoardTests {
    private static final String INTERACTION = "teyvatdelight:katheryne_interaction";

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static CommissionBook.State board(KatheryneData data, ServerPlayer player, int done) {
        var state = data.commissionState(player);
        var snapshot = data.commissions.snapshot(player, state, "");
        check(state.quests.size() == 4 && snapshot.total() == 4 && snapshot.quests().size() == 4
            && snapshot.completed() == done && snapshot.quests().stream().filter(CommissionBook.View::done).count() == done,
            "Expected " + done + "/4 commissions, got " + snapshot.completed() + "/" + snapshot.total());
        check(state.quests.stream().map(q -> q.template).distinct().count() == 4, "Duplicate daily templates");
        check(state.quests.stream().map(q -> q.id).distinct().count() == 4, "Duplicate daily IDs");
        return state;
    }

    // Simulate saved rows that have the same template but different acceptance IDs.
    private static void duplicate(CommissionBook.State state, CommissionBook.Instance original) {
        var gson = new Gson();
        var copy = gson.fromJson(gson.toJson(original), CommissionBook.Instance.class);
        copy.id = UUID.randomUUID().toString();
        copy.acceptedOrder = ++state.lastAcceptedOrder;
        state.quests.add(copy);
    }

    private static void complete(CommissionBook book, ServerPlayer player, CommissionBook.State state,
                                 CommissionBook.Instance quest) {
        String target = "cir_daily_shop:test_board_" + quest.id;
        quest.objectives = List.of(new CommissionBook.Objective("event", target, 1, 0));
        quest.rewards = List.of();
        quest.completionAdvancements = List.of();
        quest.completionRules = List.of();
        book.advance(player, "event", target, 1);
        check(quest.ready() && book.claimCommission(player, state, quest.id).isEmpty(), "Daily settlement failed");
    }

    private static Object field(KatheryneMenu menu, String name) throws Exception {
        var field = KatheryneMenu.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(menu);
    }

    private static DailyRefreshView snapshot(KatheryneMenu menu) throws Exception {
        return WeeklyView.read((String) field(menu, "lastCommissions")).cirDailyRefresh();
    }

    private static void reroll(ServerLevel world, ServerPlayer player, KatheryneData data) throws Exception {
        var other = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "other-daily"));
        var npc = (KatheryneEntity) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("teyvatdelight:katheryne")).create(world);
        npc.setPos(player.position());
        var menu = new KatheryneMenu(1, player.getInventory(), player, npc);
        var previous = player.containerMenu;
        player.containerMenu = menu;
        try {
            menu.sendSnapshot();
            var state = board(data, player, 1);
            var before = List.copyOf(state.quests);
            var ready = before.stream().filter(q -> !q.done && !q.important && !q.urgent && !q.protectedProgress()).toList();
            check(ready.size() == 3 && snapshot(menu).remaining() == 2, "Initial reroll quota");
            var old = ready.get(1);
            int index = before.indexOf(old);
            long first = (long) field(menu, "frame");
            menu.handleAction(other, DailyRefreshView.ACTION, 0, first, old.id);
            menu.handleAction(player, DailyRefreshView.ACTION, 0, first - 1, old.id);
            check(state.quests.equals(before) && snapshot(menu).remaining() == 2, "Wrong sender or stale click accepted");

            long current = (long) field(menu, "frame");
            menu.handleAction(player, DailyRefreshView.ACTION, 0, current, old.id);
            var replacement = state.quests.get(index);
            check(replacement != old && !old.template.equals(replacement.template)
                    && snapshot(menu).remaining() == 1 && snapshot(menu).status(replacement.id).equals("used"), "First reroll");
            for (int i = 0; i < before.size(); i++) if (i != index) {
                check(before.get(i) == state.quests.get(i), "Rerolled a neighboring commission");
            }
            menu.handleAction(player, DailyRefreshView.ACTION, 0, current, ready.getFirst().id);
            menu.handleAction(player, DailyRefreshView.ACTION, 0, (long) field(menu, "frame"), replacement.id);
            check(snapshot(menu).remaining() == 1 && state.quests.get(index) == replacement, "Repeated reroll");

            var loaded = new CommissionBook(() -> {});
            loaded.load(data.commissions.save());
            var saved = (DailyBoard.Storage) (Object) loaded.conditionState(player);
            check(saved.cir$usage().swaps().size() == 1
                    && saved.cir$usage().swaps().getFirst().replacementId().equals(replacement.id), "Lost reroll on reload");

            menu.handleAction(player, DailyRefreshView.ACTION, 0, (long) field(menu, "frame"), ready.getFirst().id);
            check(snapshot(menu).remaining() == 0 && snapshot(menu).status(ready.getLast().id).equals("limit")
                    && !DailyBoard.contains(state, old.template), "Second reroll or discarded template");
            menu.handleAction(player, DailyRefreshView.ACTION, 0, (long) field(menu, "frame"), ready.getLast().id);
            check(state.quests.contains(ready.getLast()) && state.totalCompleted == 1 && state.remainder == 1
                    && state.pending.isEmpty(), "Third reroll or changed milestones");
            data.commissionState(other);
            check(DailyRefresh.view(other).remaining() == 2, "Shared daily quota");
            board(data, player, 1);
        } finally {
            player.containerMenu = previous;
        }
    }

    static void run(ServerLevel level) throws Exception {
        var world = level.getServer().overworld();
        long originalTime = world.getDayTime();
        var player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "daily-board"));
        var field = PlayerList.class.getDeclaredField("playersByUUID");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var online = (Map<UUID, ServerPlayer>) field.get(level.getServer().getPlayerList());
        online.put(player.getUUID(), player);
        try {
            var data = KatheryneData.get(level.getServer());
            var book = data.commissions;
            book.advance(player, "event", INTERACTION, 1);
            var state = board(data, player, 0);
            var welcome = state.quests.stream().filter(q -> "commission.teyvatdelight.welcome.title".equals(q.title))
                .findFirst().orElseThrow(() -> new IllegalStateException("Missing urgent welcome commission"));
            check(book.viewInformation(player, state, welcome.id).isEmpty() && welcome.ready()
                && book.claimCommission(player, state, welcome.id).isEmpty(), "Welcome commission not claimable");
            book.advance(player, "event", INTERACTION, 1);
            board(data, player, 1);
            reroll(world, player, data);
            var second = state.quests.stream().filter(q -> !q.done).findFirst().orElseThrow();
            complete(book, player, state, second);
            board(data, player, 2);

            var unfinished = state.quests.stream().filter(q -> !q.done).toList();
            unfinished.forEach(q -> duplicate(state, q));
            check(state.quests.size() == 6 && state.quests.stream().filter(q -> q.done).count() == 2,
                "Legacy 2/6 fixture did not reproduce");
            board(data, player, 2);
            check(state.quests.contains(welcome) && state.quests.contains(second), "Repair removed settled commissions");
            duplicate(state, second);
            state.remainder = 3;
            board(data, player, 2);
            check(state.remainder == 2 && state.pending.isEmpty(), "Duplicate settlement inflated daily progress");
            check(!book.claim(player, state).isEmpty() && WeeklyTasks.view(player).bonusClaims() == 0,
                "Rejected top-bar claim counted toward weekly progress");

            for (var quest : List.copyOf(state.quests)) {
                if (!quest.done) complete(book, player, state, quest);
            }
            board(data, player, 4);
            check(state.pending.size() == 1 && WeeklyTasks.view(player).bonusClaims() == 0,
                "Four settlements must queue exactly one unclaimed bonus");
            long completed = state.totalCompleted;
            int remainder = state.remainder;
            var ids = state.quests.stream().map(q -> q.id).toList();
            check(book.claim(player, state).isEmpty(), "Top-bar reward failed");
            check(!book.claim(player, state).isEmpty(), "Duplicate top-bar claim succeeded");
            board(data, player, 4);
            check(state.totalCompleted == completed && state.remainder == remainder && state.pending.isEmpty()
                && state.quests.stream().allMatch(q -> ids.contains(q.id)) && WeeklyTasks.view(player).bonusClaims() == 1,
                "Top-bar reward changed daily progress or weekly credit was not exactly one");

            // A legacy A/A/B/C board already awarded four completions. Repair its duplicate
            // without issuing another bonus when the newly drawn replacement is finished.
            var a = state.quests.get(1);
            var b = state.quests.get(2);
            b.template = a.template;
            board(data, player, 3);
            complete(book, player, state, state.quests.stream().filter(q -> !q.done).findFirst().orElseThrow());
            board(data, player, 4);
            check(state.pending.isEmpty() && !book.claim(player, state).isEmpty(), "Reissued a paid bonus");

            // Two separate deliveries must not erase the second payment within this board.
            duplicate(state, a);
            var paid = state.quests.getLast();
            paid.done = false;
            paid.submitted = true;
            paid.objectives = List.of(new CommissionBook.Objective("item", "minecraft:bread", 1, 0));
            paid.objectives.getFirst().progress = 1;
            board(data, player, 4);
            check(state.quests.stream().noneMatch(q -> q.id.equals(paid.id)), "Paid duplicate shown twice");

            world.setDayTime(originalTime + 24000L);
            book.advance(player, "event", INTERACTION, 1);
            var tomorrow = board(data, player, 0);
            check(DailyRefresh.view(player).remaining() == 2
                && DailyRefresh.view(player).status(paid.id).equals("locked"), "New day quota or paid row protection");
            check(tomorrow.quests.stream().anyMatch(q -> q.id.equals(paid.id) && q.ready()), "Lost paid delivery");
            check(tomorrow.quests.stream().noneMatch(q -> ids.contains(q.id) || q.template.equals(welcome.template))
                && tomorrow.remainder == 0 && tomorrow.pending.isEmpty() && WeeklyTasks.view(player).bonusClaims() == 1,
                "New day retained yesterday's board or changed weekly credit");
            System.out.println("[CIR test] Welcome, legacy 2/6 and duplicate settlement repair, top-bar claim and next day passed");
        } finally {
            world.setDayTime(originalTime);
            online.remove(player.getUUID());
        }
    }
}
