package cir.dailyshop;

import net.minecraft.server.level.ServerPlayer;

/** The packet handlers record only a timestamp. The sampler reads it on the player's turn. */
public interface ActiveInput {
    void cir$interact();
    long cir$lastInteraction();

    static void mark(ServerPlayer player) {
        if (player.connection instanceof ActiveInput input) input.cir$interact();
    }
}
