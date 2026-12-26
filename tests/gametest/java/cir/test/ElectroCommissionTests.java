package cir.test;

import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.util.DamageSourceExtension;
import dev.shadowsoffire.apothic_attributes.api.ALObjects;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;

final class ElectroCommissionTests {
    private static final String ID = "cir_daily_shop:electro";

    private static void expect(CommissionBook.Instance quest, int expected, String step) {
        int actual = quest.objectives.getFirst().progress;
        if (actual != expected) throw new IllegalStateException(step + ": expected " + expected + ", got " + actual);
    }

    static void run(ServerLevel level) throws Exception {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "test-electro"));
        player.getAttribute(ALObjects.Attributes.CRIT_CHANCE).setBaseValue(0);
        player.getAttribute(ALObjects.Attributes.CRIT_DAMAGE).setBaseValue(1);
        var data = KatheryneData.get(level.getServer());
        var state = data.commissionState(player);
        state.quests.clear();
        var template = CommissionConfig.settings().templates().stream().filter(t -> t.id().equals(ID)).findFirst().orElseThrow();
        var accept = CommissionBook.class.getDeclaredMethod("accept", ServerPlayer.class, CommissionBook.State.class,
                CommissionConfig.Template.class, long.class);
        accept.setAccessible(true);
        accept.invoke(data.commissions, player, state, template, state.cycle);
        var quest = state.quests.stream().filter(q -> q.template.equals(ID)).findFirst().orElseThrow();

        var cow = EntityType.COW.create(level);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        cow.setHealth(500);
        var trident = new ThrownTrident(level, player, new ItemStack(Items.TRIDENT));
        cow.hurt(level.damageSources().trident(trident, player), 8);
        var bolt = EntityType.LIGHTNING_BOLT.create(level);
        cow.invulnerableTime = 0;
        cow.thunderHit(level, bolt);
        expect(quest, 0, "physical trident hit and natural bolt");

        bolt.setCause(player);
        cow.invulnerableTime = 0;
        cow.thunderHit(level, bolt);
        expect(quest, 5, "Channeling bolt");
        cow.thunderHit(level, bolt);
        expect(quest, 5, "blocked repeated hit");
        cow.invulnerableTime = 0;
        cow.hurt(level.damageSources().lightningBolt(), 5);
        expect(quest, 5, "ownerless hit after Channeling");

        // Thunderstruck adds a runtime tag to an otherwise ordinary mobAttack.
        cow.invulnerableTime = 0;
        cow.hurt(level.damageSources().mobAttack(player), 4);
        expect(quest, 5, "unmarked hit");
        for (int i = 0; i < 2; i++) {
            DamageSource tagged = level.damageSources().mobAttack(player);
            ((DamageSourceExtension) tagged).addTag(DamageTypeTags.IS_LIGHTNING);
            cow.invulnerableTime = 0;
            cow.hurt(tagged, 0.5F);
        }
        expect(quest, 6, "fractional Thunderstruck splash");

        if (ModList.get().isLoaded("cataclysm")) {
            var key = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.parse("cataclysm:lightning"));
            var type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key);
            cow.invulnerableTime = 0;
            cow.hurt(new DamageSource(type, bolt, player), 4);
            expect(quest, 10, "Cataclysm key and lightning tag must count once");
        }
        int before = quest.objectives.getFirst().progress;
        var channeling = new ItemStack(Items.TRIDENT);
        channeling.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.CHANNELING), 1);
        var thrown = new ThrownTrident(level, player, channeling);
        var strike = EntityType.LIGHTNING_BOLT.create(level);
        strike.setCause(player);
        cow.invulnerableTime = 0;
        cow.hurt(level.damageSources().trident(trident, player), 8);
        cow.thunderHit(level, strike);
        expect(quest, before, "unenchanted trident cannot earn cooldown credit");

        var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "other-electro"));
        cow.invulnerableTime = 0;
        cow.hurt(level.damageSources().trident(new ThrownTrident(level, other, channeling), other), 8);
        cow.thunderHit(level, strike);
        expect(quest, before, "another player's trident");

        // Reproduce the ordering of ThrownTrident.onHitEntity without resetting the hit cooldown.
        cow.invulnerableTime = 0;
        cow.hurt(level.damageSources().trident(thrown, player), 8);
        int cooldown = cow.invulnerableTime;
        float health = cow.getHealth();
        if (cooldown <= 10) throw new IllegalStateException("trident hit did not start a damage cooldown");
        cow.thunderHit(level, EntityType.LIGHTNING_BOLT.create(level));
        cow.setInvulnerable(true);
        cow.thunderHit(level, strike);
        cow.setInvulnerable(false);
        expect(quest, before, "natural lightning and invulnerable target");
        cow.thunderHit(level, strike);
        cow.thunderHit(level, strike);
        expect(quest, before + 5, "only the bolt amount counts during the trident cooldown");
        if (cow.invulnerableTime != cooldown || cow.getHealth() != health) {
            throw new IllegalStateException("commission credit changed combat");
        }
        cow.invulnerableTime = 0;
        cow.thunderHit(level, strike);
        expect(quest, before + 5, "later damaging flash after cooldown credit");
        var nearby = EntityType.COW.create(level);
        nearby.thunderHit(level, strike);
        expect(quest, before + 10, "a separate victim of the same bolt");

        var finalBolt = EntityType.LIGHTNING_BOLT.create(level);
        finalBolt.setCause(player);
        finalBolt.setDamage(65);
        cow.invulnerableTime = 0;
        cow.thunderHit(level, finalBolt);
        expect(quest, 50, "Electro objective cap");
        if (!quest.ready()) throw new IllegalStateException("Electro commission should be ready");
    }
}
