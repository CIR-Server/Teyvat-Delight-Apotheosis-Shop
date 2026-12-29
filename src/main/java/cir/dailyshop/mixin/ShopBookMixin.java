package cir.dailyshop.mixin;

import cir.dailyshop.CompassInventory;
import cir.dailyshop.DailyShop;
import cir.dailyshop.DailyShopClock;
import cir.dailyshop.GemTimerView;
import cir.dailyshop.PerfectGemStock;
import cir.dailyshop.RegionalShop;
import cir.dailyshop.ShopDefaults;
import cir.dailyshop.ShopLockView;
import cir.dailyshop.ShopEnchanting;
import cir.dailyshop.TreasureCompass;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneShopConfig;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot;
import com.guoche.teyvatdelight.entity.katheryne.ShopBook;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.InstrumentTags;
import net.minecraft.world.item.InstrumentItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ShopBook.class, remap = false)
public abstract class ShopBookMixin implements PerfectGemStock {
    @Shadow @Final private Map<UUID, Map<String, ShopStockAccess>> players;
    @Shadow @Final private Map<UUID, ?> trades;
    @Shadow @Final private Runnable dirty;
    @Unique private static final String cir$untilKey = "cir_daily_shop:perfect_until";
    @Unique private static final String cir$daily = "daily_shop";
    @Unique private static final ResourceLocation cir$quantum = ResourceLocation.parse("kubejs:stella_quantum_gem");
    // No record for other offers. -1 means frozen until seen. Otherwise this is a gameTime deadline.
    @Unique private final Map<UUID, Long> cir$until = new HashMap<>();

    @Override public Object cir$stockIdentity(ServerPlayer player, String store) {
        var shops = players.get(player.getUUID());
        return shops == null ? null : shops.get(store);
    }

    @ModifyExpressionValue(method = "stock", at = @At(value = "INVOKE",
        target = "Lcom/guoche/teyvatdelight/entity/katheryne/ShopDefinitions;cycle(Lnet/minecraft/server/MinecraftServer;Lcom/guoche/teyvatdelight/entity/katheryne/ShopDefinitions$Shop;)J"),
        require = 1, allow = 1)
    private long cir$settlementCycle(long current, ServerPlayer player, ShopDefinitions.Shop shop) {
        return player.containerMenu instanceof DailyShopClock.Checkout checkout
            ? checkout.cir$purchaseCycle(player, shop, current) : current;
    }

    @Override public Map<String, Object> cir$dailyEntries(ServerPlayer player) {
        var shops = players.get(player.getUUID());
        var stock = shops == null ? null : shops.get(cir$daily);
        return stock == null ? Map.of() : stock.cir$entries();
    }

    @Override public void cir$reserveOffer(ServerPlayer player, String key, ShopLockView.Entry entry, long until) {
        long paused = entry.cir$pausedGemTicks();
        if (GemTimerView.OFFER.equals(key) && entry.cir$isPerfect()) {
            Long end = cir$until.remove(player.getUUID());
            if (end != null) paused = end < 0 ? -1 : Math.max(1, end - player.server.overworld().getGameTime());
        }
        entry.cir$hold(until, paused);
        dirty.run();
    }

    @Inject(method = "record", at = @At("TAIL"))
    private void cir$afterPurchase(ServerPlayer player, ShopDefinitions.Shop shop, ShopDefinitions.Offer offer,
                                    CallbackInfo ci) {
        if (!cir$daily.equals(shop.id())) return;
        if (cir$dailyEntries(player).get(offer.id()) instanceof ShopLockView.Entry entry && entry.cir$isHeld()
                && ((ShopBook) (Object) this).remaining(player, shop, offer) == 0) {
            entry.cir$hold(0L, 0L);
            cir.dailyshop.ShopLockReminders.changed(player);
            dirty.run();
        }
    }

    @Override public boolean cir$refreshShops(ServerPlayer player) {
        var regular = ShopDefinitions.get("shop");
        var daily = ShopDefinitions.get(cir$daily);
        if (!CommissionConfig.runtimeValid || !ShopDefinitions.available(player, regular)
                || !ShopDefinitions.available(player, daily)) return false;

        // Native refresh replaces a whole Stock before rolling its products. Stage both replacements
        // together, preserving lifetime trade counts, custom shops and all commission state.
        var book = (ShopBook) (Object) this;
        UUID id = player.getUUID();
        cir$expireGem(player);
        var previous = players.get(id);
        Long timer = cir$until.get(id);
        // Both the unseen lock and the running Perfect timer survive a manual refresh.
        players.put(id, previous == null ? new HashMap<>() : new HashMap<>(previous));
        try {
            book.refresh(player, regular);
            book.refresh(player, daily);
            // DailyShop.finish returns an empty list on a failed roll. Check the saved results
            // before charging the card, skipping hidden/locked offers and unrelated add-ons.
            for (var offer : daily.offers()) {
                if (DailyShop.manages(offer.id()) && ShopDefinitions.available(player, daily, offer)
                        && book.products(player, daily, offer).isEmpty()) {
                    throw new IllegalStateException("Empty daily offer " + offer.id());
                }
            }
            return true;
        } catch (RuntimeException failure) {
            if (previous == null) players.remove(id);
            else players.put(id, previous);
            if (timer == null) cir$until.remove(id);
            else cir$until.put(id, timer);
            org.slf4j.LoggerFactory.getLogger("Teyvat Shop").error("Failed to refresh shops for {}", id, failure);
            return false;
        }
    }

    @Override public void cir$clearPurchases(ServerPlayer player) {
        // The full reset also rerolls ordinary goods. Leave paid reservations in place until
        // refresh() transfers the same entries, including their existing purchase counts.
        UUID id = player.getUUID();
        cir$expireGem(player);
        boolean keepPerfect = cir$until.containsKey(id);
        var shops = players.get(id);
        if (shops != null) {
            shops.keySet().removeIf(name -> !cir$daily.equals(name));
            var saved = shops.get(cir$daily);
            if (saved != null) {
                saved.cir$entries().entrySet().removeIf(e ->
                    !(keepPerfect && GemTimerView.OFFER.equals(e.getKey()))
                    && !((ShopLockView.Entry) e.getValue()).cir$isHeld());
                if (saved.cir$entries().isEmpty()) shops.remove(cir$daily);
            }
            if (shops.isEmpty()) players.remove(id);
        }
        trades.remove(id);
        dirty.run();
    }

    @Override public int cir$gemSeconds(ServerPlayer player) {
        Long end = cir$until.get(player.getUUID());
        if (end == null) return 0;
        if (end == -1L) return GemTimerView.LOCKED;
        long ticks = end - player.server.overworld().getGameTime();
        return ticks <= 0 ? 0 : (int) Math.min(600L, (ticks + 19L) / 20L);
    }

    @Override public void cir$unlockGem(ServerPlayer player) {
        if (cir$until.replace(player.getUUID(), -1L, player.server.overworld().getGameTime() + 12000L)) dirty.run();
    }

    @Override public boolean cir$expireGem(ServerPlayer player) {
        UUID id = player.getUUID();
        Long end = cir$until.get(id);
        if (end == null) {
            // Paid time uses a wall clock. The independent Perfect offer uses game ticks.
            if (cir$dailyEntries(player).get(GemTimerView.OFFER) instanceof ShopLockView.Entry gem
                    && gem.cir$pausedGemTicks() != 0 && !gem.cir$isHeld()) {
                long ticks = gem.cir$pausedGemTicks();
                gem.cir$hold(0L, 0L);
                cir$until.put(id, ticks < 0 ? -1L : player.server.overworld().getGameTime() + ticks);
                dirty.run();
            }
            return false;
        }
        if (end == -1L || player.server.overworld().getGameTime() < end) return false;
        cir$until.remove(id);
        var shops = players.get(id);
        if (shops != null && shops.get(cir$daily) != null) shops.get(cir$daily).cir$entries().remove(GemTimerView.OFFER);
        dirty.run();
        return true;
    }

    @Inject(method = "stock", at = @At("HEAD"))
    private void cir$checkExpiration(ServerPlayer player, ShopDefinitions.Shop shop, CallbackInfoReturnable<?> callback) {
        if (cir$daily.equals(shop.id())) cir$expireGem(player);
    }

    // Carry the rolled stack and Bought count together on both a new day and a manual refresh.
    @WrapOperation(method = {"stock", "refresh(Lnet/minecraft/server/level/ServerPlayer;Lcom/guoche/teyvatdelight/entity/katheryne/ShopDefinitions$Shop;)V"},
        at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),
        require = 2, allow = 2)
    private Object cir$keepPerfect(Map<?, ?> map, Object key, Object replacement, Operation<Object> put,
                                    ServerPlayer player, ShopDefinitions.Shop shop) {
        if (cir$daily.equals(key) && map.get(key) instanceof ShopStockAccess previous) {
            boolean perfectTimer = !cir$expireGem(player) && cir$until.containsKey(player.getUUID());
            var next = ((ShopStockAccess) replacement).cir$entries();
            for (var offer : shop.offers()) {
                Object entry = previous.cir$entries().get(offer.id());
                if (entry instanceof ShopLockView.Entry state
                        && (state.cir$isHeld() || perfectTimer && GemTimerView.OFFER.equals(offer.id()))) {
                    next.put(offer.id(), entry);
                }
            }
        }
        return put.call(map, key, replacement);
    }

    @ModifyReturnValue(method = "remaining", at = @At("RETURN"))
    private int cir$singlePerfect(int remaining, ServerPlayer player, ShopDefinitions.Shop shop, ShopDefinitions.Offer offer) {
        if (!cir$daily.equals(shop.id()) || !GemTimerView.OFFER.equals(offer.id())) return remaining;
        // A reserved perfect gem has no timer. It must still be limited to one even after sale.
        if (!cir$until.containsKey(player.getUUID())
                && !(cir$dailyEntries(player).get(offer.id()) instanceof ShopLockView.Entry e && e.cir$isPerfect()))
            return remaining;
        return remaining == offer.limit() ? 1 : 0;
    }

    @Inject(method = "save", at = @At("RETURN"))
    private void cir$saveGems(HolderLookup.Provider registries, CallbackInfoReturnable<CompoundTag> callback) {
        CompoundTag root = callback.getReturnValue();
        cir$until.forEach((id, end) -> root.getCompound(id.toString()).getCompound(cir$daily).putLong(cir$untilKey, end));
        players.forEach((id, shops) -> {
            var stock = shops.get(cir$daily);
            if (stock == null) return;
            var entries = root.getCompound(id.toString()).getCompound(cir$daily).getCompound("Entries");
            stock.cir$entries().forEach((key, value) -> {
                var entry = (ShopLockView.Entry) value;
                if (entry.cir$lockedUntil() == 0L && entry.cir$pausedGemTicks() == 0L) return;
                var saved = entries.getCompound(key);
                if (entry.cir$isHeld()) saved.putLong(ShopLockView.UNTIL_KEY, entry.cir$lockedUntil());
                // An offline player's lock can expire between saves, before the gem is resumed.
                if (entry.cir$pausedGemTicks() != 0L)
                    saved.putLong(ShopLockView.PAUSED_KEY, entry.cir$pausedGemTicks());
            });
        });
    }

    @Inject(method = "load", at = @At("TAIL"))
    private void cir$readGems(CompoundTag root, HolderLookup.Provider registries, CallbackInfo callback) {
        cir$until.clear();
        players.forEach((id, shops) -> {
            var stock = shops.get(cir$daily);
            if (stock == null) return;
            CompoundTag data = root.getCompound(id.toString()).getCompound(cir$daily);
            var entries = data.getCompound("Entries");
            stock.cir$entries().forEach((key, value) -> {
                CompoundTag saved = entries.getCompound(key);
                var entry = (ShopLockView.Entry) value;
                long until = saved.getLong(ShopLockView.UNTIL_KEY);
                long paused = saved.getLong(ShopLockView.PAUSED_KEY);
                if (until == 0L && saved.getBoolean(ShopLockView.SAVED_KEY)) {
                    // Old saves knew only a boolean and have no start date.
                    until = System.currentTimeMillis() + ShopLockView.LOCK_MS;
                    if (GemTimerView.OFFER.equals(key) && entry.cir$isPerfect()) paused = -1L;
                    dirty.run();
                }
                entry.cir$hold(until, paused);
            });
            if (stock.cir$entries().get(GemTimerView.OFFER) instanceof ShopLockView.Entry gem
                    && !gem.cir$isHeld() && data.contains(cir$untilKey, Tag.TAG_LONG))
                cir$until.put(id, data.getLong(cir$untilKey));
        });
    }

    // The second read guards random draws. Let ShopBook replace a forbidden saved roll
    // on the original Entry, preserving Bought and every other offer.
    @ModifyExpressionValue(method = "products", at = @At(value = "FIELD",
        target = "Lcom/guoche/teyvatdelight/entity/katheryne/ShopBook$Entry;rolled:Ljava/util/List;",
        opcode = Opcodes.GETFIELD, ordinal = 1), require = 1, allow = 1, remap = false)
    private List<ItemStack> cir$checkSavedGear(List<ItemStack> rolled, ServerPlayer player,
            ShopDefinitions.Shop shop, ShopDefinitions.Offer offer) {
        if (rolled == null || !cir$daily.equals(shop.id())
                || !("cir_mythic_gear".equals(offer.id()) || "cir_diamond_gear".equals(offer.id()))) return rolled;
        for (var stack : rolled) {
            if (DailyShop.restrictedGear(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return null;
            // Only the second slot guarantees a table roll. Diamond fallback gear is sold without one.
            if ("cir_mythic_gear".equals(offer.id()) && !ShopEnchanting.valid(stack)) return null;
        }
        return rolled;
    }

    // Number each paid shipment, including a full-inventory drop, never the reusable display stack.
    @ModifyExpressionValue(method = "buy", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;"),
        require = 1, allow = 1, remap = false)
    private ItemStack cir$numberCompass(ItemStack shipment, ServerPlayer player) {
        TreasureCompass.issue(player.server, shipment);
        return shipment;
    }

    @Inject(method = "buy", at = @At("HEAD"), cancellable = true)
    private void cir$checkRegion(ServerPlayer player, ShopDefinitions.Shop shop, ShopDefinitions.Offer offer,
                                 CallbackInfoReturnable<String> result) {
        // A pack may give this fixed offer a custom ID. Check the purchased goods before payment.
        int compasses = 0;
        if (offer.goods() != null && offer.goods().fixed()) {
            for (var stack : offer.goods().sell()) {
                if ("teyvatshop:treasure_compass".equals(stack.item())
                        || "teyvatshop:ascended_treasure_compass".equals(stack.item())) compasses += stack.count();
            }
        }
        if (compasses > 1 || (compasses == 1 && CompassInventory.has(player))) {
            result.setReturnValue(CompassInventory.LIMIT);
            return;
        }
        if (RegionalShop.regional(offer) && (!(player.containerMenu instanceof RegionalShop.Menu menu)
                || !menu.cir$allowsRegional(player, shop, offer))) {
            result.setReturnValue("gui.teyvatdelight.katheryne.stale");
        }
    }

    // Modify only the newly drawn list, before the original code saves it to Entry.rolled.
    @ModifyExpressionValue(
        method = "products",
        slice = @Slice(from = @At(value = "INVOKE", target = "Lcom/guoche/teyvatdelight/entity/katheryne/CommissionConfig;drawChoices(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/List;IZ)Ljava/util/List;")),
        at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;toList()Ljava/util/List;", ordinal = 0),
        require = 1, allow = 1, remap = false
    )
    private List<ItemStack> cir$generateProducts(List<ItemStack> rolled, ServerPlayer player,
                                                 ShopDefinitions.Shop shop, ShopDefinitions.Offer offer) {
        if ("shop".equals(shop.id()) && RegionalShop.HORN.equals(offer.id()) && rolled.size() == 1
                && rolled.getFirst().is(Items.GOAT_HORN)) {
            // Persist the instrument on the rolled stack so the preview and the purchase agree.
            InstrumentItem.setRandom(rolled.getFirst(), InstrumentTags.GOAT_HORNS, player.getRandom());
        }
        if (!cir$daily.equals(shop.id())) return rolled;
        var result = DailyShop.finish(rolled, player, offer.id());
        if (GemTimerView.OFFER.equals(offer.id()) && result.size() == 1
                && result.getFirst().get(Apoth.Components.PURITY) == Purity.PERFECT) {
            cir$until.put(player.getUUID(), -1L);
        }
        return result;
    }

    // Use the exact stack read by this preview or purchase. A locked row never reads a product.
    @ModifyExpressionValue(
        method = {"row", "buy"},
        at = @At(value = "INVOKE", target = "Lcom/guoche/teyvatdelight/entity/katheryne/ShopBook;products(Lnet/minecraft/server/level/ServerPlayer;Lcom/guoche/teyvatdelight/entity/katheryne/ShopDefinitions$Shop;Lcom/guoche/teyvatdelight/entity/katheryne/ShopDefinitions$Offer;)Ljava/util/List;"),
        require = 2, allow = 2, remap = false
    )
    private List<KatheryneSnapshot.StackAmount> cir$priceProduct(List<KatheryneSnapshot.StackAmount> products,
            ServerPlayer player, ShopDefinitions.Shop shop, ShopDefinitions.Offer offer,
            @Share("dailyPrice") LocalRef<List<KatheryneShopConfig.RawStack>> price) {
        if (!cir$daily.equals(shop.id()) || products.size() != 1) return products;
        ItemStack stack = products.getFirst().icon();
        if (ShopDefaults.RARITY_OFFER.equals(offer.id())) {
            var tier = ShopDefaults.rarityMaterial(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            if (tier != null) price.set(List.of(
                new KatheryneShopConfig.RawStack("teyvatdelight:primogem", tier.primogems()),
                new KatheryneShopConfig.RawStack("teyvatdelight:mora", tier.mora())));
        } else if (GemTimerView.OFFER.equals(offer.id()) && stack.get(Apoth.Components.PURITY) == Purity.PERFECT) {
            String material = BuiltInRegistries.ITEM.containsKey(cir$quantum)
                ? cir$quantum.toString() : "minecraft:netherite_ingot";
            price.set(List.of(new KatheryneShopConfig.RawStack("teyvatdelight:primogem", 64),
                new KatheryneShopConfig.RawStack(material, 4)));
        } else if ("cir_mythic_gear".equals(offer.id())) {
            var gems = new KatheryneShopConfig.RawStack("teyvatdelight:primogem", DailyShop.mythicPrice(stack));
            price.set(stack.is(Items.MACE)
                ? List.of(gems, new KatheryneShopConfig.RawStack("minecraft:heavy_core", 1))
                : List.of(gems));
        }
        return products;
    }

    @ModifyExpressionValue(
        method = {"row", "buy"},
        at = @At(value = "INVOKE", target = "Lcom/guoche/teyvatdelight/entity/katheryne/KatheryneShopConfig$DailyEntry;cost()Ljava/util/List;"),
        require = 3, allow = 3, remap = false
    )
    private List<KatheryneShopConfig.RawStack> cir$dailyCost(List<KatheryneShopConfig.RawStack> cost,
            @Share("dailyPrice") LocalRef<List<KatheryneShopConfig.RawStack>> price) {
        return price.get() == null ? cost : price.get();
    }
}
