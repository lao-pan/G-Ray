package gray;

import net.minecraft.block.Block;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;

/** Used only by Angelica's synchronous terrain tasks; ordinary ChunkCache is untouched. */
public final class FilteredChunkCache extends ChunkCache implements RenderMask.CaveAccess {
    public FilteredChunkCache(World world, int x1, int y1, int z1, int x2, int y2, int z2, int range) {
        super(world, x1, y1, z1, x2, y2, z2, range);
    }

    @Override public Block func_147439_a(int x, int y, int z) {
        return RenderMask.filter(this, x, y, z, super.func_147439_a(x, y, z));
    }

    @Override public int func_72802_i(int x, int y, int z, int minimum) {
        return RenderMask.light(this, super.func_72802_i(x, y, z, minimum));
    }
    @Override public int grayxray$rawCaveSky(int x, int y, int z) {
        return func_72812_b(EnumSkyBlock.Sky, x, y, z);
    }
}
