package gray;

/** Geometry predicate, independent of render rules and used only for main mesh candidates. */
final class CaveSurface {
    private static final int[][] SIDES = {{0,-1,0}, {0,1,0}, {-1,0,0}, {1,0,0}, {0,0,-1}, {0,0,1}};

    interface Neighbors {
        boolean isUndergroundOpening(int x, int y, int z);
    }

    private CaveSurface() { }

    static boolean bordersOpening(Neighbors access, int x, int y, int z, int height) {
        for (int[] side : SIDES) {
            int neighborY = y + side[1];
            if (neighborY >= 0 && neighborY < height && access.isUndergroundOpening(x + side[0], neighborY, z + side[2])) return true;
        }
        return false;
    }

    static boolean shieldedFromSky(int skyLight) { return skyLight < 15; }

    static int lightFloor(int packed, int floor) {
        if (floor == 15) return 0xF000F0;
        if (floor == 0) return packed;
        return (packed & ~0xF0) | (Math.max(floor, (packed >>> 4) & 15) << 4);
    }
}
