package cir.dailyshop.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Entity.class)
public interface ScoutEntityAccess {
    @Accessor(value = "persistentData", remap = false) CompoundTag cir$scoutData();
}
