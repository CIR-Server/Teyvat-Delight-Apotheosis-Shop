package cir.dailyshop.mixin;

import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.language.ClientLanguage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Teyvat's Delight 1.2.1 ships literal white squares in these NPC names. */
@Mixin(value = ClientLanguage.class, remap = false)
abstract class CommissionNamesMixin {
    // After all packs have been read, repair only unresolved lines. The second
    // copyOf call freezes language metadata, not the text translations.
    @ModifyArg(method = "loadFrom", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lcom/google/common/collect/ImmutableMap;copyOf(Ljava/util/Map;)Lcom/google/common/collect/ImmutableMap;"),
        index = 0, require = 1, allow = 1)
    private static Map<String, String> cir$restoreNpcNames(Map<String, String> translations) {
        for (String key : List.of(
                "commission.teyvatdelight.stomach.description",
                "commission.teyvatdelight.medicine.description",
                "commission.teyvatdelight.meal_order.description",
                "commission.teyvatdelight.eat_while_hot.description",
                "commission.teyvatdelight.drink_time.description",
                "commission.teyvatdelight.a_strange_time_for_the_hook.description",
                "commission.teyvatdelight.archery_demonstration.description",
                "commission.teyvatdelight.the_taste_of_fish.description",
                "commission.teyvatdelight.wine_has_its_own_flavor.description",
                "commission.teyvatdelight.searching_for_sword.description",
                "advancements.teyvatdelight.measure_world.description",
                "advancements.teyvatdelight.searching_for_sword.description")) {
            String text = translations.get(key);
            if (text == null || !text.contains("\u25a1\u25a1")) continue;
            String fix = translations.get("teyvatshop.repair." + key);
            if (fix != null && !fix.isBlank()) translations.put(key, fix);
        }
        return translations;
    }
}
