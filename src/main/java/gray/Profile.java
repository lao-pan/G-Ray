package gray;

import java.util.Collections;
import java.util.Locale;
import java.util.UUID;

final class Profile {
    static final String XRAY = "xray", CAVE = "cave";
    static final int MAX = 32, MAX_NAME = 32;
    final String id, name;
    final boolean cave;
    final int key;
    final RuleSet rules;

    Profile(String id, String name, boolean cave, int key, RuleSet rules) {
        this.id = id;
        this.name = name;
        this.cave = cave;
        this.key = key;
        this.rules = rules;
    }

    static Profile builtIn(String id, RuleSet rules) { return new Profile(id, "", CAVE.equals(id), 0, rules); }
    static Profile create(String name, Profile source, boolean copyRules) {
        RuleSet rules = copyRules ? source.rules : new RuleSet(false, Collections.emptyMap());
        return new Profile("p_" + UUID.randomUUID().toString().replace("-", ""), name, source.cave, 0, rules);
    }

    boolean builtIn() { return XRAY.equals(id) || CAVE.equals(id); }
    Profile withRules(RuleSet next) { return new Profile(id, name, cave, key, next); }
    Profile withName(String next) { return new Profile(id, next, cave, key, rules); }
    Profile withKey(int next) { return new Profile(id, name, cave, next, rules); }
    Profile withCave(boolean next) { return new Profile(id, name, next, key, rules); }

    static boolean validName(String name) {
        return !name.isEmpty() && name.length() <= MAX_NAME && name.chars().noneMatch(c -> Character.isISOControl(c) || c == '\u00a7');
    }

    static String nameKey(String name) { return name.trim().toLowerCase(Locale.ROOT); }
}
