package cir.test;

import cir.dailyshop.BlackGoldCard;
import cir.dailyshop.WeeklyTasks;
import cir.dailyshop.WeeklyView;
import com.guoche.teyvatdelight.api.TeyvatTags;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;

final class WeeklyRewardTests {
    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static Item item(String id) {
        Item found = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        check(found != Items.AIR, "Missing weekly item " + id);
        return found;
    }

    private static void progress(ServerPlayer player, int points, int gems, boolean claimed) {
        var view = WeeklyTasks.view(player);
        int actual = player.getInventory().countItem(item("teyvatdelight:primogem"));
        check(player.getInventory().countItem(BlackGoldCard.CARD.get()) == (claimed ? 1 : 0),
            "Expected one Black Gold Card per weekly bundle and none for individual tasks");
        check(view.points() == points && actual == gems && view.claimed() == claimed,
            player.getGameProfile().getName() + " got " + view.points() + " points, " + actual
                + " primogems, claimed=" + view.claimed() + " (expected " + points + "/" + gems + "/" + claimed + ")");
    }

    private static void reject(ServerPlayer player, int action, long week, String reason) {
        reject(player, action, Long.toString(week), reason);
    }

    private static void reject(ServerPlayer player, int action, String actionId, String reason) {
        var inventory = player.getInventory();
        var before = inventory.items.stream().map(ItemStack::copy).toList();
        var state = WeeklyTasks.view(player);
        String result = WeeklyTasks.act(player, action, actionId);
        check(reason.equals(result), "Weekly action " + action + " expected " + reason + ", got " + result);
        for (int i = 0; i < before.size(); i++) {
            check(ItemStack.matches(before.get(i), inventory.getItem(i)), "Rejected weekly action changed slot " + i);
        }
        var after = WeeklyTasks.view(player);
        check(after.claimed() == state.claimed() && after.points() == state.points()
                && after.prize().equals(state.prize()), "Rejected action changed progress or rerolled prize");
        for (int row = 0; row < WeeklyView.ROWS; row++) {
            check(after.rewardClaimed(row) == state.rewardClaimed(row), "Rejected action consumed row " + row);
        }
    }

    static void claim(ServerPlayer player, int row) {
        var before = WeeklyTasks.view(player);
        var gems = item("teyvatdelight:primogem");
        int count = player.getInventory().countItem(gems);
        int cards = player.getInventory().countItem(BlackGoldCard.CARD.get());
        int resets = player.getInventory().countItem(BlackGoldCard.RESET.get());
        int refreshes = player.getInventory().countItem(BlackGoldCard.SHOP_REFRESH.get());
        int action = WeeklyView.claimAction(row);
        check(before.done(row) && !before.rewardClaimed(row), "Row should be ready to claim " + row);
        reject(player, action, before.week() - 7, "stale");
        check("success".equals(WeeklyTasks.act(player, action, before.actionId())), "Failed claim " + row);
        var after = WeeklyTasks.view(player);
        check(after.rewardClaimed(row) && after.done(row) && after.points() == before.points()
            && player.getInventory().countItem(gems) == count + WeeklyView.award(row) * 10, "Incorrect payout " + row);
        check(player.getInventory().countItem(BlackGoldCard.CARD.get()) == cards, "Individual task awarded a Black Gold Card " + row);
        check(player.getInventory().countItem(BlackGoldCard.RESET.get()) == resets + (row == WeeklyView.INVADERS ? 1 : 0),
            "Wrong number of reset cards for row " + row);
        int extra = switch (row) {
            case WeeklyView.BONUS -> 5;
            case WeeklyView.TWO_HOURS -> 1;
            case WeeklyView.SIX_HOURS -> 4;
            default -> 0;
        };
        check(player.getInventory().countItem(BlackGoldCard.SHOP_REFRESH.get()) == refreshes + extra,
            "Wrong number of shop refresh cards for row " + row);
        reject(player, action, before.actionId(), "stale");
    }

    private static void submit(ServerPlayer player, int row, Item ingredient, int count) {
        var inv = player.getInventory();
        long week = WeeklyTasks.view(player).week();
        inv.setItem(17, new ItemStack(ingredient, 2));
        inv.setItem(32, new ItemStack(ingredient, count - 3));
        check(WeeklyTasks.view(player).progress(row) == count - 1, "Wrong split-stack preview");
        reject(player, row, week, "missing");
        inv.getItem(32).grow(2);
        reject(player, row, week - 7, "stale");
        // A full preview is not a completed delivery.
        reject(player, WeeklyView.claimAction(row), week, "stale");
        check(WeeklyTasks.act(player, row, Long.toString(week)).isEmpty(), "Weekly submission failed");
        check(inv.countItem(ingredient) == 1 && WeeklyTasks.view(player).done(row),
            "Weekly submission should consume exactly " + count + " across both stacks");
        inv.setItem(17, new ItemStack(ingredient, count));
        reject(player, row, week, "stale");
        inv.setItem(17, ItemStack.EMPTY);
        inv.setItem(32, ItemStack.EMPTY);
    }

    private static void submitBoth(ServerPlayer player, WeeklyView initial) {
        submit(player, WeeklyView.MATERIAL, item("teyvatdelight:" + initial.material()), 16);
        progress(player, 1, 0, false);
        claim(player, WeeklyView.MATERIAL);
        progress(player, 1, 10, false);
        submit(player, WeeklyView.SPECIALTY, item("teyvatdelight:" + initial.specialty()), 5);
        progress(player, 3, 10, false);
        claim(player, WeeklyView.SPECIALTY);
        progress(player, 3, 30, false);
        reject(player, WeeklyView.CLAIM, initial.week(), "stale");
    }

    private static ItemStack shopSpecialty(ServerPlayer player, WeeklyView initial) {
        var shop = ShopDefinitions.get("daily_shop");
        check(shop != null, "Missing daily shop");
        var offer = shop.offer("specialty_sale");
        check(offer != null, "Missing native daily specialty offer");
        check(item(initial.prize()).getDefaultInstance().is(TeyvatTags.Items.TEYVAT_SPECIALTIES)
                && CommissionConfig.itemChoices(offer.goods().pool()).stream().anyMatch(c -> c.id().equals(initial.prize())),
            "Weekly prize outside the daily specialty pool: " + initial.prize());
        var view = WeeklyTasks.view(player);
        check(view.material().equals(initial.material()) && view.specialty().equals(initial.specialty()) && view.prize().equals(initial.prize()),
            "Reopening weekly tasks rerolled the request or prize");
        return KatheryneData.get(player.server).stores.products(player, shop, offer).getFirst().icon().copy();
    }

    private static int slotsFor(String id, int count) {
        return Math.ceilDiv(count, item(id).getDefaultInstance().getMaxStackSize());
    }

    private static void earnAndClaim(ServerPlayer player, WeeklyView initial) throws Exception {
        for (int i = 0; i < 4; i++) WeeklyTasks.dailyComplete(player);
        for (int i = 0; i < 9; i++) WeeklyTasks.onPot(player);
        progress(player, 3, 30, false);
        reject(player, WeeklyView.claimAction(0), initial.week(), "stale");
        reject(player, WeeklyView.claimAction(1), initial.week(), "stale");
        reject(player, Integer.MAX_VALUE, initial.week(), "stale");
        reject(player, -1, initial.week(), "stale");
        WeeklyTasks.dailyComplete(player);
        progress(player, 6, 30, false);
        claim(player, 0);
        progress(player, 6, 60, false);
        reject(player, WeeklyView.CLAIM, initial.week(), "stale");
        WeeklyTasks.onPot(player);
        progress(player, 7, 60, false);
        claim(player, 1);
        progress(player, 7, 70, false);
        WeeklyTasks.dailyComplete(player);
        WeeklyTasks.onPot(player);
        progress(player, 7, 70, false);

        reject(player, WeeklyView.CLAIM, initial.week(), "stale");
        WeeklyClockTests.credit(player, 7_200_000L);
        progress(player, 10, 70, false);

        var inv = player.getInventory();
        inv.clearContent();
        for (int i = 0; i < inv.items.size(); i++) {
            inv.setItem(i, new ItemStack(Items.STONE, 64));
        }
        reject(player, WeeklyView.claimAction(WeeklyView.TWO_HOURS), initial.week(), "full");
        reject(player, WeeklyView.CLAIM, initial.week(), "full");
        // Enough space for Primogems alone must not consume the claim or partially pay it.
        inv.setItem(35, ItemStack.EMPTY);
        reject(player, WeeklyView.claimAction(WeeklyView.TWO_HOURS), initial.week(), "full");
        inv.setItem(34, ItemStack.EMPTY);
        claim(player, WeeklyView.TWO_HOURS);
        reject(player, WeeklyView.CLAIM, initial.week(), "full");
        progress(player, 10, 30, false);
        inv.clearContent();
        // Exactly enough space for the original bundle, but no slot for the card.
        int originalSlots = slotsFor("teyvatdelight:primogem", 160) + slotsFor("teyvatdelight:mora", 100)
            + slotsFor(initial.prize(), 10);
        for (int i = originalSlots; i < inv.items.size(); i++) inv.setItem(i, new ItemStack(Items.STONE, 64));
        reject(player, WeeklyView.CLAIM, initial.week(), "full");
        inv.setItem(originalSlots, ItemStack.EMPTY);
        reject(player, WeeklyView.CLAIM, initial.week() - 7, "stale");
        check("success".equals(WeeklyTasks.act(player, WeeklyView.CLAIM, Long.toString(initial.week()))),
            "Valid weekly claim failed");
        progress(player, 10, 160, true);
        check(inv.countItem(item("teyvatdelight:mora")) == 100 && inv.countItem(item(initial.prize())) == 10,
            "Claim did not give the advertised mora and specialty");
        reject(player, WeeklyView.CLAIM, initial.week(), "stale");
        for (int i = originalSlots + 1; i < inv.items.size(); i++) inv.setItem(i, ItemStack.EMPTY);

        for (int i = 0; i < 4; i++) WeeklyTasks.onInvader(player);
        progress(player, 10, 160, true);
        WeeklyTasks.onInvader(player);
        progress(player, 12, 160, true);
        check(inv.countItem(BlackGoldCard.RESET.get()) == 0, "Invader card paid before manual claim");
        claim(player, WeeklyView.INVADERS);
        progress(player, 12, 180, true);
        WeeklyTasks.onInvader(player);
        progress(player, 12, 180, true);
        reject(player, WeeklyView.CLAIM, initial.week(), "stale");
    }

    private static void advanceWeek(ServerPlayer player, ServerPlayer other) {
        var old = WeeklyTasks.view(player);
        var neighbor = WeeklyTasks.view(other);
        var inv = player.getInventory();
        var slots = inv.items.stream().map(ItemStack::copy).toList();
        WeeklyTasks.resetWeek(player);
        var fresh = WeeklyTasks.view(player);
        check(fresh.week() == WeeklyTasks.weekKey() && fresh.week() == old.week() && fresh.cycleWeek() == old.week() + 7
                && !fresh.actionId().equals(old.actionId()) && !fresh.actionId().equals(Long.toString(fresh.cycleWeek())),
            "Reset changed the calendar deadline or reused an action id");
        check(!fresh.material().equals(old.material()) && !fresh.specialty().equals(old.specialty())
                && !fresh.prize().equals(old.prize()), "Reset failed to redraw targets or bonus specialty");
        check(fresh.points() == 0 && fresh.minutes() == 0 && fresh.bonusClaims() == 0 && fresh.invaders() == 0
                && fresh.pots() == 0 && !fresh.claimed() && fresh.earnedMask() == 0, "Weekly progress survived reset");
        check(WeeklyTasks.view(other).equals(neighbor), "Another player's weekly progress was reset");
        for (int i = 0; i < slots.size(); i++) {
            check(ItemStack.matches(slots.get(i), inv.getItem(i)), "Reset changed an existing reward");
        }
        reject(player, WeeklyView.CLAIM, fresh.actionId(), "stale");
        int claim = WeeklyView.claimAction(WeeklyView.INVADERS);
        for (int i = 0; i < 5; i++) WeeklyTasks.onInvader(player);
        reject(player, claim, old.actionId(), "stale");
        reject(player, claim, fresh.cycleWeek(), "stale");
        // The Primogems alone fit, but the extra reset card must fit too.
        int gemSlots = slotsFor("teyvatdelight:primogem", 20);
        for (int i = 0; i < slots.size(); i++) {
            inv.setItem(i, i < gemSlots ? ItemStack.EMPTY : new ItemStack(Items.STONE, 64));
        }
        reject(player, claim, fresh.actionId(), "full");
        for (int i = 0; i < slots.size(); i++) inv.setItem(i, slots.get(i));
        claim(player, WeeklyView.INVADERS);
        check(inv.countItem(BlackGoldCard.RESET.get()) == 2, "Repeat completion failed to grant the next reset card");
    }

    private static final String WEEKLY = "gui.cir_daily_shop.weekly.";

    private static final class NoticePlayer extends FakePlayer {
        final List<Component> notices = new ArrayList<>();

        NoticePlayer(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "weekly-notice"));
        }

        @Override public void displayClientMessage(Component message, boolean overlay) {
            check(overlay, "Weekly progress went to chat");
            notices.add(message);
        }

        void expect(Component message) {
            check(notices.equals(List.of(message)), "Expected one weekly notice " + message + ", got " + notices);
            notices.clear();
        }
    }

    private static void checkCounter(NoticePlayer player, Consumer<ServerPlayer> advance, String key, int target) {
        var title = Component.translatable(WEEKLY + key);
        for (int i = 1; i <= target; i++) {
            advance.accept(player);
            player.expect(i == target ? Component.translatable(WEEKLY + "ready_named_message", title)
                : Component.translatable(WEEKLY + "progress_message", title, i, target));
        }
        advance.accept(player);
        check(player.notices.isEmpty(), "Counter continued notifying after completion: " + key);
    }

    private static void actionBars(ServerLevel level) throws Exception {
        var player = new NoticePlayer(level);
        var view = WeeklyTasks.view(player);
        checkCounter(player, WeeklyTasks::dailyComplete, "bonus", 5);
        checkCounter(player, WeeklyTasks::onPot, "pots", 10);
        checkCounter(player, WeeklyTasks::onInvader, "invaders", 5);
        for (int row : new int[]{WeeklyView.MATERIAL, WeeklyView.SPECIALTY}) {
            String id = row == WeeklyView.MATERIAL ? view.material() : view.specialty();
            String key = row == WeeklyView.MATERIAL ? "materials" : "specialty";
            // submit also exercises insufficient inventory, previews, stale requests and duplicate submissions.
            submit(player, row, item("teyvatdelight:" + id), view.target(row));
            var title = Component.translatable(WEEKLY + key, Component.translatable(WEEKLY + "item." + id));
            player.expect(Component.translatable(WEEKLY + "ready_named_message", title));
        }
        WeeklyClockTests.credit(player, 7_200_000L);
        WeeklyClockTests.credit(player, 14_400_000L);
        progress(player, 17, 0, false);
        check(player.notices.isEmpty(), "Active time sent a weekly notice");
        claim(player, WeeklyView.INVADERS);
        check(player.notices.isEmpty(), "Claim repeated a weekly progress notice");
        WeeklyTasks.resetWeek(player);
        WeeklyTasks.onInvader(player);
        player.expect(Component.translatable(WEEKLY + "progress_message", Component.translatable(WEEKLY + "invaders"), 1, 5));
    }

    static void run(ServerLevel level) throws Exception {
        actionBars(level);
        var first = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "weekly-prize-a"));
        var second = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "weekly-prize-b"));
        var a = WeeklyTasks.view(first);
        var b = WeeklyTasks.view(second);
        var dailyA = shopSpecialty(first, a);
        var dailyB = shopSpecialty(second, b);
        submitBoth(first, a);
        progress(second, 0, 0, false);
        submitBoth(second, b);
        earnAndClaim(first, a);
        progress(second, 3, 30, false);
        earnAndClaim(second, b);
        progress(first, 12, 180, true);
        check(ItemStack.matches(dailyA, shopSpecialty(first, a)) && ItemStack.matches(dailyB, shopSpecialty(second, b)),
            "Weekly actions changed daily shop rolls");
        advanceWeek(first, second);
        System.out.println("[CIR test] 10 points, manual rewards, full bags, one claim per row and UUID, specialty pool passed");
    }
}
