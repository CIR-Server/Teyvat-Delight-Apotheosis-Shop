package cir.dailyshop;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.GrindstoneEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** One carried compass per player. Reconcile bypasses after inventory transactions have finished. */
@EventBusSubscriber(modid = "teyvat_shop")
public final class CompassInventory {
    public static final String LIMIT = "item.teyvatshop.treasure_compass.limit";
    private static final boolean CURIOS = ModList.get().isLoaded("curios");
    private static final WeakHashMap<ServerPlayer, Held> HELD = new WeakHashMap<>();

    private static final class Held {
        WeakReference<ItemStack> previous = new WeakReference<>(null);
        long number, expiresAt;
        int lastObserved = -2;
        boolean pending;
    }

    private record Slot(ItemStack stack, Consumer<ItemStack> replace) {}

    private CompassInventory() {}

    @SubscribeEvent
    public static void anvil(AnvilUpdateEvent event) {
        if (!event.getRight().isEmpty()
                && (TreasureCompass.ascended(event.getLeft()) || TreasureCompass.ascended(event.getRight()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void grindstone(GrindstoneEvent.OnPlaceItem event) {
        if (TreasureCompass.ascended(event.getTopItem()) || TreasureCompass.ascended(event.getBottomItem())) {
            event.setCanceled(true);
        }
    }

    static void register() {
        if (CURIOS) Curios.register();
    }

    private static boolean compass(ItemStack stack) {
        return stack.getItem() instanceof TreasureCompass;
    }

    // Tooltip stacks can be copies. Match the exact number, never another compass in the inventory.
    public static boolean carrying(Player player, ItemStack stack) {
        long number = TreasureCompass.number(stack);
        if (number <= 0) return false;
        for (Slot slot : slots(player)) {
            if (TreasureCompass.number(slot.stack) == number) return true;
        }
        return false;
    }

    public static boolean has(ServerPlayer player) {
        return !slots(player).isEmpty();
    }

    // A survey can end after the compass changed hands or moved into a charm slot.
    // Reconcile only its holder(s) on the next server tick.
    static void progressChanged(long number) {
        for (Held held : HELD.values()) {
            if (held.number == number) held.pending = true;
        }
    }

    static boolean canUse(ServerPlayer player, ItemStack stack) {
        if (stack.getCount() == 1 && slots(player).size() == 1) return true;
        player.displayClientMessage(Component.translatable(LIMIT), true);
        return false;
    }

    @SubscribeEvent
    public static void pickup(ItemEntityPickupEvent.Pre event) {
        if (event.getPlayer() instanceof ServerPlayer player && !event.getItemEntity().hasPickUpDelay()
                && compass(event.getItemEntity().getItem()) && has(player)) {
            event.setCanPickup(TriState.FALSE);
        }
    }

    // Called from the item's inventory tick. A stable stack needs no slot or capability scans.
    static void observe(ServerPlayer player, ItemStack stack) {
        Held held = HELD.computeIfAbsent(player, ignored -> new Held());
        // Moving a stack into a container and back can preserve its Java identity.
        if (held.previous.get() != stack || stack.getCount() > 1
                || (TreasureCompass.ascended(stack) && player.tickCount - held.lastObserved > 1)) {
            held.pending = true;
        }
        held.lastObserved = player.tickCount;
    }

    @SubscribeEvent
    public static void afterTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) return;
        ItemStack carried = player.containerMenu.getCarried();
        if (compass(carried)) observe(player, carried);
        Held held = HELD.get(player);
        if (held == null) return;
        if (!held.pending && (held.expiresAt <= 0 || player.tickCount % 20 != 0
                || System.currentTimeMillis() < held.expiresAt)) return;
        held.pending = false;
        held.expiresAt = 0;

        List<Slot> slots = slots(player);
        if (slots.isEmpty()) {
            held.previous.clear();
            held.number = 0;
            return;
        }
        Slot keep = slots.getFirst();
        for (Slot slot : slots) {
            if (slot.stack == held.previous.get()) {
                keep = slot;
                break;
            }
            if (held.number > 0 && TreasureCompass.number(slot.stack) == held.number) keep = slot;
        }

        boolean changed = false;
        ItemStack current = keep.stack;
        for (Slot slot : slots) {
            int retain = slot == keep ? 1 : 0;
            int excess = slot.stack.getCount() - retain;
            if (excess <= 0) continue;
            ItemEntity drop = new ItemEntity(player.serverLevel(), player.getX(), player.getY(),
                player.getZ(), slot.stack.copyWithCount(excess));
            drop.setPickUpDelay(40);
            drop.setTarget(player.getUUID());
            // Respect mods that cancel entity spawns. Never destroy an item on a failed return.
            if (!player.serverLevel().addFreshEntity(drop)) {
                held.pending = true;
                continue;
            }
            if (retain == 0) slot.replace.accept(ItemStack.EMPTY);
            else current = slot.stack.copyWithCount(1);
            changed = true;
        }
        ItemStack updated = TreasureCompass.synchronize(player.server, current);
        if (updated != current || current != keep.stack) keep.replace.accept(updated);
        held.previous = new WeakReference<>(updated);
        held.number = TreasureCompass.number(updated);
        held.expiresAt = TreasureCompass.expiresAt(updated);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        if (changed) player.displayClientMessage(Component.translatable(LIMIT), true);
        else if (TreasureCompass.ascended(current) && !updated.isEmpty() && !TreasureCompass.ascended(updated)) {
            player.displayClientMessage(Component.translatable("gui.teyvatshop.ascension.expired"), true);
        }
    }

    private static List<Slot> slots(Player player) {
        List<Slot> found = new ArrayList<>(2);
        if (CURIOS) Curios.collect(player, found);
        var inventory = player.getInventory(); // Includes armor and offhand
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            int index = i;
            ItemStack stack = inventory.getItem(i);
            if (compass(stack)) found.add(new Slot(stack, item -> inventory.setItem(index, item)));
        }
        var menu = player.containerMenu;
        if (compass(menu.getCarried())) found.add(new Slot(menu.getCarried(), menu::setCarried));
        return found;
    }

    // Keep all optional API references out of the event subscriber's signatures.
    private static final class Curios {
        static void register() {
            NeoForge.EVENT_BUS.addListener(Curios::changed);
        }

        static void changed(top.theillusivec4.curios.api.event.CurioChangeEvent event) {
            if (event.getEntity() instanceof ServerPlayer player && compass(event.getTo())) {
                HELD.computeIfAbsent(player, ignored -> new Held()).pending = true;
            }
        }

        static void collect(Player player, List<Slot> found) {
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player).ifPresent(handler -> {
                var slots = handler.getEquippedCurios();
                for (int i = 0; i < slots.getSlots(); i++) {
                    int index = i;
                    ItemStack stack = slots.getStackInSlot(i);
                    if (compass(stack)) found.add(new Slot(stack, item -> slots.setStackInSlot(index, item)));
                }
            });
        }
    }
}
