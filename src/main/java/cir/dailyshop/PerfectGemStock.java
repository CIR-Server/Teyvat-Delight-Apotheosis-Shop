package cir.dailyshop;

import net.minecraft.server.level.ServerPlayer;

public interface PerfectGemStock {
    int cir$gemSeconds(ServerPlayer player);
    void cir$unlockGem(ServerPlayer player);
    boolean cir$expireGem(ServerPlayer player);
    void cir$clearPurchases(ServerPlayer player);
}
