package cir.dailyshop.mixin;

import cir.dailyshop.GemPurityTags;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Ingredient.class)
public abstract class GemIngredientMixin {
    @ModifyReturnValue(method = "fromValues", at = @At("RETURN"))
    private static Ingredient cir$expandGemTags(Ingredient original) {
        if (original == null || original.isCustom()) return original;
        Ingredient.Value[] values = original.getValues();
        for (Ingredient.Value value : values) {
            if (value instanceof Ingredient.TagValue tag
                    && tag.tag().location().getPath().startsWith(GemPurityTags.PREFIX)
                    && GemPurityTags.supported(tag.tag())) {
                return GemPurityTags.expand(values);
            }
        }
        return original;
    }
}
