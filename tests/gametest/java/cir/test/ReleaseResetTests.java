package cir.test;

import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;

final class ReleaseResetTests {
    private static void check(boolean ok, String why) {
        if (!ok) throw new IllegalStateException(why);
    }

    static void run(ServerLevel level) throws Exception {
        var load = KatheryneData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        load.setAccessible(true);
        var people = List.of(new FakePlayer(level, new GameProfile(UUID.randomUUID(), "old-one")),
                             new FakePlayer(level, new GameProfile(UUID.randomUUID(), "old-two")));
        var shop = ShopDefinitions.get("daily_shop");
        var offer = shop.offer("cir_apotheosis_gem");
        var old = new KatheryneData();
        for (var player : people) {
            old.commissionState(player).remainder = 2;
            player.getRandom().setSeed(8L); // Keep this fixture on a two-purchase gem.
            old.stores.products(player, shop, offer);
            old.stores.record(player, shop, offer);
            check(old.stores.remaining(player, shop, offer) == 1, "Old shop was empty");
        }
        var tag = old.save(new CompoundTag(), level.registryAccess());
        tag.remove("cir_daily_shop:stock_format");
        var unversioned = (KatheryneData) load.invoke(null, tag.copy(), level.registryAccess());
        var initial = unversioned.save(new CompoundTag(), level.registryAccess());
        check(unversioned.isDirty() && initial.getCompound("Stores").isEmpty()
            && initial.getCompound("Commissions").isEmpty(), "Unversioned shop data survived");
        tag.putInt("cir_daily_shop:stock_format", 1); // beta-3
        var fresh = (KatheryneData) load.invoke(null, tag, level.registryAccess());
        check(fresh.isDirty(), "Missing first-release save");
        var clean = fresh.save(new CompoundTag(), level.registryAccess());
        check(clean.getCompound("Stores").isEmpty() && clean.getCompound("Commissions").isEmpty(),
              "Old or offline player still has stale data");
        for (var player : people) {
            var next = fresh.commissionState(player);
            check(next.remainder == 0 && next.nextBonus.getFirst().count() == 10, "Stale milestone");
            check(next.quests.stream().filter(q -> !q.important && !q.urgent).count() == 4, "Missing new quests");
            check(fresh.stores.remaining(player, shop, offer) == 2, "Missing restock");
            next.remainder = 1;
            player.getRandom().setSeed(8L);
            fresh.stores.products(player, shop, offer);
            fresh.stores.record(player, shop, offer);
        }
        var saved = fresh.save(new CompoundTag(), level.registryAccess());
        var loaded = (KatheryneData) load.invoke(null, saved, level.registryAccess());
        for (var player : people) {
            check(loaded.commissionState(player).remainder == 1, "Repeated daily reset");
            check(loaded.stores.remaining(player, shop, offer) == 1, "Repeated shop reset");
            check(ItemStack.matches(fresh.stores.products(player, shop, offer).getFirst().icon(),
                    loaded.stores.products(player, shop, offer).getFirst().icon()), "Daily stock rerolled on restart");
        }
        System.out.println("[CIR test] Old Katheryne ledger wiped once, unversioned and beta-3, both offline players and reload passed");
    }
}
