package gray.mixin;

import com.gtnewhorizons.angelica.client.rendering.AngelicaFogService;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import gray.RenderMask;
import org.embeddedt.embeddium.impl.render.chunk.shader.ChunkFogMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AngelicaFogService.class, remap = false)
public abstract class TerrainFogMixin {
    @ModifyReturnValue(method = "getFogMode()Lorg/embeddedt/embeddium/impl/render/chunk/shader/ChunkFogMode;", at = @At("RETURN"), remap = false, require = 1)
    private ChunkFogMode grayxray$mode(ChunkFogMode original) {
        return RenderMask.noFog() ? ChunkFogMode.NONE : original;
    }

    @ModifyReturnValue(method = "getFogCutoff()F", at = @At("RETURN"), remap = false, require = 1)
    private float grayxray$cutoff(float original) {
        return RenderMask.noFog() ? Float.POSITIVE_INFINITY : original;
    }
}
