package gray;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

final class Settings {
    private List<Profile> profiles = Collections.unmodifiableList(java.util.Arrays.asList(
        Profile.builtIn(Profile.XRAY, defaults(false)), Profile.builtIn(Profile.CAVE, defaults(true))));
    private final Path path;
    private boolean writable = true;

    Settings(Path path) {
        this.path = path;
        if (!Files.exists(path)) return;
        try (InputStream in = Files.newInputStream(path)) {
            Properties values = new Properties();
            values.load(in);
            String format = values.getProperty("format");
            if (!"1".equals(format) && !"2".equals(format)) throw new IOException("Unsupported settings format");
            List<Profile> loaded = new ArrayList<>();
            for (Profile builtin : profiles) {
                loaded.add(builtin.withRules(read(values, builtin.id, builtin.rules)));
            }
            if ("2".equals(format)) loadCustom(values, loaded);
            replace(loaded);
        } catch (IOException | IllegalArgumentException e) {
            writable = false;
            GRay.LOG.warn("Cannot read G-Ray settings; defaults will not overwrite {}", path, e);
        }
    }

    List<Profile> profiles() { return profiles; }
    Profile get(String id) { return find(profiles, id); }

    static Profile find(List<Profile> profiles, String id) {
        for (Profile profile : profiles) if (profile.id.equals(id)) return profile;
        return null;
    }

    void replace(List<Profile> next) { profiles = Collections.unmodifiableList(new ArrayList<>(next)); }

    private static void loadCustom(Properties values, List<Profile> loaded) {
        String ids = values.getProperty("profiles.custom", "");
        if (ids.isEmpty()) return;
        Set<String> seen = new HashSet<>();
        Set<String> names = new HashSet<>();
        Set<Integer> keys = new HashSet<>();
        for (String id : ids.split(",", -1)) {
            if (loaded.size() >= Profile.MAX || !id.matches("p_[a-f0-9]{32}") || !seen.add(id)) {
                throw new IllegalArgumentException("Invalid profile list");
            }
            String name = values.getProperty(id + ".name", "").trim();
            if (!Profile.validName(name) || !names.add(Profile.nameKey(name))) throw new IllegalArgumentException("Invalid profile name");
            int key = Integer.parseInt(values.getProperty(id + ".key", "0"));
            if (!ShortcutPolicy.validStored(key) || (key != 0 && !keys.add(key))) {
                throw new IllegalArgumentException("Invalid profile shortcut");
            }
            boolean cave = parseBoolean(values.getProperty(id + ".cave", "false"));
            loaded.add(new Profile(id, name, cave, key, read(values, id, new RuleSet(false, Collections.emptyMap()))));
        }
    }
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

    static RuleSet read(Properties values, String name, RuleSet fallback) {
        String root = name + ".";
        String base = values.getProperty(root + "default");
        if (base == null) return fallback;
        Map<String, Boolean> rules = new HashMap<>();
        String prefix = root + "block.";
        for (String key : values.stringPropertyNames()) {
            if (key.startsWith(prefix) && key.length() > prefix.length()) {
                rules.put(key.substring(prefix.length()), parseBoolean(values.getProperty(key)));
            }
        }
        return new RuleSet(parseBoolean(base), rules);
    }

    private static boolean parseBoolean(String value) {
        if ("true".equals(value)) return true;
        if ("false".equals(value)) return false;
        throw new IllegalArgumentException("Invalid visibility value: " + value);
    }

    boolean save() {
        if (!writable) return false;
        Path temp = null;
        try {
            Files.createDirectories(path.getParent());
            Properties values = new Properties();
            values.setProperty("format", "2");
            StringBuilder custom = new StringBuilder();
            for (Profile profile : profiles) {
                String id = profile.id;
                if (!profile.builtIn()) {
                    if (custom.length() != 0) custom.append(',');
                    custom.append(id);
                    values.setProperty(id + ".name", profile.name);
                    values.setProperty(id + ".cave", Boolean.toString(profile.cave));
                    values.setProperty(id + ".key", Integer.toString(profile.key));
                }
                values.setProperty(id + ".default", Boolean.toString(profile.rules.defaultVisible));
                profile.rules.overrides().forEach((k, v) -> values.setProperty(id + ".block." + k, v.toString()));
            }
            values.setProperty("profiles.custom", custom.toString());
            temp = Files.createTempFile(path.getParent(), "grayxray-", ".tmp");
            try (OutputStream out = Files.newOutputStream(temp)) {
                values.store(out, "G-Ray profiles");
            }
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException e) {
            GRay.LOG.warn("Cannot save G-Ray settings to {}", path, e);
            return false;
        } finally {
            if (temp != null) try { Files.deleteIfExists(temp); } catch (IOException ignored) { }
        }
    }
}
