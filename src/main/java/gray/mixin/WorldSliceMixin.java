package gray.mixin;

import com.gtnewhorizons.angelica.rendering.celeritas.world.WorldSlice;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import gray.RenderMask;
import net.minecraft.block.Block;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = WorldSlice.class, remap = false)
public abstract class WorldSliceMixin implements RenderMask.CaveAccess {
    @Shadow(remap = false) public abstract int getLightLevel(EnumSkyBlock type, int x, int y, int z);

    @Override public int grayxray$rawCaveSky(int x, int y, int z) {
        return getLightLevel(EnumSkyBlock.Sky, x, y, z);
    }

    @ModifyReturnValue(method = "func_147439_a(III)Lnet/minecraft/block/Block;", at = @At("RETURN"), remap = false, require = 1)
    private Block grayxray$filter(Block original, int x, int y, int z) {
        return RenderMask.filter((IBlockAccess) this, x, y, z, original);
    }

    @ModifyReturnValue(method = "func_72802_i(IIII)I", at = @At("RETURN"), remap = false, require = 1)
    private int grayxray$light(int original) {
        return RenderMask.light((IBlockAccess) this, original);
    }

    @ModifyReturnValue(method = "getRawSkyLight(III)I", at = @At("RETURN"), remap = false, require = 1)
    private int grayxray$sky(int original) {
        return RenderMask.fullBright((IBlockAccess) this) ? 15 : original;
    }
}
