package gray.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import gray.RenderMask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.coderbot.iris.uniforms.CommonUniforms", remap = false)
public abstract class ShaderNightVisionMixin {
    @ModifyReturnValue(method = "getNightVision()F", at = @At("RETURN"), remap = false, require = 1)
    private static float grayxray$nightVision(float original) {
        return RenderMask.shaderNightVision(original);
    }
}
