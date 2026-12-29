package cir.dailyshop;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** Transform an in-memory, validated copy, before Teyvat resolves the item pools. */
public final class ShopDefaults {
    public static final String CERTUS = "kubejs:eternal_certus_gem";
    public static final String REINFORCED = "kubejs:redstone_reinforce_gem";
    public static final String DEGENERATION = "kubejs:degeneration_gem";
    public static final String GHAST_TEAR = "minecraft:ghast_tear";
    public static final String DEBRIS_DUST = "kubejs:ancient_debris_dust";
    public static final String NETHERITE_SCRAP = "minecraft:netherite_scrap";

    public static final String RARITY_OFFER = "cir_rarity_material";
    public static final int RARITY_BATCH = 8;
    public record RarityMaterial(String item, int weight, int primogems, int mora) {}
    private static final List<RarityMaterial> RARITY_MATERIALS = List.of(
        new RarityMaterial("apotheosis:luminous_crystal_shard", 45, 6, 5),
        new RarityMaterial("apotheosis:arcane_sands", 35, 12, 10),
        new RarityMaterial("apotheosis:godforged_pearl", 20, 24, 20));

    private ShopDefaults() {}

    public static RarityMaterial rarityMaterial(String item) {
        for (var tier : RARITY_MATERIALS) if (tier.item().equals(item)) return tier;
        return null;
    }

    public static JsonObject prepare(String resource, JsonObject shop) {
        // Old server packs gate the first three offers on the former mod ID.
        // Only migrate the conditions on the validated in-memory copy, never tag or resource IDs.
        if (shop.has("offers") && shop.get("offers").isJsonArray()) {
            for (var entry : shop.getAsJsonArray("offers")) {
                if (!entry.isJsonObject()) continue;
                var conditions = entry.getAsJsonObject().get("conditions");
                if (conditions == null || !conditions.isJsonArray()) continue;
                for (var element : conditions.getAsJsonArray()) {
                    if (!element.isJsonObject()) continue;
                    var condition = element.getAsJsonObject();
                    if (condition.has("type") && "mod_loaded".equals(condition.get("type").getAsString())
                        && condition.has("id") && "cir_daily_shop".equals(condition.get("id").getAsString())) {
                        condition.addProperty("id", "teyvat_shop");
                    }
                }
            }
        }
        if ("teyvatdelight:shop".equals(resource) || "shop".equals(resource)) {
            JsonArray regular = shop.getAsJsonArray("offers");
            if (regular != null) {
                updateNutritionBag(regular);
                material(regular, "ae2:certus_quartz_crystal", 8, 2);
                material(regular, "ae2:fluix_crystal", 4, 2);
                material(regular, "extendedae:entro_crystal", 4, 4);
                material(regular, "extendedae_plus:lattra_crystal", 2, 4);
                material(regular, "create:rose_quartz", 4, 2);
                material(regular, "create:andesite_alloy", 8, 2);
                material(regular, "teyvatshop:shop_lock_card", 1, 10, 1);
                material(regular, "teyvatshop:treasure_compass", 1, 64, 1, 64);
            }
            return shop;
        }
        if (!"teyvatdelight:daily_shop".equals(resource) && !"daily_shop".equals(resource)) return shop;
        JsonArray offers = shop.getAsJsonArray("offers");
        if (offers == null || offers.size() < 3) return shop;
        if (stock(offers, 0, "gold") && stock(offers, 1, "iron") && stock(offers, 2, "diamond")) {
            offers.set(0, offer("cir_apotheosis_gem", "\"apotheosis:gem\"", 32, 10, 2));
            offers.set(1, offer("cir_mythic_gear", "\"#cir_daily_shop:mythic_gear\"", 16, 0, 1));
            offers.set(2, offer("cir_certus_or_reinforced", "{}", 16, 10, 2));
        }
        JsonObject third = offers.get(2).getAsJsonObject();
        if (!third.has("id")) return shop;
        String thirdId = third.get("id").getAsString();
        if (!"cir_certus_or_reinforced".equals(thirdId) && !"cir_diamond_gear".equals(thirdId)) return shop;
        insertRarityMaterials(offers);
        if ("cir_diamond_gear".equals(thirdId)) return shop;
        if (present(CERTUS) && present(REINFORCED)) {
            // Rebuild the pool for both new shops and packs with the old two-item entry.
            JsonArray items = new JsonArray();
            items.add(CERTUS);
            items.add(REINFORCED);
            items.add(present(DEGENERATION) ? DEGENERATION : GHAST_TEAR);
            items.add(present(DEBRIS_DUST) ? DEBRIS_DUST : NETHERITE_SCRAP);
            JsonObject source = new JsonObject();
            source.add("include", items);
            third.add("source", source);
        } else {
            // A distinct entry ID prevents yesterday's saved materials being reused as equipment.
            third.addProperty("id", "cir_diamond_gear");
            third.addProperty("source", "#cir_daily_shop:diamond_gear");
            third.addProperty("enchantEquipment", false);
        }
        return shop;
    }

    // Match only Teyvat's stock offer. A pack can still set a custom price or sell a bundle.
    private static void updateNutritionBag(JsonArray offers) {
        for (var element : offers) {
            var offer = element.getAsJsonObject();
            if (!offer.has("id") || !"nutrition_bag".equals(offer.get("id").getAsString())) continue;
            var goods = offer.getAsJsonArray("sell");
            var price = offer.getAsJsonArray("cost");
            if (goods != null && goods.size() == 1 && goods.get(0).equals(cost("teyvatdelight:portable_nutrition_bag", 1))
                    && price != null && price.size() == 2 && price.contains(cost("teyvatdelight:mora", 42))) {
                int gems = price.asList().indexOf(cost("teyvatdelight:primogem", 12));
                if (gems >= 0) price.get(gems).getAsJsonObject().addProperty("count", 36);
            }
            return;
        }
    }

    private static void insertRarityMaterials(JsonArray offers) {
        for (var element : offers) {
            var existing = element.getAsJsonObject();
            if (existing.has("id") && RARITY_OFFER.equals(existing.get("id").getAsString())) return;
        }
        // Native weighted candidates are drawn once per player and saved with the purchase count.
        JsonArray candidates = new JsonArray();
        for (var tier : RARITY_MATERIALS) {
            JsonArray pair = new JsonArray();
            pair.add(tier.item());
            pair.add(tier.weight());
            candidates.add(pair);
        }
        var base = RARITY_MATERIALS.getFirst();
        var row = offer(RARITY_OFFER, "{}", base.primogems(), base.mora(), 2);
        row.getAsJsonObject("source").add("include", candidates);
        row.addProperty("count", RARITY_BATCH);
        offers.asList().add(3, row);
    }

    // Only add registered items. Keep a pack's existing offer (including a disabled one) intact.
    private static void material(JsonArray offers, String item, int count, int mora) {
        material(offers, item, count, mora, 10);
    }

    private static void material(JsonArray offers, String item, int count, int mora, int limit) {
        material(offers, item, count, mora, limit, 0);
    }

    private static void material(JsonArray offers, String item, int count, int mora, int limit, int primogems) {
        if (!present(item)) return;
        for (var element : offers) {
            var entry = element.getAsJsonObject();
            if (entry.has("id") && item.equals(entry.get("id").getAsString())) return;
            if (!entry.has("sell") || !entry.get("sell").isJsonArray()) continue;
            var goods = entry.getAsJsonArray("sell");
            if (goods.size() == 1 && goods.get(0).isJsonObject()) {
                var stack = goods.get(0).getAsJsonObject();
                if (stack.has("item") && item.equals(stack.get("item").getAsString())) return;
            }
        }
        JsonObject offer = new JsonObject();
        offer.addProperty("id", item);
        offer.addProperty("name", "");
        offer.addProperty("enabled", true);
        offer.addProperty("type", "fixed");
        JsonArray goods = new JsonArray();
        goods.add(cost(item, count));
        offer.add("sell", goods);
        JsonArray price = new JsonArray();
        price.add(cost("teyvatdelight:mora", mora));
        if (primogems > 0) price.add(cost("teyvatdelight:primogem", primogems));
        offer.add("cost", price);
        offer.addProperty("dailyLimit", limit);
        offers.add(offer);
    }

    private static boolean present(String key) {
        return BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(key));
    }

    private static boolean stock(JsonArray offers, int pos, String id) {
        JsonObject entry = offers.get(pos).getAsJsonObject();
        if (!entry.has("id") || !id.equals(entry.get("id").getAsString()) || !entry.has("source")
                || !entry.get("source").isJsonObject() || (entry.has("enabled") && !entry.get("enabled").getAsBoolean())) {
            return false;
        }
        JsonObject source = entry.getAsJsonObject("source");
        return source.has("pool") && ("teyvatdelight:" + id + "_equipment").equals(source.get("pool").getAsString());
    }

    private static JsonObject offer(String id, String source, int primogems, int mora, int limit) {
        JsonObject entry = new JsonObject();
        entry.addProperty("id", id);
        entry.addProperty("name", "");
        entry.addProperty("enabled", true);
        entry.addProperty("type", "random");
        entry.add("source", JsonParser.parseString(source));
        entry.addProperty("drawCount", 1);
        entry.addProperty("count", 1);
        entry.addProperty("repeat", false);
        entry.addProperty("enchantEquipment", false);
        JsonArray costs = new JsonArray();
        costs.add(cost("teyvatdelight:primogem", primogems));
        if (mora > 0) costs.add(cost("teyvatdelight:mora", mora));
        entry.add("cost", costs);
        entry.addProperty("dailyLimit", limit);
        return entry;
    }

    private static JsonObject cost(String id, int count) {
        JsonObject item = new JsonObject();
        item.addProperty("item", id);
        item.addProperty("count", count);
        return item;
    }
}
