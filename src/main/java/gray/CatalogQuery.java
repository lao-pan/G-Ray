package gray;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** Whitespace-separated AND terms; globs match a single field, not the concatenated row. */
final class CatalogQuery {
    private enum Field { TEXT, ID, MOD, ORE, GT }
    private final List<Term> terms = new ArrayList<>();
    private final boolean ore, gt;

    CatalogQuery(String query) {
        boolean ore = false, gt = false;
        for (String word : query.toLowerCase(Locale.ROOT).split("\\s+")) {
            if (word.isEmpty()) continue;
            Field field = Field.TEXT;
            String pattern = word;
            int colon = word.indexOf(':');
            if (colon >= 0) {
                switch (word.substring(0, colon)) {
                    case "id": field = Field.ID; break;
                    case "mod": field = Field.MOD; break;
                    case "ore": field = Field.ORE; break;
                    case "gt": field = Field.GT; break;
                    default: break; // bare modid:block searches are still allowed
                }
                if (field != Field.TEXT) pattern = word.substring(colon + 1);
            }
            terms.add(new Term(field, pattern));
            if (!pattern.isEmpty()) {
                ore |= field == Field.ORE;
                gt |= field == Field.GT;
            }
        }
        this.ore = ore;
        this.gt = gt;
    }

    boolean usesOre() { return ore; }
    boolean usesGT() { return gt; }

    boolean matches(String label, String id, String key, Collection<String> exactTags, Collection<String> wildcardTags, String gtMaterial) {
        for (Term term : terms) {
            if (!term.matches(label, id, key, exactTags, wildcardTags, gtMaterial)) return false;
        }
        return true;
    }

    private static final class Term {
        final Field field;
        final String pattern;
        final boolean wildcard;

        Term(Field field, String pattern) {
            this.field = field;
            this.pattern = pattern;
            wildcard = pattern.indexOf('*') >= 0 || pattern.indexOf('?') >= 0;
        }

        boolean matches(String label, String id, String key, Collection<String> exactTags, Collection<String> wildcardTags, String gtMaterial) {
            if (pattern.isEmpty()) return false;
            switch (field) {
                case ID: return test(pattern.indexOf('#') < 0 ? id : key);
                case MOD:
                    int colon = id.indexOf(':');
                    return colon > 0 && test(id.substring(0, colon));
                case ORE:
                    for (String tag : exactTags) if (test(tag)) return true;
                    for (String tag : wildcardTags) if (test(tag)) return true;
                    return false;
                case GT: return gtMaterial != null && test(gtMaterial);
                default: return test(label) || test(key) || (!wildcard && NechSearch.matches(label, pattern));
            }
        }

        private boolean test(String text) {
            return wildcard ? glob(pattern, text) : field == Field.TEXT ? text.contains(pattern) : text.equals(pattern);
        }
    }

    private static boolean glob(String pattern, String text) {
        int p = 0, t = 0, star = -1, retry = 0;
        while (t < text.length()) {
            if (p < pattern.length() && pattern.charAt(p) == '*') {
                star = p++;
                retry = t;
            } else if (p < pattern.length() && (pattern.charAt(p) == '?' || pattern.charAt(p) == text.charAt(t))) {
                p++;
                t++;
            } else if (star != -1) {
                p = star + 1;
                t = ++retry;
            } else return false;
        }
        while (p < pattern.length() && pattern.charAt(p) == '*') p++;
        return p == pattern.length();
    }
}
