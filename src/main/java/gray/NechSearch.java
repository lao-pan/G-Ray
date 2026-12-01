package gray;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

final class NechSearch {
    private static MethodHandle contains = connect();

    private NechSearch() {}

    private static MethodHandle connect() {
        try {
            // Both NECH branches expose this API; do not link their PinIn classes.
            Class<?> api = Class.forName("com.asdflj.nech.API");
            Object instance = api.getField("INSTANCE").get(null);
            return MethodHandles.publicLookup().bind(instance, "contains",
                MethodType.methodType(boolean.class, String.class, String.class));
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            GRay.LOG.warn("NECH search unavailable; using literal search", failure);
            return null;
        }
    }

    static boolean matches(String label, String term) {
        MethodHandle matcher = contains;
        if (matcher == null) return false;
        try {
            return (boolean) matcher.invokeExact(label, term);
        } catch (Throwable failure) {
            if (failure instanceof Error && !(failure instanceof LinkageError)) throw (Error) failure;
            contains = null;
            GRay.LOG.warn("NECH search failed; using literal search", failure);
            return false;
        }
    }
}
