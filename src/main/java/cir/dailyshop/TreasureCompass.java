package cir.dailyshop;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

public final class TreasureCompass extends Item {
    private static final String NUMBER = "teyvatshop:compass_id";
    private static final String RANK = "teyvatshop:compass_rank";
    private static final String SEARCHES = "teyvatshop:compass_searches";

    private static final String UNTIL = "teyvatshop:ascended_until";
    static final long WEEK = 7L * 24 * 60 * 60 * 1000;
    private final boolean transcendent;

    public static boolean ascended(ItemStack stack) {
        return stack.getItem() instanceof TreasureCompass compass && compass.transcendent;
    }

    public static long expiresAt(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : data.copyTag().getLong(UNTIL);
    }

    // The item carries its own components for tooltips, storage and attribute-sensitive filters.
    // Missing keys on old items and shop previews represent a new, rank I compass.
    public static CompassRank rank(ItemStack stack) {
        if (ascended(stack)) return CompassRank.ASCENDED;
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getInt(RANK) == CompassRank.II.level() ? CompassRank.II : CompassRank.I;
    }

    public static int searches(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : Math.clamp(data.copyTag().getInt(SEARCHES), 0, CompassRank.REQUIRED);
    }

    // Shared by all dimensions. The record also covers a compass moved to storage during a scan.
    // Survey coordinates and cooldown deadlines never enter this data.
    private static final class Numbers extends SavedData {
        private static final Factory<Numbers> FACTORY = new Factory<>(Numbers::new, Numbers::load);
        private long last;
        private CompoundTag progress = new CompoundTag();

        private static Numbers load(CompoundTag tag, HolderLookup.Provider registries) {
            Numbers result = new Numbers();
            result.last = tag.getLong("Last");
            result.progress = tag.getCompound("Progress");
            return result;
        }

        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putLong("Last", last);
            tag.put("Progress", progress.copy());
            return tag;
        }

        static Numbers get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "teyvatshop_compass_numbers");
        }

        CompoundTag entry(long id) {
            return progress.getCompound(Long.toString(id));
        }

        int count(long id) {
            return Math.clamp(entry(id).getInt("Searches"), 0, CompassRank.REQUIRED);
        }

        void store(long id, int count) {
            store(id, count, 0, 0);
        }

        void store(long id, int count, long until, int damage) {
            var entry = new CompoundTag();
            entry.putInt("Searches", count);
            if (until > 0) {
                entry.putLong("Until", until);
                entry.putInt("Damage", damage);
            }
            entry.putInt("Rank", until > 0 ? CompassRank.ASCENDED.level() : CompassRank.forSearches(count).level());
            progress.put(Long.toString(id), entry);
            last = Math.max(last, id);
            setDirty();
        }
    }

    TreasureCompass(Properties properties) {
        this(properties, false);
    }

    TreasureCompass(Properties properties, boolean transcendent) {
        super(properties);
        this.transcendent = transcendent;
    }

    @Override public boolean isFoil(ItemStack stack) { return transcendent || super.isFoil(stack); }
    @Override public boolean isBarVisible(ItemStack stack) { return transcendent || super.isBarVisible(stack); }
    @Override public boolean isEnchantable(ItemStack stack) { return false; }
    @Override public boolean isBookEnchantable(ItemStack stack, ItemStack book) { return false; }
    @Override public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) { return false; }
    @Override public boolean isValidRepairItem(ItemStack stack, ItemStack material) { return false; }


    public static long number(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : data.copyTag().getLong(NUMBER);
    }

    public static long issue(MinecraftServer server, ItemStack stack) {
        if (!(stack.getItem() instanceof TreasureCompass)) return 0;
        Numbers numbers = Numbers.get(server);
        long id = numbers.last + 1;
        int count = ascended(stack) ? CompassRank.REQUIRED : 0;
        long until = ascended(stack) ? System.currentTimeMillis() + WEEK : 0;
        numbers.store(id, count, until, 0);
        writeProgress(stack, id, count, until);
        return id;
    }

    private static void writeProgress(ItemStack stack, long id, int count, long until) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putLong(NUMBER, id);
            tag.putInt(SEARCHES, count);
            tag.putInt(RANK, until > 0 ? CompassRank.ASCENDED.level() : CompassRank.forSearches(count).level());
            if (until > 0) tag.putLong(UNTIL, until);
            else tag.remove(UNTIL);
        });
    }

    // Keep unrelated components, including a user-supplied name. Durability belongs to the new item type.
    private static ItemStack convert(ItemStack original, long until) {
        ItemStack result = new ItemStack(until > 0 ? BlackGoldCard.ASCENDED.get() : BlackGoldCard.COMPASS.get());
        result.applyComponents(original.getComponentsPatch().forget(type ->
            type == DataComponents.DAMAGE || type == DataComponents.MAX_DAMAGE || type == DataComponents.MAX_STACK_SIZE
                || type == DataComponents.ENCHANTMENT_GLINT_OVERRIDE || type == DataComponents.UNBREAKABLE
                || type == DataComponents.RARITY || type == DataComponents.ENCHANTMENTS));
        writeProgress(result, number(original), CompassRank.REQUIRED, until);
        return result;
    }

    static ItemStack ascend(MinecraftServer server, ItemStack stack) {
        long id = number(stack);
        var numbers = Numbers.get(server);
        if (id <= 0 || !stack.is(BlackGoldCard.COMPASS.get()) || rank(stack) != CompassRank.II
                || numbers.count(id) != CompassRank.REQUIRED || numbers.entry(id).getLong("Until") != 0
                || CompassScan.busy(id)) return ItemStack.EMPTY;
        long until = System.currentTimeMillis() + WEEK;
        ItemStack result = convert(stack, until);
        numbers.store(id, CompassRank.REQUIRED, until, 0);
        CompassInventory.progressChanged(id);
        return result;
    }

    // The absolute deadline continues to run in unloaded containers and offline inventories.
    // Reconcile when picked up, equipped or used, without ticking or loading storage chunks.
    static ItemStack synchronize(MinecraftServer server, ItemStack stack) {
        long id = number(stack);
        if (id <= 0) {
            issue(server, stack);
            return stack;
        }
        Numbers numbers = Numbers.get(server);
        if (!numbers.progress.contains(Long.toString(id), Tag.TAG_COMPOUND)) {
            int progress = rank(stack) == CompassRank.I ? searches(stack) : CompassRank.REQUIRED;
            numbers.store(id, progress, ascended(stack) ? expiresAt(stack) : 0, stack.getDamageValue());
        }
        int count = numbers.count(id);
        long until = numbers.entry(id).getLong("Until");
        int damage = numbers.entry(id).getInt("Damage");
        if (damage >= 100) return ItemStack.EMPTY;
        if (until > 0 && System.currentTimeMillis() >= until) {
            until = 0;
            numbers.store(id, CompassRank.REQUIRED);
        }
        if (ascended(stack) != (until > 0)) stack = convert(stack, until);
        if (until > 0 && stack.getDamageValue() != damage) stack.set(DataComponents.DAMAGE, damage);
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompassRank actual = until > 0 ? CompassRank.ASCENDED : CompassRank.forSearches(count);
        if (tag.getInt(RANK) != actual.level() || tag.getLong(UNTIL) != until
                || !tag.contains(SEARCHES, Tag.TAG_INT) || tag.getInt(SEARCHES) != count) {
            writeProgress(stack, id, count, until);
        }
        return stack;
    }

    static void lightning(ServerPlayer player, ItemStack stack) {
        if (!ascended(stack) || player.getRandom().nextInt(10) >= 3) return;
        var level = player.serverLevel();
        var bolt = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(player.position());
        // Apply the vanilla strike to the user only, avoiding fire spread and damage to bystanders.
        bolt.setVisualOnly(true);
        if (!level.addFreshEntity(bolt)) return;
        int damage = stack.getDamageValue() + 10;
        long id = number(stack);
        Numbers.get(player.server).store(id, CompassRank.REQUIRED, expiresAt(stack), damage);
        if (damage >= 100) {
            stack.shrink(1);
            player.playNotifySound(net.minecraft.sounds.SoundEvents.ITEM_BREAK,
                net.minecraft.sounds.SoundSource.PLAYERS, 1F, 1F);
        } else stack.set(DataComponents.DAMAGE, damage);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        player.thunderHit(level, bolt);
    }

    static CompassRank complete(MinecraftServer server, long id, boolean found) {
        Numbers numbers = Numbers.get(server);
        int old = numbers.count(id);
        int count = CompassRank.afterSearch(old, found);
        if (old != count) {
            numbers.store(id, count);
            CompassInventory.progressChanged(id);
        }
        return CompassRank.forSearches(count);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
        // Creative, commands and pre-numbering items bypass the shop's delivery path.
        if (level instanceof ServerLevel server && owner instanceof ServerPlayer
                && !stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(NUMBER)) {
            issue(server.getServer(), stack);
        }
        if (owner instanceof ServerPlayer player) CompassInventory.observe(player, stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        long id = number(stack);
        CompassRank rank = rank(stack);
        String key = "item.teyvatshop.treasure_compass.";
        if (rank == CompassRank.ASCENDED) {
            var cipher = Component.literal("III").withStyle(ChatFormatting.OBFUSCATED);
            lines.add(Component.translatable(key + "ascended_rank", cipher).withStyle(ChatFormatting.LIGHT_PURPLE));
            lines.add(Component.translatable(key + "judgment").withStyle(ChatFormatting.RED));
            if (id > 0) lines.add(Component.translatable(key + "number", id).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(key + "wear").withStyle(ChatFormatting.RED));
            return;
        }
        lines.add(Component.translatable(getDescriptionId() + ".rank", rank.name())
            .withStyle(rank == CompassRank.I ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GOLD));
        if (rank == CompassRank.I) {
            lines.add(Component.translatable(getDescriptionId() + ".remaining", CompassRank.REQUIRED - searches(stack))
                .withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable(getDescriptionId() + ".black_card").withStyle(ChatFormatting.GRAY));
        }
        if (id > 0) lines.add(Component.translatable(getDescriptionId() + ".number", id).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(getDescriptionId() + ".tip1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(getDescriptionId() + ".tip2").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(getDescriptionId() + ".tip3").withStyle(ChatFormatting.GOLD));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            if (player.isSpectator() || !player.isAlive()) return InteractionResultHolder.fail(stack);
            if (!CompassInventory.canUse(server, stack)) return InteractionResultHolder.fail(stack);
            boolean cave = CaveSearch.underground(server);
            if (!cave && player.isUnderWater()) {
                server.displayClientMessage(Component.translatable("item.teyvatshop.treasure_compass.outdoors"), true);
                return InteractionResultHolder.fail(stack);
            }
            ItemStack held = synchronize(server.server, stack);
            if (held != stack) {
                server.setItemInHand(hand, held);
                if (held.isEmpty()) return InteractionResultHolder.fail(held);
                stack = held;
            }
            CompassScan.start(server, number(stack), cave, rank(stack), stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
