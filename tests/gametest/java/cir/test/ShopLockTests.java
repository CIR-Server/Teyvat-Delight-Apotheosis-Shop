package cir.test;

import cir.dailyshop.BlackGoldCard;
import cir.dailyshop.PerfectGemStock;
import cir.dailyshop.ShopDefaults;
import cir.dailyshop.ShopLockReminders;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import cir.dailyshop.ShopLockView;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreRow;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreView;
import com.guoche.teyvatdelight.entity.katheryne.ShopBook;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;

final class ShopLockTests {
    private static void check(boolean ok, String why) {
        if (!ok) throw new IllegalStateException(why);
    }

    private static PerfectGemStock stock(ShopBook book) {
        return (PerfectGemStock) (Object) book;
    }

    private static KatheryneSnapshot packet(long revision, boolean full, int index, List<StoreRow> rows) {
        return new KatheryneSnapshot(1, ItemStack.EMPTY, false, 0, false, List.of(), List.of(), List.of(), "", "",
            revision, !full, index < 0 ? 0 : 5, index, new StoreView(List.of(), ShopLockView.DAILY, rows, 300, full));
    }

    private static void checkDialog(StoreRow offer) {
        var initial = packet(1, true, -1, List.of(offer));
        var updated = packet(2, false, -1, List.of()).merge(initial);
        check(ShopLockView.previewRevision(updated, 1, 0, offer) == 2, "Quest update invalidated lock");
        check(ShopLockView.previewRevision(updated, 2, 0, offer) < 0
            && ShopLockView.previewRevision(updated, 1, 1, offer) < 0, "Wrong menu or slot accepted");
        var replacement = new StoreRow(offer.id(), offer.name(), offer.prices(), offer.outputs(), 0);
        var patched = packet(3, false, 0, List.of(replacement)).merge(updated);
        check(ShopLockView.previewRevision(patched, 1, 0, offer) < 0, "Changed stock accepted");
        var renewed = packet(4, true, -1, List.of(replacement)).merge(updated);
        check(ShopLockView.previewRevision(renewed, 1, 0, offer) < 0, "Same-ID reroll accepted");
    }

    private static void checkMenu(ServerLevel world) throws Exception {
        var player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "lock-menu"));
        var npc = (KatheryneEntity) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("teyvatdelight:katheryne")).create(world);
        npc.setPos(player.position());
        var cards = new ItemStack(BlackGoldCard.SHOP_LOCK.get(), 2);
        player.getInventory().setItem(1, cards);
        var daily = ShopDefinitions.get(ShopLockView.DAILY);
        var id = ShopDefaults.RARITY_OFFER;
        int index = ShopDefinitions.visibleOffers(player, daily).indexOf(daily.offer(id));
        var menu = new KatheryneMenu(1, player.getInventory(), player, npc);
        var frame = KatheryneMenu.class.getDeclaredField("frame");
        frame.setAccessible(true);
        var previous = player.containerMenu;
        player.containerMenu = menu;
        try {
            menu.sendSnapshot();
            menu.handleAction(player, 6, 0, frame.getLong(menu), ShopLockView.DAILY);
            long shown = frame.getLong(menu);
            menu.sendSnapshot();
            menu.handleAction(player, ShopLockView.ACTION, index, shown, id);
            menu.handleAction(player, ShopLockView.ACTION, index, frame.getLong(menu) + 1, id);
            check(cards.getCount() == 2, "Old shop or future revision spent a card");
            long sent = frame.getLong(menu);
            // The parent suppresses identical snapshots. Change an unrelated inventory slot.
            player.getInventory().setItem(2, new ItemStack(Items.COBBLESTONE));
            menu.sendCommissionUpdate();
            check(frame.getLong(menu) > sent, "Inventory sync test did not advance the frame");
            menu.handleAction(player, ShopLockView.ACTION, index, sent, id);
            var entries = stock(KatheryneData.get(player.server).stores).cir$dailyEntries(player);
            check(cards.getCount() == 1 && ShopLockView.held(entries).contains(id), "In-flight inventory sync broke lock");
            menu.handleAction(player, ShopLockView.ACTION, index, sent, id);
            check(cards.getCount() == 1, "Repeated confirmation spent a second card");

            // An actual renewal packet must extend the same entry, and be single-use.
            var entry = (ShopLockView.Entry) entries.get(id);
            long soon = System.currentTimeMillis() + 3_600_000L;
            entry.cir$hold(soon, 0);
            cards.grow(1);
            menu.sendSnapshot();
            long renewFrame = frame.getLong(menu);
            menu.handleAction(player, ShopLockView.RENEW, index, renewFrame, id);
            menu.handleAction(player, ShopLockView.RENEW, index, renewFrame, id);
            check(cards.getCount() == 1 && entry.cir$lockedUntil() == soon + ShopLockView.LOCK_MS,
                "Renewal packet was lost or replayed");
        } finally {
            player.containerMenu = previous;
        }
    }

    // Advance the reminder scheduler's input clock without changing the OS clock or world time.
    private static void checkReminders(ServerLevel world) throws Exception {
        var server = world.getServer();
        var messages = new java.util.ArrayList<Integer>();
        var player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "lock-chat")) {
            @Override public boolean isFakePlayer() { return false; }
            @Override public void sendSystemMessage(Component text) {
                if (text.getContents() instanceof TranslatableContents t
                        && "gui.cir_daily_shop.lock.reminder".equals(t.getKey()))
                    messages.add((int) t.getArgs()[0]);
            }
        };
        var index = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
        index.setAccessible(true);
        @SuppressWarnings("unchecked")
        var online = (java.util.Map<UUID, net.minecraft.server.level.ServerPlayer>) index.get(server.getPlayerList());
        var reminders = new ShopLockReminders();
        var login = ShopLockReminders.class.getDeclaredMethod("login", UUID.class, long.class);
        var tick = ShopLockReminders.class.getDeclaredMethod("tick", MinecraftServer.class, long.class);
        var logout = ShopLockReminders.class.getDeclaredMethod("logout", UUID.class);
        for (var method : List.of(login, tick, logout)) method.setAccessible(true);
        var uuid = player.getUUID();
        online.put(uuid, player);
        try {
            var book = KatheryneData.get(server).stores;
            var daily = ShopDefinitions.get(ShopLockView.DAILY);
            book.row(player, daily, daily.offer(ShopDefaults.RARITY_OFFER));
            var entry = (ShopLockView.Entry) stock(book).cir$dailyEntries(player).get(ShopDefaults.RARITY_OFFER);
            long first = System.currentTimeMillis() + 10_000;
            entry.cir$hold(first + 61 * 60_000L, 0);
            login.invoke(reminders, uuid, first - 10_000);
            tick.invoke(reminders, server, first - 1);
            check(messages.isEmpty(), "Early reminder");
            tick.invoke(reminders, server, first);
            tick.invoke(reminders, server, first + 899_999);
            check(messages.equals(List.of(61)), "Login delay or 15-minute throttle");
            tick.invoke(reminders, server, first + 900_000);
            check(messages.equals(List.of(61, 46)), "Repeated reminder or remaining minutes");
            entry.cir$hold(first + ShopLockView.LOCK_MS, 0);
            tick.invoke(reminders, server, first + 1_800_000);
            check(messages.size() == 2, "Renewal did not suppress pending reminder");
            long threshold = entry.cir$lockedUntil() - ShopLockView.RENEW_MS;
            tick.invoke(reminders, server, threshold);
            check(messages.size() == 2, "Should not warn at exactly two hours");
            tick.invoke(reminders, server, threshold + 1);
            check(messages.equals(List.of(61, 46, 120)), "Missed renewal window");
            logout.invoke(reminders, uuid);
            tick.invoke(reminders, server, threshold + 900_001);
            check(messages.size() == 3, "Reminder after logout");
            System.out.println("[CIR test] Chat reminders, login 10s, 15 min cadence, renewal, two-hour boundary and logout passed");
        } finally {
            online.remove(uuid);
        }
    }

    static void run(ServerLevel level) throws Exception {
        var world = level.getServer().overworld();
        checkReminders(world);
        var p = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "lock-owner"));
        var other = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "lock-other"));
        var book = new ShopBook(() -> {});
        var regular = ShopDefinitions.get("shop");
        var card = BlackGoldCard.SHOP_LOCK.get();
        var listing = regular.offer("teyvatshop:shop_lock_card");
        var sale = book.row(p, regular, listing);
        check(sale.remaining() == 1 && sale.outputs().size() == 1 && sale.outputs().getFirst().icon().is(card)
            && sale.outputs().getFirst().count() == 1 && sale.prices().size() == 1 && sale.prices().getFirst().count() == 10
            && listing.goods().cost().getFirst().item().equals("teyvatdelight:mora"), "Lock card price or limit");
        var daily = ShopDefinitions.get("daily_shop");
        var offer = daily.offer(ShopDefaults.RARITY_OFFER);
        var id = offer.id();
        int index = ShopDefinitions.visibleOffers(p, daily).indexOf(offer);
        var before = book.row(p, daily, offer);
        checkDialog(before);
        checkMenu(world);
        Object first = stock(book).cir$dailyEntries(p).get(id);
        check(ShopLockView.confirm(p, book, index, id, first) == ShopLockView.Result.MISSING, "Free lock");
        check(ShopLockView.LOCK_MS == 86_400_000L && ShopLockView.RENEW_MS == 7_200_000L
            && !ShopLockView.renewable(0) && !ShopLockView.renewable(-1)
            && ShopLockView.renewable(1) && ShopLockView.renewable(ShopLockView.RENEW_MS - 1)
            && !ShopLockView.renewable(ShopLockView.RENEW_MS)
            && !ShopLockView.renewable(ShopLockView.RENEW_MS + 1), "Renewal requires strictly under two hours");
        var cards = new ItemStack(card, 3);
        p.getInventory().setItem(1, cards);
        book.record(p, daily, offer);
        check(ShopLockView.confirm(p, book, index + 1, id, first) == ShopLockView.Result.STALE, "Wrong row");
        long start = System.currentTimeMillis();
        check(ShopLockView.confirm(p, book, index, id, first) == ShopLockView.Result.SUCCESS, "Lock failed");
        long deadline = ((ShopLockView.Entry) first).cir$lockedUntil();
        check(deadline >= start + ShopLockView.LOCK_MS && deadline <= System.currentTimeMillis() + ShopLockView.LOCK_MS
            && cards.getCount() == 2, "Expected one card for 24 real hours");
        check(ShopLockView.confirm(p, book, index, id, first) == ShopLockView.Result.STALE
            && ShopLockView.confirm(p, book, index, id, first, true) == ShopLockView.Result.STALE
            && cards.getCount() == 2 && ((ShopLockView.Entry) first).cir$lockedUntil() == deadline,
            "Duplicate lock or early renewal changed the reservation");
        book.row(other, daily, offer);
        check(ShopLockView.held(stock(book).cir$dailyEntries(other)).isEmpty(), "Shared lock");
        var nbt = book.save(world.registryAccess());
        nbt.getCompound(p.getUUID().toString()).getCompound(daily.id())
            .putLong("Cycle", ShopDefinitions.cycle(p.server, daily) - 1L);
        book = new ShopBook(() -> {});
        book.load(nbt, world.registryAccess());
        // Legacy entries carried only a flag. Migrate once without extending on a second load.
        var legacy = nbt.copy();
        var data = legacy.getCompound(p.getUUID().toString()).getCompound(daily.id())
            .getCompound("Entries").getCompound(id);
        data.remove(ShopLockView.UNTIL_KEY);
        data.putBoolean(ShopLockView.SAVED_KEY, true);
        var oldBook = new ShopBook(() -> {});
        oldBook.load(legacy, world.registryAccess());
        long migrated = ((ShopLockView.Entry) stock(oldBook).cir$dailyEntries(p).get(id)).cir$lockedUntil();
        check(migrated >= deadline && migrated <= System.currentTimeMillis() + ShopLockView.LOCK_MS, "Legacy lock");
        var secondLoad = new ShopBook(() -> {});
        secondLoad.load(oldBook.save(world.registryAccess()), world.registryAccess());
        check(((ShopLockView.Entry) stock(secondLoad).cir$dailyEntries(p).get(id)).cir$lockedUntil() == migrated,
            "Restart extended a migrated lock");
        // Trigger the artificial day change before simulating the near-expiry renewal.
        check(book.row(p, daily, offer).remaining() == 1, "New day discarded the reserved stock");
        var held = (ShopLockView.Entry) stock(book).cir$dailyEntries(p).get(id);
        check(held.cir$lockedUntil() == deadline, "Reload changed the absolute lock deadline");
        // Age the entry, not the system clock. The remaining hour carries over on renewal.
        long soon = System.currentTimeMillis() + 3_600_000L;
        held.cir$hold(soon, 0);
        check(ShopLockView.confirm(p, book, index, id, held, true) == ShopLockView.Result.SUCCESS
            && held.cir$lockedUntil() == soon + ShopLockView.LOCK_MS && cards.getCount() == 1,
            "Renewal did not extend the original deadline by exactly 24 hours");
        check(ShopLockView.confirm(p, book, index, id, held, true) == ShopLockView.Result.STALE
            && cards.getCount() == 1 && held.cir$lockedUntil() == soon + ShopLockView.LOCK_MS,
            "Replayed renewal changed the deadline or charged twice");

        // Use a separate copy so the original can still test both cards and selling out.
        var expiredBook = new ShopBook(() -> {});
        expiredBook.load(book.save(world.registryAccess()), world.registryAccess());
        var expired = (ShopLockView.Entry) stock(expiredBook).cir$dailyEntries(p).get(id);
        check(expired.cir$lockedUntil() == soon + ShopLockView.LOCK_MS, "Renewal lost on reload");
        expired.cir$hold(System.currentTimeMillis() - 1, 0);
        check(ShopLockView.confirm(p, expiredBook, index, id, expired, true) == ShopLockView.Result.STALE
            && cards.getCount() == 1, "Expired reservation was renewed");
        expiredBook.refresh(p, daily);
        check(expiredBook.row(p, daily, offer).remaining() == 2
            && stock(expiredBook).cir$dailyEntries(p).get(id) != expired
            && !ShopLockView.held(stock(expiredBook).cir$dailyEntries(p)).contains(id),
            "Expired lock carried a purchase count or offer into the next stock");

        for (int step = 0; step < 3; step++) {
            if (step == 1) check(stock(book).cir$refreshShops(p), "Manual refresh failed");
            if (step == 2) {
                stock(book).cir$clearPurchases(p);
                book.refresh(p, daily);
            }
            var after = book.row(p, daily, offer);
            check(after.remaining() == 1 && ItemStack.matches(before.outputs().getFirst().icon(), after.outputs().getFirst().icon())
                && ShopLockView.held(stock(book).cir$dailyEntries(p)).contains(id)
                && ((ShopLockView.Entry) stock(book).cir$dailyEntries(p).get(id)).cir$lockedUntil()
                    == soon + ShopLockView.LOCK_MS, "Lost lock or changed its deadline after refresh " + step);
        }
        book.record(p, daily, offer);
        Object sold = stock(book).cir$dailyEntries(p).get(id);
        check(book.remaining(p, daily, offer) == 0 && ShopLockView.held(stock(book).cir$dailyEntries(p)).isEmpty(),
            "Sold out lock still active");
        check(ShopLockView.confirm(p, book, index, id, sold) == ShopLockView.Result.STALE, "Reserved sold-out entry");
        book.refresh(p, daily);
        check(book.remaining(p, daily, offer) == 2
            && ShopLockView.confirm(p, book, index, id, sold) == ShopLockView.Result.STALE && cards.getCount() == 1,
            "Stale lock after refresh or stock failed to return");
    }
}
