package io.github.profetgit.travelerslantern.compat;

import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

/**
 * Iris (and Oculus, which ships the same public API): whether a shader pack's shadow pass is drawing. Asked by
 * reflection, so Iris stays optional and unlinked; without it the answer is no.
 */
public final class Iris {
    private static BooleanSupplier shadowPass;

    private Iris() {
    }

    public static boolean renderingShadows() {
        if (shadowPass == null) shadowPass = find();
        return shadowPass.getAsBoolean();
    }

    private static BooleanSupplier find() {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi", false, Iris.class.getClassLoader());
            Object iris = api.getMethod("getInstance").invoke(null);
            Method shadows = api.getMethod("isRenderingShadowPass");
            return () -> {
                try {
                    return (Boolean) shadows.invoke(iris);
                } catch (ReflectiveOperationException e) {
                    return false;
                }
            };
        } catch (ReflectiveOperationException | LinkageError e) {
            return () -> false;
        }
    }
}
