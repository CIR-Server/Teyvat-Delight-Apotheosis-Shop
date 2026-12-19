package cir.dailyshop.mixin;

import cir.dailyshop.GemPurityTags;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.shadowsoffire.apotheosis.socket.gem.GemItem;
import java.util.stream.Stream;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
public abstract class GemStackMixin {
    @ModifyReturnValue(method = "getTags", at = @At("RETURN"))
    private Stream<TagKey<Item>> cir$listGemPurity(Stream<TagKey<Item>> original) {
        ItemStack stack = (ItemStack) (Object) this;
        if (!(stack.getItem() instanceof GemItem)) return original;
        TagKey<Item> tag = GemPurityTags.tagOf(stack);
        return tag == null ? original : Stream.concat(original, Stream.of(tag));
    }

    @ModifyReturnValue(method = "is(Lnet/minecraft/tags/TagKey;)Z", at = @At("RETURN"))
    private boolean cir$testGemPurity(boolean original, TagKey<Item> key) {
        if (!key.location().getPath().startsWith(GemPurityTags.PREFIX)) return original;
        return GemPurityTags.matches((ItemStack) (Object) this, key, original);
    }
}
