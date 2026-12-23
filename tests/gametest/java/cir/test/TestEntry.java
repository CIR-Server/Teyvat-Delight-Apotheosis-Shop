package cir.test;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod("cir_daily_test")
public class TestEntry {
    // Explicit opt-in for the isolated GameTest server. Never register a duplicate in a KubeJS pack.
    public TestEntry(IEventBus bus) {
        if (Boolean.getBoolean("cir.test.stella") && !ModList.get().isLoaded("kubejs")) {
            DeferredRegister<Item> fixture = DeferredRegister.create(Registries.ITEM, "kubejs");
            fixture.register("stella_quantum_gem", () -> new Item(new Item.Properties()));
            fixture.register(bus);
        }
    }
}
