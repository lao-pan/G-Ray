package gray;

import java.util.Arrays;
import java.util.Objects;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.IBlockAccess;

/** Only the exact block access currently being used by the terrain task is filtered. */
public final class RenderMask {
    private static final ThreadLocal<Frame> CURRENT = new ThreadLocal<>();
    private static final State DISABLED = new State(null, null, false, false, false);
    private static final int[] FULL_LIGHTMAP = new int[16 * 16];
    private static volatile State active = DISABLED;

    static { Arrays.fill(FULL_LIGHTMAP, 0xFFFFFFFF); }

    static boolean publish(BlockVisibility visibility, RuleSet rules, boolean cave, boolean manualFullBright, boolean shaders) {
        State previous = active;
        State next = new State(visibility, rules, cave, manualFullBright, shaders);
        active = next;
        return previous.vanillaFullBright() != next.vanillaFullBright();
    }

    @FunctionalInterface
    interface BlockVisibility {
        boolean isVisible(RuleSet rules, IBlockAccess access, Block block, int x, int y, int z);
    }

    public static State snapshot() { return active; }

    public static Frame enter(IBlockAccess access, State state) {
        Frame previous = CURRENT.get();
        if (access != null && state.rules != null) CURRENT.set(new Frame(access, state));
        else if (previous != null) CURRENT.remove();
        return previous;
    }

    public static void restore(Frame previous) {
        if (previous == null) CURRENT.remove();
        else CURRENT.set(previous);
    }

    public static Block filter(IBlockAccess access, int x, int y, int z, Block original) {
        Frame frame = CURRENT.get();
        if (frame == null || frame.access != access || frame.state.rules == null || frame.state.cave) return original;
        return filterRule(frame.state, access, x, y, z, original);
    }

    /** Cave mode filters the block being meshed, not calls that test a neighboring block or face. */
    public static Block meshBlock(IBlockAccess access, int x, int y, int z, Block original) {
        Frame frame = CURRENT.get();
        if (frame == null || frame.access != access || frame.caveAccess == null
            || original == null || original == Blocks.field_150350_a) return original;
        if (!CaveSurface.bordersOpening(frame, x, y, z, frame.height)) return Blocks.field_150350_a;
        return filterRule(frame.state, access, x, y, z, original);
    }

    private static Block filterRule(State state, IBlockAccess access, int x, int y, int z, Block original) {
        if (original == Blocks.field_150350_a || original == null) return original;
        return state.visibility.isVisible(state.rules, access, original, x, y, z) ? original : Blocks.field_150350_a;
    }

    public static boolean cave() {
        Frame frame = CURRENT.get();
        return frame != null && frame.caveAccess != null;
    }

    public static boolean showAllFaces(IBlockAccess access) {
        Frame frame = CURRENT.get();
        return frame != null && frame.access == access && frame.state.terrainFullBright;
    }

    public static boolean noFog() {
        State state = active;
        return state.terrainFullBright || state.manualFullBright;
    }

    public static int[] lightmapPixels(int[] original, boolean worldLightmap) {
        return worldLightmap && active.vanillaFullBright() ? FULL_LIGHTMAP : original;
    }

    public static float shaderNightVision(float original) {
        State state = active;
        return state.shaders && state.fullBrightRequested() ? 1.0F : original;
    }

    public static boolean fullBright(IBlockAccess access) {
        Frame frame = CURRENT.get();
        return frame != null && frame.access == access && !frame.state.shaders && frame.state.terrainFullBright;
    }

    public static int light(IBlockAccess access, int packed) {
        Frame frame = CURRENT.get();
        if (frame == null || frame.access != access || frame.state.shaders) return packed;
        return CaveSurface.lightFloor(packed, frame.state.terrainFullBright ? 15 : frame.state.cave ? 10 : 0);
    }

    /** Reads saved sky light without going through any of the terrain light overrides. */
    public interface CaveAccess {
        int grayxray$rawCaveSky(int x, int y, int z);
    }

    public static final class Frame implements CaveSurface.Neighbors {
        final IBlockAccess access;
        final State state;
        final CaveAccess caveAccess;
        final int height;

        Frame(IBlockAccess access, State state) {
            this.access = access;
            this.state = state;
            this.caveAccess = state.cave && access instanceof CaveAccess ? (CaveAccess) access : null;
            this.height = caveAccess == null ? 0 : access.func_72800_K();
        }

        @Override public boolean isUndergroundOpening(int x, int y, int z) {
            Block block = access.func_147439_a(x, y, z); // Cave reads are deliberately unfiltered.
            return block != null && (block == Blocks.field_150350_a || block.func_149688_o().func_76224_d())
                && CaveSurface.shieldedFromSky(caveAccess.grayxray$rawCaveSky(x, y, z));
        }
    }

    public static final class State {
        final BlockVisibility visibility;
        final RuleSet rules;
        final boolean cave;
        final boolean terrainFullBright;
        final boolean manualFullBright;
        final boolean shaders;
        State(BlockVisibility visibility, RuleSet rules, boolean cave, boolean manualFullBright, boolean shaders) {
            this.visibility = rules == null ? null : Objects.requireNonNull(visibility);
            this.rules = rules;
            this.cave = cave && rules != null;
            this.terrainFullBright = rules != null && !this.cave;
            this.manualFullBright = manualFullBright;
            this.shaders = shaders;
        }

        boolean fullBrightRequested() { return manualFullBright || rules != null; }
        boolean vanillaFullBright() { return !shaders && fullBrightRequested(); }
    }
}
