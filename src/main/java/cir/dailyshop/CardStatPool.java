package cir.dailyshop;

import java.util.Set;

/** Black Gold Card replacements only. Apotheosis still checks the item, slot, rarity and exclusions. */
final class CardStatPool {
    private CardStatPool() {}

    // Shared weapon stats also occur under melee/ in Apotheosis, even for bows.
    private static final Set<String> COMBAT = Set.of(
        "apothic_attributes:crit_chance", "apothic_attributes:crit_damage",
        "apothic_attributes:armor_pierce", "apothic_attributes:armor_shred",
        "apothic_attributes:prot_pierce", "apothic_attributes:prot_shred");
    private static final Set<String> RANGED = Set.of(
        "apothic_attributes:draw_speed", "apothic_attributes:arrow_damage",
        "apothic_attributes:arrow_velocity", "apothic_attributes:projectile_damage");
    private static final Set<String> MELEE = Set.of(
        "minecraft:generic.attack_damage", "minecraft:generic.attack_speed",
        "minecraft:generic.attack_knockback", "minecraft:player.entity_interaction_range",
        "apothic_attributes:current_hp_damage", "apothic_attributes:cold_damage",
        "apothic_attributes:fire_damage", "apothic_attributes:life_steal", "apothic_attributes:overheal");
    private static final Set<String> HARVEST = Set.of(
        "apothic_attributes:mining_speed", "apothic_attributes:experience_gained",
        "minecraft:player.block_interaction_range", "minecraft:player.submerged_mining_speed",
        "minecraft:player.block_break_speed", "minecraft:player.mining_efficiency");
    private static final Set<String> SHIELD = Set.of(
        "minecraft:generic.armor", "minecraft:generic.armor_toughness",
        "minecraft:generic.knockback_resistance", "apothic_attributes:cooldown_reduction");

    static boolean matches(String category, String attribute) {
        return switch (category) {
            case "apotheosis:bow", "apothic_compats:potato_cannon", "apothic_compats:dart_shooter" ->
                RANGED.contains(attribute) || COMBAT.contains(attribute);
            case "apotheosis:melee_weapon" -> MELEE.contains(attribute) || COMBAT.contains(attribute);
            case "apotheosis:trident" ->
                RANGED.contains(attribute) || MELEE.contains(attribute) || COMBAT.contains(attribute);
            case "apotheosis:breaker", "apotheosis:shears" -> HARVEST.contains(attribute);
            case "apotheosis:shield" -> SHIELD.contains(attribute);
            // Retain mod-specific weapon stats such as spell charge and gun reload speed.
            case "apothic_compats:gun", "apothic_compats:staff", "apothic_compats:scythe" ->
                !attribute.equals("minecraft:generic.luck") && !attribute.equals("minecraft:generic.movement_speed");
            // Armor and accessories use their own slot restrictions, including movement speed on legs and feet.
            default -> true;
        };
    }
}
