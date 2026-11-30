package gray;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Immutable render rules, with a variant overriding its whole-block parent. */
public final class RuleSet {
    public final boolean defaultVisible;
    private final Map<String, Boolean> overrides;

    public RuleSet(boolean defaultVisible, Map<String, Boolean> overrides) {
        this.defaultVisible = defaultVisible;
        this.overrides = Collections.unmodifiableMap(new HashMap<>(overrides));
    }

    public Map<String, Boolean> overrides() { return overrides; }
    public static String variantKey(String block, int variant) { return block + "#" + variant; }

    public boolean visible(String block, String variantKey) {
        Boolean selected = variantKey == null ? null : overrides.get(variantKey);
        if (selected == null) selected = overrides.get(block);
        return selected == null ? defaultVisible : selected;
    }

    public RuleSet set(String id, Boolean visible) {
        Map<String, Boolean> copy = new HashMap<>(overrides);
        if (visible == null) copy.remove(id);
        else copy.put(id, visible);
        return new RuleSet(defaultVisible, copy);
    }

    RuleSet setAll(Collection<String> keys, boolean visible) {
        if (keys.isEmpty()) return this;
        Map<String, Boolean> copy = new HashMap<>(overrides);
        for (String key : keys) copy.put(key, visible);
        return new RuleSet(defaultVisible, copy);
    }

    public RuleSet invertDefault() { return new RuleSet(!defaultVisible, overrides); }
}
