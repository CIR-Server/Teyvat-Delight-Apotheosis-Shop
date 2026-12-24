package cir.dailyshop.mixin;

import cir.dailyshop.DailyShop;
import cir.dailyshop.GemTimerView;
import cir.dailyshop.PerfectGemStock;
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

    @Override public void cir$clearPurchases(ServerPlayer player) {
        // Ordinary daily refresh preserves locked gems. A reset card discards the entire personal stock.
        UUID id = player.getUUID();
        cir$until.remove(id);
        players.remove(id);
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
        if (end == null || end == -1L || player.server.overworld().getGameTime() < end) return false;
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

    // Transfer only the one original Entry, including its rolled item and Bought count, across a reset.
    @WrapOperation(method = {"stock", "refresh(Lnet/minecraft/server/level/ServerPlayer;Lcom/guoche/teyvatdelight/entity/katheryne/ShopDefinitions$Shop;)V"},
        at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),
        require = 2, allow = 2)
    private Object cir$keepPerfect(Map<?, ?> map, Object key, Object replacement, Operation<Object> put,
                                    ServerPlayer player, ShopDefinitions.Shop shop) {
        if (cir$daily.equals(key) && cir$until.containsKey(player.getUUID()) && !cir$expireGem(player)
                && map.get(key) instanceof ShopStockAccess previous) {
            Object entry = previous.cir$entries().get(GemTimerView.OFFER);
            if (entry != null) ((ShopStockAccess) replacement).cir$entries().put(GemTimerView.OFFER, entry);
        }
        return put.call(map, key, replacement);
    }

    @ModifyReturnValue(method = "remaining", at = @At("RETURN"))
    private int cir$singlePerfect(int remaining, ServerPlayer player, ShopDefinitions.Shop shop, ShopDefinitions.Offer offer) {
        if (!cir$daily.equals(shop.id()) || !GemTimerView.OFFER.equals(offer.id())
                || !cir$until.containsKey(player.getUUID())) return remaining;
        return remaining == offer.limit() ? 1 : 0;
    }

    @Inject(method = "save", at = @At("RETURN"))
    private void cir$saveGems(HolderLookup.Provider registries, CallbackInfoReturnable<CompoundTag> callback) {
        CompoundTag root = callback.getReturnValue();
        cir$until.forEach((id, end) -> root.getCompound(id.toString()).getCompound(cir$daily).putLong(cir$untilKey, end));
    }

    @Inject(method = "load", at = @At("TAIL"))
    private void cir$readGems(CompoundTag root, HolderLookup.Provider registries, CallbackInfo callback) {
        cir$until.clear();
        players.forEach((id, shops) -> {
            var stock = shops.get(cir$daily);
            if (stock == null || !stock.cir$entries().containsKey(GemTimerView.OFFER)) return;
            CompoundTag data = root.getCompound(id.toString()).getCompound(cir$daily);
            if (data.contains(cir$untilKey, Tag.TAG_LONG)) cir$until.put(id, data.getLong(cir$untilKey));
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
        }
        return rolled;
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
            @Share("dailyStock") LocalRef<ItemStack> stock) {
        if (cir$daily.equals(shop.id()) && products.size() == 1 &&
                ("cir_mythic_gear".equals(offer.id()) || (GemTimerView.OFFER.equals(offer.id())
                    && products.getFirst().icon().get(Apoth.Components.PURITY) == Purity.PERFECT))) {
            stock.set(products.getFirst().icon());
        }
        return products;
    }

    @ModifyExpressionValue(
        method = {"row", "buy"},
        at = @At(value = "INVOKE", target = "Lcom/guoche/teyvatdelight/entity/katheryne/KatheryneShopConfig$DailyEntry;cost()Ljava/util/List;"),
        require = 3, allow = 3, remap = false
    )
    private List<KatheryneShopConfig.RawStack> cir$dailyCost(List<KatheryneShopConfig.RawStack> cost,
            @Share("dailyStock") LocalRef<ItemStack> stock) {
        ItemStack stack = stock.get();
        if (stack == null) return cost;
        if (stack.get(Apoth.Components.PURITY) == Purity.PERFECT) {
            String material = BuiltInRegistries.ITEM.containsKey(cir$quantum)
                ? cir$quantum.toString() : "minecraft:netherite_ingot";
            var extra = new KatheryneShopConfig.RawStack(material, 4);
            return List.of(new KatheryneShopConfig.RawStack("teyvatdelight:primogem", 64), extra);
        }
        var gems = new KatheryneShopConfig.RawStack("teyvatdelight:primogem", DailyShop.mythicPrice(stack));
        return stack.is(Items.MACE)
            ? List.of(gems, new KatheryneShopConfig.RawStack("minecraft:heavy_core", 1))
            : List.of(gems);
    }
}
