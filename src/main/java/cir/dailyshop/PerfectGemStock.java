package cir.dailyshop;

import java.util.Map;
import net.minecraft.server.level.ServerPlayer;

public interface PerfectGemStock {
    Object cir$stockIdentity(ServerPlayer player, String store);
    Map<String, Object> cir$dailyEntries(ServerPlayer player);
    void cir$reserveOffer(ServerPlayer player, String key, ShopLockView.Entry entry, long until);
    int cir$gemSeconds(ServerPlayer player);
    void cir$unlockGem(ServerPlayer player);
    boolean cir$expireGem(ServerPlayer player);
    boolean cir$refreshShops(ServerPlayer player);
    void cir$clearPurchases(ServerPlayer player);
}
