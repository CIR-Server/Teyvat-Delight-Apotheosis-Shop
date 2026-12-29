package cir.dailyshop;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

public final class TreasureCompass extends Item {
    private static final String NUMBER = "teyvatshop:compass_id";

    // Only the last issued number persists in world data. All dimensions share a single sequence.
    private static final class Numbers extends SavedData {
        private static final Factory<Numbers> FACTORY = new Factory<>(Numbers::new, Numbers::load);
        private long last;

        private static Numbers load(CompoundTag tag, HolderLookup.Provider registries) {
            Numbers result = new Numbers();
            result.last = tag.getLong("Last");
            return result;
        }

        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putLong("Last", last);
            return tag;
        }

        static long next(MinecraftServer server) {
            var numbers = server.overworld().getDataStorage().computeIfAbsent(FACTORY, "teyvatshop_compass_numbers");
            numbers.setDirty();
            return ++numbers.last;
        }
    }

    TreasureCompass(Properties properties) {
        super(properties);
    }

    public static long number(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : data.copyTag().getLong(NUMBER);
    }

    public static long issue(MinecraftServer server, ItemStack stack) {
        if (!(stack.getItem() instanceof TreasureCompass)) return 0;
        long id = Numbers.next(server);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(NUMBER, id));
        return id;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
        // Creative, commands and pre-numbering items bypass the shop's delivery path.
        if (level instanceof ServerLevel server && owner instanceof ServerPlayer
                && !stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(NUMBER)) {
            issue(server.getServer(), stack);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        long id = number(stack);
        if (id > 0) lines.add(Component.translatable("filled_map.id", id).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(getDescriptionId() + ".tip1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(getDescriptionId() + ".tip2").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(getDescriptionId() + ".tip3").withStyle(ChatFormatting.GOLD));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            if (player.isSpectator() || !player.isAlive()) return InteractionResultHolder.fail(stack);
            if (!level.dimensionType().hasSkyLight() || level.dimensionType().hasCeiling()
                    || player.isUnderWater() || !level.canSeeSky(BlockPos.containing(player.getEyePosition()))) {
                server.displayClientMessage(Component.translatable(getDescriptionId() + ".outdoors"), true);
                return InteractionResultHolder.fail(stack);
            }
            long id = number(stack);
            if (id <= 0) id = issue(server.server, stack);
            CompassScan.start(server, id);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
