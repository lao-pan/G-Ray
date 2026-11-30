package gray.mixin;

import com.gtnewhorizons.angelica.rendering.celeritas.AngelicaMainThreadMeshingTask;
import gray.FilteredChunkCache;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = AngelicaMainThreadMeshingTask.class, remap = false)
public abstract class MainThreadTaskMixin {
    @Redirect(method = "initBlockAccess", at = @At(value = "NEW", target = "net/minecraft/world/ChunkCache", remap = false), remap = false, require = 1)
    private ChunkCache grayxray$terrainCache(World world, int x1, int y1, int z1, int x2, int y2, int z2, int range) {
        return new FilteredChunkCache(world, x1, y1, z1, x2, y2, z2, range);
    }
}
