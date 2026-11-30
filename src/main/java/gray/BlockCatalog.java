package gray;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.oredict.OreDictionary;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

public final class BlockCatalog {
    private static final int MAX_DISCOVERED = 16384;
    private static final int MAX_PENDING = 512;
    private final Map<Block, String> registryIds;
    private final Map<String, Row> rows = new HashMap<>();
    private final Map<String, Observation> pendingIds = new ConcurrentHashMap<>();
    private final ConcurrentLinkedQueue<Observation> pending = new ConcurrentLinkedQueue<>();
    private final AtomicInteger pendingSize = new AtomicInteger();
    private volatile Map<Block, Map<Integer, String>> variants = Collections.emptyMap();
    private volatile boolean discoveryOpen = true;
    private int discovered;
    private int revision;
    private String language;
    private Map<String, Set<String>> oreTags;

    BlockCatalog() {
        Map<Block, String> ids = new IdentityHashMap<>();
        for (Object value : Block.field_149771_c) {
            Block block = (Block) value;
            if (block == Blocks.field_150350_a) continue;
            String id = Block.field_149771_c.func_148750_c(block);
            if (id == null) continue;
            ids.put(block, id);
            rows.put(id, new Row(block, id, null));
        }
        registryIds = Collections.unmodifiableMap(ids);
        Map<Block, Map<Integer, String>> known = new IdentityHashMap<>();
        for (Map.Entry<Block, String> entry : ids.entrySet()) {
            Block block = entry.getKey();
            try {
                Item item = Item.func_150898_a(block);
                if (item == null) continue;
                List<ItemStack> subBlocks = new ArrayList<>();
                block.func_149666_a(item, CreativeTabs.field_78027_g, subBlocks);
                for (ItemStack stack : subBlocks) {
                    if (stack != null && stack.func_77973_b() == item) {
                        int raw = stack.func_77960_j();
                        if (raw == OreDictionary.WILDCARD_VALUE) continue;
                        int damage = BlockVariants.fromStack(block, raw);
                        // Zero is actionable too: a whole-block rule applies to discovered variants as well.
                        if (damage >= 0 && damage != OreDictionary.WILDCARD_VALUE) addVariant(known, block, entry.getValue(), damage);
                    }
                }
            } catch (RuntimeException | LinkageError e) {
                GRay.LOG.debug("Could not enumerate variants for {}", entry.getValue(), e);
            }
        }
        known.replaceAll((block, map) -> Collections.unmodifiableMap(map));
        publish(known);
    }

    private void addVariant(Map<Block, Map<Integer, String>> known, Block block, String id, int damage) {
        String key = RuleSet.variantKey(id, damage);
        Row previous = rows.putIfAbsent(key, new Row(block, id, damage));
        if (previous == null) known.computeIfAbsent(block, b -> new HashMap<>()).put(damage, key);
    }

    private void publish(Map<Block, Map<Integer, String>> known) {
        variants = Collections.unmodifiableMap(known);
        revision++;
    }

    private String id(Block block) { return registryIds.get(block); }

    boolean isVisible(RuleSet rules, IBlockAccess access, Block block, int x, int y, int z) {
        String id = id(block);
        if (id == null) return true;
        Integer raw = OreVariants.inWorld(access, block, x, y, z);
        if (raw == null) return rules.visible(id, null);
        int damage = BlockVariants.stablePlacement(block, raw);
        String key = variant(block, id, damage);
        // Old orientation-specific overrides are fallbacks until there is an explicit canonical rule.
        if (raw != damage && !rules.overrides().containsKey(key)) key = RuleSet.variantKey(id, raw);
        return rules.visible(id, key);
    }

    private String variant(Block block, String id, int damage) {
        Map<Integer, String> byDamage = variants.get(block);
        String key = byDamage == null ? null : byDamage.get(damage);
        if (key != null) return key;
        key = RuleSet.variantKey(id, damage);
        if (!discoveryOpen || damage < 0 || damage == OreDictionary.WILDCARD_VALUE || pendingIds.containsKey(key)) return key;
        if (pendingSize.getAndIncrement() < MAX_PENDING) {
            Observation observation = new Observation(block, id, key, damage);
            if (pendingIds.putIfAbsent(key, observation) == null) pending.add(observation);
            else pendingSize.decrementAndGet();
        } else pendingSize.decrementAndGet();
        return key;
    }

    // Run on the client thread. Rendering workers never mutate the visible catalog or touch the GUI.
    void consume() {
        if (pending.isEmpty()) return;
        Map<Block, Map<Integer, String>> additions = new IdentityHashMap<>();
        List<Observation> consumed = new ArrayList<>();
        for (int count = 0; count < 128; ++count) {
            Observation next = pending.poll();
            if (next == null) break;
            if (discovered < MAX_DISCOVERED && !rows.containsKey(next.key)) {
                additions.computeIfAbsent(next.block, b -> new HashMap<>(variants.getOrDefault(b, Collections.emptyMap())));
                addVariant(additions, next.block, next.id, next.damage);
                discovered++;
            }
            consumed.add(next);
        }
        if (!additions.isEmpty()) {
            Map<Block, Map<Integer, String>> merged = new IdentityHashMap<>(variants);
            additions.replaceAll((block, map) -> Collections.unmodifiableMap(map));
            merged.putAll(additions);
            publish(merged);
        }
        if (discovered >= MAX_DISCOVERED) discoveryOpen = false;
        for (Observation item : consumed) {
            pendingIds.remove(item.key, item);
            pendingSize.decrementAndGet();
        }
    }

    int revision() { return revision; }

    void loadOreTags() {
        if (oreTags != null) return;
        Map<String, Set<String>> tags = new HashMap<>();
        Map<Block, Map<Integer, String>> additions = new IdentityHashMap<>();
        for (String name : OreDictionary.getOreNames()) {
            String tag = name.toLowerCase(Locale.ROOT);
            for (ItemStack stack : OreDictionary.getOres(name, false)) {
                if (stack == null || stack.func_77973_b() == null) continue;
                try {
                    Block block = Block.func_149634_a(stack.func_77973_b());
                    String id = id(block);
                    if (id == null) continue; // item-only registrations cannot be rendered as blocks
                    int raw = stack.func_77960_j();
                    String key = id;
                    if (raw != OreDictionary.WILDCARD_VALUE) {
                        int damage = BlockVariants.fromStack(block, raw);
                        if (damage < 0 || damage == OreDictionary.WILDCARD_VALUE) continue;
                        key = RuleSet.variantKey(id, damage);
                        if (!rows.containsKey(key)) {
                            additions.computeIfAbsent(block, b -> new HashMap<>(variants.getOrDefault(b, Collections.emptyMap())));
                            addVariant(additions, block, id, damage);
                        }
                    }
                    tags.computeIfAbsent(key, ignored -> new HashSet<>()).add(tag);
                } catch (RuntimeException | LinkageError e) {
                    GRay.LOG.debug("Could not index ore dictionary tag {} for a block stack", name, e);
                }
            }
        }
        if (!additions.isEmpty()) {
            Map<Block, Map<Integer, String>> merged = new IdentityHashMap<>(variants);
            additions.replaceAll((block, map) -> Collections.unmodifiableMap(map));
            merged.putAll(additions);
            publish(merged);
        }
        oreTags = tags;
    }

    List<Row> search(String query, String locale) {
        if (!locale.equals(language)) {
            language = locale;
            for (Row row : rows.values()) row.label = null;
        }
        CatalogQuery filter = new CatalogQuery(query);
        if (filter.usesOre()) loadOreTags();
        List<Row> result = new ArrayList<>();
        for (Row row : rows.values()) {
            row.loadLabel();
            Set<String> wildcard = filter.usesOre() ? oreTags.getOrDefault(row.id, Collections.emptySet()) : Collections.emptySet();
            Set<String> exact = filter.usesOre() && row.damage != null ? oreTags.getOrDefault(row.key, Collections.emptySet()) : Collections.emptySet();
            if (filter.matches(row.searchLabel, row.searchId, row.searchKey, exact, wildcard, filter.usesGT() ? row.gtMaterial() : null)) result.add(row);
        }
        result.sort(Comparator.comparing((Row row) -> row.label, String.CASE_INSENSITIVE_ORDER).thenComparing(row -> row.key));
        return result;
    }

    List<String> bulkKeys(List<Row> result, RuleSet rules, boolean visible) {
        return bulkKeys(result, row -> variants.containsKey(row.block), rules, visible);
    }

    static List<String> bulkKeys(List<Row> result, Predicate<Row> hasVariants, RuleSet rules, boolean visible) {
        List<String> keys = new ArrayList<>();
        for (Row row : result) {
            if (row.damage == null && hasVariants.test(row)) continue; // whole-group edits remain explicit single clicks
            if (row.visible(rules) != visible || row.hasOpposingPlacementOverride(rules, visible)) keys.add(row.key);
        }
        return keys;
    }

    static final class Row {
        final Block block;
        final String id, key;
        final Integer damage;
        final String searchId, searchKey;
        String label, searchLabel;
        private boolean materialLoaded;
        private String material;

        Row(Block block, String id, Integer damage) {
            this.block = block;
            this.id = id;
            this.damage = damage;
            key = damage == null ? id : RuleSet.variantKey(id, damage);
            searchId = id.toLowerCase(Locale.ROOT);
            searchKey = damage == null ? searchId : key.toLowerCase(Locale.ROOT);
        }

        void loadLabel() {
            if (label != null) return;
            try {
                Item item = Item.func_150898_a(block);
                if (damage != null && item != null) label = new ItemStack(item, 1, damage).func_82833_r();
                else label = StatCollector.func_74838_a(block.func_149739_a() + ".name");
            } catch (RuntimeException | LinkageError e) { label = key; }
            if (label == null || label.trim().isEmpty()) label = key;
            searchLabel = label.toLowerCase(Locale.ROOT);
        }

        boolean visible(RuleSet rules) { return rules.visible(id, damage == null ? null : key); }

        boolean hasOpposingPlacementOverride(RuleSet rules, boolean target) {
            return damage != null && damage == 0 && BlockVariants.hasOpposingPlacementOverride(block, id, key, rules, target);
        }

        String gtMaterial() {
            if (!materialLoaded) {
                materialLoaded = true;
                try {
                    String value = damage == null ? null : OreVariants.materialName(block, damage);
                    material = value == null ? null : value.toLowerCase(Locale.ROOT);
                } catch (RuntimeException | LinkageError e) {
                    GRay.LOG.debug("Could not resolve GregTech material for {}", key, e);
                }
            }
            return material;
        }
    }

    private static final class Observation {
        final Block block;
        final String id, key;
        final int damage;
        Observation(Block block, String id, String key, int damage) {
            this.block = block;
            this.id = id;
            this.key = key;
            this.damage = damage;
        }
    }
}
