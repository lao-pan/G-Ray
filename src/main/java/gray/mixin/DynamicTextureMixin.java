package gray.mixin;

import gray.RenderMask;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = DynamicTexture.class, remap = false)
public abstract class DynamicTextureMixin {
    @ModifyArg(method = "func_110564_a()V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/texture/TextureUtil;func_110988_a(I[III)V"),
        index = 1, remap = false, require = 1)
    private int[] grayxray$lightmapPixels(int[] original) {
        Minecraft mc = Minecraft.func_71410_x();
        EntityRenderer renderer = mc == null ? null : mc.field_71460_t;
        return RenderMask.lightmapPixels(original, renderer != null && mc.field_71441_e != null
            && this == (Object) ((EntityRendererAccess) renderer).grayxray$getWorldLightmap());
    }
}
