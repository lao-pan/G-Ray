package gray.mixin;

import net.minecraft.client.renderer.RenderBlocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = RenderBlocks.class, remap = false)
public interface RenderBlocksAccess {
    @Accessor(value = "field_147837_f", remap = false)
    boolean grayxray$allFaces();
}
