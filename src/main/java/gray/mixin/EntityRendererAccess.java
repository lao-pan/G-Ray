package gray.mixin;

import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = EntityRenderer.class, remap = false)
public interface EntityRendererAccess {
    @Accessor(value = "field_78513_d", remap = false)
    DynamicTexture grayxray$getWorldLightmap();

    @Accessor(value = "field_78536_aa", remap = false)
    void grayxray$setLightmapDirty(boolean dirty);
}
