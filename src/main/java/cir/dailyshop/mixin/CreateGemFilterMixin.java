package cir.dailyshop.mixin;

import cir.dailyshop.GemPurityTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.item.filter.attribute.attributes.InTagAttribute", remap = false)
abstract class CreateGemFilterMixin {
    // Both Create codecs construct this record, including filters nested in a list filter.
    // Normalize the argument before it becomes a final field, leaving filter options intact.
    @ModifyVariable(method = "<init>(Lnet/minecraft/tags/TagKey;)V",
            at = @At(value = "LOAD", ordinal = 0), argsOnly = true, index = 1)
    private TagKey<Item> cir$migrateGemTag(TagKey<Item> tag) {
        return GemPurityTags.canonical(tag);
    }
}
