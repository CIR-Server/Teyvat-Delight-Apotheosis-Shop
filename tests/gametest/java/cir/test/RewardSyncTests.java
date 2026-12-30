package cir.test;

import cir.dailyshop.BlackGoldCard;
import cir.dailyshop.WeeklyTasks;
import cir.dailyshop.WeeklyView;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cir_daily_test")
@PrefixGameTestTemplate(false)
public final class RewardSyncTests {
    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static long frame(KatheryneMenu menu) throws Exception {
        var field = KatheryneMenu.class.getDeclaredField("frame");
        field.setAccessible(true);
        return field.getLong(menu);
    }

    private static KatheryneMenu open(ServerPlayer player) {
        var npc = (KatheryneEntity) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("teyvatdelight:katheryne"))
            .create(player.level());
        npc.setPos(player.position());
        var menu = new KatheryneMenu(1, player.getInventory(), player, npc);
        player.containerMenu = menu;
        menu.sendSnapshot();
        return menu;
    }

    // An unrelated inventory slot can change several times while a click is in flight.
    private static long inFlight(ServerPlayer player, KatheryneMenu menu) throws Exception {
        long displayed = frame(menu);
        for (int i = 1; i <= 4; i++) {
            player.getInventory().setItem(8, new ItemStack(Items.DIRT, i));
            menu.broadcastChanges();
        }
        check(frame(menu) >= displayed + 4, "Inventory updates did not advance the menu");
        return displayed;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void fishingClaim(GameTestHelper helper) throws Exception {
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "sync-fish"));
        var data = KatheryneData.get(player.server);
        var state = data.commissionState(player);
        state.quests.clear();
        var template = CommissionConfig.settings().templates().stream()
            .filter(t -> t.id().endsWith("a_strange_time_for_the_hook")).findFirst().orElseThrow();
        var accept = CommissionBook.class.getDeclaredMethod("accept", ServerPlayer.class, CommissionBook.State.class,
            CommissionConfig.Template.class, long.class);
        accept.setAccessible(true);
        accept.invoke(data.commissions, player, state, template, state.cycle);
        var quest = state.quests.getFirst();
        var gems = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        player.getInventory().setItem(0, new ItemStack(gems, 63));
        var menu = open(player);
        long before = frame(menu);
        data.commissions.advance(player, "event", "teyvatdelight:successful_fishing", 5);
        menu.sendSnapshot();
        check(quest.ready() && !quest.done, "Fishing was not ready");
        menu.handleAction(player, 7, 0, before, quest.id);
        check(!quest.done, "Accepted a click made before 5/5");
        long click = inFlight(player, menu);
        menu.handleAction(player, 7, 0, click, quest.id);
        check(quest.done && state.totalCompleted == 1 && player.getInventory().countItem(gems) == 66,
            "Inventory sync blocked 5/5 fishing reward");
        menu.handleAction(player, 7, 0, click, quest.id);
        check(state.totalCompleted == 1 && player.getInventory().countItem(gems) == 66, "Duplicate fishing payout");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void bonusClaim(GameTestHelper helper) throws Exception {
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "sync-bonus"));
        var state = KatheryneData.get(player.server).commissionState(player);
        state.pending.add(state.nextBonus);
        state.pending.add(state.nextBonus);
        var menu = open(player);
        long click = inFlight(player, menu);
        menu.handleAction(player, 3, 0, click, "");
        menu.handleAction(player, 3, 0, click, "");
        check(state.pending.size() == 1 && WeeklyTasks.view(player).bonusClaims() == 1,
            "Delayed daily bonus must consume exactly one queued reward");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void invaderClaim(GameTestHelper helper) throws Exception {
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "sync-invader"));
        var menu = open(player);
        long before = frame(menu);
        for (int i = 0; i < 5; i++) WeeklyTasks.onInvader(player);
        menu.sendSnapshot();
        String week = WeeklyTasks.view(player).actionId();
        int action = WeeklyView.claimAction(WeeklyView.INVADERS);
        menu.handleAction(player, WeeklyView.ACTION, action, before, week);
        check(!WeeklyTasks.view(player).rewardClaimed(WeeklyView.INVADERS), "Premature invader claim");
        long click = inFlight(player, menu);
        menu.handleAction(player, WeeklyView.ACTION, action, click, week);
        check(WeeklyTasks.view(player).rewardClaimed(WeeklyView.INVADERS), "Inventory sync blocked invader reward");
        menu.handleAction(player, WeeklyView.ACTION, action, click, week);
        var gems = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        check(player.getInventory().countItem(gems) == 20 && player.getInventory().countItem(BlackGoldCard.RESET.get()) == 1,
            "Expected exactly 20 Primogems and one reset card");

        WeeklyClockTests.credit(player, 21_600_000L);
        menu.sendSnapshot();
        check(WeeklyTasks.view(player).points() == 10, "Weekly bundle not ready");
        long bundleClick = inFlight(player, menu);
        menu.handleAction(player, WeeklyView.ACTION, WeeklyView.CLAIM, bundleClick, week);
        menu.handleAction(player, WeeklyView.ACTION, WeeklyView.CLAIM, bundleClick, week);
        check(player.getInventory().countItem(gems) == 180 && player.getInventory().countItem(BlackGoldCard.CARD.get()) == 1,
            "Delayed weekly bundle must pay exactly once");
        helper.succeed();
    }
}
