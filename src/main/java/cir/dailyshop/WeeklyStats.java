package cir.dailyshop;

import dev.shadowsoffire.apotheosis.advancements.predicates.InvaderPredicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.StatFormatter;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class WeeklyStats {
    // Farmer's Delight 1.3.4 does not record a cooking-pot interaction stat.
    private static final DeferredRegister<ResourceLocation> CUSTOM =
        DeferredRegister.create(Registries.CUSTOM_STAT, "cir_daily_shop");
    private static final java.util.function.Supplier<ResourceLocation> POT =
        CUSTOM.register("interact_with_cooking_pot", id -> id);

    private static final java.util.function.Supplier<ResourceLocation> ONLINE =
        CUSTOM.register("online_time", id -> id);

    private WeeklyStats() {}

    public static void register(IEventBus bus) {
        CUSTOM.register(bus);
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            Stats.CUSTOM.get(POT.get(), StatFormatter.DEFAULT);
            Stats.CUSTOM.get(ONLINE.get(), seconds -> String.format(java.util.Locale.ROOT,
                "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60));
        }));
    }

    static void activeSeconds(ServerPlayer player, int seconds) {
        // Goes through vanilla ServerStatsCounter and updates objectives bound to this criterion.
        if (seconds > 0) player.awardStat(Stats.CUSTOM.get(ONLINE.get()), seconds);
    }

    public static int potUses(ServerPlayer player) {
        return player.getStats().getValue(Stats.CUSTOM.get(POT.get()));
    }

    public static void cookingPot(Player user) {
        if (!(user instanceof ServerPlayer player) || player.isSpectator()) return;
        int before = potUses(player);
        player.awardStat(POT.get());
        if (potUses(player) > before) WeeklyTasks.onPot(player);
    }

    public static void creditedKill(ServerPlayer player, Entity victim) {
        // Match Apotheosis's advancement predicate, including its modded invader types.
        if (victim instanceof Mob && !player.isSpectator()
                && InvaderPredicate.INSTANCE.matches(victim, player.serverLevel(), player.position())) {
            WeeklyTasks.onInvader(player);
            CombatCommissions.invader(player);
        }
    }
}
