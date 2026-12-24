package cir.dailyshop;

import com.guoche.teyvatdelight.api.TeyvatItemData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** One overworld file across dimensions. No entity ticks, chunk tickets or edits to the food stacks. */
@EventBusSubscriber(modid = "teyvat_shop")
public final class FarmerDishData extends SavedData {
    private static final String FILE = "cir_daily_shop_farmer_dishes";
    private static final Factory<FarmerDishData> FACTORY = new Factory<>(FarmerDishData::new, FarmerDishData::load);
    private static final long DAY = 24000L;
    private static final String CONVERTED = "cir_daily_shop:farmer_dish";
    private final Map<UUID, Listing> farmers = new HashMap<>();
    private long calendarDay = Long.MIN_VALUE;

    private static final class Listing {
        final int slot;
        final ResourceLocation dish;
        final long firstRollDay;
        // A one-day special reserves its ordinary three-star successor at the original roll.
        final ResourceLocation successor;
        final long expires;
        long lastRoll = Long.MIN_VALUE;
        int percent;

        Listing(int slot, ResourceLocation dish, long firstRollDay, ResourceLocation successor, long expires) {
            this.slot = slot;
            this.dish = dish;
            this.firstRollDay = firstRollDay;
            this.successor = successor;
            this.expires = expires;
        }

        void advance(long day) {
            percent = day < firstRollDay || day <= lastRoll ? 0 : 10 * (int) Math.min(3, day - firstRollDay + 1);
        }
    }

    public static boolean eligible(VillagerData data) {
        return data.getProfession() == VillagerProfession.FARMER && (data.getLevel() == 4 || data.getLevel() == 5);
    }

    private static FarmerDishData existing(MinecraftServer server) {
        return server.overworld().getDataStorage().get(FACTORY, FILE);
    }

    static void register(Villager v, int slot, Item dish) {
        if (!(v.level() instanceof ServerLevel level) || !eligible(v.getVillagerData())) return;
        ServerLevel world = level.getServer().overworld();
        FarmerDishData data = world.getDataStorage().computeIfAbsent(FACTORY, FILE);
        long day = Math.floorDiv(world.getDayTime(), DAY);
        // The day the offer first appears is day one.
        data.farmers.put(v.getUUID(), new Listing(slot, BuiltInRegistries.ITEM.getKey(dish), day + 6, null, 0));
        data.setDirty();
    }

    public static void forget(Villager v) {
        if (!(v.level() instanceof ServerLevel level)) return;
        FarmerDishData data = existing(level.getServer());
        if (data != null && data.farmers.remove(v.getUUID()) != null) data.setDirty();
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof Villager v) || !(v.level() instanceof ServerLevel level)
                || v.getRemovalReason() == null || !v.getRemovalReason().shouldDestroy() || !eligible(v.getVillagerData())) return;
        FarmerDishData data = existing(level.getServer());
        if (data == null) return;
        Listing listing = data.farmers.remove(v.getUUID());
        if (listing == null) return;
        data.setDirty();
        // convertTo discards the old villager before NeoForge fires LivingConversionEvent.Post.
        v.getPersistentData().put(CONVERTED, writeListing(listing));
    }

    @SubscribeEvent
    public static void convert(LivingConversionEvent.Post event) {
        if (!(event.getOutcome().level() instanceof ServerLevel level)) return;
        if (event.getEntity() instanceof Villager previous && event.getOutcome() instanceof ZombieVillager zombie) {
            if (previous.getPersistentData().contains(CONVERTED)) {
                zombie.getPersistentData().put(CONVERTED, previous.getPersistentData().getCompound(CONVERTED).copy());
            }
        } else if (event.getEntity() instanceof ZombieVillager zombie && event.getOutcome() instanceof Villager cured
                && eligible(cured.getVillagerData()) && zombie.getPersistentData().contains(CONVERTED)) {
            Listing listing = readListing(zombie.getPersistentData().getCompound(CONVERTED));
            if (listing == null) return;
            ServerLevel world = level.getServer().overworld();
            FarmerDishData data = world.getDataStorage().computeIfAbsent(FACTORY, FILE);
            if (data.trackedOffer(cured, listing, true) == null) return;
            long day = Math.floorDiv(world.getDayTime(), DAY);
            listing.advance(day);
            data.farmers.put(cured.getUUID(), listing);
            data.expire(cured, day);
            data.setDirty();
        }
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof Villager v) || !(event.getLevel() instanceof ServerLevel level)
                || !eligible(v.getVillagerData())) return;
        FarmerDishData data = existing(level.getServer());
        if (data == null) return;
        Listing listing = data.farmers.get(v.getUUID());
        if (listing != null && data.trackedOffer(v, listing, true) != null) {
            data.expire(v, Math.floorDiv(level.getServer().overworld().getDayTime(), DAY));
        }
    }

    @SubscribeEvent
    public static void calendar(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        FarmerDishData data = existing(server);
        if (data != null) data.advance(server, Math.floorDiv(server.overworld().getDayTime(), DAY));
    }

    private void advance(MinecraftServer server, long day) {
        if (day == calendarDay) return;
        calendarDay = day;
        if (farmers.isEmpty()) return;
        var due = new ArrayList<UUID>();
        farmers.forEach((id, listing) -> {
            listing.advance(day);
            if (listing.successor != null && day >= listing.expires) due.add(id);
        });
        // Only look up expiring specials, never load chunks to find a villager.
        for (UUID id : due) {
            for (ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(id) instanceof Villager v) {
                    expire(v, day);
                    break;
                }
            }
        }
        setDirty();
    }

    public static void restock(Villager v) {
        if (!(v.level() instanceof ServerLevel level) || !eligible(v.getVillagerData())) return;
        MinecraftServer server = level.getServer();
        FarmerDishData data = existing(server);
        if (data == null) return;
        long time = server.overworld().getDayTime();
        long day = Math.floorDiv(time, DAY);
        data.advance(server, day);
        data.expire(v, day);
        Listing listing = data.farmers.get(v.getUUID());
        if (listing == null || listing.successor != null || listing.percent == 0 || Math.floorMod(time, DAY) >= 12000) return;
        int chance = listing.percent;
        listing.lastRoll = day;
        listing.percent = 0;
        data.setDirty();
        if (v.getRandom().nextInt(100) < chance) data.change(v, listing, day, false);
    }

    public static void promoted(Villager v) {
        if (!(v.level() instanceof ServerLevel level) || !eligible(v.getVillagerData())
                || v.getVillagerData().getLevel() != 5) return;
        FarmerDishData data = existing(level.getServer());
        if (data == null) return;
        Listing listing = data.farmers.get(v.getUUID());
        if (listing != null && listing.successor == null) {
            data.change(v, listing, Math.floorDiv(level.getServer().overworld().getDayTime(), DAY), true);
        }
    }

    private void change(Villager v, Listing listing, long day, boolean promotion) {
        MerchantOffer old = trackedOffer(v, listing, false);
        if (old == null) return;
        Item normal = VillagerOffers.alternative(old.getResult(), v.getRandom());
        if (normal == null) return;
        Item bonus = v.getVillagerData().getLevel() == 5 && TeyvatItemData.getDisplayStars(old.getResult()) == 3
            ? VillagerOffers.masterSpecial(v.getRandom()) : null;
        ResourceLocation regular = BuiltInRegistries.ITEM.getKey(normal);
        // Seven complete days after the switch are protected. A four-star sale lasts until dawn.
        Listing next = bonus == null ? new Listing(listing.slot, regular, day + 8, null, 0)
            : new Listing(listing.slot, BuiltInRegistries.ITEM.getKey(bonus), day + 9, regular, day + 1);
        replace(v, old, next, promotion);
    }

    private void expire(Villager v, long day) {
        Listing listing = farmers.get(v.getUUID());
        if (listing == null || listing.successor == null || day < listing.expires) return;
        MerchantOffer old = trackedOffer(v, listing, false);
        if (old == null) return;
        Listing next = new Listing(listing.slot, listing.successor, listing.firstRollDay, null, 0);
        next.advance(day);
        replace(v, old, next, true);
    }

    private MerchantOffer trackedOffer(Villager v, Listing listing, boolean loading) {
        if (eligible(v.getVillagerData()) && listing.slot < v.getOffers().size()) {
            MerchantOffer offer = v.getOffers().get(listing.slot);
            if (offer.getBaseCostA().is(Items.EMERALD)
                    && offer.getCostB().isEmpty() && offer.getResult().getCount() == 1
                    && BuiltInRegistries.ITEM.getKey(offer.getResult().getItem()).equals(listing.dish)) {
                int price = VillagerOffers.dishPrice(offer.getResult());
                int savedPrice = offer.getBaseCostA().getCount();
                if (price > 0 && savedPrice == price && offer.getMaxUses() == VillagerOffers.DISH_STOCK) return offer;
                // Both legacy prices used one serving per restock. Carry purchases across the upgrade.
                if (loading && offer.getMaxUses() == 1 && price > 0 && (savedPrice == 1 || savedPrice == price)) {
                    MerchantOffer updated = pricedDish(offer, offer.getResult().copy(), price);
                    v.getOffers().set(listing.slot, updated);
                    return updated;
                }
            }
        }
        // Never take over a slot that another mod or an administrator replaced.
        forget(v);
        return null;
    }

    private static MerchantOffer pricedDish(MerchantOffer old, ItemStack serving, int price) {
        MerchantOffer replacement = new MerchantOffer(new ItemCost(Items.EMERALD, price), old.getItemCostB(),
            serving, old.getUses(), VillagerOffers.DISH_STOCK, old.getXp(),
            old.getPriceMultiplier(), old.getDemand());
        replacement.setSpecialPriceDiff(old.getSpecialPriceDiff());
        return replacement;
    }

    private void replace(Villager v, MerchantOffer old, Listing next, boolean sendOffers) {
        Item item = BuiltInRegistries.ITEM.get(next.dish);
        if (item == Items.AIR) return;
        ItemStack serving = item.getDefaultInstance().copyWithCount(1);
        int price = VillagerOffers.dishPrice(serving);
        if (price == 0) return;
        v.getOffers().set(next.slot, pricedDish(old, serving, price));
        farmers.put(v.getUUID(), next);
        setDirty();
        var player = v.getTradingPlayer();
        if (player != null && player.containerMenu instanceof MerchantMenu menu && menu.getOffers() == v.getOffers()) {
            menu.slotsChanged(menu.getSlot(0).container);
            if (sendOffers) player.sendMerchantOffers(menu.containerId, v.getOffers(), v.getVillagerData().getLevel(),
                v.getVillagerXp(), v.showProgressBar(), v.canRestock());
        }
    }

    private static CompoundTag writeListing(Listing listing) {
        CompoundTag row = new CompoundTag();
        row.putInt("Slot", listing.slot);
        row.putString("Dish", listing.dish.toString());
        row.putLong("FirstRollDay", listing.firstRollDay);
        row.putLong("LastRollDay", listing.lastRoll);
        row.putInt("ChancePercent", listing.percent);
        if (listing.successor != null) {
            row.putString("ReturnDish", listing.successor.toString());
            row.putLong("ExpiresDay", listing.expires);
        }
        return row;
    }

    private static Listing readListing(CompoundTag row) {
        ResourceLocation dish = ResourceLocation.tryParse(row.getString("Dish"));
        ResourceLocation successor = row.contains("ReturnDish") ? ResourceLocation.tryParse(row.getString("ReturnDish")) : null;
        if (dish == null || !row.contains("Slot") || row.getInt("Slot") < 0 || !row.contains("FirstRollDay")) return null;
        Listing listing = new Listing(row.getInt("Slot"), dish, row.getLong("FirstRollDay"),
            successor, row.getLong("ExpiresDay"));
        listing.lastRoll = row.getLong("LastRollDay");
        return listing;
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        ListTag rows = new ListTag();
        farmers.forEach((id, listing) -> {
            CompoundTag row = writeListing(listing);
            row.putUUID("Villager", id);
            rows.add(row);
        });
        root.put("Farmers", rows);
        root.putLong("Day", calendarDay);
        return root;
    }

    private static FarmerDishData load(CompoundTag root, HolderLookup.Provider registries) {
        FarmerDishData data = new FarmerDishData();
        for (Tag tag : root.getList("Farmers", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag) tag;
            Listing listing = readListing(row);
            if (row.hasUUID("Villager") && listing != null) data.farmers.put(row.getUUID("Villager"), listing);
        }
        return data;
    }
}
