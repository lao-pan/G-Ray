package gray;

import java.util.function.IntPredicate;

final class ShortcutPolicy {
    enum Status { UNBOUND, INVALID, CONFLICT, AVAILABLE }

    private ShortcutPolicy() {}

    static boolean validStored(int key) {
        // Legacy LWJGL keyboard codes; 0 means unbound and Escape (1) is not assignable.
        return key == 0 || (key >= 2 && key <= 255);
    }

    static Status status(int key, IntPredicate builtInKey) {
        if (key == 0) return Status.UNBOUND;
        if (!validStored(key)) return Status.INVALID;
        return builtInKey.test(key) ? Status.CONFLICT : Status.AVAILABLE;
    }
}
