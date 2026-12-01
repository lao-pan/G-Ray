package gray;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraftforge.common.ForgeModContainer;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.common.config.Property.Type;

final class ForgeProfiles {
    private ForgeProfiles() {}

    private static void requireStandalone() throws IOException {
        Configuration forge = ForgeModContainer.getConfig();
        Property global = forge == null ? null : forge.getCategory("general").get("enableGlobalConfig");
        if (global != null && global.getBoolean(false)) throw new IOException("G-Ray requires standalone Forge .cfg files");
    }

    static List<Profile> read(Path path) throws IOException {
        requireStandalone();
        // Forge 1.7.10 renames malformed configs while loading; give it only a disposable copy.
        Path scratch = Files.createTempDirectory("grayxray-config-");
        try {
            Path copy = Files.copy(path, scratch.resolve("grayxray.cfg"));
            Configuration cfg = new Configuration(copy.toFile());
            if (cfg.isChild) throw new IOException("G-Ray cannot load from Forge global.cfg");
            String[] ids = require(cfg.getCategory("general"), "customProfiles", Type.STRING, true).getStringList();
            List<Profile> profiles = new ArrayList<>();
            profiles.add(Profile.builtIn(Profile.XRAY, readRules(cfg, Profile.XRAY)));
            profiles.add(Profile.builtIn(Profile.CAVE, readRules(cfg, Profile.CAVE)));
            Set<String> seen = new HashSet<>();
            Set<String> names = new HashSet<>();
            Set<Integer> keys = new HashSet<>();
            for (String id : ids) {
                if (profiles.size() >= Profile.MAX || !id.matches("p_[a-f0-9]{32}") || !seen.add(id)) {
                    throw new IOException("Invalid custom profile list: " + id);
                }
                ConfigCategory category = cfg.getCategory(id);
                String name = require(category, "name", Type.STRING, false).getString().trim();
                if (!Profile.validName(name) || !names.add(Profile.nameKey(name))) {
                    throw new IOException("Invalid or duplicate custom profile name: " + id);
                }
                int key = Integer.parseInt(require(category, "key", Type.INTEGER, false).getString());
                if (!ShortcutPolicy.validStored(key) || (key != 0 && !keys.add(key))) {
                    throw new IOException("Invalid or duplicate custom profile shortcut: " + id);
                }
                boolean cave = readBoolean(category, "cave");
                profiles.add(new Profile(id, name, cave, key, readRules(cfg, id)));
            }
            return profiles;
        } finally {
            try (DirectoryStream<Path> files = Files.newDirectoryStream(scratch)) {
                for (Path file : files) Files.delete(file);
            }
            Files.delete(scratch);
        }
    }

    private static RuleSet readRules(Configuration cfg, String id) throws IOException {
        boolean defaultVisible = readBoolean(cfg.getCategory(id), "defaultVisible");
        if (!cfg.hasCategory(id + ".blocks")) throw new IOException("Missing block rules category: " + id);
        ConfigCategory blocks = cfg.getCategory(id + ".blocks");
        Map<String, Boolean> rules = new HashMap<>();
        for (String key : blocks.keySet()) rules.put(key, readBoolean(blocks, key));
        return new RuleSet(defaultVisible, rules);
    }

    private static boolean readBoolean(ConfigCategory category, String key) throws IOException {
        String value = require(category, key, Type.BOOLEAN, false).getString();
        if ("true".equals(value)) return true;
        if ("false".equals(value)) return false;
        throw new IOException("Invalid boolean: " + category.getQualifiedName() + "." + key);
    }

    private static Property require(ConfigCategory category, String key, Type type, boolean list) throws IOException {
        Property property = category.get(key);
        if (property == null || property.getType() != type || property.isList() != list) {
            throw new IOException("Missing or invalid config entry: " + category.getQualifiedName() + "." + key);
        }
        return property;
    }

    static void write(BufferedWriter out, List<Profile> profiles) throws IOException {
        requireStandalone();
        Configuration cfg = new Configuration();
        List<String> ids = new ArrayList<>();
        for (Profile profile : profiles) if (!profile.builtIn()) ids.add(profile.id);
        cfg.setCategoryComment("general", "G-Ray presets. Editing in the in-game menu is recommended.");
        cfg.get("general", "customProfiles", ids.toArray(new String[0]), "Custom preset IDs in menu order. Managed by G-Ray.");
        out.write("# Configuration file");
        out.newLine();
        out.newLine();
        cfg.getCategory("general").write(out, 0);
        for (Profile profile : profiles) {
            String id = profile.id;
            cfg.setCategoryComment(id, profile.builtIn() ? "Built-in " + id + " preset." : "Custom preset: " + profile.name);
            cfg.get(id, "defaultVisible", profile.rules.defaultVisible, "Visibility when no block or variant rule matches.");
            if (!profile.builtIn()) {
                cfg.get(id, "name", profile.name, "Name shown in the menu.");
                cfg.get(id, "cave", profile.cave, "True for cave mode; false for X-ray mode.");
                cfg.get(id, "key", profile.key, "LWJGL keyboard code; 0 means unbound. Set this from the in-game menu.");
            }
            ConfigCategory blocks = cfg.getCategory(id + ".blocks");
            blocks.setComment("Block overrides: modid:block or modid:block#metadata.\n"
                + "True shows the block; false hides it. Variant rules take priority over whole-block rules.");
            for (Map.Entry<String, Boolean> rule : profile.rules.overrides().entrySet()) {
                String key = rule.getKey();
                if (key.isEmpty() || key.indexOf('"') >= 0 || key.chars().anyMatch(Character::isISOControl)) {
                    throw new IOException("Block rule key cannot be represented in Forge .cfg: " + key);
                }
                blocks.put(key, new Property(key, rule.getValue().toString(), Type.BOOLEAN));
            }
            out.newLine();
            cfg.getCategory(id).write(out, 0); // Let I/O failures propagate before Settings replaces the config.
        }
    }
}
