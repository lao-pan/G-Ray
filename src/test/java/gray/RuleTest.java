package gray;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.FutureTask;
import java.util.function.IntPredicate;
import cpw.mods.fml.relauncher.FMLInjectionData;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.world.IBlockAccess;

public final class RuleTest {
    private static final String ORE = "gregtech:ore.test";

    public static void main(String[] args) throws Exception {
        String copper = RuleSet.variantKey(ORE, 2035);
        String tin = RuleSet.variantKey(ORE, 2041);
        String smallCopper = RuleSet.variantKey(ORE, 18035);
        RuleSet base = new RuleSet(false, Map.of());
        RuleSet picked = base.set(copper, true);
        check(!base.visible(ORE, copper) && picked.visible(ORE, copper), "edits preserve immutable snapshot");
        check(!picked.visible(ORE, tin) && !picked.visible(ORE, smallCopper), "full metadata and size keep separate keys");
        RuleSet group = picked.set(ORE, true).set(tin, false);
        check(group.visible(ORE, smallCopper) && !group.visible(ORE, tin), "variant beats group");
        check(group.set(tin, null).visible(ORE, tin), "remove variant restores inheritance");
        check(!group.visible("minecraft:chest", null) && group.invertDefault().visible("minecraft:chest", null), "defaults only affect unmatched blocks");
        check(!group.invertDefault().visible(ORE, tin), "inverting default does not flip explicit rules");
        Map<String, Boolean> mutable = new HashMap<>();
        RuleSet copied = new RuleSet(false, mutable);
        mutable.put(ORE, true);
        check(!copied.visible(ORE, null), "copies caller map");
        try { copied.overrides().put(ORE, true); throw new AssertionError("mutable override map"); }
        catch (UnsupportedOperationException expected) { }
        check(!Settings.defaults(false).visible("minecraft:stone", null), "X-Ray starts with stone hidden");
        check(Settings.defaults(true).visible("minecraft:stone", null), "Cave profile starts with stone visible");

        persistence(Path.of(args[0]).resolve("rule-test/grayxray.cfg"), group);
        catalogQueries(args.length == 2 && "--nech".equals(args[1]));
        bulkRules();
        caveSurface();
        hookCompatibility();
        Bootstrap.func_151354_b();
        stairPlacementRules();
        renderFrames();
        lightmapToggle();
        shaderFullBright();
        System.out.println("RuleTest passed: rules, search, bulk scope, placed variants, shortcuts, persistence, render scopes and lightmap.");
    }

    private static void hookCompatibility() throws IOException {
        ClassLoader loader = RuleTest.class.getClassLoader();
        HookCompatibility.checkTerrain(loader);
        HookCompatibility.checkOres(loader);
        String fog = "com/gtnewhorizons/angelica/client/rendering/AngelicaFogService.class";
        ClassLoader withoutFog = new ClassLoader(loader) {
            @Override public InputStream getResourceAsStream(String name) {
                return fog.equals(name) ? null : super.getResourceAsStream(name);
            }
        };
        try {
            HookCompatibility.checkTerrain(withoutFog);
            throw new AssertionError("missing terrain hook class was accepted");
        } catch (IOException expected) {
            check(expected.getMessage().contains("AngelicaFogService"), "reports the missing terrain hook class");
        }
    }

    private static void catalogQueries(boolean expectPinyin) {
        check(matches("tongkuang") == expectPinyin && matches("tk mod:gregtech") == expectPinyin,
            "NECH optionally matches full pinyin and initials in display names");
        check(!matches("tongkuang mod:minecraft") && !matches("*tongkuang*") && !matches("ore:tongkuang"),
            "pinyin preserves AND, glob and field semantics");
        check(!new CatalogQuery("tongkuang").matches("stone", "test:红铜矿", "test:红铜矿", List.of(), List.of(), null),
            "pinyin does not apply to registry keys");
        check(matches("铜 mod:GregTech"), "ordinary words and mod filter are ANDed");
        check(!matches("铜 mod:minecraft"), "nonmatching mod excludes even if label matches");
        check(matches("id:gregtech:ore.* id:*#20?5"), "registry and exact variant key glob");
        check(matches("GregTech:ORE.TEST") && matches("*铜?"), "legacy bare IDs and localized labels");
        check(!matches("铜矿*"), "glob is anchored within the field");
        check(matches("ore:oreCopper gt:copper") && matches("ore:ore?opper ore:ore*Rock"), "case-insensitive exact and wildcard dictionary tags");
        check(!matches("ore:oreCop") && !matches("gt:Cop") && !matches("ore:oreTin"), "qualified terms without globs are exact");
        check(!matches("ore:") && !matches("mod:") && !new CatalogQuery("ore:").usesOre(), "incomplete qualifiers do not select all or load the dictionary");
        check(matches("**?**") && !matches("***锌***"), "consecutive stars and nonmatch");
        check(matches("	  ") && matches("*"), "empty and deliberate catch-all searches");
        check(!new CatalogQuery("ore:oreCopper").matches("copper", "test:block", "test:block#1", List.of(), List.of(), "copper"),
            "material or label is not a fabricated Forge dictionary entry");
        check(!new CatalogQuery("ore:oreCopper").matches("copper", "test:block", "test:block#1", List.of("orecopperalloy"), List.of(), null),
            "exact ore search does not include related tags");
    }

    private static boolean matches(String query) {
        return new CatalogQuery(query).matches("红铜矿", "gregtech:ore.test", "gregtech:ore.test#2035",
            List.of("orecopper"), List.of("oresharedrock"), "copper");
    }

    private static void bulkRules() {
        BlockCatalog.Row parent = new BlockCatalog.Row(null, ORE, null);
        BlockCatalog.Row copper = new BlockCatalog.Row(null, ORE, 2035);
        BlockCatalog.Row tin = new BlockCatalog.Row(null, ORE, 2041);
        BlockCatalog.Row chest = new BlockCatalog.Row(null, "minecraft:chest", null);
        List<BlockCatalog.Row> matches = new ArrayList<>(List.of(parent, copper, chest));
        for (int i = 0; i < 40; i++) matches.add(new BlockCatalog.Row(null, ORE, 18000 + i));
        RuleSet original = new RuleSet(false, Map.of(ORE, true, tin.key, true));
        List<String> keys = BlockCatalog.bulkKeys(matches, row -> row.id.equals(ORE), original, false);
        check(keys.size() == 41 && keys.contains(copper.key) && keys.contains(matches.get(42).key), "batch spans pages and selects variants");
        check(!keys.contains(parent.key) && !keys.contains(chest.key), "skip broad groups and already-hidden entries");
        RuleSet hidden = original.setAll(keys, false);
        check(original.visible(ORE, copper.key) && !hidden.visible(ORE, copper.key), "batch produces a new snapshot");
        check(hidden.visible(ORE, tin.key) && hidden.visible(ORE, RuleSet.variantKey(ORE, 2200)), "unmatched and unseen variants remain unchanged");
        check(hidden.visible(ORE, null) && !hidden.defaultVisible, "batch never alters an existing parent or profile default");
        List<String> ungrouped = BlockCatalog.bulkKeys(List.of(chest), row -> false, hidden, true);
        check(ungrouped.equals(List.of(chest.key)) && hidden.setAll(ungrouped, true).visible(chest.id, null), "an ungrouped block remains actionable");
    }

    private static IBlockAccess metadata(int meta) {
        return (IBlockAccess) Proxy.newProxyInstance(RuleTest.class.getClassLoader(), new Class<?>[] {IBlockAccess.class},
            (proxy, method, arguments) -> {
                if (method.getName().equals("func_72805_g")) return meta;
                throw new AssertionError("Unexpected block access: " + method);
            });
    }

    private static void stairPlacementRules() {
        BlockCatalog catalog = new BlockCatalog();
        Block stairs = Block.func_149684_b("minecraft:oak_stairs");
        String id = "minecraft:oak_stairs", canonical = RuleSet.variantKey(id, 0);
        List<BlockCatalog.Row> matches = catalog.search("id:" + id, "en_US");
        check(matches.size() == 2, "oak stair group and creative variant are both searchable");
        RuleSet before = new RuleSet(true, Map.of("minecraft:wool#2", false));
        List<String> toHide = catalog.bulkKeys(matches, before, false);
        check(toHide.equals(List.of(canonical)), "bulk changes only the canonical stair rule");
        RuleSet hidden = before.setAll(toHide, false);
        for (int meta = 0; meta < 8; meta++) {
            IBlockAccess access = metadata(meta);
            check(catalog.isVisible(before, access, stairs, 0, 0, 0), "stair starts visible: " + meta);
            check(!catalog.isVisible(hidden, access, stairs, 0, 0, 0), "bulk hide covers stair orientation: " + meta);
        }
        catalog.consume();
        check(catalog.search("id:" + id, "en_US").size() == 2, "render discovery adds no orientation rows");
        Block wool = Block.func_149684_b("minecraft:wool");
        check(BlockVariants.fromStack(stairs, 6) == 0 && BlockVariants.fromStack(wool, 6) == 6,
            "item and ore dictionary indexing use the same placement mapping");
        check(!catalog.isVisible(hidden, metadata(2), wool, 0, 0, 0)
            && catalog.isVisible(hidden, metadata(6), wool, 0, 0, 0), "real metadata variants stay independent");

        String legacy = RuleSet.variantKey(id, 6);
        RuleSet old = new RuleSet(false, Map.of(legacy, true));
        check(!catalog.isVisible(old, metadata(2), stairs, 0, 0, 0)
            && catalog.isVisible(old, metadata(6), stairs, 0, 0, 0), "legacy orientation rules remain fallbacks");
        List<String> hideLegacy = catalog.bulkKeys(matches, old, false);
        check(hideLegacy.equals(List.of(canonical)), "bulk hide also targets mixed legacy states");
        RuleSet replaced = old.setAll(hideLegacy, false);
        check(!catalog.isVisible(replaced, metadata(6), stairs, 0, 0, 0) && Boolean.TRUE.equals(replaced.overrides().get(legacy)),
            "canonical bulk rule overrides legacy placement without losing it");
        check(catalog.isVisible(replaced.set(canonical, null), metadata(6), stairs, 0, 0, 0), "inherit restores the legacy fallback");
        RuleSet oldHidden = new RuleSet(true, Map.of(legacy, false));
        check(catalog.bulkKeys(matches, oldHidden, true).equals(List.of(canonical)), "bulk show targets mixed legacy states too");
    }

    private static void persistence(Path path, RuleSet group) throws Exception {
        Files.createDirectories(path.getParent());
        Field minecraftHome = FMLInjectionData.class.getDeclaredField("minecraftHome");
        minecraftHome.setAccessible(true);
        minecraftHome.set(null, path.getParent().toFile());
        Path fresh = path.resolveSibling("fresh").resolve(path.getFileName());
        Settings defaults = new Settings(fresh);
        check(!Files.exists(fresh) && defaults.save(), "fresh profile writes .cfg only upon save");
        Settings freshReload = new Settings(fresh);
        check(freshReload.profiles().size() == 2 && freshReload.get(Profile.XRAY).rules.overrides().equals(Settings.defaults(false).overrides())
            && freshReload.save(), "empty custom list and built-in defaults survive reload");
        Settings store = new Settings(path);
        Profile xray = store.get(Profile.XRAY).withRules(group);
        Profile cave = store.get(Profile.CAVE).withRules(new RuleSet(true, Map.of("othermod:a.b", false)));

        Profile custom = Profile.create("矿脉测试", xray, true).withCave(true).withKey(32).withName("新矿脉");
        Profile blank = Profile.create("Blank", cave, false);
        check(custom.rules == xray.rules, "copy keeps an immutable rule snapshot");
        check(blank.cave && blank.key == 0 && !blank.rules.defaultVisible && blank.rules.overrides().isEmpty(), "blank profile uses the current mode but not its rules");
        check(!Profile.validName("bad\u00a7name") && Profile.validName(custom.name), "profile name validation");
        store.replace(List.of(xray, cave, custom, blank));
        check(store.save(), "can save Forge config");
        String cfg = Files.readString(path);
        check(cfg.contains("# Configuration file") && cfg.contains("# Visibility when no block or variant rule matches.")
            && cfg.contains("B:\"gregtech:ore.test#2041\"=false") && cfg.contains("S:name=新矿脉"),
            "Forge config has comments, quoted variant keys and Unicode names");
        check(!cfg.contains("I:format="), "new CFG has no format marker");
        String previousCfg = cfg.replace("general {", "general {\n    I:format=1");
        check(previousCfg.contains("I:format=1"), "fixture adds the old marker to general");
        Files.writeString(path, previousCfg);
        Settings loaded = new Settings(path);
        check(Files.readString(path).equals(previousCfg), "loading an existing CFG does not rewrite it");
        Profile reopened = loaded.get(custom.id);
        check(reopened != null && reopened.name.equals(custom.name) && reopened.cave && reopened.key == 32, "custom mode, display name and shortcut survive reload");
        check(reopened.rules.overrides().equals(group.overrides()) && !reopened.rules.defaultVisible, "custom profile preserves rule and variant keys");
        check(loaded.get(Profile.XRAY).rules.overrides().equals(group.overrides())
            && loaded.get(Profile.CAVE).rules.overrides().equals(cave.rules.overrides()), "both built-in profiles survive reload");
        shortcutConflicts(path, loaded, reopened);
        check(!Files.readString(path).contains("I:format="), "saving an existing CFG drops the old marker");
        loaded.replace(List.of(xray, cave, custom));
        check(loaded.save() && new Settings(path).get(blank.id) == null, "deleted profiles stay deleted");

        assertReadOnly(path, cfg.replace("B:defaultVisible=true", "B:defaultVisible=not-a-boolean"), "invalid CFG boolean");
        assertReadOnly(path, cfg.replace("S:customProfiles <", "S:brokenCustomProfiles <"), "missing CFG profile order");
        assertReadOnly(path, cfg.replace("B:cave=true", "B:brokenCave=true"), "incomplete custom profile");
        assertReadOnly(path, cfg.replace("I:key=0", "I:key=32"), "duplicate custom shortcut");
        assertReadOnly(path, cfg + "\n@invalid\n", "malformed CFG");
    }

    private static void shortcutConflicts(Path path, Settings loaded, Profile saved) {
        int[] builtIn = {45};
        IntPredicate occupied = key -> builtIn[0] == key;
        check(ShortcutPolicy.status(0, occupied) == ShortcutPolicy.Status.UNBOUND, "unbound key never activates");
        check(ShortcutPolicy.status(1, occupied) == ShortcutPolicy.Status.INVALID
            && !ShortcutPolicy.validStored(-1) && !ShortcutPolicy.validStored(256), "Escape and out-of-range keys are not assignable");
        check(ShortcutPolicy.status(saved.key, occupied) == ShortcutPolicy.Status.AVAILABLE, "stored shortcut initially activates");
        builtIn[0] = saved.key;
        check(ShortcutPolicy.status(saved.key, occupied) == ShortcutPolicy.Status.CONFLICT, "rebinding a built-in control blocks the stored shortcut");
        check(loaded.save(), "conflict does not prevent saving profiles");
        Profile reopened = new Settings(path).get(saved.id);
        check(reopened != null && reopened.key == saved.key && ShortcutPolicy.status(reopened.key, occupied) == ShortcutPolicy.Status.CONFLICT,
            "conflicting custom shortcut survives config reload");
        builtIn[0] = 45;
        check(ShortcutPolicy.status(reopened.key, occupied) == ShortcutPolicy.Status.AVAILABLE, "lifting the conflict restores the same binding");
    }

    private static void assertReadOnly(Path path, String contents, String fixture) throws Exception {
        Files.writeString(path, contents);
        byte[] previous = Files.readAllBytes(path);
        Settings loaded = new Settings(path);
        check(loaded.profiles().size() == 2 && loaded.get(Profile.XRAY).rules.defaultVisible, fixture + " does not partially load");
        check(!loaded.save() && Arrays.equals(previous, Files.readAllBytes(path)), fixture + " does not get overwritten");
    }

    private static void caveSurface() {
        int height = 256;
        // An enclosed one-block void spanning a section boundary on its east and top faces.
        CaveSurface.Neighbors tunnel = (x, y, z) -> x == 15 && y == 15 && z == -1;
        check(CaveSurface.bordersOpening(tunnel, 15, 14, -1, height), "floor");
        check(CaveSurface.bordersOpening(tunnel, 15, 16, -1, height), "ceiling across section boundary");
        check(CaveSurface.bordersOpening(tunnel, 16, 15, -1, height), "wall across chunk boundary");
        check(!CaveSurface.bordersOpening(tunnel, 16, 16, -1, height), "diagonal stone is not a cave surface");
        check(!CaveSurface.bordersOpening((x, y, z) -> y < 0 || y >= height, 0, 0, 0, height), "void below the world is not a cave");
        check(!CaveSurface.bordersOpening((x, y, z) -> y < 0 || y >= height, 0, height - 1, 0, height), "space above the world is not a cave");
        check(CaveSurface.shieldedFromSky(0) && CaveSurface.shieldedFromSky(14) && !CaveSurface.shieldedFromSky(15), "separate dark openings from fully exposed air");
        check(CaveSurface.lightFloor(0xB00020, 0) == 0xB00020, "normal light unchanged");
        check(CaveSurface.lightFloor(0xB00020, 10) == 0xB000A0, "cave floor raises only block light");
        check(CaveSurface.lightFloor(0x1000D0, 10) == 0x1000D0, "cave keeps brighter block light");
        check(CaveSurface.lightFloor(0x1000D0, 15) == 0xF000F0, "fullbright raises sky and block light");
    }

    private static IBlockAccess caveAccess() {
        return (IBlockAccess) Proxy.newProxyInstance(RuleTest.class.getClassLoader(),
            new Class<?>[] {IBlockAccess.class, RenderMask.CaveAccess.class}, (proxy, method, arguments) -> {
                if (method.getName().equals("func_72800_K")) return 256;
                if (method.getName().equals("func_147439_a")) return Blocks.field_150350_a;
                if (method.getName().equals("grayxray$rawCaveSky")) return 0;
                throw new AssertionError("Unexpected block access: " + method);
            });
    }

    private static void renderFrames() throws Exception {
        IBlockAccess terrain = caveAccess(), unrelated = caveAccess();
        RenderMask.State disabled = RenderMask.snapshot();
        RuleSet selection = new RuleSet(false, Map.of());
        Block stone = Blocks.field_150348_b;
        RenderMask.BlockVisibility visibility = (rules, access, block, x, y, z) -> {
            check(rules == selection && access == terrain && block == stone && x == 3 && y == 4 && z == 5,
                "render forwards the snapshot, raw access and exact block position");
            return false;
        };
        RenderMask.publish(visibility, selection, true, true, false);
        RenderMask.Frame previous = RenderMask.enter(terrain, RenderMask.snapshot());
        try {
            check(RenderMask.cave() && !RenderMask.showAllFaces(terrain), "independent fullbright keeps cave faces unforced");
            check(RenderMask.filter(terrain, 3, 4, 5, stone) == stone, "cave neighbor lookups are not rule-filtered");
            check(RenderMask.meshBlock(terrain, 3, 4, 5, stone) == Blocks.field_150350_a, "cave surfaces use the same injected selection");
            check(((RenderMask.CaveAccess) terrain).grayxray$rawCaveSky(0, 0, 0) == 0, "fullbright does not replace cave classification input");
            check(RenderMask.noFog() && RenderMask.light(terrain, 0) == 0xA0, "L removes fog and leaves cave mesh lighting intact");
            check(RenderMask.light(unrelated, 0) == 0 && !RenderMask.showAllFaces(unrelated), "frame changes do not leak to other accesses");
            RenderMask.Frame outer = RenderMask.enter(terrain, disabled);
            try { check(!RenderMask.cave() && RenderMask.light(terrain, 0) == 0, "disabled nested work sees no mask"); }
            finally { RenderMask.restore(outer); }
            check(RenderMask.cave(), "restores the outer frame");
        } finally { RenderMask.restore(previous); }
        RenderMask.publish(visibility, selection, false, false, false);
        previous = RenderMask.enter(terrain, RenderMask.snapshot());
        try {
            check(!RenderMask.cave() && RenderMask.showAllFaces(terrain), "X-Ray forces faces on its terrain draw only");
            check(RenderMask.noFog() && RenderMask.light(terrain, 0) == 0xF000F0, "X-Ray retains full terrain light without L");
            check(RenderMask.filter(terrain, 3, 4, 5, stone) == Blocks.field_150350_a, "mask applies the injected selection");
            check(RenderMask.filter(unrelated, 3, 4, 5, stone) == stone, "filter does not call selection for unrelated access");
            FutureTask<Block> fromOtherThread = new FutureTask<>(() -> RenderMask.filter(terrain, 3, 4, 5, stone));
            new Thread(fromOtherThread).start();
            check(fromOtherThread.get() == stone, "terrain filter is scoped to the current thread");
        }
        finally { RenderMask.restore(previous); }
        RenderMask.publish(null, null, false, false, false);
        check(!RenderMask.noFog() && RenderMask.light(terrain, 0) == 0, "leaving the frame and toggling off restores vanilla values");
    }

    private static void lightmapToggle() {
        int[] original = new int[16 * 16];
        Arrays.fill(original, 0xFF182030);
        check(RenderMask.lightmapPixels(original, true) == original, "normal lightmap uploads its original pixels");
        check(RenderMask.publish(null, null, false, true, false), "L alone invalidates the lightmap");
        try {
            check(RenderMask.noFog(), "L removes terrain fog without a profile");
            check(RenderMask.lightmapPixels(original, false) == original, "L leaves other dynamic textures intact");
            int[] bright = RenderMask.lightmapPixels(original, true);
            check(bright.length == original.length && Arrays.stream(bright).allMatch(pixel -> pixel == 0xFFFFFFFF),
                "every world lightmap sample is full white");
            check(Arrays.stream(original).allMatch(pixel -> pixel == 0xFF182030), "L preserves the original lightmap pixels");
            check(RenderMask.publish(null, null, false, false, false), "turning L off invalidates the lightmap");
            check(RenderMask.lightmapPixels(original, true) == original, "L alone restores normal pixels");

            RuleSet rules = new RuleSet(false, Map.of());
            RenderMask.BlockVisibility visibility = (ruleSet, access, block, x, y, z) -> true;
            check(RenderMask.publish(visibility, rules, false, false, false), "X-Ray alone invalidates the lightmap");
            check(RenderMask.noFog() && RenderMask.lightmapPixels(original, true) == bright, "X-Ray lights entities without L");
            check(RenderMask.publish(null, null, false, false, false), "turning X-Ray off invalidates the lightmap");
            check(RenderMask.publish(visibility, rules, true, false, false), "Cave mode alone invalidates the lightmap");
            check(!RenderMask.noFog() && RenderMask.lightmapPixels(original, true) == bright, "Cave mode lights entities and keeps fog without L");
            check(!RenderMask.publish(visibility, rules, false, false, false), "switching from Cave to X-Ray keeps the lightmap bright");
            check(!RenderMask.publish(visibility, rules, false, true, false), "turning L on during X-Ray keeps effective light unchanged");
            check(!RenderMask.publish(null, null, false, true, false), "leaving X-Ray keeps manual fullbright");
            check(RenderMask.lightmapPixels(original, true) == bright, "manual fullbright survives turning off a profile");
            check(RenderMask.publish(null, null, false, false, false), "the last light source invalidates the lightmap when turned off");
        } finally { RenderMask.publish(null, null, false, false, false); }
        check(!RenderMask.noFog() && RenderMask.lightmapPixels(original, true) == original, "turning L off restores normal fog and pixels");
    }


    private static void shaderFullBright() {
        IBlockAccess terrain = caveAccess();
        RuleSet rules = new RuleSet(false, Map.of());
        RenderMask.BlockVisibility visibility = (ruleSet, access, block, x, y, z) -> true;
        int packed = 0x200030;
        int[] pixels = new int[16 * 16];
        try {
            RenderMask.publish(null, null, false, true, true);
            check(RenderMask.shaderNightVision(0.25F) == 1.0F, "L alone enables shader night vision");
            check(RenderMask.lightmapPixels(pixels, true) == pixels, "shader fullbright preserves the lightmap texture");
            RenderMask.publish(null, null, false, false, true);
            check(RenderMask.shaderNightVision(0.25F) == 0.25F, "turning L off restores actual night vision");

            for (boolean cave : new boolean[] {false, true}) {
                RenderMask.publish(visibility, rules, cave, false, true);
                RenderMask.Frame previous = RenderMask.enter(terrain, RenderMask.snapshot());
                try {
                    check(RenderMask.shaderNightVision(0.0F) == 1.0F, "active profile enables shader night vision");
                    check(RenderMask.light(terrain, packed) == packed && !RenderMask.fullBright(terrain), "shader mesh keeps original block and sky light");
                    check(RenderMask.showAllFaces(terrain) == !cave && RenderMask.cave() == cave, "shader lighting preserves profile geometry");
                } finally { RenderMask.restore(previous); }
            }
            check(RenderMask.publish(visibility, rules, true, false, false), "turning shaders off invalidates the vanilla lightmap");
            check(RenderMask.shaderNightVision(0.25F) == 0.25F && RenderMask.lightmapPixels(pixels, true) != pixels,
                "the active profile restores vanilla fullbright when shaders are disabled");
        } finally { RenderMask.publish(null, null, false, false, false); }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
