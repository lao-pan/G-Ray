package gray;

import java.io.IOException;
import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class Settings {
    private List<Profile> profiles = Collections.unmodifiableList(java.util.Arrays.asList(
        Profile.builtIn(Profile.XRAY, defaults(false)), Profile.builtIn(Profile.CAVE, defaults(true))));
    private final Path path;
    private boolean writable = true;

    Settings(Path path) {
        this.path = path;
        if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) return;
        try {
            replace(ForgeProfiles.read(path));
        } catch (IOException | RuntimeException e) {
            writable = false;
            GRay.LOG.warn("Cannot read G-Ray settings from {}; using defaults with saving disabled", path, e);
        }
    }

    List<Profile> profiles() { return profiles; }
    Profile get(String id) { return find(profiles, id); }

    static Profile find(List<Profile> profiles, String id) {
        for (Profile profile : profiles) if (profile.id.equals(id)) return profile;
        return null;
    }

    void replace(List<Profile> next) { profiles = Collections.unmodifiableList(new ArrayList<>(next)); }

    static RuleSet defaults(boolean cave) {
        Map<String, Boolean> rules = new HashMap<>();
        String common = "stone dirt grass sand gravel bedrock netherrack soul_sand end_stone "
            + "hardened_clay stained_hardened_clay snow snow_layer ice packed_ice sandstone "
            + "log log2 leaves leaves2 tallgrass double_plant vine sapling water flowing_water";
        String caves = "stone dirt grass sand gravel bedrock netherrack soul_sand end_stone "
            + "hardened_clay stained_hardened_clay sandstone lava flowing_lava torch chest";
        for (String block : (cave ? caves : common).split(" ")) rules.put("minecraft:" + block, cave);
        return new RuleSet(!cave, rules);
    }

    boolean save() {
        if (!writable) return false;
        Path temp = null;
        try {
            Files.createDirectories(path.getParent());
            temp = Files.createTempFile(path.getParent(), "grayxray-", ".tmp");
            try (BufferedWriter out = Files.newBufferedWriter(temp)) {
                ForgeProfiles.write(out, profiles);
            }
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException | RuntimeException e) {
            GRay.LOG.warn("Cannot save G-Ray settings to {}", path, e);
            return false;
        } finally {
            if (temp != null) try { Files.deleteIfExists(temp); } catch (IOException ignored) { }
        }
    }
}
