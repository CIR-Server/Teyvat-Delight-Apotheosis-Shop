package cir.test;

import com.guoche.teyvatdelight.entity.katheryne.*;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraft.world.item.enchantment.effects.Ignite;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("cir_daily_test")
@PrefixGameTestTemplate(false)
public final class CommissionTests {
    private static final String NS = "cir_daily_shop:";
    private static void check(boolean ok, String msg) {
        if (!ok) throw new IllegalStateException(msg);
    }
    private static void checkCurrencyColors(ServerLevel level) {
        var rainbow = dev.shadowsoffire.apotheosis.socket.gem.Purity.PERFECT.getColor();
        var mythic = dev.shadowsoffire.apotheosis.loot.RarityRegistry.INSTANCE.getValue(ResourceLocation.parse("apotheosis:mythic"));
        var manual = net.minecraft.network.chat.Component.literal("test").withColor(0x328CA2);
        for (String path : new String[]{"primogem", "primogem_block", "primogem_knife", "mora", "mora_block"}) {
            var stack = new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("teyvatdelight:" + path)).orElseThrow());
            var before = stack.copy();
            var actual = stack.getHoverName().getStyle().getColor();
            check(path.startsWith("primogem") ? actual == rainbow : mythic.color().equals(actual), "Incorrect color for " + path);
            check(ItemStack.matches(before, stack), "Display changed " + path);
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, manual);
            check(manual.equals(stack.getHoverName()), "Custom color overwritten for " + path);
        }
        var tab = com.guoche.teyvatdelight.registry.ModCreativeTabs.TEYVAT_DELIGHT_TAB.get();
        for (int refresh = 0; refresh < 2; refresh++) {
            tab.buildContents(new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), false, level.registryAccess()));
            for (var item : new Item[]{cir.dailyshop.BlackGoldCard.CARD.get(), cir.dailyshop.BlackGoldCard.RESET.get(),
                    cir.dailyshop.BlackGoldCard.SHOP_REFRESH.get()}) {
                var stack = new ItemStack(item);
                check(tab.getDisplayItems().stream().filter(s -> s.is(item)).count() == 1, "Missing or duplicated card " + item);
                var color = stack.getHoverName().getStyle().getColor();
                check(item == cir.dailyshop.BlackGoldCard.CARD.get() ? color == rainbow
                    : item == cir.dailyshop.BlackGoldCard.SHOP_REFRESH.get()
                        ? dev.shadowsoffire.apotheosis.socket.gem.Purity.NORMAL.getColor().equals(color)
                        : mythic.color().equals(color),
                    "Card name color " + item);
                check(stack.hasFoil(), "Lost card glint " + item);
                stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, manual);
                check(manual.equals(stack.getHoverName()), "Recolored named card " + item);
            }
        }
        System.out.println("[CIR test] Teyvat creative tab twice, card colors, glint and custom names passed");
        check(new ItemStack(Items.EMERALD).getHoverName().getStyle().getColor() == null, "Unrelated currency changed");
        System.out.println("[CIR test] Primogem rainbow (currency, block, knife), Mora Mythic gold (currency, block), custom and unrelated names and stack integrity passed");
    }

    private static CommissionBook.Instance give(ServerPlayer player, CommissionBook book, CommissionBook.State state, String name) throws Exception {
        var template = CommissionConfig.settings().templates().stream().filter(t -> t.id().equals(NS + name)).findFirst().orElseThrow();
        var method = CommissionBook.class.getDeclaredMethod("accept", ServerPlayer.class, CommissionBook.State.class, CommissionConfig.Template.class, long.class);
        method.setAccessible(true);
        method.invoke(book, player, state, template, state.cycle);
        return state.quests.stream().filter(q -> q.template.equals(NS + name)).findFirst().orElseThrow();
    }
    private static DamageSource source(ServerPlayer p, String name) {
        var id = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.parse(name));
        return new DamageSource(p.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(id), p);
    }
    private static void hit(LivingEntity victim, DamageSource source, float amount) {
        victim.invulnerableTime = 0;
        victim.hurt(source, amount);
    }
    private static int value(CommissionBook.Instance q) {
        return q.objectives.getFirst().progress;
    }

    // Exercise both codecs on real legacy payloads. No compile-time dependency on Create.
    @SuppressWarnings("unchecked")
    private static void checkSavedFilters(ServerLevel level, Class<?> attribute) throws Exception {
        var registries = level.registryAccess();
        var wrapper = Class.forName("com.simibubi.create.content.logistics.filter.FilterItemStack");
        var of = wrapper.getMethod("of", ItemStack.class);
        var test = wrapper.getMethod("test", net.minecraft.world.level.Level.class, ItemStack.class);
        var stream = (net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, Object>)
            attribute.getField("STREAM_CODEC").get(null);
        var gem = dev.shadowsoffire.apotheosis.socket.gem.GemRegistry.INSTANCE.getValues().stream()
            .filter(g -> g.getMinPurity() == dev.shadowsoffire.apotheosis.socket.gem.Purity.CRACKED)
            .findFirst().orElseThrow();
        var purities = dev.shadowsoffire.apotheosis.socket.gem.Purity.values();
        int count = 0;
        for (var purity : purities) {
            String legacy = "minecraft:apothgem/" + purity.getSerializedName();
            String canonical = "apoth:gem/" + purity.getSerializedName();
            var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                buf.writeResourceLocation(ResourceLocation.parse(legacy));
                Object decoded = stream.decode(buf);
                check(attribute.getMethod("getTranslationParameters").invoke(decoded) instanceof Object[] args
                    && args[0].toString().equals("#" + canonical), "legacy tooltip " + decoded);
                buf.clear();
                stream.encode(buf, decoded);
                check(buf.readResourceLocation().toString().equals(canonical), "legacy network tag " + decoded);
            } finally {
                buf.release();
            }

            for (boolean inverted : new boolean[]{false, true}) {
                for (boolean blacklist : new boolean[]{false, true}) {
                    String saved = """
                        {id:"create:filter",count:1,components:{
                          "create:filter_items_blacklist":%s,"create:filter_items_respect_nbt":true,
                          "create:filter_items":[{slot:7,item:{id:"create:attribute_filter",count:1,components:{
                            "create:attribute_filter_whitelist_mode":"whitelist_disj",
                            "create:attribute_filter_matched_attributes":[
                              {attribute:{type:"create:in_tag",value:"%s"},inverted:%s}
                            ]
                          }}}]
                        }}
                        """.formatted(blacklist, legacy, inverted);
                    var nested = ItemStack.parse(registries, net.minecraft.nbt.TagParser.parseTag(saved)).orElseThrow();
                    var result = nested.save(registries);
                    var expected = net.minecraft.nbt.TagParser.parseTag(saved.replace(legacy, canonical));
                    check(result.equals(expected), "unexpected nested data after migration " + result);
                    var restored = ItemStack.parse(registries, result).orElseThrow();
                    check(restored.save(registries).equals(result), "second load changed filter");
                    var actual = of.invoke(null, restored);
                    for (var candidate : purities) {
                        boolean match = (boolean) test.invoke(actual, level, gem.toStack(candidate));
                        check(match == ((candidate == purity) ^ inverted ^ blacklist), "list filter changed behavior");
                    }
                    count++;
                }
            }
        }
        System.out.println("[CIR test] " + count + " legacy nested list filters, tooltips, network and saved data passed");
    }

    private static void checkGems(ServerLevel level) throws Exception {
        boolean create = net.neoforged.fml.ModList.get().isLoaded("create");
        var filter = create ? Class.forName("com.simibubi.create.content.logistics.item.filter.attribute.attributes.InTagAttribute") : null;
        if (create) checkSavedFilters(level, filter);
        int combinations = 0;
        for (var gem : dev.shadowsoffire.apotheosis.socket.gem.GemRegistry.INSTANCE.getValues()) {
            for (var purity : dev.shadowsoffire.apotheosis.socket.gem.Purity.values()) {
                if (!purity.isAtLeast(gem.getMinPurity())) continue;
                var stack = gem.toStack(purity);
                var visible = stack.getTags().filter(t -> t.location().toString().startsWith("apoth:gem/") || t.location().toString().startsWith("minecraft:apothgem/")).toList();
                check(visible.size()==1 && visible.getFirst().location().toString().equals("apoth:gem/" + purity.getSerializedName()), "bad gem tag " + visible);
                for (var choice : dev.shadowsoffire.apotheosis.socket.gem.Purity.values()) {
                    for (String prefix : new String[]{"apoth:gem/","minecraft:apothgem/"}) {
                        var tag = net.minecraft.tags.TagKey.create(Registries.ITEM, ResourceLocation.parse(prefix + choice.getSerializedName()));
                        check(stack.is(tag) == (choice==purity), "stack purity");
                        if (filter != null) {
                            var attribute = filter.getConstructor(net.minecraft.tags.TagKey.class).newInstance(tag);
                            check((boolean)filter.getMethod("appliesTo", ItemStack.class, net.minecraft.world.level.Level.class).invoke(attribute,stack,level)==(choice==purity),"attribute purity");
                        }
                    }
                }
                combinations++;
            }
        }
        check(combinations > 0, "empty gem registry");
        System.out.println("[CIR test] " + combinations + " gem stacks, real Create filter=" + create);
    }

    @GameTest(template = "empty",timeoutTicks = 240)
    public static void commissions(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var p = new net.neoforged.neoforge.common.util.FakePlayer(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "test-daily"));
        // Apothic Attributes sends a non-vanilla login packet, which a mock connection cannot negotiate.
        var index = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
        index.setAccessible(true);
        @SuppressWarnings("unchecked")
        var online = (java.util.Map<java.util.UUID,ServerPlayer>) index.get(level.getServer().getPlayerList());
        online.put(p.getUUID(), p);
        try {
            exercise(level, p);
            ShopTurnoverTests.run(helper);
        } finally {
            online.remove(p.getUUID());
        }
    }

    private static void checkArmor(ServerPlayer player, CommissionBook book, CommissionBook.State state,
            String id, int slot) throws Exception {
        var inventory = player.getInventory();
        inventory.clearContent();
        state.quests.clear();
        var quest = give(player, book, state, id);
        var armor = BuiltInRegistries.ITEM.get(ResourceLocation.parse("minecraft:" + id));
        var gem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        inventory.setItem(slot, new ItemStack(armor));
        inventory.setItem(40, new ItemStack(armor));
        book.submit(player, state, quest.id);
        check(!quest.ready() && inventory.getItem(slot).is(armor) && inventory.getItem(40).is(armor),
            "Gear commission used equipped gear or offhand " + id);
        inventory.setItem(12, new ItemStack(armor));
        check(book.submit(player, state, quest.id).isEmpty(), "Spare armor rejected " + id);
        if (!quest.done) check(book.claimCommission(player, state, quest.id).isEmpty(), "Armor settlement " + id);
        check(inventory.getItem(slot).is(armor) && inventory.getItem(40).is(armor) && !inventory.getItem(12).is(armor)
            && inventory.countItem(gem) == 5, "Incorrect armor payment or reward " + id);
        inventory.clearContent();
    }

    private static void checkDelivery(ServerPlayer player, CommissionBook book, CommissionBook.State state,
            String mod, String name, String requested, String substitute, int count, int primogems) throws Exception {
        boolean installed = net.neoforged.fml.ModList.get().isLoaded(mod);
        var matches = CommissionConfig.settings().templates().stream()
            .filter(t -> t.id().equals(NS + name)).toList();
        check(matches.size() == (installed ? 1 : 0), name + " quest availability");
        if (!installed) {
            System.out.println("[CIR test] " + name + " absent without " + mod);
            return;
        }
        var template = matches.getFirst();
        check(CommissionConditions.matches(player, template.conditions()), name + " condition locked");
        check(template.repeatable() && !template.important() && !template.urgent() && template.weight() > 0,
            name + " is not in the ordinary random pool");
        state.quests.clear();
        var quest = give(player, book, state, name);
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(mod + ":" + requested));
        var wrong = BuiltInRegistries.ITEM.get(ResourceLocation.parse(mod + ":" + substitute));
        var reward = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        check(item != Items.AIR && wrong != Items.AIR && item != wrong, "missing test items for " + mod);
        var inventory = player.getInventory();
        inventory.clearContent();
        if (count > 1) inventory.setItem(0, new ItemStack(item, count - 1));
        inventory.setItem(1, new ItemStack(wrong));
        book.submit(player, state, quest.id);
        check(!quest.ready() && inventory.countItem(item) == count - 1 && inventory.countItem(wrong) == 1
            && inventory.countItem(reward) == 0, name + " accepted a substitute or took partial payment");
        inventory.setItem(0, new ItemStack(item, count));
        inventory.setItem(2, new ItemStack(item));
        check(book.submit(player, state, quest.id).isEmpty(), name + " submission failed");
        if (!quest.done) check(book.claimCommission(player, state, quest.id).isEmpty(), name + " settlement failed");
        check(inventory.countItem(item) == 1 && inventory.countItem(wrong) == 1
            && inventory.countItem(reward) == primogems, name + " wrong cost or reward");
        System.out.println("[CIR test] " + name + " took exactly " + count + " " + requested + " for " + primogems + " Primogems");
    }

    private static void checkBook(ServerPlayer p, CommissionBook book, CommissionBook.State state) throws Exception {
        state.quests.clear();
        var quest = give(p, book, state, "enchanting");
        var inv = p.getInventory();
        inv.clearContent();
        var registry = p.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var modded = registry.holders().filter(h -> !h.key().location().getNamespace().equals("minecraft")).findFirst();
        var sharpness = registry.getHolderOrThrow(Enchantments.SHARPNESS);
        var unbreaking = registry.getHolderOrThrow(Enchantments.UNBREAKING);
        var reward = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        var valid = new ItemStack(Items.ENCHANTED_BOOK);
        valid.enchant(sharpness, 3);
        var multiple = valid.copy();
        multiple.enchant(unbreaking, 1);
        var rejected = new java.util.ArrayList<>(java.util.List.of(
            new ItemStack(Items.BOOK), new ItemStack(Items.ENCHANTED_BOOK), multiple));
        modded.ifPresent(other -> {
            var foreign = new ItemStack(Items.ENCHANTED_BOOK);
            foreign.enchant(other, 1);
            var mixed = valid.copy();
            mixed.enchant(other, 1);
            var extra = valid.copy();
            extra.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                foreign.get(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS));
            rejected.addAll(java.util.List.of(foreign, mixed, extra));
        });
        for (int i = 0; i < rejected.size(); i++) inv.setItem(i, rejected.get(i).copy());
        var preview = book.snapshot(p, state, "").quests().getFirst();
        check(preview.payment().isEmpty() && preview.objectives().getFirst().progress() == 0, "invalid book preview");
        check(!book.submit(p, state, quest.id).isEmpty() && !quest.ready() && inv.countItem(reward) == 0,
            "invalid book submitted");
        var goal = quest.objectives.getFirst();
        String label = goal.name;
        goal.name = "";
        check(!book.snapshot(p, state, "").quests().getFirst().payment().isEmpty(), "unrelated book goal restricted");
        goal.name = label;
        int slot = rejected.size();
        inv.setItem(slot, valid.copy());
        var payment = book.snapshot(p, state, "").quests().getFirst().payment();
        check(payment.equals(java.util.List.of(new CommissionBook.PaymentView(slot, "minecraft:enchanted_book", 1))),
            "wrong book selected " + payment);
        check(book.submit(p, state, quest.id).isEmpty(), "single Sharpness III book rejected");
        if (!quest.done) check(book.claimCommission(p, state, quest.id).isEmpty(), "book settlement failed");
        for (int i = 0; i < rejected.size(); i++) {
            check(ItemStack.matches(inv.getItem(i), rejected.get(i)), "invalid book consumed at " + i);
        }
        check(inv.countItem(Items.ENCHANTED_BOOK) == rejected.size() - 1 && inv.countItem(reward) == 3,
            "wrong book cost or reward");
        System.out.println("[CIR test] single vanilla enchantment, invalid stacks, slot preview and 3 Primogems passed");
    }

    // Exercise Katheryne's natural weighted rolls, without forcing individual templates via accept().
    private static void checkDailyRotation(ServerLevel level) {
        var cfg = CommissionConfig.settings();
        check(cfg.dailyCount() == 4 && cfg.limit() == 4 && cfg.refreshTime() == 22000,
            "Expected four ordinary commissions at game time 22000");
        var expected = new HashSet<>(Set.of(NS + "fire", NS + "ice", NS + "electro", NS + "anemo", NS + "alchemy", NS + "enchanting"));
        var mods = net.neoforged.fml.ModList.get();
        for (String id : List.of("single_hit_100", "apply_poison", "apply_slowness", "apply_weakness",
                "kill_invader", "obtain_music_disc", "plant_seeds", "diamond_pair", "slime_balls", "gunpowder",
                "iron_pickaxe", "iron_axe", "iron_chestplate", "iron_helmet", "golden_sword", "golden_shovel",
                "golden_helmet", "golden_boots")) expected.add(NS + id);
        if (mods.isLoaded("ae2")) {
            for (String id : List.of("singularity", "silicon", "logic_processor", "calculation_processor"))
                expected.add(NS + id);
        }
        if (mods.isLoaded("create")) {
            for (String id : List.of("clockwork", "electron_tubes", "blaze_cake", "sweet_roll", "builders_tea"))
                expected.add(NS + id);
        }
        if (mods.isLoaded("farmersdelight")) expected.add(NS + "milk_bottles");
        var registered = new HashSet<String>();
        for (var t : cfg.templates()) {
            if (!t.id().startsWith(NS)) continue;
            check(t.repeatable() && !t.important() && !t.urgent() && t.weight() > 0 && registered.add(t.id()),
                "Invalid or duplicate ordinary commission " + t.id());
        }
        check(registered.equals(expected), "Incorrect commission pool " + registered + ", expected " + expected);

        var world = level.getServer().overworld();
        long clock = world.getDayTime();
        var player = new net.neoforged.neoforge.common.util.FakePlayer(world,
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "daily-cycle"));
        player.getRandom().setSeed(0xC1D411L);
        var book = new CommissionBook(() -> {});
        var drawn = new HashSet<String>();
        var previous = new HashSet<String>();
        try {
            // The initial visit is just before the first refresh. Stop once all installed
            // objectives have actually appeared and at least one day boundary has passed.
            for (int day = 0; day < 384; day++) {
                long refresh = 22_000L + day * 24_000L;
                world.setDayTime(day == 0 ? refresh - 2 : refresh - 24_000L);
                var state = book.state(player, null);
                var current = new HashSet<String>();
                for (var q : state.quests) {
                    if (q.important || q.urgent || q.cycle != state.cycle) continue;
                    check(!previous.contains(q.id) && current.add(q.id), "Reused a daily commission ID");
                    if (q.template.startsWith(NS)) drawn.add(q.template);
                }
                check(state.quests.size() == 4 && state.quests.stream().map(q -> q.template).distinct().count() == 4,
                    "Expected four different commissions on day " + day);
                check(current.size() == 4 && state.cycle == day, "Wrong ordinary count or refresh day " + day);
                check(state.nextBonus.getFirst().count() == 10, "Wrong upcoming daily bonus");
                world.setDayTime(refresh - 1);
                var reopened = book.state(player, null);
                check(reopened.cycle == day && reopened.quests.stream().filter(q -> current.contains(q.id)).count() == 4,
                    "Commissions changed before game time 22000");
                previous = current;
                if (day > 0 && drawn.equals(expected)) break;
            }
            check(drawn.equals(expected), "New commissions never drawn in daily rotation " + drawn);
            System.out.println("[CIR test] Four ordinary commissions, in-game daily refresh and natural rolls " + drawn);
        } finally {
            world.setDayTime(clock);
        }
    }

    private static void exercise(ServerLevel level, ServerPlayer p) throws Exception {
        ReleaseResetTests.run(level);
        ShopNavigationTests.run();
        checkCurrencyColors(level);
        MythicPriceTests.run(level);
        MythicMaceTests.run(level);
        NetheritePoolTests.run(level);
        NetheriteDropTests.run(level);
        ShopRefreshTests.run(level);
        ShopLockTests.run(level);
        ExpeditionTests.run(level);
        GuildScoutTests.run(level);
        ScoutTrackingTests.run(level);
        PerfectGemTests.run(level);
        InvaderGearTests.run(level);
        checkDailyRotation(level);
        DailyBoardTests.run(level);
        ElectroCommissionTests.run(level);
        AnemoCommissionTests.run(level);
        CombatCommissionTests.run(level);
        ActivityCommissionTests.run(level);
        WeeklyDailyTests.run(level);
        WeeklyStatTests.run(level);
        WeeklyRewardTests.run(level);
        WeeklyClockTests.run(level);
        WanderingTradeTests.run(level);
        VillagerTradeTests.run(level);
        checkGems(level);
        var data = KatheryneData.get(level.getServer());
        var state = data.commissionState(p);
        var book = data.commissions;
        var settings = CommissionConfig.settings();
        long assigned = state.quests.stream().filter(q -> !q.important && !q.urgent).count();
        System.out.println("[CIR test] dailyCount=" + settings.dailyCount() + ", ordinary=" + assigned + ", templates=" + settings.templates().stream().map(t -> t.id()).toList());
        check(assigned == 4 && settings.limit() == 4, "expected 4 ordinary tasks, got " + assigned);
        check(state.milestoneEvery == 4 && state.nextBonus.getFirst().count() == 10, "wrong milestone");
        state.quests.clear();
        // The damage assertions below use exact amounts. Apothic Attributes can also crit on
        // elemental damage and uses the victim's random source. Only normalize this test attacker.
        var critChance = p.getAttribute(dev.shadowsoffire.apothic_attributes.api.ALObjects.Attributes.CRIT_CHANCE);
        var critDamage = p.getAttribute(dev.shadowsoffire.apothic_attributes.api.ALObjects.Attributes.CRIT_DAMAGE);
        System.out.println("[CIR test] Normalizing test-only elemental crits: " + critChance.getValue() + " x" + critDamage.getValue());
        critChance.setBaseValue(0);
        critDamage.setBaseValue(1);
        check(critChance.getValue() == 0 && critDamage.getValue() == 1, "Expected deterministic test damage");
        var ice = give(p, book, state, "ice");
        var fire = give(p, book, state, "fire");
        var gold = give(p, book, state, "alchemy");
        var pig = EntityType.PIG.create(level);
        pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
        pig.setHealth(500);
        var fireHit = source(p, "apothic_attributes:fire_damage");
        var iceHit = source(p, "apothic_attributes:cold_damage");
        hit(pig, level.damageSources().playerAttack(p), 7);
        hit(pig, level.damageSources().indirectMagic(p, p), 12);
        hit(pig, level.damageSources().onFire(), 3);
        hit(pig, level.damageSources().freeze(), 2);
        check(value(ice)==0 && value(fire)==0, "non-elemental damage counted");
        hit(pig, iceHit, 0.5F);
        hit(pig, iceHit, 0.5F);
        hit(pig, fireHit, 3);
        check(value(ice)==1 && value(fire)==3, "direct hits " + value(ice) + "/" + value(fire));
        pig.setRemainingFireTicks(50);
        hit(pig, level.damageSources().onFire(), 1);
        check(value(fire)==4, "apoth burn was " + value(fire));
        pig.clearFire();
        hit(pig, level.damageSources().playerAttack(p), 5);
        var ignite = new Ignite(LevelBasedValue.constant(4));
        ignite.apply(level,1,new EnchantedItemInUse(new ItemStack(Items.IRON_SWORD),EquipmentSlot.MAINHAND,p),pig,pig.position());
        hit(pig, level.damageSources().onFire(), 2);
        hit(pig, level.damageSources().indirectMagic(p, p), 13);
        check(value(fire)==6, "fire aspect " + value(fire));
        pig.clearFire();
        pig.igniteForSeconds(3);
        hit(pig,level.damageSources().onFire(),1);
        check(value(fire)==6, "unowned fire inherited credit");
        pig.igniteForSeconds(30);
        ignite.apply(level,1,new EnchantedItemInUse(new ItemStack(Items.IRON_SWORD),EquipmentSlot.MAINHAND,p),pig,pig.position());
        hit(pig,level.damageSources().onFire(),1);
        check(value(fire)==6,"shorter fire aspect stole existing fire");
        pig.clearFire();
        var arrow = new Arrow(level, p, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
        arrow.igniteForSeconds(100);
        arrow.setDeltaMovement(1,0,0);
        var impact = AbstractArrow.class.getDeclaredMethod("onHitEntity", EntityHitResult.class);
        impact.setAccessible(true);
        pig.invulnerableTime = 0;
        impact.invoke(arrow, new EntityHitResult(pig));
        check(value(fire)==6 && pig.isOnFire(), "flame arrow base counted or didn't ignite");
        hit(pig,level.damageSources().onFire(),1);
        check(value(fire)==7, "flame arrow burn " + value(fire));
        System.out.println("[CIR test] elemental, fractional, fire aspect, arrow, magic and environment passed");
        if (net.neoforged.fml.ModList.get().isLoaded("cataclysm")) {
            var burn = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse("cataclysm:abyssal_burn")).orElseThrow();
            hit(pig,source(p,"cataclysm:deathlaser"),5);
            pig.addEffect(new MobEffectInstance(burn,120));
            pig.invulnerableTime = 0;
            var src = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.parse("cataclysm:abyssal_burn"));
            hit(pig,new DamageSource(p.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(src)),3);
            check(value(fire)==10,"abyssal burn " + value(fire));
            System.out.println("[CIR test] Cataclysm burn passed");
        }
        if (net.neoforged.fml.ModList.get().isLoaded("twilightforest")) {
            var frost = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse("twilightforest:frosted")).orElseThrow();
            pig.addEffect(new MobEffectInstance(frost,140),p);
            hit(pig,level.damageSources().freeze(),2);
            check(value(ice)==3, "frosted " + value(ice));
            var other = EntityType.PIG.create(level);
            var chill = (EnchantmentEntityEffect)Class.forName("twilightforest.enchantment.ApplyFrostedEffect")
                .getConstructor(LevelBasedValue.class, LevelBasedValue.class)
                .newInstance(LevelBasedValue.constant(200), LevelBasedValue.constant(1));
            chill.apply(level, 1, new EnchantedItemInUse(new ItemStack(Items.IRON_CHESTPLATE),EquipmentSlot.CHEST,p),other,other.position());
            hit(other,level.damageSources().freeze(),1);
            check(value(ice)==4,"frost aura owner was lost " + value(ice));
            other.removeEffect(frost);
            hit(other,level.damageSources().freeze(),1);
            check(value(ice)==4,"expired frost still counts");
            System.out.println("[CIR test] Twilight Forest including frost aura passed");
        }
        hit(pig, iceHit, 55);
        hit(pig, fireHit, 55);
        check(ice.ready() && fire.ready() && value(ice)==50 && value(fire)==50,"didn't cap");
        p.getInventory().clearContent();
        p.getInventory().setItem(0,new ItemStack(Items.GOLD_INGOT,63));
        book.submit(p,state,gold.id);
        check(!gold.ready() && p.getInventory().countItem(Items.GOLD_INGOT)==63,"took partial payment");
        p.getInventory().setItem(0,new ItemStack(Items.GOLD_INGOT,64));
        state.remainder=3;
        var gem=BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        check(book.submit(p,state,gold.id).isEmpty(),"gold submit failed");
        if (!gold.done) check(book.claimCommission(p,state,gold.id).isEmpty(),"gold settlement failed");
        check(p.getInventory().countItem(Items.GOLD_INGOT)==0 && p.getInventory().countItem(gem)==10,"gold reward or payment");
        check(book.claim(p,state).isEmpty() && p.getInventory().countItem(gem)==20,"milestone");
        System.out.println("[CIR test] 63 rejected, 64 accepted, 10 + 10 Primogems passed");
        state.quests.clear();
        give(p,book,state,"ice");
        hit(pig,iceHit,0.75F);
        state.quests.clear();
        var next = give(p,book,state,"ice");
        hit(pig,iceHit,0.5F);
        check(value(next)==0,"fraction carried into new quest");
        hit(pig,iceHit,0.5F);
        check(value(next)==1,"new quest fraction lost");
        System.out.println("[CIR test] fresh quest fractions passed");
        checkBook(p, book, state);
        checkDelivery(p, book, state, "ae2", "singularity", "singularity", "quantum_entangled_singularity", 10, 10);
        checkDelivery(p, book, state, "create", "clockwork", "precision_mechanism", "incomplete_precision_mechanism", 8, 10);
        checkDelivery(p, book, state, "create", "electron_tubes", "electron_tube", "precision_mechanism", 4, 10);
        checkDelivery(p, book, state, "create", "blaze_cake", "blaze_cake", "blaze_cake_base", 1, 3);
        checkDelivery(p, book, state, "create", "sweet_roll", "sweet_roll", "blaze_cake", 1, 3);
        checkDelivery(p, book, state, "create", "builders_tea", "builders_tea", "sweet_roll", 1, 3);
        checkArmor(p, book, state, "iron_helmet", 39);
        checkArmor(p, book, state, "iron_chestplate", 38);
        checkArmor(p, book, state, "golden_helmet", 39);
        checkArmor(p, book, state, "golden_boots", 36);
    }
}
