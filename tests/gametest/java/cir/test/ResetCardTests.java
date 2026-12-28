package cir.test;

import cir.dailyshop.BlackGoldCard;
import cir.dailyshop.PerfectGemStock;
import cir.dailyshop.WeeklyTasks;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class ResetCardTests {
    private static final class Buyer extends FakePlayer {
        private String lastKey;
        private int lastColor;
        private boolean actionBar;
        Buyer(ServerLevel level, GameProfile profile) { super(level, profile); }
        @Override public void displayClientMessage(net.minecraft.network.chat.Component line, boolean overlay) {
            if (line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                    && (t.getKey().startsWith("item.teyvatshop.reset_card.")
                        || t.getKey().startsWith("item.teyvatshop.shop_refresh_card."))) {
                lastKey = t.getKey();
                lastColor = line.getStyle().getColor().getValue();
                actionBar = overlay;
            }
        }
        void expect(String outcome, int rgb) {
            expect("reset_card", outcome, rgb);
        }
        void expect(String card, String outcome, int rgb) {
            check(actionBar && ("item.teyvatshop." + card + "." + outcome).equals(lastKey) && lastColor == rgb,
                "Wrong reset notification " + lastKey + " / " + lastColor);
            lastKey = null;
        }
    }
    private static final String WEEK = "teyvatshop:reset_card_week";
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    public static void run(ServerLevel level) {
        var npc = (KatheryneEntity) BuiltInRegistries.ENTITY_TYPE
            .get(ResourceLocation.parse("teyvatdelight:katheryne")).create(level);
        var player = new Buyer(level, new GameProfile(UUID.randomUUID(), "reset-buyer"));
        var other = new Buyer(level, new GameProfile(UUID.randomUUID(), "reset-neighbor"));
        var ledger = KatheryneData.get(level.getServer());
        var stores = ledger.stores;
        var timer = (PerfectGemStock) (Object) stores;
        var daily = ShopDefinitions.get("daily_shop");
        var regular = ShopDefinitions.get("shop");
        var gem = daily.offer("cir_apotheosis_gem");
        var bundle = regular.offer("beginner_bundle");
        var mora = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:mora"));
        var reset = BlackGoldCard.RESET.get();
        check(new ItemStack(reset).hasFoil(), "Reset card is missing its glint");
        check(!NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(player, HAND, npc)).isCanceled(),
            "Ordinary Katheryne interaction was intercepted");

        // Give both buyers a real purchased, timed Perfect gem and one ordinary shop purchase.
        for (var buyer : List.of(player, other)) {
            buyer.getRandom().setSeed(984771L);
            for (int i = 0; i < 1024; i++) {
                timer.cir$clearPurchases(buyer);
                stores.row(buyer, daily, gem);
                if (timer.cir$gemSeconds(buyer) != 0) break;
            }
            timer.cir$unlockGem(buyer);
            stores.record(buyer, daily, gem);
            buyer.getInventory().add(new ItemStack(mora, 12));
            check(stores.buy(buyer, regular, bundle).isEmpty() && stores.tradeCount(buyer) == 1
                && stores.remaining(buyer, regular, bundle) == bundle.limit() - 1
                && timer.cir$gemSeconds(buyer) == 600 && stores.remaining(buyer, daily, gem) == 0,
                "Missing reset-card shop fixtures");
            var state = ledger.commissionState(buyer);
            state.remainder = 3;
            state.pending.add(state.nextBonus);
            state.totalCompleted = 15;
        }
        var oldIds = ledger.commissionState(player).quests.stream().map(q -> q.id).toList();
        var oldWeek = WeeklyTasks.view(player).cycleWeek();
        var worldTime = level.getDayTime();
        var keep = new CompoundTag();
        keep.putInt("unrelated", 9);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, keep);
        player.setItemInHand(HAND, new ItemStack(reset, 2));
        player.getInventory().setItem(8, new ItemStack(mora, 25));
        int money = player.getInventory().countItem(mora);
        check(!NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(player, HAND, EntityType.PIG.create(level))).isCanceled()
            && player.getMainHandItem().getCount() == 2, "Another entity triggered the card");
        check(player.interactOn(npc, HAND).consumesAction() && player.getMainHandItem().getCount() == 1
            && player.getInventory().countItem(mora) == money, "Failed to consume exactly one reset card");
        player.expect("success", 0xB5F454);
        var fresh = ledger.commissionState(player);
        check(fresh.remainder == 0 && fresh.pending.isEmpty() && fresh.nextBonus.getFirst().count() == 10
            && fresh.quests.stream().filter(q -> !q.important && !q.urgent).count() == 4
            && fresh.quests.stream().noneMatch(q -> oldIds.contains(q.id)) && fresh.totalCompleted == 15,
            "Daily commissions, milestone or lifetime count were reset incorrectly");
        check(stores.tradeCount(player) == 0 && stores.remaining(player, regular, bundle) == bundle.limit()
            && stores.remaining(player, daily, gem) == 0 && timer.cir$gemSeconds(player) == 600,
            "Reset failed to clear ordinary purchases or disturbed the timed Perfect gem");
        check(WeeklyTasks.view(player).cycleWeek() == oldWeek + 7 && worldTime == level.getDayTime(),
            "Personal week did not advance independently");
        check(ledger.commissionState(other).remainder == 3 && ledger.commissionState(other).pending.size() == 1
            && stores.tradeCount(other) == 1 && stores.remaining(other, regular, bundle) == bundle.limit() - 1
            && timer.cir$gemSeconds(other) == 600 && stores.remaining(other, daily, gem) == 0,
            "Reset affected another player's commissions or purchases");

        // NeoForge restores PlayerPersisted even on death. A second card cannot advance the week again.
        var reborn = new Buyer(level, player.getGameProfile());
        reborn.restoreFrom(player, false);
        var saved = reborn.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        check(saved.getLong(WEEK) == WeeklyTasks.weekKey() && saved.getInt("unrelated") == 9, "Lost weekly quota on death");
        reborn.setItemInHand(HAND, new ItemStack(reset));
        fresh.remainder = 1;
        reborn.interactOn(npc, HAND);
        check(reborn.getMainHandItem().is(reset) && ledger.commissionState(reborn).remainder == 1,
            "Consumed another reset card in the same natural week");
        reborn.expect("failed", 0xFF5555);
        saved.putLong(WEEK, WeeklyTasks.weekKey() - 7);
        reborn.interactOn(npc, HAND);
        check(reborn.getMainHandItem().isEmpty() && ledger.commissionState(reborn).remainder == 0,
            "Did not restore the reset allowance in the next natural week");
        reborn.expect("success", 0xB5F454);

        var card = BlackGoldCard.SHOP_REFRESH.get();
        var beforeDaily = cir.dailyshop.DailyRefresh.view(other);
        var beforeWeekly = WeeklyTasks.view(other);
        var beforeIds = ledger.commissionState(other).quests.stream().map(q -> q.id).toList();
        stores.record(reborn, regular, bundle);
        other.setItemInHand(HAND, new ItemStack(card, 3));
        check(other.interactOn(npc, HAND).consumesAction() && other.getMainHandItem().getCount() == 2,
            "Shop refresh did not use one card");
        other.expect("shop_refresh_card", "success", 0xB5F454);
        check(stores.remaining(other, regular, bundle) == bundle.limit() && stores.remaining(other, daily, gem) == 0
            && timer.cir$gemSeconds(other) == 600 && stores.tradeCount(other) == 1
            && stores.remaining(reborn, regular, bundle) == bundle.limit() - 1, "Incorrect personal shop refresh");
        check(beforeDaily != null && beforeDaily.equals(cir.dailyshop.DailyRefresh.view(other))
            && beforeIds.equals(ledger.commissionState(other).quests.stream().map(q -> q.id).toList())
            && ledger.commissionState(other).remainder == 3 && ledger.commissionState(other).pending.size() == 1
            && ledger.commissionState(other).totalCompleted == 15 && beforeWeekly.equals(WeeklyTasks.view(other))
            && !other.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).contains(WEEK),
            "Shop refresh altered quests, weekly progress or the reset card allowance");
        checkTrader(level, other, reborn);
    }

    private static void checkTrader(ServerLevel level, Buyer buyer, Buyer neighbor) {
        var card = BlackGoldCard.SHOP_REFRESH.get();
        var trader = EntityType.WANDERING_TRADER.create(level);
        buyer.getCooldowns().removeCooldown(card);
        var offers = trader.getOffers();
        offers.clear();
        var sold = new MerchantOffer(new ItemCost(Items.EMERALD, 3), new ItemStack(Items.CACTUS), 4, 0, 0.05F);
        var partial = new MerchantOffer(new ItemCost(Items.EMERALD, 2), new ItemStack(Items.PACKED_ICE), 3, 0, 0F);
        var gem = new MerchantOffer(new ItemCost(Items.EMERALD, 32),
            new ItemStack(dev.shadowsoffire.apotheosis.Apoth.Items.GEM), 1, 0, 0F);
        var mora = new MerchantOffer(new ItemCost(Items.EMERALD, 16),
            new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:mora")), 2), 5, 0, 0F);
        sold.setToOutOfStock();
        partial.increaseUses();
        gem.setToOutOfStock();
        mora.setToOutOfStock();
        offers.addAll(List.of(sold, partial, gem, mora));
        trader.setTradingPlayer(neighbor);
        buyer.interactOn(trader, HAND);
        buyer.expect("shop_refresh_card", "busy", 0xFF5555);
        check(sold.isOutOfStock() && buyer.getMainHandItem().getCount() == 2, "Restocked a busy trader");
        trader.setTradingPlayer(null);
        buyer.interactOn(trader, HAND);
        buyer.expect("shop_refresh_card", "restocked", 0xB5F454);
        check(buyer.getMainHandItem().getCount() == 1 && offers.equals(List.of(sold, partial, gem, mora))
            && sold.getUses() == 0 && sold.getMaxUses() == 4 && sold.getCostA().getCount() == 3
            && partial.getUses() == 1 && gem.isOutOfStock() && mora.getUses() == 0,
            "Restock altered trade terms, an unsold offer or an Apotheosis gem");
        buyer.getCooldowns().removeCooldown(card);
        buyer.interactOn(trader, HAND);
        buyer.expect("shop_refresh_card", "empty", 0xFF5555);
        check(buyer.getMainHandItem().getCount() == 1 && gem.isOutOfStock(), "Used a card with only gems sold out");
    }
}
