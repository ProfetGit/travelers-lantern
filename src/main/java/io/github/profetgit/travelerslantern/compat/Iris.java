package io.github.profetgit.travelerslantern.compat;

import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

/**
 * Iris (and Oculus, which ships the same public API): whether a shader pack is on, and whether its shadow pass is drawing. Asked by
 * reflection, so Iris stays optional and unlinked; without it the answer is no.
 */
public final class Iris {
    private static BooleanSupplier shadowPass, packInUse;

    private Iris() {
    }

    public static boolean renderingShadows() {
        if (shadowPass == null) shadowPass = find("isRenderingShadowPass");
        return shadowPass.getAsBoolean();
    }

    public static boolean packInUse() {
        if (packInUse == null) packInUse = find("isShaderPackInUse");
        return packInUse.getAsBoolean();
    }

    private static BooleanSupplier find(String name) {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi", false, Iris.class.getClassLoader());
            Object iris = api.getMethod("getInstance").invoke(null);
            Method asked = api.getMethod(name);
            return () -> {
                try {
                    return (Boolean) asked.invoke(iris);
                } catch (ReflectiveOperationException e) {
                    return false;
                }
            };
        } catch (ReflectiveOperationException | LinkageError e) {
            return () -> false;
        }
    }
}
